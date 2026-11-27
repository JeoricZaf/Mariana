"""Reconstruct an editable Blender scene from a baked Mariana village bundle."""
import argparse
from collections import defaultdict
import json
import os
from pathlib import Path
import struct
import subprocess
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))


class VillageReader:
    """Read the UBJSON subset emitted by village_export.py."""

    def __init__(self, stream):
        self.stream = stream

    def read(self, size):
        data = self.stream.read(size)
        if len(data) != size:
            raise ValueError("Truncated village geometry")
        return data

    def length(self):
        if self.read(1) != b"l":
            raise ValueError("Expected a 32-bit UBJSON length")
        value = struct.unpack(">i", self.read(4))[0]
        if value < 0:
            raise ValueError("Negative UBJSON length")
        return value

    def value(self, tag):
        if tag == b"{":
            obj = {}
            while (key := self.read(1)) != b"}":
                if key != b"l":
                    raise ValueError("Invalid village key")
                name = self.read(struct.unpack(">i", self.read(4))[0]).decode()
                obj[name] = self.value(self.read(1))
            return obj
        if tag == b"[":
            first = self.read(1)
            if first == b"$":
                dtype = {b"d": ">f4", b"i": ">u2"}[self.read(1)]
                if self.read(1) != b"#":
                    raise ValueError("Expected typed array length")
                import numpy as np
                count = self.length()
                return np.frombuffer(self.read(count * np.dtype(dtype).itemsize), dtype=dtype)
            items = []
            while first != b"]":
                items.append(self.value(first))
                first = self.read(1)
            return items
        if tag == b"S":
            return self.read(self.length()).decode()
        if tag in (b"l", b"D"):
            return struct.unpack(">i" if tag == b"l" else ">d", self.read(4 if tag == b"l" else 8))[0]
        raise ValueError(f"Unsupported village UBJSON tag {tag!r}")


def reconstruct(model_path, output):
    import bpy
    import numpy as np
    from mathutils import Matrix
    from village_export import mesh_geometry_digest

    meta = json.loads(model_path.with_suffix(".manifest.json").read_text(encoding="utf8"))
    if (meta["schema"], meta["axes"], meta["unit_scale_m"]) != (1, "sandbox", 1.0):
        raise ValueError("Expected a schema 1, sandbox-axis, metre-scale village")
    with model_path.open("rb") as stream:
        reader = VillageReader(stream)
        model = reader.value(reader.read(1))
        if stream.read(1):
            raise ValueError("Unexpected trailing data")
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    collection = bpy.data.collections.new("Export")
    scene.collection.children.link(collection)
    def image(path, color_space):
        source = model_path.parent / path
        result = bpy.data.images.load(str(source), check_existing=False)
        result.filepath = "//" + Path(os.path.relpath(source, output.parent)).as_posix()
        result.colorspace_settings.name = color_space
        return result

    materials = {}
    for index, entry in enumerate(meta["materials"]):
        mid = entry["id"]
        if mid != f"material_{index:03d}":
            raise ValueError(f"Unexpected material ID {mid}")
        material = bpy.data.materials.new(entry["source_material"])
        material.use_nodes = True
        tree = material.node_tree
        shader = next(node for node in tree.nodes if node.type == "BSDF_PRINCIPLED")
        textures = entry["textures"]
        base = tree.nodes.new("ShaderNodeTexImage")
        base.image = image(textures["DIFFUSE"], "sRGB")
        tree.links.new(base.outputs["Color"], shader.inputs["Base Color"])
        if entry["cutout_threshold"]:
            tree.links.new(base.outputs["Alpha"], shader.inputs["Alpha"])
            material["mariana_cutout"] = entry["cutout_threshold"]
            material.surface_render_method = "DITHERED"
        material["mariana_double_sided"] = int(entry["double_sided"])
        if "NORMAL" in textures:
            normal = tree.nodes.new("ShaderNodeNormalMap")
            normal_texture = tree.nodes.new("ShaderNodeTexImage")
            normal_texture.image = image(textures["NORMAL"], "Non-Color")
            tree.links.new(normal_texture.outputs["Color"], normal.inputs["Color"])
            tree.links.new(normal.outputs["Normal"], shader.inputs["Normal"])
        if "SPECULAR" in textures:
            surface = tree.nodes.new("ShaderNodeTexImage")
            surface.label = "Roughness / Metalness / AO"
            surface.image = image(textures["SPECULAR"], "Non-Color")
            material["mariana_orm_image"] = surface.image.name
            channels = tree.nodes.new("ShaderNodeSeparateColor")
            tree.links.new(surface.outputs["Color"], channels.inputs["Color"])
            tree.links.new(channels.outputs["Red"], shader.inputs["Roughness"])
            tree.links.new(channels.outputs["Green"], shader.inputs["Metallic"])
        materials[mid] = material

    parts = {}
    for mesh in model["meshes"]:
        if mesh["attributes"] != ["POSITION", "NORMAL", "TEXCOORD0"]:
            raise ValueError("Unexpected village vertex layout")
        for part in mesh["parts"]:
            if part["type"] != "TRIANGLES":
                raise ValueError("Expected triangle geometry")
            parts[part["id"]] = (mesh["vertices"].reshape(-1, 8), part["indices"])
    nodes = {node["id"]: node for node in model["nodes"]}
    instances = defaultdict(list)
    for instance in meta.get("instances", []):
        instances[instance["prototype_id"]].append(instance)

    world_to_blender = Matrix(((1, 0, 0, 0), (0, 0, -1, 0), (0, 1, 0, 0), (0, 0, 0, 1)))
    blender_to_world = world_to_blender.inverted()
    first_nodes = {}
    for entry in meta["nodes"]:
        if prototype := entry.get("prototype_id"):
            first_nodes.setdefault(prototype, entry["id"])
    for entry in meta["nodes"]:
        vertices = []
        indices = []
        offset = 0
        for part in nodes[entry["id"]]["parts"]:
            if part["materialid"] != entry["material_id"]:
                raise ValueError(f"Material mismatch on {entry['id']}")
            chunk, chunk_indices = parts[part["meshpartid"]]
            vertices.append(chunk)
            indices.append(chunk_indices.astype(np.int32) + offset)
            offset += len(chunk)
        values = np.concatenate(vertices)
        loops = np.concatenate(indices)
        if (len(values), len(loops)) != (entry["vertices"], entry["triangles"] * 3):
            raise ValueError(f"Mesh counts differ from manifest on {entry['id']}")
        xyz = np.ascontiguousarray(values[:, [0, 2, 1]], dtype=np.float32)
        xyz[:, 1] *= -1
        normals = np.ascontiguousarray(values[:, [3, 5, 4]], dtype=np.float32)
        normals[:, 1] *= -1
        uv = values[loops, 6:8].astype(np.float32)
        uv[:, 1] = 1 - uv[:, 1]
        prototype = entry.get("prototype_id")
        # The representative object's first mesh name determines the exported prototype ID.
        mesh_name = prototype if prototype and first_nodes[prototype] == entry["id"] else entry["id"]
        mesh = bpy.data.meshes.new(mesh_name)
        mesh.vertices.add(len(values))
        mesh.vertices.foreach_set("co", xyz.ravel())
        mesh.loops.add(len(loops))
        mesh.loops.foreach_set("vertex_index", loops)
        mesh.polygons.add(len(loops) // 3)
        mesh.polygons.foreach_set("loop_start", np.arange(0, len(loops), 3, dtype=np.int32))
        mesh.polygons.foreach_set("use_smooth", np.ones(len(loops) // 3, dtype=np.bool_))
        mesh.update(calc_edges=True)
        mesh.uv_layers.new(name="UVMap").uv.foreach_set("vector", uv.ravel())
        mesh.normals_split_custom_set_from_vertices(normals)
        mesh.materials.append(materials[entry["material_id"]])
        # Blender stores custom normals at reduced precision and the UV flip
        # can lose low bits. Keep the baked values alongside editable data.
        normal_attr = mesh.attributes.new("mariana_baked_normal", "FLOAT_VECTOR", "POINT")
        normal_attr.data.foreach_set("vector", np.ascontiguousarray(values[:, 3:6], dtype=np.float32).ravel())
        v_attr = mesh.attributes.new("mariana_baked_v", "FLOAT", "POINT")
        v_attr.data.foreach_set("value", np.ascontiguousarray(values[:, 7], dtype=np.float32))
        mesh["mariana_baked_geometry_digest"] = mesh_geometry_digest(mesh)

        def place(name, properties):
            obj = bpy.data.objects.new(name, mesh)
            if obj.name != name:
                raise ValueError(f"Blender renamed {name} to {obj.name}")
            collection.objects.link(obj)
            if "transform" in properties:
                transform = properties["transform"]
                world = Matrix([transform[row::4] for row in range(4)])
                local = world_to_blender @ world @ blender_to_world
                obj.rotation_mode = "QUATERNION"
                obj.location, obj.rotation_quaternion, obj.scale = local.decompose()
                obj["mariana_baked_instance"] = transform
                obj["mariana_imported_transform"] = [
                    *obj.location, *obj.rotation_quaternion, *obj.scale]
            for field in ("min_lod", "cull_distance"):
                if field in properties:
                    obj["mariana_" + field] = properties[field]
            if "lod_distances" in properties:
                obj["mariana_lod0_max"], obj["mariana_lod1_max"] = properties["lod_distances"]

        if prototype:
            for placement in instances[prototype]:
                place(placement["group_id"] + entry["id"][len(prototype):], placement)
        else:
            place(entry["source_object"], entry)

    output.parent.mkdir(parents=True, exist_ok=True)
    bpy.ops.wm.save_as_mainfile(filepath=str(output), compress=True, relative_remap=False)


def main():
    if "--" in sys.argv:
        model, output = sys.argv[sys.argv.index("--") + 1:]
        reconstruct(Path(model), Path(output))
        return
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--blender", type=Path, required=True)
    parser.add_argument("--model", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if args.output.exists() or args.output.suffix != ".blend":
        parser.error("--output must be a new .blend file")
    subprocess.run([
        str(args.blender.resolve()), "--background", "--factory-startup", "--disable-autoexec",
        "--python-exit-code", "2", "--python", str(Path(__file__).resolve()), "--",
        str(args.model.resolve()), str(args.output.resolve()),
    ], check=True)


if __name__ == "__main__":
    main()
