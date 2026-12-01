# Builds assets/source/prop/jerrycan/jerrycan.blend from Poly Haven plastic_jerrycan (CC0).
# Usage: blender -b --python build_jerrycan.py -- <gltf> <out.blend> <tex_dir> <target_tris>
# Expects <tex_dir>/jerrycan-color.png (PNG copy of the Poly Haven diffuse jpg).
import bpy, sys, math, os
from mathutils import Vector, Matrix

args = sys.argv[sys.argv.index('--') + 1:]
gltf, out_blend, tex_dir, target = args[0], args[1], args[2], int(args[3])
bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.gltf(filepath=gltf)
sc = bpy.context.scene
o = next(x for x in sc.objects if x.type == 'MESH')
for x in list(sc.objects):
    if x is not o:
        bpy.data.objects.remove(x)
bpy.ops.object.select_all(action='DESELECT'); o.select_set(True); bpy.context.view_layer.objects.active = o
bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)


def tris(ob):
    return sum(len(p.vertices) - 2 for p in ob.data.polygons)


for ang in (1, 2, 4, 6, 8, 10, 12, 15, 18, 22):
    m = o.modifiers.new('dec', 'DECIMATE'); m.decimate_type = 'DISSOLVE'
    m.angle_limit = math.radians(ang); m.delimit = {'UV', 'SEAM', 'MATERIAL'}
    dg = bpy.context.evaluated_depsgraph_get(); me = o.evaluated_get(dg).to_mesh()
    t = sum(len(p.vertices) - 2 for p in me.polygons); o.evaluated_get(dg).to_mesh_clear()
    if t <= target or ang == 22:
        bpy.ops.object.modifier_apply(modifier='dec'); break
    o.modifiers.remove(m)
bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT')
bpy.ops.mesh.quads_convert_to_tris(); bpy.ops.object.mode_set(mode='OBJECT')

mat = o.data.materials[0]; nt = mat.node_tree
p = next(n for n in nt.nodes if n.type == 'BSDF_PRINCIPLED'); pname = p.name
for name in [n.name for n in nt.nodes if n.name != pname and n.type != 'OUTPUT_MATERIAL']:
    nt.nodes.remove(nt.nodes[name])
p = nt.nodes[pname]
for s in p.inputs:
    for l in list(s.links):
        nt.links.remove(l)
tn = nt.nodes.new('ShaderNodeTexImage'); tn.image = bpy.data.images.load(os.path.join(tex_dir, 'jerrycan-color.png'))
tn.interpolation = 'Linear'; tn.extension = 'REPEAT'
nt.links.new(tn.outputs['Color'], p.inputs['Base Color'])
p.inputs['Metallic'].default_value = 0.0; p.inputs['Roughness'].default_value = 0.6
mat.name = 'jerrycan'; o.name = 'jerrycan'

ws = [o.matrix_world @ v.co for v in o.data.vertices]
mn = Vector((min(v.x for v in ws), min(v.y for v in ws), min(v.z for v in ws)))
mx = Vector((max(v.x for v in ws), max(v.y for v in ws), max(v.z for v in ws)))
o.matrix_world = Matrix.Translation(Vector((-(mn.x + mx.x) / 2, -(mn.y + mx.y) / 2, -mn.z))) @ o.matrix_world
bpy.ops.object.transform_apply(location=True)
col = bpy.data.collections.new('jerrycan'); sc.collection.children.link(col)
sc.collection.objects.unlink(o); col.objects.link(o)
for im in list(bpy.data.images):
    if im.users == 0:
        bpy.data.images.remove(im)
bpy.ops.wm.save_as_mainfile(filepath=out_blend, relative_remap=True)
print('JERRYCAN', dict(tris=tris(o), size=[round(v, 3) for v in (mx - mn)]))
