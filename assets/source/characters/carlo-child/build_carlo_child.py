"""Build Day 1 Carlo from the checked-in Vincent bind mesh and rig.

Run with Blender 5.2 in background mode. Pass -- --out-dir <dir> to stage the
blend and its packed PNGs somewhere other than this source directory.
"""
import argparse
import math
from pathlib import Path
import struct
import sys
import zlib

import bpy
from mathutils import Matrix, Vector
from mathutils.bvhtree import BVHTree
import numpy as np


SOURCE = Path(__file__).resolve().parent
VINCENT = SOURCE.parent / "vincent-child" / "vincent-child.blend"
NAME = "carlo-child"
POSE = "family-portrait"
# Preserve the foot and face proportions while putting most of the growth
# into the legs, waist and shoulders.
VINCENT_Z = (0, .065, .303, .542, .685, .815, .886, .952, 1.07)
CARLO_Z = (0, .069, .359, .634, .812, .963, 1.037, 1.108, 1.235)
PARTS = {
    "Skin": "skin",
    "low-poly": "eyes",
    "eyebrow001": "brows",
    "elvs_crude_t-shirt_male": "shirt",
    "elvs_male_trouser_short_2": "shorts",
    "elvs_male_flip_flop_sandals1": "sandals",
}
FACE_BONES = ("jaw", "lip_", "mouth_corner", "cheek_", "eye_", "eyelid", "brow_")


def smooth(low, high, value):
    t = min(max((value - low) / (high - low), 0.0), 1.0)
    return t * t * (3 - 2 * t)


def reshape(point, floor):
    x, y, z = point
    abs_x = abs(x)
    torso = smooth(.52, .70, z) * (1 - smooth(.87, .94, z))
    arm = torso * smooth(.09, .24, abs_x)
    new_x = x * (1.025 + .035 * torso + .115 * arm)
    new_y = y * (1.035 + .085 * arm)
    new_z = float(np.interp(z, VINCENT_Z, CARLO_Z)) - floor

    # Bring in the lower cheek and give the bridge more definition. The
    # eye sockets stay at their original scale and the lips stay at rest.
    front = smooth(-.065, -.095, y)
    cheek = math.exp(-((z - .948) / .020) ** 2 - ((abs_x - .041) / .016) ** 2)
    bridge = math.exp(-((z - .971) / .013) ** 2 - (x / .010) ** 2)
    new_x -= x * .050 * cheek * front
    new_y -= .0024 * bridge * front
    # Bring the lips together around the inherited mouth line.
    mouth = .932 - .002 * smooth(0, .016, abs_x)
    lip = (1 - smooth(.014, .024, abs_x)) * smooth(-.092, -.105, y)
    new_z -= .86 * (z - mouth) * lip * (1 - smooth(.003, .010, abs(z - mouth)))
    return Vector((new_x, new_y, new_z))


def reshape_rig(arm, meshes):
    sole = min(v.co.z for v in bpy.data.objects["elvs_male_flip_flop_sandals1"].data.vertices)
    floor = float(np.interp(sole, VINCENT_Z, CARLO_Z))
    hierarchy = {bone.name: bone.parent and bone.parent.name for bone in arm.data.bones}
    bpy.context.view_layer.objects.active = arm
    bpy.ops.object.mode_set(mode="EDIT")
    bones = list(arm.data.edit_bones)
    rest = [(bone.head.copy(), bone.tail.copy(), bone.z_axis.copy()) for bone in bones]
    connected = [bone for bone in bones if bone.use_connect]
    for bone in connected:
        bone.use_connect = False
    for bone, (head, tail, up) in zip(bones, rest):
        bone.head = reshape(head, floor)
        bone.tail = reshape(tail, floor)
        bone.align_roll(up)
    for bone in connected:
        bone.use_connect = True
    bpy.ops.object.mode_set(mode="OBJECT")
    assert hierarchy == {bone.name: bone.parent and bone.parent.name for bone in arm.data.bones}

    for obj in meshes:
        # Anisotropic shaping invalidates the base mesh's custom split normals.
        if obj.data.has_custom_normals:
            bpy.context.view_layer.objects.active = obj
            bpy.ops.mesh.customdata_custom_splitnormals_clear()
        for vertex in obj.data.vertices:
            x = vertex.co.x
            vertex.co = reshape(vertex.co, floor)
            if obj.name == "eyebrow001":
                # Flatter inner brow and longer tapered ends.
                vertex.co.x *= 1.055
                vertex.co.z += .0020 * (1 - smooth(.018, .045, abs(x)))
                vertex.co.y -= .0010
        obj.data.update()


def write_png(path, pixels):
    height, width, channels = pixels.shape

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))

    header = struct.pack(">IIBBBBB", width, height, 8, {3: 2, 4: 6}[channels], 0, 0, 0)
    rows = b"".join(b"\x00" + row.tobytes() for row in pixels)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header)
                     + chunk(b"IDAT", zlib.compress(rows, 7)) + chunk(b"IEND", b""))


def load_map(path, linear=False):
    image = bpy.data.images.load(str(path))
    image.colorspace_settings.name = "Non-Color" if linear else "sRGB"
    image.pack()
    image.filepath = "//" + path.name
    return image


def write_base_map(node, part, directory):
    original = node.image
    kind = next((kind for kind in ("normal", "surface") if original.name.endswith(f"-{kind}.png")), "color")
    path = directory / f"{NAME}-{part}-{kind}.png"
    tint = {"skin": (.96, .927, .891), "shorts": (1.41, 1.19, .85)}
    if kind == "color" and part in tint:
        width, height = original.size
        pixels = np.empty(width * height * 4, dtype=np.float32)
        original.pixels.foreach_get(pixels)
        pixels = pixels.reshape(height, width, 4)[::-1, :, :3]
        colored = np.rint(np.clip(pixels * tint[part], 0, 1) * 255).astype(np.uint8)
        write_png(path, colored)
    elif part == "shirt" and kind == "color":
        return kind
    else:
        path.write_bytes(original.packed_file.data)
    node.image = load_map(path, linear=kind != "color")
    return kind


def paint_shirt(shirt, node, directory):
    """Lay the chest bands horizontally through the body and both sleeves."""
    mesh = shirt.data
    mesh.uv_layers.new(name="Chest stripes", do_init=False)
    base_uv = mesh.uv_layers["UVMap"].data
    stripe_uv = mesh.uv_layers["Chest stripes"].data
    for loop in mesh.loops:
        z = mesh.vertices[loop.vertex_index].co.z
        stripe_uv[loop.index].uv = (base_uv[loop.index].uv.x, z)
    mesh.uv_layers.active = mesh.uv_layers["UVMap"]

    size = 1024
    rng = np.random.default_rng(70)
    y, x = np.mgrid[:size, :size] / size
    z = 1 - y
    color = np.broadcast_to(np.array([66., 113., 105.]), (size, size, 3)).copy()
    band = ((.864 < z) & (z < .882)) | ((.891 < z) & (z < .900))
    color[band] = (169, 171, 138)
    weave = 1.1 * np.sin(x * 2 * np.pi * 183) * np.cos(y * 2 * np.pi * 211)
    fade = 4.6 * np.cos(x * 2 * np.pi * 3 + y * 8) + 2.5 * np.sin(y * 64 - x * 12)
    color += (weave + fade + rng.normal(0, 1.5, (size, size)))[:, :, None]
    path = directory / f"{NAME}-shirt-color.png"
    write_png(path, color.astype(np.uint8))
    node.image = load_map(path)
    tree = shirt.active_material.node_tree
    source = tree.nodes.new("ShaderNodeUVMap")
    source.uv_map = "Chest stripes"
    source.location = (node.location.x - 200, node.location.y)
    tree.links.new(source.outputs["UV"], node.inputs["Vector"])


def prepare_materials(directory, objects):
    for obj, part in objects.items():
        material = obj.active_material
        material.name = f"{NAME}-{part}"
        for node in list(material.node_tree.nodes):
            if node.type == "TEX_IMAGE":
                kind = write_base_map(node, part, directory)
                if part == "shirt" and kind == "color":
                    paint_shirt(obj, node, directory)


def hair_material(directory):
    material = bpy.data.materials.new(f"{NAME}-hair")
    material.diffuse_color = (.032, .023, .019, 1)
    tree = material.node_tree
    bsdf = tree.nodes.get("Principled BSDF")
    bsdf.inputs["Specular IOR Level"].default_value = .22

    size = 512
    rng = np.random.default_rng(23)
    y, x = np.mgrid[:size, :size] / size
    phase = 2 * np.pi * (x * 109 + .32 * np.sin(y * 10 + x * 2 * np.pi))
    strands = 4 * np.cos(phase) + 2 * np.sin(2 * np.pi * x * 37 + 15 * y)
    grain = rng.normal(0, 1.25, (size, size))
    color = np.clip(np.array([44, 33, 28]) + (strands + grain)[:, :, None], 0, 255)
    surface = np.stack((165 + 7 * np.cos(phase), np.zeros_like(x), np.full_like(x, 255)), axis=2)
    normal = np.stack((128 + 14 * np.sin(phase), 128 + 3 * np.cos(phase), np.full_like(x, 254)), axis=2)

    for index, (kind, pixels) in enumerate((("color", color), ("surface", surface), ("normal", normal))):
        path = directory / f"{NAME}-hair-{kind}.png"
        write_png(path, pixels.astype(np.uint8))
        node = tree.nodes.new("ShaderNodeTexImage")
        node.label = kind.title()
        node.location = (-570, 300 - index * 300)
        node.image = load_map(path, linear=kind != "color")
        output = node.outputs["Color"]
        if kind == "color":
            tree.links.new(output, bsdf.inputs["Base Color"])
        elif kind == "surface":
            separate = tree.nodes.new("ShaderNodeSeparateColor")
            separate.location = (-300, 0)
            tree.links.new(output, separate.inputs["Color"])
            tree.links.new(separate.outputs["Red"], bsdf.inputs["Roughness"])
            tree.links.new(separate.outputs["Green"], bsdf.inputs["Metallic"])
        else:
            normal_map = tree.nodes.new("ShaderNodeNormalMap")
            normal_map.location = (-300, -300)
            normal_map.inputs["Strength"].default_value = .43
            tree.links.new(output, normal_map.inputs["Color"])
            tree.links.new(normal_map.outputs["Normal"], bsdf.inputs["Normal"])
    return material


def make_hair(arm, skin, material):
    """Fit a tapered scalp shell, with a low part and locks swept across it."""
    body = BVHTree.FromPolygons([v.co for v in skin.data.vertices], [p.vertices[:] for p in skin.data.polygons])
    center = Vector((0, -.027, 1.151))
    segments, rings = 120, 40
    vertices, faces = [], []
    for row in range(rings + 1):
        t = row / rings
        for column in range(segments):
            angle = column * math.tau / segments
            front = math.cos(angle)
            side = math.sin(angle)
            # Higher over the ears, lower to the rear. One temple is exposed
            # where the fringe sweeps away from the part.
            edge = 1.34 - .17 * math.exp(-((abs(side) - .95) / .23) ** 2)
            edge += .79 * smooth(-.1, -.96, front)
            edge += .15 * math.exp(-((angle - 5.97) / .3) ** 2)
            edge -= .17 * math.exp(-((angle - .73) / .40) ** 2)
            edge += .015 * math.sin(angle * 17 + math.sin(angle * 7)) * smooth(-.5, .4, front)
            polar = .012 + t * edge
            direction = Vector((side * math.sin(polar), -front * math.sin(polar), math.cos(polar)))
            surface, _, _, _ = body.ray_cast(center + .28 * direction, -direction, .28)
            if surface is None:
                raise ValueError(f"Scalp fit missed the mesh at {row=}, {column=}")
            fade = smooth(1.0, .75, t)
            sweep = math.exp(-((surface.x - .019) / .056) ** 2 - ((surface.y + .053) / .066) ** 2)
            strand = math.cos(math.tau * (surface.x * 55 + surface.y * 29 + surface.y**2 * 120))
            thickness = .0009 + fade * (.0055 + .0165 * sweep + .0013 * sweep * strand)
            # Sink only the outer edge so the hairline meets the skin.
            thickness -= .0015 * smooth(.98, 1.0, t)
            vertices.append(surface + direction * thickness)

    faces.append(tuple(range(segments)))
    for row in range(rings):
        for col in range(segments):
            a = row * segments + col
            b = row * segments + (col + 1) % segments
            faces.append((a, a + segments, b + segments, b))

    mesh = bpy.data.meshes.new("Swept hair")
    mesh.from_pydata(vertices, [], faces)
    mesh.update()
    hair = bpy.data.objects.new("Swept hair", mesh)
    bpy.context.scene.collection.objects.link(hair)
    hair.parent = arm
    mesh.materials.append(material)
    uv = mesh.uv_layers.new()
    for face in mesh.polygons:
        face.use_smooth = True
        for loop in face.loop_indices:
            vert = mesh.loops[loop].vertex_index
            u, v = (vert % segments) / segments, (vert // segments) / rings
            if face.index > 0 and (face.index - 1) % segments == segments - 1 and u == 0:
                u = 1.0
            uv.data[loop].uv = (u, 1 - v)
    hair.vertex_groups.new(name="head").add(list(range(len(vertices))), 1, "REPLACE")
    deform = hair.modifiers.new("Skin", "ARMATURE")
    deform.object = arm
    return hair


def bake_portrait(arm):
    """Keep the standing idle's foot plant and hand curl in a static Action."""
    arm.animation_data.action = bpy.data.actions["idle-subtle"]
    bpy.context.scene.frame_set(0)
    bpy.context.view_layer.update()
    standing = {bone.name: bone.matrix_basis.copy() for bone in arm.pose.bones}
    arm.animation_data.action = None
    for action in list(bpy.data.actions):
        bpy.data.actions.remove(action)
    for bone in arm.pose.bones:
        bone.matrix_basis = Matrix.Identity(4) if bone.name.startswith(FACE_BONES) else standing[bone.name]
    bpy.context.view_layer.update()

    # Keep a soft elbow and bring the forward hand down beside the shorts.
    targets = {
        "upperarm_l": (.25, -.03, -.97), "lowerarm_l": (.12, -.30, -.95),
        "upperarm_r": (-.27, -.09, -.96), "lowerarm_r": (-.06, -.21, -.97),
    }
    for name, direction in targets.items():
        bone = arm.pose.bones[name]
        swing = (bone.tail - bone.head).rotation_difference(Vector(direction).normalized())
        adjusted = swing.to_matrix().to_4x4() @ bone.matrix
        adjusted.translation = bone.head
        bone.matrix = adjusted
        bpy.context.view_layer.update()

    for bone in arm.pose.bones:
        if bone.name.startswith(FACE_BONES) or "_twist_" in bone.name:
            continue
        bone.keyframe_insert("rotation_quaternion", frame=0, group=bone.name)
        if bone.location.length > 1e-6:
            bone.keyframe_insert("location", frame=0, group=bone.name)
    action = arm.animation_data.action
    action.name = POSE
    action.use_fake_user = True
    arm.animation_data.action = None
    for bone in arm.pose.bones:
        bone.matrix_basis = Matrix.Identity(4)
    bpy.context.view_layer.update()


def bounds(meshes):
    depsgraph = bpy.context.evaluated_depsgraph_get()
    heights = [v.co.z for obj in meshes for v in obj.evaluated_get(depsgraph).data.vertices]
    return min(heights), max(heights)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out-dir", type=Path, default=SOURCE)
    args = parser.parse_args(sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else [])
    out = args.out_dir.resolve()
    out.mkdir(parents=True, exist_ok=True)
    bpy.ops.wm.open_mainfile(filepath=str(VINCENT))
    arm = bpy.data.objects["vincent-child"]
    before = bounds(arm.children)
    meshes = {bpy.data.objects[name]: part for name, part in PARTS.items()}
    bpy.data.objects.remove(bpy.data.objects["short01"], do_unlink=True)
    reshape_rig(arm, meshes)
    prepare_materials(out, meshes)
    hair = make_hair(arm, bpy.data.objects["Skin"], hair_material(out))
    bake_portrait(arm)
    arm.name = arm.data.name = NAME
    for obj, part in meshes.items():
        obj.name = part.title()
        obj.data.name = obj.name
    bpy.ops.outliner.orphans_purge(do_recursive=True)
    bpy.context.scene.unit_settings.system = "METRIC"
    bpy.context.scene.unit_settings.scale_length = 1.0

    low, high = bounds([*meshes, hair])
    height = high - low
    assert abs(low) < .0001, f"Sandal sole does not touch ground: {low:.6f}"
    assert 1.24 <= height <= 1.28, f"Unexpected Carlo height: {height:.6f}"
    assert len(arm.data.bones) == 78
    assert all(img.packed_file for img in bpy.data.images if img.source == "FILE")
    bpy.context.preferences.filepaths.save_version = 0
    bpy.ops.wm.save_as_mainfile(filepath=str(out / f"{NAME}.blend"), compress=True)
    print(f"T-pose height (sole to hair): Carlo {height:.5f} m, Vincent {before[1] - before[0]:.5f} m")


if __name__ == "__main__":
    main()
