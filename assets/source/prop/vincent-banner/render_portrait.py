"""Render Vincent's graduation portrait for the tarpaulin from his editable toga outfit.

  "<blender>" --background --factory-startup --python-exit-code 1 \
      --python assets/source/prop/vincent-banner/render_portrait.py

Opens assets/source/characters/vincent/vincent-toga.blend (never saved), holds idle-subtle frame 0 with the
mouth, jaw and lids at rest, and writes textures/vincent-portrait.png: a chest-up three-quarter studio portrait
on a transparent background, the way a photo studio's cut-out appears on a printed tarpaulin.
"""
import math
from pathlib import Path

import bpy
from mathutils import Vector

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
bpy.ops.wm.open_mainfile(filepath=str(ROOT / "assets/source/characters/vincent/vincent-toga.blend"))
scene = bpy.context.scene
rig = bpy.data.objects["vincent"]
rig.animation_data.action = bpy.data.actions["idle-subtle"]
scene.frame_set(0)
rig.animation_data.action = None  # hold the evaluated frame so render time cannot re-key the face
for bone in rig.pose.bones:
    if bone.name.startswith(("jaw", "lip_", "mouth", "cheek_", "brow_")):
        bone.matrix_basis.identity()
rig.pose.bones["head"].rotation_mode = "XYZ"
rig.pose.bones["head"].rotation_euler = (math.radians(-3), 0, math.radians(-5))  # chin level, toward the lens
for obj in list(scene.objects):
    if obj.type in {"CAMERA", "LIGHT"}:
        bpy.data.objects.remove(obj)
bpy.context.view_layer.update()

head = rig.matrix_world @ rig.pose.bones["head"].head
target = head + Vector((0, 0, -.06))


def aim(obj, at):
    obj.rotation_euler = (at - obj.location).to_track_quat("-Z", "Y").to_euler()


bpy.ops.object.camera_add(location=head + Vector((-.62, -1.42, .02)))
camera = scene.camera = bpy.context.object
camera.data.lens = 85
camera.data.dof.use_dof = False
aim(camera, target)


def light(name, location, energy, size, color):
    bpy.ops.object.light_add(type="AREA", location=head + Vector(location))
    obj = bpy.context.object
    obj.name = name
    obj.data.energy, obj.data.size, obj.data.color = energy, size, color
    obj.data.shape = "DISK"
    aim(obj, head)


light("Key softbox", (-.95, -1.05, .55), 95, 1.3, (1.0, .93, .84))
light("Fill card", (1.05, -.9, .05), 28, 1.6, (.88, .92, 1.0))
light("Gold rim", (.55, .85, .55), 70, .7, (1.0, .80, .48))
light("Hair light", (-.2, .4, 1.1), 30, .5, (1.0, .95, .88))
scene.world = bpy.data.worlds.new("Studio")
scene.world.use_nodes = True
scene.world.node_tree.nodes["Background"].inputs["Color"].default_value = (.05, .06, .09, 1)
scene.world.node_tree.nodes["Background"].inputs["Strength"].default_value = .6
scene.render.engine = "CYCLES"
scene.cycles.samples = 96
scene.cycles.use_denoising = True
scene.render.film_transparent = True
scene.view_settings.view_transform = "AgX"
scene.view_settings.look = "AgX - Medium High Contrast"
scene.render.resolution_x, scene.render.resolution_y = 900, 1100
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = "PNG"
scene.render.image_settings.color_mode = "RGBA"
scene.render.filepath = str(HERE / "textures/vincent-portrait.png")
bpy.ops.render.render(write_still=True)
