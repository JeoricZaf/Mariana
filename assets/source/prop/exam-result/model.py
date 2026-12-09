"""Build the framed Board Exam Results printout (one `Framed` collection) and save exam-result.blend.

  "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/exam-result/model.py

Blender +X is the print's front (runtime +Z); the sheet is centred at the origin, 0.26 m wide (Blender Y) and
0.35 m tall (Blender Z). The back of the frame sits 0.017 m behind the origin, against the wall.
"""
from pathlib import Path

import bpy

HERE = Path(__file__).resolve().parent
SHEET_W, SHEET_H = .26, .35
FRAME_W, FRAME_H, FRAME_D, RAIL = .29, .38, .022, .016


def material(name, color, roughness, texture=None):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    shader = mat.node_tree.nodes["Principled BSDF"]
    shader.inputs["Base Color"].default_value = (*color, 1)
    shader.inputs["Roughness"].default_value = roughness
    if texture:
        node = mat.node_tree.nodes.new("ShaderNodeTexImage")
        node.image = bpy.data.images.load(str(HERE / "textures" / texture))
        mat.node_tree.links.new(node.outputs["Color"], shader.inputs["Base Color"])
    return mat


def box(group, name, mat, center, size):
    bpy.ops.mesh.primitive_cube_add(size=1, location=center)
    obj = bpy.context.object
    for old in list(obj.users_collection):
        old.objects.unlink(obj)
    group.objects.link(obj)
    obj.name = name
    obj.scale = size
    obj.data.materials.append(mat)
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    return obj


def sheet(group, mat):
    """The printed sheet as a single quad just behind the frame's front lip, UVs covering the whole print."""
    x = .0005
    hw, hh = SHEET_W / 2, SHEET_H / 2
    mesh = bpy.data.meshes.new("Result sheet")
    mesh.from_pydata([(x, -hw, -hh), (x, hw, -hh), (x, hw, hh), (x, -hw, hh)], [], [(0, 1, 2, 3)])
    uv = mesh.uv_layers.new()
    for loop, coord in zip(mesh.loops, ((0, 0), (1, 0), (1, 1), (0, 1))):
        uv.uv[loop.index].vector = coord
    obj = bpy.data.objects.new("Result sheet", mesh)
    group.objects.link(obj)
    obj.data.materials.append(mat)
    return obj


if __name__ == "__main__":
    bpy.ops.wm.read_factory_settings(use_empty=True)
    group = bpy.data.collections.new("Framed")
    bpy.context.scene.collection.children.link(group)
    wood = material("Dark narra frame", (.16, .085, .045), .55)
    backing = material("Hardboard backing", (.42, .36, .27), .9)
    printed = material("Printed result", (1, 1, 1), .78, "result-color.png")
    back_x = -FRAME_D + .005
    box(group, "Backing board", backing, (back_x + .004, 0, 0), (.006, FRAME_W - .012, FRAME_H - .012))  # 1 mm off the wall
    sheet(group, printed)
    lip = .006  # the rails stand proud of the print
    cx = (lip + back_x) / 2
    depth = lip - back_x
    hw, hh = FRAME_W / 2, FRAME_H / 2
    box(group, "Frame top", wood, (cx, 0, hh - RAIL / 2), (depth, FRAME_W, RAIL))
    box(group, "Frame bottom", wood, (cx, 0, -hh + RAIL / 2), (depth, FRAME_W, RAIL))
    box(group, "Frame left", wood, (cx, -hw + RAIL / 2, 0), (depth, RAIL, FRAME_H - 2 * RAIL))
    box(group, "Frame right", wood, (cx, hw - RAIL / 2, 0), (depth, RAIL, FRAME_H - 2 * RAIL))
    bpy.context.preferences.filepaths.save_version = 0
    bpy.ops.wm.save_as_mainfile(filepath=str(HERE / "exam-result.blend"), compress=True)
