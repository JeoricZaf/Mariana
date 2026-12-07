"""Save a packed .blend that plays a retargeted GLB on a ground plane. Press Space to play.

Run: blender --background --python create_preview.py -- --input result.glb --out "Preview.blend" --title "Augustin Dock Idle" [--segments segments.json]
"""
import argparse
import json
import sys
from pathlib import Path

import bpy
from mathutils import Vector

sys.path.insert(0, str(Path(__file__).resolve().parent))
from retarget import load_asset, motion_action

parser = argparse.ArgumentParser()
parser.add_argument("--input", type=Path, required=True)
parser.add_argument("--out", type=Path, required=True)
parser.add_argument("--title", default="Animation preview")
parser.add_argument("--segments", type=Path, help="compose.py segments.json; adds timeline markers")
parser.add_argument("--fps", type=int, default=30)
args = parser.parse_args(sys.argv[sys.argv.index("--") + 1:])

bpy.ops.wm.read_factory_settings(use_empty=False)
scene = bpy.context.scene
for obj in tuple(scene.objects):
    bpy.data.objects.remove(obj, do_unlink=True)

scene.render.fps = args.fps
load_asset(args.input)
rig = next(obj for obj in scene.objects if obj.type == "ARMATURE")
action, _ = motion_action(rig)
start, end = map(round, action.frame_range)
scene.name = args.title
scene.frame_start, scene.frame_end = start, end
scene.frame_set(start)
if args.segments:
    for marker in json.loads(args.segments.read_text(encoding="utf-8-sig"))["markers"]:
        scene.timeline_markers.new(marker["name"], frame=marker["frame"])
scene.sync_mode = "FRAME_DROP"

bpy.ops.mesh.primitive_plane_add(size=200)
floor = bpy.context.object
floor.name = "Ground reference"
material = bpy.data.materials.new("Ground reference")
material.diffuse_color = (0.18, 0.23, 0.26, 1)
material.use_nodes = True
material.node_tree.nodes.get("Principled BSDF").inputs["Base Color"].default_value = material.diffuse_color
floor.data.materials.append(material)
floor.hide_select = True

bpy.ops.object.select_all(action="DESELECT")
bpy.context.view_layer.objects.active = rig
# In --background there is no window; set up the saved layout screen instead.
window = bpy.context.window
screen = window.screen if window else bpy.data.screens.get("Layout")
for area in screen.areas if screen else ():
    if area.type == "VIEW_3D":
        space = area.spaces.active
        space.overlay.show_overlays = False
        space.show_gizmo = False
        space.shading.type = "MATERIAL"
        space.shading.use_scene_world = False
        space.clip_end = 150
        region = space.region_3d
        region.view_location = (0, 0, .85)
        region.view_distance = 3.5
        region.view_rotation = (-Vector((2.4, -4.8, .66))).to_track_quat("-Z", "Y")
        region.view_perspective = "ORTHO"
    elif area.type == "DOPESHEET_EDITOR":
        area.spaces.active.show_region_ui = False
        if window:
            with bpy.context.temp_override(window=window, area=area,
                                           region=next(r for r in area.regions if r.type == "WINDOW")):
                bpy.ops.action.view_all()

bpy.ops.file.pack_all()
bpy.ops.wm.save_as_mainfile(filepath=str(args.out.resolve()))
