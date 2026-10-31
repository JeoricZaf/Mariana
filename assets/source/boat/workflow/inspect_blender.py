"""Read-only Blender audits. Run with --factory-startup --disable-autoexec.
No supplied generator/validator is executed and no .blend is saved here.
"""
from pathlib import Path
from collections import Counter
import array
import hashlib
import json
import math
import sys
import bpy
from mathutils import Vector

BASE = Path(__file__).resolve().parents[1]


def digest_mesh(mesh):
    h = hashlib.sha256()
    for collection, prop, code, width in [
        (mesh.vertices, 'co', 'f', 3), (mesh.edges, 'vertices', 'i', 2),
        (mesh.loops, 'vertex_index', 'i', 1),
        (mesh.polygons, 'loop_start', 'i', 1),
        (mesh.polygons, 'loop_total', 'i', 1),
        (mesh.polygons, 'material_index', 'i', 1),
        (mesh.polygons, 'use_smooth', 'b', 1),
    ]:
        a = array.array(code, [0]) * (len(collection) * width)
        collection.foreach_get(prop, a)
        h.update(a.tobytes())
    for layer in mesh.uv_layers:
        h.update(layer.name.encode())
        a = array.array('f', [0]) * (len(layer.data) * 2)
        layer.data.foreach_get('uv', a)
        h.update(a.tobytes())
    return h.hexdigest()


def scalar_properties(value):
    result = {}
    for prop in value.bl_rna.properties:
        name = prop.identifier
        if name == 'rna_type':
            continue
        try:
            item = getattr(value, name)
            if prop.type in {'BOOLEAN', 'INT', 'FLOAT', 'STRING', 'ENUM'}:
                result[name] = list(item) if prop.is_array else item
            elif prop.type == 'POINTER':
                result[name] = getattr(item, 'name', None)
        except (AttributeError, TypeError, ValueError):
            continue
    return result


def custom_properties(value):
    return {k: repr(value[k]) for k in value.keys()}


def bounds(objects):
    points = [o.matrix_world @ Vector(p) for o in objects if o.type in {'MESH', 'CURVE', 'SURFACE', 'FONT'} for p in o.bound_box]
    if not points:
        return None
    lo = [min(p[i] for p in points) for i in range(3)]
    hi = [max(p[i] for p in points) for i in range(3)]
    return {'min': lo, 'max': hi, 'dimensions': [hi[i] - lo[i] for i in range(3)]}


def object_record(ob):
    record = {
        'name': ob.name, 'type': ob.type, 'data_name': getattr(ob.data, 'name', None),
        'parent': ob.parent.name if ob.parent else None,
        'matrix_world': [list(r) for r in ob.matrix_world],
        'matrix_basis': [list(r) for r in ob.matrix_basis],
        'matrix_parent_inverse': [list(r) for r in ob.matrix_parent_inverse],
        'collections': sorted(c.name for c in ob.users_collection),
        'hide_render': ob.hide_render, 'hide_viewport': ob.hide_viewport,
        'custom_properties': custom_properties(ob),
        'modifiers': [scalar_properties(m) for m in ob.modifiers],
        'constraints': [scalar_properties(c) for c in ob.constraints],
        'materials': [slot.material.name if slot.material else None for slot in ob.material_slots],
        'vertex_groups': [v.name for v in ob.vertex_groups],
        'has_animation_data': ob.animation_data is not None,
    }
    if ob.type == 'MESH':
        record['geometry'] = {
            'vertices': len(ob.data.vertices), 'edges': len(ob.data.edges),
            'faces': len(ob.data.polygons), 'loops': len(ob.data.loops),
            'uv_layers': [u.name for u in ob.data.uv_layers],
            'geometry_uv_sha256': digest_mesh(ob.data),
            'finite_coordinates': all(math.isfinite(c) for v in ob.data.vertices for c in v.co),
            'shape_keys': list(ob.data.shape_keys.key_blocks.keys()) if ob.data.shape_keys else [],
        }
    elif ob.type == 'CURVE':
        record['curve'] = {'properties': scalar_properties(ob.data), 'splines': [
            {'type': s.type, 'cyclic': s.use_cyclic_u,
             'points': [list(p.co) for p in s.points],
             'bezier_points': [{'co': list(p.co), 'left': list(p.handle_left), 'right': list(p.handle_right)} for p in s.bezier_points]}
            for s in ob.data.splines]}
    elif ob.type == 'ARMATURE':
        record['bones'] = [{'name': b.name, 'parent': b.parent.name if b.parent else None,
                            'head': list(b.head_local), 'tail': list(b.tail_local)} for b in ob.data.bones]
    return record


def snapshot():
    bpy.context.view_layer.update()
    scene = bpy.context.scene
    roots = [o for o in scene.objects if o.type == 'EMPTY' and o.name.startswith('BOAT')]
    boat = list(roots[0].children_recursive) if len(roots) == 1 else []
    objects = sorted(bpy.data.objects, key=lambda o: o.name)
    depsgraph = bpy.context.evaluated_depsgraph_get()
    evaluated_boat = {}
    for ob in boat:
        if ob.type != 'MESH':
            continue
        evaluated = ob.evaluated_get(depsgraph)
        mesh = evaluated.to_mesh()
        try:
            mesh.calc_loop_triangles()
            evaluated_boat[ob.name] = {
                'triangles': len(mesh.loop_triangles),
                'local_triangle_area': sum(t.area for t in mesh.loop_triangles),
                'world_bounds': bounds([evaluated]),
            }
        finally:
            evaluated.to_mesh_clear()
    images = []
    for im in bpy.data.images:
        packed = list(im.packed_files)
        images.append({'name': im.name, 'source': im.source, 'filepath': im.filepath,
            'resolved_filepath': bpy.path.abspath(im.filepath), 'size': list(im.size),
            'has_data': im.has_data, 'users': im.users,
            'packed': [{'bytes': p.packed_file.size,
                         'sha256': hashlib.sha256(bytes(p.packed_file.data)).hexdigest()} for p in packed]})
    depsgraph = bpy.context.evaluated_depsgraph_get()
    return {
        'blender_version': bpy.app.version_string, 'blender_build_hash': bpy.app.build_hash.decode(),
        'filepath': bpy.data.filepath, 'active_scene': scene.name,
        'scenes': [{'name': s.name, 'objects': sorted(o.name for o in s.objects),
                    'custom_properties': custom_properties(s)} for s in bpy.data.scenes],
        'units': {'system': scene.unit_settings.system, 'length_unit': scene.unit_settings.length_unit,
                  'scale_length': scene.unit_settings.scale_length},
        'boat_roots': [o.name for o in roots],
        'boat_counts': dict(Counter(o.type for o in boat)),
        'all_object_counts': dict(Counter(o.type for o in objects)),
        'boat_names': sorted(o.name for o in boat),
        'evaluated_boat_meshes': evaluated_boat,
        'boat_bounds_base': bounds(boat),
        'boat_bounds_evaluated': bounds([o.evaluated_get(depsgraph) for o in boat]),
        'collections': [{'name': c.name, 'objects': sorted(o.name for o in c.objects),
                         'hide_render': c.hide_render, 'hide_viewport': c.hide_viewport,
                         'hide_select': c.hide_select} for c in bpy.data.collections],
        'objects': [object_record(o) for o in objects],
        'images': images,
        'linked_libraries': [lib.filepath for lib in bpy.data.libraries],
        'actions': [a.name for a in bpy.data.actions],
        'text_blocks': [t.name for t in bpy.data.texts],
        'materials': [{'name': m.name, 'use_nodes': m.use_nodes,
                       'nodes': [{'name': n.name, 'type': n.bl_idname,
                                  'image': n.image.name if n.type == 'TEX_IMAGE' and n.image else None}
                                 for n in m.node_tree.nodes] if m.node_tree else [],
                       'links': sorted([l.from_node.name, l.from_socket.name, l.to_node.name, l.to_socket.name]
                                       for l in m.node_tree.links) if m.node_tree else []}
                      for m in bpy.data.materials],
    }


def main():
    args = sys.argv[sys.argv.index('--') + 1:]
    mode, source, output = args
    if mode == 'blend':
        status = bpy.ops.wm.open_mainfile(filepath=str(Path(source).resolve()), load_ui=False, use_scripts=False)
    elif mode == 'gltf':
        bpy.ops.wm.read_factory_settings(use_empty=True)
        status = bpy.ops.import_scene.gltf(filepath=str(Path(source).resolve()))
    else:
        raise ValueError(mode)
    assert status == {'FINISHED'}, status
    data = snapshot()
    Path(output).write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8')
    print('AUDIT_RESULT', json.dumps({'source': source, 'output': output,
        'boat_counts': data['boat_counts'], 'all_counts': data['all_object_counts'],
        'packed_images': sum(bool(i['packed']) for i in data['images']),
        'boat_bounds_evaluated': data['boat_bounds_evaluated']}))


if __name__ == '__main__':
    main()
