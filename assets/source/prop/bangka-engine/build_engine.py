# Builds assets/source/prop/bangka-engine/bangka-engine.blend from the Poly Haven portable_generator (CC0).
# Usage: blender -b --python build_engine.py -- <gltf> <out.blend> <tex_dir> <target_tris>
# Engine: generator frame/tank/panel/alternator stripped, sub-4 cm bits dropped, UV-preserving planar dissolve
# to ~target triangles, original Poly Haven diffuse kept. Own work: bell cap, coupling, shaft stub, fuel tank,
# tank straps (procedural grime baked to one PNG).
import bpy, sys, math, os
from mathutils import Vector, Matrix

args = sys.argv[sys.argv.index('--') + 1:]
gltf, out_blend, tex_dir, target = args[0], args[1], args[2], int(args[3])
SCALE = 1.4
os.makedirs(tex_dir, exist_ok=True)

bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.gltf(filepath=gltf)
sc = bpy.context.scene


def bb(o):
    ws = [o.matrix_world @ Vector(c) for c in o.bound_box]
    return (Vector((min(v.x for v in ws), min(v.y for v in ws), min(v.z for v in ws))),
            Vector((max(v.x for v in ws), max(v.y for v in ws), max(v.z for v in ws))))


def sel(objs, active):
    bpy.ops.object.select_all(action='DESELECT')
    for o in objs:
        o.select_set(True)
    bpy.context.view_layer.objects.active = active


def tris(o):
    return sum(len(p.vertices) - 2 for p in o.data.polygons)


main = bpy.data.objects['portable_generator']
for o in list(sc.objects):
    if o is not main:
        bpy.data.objects.remove(o)
sel([main], main)
bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.separate(type='LOOSE'); bpy.ops.object.mode_set(mode='OBJECT')


def strip(o):
    mn, mx = bb(o); s = mx - mn
    return (mn.x > 0.08 or mn.z > 0.32 or s.x > 0.6 or s.y > 0.45
            or (max(abs(mn.y), abs(mx.y)) > 0.255 and s.y < 0.06)
            or max(s) < 0.04 or mx.z < 0.06)


for o in [o for o in sc.objects if o.type == 'MESH' and strip(o)]:
    bpy.data.objects.remove(o)
parts = [o for o in sc.objects if o.type == 'MESH']
sel(parts, parts[0]); bpy.ops.object.join()
eng = bpy.context.view_layer.objects.active; eng.name = 'bangka-engine'
bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT')
bpy.ops.mesh.remove_doubles(threshold=0.0002); bpy.ops.object.mode_set(mode='OBJECT')
for ang in (2, 4, 6, 8, 10, 12, 15, 18, 22, 26, 30, 34):
    m = eng.modifiers.new('dec', 'DECIMATE'); m.decimate_type = 'DISSOLVE'
    m.angle_limit = math.radians(ang); m.delimit = {'UV', 'SEAM', 'MATERIAL'}
    dg = bpy.context.evaluated_depsgraph_get(); me = eng.evaluated_get(dg).to_mesh()
    t = sum(len(p.vertices) - 2 for p in me.polygons); eng.evaluated_get(dg).to_mesh_clear()
    if t <= target or ang == 34:
        bpy.ops.object.modifier_apply(modifier='dec'); break
    eng.modifiers.remove(m)
bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT')
bpy.ops.mesh.quads_convert_to_tris(); bpy.ops.object.mode_set(mode='OBJECT')

# Poly Haven materials -> direct Principled with Base Color image only, PNG copy beside the source
for mat in eng.data.materials:
    nt = mat.node_tree; p = next(n for n in nt.nodes if n.type == 'BSDF_PRINCIPLED')
    img = None
    if p.inputs['Base Color'].is_linked:
        img = p.inputs['Base Color'].links[0].from_node.image
    pname = p.name
    for name in [n.name for n in nt.nodes if n.name != pname and n.type != 'OUTPUT_MATERIAL']:
        nt.nodes.remove(nt.nodes[name])
    p = nt.nodes[pname]
    for s in p.inputs:
        for l in list(s.links):
            nt.links.remove(l)
    if img:
        png = bpy.data.images.load(os.path.join(tex_dir, 'engine-color.png'))  # pre-converted from the PH diffuse jpg
        tn = nt.nodes.new('ShaderNodeTexImage'); tn.image = png; tn.interpolation = 'Linear'; tn.extension = 'REPEAT'
        nt.links.new(tn.outputs['Color'], p.inputs['Base Color'])
    p.inputs['Metallic'].default_value = 0.0; p.inputs['Roughness'].default_value = 0.75


def mat_proc(name, base, grime, scale):
    m = bpy.data.materials.new(name); m.use_nodes = True; nt = m.node_tree; p = nt.nodes['Principled BSDF']
    n = nt.nodes.new('ShaderNodeTexNoise'); n.inputs['Scale'].default_value = scale; n.inputs['Detail'].default_value = 8
    r = nt.nodes.new('ShaderNodeValToRGB')
    r.color_ramp.elements[0].position = 0.45; r.color_ramp.elements[1].position = 0.72
    r.color_ramp.elements[0].color = (*base, 1); r.color_ramp.elements[1].color = (*grime, 1)
    nt.links.new(n.outputs['Fac'], r.inputs['Fac']); nt.links.new(r.outputs['Color'], p.inputs['Base Color'])
    return m


steel = mat_proc('own_steel', (0.10, 0.10, 0.095), (0.17, 0.13, 0.09), 18.0)
tankm = mat_proc('own_tank', (0.46, 0.33, 0.06), (0.22, 0.15, 0.07), 7.0)
own = []


def add(o, m, name):
    o.data.materials.append(m); o.name = name; own.append(o); return o


Y0, Z0 = -0.085, 0.21  # bell-housing axis (source units)
bpy.ops.mesh.primitive_cylinder_add(vertices=24, radius=0.125, depth=0.02, location=(0.087, Y0, Z0), rotation=(0, math.pi / 2, 0))
add(bpy.context.object, steel, 'own_bell_cap')
bpy.ops.mesh.primitive_cylinder_add(vertices=16, radius=0.045, depth=0.05, location=(0.12, Y0, Z0), rotation=(0, math.pi / 2, 0))
add(bpy.context.object, steel, 'own_coupling')
bpy.ops.mesh.primitive_cylinder_add(vertices=12, radius=0.018, depth=0.06, location=(0.175, Y0, Z0), rotation=(0, math.pi / 2, 0))
add(bpy.context.object, steel, 'own_shaft_stub')
bpy.ops.mesh.primitive_cube_add(size=1, location=(-0.16, -0.06, 0.41)); t = bpy.context.object; t.scale = (0.30, 0.24, 0.12)
sel([t], t); bpy.ops.object.transform_apply(scale=True)
bv = t.modifiers.new('bv', 'BEVEL'); bv.width = 0.03; bv.segments = 2; bpy.ops.object.modifier_apply(modifier='bv')
add(t, tankm, 'own_fuel_tank')
bpy.ops.mesh.primitive_cylinder_add(vertices=12, radius=0.03, depth=0.03, location=(-0.22, -0.06, 0.48))
add(bpy.context.object, steel, 'own_fuel_cap')
for i, y in enumerate((-0.15, 0.03)):
    bpy.ops.mesh.primitive_cube_add(size=1, location=(-0.16, y, 0.345)); b = bpy.context.object; b.scale = (0.26, 0.02, 0.04)
    sel([b], b); bpy.ops.object.transform_apply(scale=True); add(b, steel, f'own_tank_strap_{i}')
sel(own, own[0]); bpy.ops.object.join(); parts_obj = bpy.context.view_layer.objects.active; parts_obj.name = 'bangka-engine-parts'

# bake own procedural grime into one PNG on a fresh UV
sel([parts_obj], parts_obj)
while parts_obj.data.uv_layers:
    parts_obj.data.uv_layers.remove(parts_obj.data.uv_layers[0])
parts_obj.data.uv_layers.new(name='UVMap')
bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT')
bpy.ops.uv.smart_project(angle_limit=math.radians(66), island_margin=0.01); bpy.ops.object.mode_set(mode='OBJECT')
pimg = bpy.data.images.new('parts-color', 512, 512)
for mat in parts_obj.data.materials:
    tn = mat.node_tree.nodes.new('ShaderNodeTexImage'); tn.image = pimg; mat.node_tree.nodes.active = tn
sc.render.engine = 'CYCLES'; sc.cycles.samples = 8; sc.cycles.device = 'CPU'
bk = sc.render.bake; bk.use_selected_to_active = False; bk.margin = 4
bk.use_pass_direct = False; bk.use_pass_indirect = False; bk.use_pass_color = True
bpy.ops.object.bake(type='DIFFUSE')
pimg.filepath_raw = os.path.join(tex_dir, 'parts-color.png'); pimg.file_format = 'PNG'; pimg.save()
pm = bpy.data.materials.new('bangka-engine-parts'); pm.use_nodes = True; pnt = pm.node_tree; pp = pnt.nodes['Principled BSDF']
tn = pnt.nodes.new('ShaderNodeTexImage'); tn.image = pimg; tn.interpolation = 'Linear'; tn.extension = 'REPEAT'
pnt.links.new(tn.outputs['Color'], pp.inputs['Base Color']); pp.inputs['Roughness'].default_value = 0.7
parts_obj.data.materials.clear(); parts_obj.data.materials.append(pm)
bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT')
bpy.ops.mesh.quads_convert_to_tris(); bpy.ops.object.mode_set(mode='OBJECT')

# scale + recentre: bottom at Z=0, centred in X/Y on the engine body
objs = [eng, parts_obj]
for o in objs:
    o.matrix_world = Matrix.Scale(SCALE, 4) @ o.matrix_world
bpy.context.view_layer.update()
mn, mx = bb(eng)
off = Vector((-(mn.x + mx.x) / 2, -(mn.y + mx.y) / 2, -mn.z))
for o in objs:
    o.matrix_world = Matrix.Translation(off) @ o.matrix_world
    sel([o], o); bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
allmn = Vector((min(bb(o)[0].x for o in objs), min(bb(o)[0].y for o in objs), min(bb(o)[0].z for o in objs)))
allmx = Vector((max(bb(o)[1].x for o in objs), max(bb(o)[1].y for o in objs), max(bb(o)[1].z for o in objs)))
stub = Vector((0.205, Y0, Z0)) * SCALE + off

col = bpy.data.collections.new('bangka-engine'); sc.collection.children.link(col)
for o in objs:
    sc.collection.objects.unlink(o); col.objects.link(o)
for mm in list(bpy.data.materials):
    if mm.users == 0:
        bpy.data.materials.remove(mm)
for im in list(bpy.data.images):
    if im.users == 0:
        bpy.data.images.remove(im)
bpy.ops.wm.save_as_mainfile(filepath=out_blend, relative_remap=True)
print('ENGINE', dict(tris=tris(eng) + tris(parts_obj), engine_tris=tris(eng), parts_tris=tris(parts_obj),
                     size=[round(v, 3) for v in (allmx - allmn)], shaft_stub_end=[round(v, 3) for v in stub]))
