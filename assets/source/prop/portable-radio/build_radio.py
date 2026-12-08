# Builds assets/source/prop/portable-radio/portable-radio.blend from Sketchfab "Portable FM Radio" (CC-BY 4.0).
# Usage: blender -b --python build_radio.py -- <glb> <out.blend> <tex_dir> <target_tris>
# Writes <tex_dir>/radio-color.png (1024 px PNG of the model's base color map).
import bpy, sys, os
from mathutils import Vector, Matrix

args = sys.argv[sys.argv.index('--') + 1:]
glb, out_blend, tex_dir, target = args[0], args[1], args[2], int(args[3])
bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.gltf(filepath=glb)
sc = bpy.context.scene
meshes = [x for x in sc.objects if x.type == 'MESH']
# The body is the densest part; the strap, antenna and knobs are smaller.
body = max(meshes, key=lambda x: len(x.data.polygons))
body_ids = len(body.data.vertices)
bpy.ops.object.select_all(action='DESELECT')
for x in meshes:
    x.select_set(True)
bpy.context.view_layer.objects.active = body
bpy.ops.object.parent_clear(type='CLEAR_KEEP_TRANSFORM')
bpy.ops.object.join()
o = bpy.context.view_layer.objects.active
for x in list(sc.objects):
    if x is not o:
        bpy.data.objects.remove(x)
# glTF front (+Z) imports as Blender -Y; the static exporter's runtime -Z is Blender -X.
o.matrix_world = Matrix.Rotation(-1.5707963, 4, 'Z') @ o.matrix_world
bpy.ops.object.select_all(action='DESELECT'); o.select_set(True); bpy.context.view_layer.objects.active = o
bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
body_ws = [o.data.vertices[i].co for i in range(body_ids)]
body_min = Vector((min(v.x for v in body_ws), min(v.y for v in body_ws), min(v.z for v in body_ws)))
body_max = Vector((max(v.x for v in body_ws), max(v.y for v in body_ws), max(v.z for v in body_ws)))


def tris(ob):
    return sum(len(p.vertices) - 2 for p in ob.data.polygons)


source_tris = tris(o)
m = o.modifiers.new('dec', 'DECIMATE'); m.decimate_type = 'COLLAPSE'
m.ratio = target / source_tris; m.use_collapse_triangulate = True
bpy.ops.object.modifier_apply(modifier='dec')
bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT')
bpy.ops.mesh.quads_convert_to_tris(); bpy.ops.object.mode_set(mode='OBJECT')

mat = o.data.materials[0]; nt = mat.node_tree
p = next(n for n in nt.nodes if n.type == 'BSDF_PRINCIPLED'); pname = p.name
base = next(l.from_node for l in p.inputs['Base Color'].links).image
base.scale(1024, 1024)
os.makedirs(tex_dir, exist_ok=True)
color_path = os.path.join(tex_dir, 'radio-color.png')
base.filepath_raw = color_path; base.file_format = 'PNG'; base.save()
for name in [n.name for n in nt.nodes if n.name != pname and n.type != 'OUTPUT_MATERIAL']:
    nt.nodes.remove(nt.nodes[name])
p = nt.nodes[pname]
for s in p.inputs:
    for l in list(s.links):
        nt.links.remove(l)
tn = nt.nodes.new('ShaderNodeTexImage'); tn.image = bpy.data.images.load(color_path)
tn.interpolation = 'Linear'; tn.extension = 'REPEAT'
nt.links.new(tn.outputs['Color'], p.inputs['Base Color'])
p.inputs['Metallic'].default_value = 0.0; p.inputs['Roughness'].default_value = 0.55
mat.name = 'portable-radio'; o.name = 'portable-radio'; o.data.name = 'portable-radio'

# Match the 30 cm placeholder: scale uniformly so the body (runtime X, Blender Y) is WIDTH metres
# wide, then centre the body in X and Y with the whole radio's bottom at Z = 0.
WIDTH = 0.30
k = WIDTH / (body_max.y - body_min.y)
o.matrix_world = Matrix.Scale(k, 4) @ o.matrix_world
bpy.ops.object.select_all(action='DESELECT'); o.select_set(True); bpy.context.view_layer.objects.active = o
bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
body_min, body_max = body_min * k, body_max * k

ws = [o.matrix_world @ v.co for v in o.data.vertices]
mn = Vector((min(v.x for v in ws), min(v.y for v in ws), min(v.z for v in ws)))
mx = Vector((max(v.x for v in ws), max(v.y for v in ws), max(v.z for v in ws)))
o.matrix_world = Matrix.Translation(Vector((-(body_min.x + body_max.x) / 2, -(body_min.y + body_max.y) / 2, -mn.z))) @ o.matrix_world
bpy.ops.object.transform_apply(location=True)
col = bpy.data.collections.new('portable-radio'); sc.collection.children.link(col)
sc.collection.objects.unlink(o); col.objects.link(o)
for im in list(bpy.data.images):
    if im.users == 0:
        bpy.data.images.remove(im)
bpy.ops.wm.save_as_mainfile(filepath=out_blend, relative_remap=True)
print('RADIO', dict(source_tris=source_tris, tris=tris(o), size=[round(v, 3) for v in (mx - mn)],
                    body=[round(v, 3) for v in (body_max - body_min)]))
