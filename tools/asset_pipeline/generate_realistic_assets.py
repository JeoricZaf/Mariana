"""Author Fifth Tide's original realistic assets, offline in Blender 5.2.

Run blender --background --factory-startup --disable-autoexec --python-exit-code 1
    --python tools/asset_pipeline/generate_realistic_assets.py
No downloads, external assets, add-ons, or paid generation. Coordinates below are
the existing game's metres (+Y up); conversion happens at the Blender boundary.
"""
from pathlib import Path
import hashlib
import json
import math
import struct
import sys
import zlib

import bpy
import bmesh
import numpy as np
from mathutils import Vector

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "src/main/resources/models/realistic"
SOURCE = ROOT / "assets/source/realistic"
EVIDENCE = ROOT / "build/verification/2026-11-02-photoreal-assets"
MATERIALS = {}
USED_MATERIALS = set()
COLLECTION = None
RNG = np.random.default_rng(7102026)


def xyz(p):
    return Vector((p[0], -p[2], p[1]))


def runtime(p):
    return (p.x, p.z, -p.y)


def png(path, array):
    pixels = np.uint8(np.clip(array, 0, 1) * 255 + .5)
    h, w, _ = pixels.shape
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    raw = b"".join(b"\0" + row.tobytes() for row in pixels)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 7)) + chunk(b"IEND", b""))


def noise(size, nx, ny=None):
    ny = ny or nx
    grid = RNG.random((ny, nx))
    x = np.arange(size) * nx / size
    y = np.arange(size) * ny / size
    ix, iy = x.astype(int), y.astype(int)
    fx, fy = x - ix, y - iy
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a = grid[iy[:, None] % ny, ix[None, :] % nx]
    b = grid[iy[:, None] % ny, (ix[None, :] + 1) % nx]
    c = grid[(iy[:, None] + 1) % ny, ix[None, :] % nx]
    d = grid[(iy[:, None] + 1) % ny, (ix[None, :] + 1) % nx]
    return (a * (1 - fx) + b * fx) * (1 - fy[:, None]) + (c * (1 - fx) + d * fx) * fy[:, None]


def material(name, base, kind="plain", rough=.6, metal=0, size=512, species=0):
    """One seamless color / roughness-metal-AO / OpenGL-normal set per material."""
    n = size
    v, u = np.mgrid[0:n, 0:n] / n
    fine = noise(n, 160)
    medium = noise(n, 32)
    broad = noise(n, 6)
    color = np.broadcast_to(np.array(base), (n, n, 3)).copy()
    height = fine * .06 + medium * .08
    r = np.full((n, n), rough)
    m = np.full((n, n), float(metal))
    ao = np.ones((n, n))
    variation = (broad - .5) * .12 + (fine - .5) * .035
    if kind in {"steel", "iron", "brass"}:
        cells = noise(n, 58)
        oxidation = np.clip((broad * .6 + medium * .4 - .58) * 5, 0, 1)
        scratches = np.maximum(0, np.sin(u * 1900 + noise(n, 4, 60) * 8) - .985) * 9
        variation += (cells - .5) * .15 - scratches * .10
        rust = np.array((.29, .17, .085)) if kind != "brass" else np.array((.14, .22, .17))
        color = color * (1 - oxidation[..., None] * .55) + rust * oxidation[..., None] * .55
        height += cells * .10 - scratches * .12
        r += oxidation * .27 + (cells - .5) * .14
        m *= 1 - oxidation * .8
    elif kind in {"wood", "cork", "bamboo"}:
        grain = noise(n, 110, 6)
        rings = np.sin(u * 170 + noise(n, 8, 3) * 16 + np.sin(v * 17) * 1.2)
        pores = np.clip((noise(n, 145, 12) - .72) * 6, 0, 1)
        variation += (grain - .5) * .24 + rings * .035 - pores * .15
        height += grain * .25 - pores * .20
        if kind == "cork":
            fleck = np.clip((medium - .62) * 5, 0, 1)
            variation = (medium - .5) * .26 - fleck * .15
            height += medium * .22
        r += (grain - .5) * .14
    elif kind in {"canvas", "sleeve", "webbing"}:
        warp = np.sin(u * math.tau * 128)
        weft = np.sin(v * math.tau * 128)
        weave = warp * weft
        variation = (broad-.5)*.03 + (medium-.5)*.025 + weave*.014 + (fine-.5)*.008
        height += weave * .16
        r += (fine - .5) * .13
    elif kind == "skin":
        pores = np.clip((fine - .65) * 3, 0, 1)
        freckles = np.clip((noise(n, 91) - .82) * 4, 0, .25)
        color += (broad - .5)[..., None] * np.array((.085, .038, .025))
        color -= freckles[..., None] * np.array((.10, .075, .045))
        variation = (medium - .5) * .025
        height = -pores * .04 + medium * .014
        r += (fine - .5) * .10
    elif kind == "fin":
        rays=np.sin(np.arctan2(v-.5,u+.02)*57)
        variation=(medium-.5)*.025-rays*.025
        height=rays*.008
        r+=(medium-.5)*.10
    elif kind == "carbon":
        twill = (np.floor(u * 64) + np.floor(v * 64)) % 4 < 2
        thread = np.sin((u + v) * math.tau * 256)
        variation = twill * .027 + thread * .008 + (broad - .5) * .02
        height = twill * .045 + thread * .01
        r += twill * .06
    elif kind == "rock":
        strata = np.sin(v * 110 + noise(n, 6) * 14)
        cracks = np.clip((np.abs(np.sin(u * 41 + broad * 8)) - .96) * 22, 0, 1)
        variation += strata * .045 + (medium - .5) * .20 - cracks * .10
        moss = np.clip((broad - .62) * 4, 0, 1)
        color = color * (1 - moss[..., None] * .5) + np.array((.13, .19, .10)) * moss[..., None] * .5
        height += medium * .45 + strata * .08 - cracks * .14
    elif kind == "fish":
        # UV V is the body circumference, with dorsal at zero and belly at .5.
        dorsal = np.clip((np.cos(v * math.tau) - .05) * 1.7, 0, 1)
        belly = np.clip((-np.cos(v * math.tau) - .10) * 1.7, 0, 1)
        back = np.array(base) * np.array((.38, .55, .62))
        color = color * (1 - dorsal[..., None] * .85) + back * dorsal[..., None] * .85
        color = color * (1 - belly[..., None] * .75) + np.array((.84, .85, .78)) * belly[..., None] * .75
        row = np.floor(v * 48)
        sx = (u * 65 + (row % 2) * .5) % 1
        sy = (v * 48) % 1
        arc = np.sqrt(((sx - .5) * 1.8) ** 2 + ((sy - .03) * 1.1) ** 2)
        scales = np.exp(-((arc - .83) / .075) ** 2)
        variation = -scales * .075 + (fine - .5) * .045
        height = -scales * .09 + medium * .015
        r += scales * .14
        if species == 5:
            stripes = np.exp(-(np.sin(u * 38 + np.sin(v * 25) * .7) / .19) ** 2) * dorsal
            color *= 1 - stripes[..., None] * .60
        elif species in {1, 2}:
            stripes = np.exp(-(np.sin(u * (24 if species == 2 else 18)) / .22) ** 2)
            color *= 1 - stripes[..., None] * (.25 if species == 2 else .16)
        elif species == 4:
            stripe = np.exp(-((np.abs(np.sin(v * math.tau)) - .99) / .04) ** 2)
            color += stripe[..., None] * np.array((.12, .10, .025))
    color += variation[..., None]
    r = np.clip(r, .12, .96)
    dy, dx = np.gradient(height)
    relief = .0015 if kind == "skin" else .004 if kind in {"fish","plain"} else .008
    normals = np.stack((-dx * n * relief, -dy * n * relief, np.ones_like(dx)), axis=-1)
    normals /= np.linalg.norm(normals, axis=-1, keepdims=True)
    maps = {"color": color, "surface": np.stack((r, m, ao), axis=-1), "normal": normals * .5 + .5}
    for suffix, pixels in maps.items():
        png(OUT / f"{name}-{suffix}.png", pixels)
    mat = bpy.data.materials.new("real-" + name)
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    for suffix in maps:
        image = bpy.data.images.load(str(OUT / f"{name}-{suffix}.png"))
        if suffix != "color":
            image.colorspace_settings.name = "Non-Color"
        tex = mat.node_tree.nodes.new("ShaderNodeTexImage")
        tex.image = image
        if suffix == "color":
            mat.node_tree.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
        elif suffix == "normal":
            normal = mat.node_tree.nodes.new("ShaderNodeNormalMap")
            mat.node_tree.links.new(tex.outputs["Color"], normal.inputs["Color"])
            mat.node_tree.links.new(normal.outputs["Normal"], bsdf.inputs["Normal"])
        else:
            split = mat.node_tree.nodes.new("ShaderNodeSeparateColor")
            mat.node_tree.links.new(tex.outputs["Color"], split.inputs["Color"])
            mat.node_tree.links.new(split.outputs["Red"], bsdf.inputs["Roughness"])
            mat.node_tree.links.new(split.outputs["Green"], bsdf.inputs["Metallic"])
    mat.diffuse_color = (*base, 1)
    MATERIALS[name] = mat
    return name


def mesh(name, verts, faces, mat, uv=None, smooth=True):
    data = bpy.data.meshes.new(name)
    data.from_pydata([xyz(p) for p in verts], [], faces)
    data.update()
    obj = bpy.data.objects.new(name, data)
    COLLECTION.objects.link(obj)
    data.materials.append(MATERIALS[mat])
    for p in data.polygons:
        p.use_smooth = smooth
    if uv is not None:
        layer = data.uv_layers.new(name="UVMap")
        for loop in data.loops:
            layer.data[loop.index].uv = uv[loop.vertex_index]
    return obj


def sweep(name, points, radii, mat, sides=24, oval=1, caps=True, uv_scale=1):
    points = [Vector(p) for p in points]
    verts, faces, uv = [], [], []
    distance = 0
    for i, p in enumerate(points):
        direction = (points[min(i + 1, len(points) - 1)] - points[max(0, i - 1)]).normalized()
        reference = Vector((0, 1, 0)) if abs(direction.y) < .95 else Vector((1, 0, 0))
        a = direction.cross(reference).normalized()
        b = direction.cross(a).normalized()
        if i:
            distance += (p - points[i - 1]).length
        for j in range(sides + 1):
            angle = j * math.tau / sides
            verts.append(p + (a * math.cos(angle) + b * math.sin(angle) * oval) * float(radii[i]))
            uv.append((j / sides, distance * uv_scale))
    for i in range(len(points) - 1):
        for j in range(sides):
            k = i * (sides + 1) + j
            faces.append((k, k + 1, k + sides + 2, k + sides + 1))
    if caps:
        faces.extend((tuple(reversed(range(sides))), tuple((len(points) - 1) * (sides + 1) + j for j in range(sides))))
    return mesh(name, verts, faces, mat, uv)


def line(name, points, radius, mat, sides=12):
    return sweep(name, points, [radius] * len(points), mat, sides)


def ellipsoid(name, center, size, mat, segments=32, rings=16):
    verts, uv, faces = [], [], []
    for i in range(rings + 1):
        a = .0001 + (math.pi - .0002) * i / rings
        for j in range(segments + 1):
            b = j * math.tau / segments
            verts.append((center[0] + size[0] * .5 * math.sin(a) * math.cos(b),
                          center[1] + size[1] * .5 * math.cos(a),
                          center[2] + size[2] * .5 * math.sin(a) * math.sin(b)))
            uv.append((j / segments, i / rings))
    for i in range(rings):
        for j in range(segments):
            k = i * (segments + 1) + j
            faces.append((k, k + 1, k + segments + 2, k + segments + 1))
    return mesh(name, verts, faces, mat, uv)


def box(name, center, size, mat, bevel=.003):
    verts = [tuple(center[i] + sign[i] * size[i] * .5 for i in range(3))
             for sign in ((-1,-1,-1),(-1,-1,1),(-1,1,-1),(-1,1,1),(1,-1,-1),(1,-1,1),(1,1,-1),(1,1,1))]
    obj = mesh(name, verts, [(0,4,6,2),(1,3,7,5),(0,1,5,4),(2,6,7,3),(0,2,3,1),(4,5,7,6)], mat, smooth=False)
    if bevel:
        mod = obj.modifiers.new("Soft manufactured edges", "BEVEL")
        mod.width, mod.segments = bevel, 3
    return obj


def torus(name, center, radius, tube, mat, normal=(0,1,0), sides=64):
    axis = Vector(normal).normalized()
    a = axis.cross(Vector((1,0,0)) if abs(axis.x) < .9 else Vector((0,1,0))).normalized()
    b = axis.cross(a)
    points = [Vector(center) + radius * (a * math.cos(t * math.tau / sides) + b * math.sin(t * math.tau / sides)) for t in range(sides + 1)]
    return line(name, points, tube, mat, 10)


def apply(obj):
    bpy.context.view_layer.objects.active = obj
    for mod in list(obj.modifiers):
        bpy.ops.object.modifier_apply(modifier=mod.name)


def unwrap(obj):
    if obj.data.uv_layers.active:
        return
    bpy.ops.object.select_all(action="DESELECT")
    obj.select_set(True)
    bpy.context.view_layer.objects.active = obj
    bpy.ops.object.mode_set(mode="EDIT")
    bpy.ops.mesh.select_all(action="SELECT")
    bpy.ops.uv.smart_project(angle_limit=1.15, island_margin=.018)
    bpy.ops.object.mode_set(mode="OBJECT")


def clean_normals(obj):
    bm=bmesh.new()
    bm.from_mesh(obj.data)
    bmesh.ops.remove_doubles(bm,verts=list(bm.verts),dist=1e-7)
    bm.verts.index_update()
    seen=set()
    for face in list(bm.faces):
        key=tuple(sorted(v.index for v in face.verts))
        if key in seen:
            bm.faces.remove(face)
        else:
            seen.add(key)
    bmesh.ops.recalc_face_normals(bm,faces=list(bm.faces))
    if bm.calc_volume(signed=True)<0:
        bmesh.ops.reverse_faces(bm,faces=list(bm.faces))
    bm.to_mesh(obj.data)
    bm.free()


def bucket():
    profile = [(.158,.004),(.166,.008),(.169,.016),(.170,.026),(.177,.09),(.190,.19),(.212,.333),(.215,.345),
               (.215,.350),(.212,.353),(.209,.350),(.210,.343),(.207,.335),(.186,.19),(.173,.09),(.165,.025),(.158,.018),(.002,.018)]
    verts, uv, faces = [], [], []
    for i,(r,h) in enumerate(profile):
        for j in range(97):
            a = j*math.tau/96
            dent = math.sin(a*3+.7)*math.sin(h*15)*.0015 + math.sin(a*11+h*30)*.0005
            verts.append(((r+dent)*math.cos(a),h,(r+dent)*math.sin(a)))
            uv.append((j/96,h*2.2))
    for i in range(len(profile)-1):
        for j in range(96):
            k=i*97+j
            faces.append((k,k+97,k+98,k+1))
    mesh("Pressed double-wall pail",verts,faces,"zinc",uv)
    torus("Rolled rim",(0,.349,0),.213,.004,"steel")
    for h,r in ((.027,.170),(.065,.174),(.31,.208)):
        torus("Pressed reinforcing bead",(0,h,0),r,.0017,"zinc")
    points=[(.214*math.cos(a),.30+.285*math.sin(a),0) for a in np.linspace(0,math.pi,65)]
    line("Swinging steel bail",points,.004,"iron",12)
    for s in (-1,1):
        box("Riveted bail ear",(s*.213,.303,0),(.008,.034,.027),"steel",.004)
        ellipsoid("Ear rivet",(s*.219,.307,0),(.006,.011,.011),"iron",20,10)
    sweep("Wooden bail grip",[(-.068,.579,0),(-.059,.584,0),(.059,.584,0),(.068,.579,0)],[.013,.017,.017,.013],"wood",32)


def hammer():
    points=[]
    for t in np.linspace(0,1,28):
        points.append((.006*math.sin(t*math.pi),-.17+t*.59,.15-t*.27))
    sweep("Shaped ash handle",points,[.024-.007*math.sin(i/27*math.pi)+.003*(i/27)**4 for i in range(28)],"wood",32,.72,uv_scale=2)
    box("Forged hammer cheek",(0,.43,-.13),(.29,.142,.153),"iron",.014)
    line("Polished striking neck",[(-.14,.43,-.13),(-.191,.43,-.13)],.060,"steel",40)
    line("Milled striking face",[(-.192,.43,-.13),(-.201,.43,-.13)],.067,"steel",48)
    for s in (-1,1):
        sweep("Separated curved claw",[(.12,.44,-.13+s*.043),(.18,.43,-.13+s*.040),(.22,.39,-.13+s*.029),(.24,.34,-.13+s*.020)],[.035,.027,.016,.003],"iron",20,.45)
    box("Handle eye",(0,.505,-.13),(.048,.004,.074),"wood",.004)
    box("Steel locking wedge",(0,.508,-.13),(.006,.004,.055),"steel",.001)


def spear():
    points=[(0,-.02+.18*t,.65-2.31*t) for t in np.linspace(0,1,48)]
    sweep("Oiled hardwood spear shaft",points,[.017-.003*i/47 for i in range(48)],"wood",32,uv_scale=.8)
    line("Forged spear socket",[(0,.149,-1.49),(0,.171,-1.79)],.021,"iron",32)
    verts=[(-.073,.18,-1.76),(0,.213,-1.78),(.073,.18,-1.76),(0,.147,-1.78),(0,.21,-2.12)]
    mesh("Sharpened leaf blade",verts,[(0,1,4),(1,2,4),(2,3,4),(3,0,4),(0,3,2,1)],"steel",smooth=False)
    for start in (.05,-1.56):
        r=.0185 if start>0 else .0225
        coil=[(r*math.cos(a),.027+(.05-start+t*.18)*.078+r*math.sin(a),start-t*.18)
              for t,a in zip(np.linspace(0,1,288),np.linspace(0,10*math.tau,288))]
        line("Waxed binding",coil,.0018,"rope",6)


def rod(level):
    shaft = ("bamboo","blue-paint","carbon")[level]
    trim = "brass" if level==2 else "steel"
    origin=Vector((.025,.06,-.30))
    end=Vector((.10,.65,-1.97))
    points=[origin.lerp(end,t) for t in np.linspace(0,1,97)]
    sweep("Continuous tapered rod blank",points,[.0105*(1-i/96)**.8+.002 for i in range(97)],shaft,20,uv_scale=1.5)
    line("Rod butt",[(0,-.06,.12),(.025,.06,-.30)],.019,shaft,32)
    grip="bamboo" if level==0 else "cork"
    line("Contoured fishing grip",[(0,-.052,.095),(.004,-.028,.01),(.015,.028,-.20)],.025,grip,32)
    for t in (.0,.18,.38,.59,.79,.98):
        p=origin.lerp(end,t)
        radius=.022*(1-t)+.008
        torus("Ceramic line guide",p+Vector((0,-radius-.009,0)),radius,.0017,trim,normal=end-origin,sides=32)
        for s in (-1,1):
            line("Guide foot",[p+Vector((s*.006,0,.015)),p+Vector((s*radius*.7,-radius,0))],.0014,trim,6)
        if level==0:
            sweep("Bamboo node",[p,p+Vector((0,.004,-.012))],[.013*(1-t)+.004]*2,"bamboo",20,caps=False)
    # Reel foot, housing, spool, bail and crank are modeled separately.
    box("Reel seat",(-.014,-.026,-.15),(.045,.035,.13),"iron",.006)
    line("Reel stem",[(-.02,-.04,-.15),(-.082,-.11,-.15)],.014,trim,20)
    ellipsoid("Reel gearbox",(-.083,-.10,-.18),(.10,.12,.14),"iron",32,20)
    for z,r in ((-.22,.048),(-.27,.055),(-.29,.048)):
        line("Reel spool",[(-.083,-.1,z-.012),(-.083,-.1,z+.012)],r,trim,40)
    for i in range(12):
        torus("Wound monofilament",(-.083,-.10,-.228-i*.0032),.046,.0011,"line",normal=(0,0,1),sides=40)
    bail=[(-.083+.073*math.cos(a),-.10+.073*math.sin(a),-.28) for a in np.linspace(0,math.pi,40)]
    line("Pickup bail",bail,.002,trim,8)
    line("Crank axle",[(-.09,-.10,-.15),(-.16,-.10,-.15)],.009,"steel",16)
    line("Crank arm",[(-.16,-.10,-.15),(-.17,-.18,-.15)],.007,trim,16)
    ellipsoid("Rubber crank grip",(-.18,-.18,-.15),(.055,.025,.034),"rubber",28,16)


def fin(name, outline, mat, thickness=.002):
    normal=(Vector(outline[1])-Vector(outline[0])).cross(Vector(outline[2])-Vector(outline[0])).normalized()
    verts=[Vector(p)+normal*thickness for p in outline]+[Vector(p)-normal*thickness for p in outline]
    count=len(outline)
    faces=[tuple(range(count)),tuple(reversed(range(count,count*2)))]
    for i in range(len(outline)):
        j=(i+1)%count
        faces.append((i,i+count,j+count,j))
    axes=sorted(range(3),key=lambda i:abs(normal[i]))[:2]
    lo=[min(v[i] for v in verts) for i in axes]
    extent=[max(v[i] for v in verts)-lo[j] for j,i in enumerate(axes)]
    uv=[tuple((v[i]-lo[j])/max(extent[j],1e-6) for j,i in enumerate(axes)) for v in verts]
    return mesh(name,verts,faces,mat,uv)


PROFILES=[(.42,.11,.1375),(.54,.145,.20),(.66,.18,.225),(.47,.10,.12),(.45,.075,.085),(.65,.125,.16),(.56,.16,.24)]


def fish(species, offset=(0,0,0), scale=1):
    length,width,height=PROFILES[species]
    offset=Vector(offset)
    def p(x,y,z):
        return offset+Vector((x,y,z))*scale
    verts,uv,faces=[],[],[]
    for i in range(49):
        t=i/48
        body=math.sin(math.pi*(.025+.95*t))**.68*(1-.60*t)
        if i==0: body=.11
        for j in range(49):
            a=j*math.tau/48
            verts.append(p(width*.52*body*math.sin(a),height*.53*body*math.cos(a),length*(t-.50)))
            uv.append((t,j/48))
    for i in range(48):
        for j in range(48):
            k=i*49+j
            faces.append((k,k+49,k+50,k+1))
    mesh("Anatomical scaled fish body",verts,faces,f"fish-{species}",uv)
    tail=[p(0,0,length*.40),p(0,height*.69,length*.75),p(0,height*.34,length*.66),p(0,0,length*.58),p(0,-height*.32,length*.66),p(0,-height*.59,length*.75)]
    fin_mat=f"fish-fin-{species}"
    fin("Forked caudal fin",tail,fin_mat,.002*scale)
    dorsal=[p(0,height*.37,-length*.23)]
    for i in range(9):
        t=i/8
        dorsal.append(p(0,height*(.37+.18*math.sin(t*math.pi)),length*(-.20+t*.48)))
    dorsal.append(p(0,height*.20,length*.33))
    fin("Spined dorsal membrane",dorsal,fin_mat,.0015*scale)
    for side in (-1,1):
        eye=p(side*width*.38,height*.16,-length*.34)
        ellipsoid("Dark wet eye",eye,(.025*scale,.026*scale,.026*scale),"eye",28,16)
        ellipsoid("Golden iris",eye+Vector((side*.009*scale,0,-.001*scale)),(.008*scale,.018*scale,.018*scale),"iris",24,12)
        ellipsoid("Eye pupil",eye+Vector((side*.012*scale,0,-.002*scale)),(.005*scale,.012*scale,.012*scale),"eye",24,12)
        fin("Pectoral fin",[p(side*width*.27,0,-length*.18),p(side*width*.70,-height*.29,length*.05),p(side*width*.24,-height*.18,length*.07)],fin_mat,.0015*scale)
        gill=[]
        for t in np.linspace(0,1,17):
            z=-.24+.075*math.sin(t*math.pi)
            y=.27-.57*t
            section=math.sin(math.pi*(.025+.95*(z+.5)))**.68*(1-.60*(z+.5))
            x=.52*section*math.sqrt(max(0,1-(y/(.53*section))**2))
            gill.append(p(side*width*x,height*y,length*z))
        line("Gill cover",gill,.00085*scale,"gill",6)
    line("Mouth seam",[p(-width*.05,-height*.018,-length*.50),p(0,-height*.025,-length*.505),p(width*.05,-height*.018,-length*.50)],.0008*scale,"gill",6)


def crate():
    for x in (-.35,0,.35):
        box("Floor plank",(x,.065,0),(.34,.09,1.18),"crate-wood",.006)
    for i in range(3):
        y=.18+i*.21
        for z in (-.56,.56):
            box("Long side slat",(0,y,z),(1.1,.17,.07),"crate-wood",.005)
        for x in (-.515,.515):
            box("End slat",(x,y,0),(.07,.17,1.09),"crate-wood",.005)
    for x in (-.49,.49):
        for z in (-.53,.53):
            box("Corner post",(x,.36,z),(.085,.73,.085),"wood",.005)
            for y in (.18,.39,.60):
                ellipsoid("Flush rusted nail",(x,y,z+math.copysign(.047,z)),(.014,.014,.004),"iron",16,8)
    for i in range(5):
        species=i%3
        fish(species,(-.30+(i%3)*.28,.11+PROFILES[species][2]*.35,-.27+(i//3)*.46),.86)
    for side in (-1,1):
        line("Securing rope",[(-.48,.72,side*.53),(0,.75,0),(.48,.72,-side*.53)],.008,"rope",12)


def bag():
    body=ellipsoid("Slumped canvas body",(0,.24,0),(.69,.39,.47),"canvas",48,28)
    for v in body.data.vertices:
        p=Vector(runtime(v.co))
        p.y=max(.035,p.y)
        p.z+=math.sin(p.x*49+p.y*23)*.003+math.sin(p.y*51)*.002
        v.co=xyz(p)
    def ribbon(name,points,width):
        verts,uv,faces=[],[],[]
        for i,p in enumerate(points):
            direction=(Vector(points[min(i+1,len(points)-1)])-Vector(points[max(0,i-1)])).normalized()
            normal=direction.cross(Vector((1,0,0)))
            for x,d in ((-1,-1),(1,-1),(-1,1),(1,1)):
                verts.append(Vector(p)+Vector((x*width*.5,0,0))+normal*(d*.0015))
                uv.append(((x+1)*.5,i/len(points)*4))
        for i in range(len(points)-1):
            k=i*4
            faces.extend(((k,k+4,k+5,k+1),(k+2,k+3,k+7,k+6),(k,k+2,k+6,k+4),(k+1,k+5,k+7,k+3)))
        faces.extend(((0,1,3,2),tuple(len(verts)-4+j for j in (0,2,3,1))))
        return mesh(name,verts,faces,"webbing",uv)
    box("External stitched pocket",(0,.22,-.232),(.33,.20,.060),"canvas",.024)
    box("Pocket flap",(0,.31,-.258),(.34,.043,.018),"canvas",.010)
    ellipsoid("Pocket snap",(0,.30,-.27),(.015,.015,.005),"brass",20,12)
    for side in (-1,1):
        x=side*.20
        width_factor=math.sqrt(1-(x/.345)**2)
        points=[(x,max(.044,.24+.198*width_factor*math.cos(a)),.238*width_factor*math.sin(a)) for a in np.linspace(0,math.tau,97)]
        ribbon("Flat woven load strap",points,.043)
        points=[]
        for t in np.linspace(0,1,40):
            base=.24+.195*width_factor*math.sqrt(1-(.12/(.235*width_factor))**2)
            points.append((x,base+.17*math.sin(t*math.pi),-.12+.24*t))
        ribbon("Soft arched carry handle",points,.028)
    zipper=[]
    for i in range(65):
        x=-.29+i*.009
        y=.24+.195*math.sqrt(1-(x/.345)**2)
        zipper.append((x,y+.002,0))
        if abs(abs(x)-.20)>.026:
            box("Zipper tooth",(x,y+.005,.002),(.004,.004,.013),"brass",.0005)
    line("Zipper tape",zipper,.008,"canvas",12)
    torus("Zipper pull",(.05,.445,-.016),.014,.002,"brass",normal=(0,1,0),sides=24)


def shark(tail=False):
    if tail:
        sweep("Caudal peduncle",[(0,0,-.06),(0,0,.13),(0,0,.31)],[.10,.085,.033],"shark",32,.9)
        fin("Upper caudal lobe",[(0,0,.22),(0,.60,.81),(0,.49,.69),(0,.17,.57),(0,.03,.45)],"shark",.012)
        fin("Lower caudal lobe",[(0,0,.22),(0,.03,.45),(0,-.35,.72),(0,-.31,.58)],"shark",.009)
        return
    verts,uv,faces=[],[],[]
    for i in range(65):
        t=i/64
        z=-1.12+1.98*t
        section=(math.sin(math.pi*(.07+.88*t))**.6)*(1-.72*t)
        for j in range(65):
            a=j*math.tau/64
            verts.append((.37*section*math.sin(a),.255*section*math.cos(a)-.018,z))
            uv.append((t,j/64))
    for i in range(64):
        for j in range(64):
            k=i*65+j
            faces.append((k,k+65,k+66,k+1))
    mesh("Streamlined shark body",verts,faces,"shark",uv)
    fin("First dorsal fin",[(0,.14,-.36),(0,.79,.08),(0,.70,.12),(0,.06,.43)],"shark",.025)
    fin("Second dorsal fin",[(0,.035,.51),(0,.30,.66),(0,.018,.78)],"shark",.010)
    for s in (-1,1):
        fin("Swept pectoral fin",[(s*.24,-.04,-.50),(s*.89,-.10,.19),(s*.71,-.09,.18),(s*.22,-.07,.32)],"shark",.018)
        fin("Pelvic fin",[(s*.06,-.06,.42),(s*.40,-.16,.73),(s*.035,-.03,.76)],"shark",.010)
        ellipsoid("Shark eye",(s*.225,.074,-.80),(.038,.034,.038),"eye",24,16)
        for i in range(5):
            z=-.56+i*.06
            line("Gill slit",[(s*.294,.08,z),(s*.312,0,z+.012),(s*.283,-.07,z+.025)],.0025,"gill",8)
    line("Underslung mouth",[(-.14,-.105,-.91),(-.09,-.125,-1.015),(0,-.13,-1.045),(.09,-.125,-1.015),(.14,-.105,-.91)],.003,"gill",10)


def islands():
    random=np.random.default_rng(2705)
    for index,(cx,cz,radius,height) in enumerate(((-122,-184,70,24),(146,-237,94,32),(-255,43,88,29),(229,132,62,22),(-44,330,132,38))):
        radii=random.uniform(.68,1,12)
        verts,uv,faces=[],[],[]
        for ring in range(33):
            t=.002+.998*ring/32
            for j in range(129):
                angle=j*math.tau/128
                part=angle/math.tau*12
                k=int(part)%12
                r=(radii[k]*(1-part%1)+radii[(k+1)%12]*(part%1))*radius*t
                x,z=cx+r*math.cos(angle),cz+r*math.sin(angle)*.42
                crags=(math.sin(angle*5+t*14)+math.sin(angle*9-t*22)*.5)*.13
                y=-.45+height*max(0,(1-t)**.8)*( .75+crags+math.sin(angle*3)*.10)
                verts.append((x,y,z))
                uv.append((x/11,z/11))
        for i in range(32):
            for j in range(128):
                k=i*129+j
                faces.append((k,k+129,k+130,k+1))
        mesh("Weathered limestone island "+str(index),verts,faces,"rock",uv)


def export_asset(name):
    """G3DJ preserves smooth corner normals, UVs and material groups; 16-bit chunks."""
    groups={}
    triangles=0
    for obj in sorted(COLLECTION.objects,key=lambda o:o.name):
        apply(obj)
        unwrap(obj)
        clean_normals(obj)
        data=obj.data
        data.calc_loop_triangles()
        uv=data.uv_layers.active.data
        mat=data.materials[0].name.removeprefix("real-")
        for triangle in data.loop_triangles:
            row=[]
            for loop_index in triangle.loops:
                loop=data.loops[loop_index]
                co=runtime(data.vertices[loop.vertex_index].co)
                normal=runtime(data.corner_normals[loop_index].vector)
                tex=uv[loop_index].uv
                vertex=tuple(round(float(x),6) for x in (*co,*normal,tex.x,1-tex.y))
                assert all(math.isfinite(v) for v in vertex)
                row.append(vertex)
            a,b,c=[Vector(v[:3]) for v in row]
            if (b-a).cross(c-a).length<1e-13:
                continue
            flexible=name.startswith("rod-") and min(v[2] for v in row)<-.30
            groups.setdefault((mat,flexible),[]).extend(row)
            triangles+=1
    model={"version":[0,1],"id":name,"meshes":[],"nodes":[],"materials":[]}
    used_materials=set()
    for (mat,flexible),vertices in sorted(groups.items()):
        USED_MATERIALS.add(mat)
        mid="real-"+mat
        if mat not in used_materials:
            model["materials"].append({"id":mid,"diffuse":[1,1,1],"specular":[1,1,1],"shininess":32,"textures":[
                {"id":mat+"-color","filename":mat+"-color.png","type":"DIFFUSE"},
                {"id":mat+"-surface","filename":mat+"-surface.png","type":"SPECULAR"},
                {"id":mat+"-normal","filename":mat+"-normal.png","type":"NORMAL"}]})
            used_materials.add(mat)
        for chunk_start in range(0,len(vertices),60000):
            source=vertices[chunk_start:chunk_start+60000]
            unique={}
            indices=[]
            for vertex in source:
                indices.append(unique.setdefault(vertex,len(unique)))
            cid=name+"-"+mat+("-flex-" if flexible else "-fixed-")+str(chunk_start//60000)
            model["meshes"].append({"id":cid,"attributes":["POSITION","NORMAL","TEXCOORD0"],"vertices":[x for v in unique for x in v],"parts":[{"id":cid,"type":"TRIANGLES","indices":indices}]})
            model["nodes"].append({"id":cid,"mesh":cid,"parts":[{"meshpartid":cid,"materialid":mid}]})
    path=OUT/(name+".g3dj")
    path.write_text(json.dumps(model,separators=(",",":"),allow_nan=False)+"\n",encoding="utf-8")
    assert triangles>100 and triangles<110000,(name,triangles)
    result={"asset":name,"triangles":triangles,"draw_calls":len(model["nodes"]),"bytes":path.stat().st_size,"sha256":hashlib.sha256(path.read_bytes()).hexdigest()}
    print("ASSET "+json.dumps(result),flush=True)
    return result


def main():
    global COLLECTION
    OUT.mkdir(parents=True,exist_ok=True)
    SOURCE.mkdir(parents=True,exist_ok=True)
    EVIDENCE.mkdir(parents=True,exist_ok=True)
    bpy.ops.wm.read_factory_settings(use_empty=True)
    for name,base,kind,rough,metal in (
        ("zinc",(.59,.63,.62),"steel",.43,1),
        ("steel",(.69,.72,.71),"steel",.29,1),("iron",(.22,.25,.25),"iron",.48,1),
        ("brass",(.67,.49,.24),"brass",.32,1),("wood",(.39,.25,.12),"wood",.62,0),
        ("crate-wood",(.48,.38,.25),"wood",.86,0),("bamboo",(.54,.43,.22),"bamboo",.57,0),
        ("cork",(.57,.43,.27),"cork",.88,0),("rope",(.57,.49,.34),"canvas",.87,0),
        ("canvas",(.24,.31,.26),"canvas",.90,0),("webbing",(.62,.27,.10),"webbing",.84,0),
        ("thread",(.47,.43,.32),"plain",.87,0),("rubber",(.055,.065,.065),"plain",.86,0),
        ("carbon",(.055,.065,.070),"carbon",.30,.15),("blue-paint",(.10,.24,.30),"plain",.36,.05),
        ("line",(.73,.77,.69),"plain",.24,0),("fin",(.30,.34,.28),"plain",.44,0),
        ("eye",(.025,.033,.032),"plain",.14,0),("iris",(.43,.37,.19),"plain",.24,.2),
        ("gill",(.16,.19,.17),"plain",.62,0),("rock",(.36,.39,.35),"rock",.92,0)):
        material(name,base,kind,rough,metal)
    colors=((.70,.76,.73),(.47,.66,.56),(.73,.61,.33),(.53,.66,.74),(.68,.73,.64),(.40,.58,.63),(.73,.40,.31))
    for i,color in enumerate(colors):
        material("fish-"+str(i),color,"fish",.32,.35,1024,i)
        material("fish-fin-"+str(i),tuple(c*.65 for c in color),"fin",.52,0)
    material("shark",(.43,.48,.49),"fish",.53,0,1024)
    builders=[("bucket",bucket),("hammer",hammer),("spear",spear)]
    builders += [("rod-"+str(i),lambda i=i:rod(i)) for i in range(3)]
    builders += [("crate",crate),("equipment-bag",bag)]
    builders += [("fish-"+str(i),lambda i=i:fish(i)) for i in range(7)]
    builders += [("shark",shark),("shark-tail",lambda:shark(True)),("islands",islands)]
    results=[]
    for name,build in builders:
        COLLECTION=bpy.data.collections.new(name)
        bpy.context.scene.collection.children.link(COLLECTION)
        build()
        results.append(export_asset(name))
    for name in MATERIALS.keys()-USED_MATERIALS:
        for suffix in ("color","surface","normal"):
            (OUT/f"{name}-{suffix}.png").unlink()
    for mat in list(bpy.data.materials):
        if mat.users==0:
            bpy.data.materials.remove(mat)
    for image in bpy.data.images:
        if image.source=="FILE" and image.users:
            image.pack()
    bpy.context.preferences.filepaths.save_version=0
    for child in bpy.context.view_layer.layer_collection.children:
        child.hide_viewport=child.name!="bucket"
    bpy.ops.wm.save_as_mainfile(filepath=str(SOURCE/"fishing-assets.blend"))
    (EVIDENCE/"asset-audit.json").write_text(json.dumps(results,indent=2)+"\n",encoding="utf-8")
    print("RESULT "+json.dumps({"assets":len(results),"triangles":sum(r["triangles"] for r in results),"source":str(SOURCE/"fishing-assets.blend")}),flush=True)
    from build_viewmodels import main as build_viewmodels
    build_viewmodels()


if __name__=="__main__":
    main()
