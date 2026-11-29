#!/usr/bin/env python
"""Static baked village exporter. See VILLAGE_EXPORT.md for the exact contract."""
import argparse
from array import array
import hashlib
import json
import math
from pathlib import Path
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import time

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from pipeline import AssetError, require


def _prop(obj, name):
    if hasattr(obj, 'get'):
        val = obj.get('mariana_' + name, obj.get(name, None))
        if val is not None:
            return val
    return getattr(obj, 'mariana_' + name, getattr(obj, name, None))


def _name(obj):
    if isinstance(obj, dict):
        return obj.get('name', 'unknown')
    return getattr(obj, 'name', str(obj))


def axes(v, convention):
    x, y, z = v
    if convention == 'sandbox':
        return x, z, -y
    if convention == 'legacy':
        return y, z, x
    raise ValueError('Unknown axes: ' + convention)


def lod_group(name):
    match = re.fullmatch(r'(.*)(?:_LOD|/LOD)([012])(_cutout)?', name)
    return (int(match[2]), match[1]) if match else (None, name)


def group_lod_distances(objs):
    """Read and validate optional mariana_lod0_max and mariana_lod1_max properties.
    Returns [lod0_max, lod1_max] as floats if both present and valid (0 < lod0_max < lod1_max).
    Returns None if neither is present.
    Raises AssetError naming the object if only one is present or order is invalid."""
    if not isinstance(objs, (list, tuple)):
        objs = [objs]
    if not objs:
        return None
    lod0_obj = next((o for o in objs if lod_group(_name(o))[0] == 0), None)
    target = None
    if lod0_obj is not None:
        p0 = _prop(lod0_obj, 'lod0_max')
        p1 = _prop(lod0_obj, 'lod1_max')
        if p0 is not None or p1 is not None:
            target = lod0_obj
    if target is None:
        for o in objs:
            p0 = _prop(o, 'lod0_max')
            p1 = _prop(o, 'lod1_max')
            if p0 is not None or p1 is not None:
                target = o
                break
    if target is None:
        return None

    name = _name(target)
    p0 = _prop(target, 'lod0_max')
    p1 = _prop(target, 'lod1_max')
    require(p0 is not None and p1 is not None, f"Both mariana_lod0_max and mariana_lod1_max required: {name}")
    try:
        f0 = float(p0)
        f1 = float(p1)
    except (ValueError, TypeError):
        require(False, f"Non-numeric lod_distances on {name}: {p0}, {p1}")
    require(math.isfinite(f0) and math.isfinite(f1) and 0 < f0 < f1,
            f"Invalid lod_distances on {name}: expected 0 < lod0_max < lod1_max, got {f0}, {f1}")
    return [f0, f1]


class Weld:
    """Exact float32 corner welding, bounded to one 16-bit mesh at a time."""
    def __init__(self, limit=65535):
        self.limit = limit
        self.lookup = {}
        self.vertices = array('f')
        self.indices = array('H')

    def add(self, triangle):
        keys = [struct.pack('<8f', *corner) for corner in triangle]
        if any(not math.isfinite(v) for corner in triangle for v in corner):
            raise ValueError('Non-finite vertex')
        if len(self.lookup) + len(set(keys).difference(self.lookup)) > self.limit:
            return False
        for key in keys:
            index = self.lookup.get(key)
            if index is None:
                index = len(self.lookup)
                self.lookup[key] = index
                self.vertices.extend(struct.unpack('<8f', key))
            self.indices.append(index)
        return True


def ub_write(stream, value):
    """libGDX UBJSON: typed float32/short arrays; never construct geometry JSON."""
    if isinstance(value, dict):
        stream.write(b'{')
        for key, item in value.items():
            encoded = key.encode('utf8')
            stream.write(b'l' + struct.pack('>i', len(encoded)) + encoded)
            ub_write(stream, item)
        stream.write(b'}')
    elif isinstance(value, array):
        # Default UBJsonReader.oldFormat=true reads 'i' as signed 16-bit.
        tag = {'f': b'd', 'H': b'i'}[value.typecode]
        stream.write(b'[$' + tag + b'#l' + struct.pack('>i', len(value)))
        data = array(value.typecode, value)
        if sys.byteorder == 'little':
            data.byteswap()
        stream.write(data.tobytes())
    elif isinstance(value, (list, tuple)):
        stream.write(b'[')
        for item in value:
            ub_write(stream, item)
        stream.write(b']')
    elif isinstance(value, str):
        data = value.encode('utf8')
        stream.write(b'Sl' + struct.pack('>i', len(data)) + data)
    elif value is None:
        stream.write(b'Z')
    elif isinstance(value, bool):
        stream.write(b'T' if value else b'F')
    elif isinstance(value, int):
        stream.write(b'l' + struct.pack('>i', value))
    elif isinstance(value, float):
        if not math.isfinite(value):
            raise ValueError('Non-finite UBJSON number')
        stream.write(b'D' + struct.pack('>d', value))
    else:
        raise TypeError(type(value))


def json_write(stream, value):
    json.dump(value, stream, separators=(',', ':'), allow_nan=False,
              default=lambda a: a.tolist() if isinstance(a, array) else None)


def mesh_geometry_digest(mesh):
    """Fingerprint editable geometry and normals before reusing baked normals."""
    digest = hashlib.sha256()
    for elements, prop, code, width in (
        (mesh.vertices, 'co', 'f', 3),
        (mesh.loops, 'vertex_index', 'i', 1),
        (mesh.corner_normals, 'vector', 'f', 3),
    ):
        data = array(code, [0]) * (len(elements) * width)
        elements.foreach_get(prop, data)
        digest.update(struct.pack('<Q', len(data)))
        digest.update(data)
    return digest.hexdigest()


def export_blender(args):
    import bpy
    from mathutils import Matrix, Vector
    from blender_export import static_object
    from pipeline import png_info, require

    start = time.perf_counter()
    bpy.ops.wm.open_mainfile(filepath=str(args.source), load_ui=False, use_scripts=False)
    objects = {}
    for name in args.collection:
        collection = bpy.data.collections.get(name)
        require(collection is not None, 'Missing collection: ' + name)
        require(collection == bpy.context.scene.collection or collection in
                list(bpy.context.scene.collection.children_recursive), 'Collection outside active scene: ' + name)
        for obj in collection.all_objects:
            require(obj.type in {'MESH', 'EMPTY'}, 'Unsupported object: ' + obj.name)
            require(obj.instance_type == 'NONE', 'Realize instances: ' + obj.name)
            if obj.type == 'MESH':
                objects[obj.name] = obj
    require(objects, 'No mesh objects selected')
    objects = sorted(objects.values(), key=lambda o: o.name)
    materials = {}
    for obj in objects:
        static_object(obj)
        require(len(obj.material_slots) == 1 and obj.material_slots[0].material is not None,
                'Exactly one material required: ' + obj.name)
        material = obj.material_slots[0].material
        materials[material.name] = material
    texture_dir = args.output / 'textures'
    texture_dir.mkdir()

    def copy_png(path):
        path = Path(path).resolve()
        require(path.is_file() and path.suffix.lower() == '.png', 'Missing PNG: ' + str(path))
        png_info(path)
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        relative = 'textures/' + digest + '.png'
        destination = args.output / relative
        if not destination.exists():
            shutil.copyfile(path, destination)
        return relative

    def image_link(socket, output):
        require(len(socket.links) == 1, 'Expected direct image link: ' + socket.name)
        link = socket.links[0]
        node = link.from_node
        require(node.type == 'TEX_IMAGE' and node.image and link.from_socket.name == output,
                'Expected image ' + output + ': ' + socket.name)
        image = node.image
        image_path = image.filepath.replace('\\', '/')
        resolved = Path(bpy.path.abspath(image.filepath, library=image.library)).resolve()
        allowed = [args.source.parent.resolve() / 'textures']
        if args.texture_source:
            allowed.append(args.texture_source.resolve())
        require(image.source == 'FILE' and not image.packed_file and
                image_path.startswith('//') and resolved.parent in allowed,
                'Use a relative external PNG in the authorized texture directory: ' + image.name)
        require(node.projection == 'FLAT', 'Use flat UV projection')
        if node.inputs['Vector'].is_linked:
            coord = node.inputs['Vector'].links[0].from_node
            require(coord.type == 'UVMAP' and coord.uv_map == 'UVMap', 'Use UVMap coordinates')
        return node, copy_png(resolved)

    material_data, material_meta, material_ids = [], [], {}
    for i, (name, material) in enumerate(sorted(materials.items())):
        mid = 'material_%03d' % i
        material_ids[name] = mid
        require(material.use_nodes, 'Use Principled nodes: ' + name)
        outputs = [n for n in material.node_tree.nodes if n.type == 'OUTPUT_MATERIAL' and n.is_active_output]
        require(len(outputs) == 1 and len(outputs[0].inputs['Surface'].links) == 1, 'Missing material output')
        principled = outputs[0].inputs['Surface'].links[0].from_node
        tree_images = {node.image.name: node.image for node in material.node_tree.nodes
                       if node.type == 'TEX_IMAGE' and node.image}
        require(principled.type == 'BSDF_PRINCIPLED', 'Use direct Principled output')
        base_node, base_path = image_link(principled.inputs['Base Color'], 'Color')
        textures = {'DIFFUSE': base_path}
        if principled.inputs['Normal'].is_linked:
            normal_node = principled.inputs['Normal'].links[0].from_node
            require(normal_node.type == 'NORMAL_MAP' and normal_node.space == 'TANGENT' and
                    normal_node.uv_map in {'', 'UVMap'} and normal_node.inputs['Strength'].default_value == 1,
                    'Use tangent Normal Map at strength 1')
            image_node, textures['NORMAL'] = image_link(normal_node.inputs['Color'], 'Color')
            require(image_node.image.colorspace_settings.name == 'Non-Color', 'Normal PNG must be Non-Color')
        orm = material.get('mariana_orm')
        orm_image = material.get('mariana_orm_image')
        require(not (orm and orm_image), 'Use one surface texture reference: ' + name)
        if orm_image:
            require(orm_image in tree_images, 'Missing surface image node: ' + name)
            image = tree_images[orm_image]
            path = Path(bpy.path.abspath(image.filepath, library=image.library)).resolve()
            require(args.texture_source and image.source == 'FILE' and not image.packed_file and
                    image.filepath.startswith('//') and path.parent == args.texture_source.resolve() and
                    image.colorspace_settings.name == 'Non-Color', 'Invalid external surface PNG: ' + name)
            textures['SPECULAR'] = copy_png(path)
        elif orm:
            require(isinstance(orm, str) and Path(orm).name == orm and '/' not in orm and '\\' not in orm,
                    'mariana_orm must be a PNG basename')
            textures['SPECULAR'] = copy_png(args.source.parent / 'textures' / orm)
        cutout = float(material.get('mariana_cutout', 0))
        double = material.get('mariana_double_sided', 0)
        require(math.isfinite(cutout) and 0 <= cutout <= 1 and double in (0, 1), 'Invalid material flags')
        if cutout:
            alpha_node, _ = image_link(principled.inputs['Alpha'], 'Alpha')
            require(alpha_node == base_node, 'Alpha must come from base image')
        else:
            require(not principled.inputs['Alpha'].is_linked and principled.inputs['Alpha'].default_value == 1,
                    'Opaque materials must have Alpha=1')
        material_data.append({'id': mid, 'diffuse': [1, 1, 1], 'opacity': 1,
                              'textures': [{'id': mid + '_' + usage.lower(), 'filename': path, 'type': usage}
                                           for usage, path in textures.items()]})
        material_meta.append({'id': mid, 'source_material': name, 'textures': textures,
                              'cutout_threshold': cutout, 'double_sided': bool(double)})
    rotation = Matrix(tuple(zip(*(axes(v, args.axes) for v in ((1, 0, 0), (0, 1, 0), (0, 0, 1))))))
    depsgraph = bpy.context.evaluated_depsgraph_get()
    scale = bpy.context.scene.unit_settings.scale_length
    require(math.isfinite(scale) and scale > 0, 'Invalid scene unit scale')
    nodes, metadata = [], []
    totals = {'triangles': 0, 'vertices': 0, 'meshes': 0}
    binary = (args.output / (args.name + '.g3db')).open('wb')
    debug = (args.output / (args.name + '.g3dj')).open('w', encoding='utf8') if args.also_json else None
    def obj_suffix(gid, name):
        if name == gid:
            return ''
        if name.startswith(gid + '/') or name.startswith(gid + '_'):
            return name[len(gid):]
        return '/' + name

    groups = {}
    for obj in objects:
        _, gid = lod_group(obj.name)
        groups.setdefault(gid, []).append(obj)

    def group_sig(gid, objs):
        return tuple(sorted((
            obj_suffix(gid, o.name),
            o.data.name,
            o.material_slots[0].material.name
        ) for o in objs))

    sig_to_groups = {}
    for gid, objs in groups.items():
        sig = group_sig(gid, objs)
        sig_to_groups.setdefault(sig, []).append(gid)

    instances_meta = []
    used_proto_ids = set()
    sig_to_proto = {}

    # Plan items to export: list of (export_node_id, obj, is_local, is_neg_det, proto_id)
    export_items = []
    proto_bounds = {}  # proto_id -> [min, max]

    for sig, gids in sig_to_groups.items():
        if len(gids) > 1:
            rep_gid = gids[0]
            rep_objs = sorted(groups[rep_gid], key=lambda o: o.name)
            base = re.sub(r'(_LOD|/LOD)[012].*', '', rep_objs[0].data.name)
            if not base or base in used_proto_ids:
                base = f"proto_{len(used_proto_ids):03d}"
            proto_id = base
            used_proto_ids.add(proto_id)
            sig_to_proto[sig] = proto_id
            proto_bounds[proto_id] = [[math.inf]*3, [-math.inf]*3]
            for obj in rep_objs:
                suffix = obj_suffix(rep_gid, obj.name)
                proto_node_id = f"{proto_id}{suffix}"
                is_neg = (obj.matrix_world.to_3x3().determinant() < 0)
                export_items.append((proto_node_id, obj, True, is_neg, proto_id))
        else:
            gid = gids[0]
            for obj in sorted(groups[gid], key=lambda o: o.name):
                is_neg = (obj.matrix_world.to_3x3().determinant() < 0)
                export_items.append((obj.name, obj, False, is_neg, None))

    chunk_seq = 0
    chunks_by_digest = {}
    chunks = []
    with binary:
        binary.write(b'{l\x00\x00\x00\x07version')
        ub_write(binary, [0, 1])
        binary.write(b'l\x00\x00\x00\x02id')
        ub_write(binary, args.name)
        binary.write(b'l\x00\x00\x00\x06meshes[')
        if debug:
            debug.write('{"version":[0,1],"id":')
            json_write(debug, args.name)
            debug.write(',"meshes":[')
        for node_id, obj, is_local, is_neg, proto_id in export_items:
            evaluated = obj.evaluated_get(depsgraph)
            mesh = evaluated.to_mesh(preserve_all_data_layers=True, depsgraph=depsgraph)
            try:
                require(len(mesh.materials) == 1 and len(evaluated.material_slots) == 1 and
                        evaluated.material_slots[0].material.original == obj.material_slots[0].material,
                        'Evaluated material changed')
                require(len(mesh.uv_layers) == 1 and mesh.uv_layers.get('UVMap'), 'Require one UVMap: ' + obj.name)
                uv = mesh.uv_layers['UVMap'].data
                mesh.calc_loop_triangles()
                require(len(mesh.loop_triangles) > 0, 'Empty mesh: ' + obj.name)
                world = evaluated.matrix_world
                determinant = world.to_3x3().determinant()
                require(abs(determinant) > 1e-12, 'Singular transform: ' + obj.name)
                if is_local:
                    normal_matrix = rotation
                    transform = rotation.to_4x4()
                    neg_winding = False
                else:
                    normal_matrix = rotation @ world.to_3x3().inverted().transposed()
                    transform = rotation.to_4x4() @ world
                    neg_winding = determinant < 0
                baked_normals = mesh.attributes.get('mariana_baked_normal')
                baked_v = mesh.attributes.get('mariana_baked_v')
                baked_digest = obj.data.get('mariana_baked_geometry_digest')
                use_baked_normals = (baked_normals and baked_digest
                                     and (is_local or world == Matrix.Identity(4))
                                     and args.axes == 'sandbox'
                                     and mesh_geometry_digest(mesh) == baked_digest)
                if use_baked_normals:
                    normal_data = array('f', [0]) * (3 * len(mesh.vertices))
                    baked_normals.data.foreach_get('vector', normal_data)
                if baked_v:
                    v_data = array('f', [0]) * len(mesh.vertices)
                    baked_v.data.foreach_get('value', v_data)
                mid = material_ids[obj.material_slots[0].material.name]
                parts = []
                low, high = [math.inf] * 3, [-math.inf] * 3
                vertex_count = 0
                weld = Weld()

                def flush():
                    nonlocal weld, vertex_count, chunk_seq
                    if not weld.indices:
                        return
                    cid = 'chunk_%04d' % chunk_seq
                    chunk_seq += 1
                    part_id = cid + '_part'
                    vertex_bytes = memoryview(weld.vertices).cast('B')
                    matches = chunks_by_digest.setdefault(hashlib.sha256(vertex_bytes).digest(), [])
                    chunk = next((candidate for candidate in matches
                                  if memoryview(candidate['vertices']).cast('B') == vertex_bytes), None)
                    if chunk is None:
                        chunk = {'id': cid, 'attributes': ['POSITION', 'NORMAL', 'TEXCOORD0'],
                                 'vertices': weld.vertices, 'parts': []}
                        matches.append(chunk)
                        chunks.append(chunk)
                    chunk['parts'].append({'id': part_id, 'type': 'TRIANGLES', 'indices': weld.indices})
                    parts.append({'meshpartid': part_id, 'materialid': mid})
                    vertex_count += len(weld.vertices) // 8
                    weld = Weld()

                for triangle in mesh.loop_triangles:
                    require(triangle.material_index == 0, 'Invalid face material: ' + obj.name)
                    loops = tuple(triangle.loops)
                    if neg_winding:
                        loops = loops[0], loops[2], loops[1]
                    corners = []
                    for li in loops:
                        position = (transform @ mesh.vertices[mesh.loops[li].vertex_index].co) * scale
                        vertex_index = mesh.loops[li].vertex_index
                        if use_baked_normals:
                            normal = normal_data[3 * vertex_index:3 * vertex_index + 3]
                        else:
                            normal = normal_matrix @ mesh.corner_normals[li].vector
                            require(normal.length > 1e-12, 'Zero normal: ' + obj.name)
                            normal.normalize()
                        u, v = uv[li].uv
                        exported_v = 1 - v
                        if baked_v:
                            original_v = v_data[vertex_index]
                            if v == struct.unpack('<f', struct.pack('<f', 1 - original_v))[0]:
                                exported_v = original_v
                        corner = (*position, *normal, u, exported_v)
                        # Bounds use the same float32 positions that the runtime loads.
                        corner = struct.unpack('<8f', struct.pack('<8f', *corner))
                        for axis in range(3):
                            low[axis] = min(low[axis], corner[axis])
                            high[axis] = max(high[axis], corner[axis])
                        corners.append(corner)
                    if not weld.add(corners):
                        flush()
                        require(weld.add(corners), 'Triangle exceeds mesh limit')
                flush()
                level, group = lod_group(obj.name)
                nodes.append({'id': node_id, 'parts': parts})
                node_meta = {
                    'id': node_id,
                    'source_object': obj.name,
                    'triangles': len(mesh.loop_triangles),
                    'vertices': vertex_count,
                    'bounds': {'min': low, 'max': high},
                    'material_id': mid,
                    'lod_level': level,
                    'group_id': proto_id if is_local else group
                }
                if proto_id:
                    node_meta['prototype_id'] = proto_id
                    for a in range(3):
                        proto_bounds[proto_id][0][a] = min(proto_bounds[proto_id][0][a], low[a])
                        proto_bounds[proto_id][1][a] = max(proto_bounds[proto_id][1][a], high[a])
                else:
                    min_lod = int(obj.get('mariana_min_lod', obj.get('min_lod', 0)))
                    if min_lod > 0:
                        node_meta['min_lod'] = min_lod
                    cull_dist = float(obj.get('mariana_cull_distance', obj.get('cull_distance', 0.0)))
                    if cull_dist > 0:
                        node_meta['cull_distance'] = cull_dist
                    lod_dist = group_lod_distances(groups.get(group, [obj]))
                    if lod_dist is not None:
                        node_meta['lod_distances'] = lod_dist
                metadata.append(node_meta)
                totals['triangles'] += len(mesh.loop_triangles)
                totals['vertices'] += vertex_count
            finally:
                evaluated.to_mesh_clear()

        # Build instances metadata for instanced groups
        for sig, gids in sig_to_groups.items():
            if len(gids) > 1:
                proto_id = sig_to_proto[sig]
                p_low, p_high = proto_bounds[proto_id]
                for gid in gids:
                    inst_objs = groups[gid]
                    W = inst_objs[0].matrix_world
                    r4 = rotation.to_4x4()
                    M = r4 @ W @ r4.inverted()
                    M = Matrix(M)
                    M[0][3] *= scale
                    M[1][3] *= scale
                    M[2][3] *= scale
                    obj = inst_objs[0]
                    imported = obj.get('mariana_imported_transform')
                    if (imported and obj.parent is None and not obj.constraints
                            and tuple(imported) == (*obj.location, *obj.rotation_quaternion, *obj.scale)
                            and args.axes == 'sandbox' and scale == 1):
                        saved = tuple(obj['mariana_baked_instance'])
                        M = Matrix([saved[row::4] for row in range(4)])
                    inst_low, inst_high = [math.inf] * 3, [-math.inf] * 3
                    for x in (p_low[0], p_high[0]):
                        for y in (p_low[1], p_high[1]):
                            for z in (p_low[2], p_high[2]):
                                pt = M @ Vector((x, y, z, 1.0))
                                for a in range(3):
                                    inst_low[a] = min(inst_low[a], float(pt[a]))
                                    inst_high[a] = max(inst_high[a], float(pt[a]))
                    inst_meta = {
                        'group_id': gid,
                        'prototype_id': proto_id,
                        'transform': [float(M[r][c]) for c in range(4) for r in range(4)],
                        'bounds': {'min': inst_low, 'max': inst_high}
                    }
                    min_lod = min((int(o.get('mariana_min_lod', o.get('min_lod', 0))) for o in inst_objs), default=0)
                    if min_lod > 0:
                        inst_meta['min_lod'] = min_lod
                    cull_dist = max((float(o.get('mariana_cull_distance', o.get('cull_distance', 0.0))) for o in inst_objs), default=0.0)
                    if cull_dist > 0:
                        inst_meta['cull_distance'] = cull_dist
                    lod_dist = group_lod_distances(inst_objs)
                    if lod_dist is not None:
                        inst_meta['lod_distances'] = lod_dist
                    instances_meta.append(inst_meta)

        totals['meshes'] = len(chunks)
        for index, chunk in enumerate(chunks):
            ub_write(binary, chunk)
            if debug:
                if index:
                    debug.write(',')
                json_write(debug, chunk)
        binary.write(b']')
        for key, value in [('materials', material_data), ('nodes', nodes)]:
            encoded = key.encode()
            binary.write(b'l' + struct.pack('>i', len(encoded)) + encoded)
            ub_write(binary, value)
            if debug:
                debug.write('],"materials":' if key == 'materials' else ',"nodes":')
                json_write(debug, value)
        binary.write(b'}')
    if debug:
        debug.write('}')
        debug.close()
    manifest = {'schema': 1, 'model': args.name + '.g3db', 'axes': args.axes,
                'unit_scale_m': scale, 'nodes': metadata, 'materials': material_meta, 'totals': totals}
    if instances_meta:
        manifest['instances'] = instances_meta
    (args.output / (args.name + '.manifest.json')).write_text(json.dumps(manifest, indent=2, allow_nan=False) + '\n')
    memory = {}
    if sys.platform == 'win32':
        import ctypes
        from ctypes import wintypes
        class Counters(ctypes.Structure):
            _fields_ = [('cb', wintypes.DWORD), ('PageFaultCount', wintypes.DWORD)] + [
                (field, ctypes.c_size_t) for field in ('PeakWorkingSetSize', 'WorkingSetSize',
                'QuotaPeakPagedPoolUsage', 'QuotaPagedPoolUsage', 'QuotaPeakNonPagedPoolUsage',
                'QuotaNonPagedPoolUsage', 'PagefileUsage', 'PeakPagefileUsage')]
        counters = Counters()
        counters.cb = ctypes.sizeof(counters)
        get_process = ctypes.windll.kernel32.GetCurrentProcess
        get_process.restype = wintypes.HANDLE
        get_memory = ctypes.windll.psapi.GetProcessMemoryInfo
        get_memory.argtypes = (wintypes.HANDLE, ctypes.POINTER(Counters), wintypes.DWORD)
        if get_memory(get_process(), ctypes.byref(counters), counters.cb):
            memory = {'peak_working_set_bytes': counters.PeakWorkingSetSize,
                      'peak_private_commit_bytes': counters.PeakPagefileUsage}
    print('EXPORT_STATS ' + json.dumps({**totals, **memory, 'export_seconds': time.perf_counter() - start,
                                       'g3db_bytes': (args.output / (args.name + '.g3db')).stat().st_size}))


def parser():
    result = argparse.ArgumentParser(description=__doc__)
    result.add_argument('--blender', type=Path)
    result.add_argument('--source', required=True, type=Path)
    result.add_argument('--texture-source', type=Path, help='Allow relative image links to this shared PNG directory')
    result.add_argument('--collection', required=True, action='append')
    result.add_argument('--output', required=True, type=Path)
    result.add_argument('--name', required=True)
    result.add_argument('--axes', choices=('sandbox', 'legacy'), default='sandbox')
    result.add_argument('--also-json', action='store_true')
    result.add_argument('--force', action='store_true')
    return result


def main():
    inside = '--' in sys.argv and 'bpy' in sys.modules
    arguments = sys.argv[sys.argv.index('--') + 1:] if inside else sys.argv[1:]
    args = parser().parse_args(arguments)
    from pipeline import check_asset_id, no_links, require
    check_asset_id(args.name)
    args.source = args.source.resolve()
    args.output = args.output.absolute()
    if inside:
        export_blender(args)
        return
    require(args.blender and args.blender.is_file(), 'Specify an installed --blender executable')
    require(args.source.is_file() and args.source.suffix.lower() == '.blend', 'Missing source .blend')
    no_links(args.output)
    require(not args.output.exists() or args.force, 'Output exists; use --force to replace it')
    require(not args.output.exists() or args.output.is_dir(), 'Output must be a directory')
    require(not args.source.is_relative_to(args.output.resolve()), 'Output must not contain source')
    if args.texture_source:
        args.texture_source = args.texture_source.resolve()
        require(args.texture_source.is_dir() and not args.texture_source.is_relative_to(args.output.resolve()),
                'Shared textures must exist outside the output')
    args.output.parent.mkdir(parents=True, exist_ok=True)
    # Stage beside the destination; a failed export preserves the previous bundle.
    with tempfile.TemporaryDirectory(prefix='.' + args.name + '-', dir=args.output.parent) as stage:
        command = [str(args.blender.resolve()), '-b', '--factory-startup', '--disable-autoexec', '--threads', '1',
                   '--python-exit-code', '2', '--python', str(Path(__file__).resolve()), '--',
                   '--source', str(args.source), '--output', stage, '--name', args.name, '--axes', args.axes]
        for collection in args.collection:
            command.extend(['--collection', collection])
        if args.also_json:
            command.append('--also-json')
        if args.texture_source:
            command.extend(['--texture-source', str(args.texture_source)])
        start = time.perf_counter()
        result = subprocess.run(command)
        require(result.returncode == 0 and (Path(stage) / (args.name + '.manifest.json')).is_file(), 'Blender export failed')
        if args.output.exists():
            shutil.rmtree(args.output)
        shutil.move(stage, args.output)
        print('WALL_SECONDS %.3f' % (time.perf_counter() - start))


if __name__ == '__main__':
    main()
