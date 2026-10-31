"""Run only inside Blender, with --factory-startup --disable-autoexec.

This exporter intentionally supports static meshes and a narrow, explicit material
subset, not arbitrary Blender shaders, animation or PBR rendering.
"""
from pathlib import Path
import hashlib
import math
import sys

import bpy
from mathutils import Matrix

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from pipeline import ATTRIBUTES, bounds, canonical_uv, png_info, read_json, require, safe_path, write_json

# Proper rotation: Blender +X bow -> runtime +Z; Blender +Z up -> runtime +Y.
AXES = Matrix(((0, 1, 0), (0, 0, 1), (1, 0, 0)))
LIMIT = 65535


def rounded(values):
    result = [round(float(v), 9) for v in values]
    require(all(math.isfinite(v) for v in result), "Non-finite geometry/material value")
    return result


def static_object(obj):
    parent = obj
    while parent is not None:
        require(not parent.animation_data, f"Animation/drivers unsupported: {parent.name}")
        require(not parent.constraints, f"Constraints unsupported: {parent.name}")
        parent = parent.parent
    require(not obj.data.shape_keys, f"Shape keys unsupported: {obj.name}")
    require(not obj.data.animation_data, f"Mesh animation/drivers unsupported: {obj.name}")
    require(not obj.instance_collection and obj.instance_type == 'NONE', f"Instances unsupported: {obj.name}")
    for mod in obj.modifiers:
        require(mod.type not in {"ARMATURE", "NODES", "PARTICLE_SYSTEM", "FLUID", "CLOTH", "SOFT_BODY"},
                f"Unsupported modifier {mod.type}: {obj.name}")
        require(mod.show_render == mod.show_viewport, f"Render/viewport modifier mismatch: {obj.name}/{mod.name}")


def image_bytes(image, stage):
    require(image.source == "FILE" and image.file_format == "PNG", f"Only single-file PNG images supported: {image.name}")
    # A relative source path remains editable after moving the whole bundle.
    require(image.filepath.startswith("//"), f"Use a source-relative image path: {image.name}")
    relative = image.filepath[2:].replace("\\", "/")
    original = safe_path(stage / "source", relative)
    require(relative.startswith(("textures/", "originals/textures/")),
            f"Put editable textures under source/textures or source/originals/textures: {image.name}")
    if image.packed_file:
        data = bytes(image.packed_file.data)
    else:
        require(original.is_file(), f"Missing external image in copied source: {relative}")
        data = original.read_bytes()
    original.parent.mkdir(parents=True, exist_ok=True)
    if original.exists():
        require(original.read_bytes() == data, f"Packed/external texture conflict: {relative}")
    else:
        original.write_bytes(data)
    dimensions = png_info(original)
    digest = hashlib.sha256(data).hexdigest()
    relative_runtime = f"textures/{digest}.png"
    target = stage / "runtime" / relative_runtime
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(data)
    return relative_runtime, {"image": image.name, "source_path": "source/" + relative,
                              "runtime_path": "runtime/" + relative_runtime, "sha256": digest, "size_px": dimensions}


def export_material(material, mid, stage):
    require(material is not None and material.use_nodes, "Every face needs a node-based Principled material")
    require(not material.animation_data and not material.node_tree.animation_data,
            f"Material animation/drivers unsupported: {material.name}")
    outputs = [n for n in material.node_tree.nodes if n.type == "OUTPUT_MATERIAL" and n.is_active_output]
    require(len(outputs) == 1, f"Expected one active material output: {material.name}")
    output = outputs[0]
    require(not output.inputs["Volume"].is_linked and not output.inputs["Displacement"].is_linked,
            f"Volume/displacement unsupported: {material.name}")
    links = output.inputs["Surface"].links
    require(len(links) == 1 and links[0].from_node.type == "BSDF_PRINCIPLED", f"Use a direct Principled BSDF: {material.name}")
    principled = links[0].from_node
    require(all(not socket.is_linked or socket.name == "Base Color" for socket in principled.inputs),
            f"Only Base Color may have a texture link: {material.name}")
    require(float(principled.inputs["Alpha"].default_value) == 1, f"Transparent material unsupported: {material.name}")
    for name in ["Transmission Weight", "Coat Weight", "Sheen Weight", "Subsurface Weight"]:
        require(float(principled.inputs[name].default_value) == 0, f"Unsupported {name}: {material.name}")
    base = principled.inputs["Base Color"]
    texture, texture_meta, uv_name = None, None, None
    if base.is_linked:
        link = base.links[0]
        image_node = link.from_node
        require(image_node.type == "TEX_IMAGE" and link.from_socket.name == "Color" and image_node.image,
                f"Base Color must be a direct image Color output: {material.name}")
        require(image_node.projection == "FLAT" and image_node.extension == "REPEAT" and image_node.interpolation == "Linear",
                f"Use flat, repeating, linear image sampling: {material.name}")
        if image_node.inputs["Vector"].is_linked:
            coord = image_node.inputs["Vector"].links[0].from_node
            require(coord.type == "UVMAP", f"Generated/mapped coordinates unsupported: {material.name}")
            uv_name = coord.uv_map
        relative, texture_meta = image_bytes(image_node.image, stage)
        texture = {"id": mid + "_diffuse", "filename": relative, "type": "DIFFUSE"}
        diffuse = [1, 1, 1]
    else:
        diffuse = rounded(base.default_value[:3])
    emission = rounded(principled.inputs["Emission Color"].default_value[:3])
    emission_strength = float(principled.inputs["Emission Strength"].default_value)
    require(not any(emission) or emission_strength == 0, f"Emissive shader unsupported: {material.name}")
    result = {"id": mid, "diffuse": diffuse, "opacity": 1}
    if texture:
        result["textures"] = [texture]
    meta = {"id": mid, "name": material.name,
            "roughness": round(float(principled.inputs["Roughness"].default_value), 7),
            "metallic": round(float(principled.inputs["Metallic"].default_value), 7),
            "policy": "Diffuse only. Principled roughness/metallic are retained as metadata, not PBR shading."}
    return result, meta, texture_meta, uv_name


def export(stage):
    request = read_json(stage / "request.json")
    bpy.ops.wm.open_mainfile(filepath=str(stage / "source/asset.blend"), load_ui=False, use_scripts=False)
    scene = bpy.context.scene
    scene.frame_set(request["frame"])
    scale = float(scene.unit_settings.scale_length)
    require(math.isfinite(scale) and scale > 0, "Scene unit scale must be positive")
    selected = {}
    selection_meta = []
    for name in request["collections"]:
        collection = bpy.data.collections.get(name)
        require(collection is not None, f"Collection not found: {name}")
        require(collection in list(scene.collection.children_recursive), f"Collection not in active scene: {name}")
        candidates = list(collection.all_objects)
        require(candidates, f"Empty collection: {name}")
        for obj in candidates:
            require(obj.type in {"MESH", "EMPTY"}, f"Unsupported object {obj.type} in selection: {obj.name}")
            require(obj.instance_type == "NONE", f"Collection/object instances unsupported: {obj.name}")
            if obj.type == "MESH":
                require(not obj.hide_render and not obj.hide_viewport and obj.visible_get(),
                        f"Selected mesh is hidden/excluded: {obj.name}")
                selected[obj.name] = obj
        selection_meta.append({"name": name, "mesh_objects": sum(o.type == "MESH" for o in candidates)})
    require(selected, "Selection contains no meshes")
    objects = sorted(selected.values(), key=lambda obj: obj.name)
    for obj in objects:
        static_object(obj)
    (stage / "runtime").mkdir(exist_ok=True)
    depsgraph = bpy.context.evaluated_depsgraph_get()
    all_materials = {}
    # Gather actual evaluated face materials, not unused slots.
    for obj in objects:
        evaluated = obj.evaluated_get(depsgraph)
        mesh = evaluated.to_mesh(preserve_all_data_layers=True, depsgraph=depsgraph)
        try:
            require(len(mesh.polygons) > 0, f"Empty mesh: {obj.name}")
            for polygon in mesh.polygons:
                require(polygon.material_index < len(mesh.materials), f"Missing face material: {obj.name}")
                material = mesh.materials[polygon.material_index]
                require(material is not None, f"Unassigned material: {obj.name}")
                all_materials[material.name] = material
        finally:
            evaluated.to_mesh_clear()
    material_ids = {name: f"material_{i:03d}" for i, name in enumerate(sorted(all_materials))}
    materials, material_meta, textures, material_uvs = [], [], {}, {}
    for name in sorted(all_materials):
        result, meta, texture, uv_name = export_material(all_materials[name], material_ids[name], stage)
        materials.append(result)
        material_meta.append(meta)
        material_uvs[name] = uv_name
        if texture:
            textures[texture["source_path"]] = texture
    model = {"version": [0, 1], "id": request["asset_id"], "meshes": [], "materials": materials, "nodes": []}
    object_meta, source_points = [], []
    for object_index, obj in enumerate(objects):
        evaluated = obj.evaluated_get(depsgraph)
        mesh = evaluated.to_mesh(preserve_all_data_layers=True, depsgraph=depsgraph)
        try:
            mesh.calc_loop_triangles()
            require(mesh.uv_layers.active is not None, f"Missing active UV map: {obj.name}")
            uv_layer = mesh.uv_layers.active
            for material in mesh.materials:
                if material and material.name in material_uvs:
                    require(material_uvs[material.name] in {None, "", uv_layer.name}, f"UV map mismatch: {obj.name}/{material.name}")
            world = evaluated.matrix_world
            require(abs(world.to_3x3().determinant()) > 1e-12, f"Singular transform: {obj.name}")
            normals_matrix = AXES @ world.to_3x3().inverted().transposed()
            mirrored = world.to_3x3().determinant() < 0
            chunk_vertices, chunk_parts, node_ids, object_runtime_points = [], {}, [], []

            def flush_chunk():
                if not chunk_vertices:
                    return
                cid = f"object_{object_index:04d}_{len(node_ids):03d}"
                parts = [{"id": cid + "_" + mid, "type": "TRIANGLES", "indices": indices}
                         for mid, indices in sorted(chunk_parts.items())]
                model["meshes"].append({"id": cid + "_mesh", "attributes": ATTRIBUTES,
                                        "vertices": chunk_vertices.copy(), "parts": parts})
                model["nodes"].append({"id": cid, "mesh": cid + "_mesh", "parts": [
                    {"meshpartid": part["id"], "materialid": mid}
                    for part, mid in zip(parts, sorted(chunk_parts))]})
                node_ids.append(cid)
                chunk_vertices.clear()
                chunk_parts.clear()

            for triangle in mesh.loop_triangles:
                if len(chunk_vertices) // 8 + 3 > LIMIT:
                    flush_chunk()
                loops = list(triangle.loops)
                if mirrored:
                    loops[1], loops[2] = loops[2], loops[1]
                mid = material_ids[mesh.materials[triangle.material_index].name]
                indices = chunk_parts.setdefault(mid, [])
                for loop_index in loops:
                    loop = mesh.loops[loop_index]
                    position = (world @ mesh.vertices[loop.vertex_index].co) * scale
                    source_points.append(tuple(position))
                    object_runtime_points.append(rounded(AXES @ position))
                    normal = normals_matrix @ mesh.corner_normals[loop_index].vector
                    require(normal.length > 1e-12, f"Zero normal: {obj.name}")
                    normal.normalize()
                    uv = uv_layer.data[loop_index].uv
                    indices.append(len(chunk_vertices) // 8)
                    # Evaluated bevel UV interpolation varies at float32 low bits
                    # between processes. Snap UVs to a binary 1/4096 grid;
                    # positions/normals retain nine decimal places.
                    chunk_vertices.extend(rounded([*(AXES @ position), *normal]) +
                                          [canonical_uv(float(uv.x)), canonical_uv(1 - float(uv.y))])
            flush_chunk()
            require(node_ids, f"Mesh has no triangles: {obj.name}")
            object_meta.append({"name": obj.name, "nodes": node_ids, "runtime_bounds_m": bounds(object_runtime_points),
                                "source_collections": sorted(c.name for c in obj.users_collection),
                                "triangles": len(mesh.loop_triangles), "modifiers": [m.type for m in obj.modifiers]})
        finally:
            evaluated.to_mesh_clear()
    write_json(stage / f"runtime/{request['asset_id']}.g3dj", model)
    write_json(stage / "export.json", {
        "blender": {"version": bpy.app.version_string, "build_hash": bpy.app.build_hash.decode("ascii")},
        "selection": {"collections": selection_meta, "mesh_objects": len(objects), "frame": request["frame"]},
        "coordinates": {"source": "Blender: +X bow, +Z up", "runtime": "LibGDX: +Z bow, +Y up",
                        "mapping": ["y", "z", "x"], "metres_per_blender_unit": scale,
                        "uv": "u, 1-v; quantized to 1/4096 (max error 1/8192)",
                        "transforms": "World/parent transforms and evaluated modifiers baked into static vertices; normals inverse-transposed; mirrored winding corrected"},
        "source_bounds_m": bounds(source_points), "objects": object_meta,
        "materials": material_meta, "textures": [textures[key] for key in sorted(textures)],
        "limitations": ["No game integration or OpenGL rendering verified.",
                        "Diffuse-only approximation; Principled PBR is not reproduced.",
                        "No animation, collision, walkable-deck definition or gameplay transforms exported.",
                        "Provenance README is attribution context, not a redistribution license."],
    })


if __name__ == "__main__":
    try:
        stage = Path(sys.argv[sys.argv.index("--") + 1]).resolve()
        export(stage)
    except Exception as error:
        print(f"ASSET_EXPORT_ERROR: {error}", file=sys.stderr)
        raise
