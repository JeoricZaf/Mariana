"""Export one editable Blender fish to Fifth Tide's material-aware G3DJ format.

Run Blender --background --disable-autoexec --python-exit-code 1 --python this.py
    -- --blend source.blend --out staged/fish.g3dj --id fish-slug
All real-<name> materials require <name>-color/surface/normal.png beside the output.
"""
import argparse
import json
import math
from pathlib import Path
import sys

import bpy
from mathutils import Vector

VERSION = "fish-g3dj-v1"


def runtime(v):
    return (v.x, v.z, -v.y)


def export(out, asset_id):
    bpy.context.view_layer.update()
    groups = {}
    for obj in sorted((o for o in bpy.context.scene.objects if o.type == "MESH" and not o.hide_render), key=lambda o: o.name):
        mesh = obj.data
        if not mesh.uv_layers.active:
            raise ValueError(f"{obj.name}: missing UV map")
        mesh.calc_loop_triangles()
        normal_matrix = obj.matrix_world.to_3x3().inverted().transposed()
        flip = obj.matrix_world.determinant() < 0
        for tri in mesh.loop_triangles:
            material = mesh.materials[tri.material_index] if tri.material_index < len(mesh.materials) else None
            if not material or not material.name.startswith("real-"):
                raise ValueError(f"{obj.name}: triangle has no real- material")
            name = material.name[5:]
            if not name or "/" in name or "\\" in name or name in {".", ".."}:
                raise ValueError(f"{obj.name}: invalid material name")
            loops = list(tri.loops)
            if flip:
                loops[1], loops[2] = loops[2], loops[1]
            vertices = groups.setdefault(name, [])
            for index in loops:
                loop = mesh.loops[index]
                co = runtime(obj.matrix_world @ mesh.vertices[loop.vertex_index].co)
                normal = runtime((normal_matrix @ mesh.corner_normals[index].vector).normalized())
                uv = mesh.uv_layers.active.data[index].uv
                vertex = tuple(round(float(x), 6) for x in (*co, *normal, uv.x, 1 - uv.y))
                if not all(math.isfinite(x) for x in vertex):
                    raise ValueError(f"{obj.name}: nonfinite vertex")
                vertices.append(vertex)
    if not groups:
        raise ValueError("No exportable fish geometry")
    model = {"version": [0, 1], "id": asset_id, "meshes": [], "nodes": [], "materials": []}
    for name, vertices in sorted(groups.items()):
        textures = []
        for suffix, kind in (("color", "DIFFUSE"), ("surface", "SPECULAR"), ("normal", "NORMAL")):
            filename = f"{name}-{suffix}.png"
            if not (out.parent / filename).is_file():
                raise FileNotFoundError(out.parent / filename)
            textures.append({"id": f"{name}-{suffix}", "filename": filename, "type": kind})
        material_id = "real-" + name
        model["materials"].append({"id": material_id, "diffuse": [1, 1, 1], "specular": [1, 1, 1], "shininess": 32, "textures": textures})
        for start in range(0, len(vertices), 60000):
            unique, indices = {}, []
            for vertex in vertices[start:start + 60000]:
                indices.append(unique.setdefault(vertex, len(unique)))
            part = f"{asset_id}-{name}-{start // 60000}"
            model["meshes"].append({"id": part, "attributes": ["POSITION", "NORMAL", "TEXCOORD0"], "vertices": [x for v in unique for x in v], "parts": [{"id": part, "type": "TRIANGLES", "indices": indices}]})
            model["nodes"].append({"id": part, "mesh": part, "parts": [{"meshpartid": part, "materialid": material_id}]})
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(model, separators=(",", ":"), allow_nan=False) + "\n", encoding="utf-8")
    return {"version": VERSION, "triangles": sum(len(v) // 3 for v in groups.values()), "vertices": sum(len(m["vertices"]) // 8 for m in model["meshes"]), "materials": sorted(groups)}


def self_test(out):
    bpy.ops.object.select_all(action="SELECT")
    bpy.ops.object.delete(use_global=False)
    mesh = bpy.data.meshes.new("fixture")
    mesh.from_pydata([(0, 0, 0), (1, 0, 0), (1, 1, 0), (0, 1, 0)], [], [(0, 1, 2), (0, 2, 3)])
    mesh.update()
    uv = mesh.uv_layers.new()
    for loop in mesh.loops:
        v = mesh.vertices[loop.vertex_index].co
        uv.data[loop.index].uv = (v.x, v.y)
    for name in ("fixture-a", "fixture-b"):
        mesh.materials.append(bpy.data.materials.new("real-" + name))
        for suffix in ("color", "surface", "normal"):
            (out.parent / f"{name}-{suffix}.png").write_bytes(b"fixture")
    mesh.polygons[1].material_index = 1
    obj = bpy.data.objects.new("fixture", mesh)
    bpy.context.scene.collection.objects.link(obj)
    obj.location.x = 2
    obj.scale.x = -1
    result = export(out, "fixture")
    data = json.loads(out.read_text(encoding="utf-8"))
    assert result["triangles"] == 2 and len(data["materials"]) == 2
    assert {p["materialid"] for n in data["nodes"] for p in n["parts"]} == {"real-fixture-a", "real-fixture-b"}
    assert min(m["vertices"][0] for m in data["meshes"]) >= 1
    assert all("/" not in t["filename"] and "\\" not in t["filename"] for m in data["materials"] for t in m["textures"])
    print("SELF_TEST_PASS " + json.dumps(result), flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--blend", type=Path)
    parser.add_argument("--out", required=True, type=Path)
    parser.add_argument("--id")
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args(sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else [])
    if args.self_test:
        args.out.parent.mkdir(parents=True, exist_ok=True)
        self_test(args.out)
    else:
        if not args.blend or not args.id or not args.blend.is_file():
            parser.error("--blend and --id are required")
        bpy.ops.wm.open_mainfile(filepath=str(args.blend))
        print("EXPORTED " + json.dumps(export(args.out, args.id)), flush=True)
