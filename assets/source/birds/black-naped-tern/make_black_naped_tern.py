#!/usr/bin/env python3
"""Deterministically export an original, low-poly Black-naped Tern model and sounds."""
from __future__ import annotations

import argparse
import json
import math
from pathlib import Path
import random
import struct
import wave

ROOT = Path(__file__).resolve().parents[4]
DEFAULT_MODEL = ROOT / "src/main/resources/models/birds/black-naped-tern.g3dj"
DEFAULT_AUDIO = ROOT / "src/main/resources/assets"

WHITE = "tern-white"
DARK = "tern-dark"
BEAK = "tern-beak"


def normalize(v):
    length = math.sqrt(sum(c*c for c in v)) or 1
    return tuple(c / length for c in v)


class Mesh:
    def __init__(self, name, material):
        self.name, self.material = name, material
        self.vertices, self.indices = [], []

    def triangle(self, a, b, c, normal=None):
        cross=((b[1]-a[1])*(c[2]-a[2])-(b[2]-a[2])*(c[1]-a[1]),
               (b[2]-a[2])*(c[0]-a[0])-(b[0]-a[0])*(c[2]-a[2]),
               (b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0]))
        if normal and sum(cross[i]*normal[i] for i in range(3))<0:
            b,c=c,b
            cross=tuple(-v for v in cross)
        n = normalize(normal or cross)
        start = len(self.vertices)//8
        for p in (a,b,c):
            self.vertices.extend([round(float(x),7) for x in (*p,*n,0.5,0.5)])
        self.indices.extend([start,start+1,start+2])

    def ellipsoid(self, center, radii, rings=8, segments=12):
        cx,cy,cz=center; rx,ry,rz=radii
        points=[]
        for r in range(rings+1):
            theta=math.pi*r/rings
            row=[]
            for s in range(segments):
                phi=math.tau*s/segments
                row.append((cx+rx*math.sin(theta)*math.cos(phi),
                            cy+ry*math.cos(theta),cz+rz*math.sin(theta)*math.sin(phi)))
            points.append(row)
        for r in range(rings):
            for s in range(segments):
                a=points[r][s]; b=points[r+1][s]
                c=points[r+1][(s+1)%segments]; d=points[r][(s+1)%segments]
                self.triangle(a,b,c); self.triangle(a,c,d)

    def rod(self, start, end, radius, sides=6, end_radius=None):
        end_radius = radius if end_radius is None else end_radius
        direction=normalize(tuple(end[i]-start[i] for i in range(3)))
        ref=(0,1,0) if abs(direction[1])<.88 else (1,0,0)
        u=normalize((direction[1]*ref[2]-direction[2]*ref[1],direction[2]*ref[0]-direction[0]*ref[2],direction[0]*ref[1]-direction[1]*ref[0]))
        v=normalize((direction[1]*u[2]-direction[2]*u[1],direction[2]*u[0]-direction[0]*u[2],direction[0]*u[1]-direction[1]*u[0]))
        rings=[]
        for center,rad in ((start,radius),(end,end_radius)):
            rings.append([tuple(center[i]+rad*(math.cos(math.tau*s/sides)*u[i]+math.sin(math.tau*s/sides)*v[i]) for i in range(3)) for s in range(sides)])
        for s in range(sides):
            a,b=rings[0][s],rings[0][(s+1)%sides]
            c,d=rings[1][(s+1)%sides],rings[1][s]
            self.triangle(a,b,c);self.triangle(a,c,d)
        start_center=tuple(sum(p[i] for p in rings[0])/sides for i in range(3))
        end_center=tuple(sum(p[i] for p in rings[1])/sides for i in range(3))
        for s in range(sides):
            self.triangle(start_center,rings[0][(s+1)%sides],rings[0][s])
            self.triangle(end_center,rings[1][s],rings[1][(s+1)%sides])

    def prism(self, outline, y_top, y_bottom):
        top=[(x,y_top,z) for x,z in outline]
        bottom=[(x,y_bottom,z) for x,z in outline]
        center=(sum(p[0] for p in top)/len(top),y_top,sum(p[2] for p in top)/len(top))
        for i in range(len(top)):
            self.triangle(center,top[i],top[(i+1)%len(top)],(0,1,0))
            self.triangle(bottom[(i+1)%len(top)],bottom[i],(center[0],y_bottom,center[2]),(0,-1,0))
            j=(i+1)%len(top)
            self.triangle(top[i],bottom[i],bottom[j]);self.triangle(top[i],bottom[j],top[j])

    def data(self):
        return {"id":self.name,"attributes":["POSITION","NORMAL","TEXCOORD0"],
                "vertices":self.vertices,"parts":[{"id":self.name+"-part","type":"TRIANGLES","indices":self.indices}]}


def make_model():
    pieces=[]
    def piece(name, material, translation=(0,0,0)):
        mesh=Mesh(name,material);pieces.append((mesh,translation));return mesh

    body=piece("body",WHITE);body.ellipsoid((0,0,0),(.061,.045,.105),10,16)
    head=piece("head",WHITE);head.ellipsoid((0,.022,-.091),(.035,.033,.047),9,14)
    cap=piece("crown_nape",DARK);cap.ellipsoid((0,.045,-.096),(.035,.013,.038),6,12)
    eyes=piece("eyes",DARK)
    eyes.ellipsoid((-.026,.028,-.119),(.003,.003,.003),5,8)
    eyes.ellipsoid((.026,.028,-.119),(.003,.003,.003),5,8)
    beak=piece("beak",BEAK)
    # A narrow dark bill projects forward along -Z.
    beak.rod((0,.010,-.123),(0,.006,-.202),.0045,5,.0007)
    tail=piece("tail",WHITE)
    tail.prism([(-.044, .066),(-.025,.166),(0,.125),(.025,.166),(.044,.066),(0,.083)],.004,-.004)
    legs=piece("feet",DARK)
    for x in (-.022,.022):
        legs.rod((x,-.03,.018),(x,-.069,.018),.0022,5,.0018)
        legs.rod((x,-.069,.018),(x,-.071,-.008),.0020,5,.0012)
        legs.rod((x,-.069,.018),(x+(-.012 if x<0 else .012),-.071,.024),.0017,5,.001)
        legs.rod((x,-.069,.018),(x+(-.009 if x<0 else .009),-.071,.041),.0016,5,.001)

    for side, label in ((-1,"left"),(1,"right")):
        wing=piece("wing_"+label,WHITE,(side*.043,.018,-.005))
        sign=side
        outline=[(0,-.072),(sign*.105,-.091),(sign*.232,-.112),(sign*.310,-.100),
                 (sign*.360,-.069),(sign*.346,-.043),(sign*.369,-.020),(sign*.340,.004),
                 (sign*.350,.027),(sign*.309,.047),(sign*.286,.078),(sign*.242,.069),
                 (sign*.180,.052),(sign*.090,.046),(0,.050)]
        # Keep the shoulder as the transform origin and tailor the span to a compact tern silhouette.
        outline=[(x*.68,z) for x,z in outline]
        wing.prism(outline,.006,-.004)
        # Short feather notches are cut into the trailing contour by the stepped outline.

    materials=[
        {"id":WHITE,"diffuse":[.94,.955,.91]},
        {"id":DARK,"diffuse":[.055,.085,.105]},
        {"id":BEAK,"diffuse":[.025,.035,.04]},
    ]
    meshes=[];nodes=[]
    for mesh,translation in pieces:
        meshes.append(mesh.data())
        node={"id":mesh.name,"mesh":mesh.name,"translation":list(translation),"rotation":[0,0,0,1],"scale":[1,1,1],
              "parts":[{"meshpartid":mesh.name+"-part","materialid":mesh.material}]}
        nodes.append(node)
    root={"id":"bird_root","translation":[0,0,0],"rotation":[0,0,0,1],"scale":[1,1,1],"children":nodes}
    return {"version":[0,1],"id":"black-naped-tern","meshes":meshes,"materials":materials,"nodes":[root]}


def write_wav(path, samples, rate=22050):
    path.parent.mkdir(parents=True,exist_ok=True)
    pcm=b"".join(struct.pack("<h",max(-32767,min(32767,round(sample*32767)))) for sample in samples)
    with wave.open(str(path),"wb") as out:
        out.setnchannels(1);out.setsampwidth(2);out.setframerate(rate);out.writeframes(pcm)


def make_call(rate=22050):
    # Original short, clear tern-like chatter: four bright descending chirrs.
    duration=.92; samples=[]
    syllables=[(.07,.12,2350),(.25,.11,2180),(.43,.12,2320),(.64,.16,1940)]
    for i in range(round(duration*rate)):
        t=i/rate; value=0.0
        for start,length,base in syllables:
            local=t-start
            if 0<=local<length:
                envelope=math.sin(math.pi*local/length)**1.35
                freq=base-480*local/length+68*math.sin(local*math.tau*9)
                value+=envelope*(.45*math.sin(math.tau*freq*local)+.20*math.sin(math.tau*freq*2*local))
        samples.append(value*.44)
    return samples


def make_flap(rate=22050):
    # Soft close wing rush, shaped noise plus a low airy thump. Fully synthetic.
    rng=random.Random(314159); duration=.28; samples=[]
    for i in range(round(duration*rate)):
        t=i/rate
        envelope=(math.exp(-((t-.075)/.038)**2)*.8+math.exp(-((t-.205)/.045)**2)*.55)
        noise=(rng.random()*2-1)
        low=.35*math.sin(math.tau*92*t)+.16*math.sin(math.tau*148*t)
        samples.append((noise*.52+low)*envelope*.43)
    return samples


def validate(model_path):
    model=json.loads(model_path.read_text(encoding="utf-8"))
    assert model["version"]==[0,1] and "animations" not in model
    assert len(model["nodes"])==1 and model["nodes"][0]["id"]=="bird_root"
    names={n["id"] for n in model["nodes"][0]["children"]}
    required={"body","head","crown_nape","eyes","beak","tail","feet","wing_left","wing_right"}
    assert required<=names, f"Missing transform nodes: {required-names}"
    assert len(model["meshes"])==len(names)
    for mesh in model["meshes"]:
        assert mesh["attributes"]==["POSITION","NORMAL","TEXCOORD0"]
        assert len(mesh["vertices"])%8==0 and len(mesh["parts"][0]["indices"])%3==0
        assert all(math.isfinite(x) for x in mesh["vertices"])
    meshes={m["id"]:m for m in model["meshes"]}
    coords=[]
    def collect(node, offset=(0,0,0)):
        translation=node.get("translation",[0,0,0])
        current=tuple(offset[i]+translation[i] for i in range(3))
        if node.get("mesh"):
            mesh=meshes[node["mesh"]]
            coords.extend(tuple(mesh["vertices"][i+j]+current[j] for j in range(3))
                          for i in range(0,len(mesh["vertices"]),8))
        for child in node.get("children",[]):collect(child,current)
    for root in model["nodes"]:collect(root)
    bounds={"min":[round(min(p[i] for p in coords),4) for i in range(3)],
            "max":[round(max(p[i] for p in coords),4) for i in range(3)]}
    bounds["size"]=[round(bounds["max"][i]-bounds["min"][i],4) for i in range(3)]
    print(json.dumps({"nodes":sorted(names),"meshes":len(model["meshes"]),
                      "vertices":sum(len(m["vertices"])//8 for m in model["meshes"]),
                      "triangles":sum(len(m["parts"][0]["indices"])//3 for m in model["meshes"]),
                      "bounds_metres":bounds}))


def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("--model",type=Path,default=DEFAULT_MODEL)
    parser.add_argument("--audio",type=Path,default=DEFAULT_AUDIO)
    parser.add_argument("--validate",action="store_true")
    args=parser.parse_args()
    if args.validate:
        validate(args.model);return
    args.model.parent.mkdir(parents=True,exist_ok=True)
    args.model.write_text(json.dumps(make_model(),separators=(",",":"),allow_nan=False)+"\n",encoding="utf-8")
    write_wav(args.audio/"bird-call.wav",make_call())
    write_wav(args.audio/"bird-flap.wav",make_flap())
    validate(args.model)


if __name__=="__main__":main()
