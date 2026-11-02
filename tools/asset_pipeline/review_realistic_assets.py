"""Blender material, silhouette and mesh review of the locally authored asset set."""
from pathlib import Path
import json
import sys

import bpy
from mathutils import Vector

ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/"build/verification/2026-11-02-photoreal-assets/studio"
sys.path.insert(0,str(ROOT/".agents/skills/scenario-blender-expert/scripts"))
import bx_audit
import bx_review


def render(objects,name,engine="BLENDER_EEVEE",direction=(1,-1.6,.9)):
    scene=bpy.data.scenes.new("Asset review")
    for obj in objects:
        scene.collection.objects.link(obj)
    corners=[o.matrix_world@Vector(c) for o in objects for c in o.bound_box]
    lo=Vector(tuple(min(p[i] for p in corners) for i in range(3)))
    hi=Vector(tuple(max(p[i] for p in corners) for i in range(3)))
    center=(lo+hi)*.5
    extent=max(hi-lo)
    camera=bpy.data.objects.new("Review camera",bpy.data.cameras.new("Review camera"))
    scene.collection.objects.link(camera)
    camera.location=center+Vector(direction).normalized()*extent*2.8
    camera.rotation_euler=(center-camera.location).to_track_quat('-Z','Y').to_euler()
    camera.data.type="ORTHO"
    camera.data.ortho_scale=extent*1.25
    camera.data.clip_start=.001
    camera.data.clip_end=extent*20+10
    scene.camera=camera
    scene.world=bpy.data.worlds.new("Neutral studio")
    scene.world.use_nodes=True
    scene.world.node_tree.nodes.get("Background").inputs["Color"].default_value=(.24,.24,.24,1)
    scene.world.node_tree.nodes.get("Background").inputs["Strength"].default_value=.7
    scene.render.engine=engine
    scene.render.resolution_x=900
    scene.render.resolution_y=900
    scene.render.resolution_percentage=100
    scene.render.image_settings.file_format="PNG"
    scene.render.film_transparent=False
    scene.view_settings.view_transform="AgX"
    for label,offset,power,size in (("Key",(-1,-1.6,2.5),210,2.2),("Fill",(1.8,-.4,.8),65,2.6),("Rim",(.4,2,1.5),160,1.4)):
        light=bpy.data.lights.new(label,"AREA")
        light.energy=power*extent*extent
        light.shape="DISK"
        light.size=size*extent
        obj=bpy.data.objects.new(label,light)
        scene.collection.objects.link(obj)
        obj.location=center+Vector(offset)*extent
        obj.rotation_euler=(center-obj.location).to_track_quat('-Z','Y').to_euler()
    if engine=="CYCLES":
        scene.cycles.samples=32
        scene.cycles.use_denoising=True
        scene.cycles.max_bounces=3
    scene.render.filepath=str(OUT/(name+".png"))
    bpy.ops.render.render(write_still=True,scene=scene.name)
    for obj in list(scene.objects):
        if obj not in objects:
            bpy.data.objects.remove(obj,do_unlink=True)
    bpy.data.scenes.remove(scene)


def main():
    OUT.mkdir(parents=True,exist_ok=True)
    bpy.ops.wm.open_mainfile(filepath=str(ROOT/"assets/source/realistic/fishing-assets.blend"),load_ui=False,use_scripts=False)
    gates={}
    for collection in list(bpy.context.scene.collection.children):
        objects=list(collection.objects)
        if collection.name == "islands":
            groups=[[o] for o in objects]
            reports=[bx_audit.deliverable(group,profile="game") for group in groups]
            gates[collection.name]={"pass":all(r["pass"] for r in reports),"errors":[e for r in reports for e in r["errors"]],"warnings":[w for r in reports for w in r["warnings"]]}
        else:
            gates[collection.name]=bx_audit.deliverable(objects,profile="game")
        print("GATE",collection.name,"errors",len(gates[collection.name]["errors"]),"warnings",len(gates[collection.name]["warnings"]),flush=True)
    (OUT/"delivery-gates.json").write_text(json.dumps(gates,indent=2,default=str)+"\n",encoding="utf-8")
    for name in ("bucket","hammer","spear","rod-2","equipment-bag","crate","fish-2","fish-6","shark"):
        render(list(bpy.data.collections[name].objects),name)
    render([list(bpy.data.collections["islands"].objects)[0]],"limestone-island")
    print("RESULT",json.dumps({"output":str(OUT),"gate_errors":{k:len(v["errors"]) for k,v in gates.items()}}),flush=True)


if __name__=="__main__":
    main()
