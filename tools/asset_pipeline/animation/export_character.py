"""Pack verified animation-pipeline GLBs into LibGDX's skinned G3DJ format.

Run with Blender, following its -- separator:
  --body mannequin.blend --output mannequin.g3dj walk/result.glb idle/result.glb
"""
import argparse
import json
import math
import sys
from pathlib import Path

import bpy
from mathutils import Matrix

sys.path.insert(0, str(Path(__file__).resolve().parent))
from invariants import bone_name, facial_bone
from retarget import action_curves, check_rigid_pose, curve_bone, load_asset, motion_action, rest_local, rig_meshes, scene_frame

# The flat-colour LibGDX shader uses the default joint palette size.
PALETTE_SIZE = 12
AXES = Matrix.Rotation(math.pi, 4, "Y") @ Matrix.Rotation(-math.pi / 2, 4, "X")
INVERSE_AXES = AXES.inverted()


def values(vector):
    return [round(float(value), 6) for value in vector]


def transform(matrix):
    translation, rotation, scale = (AXES @ matrix @ INVERSE_AXES).decompose()
    return {"translation": values(translation), "rotation": values((rotation.x, rotation.y, rotation.z, rotation.w)),
            "scale": values(scale)}


def pose_transform(bone):
    return transform(bone.parent.matrix.inverted() @ bone.matrix if bone.parent else bone.matrix)


def open_rig(path):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.context.scene.render.fps = 30
    load_asset(path)
    scene = bpy.context.scene
    rig, = [obj for obj in scene.objects if obj.type == "ARMATURE"]
    if any(abs(value - expected) > 1e-5
           for row, unit in zip(rig.matrix_world, Matrix.Identity(4)) for value, expected in zip(row, unit)):
        raise ValueError(f"Apply the armature object transform before export: {path}")
    return scene, rig


def split_parts(mesh, weights):
    """Keep each triangle intact while respecting the shader's joint limit."""
    groups = []
    for triangle in mesh.loop_triangles:
        used = {bone for vertex in triangle.vertices for bone, _ in weights[vertex]}
        for material, palette, triangles in groups:
            if material == triangle.material_index and len(palette | used) <= PALETTE_SIZE:
                palette.update(used)
                triangles.append(triangle)
                break
        else:
            groups.append((triangle.material_index, used, [triangle]))
    return groups


def mesh_parts(obj, rig):
    mesh = obj.data
    mesh.calc_loop_triangles()
    normal_axes = (AXES @ obj.matrix_world).to_3x3().inverted().transposed()
    position_axes = AXES @ obj.matrix_world
    normals = mesh.corner_normals
    weights = []
    for vertex in mesh.vertices:
        influences = [(obj.vertex_groups[group.group].name, group.weight) for group in vertex.groups if group.weight > 0]
        if not 1 <= len(influences) <= 4 or any(name not in rig.data.bones for name, _ in influences):
            raise ValueError(f"Invalid skin weights on {obj.name} vertex {vertex.index}")
        total = sum(weight for _, weight in influences)
        weights.append([(bone, weight / total) for bone, weight in influences])
    for index, (material, bones, triangles) in enumerate(split_parts(mesh, weights)):
        name = f"{obj.name}-{index}"
        palette = {bone: slot for slot, bone in enumerate(sorted(bones))}
        vertices, indices, seen = [], [], {}
        for triangle in triangles:
            for loop in triangle.loops:
                vertex = mesh.loops[loop].vertex_index
                normal = values((normal_axes @ normals[loop].vector).normalized())
                key = vertex, *normal
                if key not in seen:
                    seen[key] = len(seen)
                    vertices.extend(values(position_axes @ mesh.vertices[vertex].co))
                    vertices.extend(normal)
                    skin = [(palette[bone], weight) for bone, weight in weights[vertex]]
                    for slot, weight in skin + [(0, 0)] * (4 - len(skin)):
                        vertices.extend((slot, round(weight, 7)))
                indices.append(seen[key])
        if len(seen) > 32767:
            raise ValueError(f"Too many vertices in {name}")
        attributes = ["POSITION", "NORMAL", *(f"BLENDWEIGHT{i}" for i in range(4))]
        yield ({"attributes": attributes, "vertices": vertices,
                "parts": [{"id": name, "type": "TRIANGLES", "indices": indices}]},
               {"id": name, "parts": [{"meshpartid": name, "materialid": mesh.materials[material].name,
                "bones": [{"node": bone, **transform(rig.data.bones[bone].matrix_local)} for bone in palette]}]})


def bone_node(bone):
    local = bone.parent.matrix_local.inverted() @ bone.matrix_local if bone.parent else bone.matrix_local
    return {"id": bone.name, **transform(local), "children": [bone_node(child) for child in bone.children]}


def export_clip(path, rest):
    scene, rig = open_rig(path)
    action, slot = motion_action(rig)
    start, end = action.frame_range
    if set(rig.pose.bones.keys()) != set(rest) or end <= start:
        raise ValueError(f"Wrong rig or empty clip: {path}")
    count = math.ceil(end - start)
    curves = action_curves(action, slot)
    keyed = {name for curve in curves if (name := curve_bone(curve))}
    face = sorted(name for name in keyed if facial_bone(name))
    if face:
        raise ValueError(f"{action.name}: facial tracks on {face}")
    binds = {bone.name: rest_local(bone).translation for bone in rig.data.bones}
    pelvis = next((name for name in binds if bone_name(name) == "pelvis"), None)
    failures = {}
    track = {name: [] for name in rest}
    sampled = {start + (end - start) * step / (2 * count): step % 2 == 0
               for step in range(2 * count + 1)}
    for curve in curves:
        for point in curve.keyframe_points:
            if not all(map(math.isfinite, point.co)):
                raise ValueError(f"{action.name}: non-finite key on {curve.data_path}")
            sampled.setdefault(float(point.co.x), False)
    for frame, emit in sorted(sampled.items()):
        scene_frame(scene, frame)
        check_rigid_pose(rig, binds, pelvis, failures, frame)
        if not emit:
            continue
        for bone in rig.pose.bones:
            pose = pose_transform(bone)
            pose["keytime"] = round((frame - start) * 1000 / scene.render.fps, 4)
            track[bone.name].append(pose)
    if failures:
        raise ValueError(f"{action.name}: rigid-bone validation failed: {failures}")
    bones = []
    for name, keys in track.items():
        channels = [channel for channel in ("rotation", "translation", "scale")
                    if (channel == "rotation" and name == "head") or
                    any(key[channel] != rest[name][channel] for key in keys)]
        if not channels:
            continue
        if facial_bone(name):
            raise ValueError(f"{action.name}: facial transform differs from export rest on {name}")
        if all(tuple(key[c] for c in channels) == tuple(keys[0][c] for c in channels) for key in keys):
            keys = [keys[0], keys[-1]]
        bones.append({"boneId": name, "keyframes": [{channel: key[channel] for channel in ["keytime", *channels]}
                                                    for key in keys]})
    return {"id": action.name, "bones": bones}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--body", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("clips", type=Path, nargs="+")
    args = parser.parse_args(sys.argv[sys.argv.index("--") + 1:])
    scene, rig = open_rig(args.body)
    rest = {bone.name: pose_transform(bone) for bone in rig.pose.bones}
    body_meshes = rig_meshes(scene, rig)
    meshes, parts = zip(*(part for obj in body_meshes for part in mesh_parts(obj, rig)))
    materials = {material.name: {"id": material.name, "diffuse": values(material.diffuse_color[:3])}
                 for obj in body_meshes for material in obj.data.materials}
    nodes = [bone_node(bone) for bone in rig.data.bones if not bone.parent]
    clips = [export_clip(path, rest) for path in args.clips]
    if len({clip["id"] for clip in clips}) != len(clips):
        raise ValueError("Duplicate clip name")
    model = {"version": [0, 1], "id": args.output.stem, "meshes": meshes, "materials": list(materials.values()),
             "nodes": [*nodes, *parts], "animations": clips}
    args.output.write_text(json.dumps(model, separators=(",", ":"), allow_nan=False) + "\n", encoding="utf8")


if __name__ == "__main__":
    main()
