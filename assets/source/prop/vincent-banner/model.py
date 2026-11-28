"""Generate the two editable static banner collections and an optional table review."""
from pathlib import Path
import math
import sys

import bpy
from mathutils import Vector

HERE = Path(__file__).resolve().parent
WIDTH, HEIGHT = 2.77, .34


def collection(name):
    result = bpy.data.collections.new(name)
    bpy.context.scene.collection.children.link(result)
    return result


def material(name, color, roughness=.8, metal=0, texture=None):
    result = bpy.data.materials.new(name)
    result.use_nodes = True
    shader = result.node_tree.nodes["Principled BSDF"]
    shader.inputs["Base Color"].default_value = (*color, 1)
    shader.inputs["Roughness"].default_value = roughness
    shader.inputs["Metallic"].default_value = metal
    if texture:
        node = result.node_tree.nodes.new("ShaderNodeTexImage")
        node.image = bpy.data.images.load(str(HERE / "textures" / texture))
        result.node_tree.links.new(node.outputs["Color"], shader.inputs["Base Color"])
    return result


def surface(name, group, mat, shape, uv, columns=64, rows=12):
    vertices, faces, coords = [], [], []
    for r in range(rows + 1):
        for c in range(columns + 1):
            u, v = c / columns, r / rows
            vertices.append(shape(u, v))
            coords.append(uv(u, v))
            if c < columns and r < rows:
                i = r * (columns + 1) + c
                face = (i, i + columns + 1, i + columns + 2, i + 1)
                faces.append(face)
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(vertices, [], faces)
    mesh.update()
    uv_layer = mesh.uv_layers.new()
    for loop in mesh.loops:
        uv_layer.uv[loop.index].vector = coords[loop.vertex_index]
    for poly in mesh.polygons:
        poly.use_smooth = True
    obj = bpy.data.objects.new(name, mesh)
    group.objects.link(obj)
    obj.data.materials.append(mat)
    layer = obj.modifiers.new("Woven sheet thickness", "SOLIDIFY")
    layer.thickness = .0013
    return obj


def place(obj, group, name, mat):
    for old in list(obj.users_collection):
        old.objects.unlink(obj)
    group.objects.link(obj)
    obj.name = name
    obj.data.materials.append(mat)
    return obj


def cylinder(group, name, mat, radius, start, end, vertices=20):
    start, end = Vector(start), Vector(end)
    vec = end - start
    bpy.ops.mesh.primitive_cylinder_add(vertices=vertices, radius=radius, depth=vec.length,
                                      location=(start + end) / 2)
    obj = place(bpy.context.object, group, name, mat)
    obj.rotation_euler = vec.to_track_quat("Z", "Y").to_euler()
    return obj


def box(group, name, mat, location, dimensions):
    bpy.ops.mesh.primitive_cube_add(size=1, location=location)
    obj = place(bpy.context.object, group, name, mat)
    obj.scale = dimensions
    return obj


def hanging(u, v):
    x = (u - .5) * WIDTH
    sag = -.012 * math.sin(math.pi * u) ** 2
    hems = abs(2 * v - 1) ** 4
    ripple = .0035 * math.sin(13 * math.pi * u + v * 2)
    return (.004 + ripple + hems * .006, x, (.5 - v) * HEIGHT + sag)


def finished(group, mat, brass, twine):
    surface("Hanging tarp", group, mat, hanging, lambda u, v: (u, 1 - v))
    for side in (-1, 1):
        for top in (-1, 1):
            u = .016 if side < 0 else .984
            front, across, z = hanging(u, .071 if top > 0 else .929)
            bpy.ops.mesh.primitive_torus_add(major_segments=18, minor_segments=8,
                                           major_radius=.009, minor_radius=.0025,
                                           location=(front + .001, across, z),
                                           rotation=(0, math.pi / 2, 0))
            place(bpy.context.object, group, "Brass eyelet", brass)
            tie = (front - .016, across + side * .067, z + top * .022)
            cylinder(group, "Tarp tie", twine, .0028, (front + .006, across, z), tie, 8)


def half_painted(group, plain, painted, brass, jar, ivory, wood):
    # One full-width section is visible. The rest doubles back underneath it.
    span = .96 / WIDTH
    start = .153
    for layer in range(3):
        lift = .0045 + layer * .0045

        def fold(u, v):
            curl = .009 * math.exp(-u / .045) + .012 * math.exp((u - 1) / .043)
            ripple = .0026 * math.sin(13 * u + 4 * v) * (.5 + abs(v - .5))
            return ((v - .5) * HEIGHT, (u - .5) * .96, lift + curl + ripple)

        if layer == 2:
            uv = lambda u, v: (start + span * u, 1 - v)
        else:
            uv = lambda u, v: (1 - span * u, 1 - v)
        surface("Folded tarp" if layer < 2 else "Paint in progress", group,
                plain if layer < 2 else painted, fold, uv)

    cylinder(group, "Paint jar", jar, .036, (.235, .29, .002), (.235, .29, .078))
    cylinder(group, "Jar rim", wood, .037, (.235, .29, .075), (.235, .29, .082))
    cylinder(group, "Open cream paint", ivory, .030, (.235, .29, .082), (.235, .29, .083))
    cylinder(group, "Brush handle", wood, .005, (.229, -.08, .012), (.203, .085, .014), 12)
    cylinder(group, "Brush ferrule", brass, .006, (.203, .085, .014), (.199, .112, .011), 12)
    cylinder(group, "Painted brush tip", ivory, .006, (.199, .112, .011), (.199, .132, .007), 12)


def review(output):
    scene = bpy.context.scene
    for obj in bpy.data.collections["Finished"].objects:
        obj.hide_render = True
    floor = collection("Review only")
    table = material("Table timber", (.27, .146, .074))
    room = material("Room", (.163, .17, .14))
    box(floor, "Dining table", table, (0, 0, -.032), (.66, 1.04, .064))
    box(floor, "Floor", room, (0, 0, -.88), (5, 5, .04))
    box(floor, "Wall", table, (-.93, 0, .5), (.035, 4, 3))
    for x in (-.28, .28):
        for y in (-.45, .45):
            box(floor, "Table leg", table, (x, y, -.44), (.06, .06, .81))
    bpy.ops.object.camera_add(location=(.79, -.22, .79))
    camera = bpy.context.object
    camera.rotation_euler = (Vector((.03, .035, 0)) - camera.location).to_track_quat("-Z", "Y").to_euler()
    camera.data.lens = 31
    scene.camera = camera
    bpy.ops.object.light_add(type="AREA", location=(.82, -.28, 1.65))
    light = bpy.context.object
    light.rotation_euler = (-light.location).to_track_quat("-Z", "Y").to_euler()
    light.data.energy = 200
    light.data.color = (1, .82, .57)
    light.data.shape = "DISK"
    light.data.size = 1.1
    scene.world = bpy.data.worlds.new("Pre-dawn ambient")
    scene.world.use_nodes = True
    scene.world.node_tree.nodes["Background"].inputs["Color"].default_value = (.095, .16, .24, 1)
    scene.render.engine = "CYCLES"
    scene.cycles.samples = 16
    scene.cycles.use_denoising = True
    scene.render.resolution_x = 1100
    scene.render.resolution_y = 730
    scene.render.resolution_percentage = 100
    scene.render.filepath = str(output)
    bpy.ops.render.render(write_still=True)


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:]
    bpy.ops.wm.read_factory_settings(use_empty=True)
    plain = material("Navy tarp", (1, 1, 1), texture="tarp-color.png")
    painted = material("Painted tarp", (1, 1, 1), texture="tarp-painted-color.png")
    brass = material("Dull brass", (.38, .25, .09), .52, .73)
    finished(collection("Finished"), plain, brass, material("Abaca ties", (.45, .34, .19)))
    group = collection("Half-painted")
    half_painted(group, plain, painted, brass, material("Paint jar", (.25, .35, .33), .4),
                 material("Cream paint", (1, .871, .651)), material("Brush wood", (.22, .085, .039)))
    bpy.context.preferences.filepaths.save_version = 0
    bpy.ops.wm.save_as_mainfile(filepath=str(HERE / "vincent-banner.blend"), compress=True)
    if args:
        review(Path(args[0]).resolve())
