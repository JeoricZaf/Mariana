"""Run using Blender --background Philippine_Fishing_Boat.blend --python validate_boat.py."""
from pathlib import Path
import json
import math
import struct
import bpy
from mathutils import Vector

out=Path(__file__).resolve().parent
scene=bpy.context.scene
assert scene.name=='Philippine Fishing Boat'
root=next(o for o in scene.objects if o.type=='EMPTY' and o.name.startswith('BOAT'))
boat=[o for o in root.children_recursive if o.type=='MESH']
assert len(boat)==184
assert len(bpy.data.objects['Hull - open editable quad shell'].modifiers)==2
assert all(im.packed_file for im in bpy.data.images if im.name.endswith(' finish'))
assert len([im for im in bpy.data.images if im.packed_file])==7
assert all(all(math.isfinite(c) for v in o.data.vertices for c in v.co) for o in boat)

doc=json.loads((out/'Philippine_Fishing_Boat.gltf').read_text())
assert doc['asset']['version']=='2.0'
assert len(doc['meshes'])==184
assert not doc.get('cameras')
assert not any('Studio' in n.get('name','') for n in doc['nodes'])
for entry in doc['buffers']:
    p=out/entry['uri']
    assert p.is_file() and p.stat().st_size==entry['byteLength']
for entry in doc.get('images',[]):
    assert (out/entry['uri']).is_file(),entry['uri']
buffers=[(out/e['uri']).read_bytes() for e in doc['buffers']]
for a in doc['accessors']:
    if a['componentType']==5126 and 'bufferView' in a:
        v=doc['bufferViews'][a['bufferView']]
        channels={'SCALAR':1,'VEC2':2,'VEC3':3,'VEC4':4,'MAT4':16}[a['type']]
        stride=v.get('byteStride',channels*4)
        offset=v.get('byteOffset',0)+a.get('byteOffset',0)
        for i in range(a['count']):
            values=struct.unpack_from('<'+'f'*channels,buffers[v['buffer']],offset+i*stride)
            assert all(math.isfinite(x) for x in values)

def bounds(objects):
    points=[o.matrix_world@Vector(p) for o in objects for p in o.bound_box]
    return [min(p[i] for p in points) for i in range(3)],[max(p[i] for p in points) for i in range(3)]

bpy.context.view_layer.update()
expected=bounds(boat)
test_scene=bpy.data.scenes.new('glTF round trip validation')
bpy.context.window.scene=test_scene
status=bpy.ops.import_scene.gltf(filepath=str(out/'Philippine_Fishing_Boat.gltf'))
assert status=={'FINISHED'}
imported=[o for o in test_scene.objects if o.type=='MESH']
assert len(imported)==len(boat)
bpy.context.view_layer.update()
actual=bounds(imported)
for a,b in zip(sum(expected,[]),sum(actual,[])):
    assert abs(a-b)<0.03,(expected,actual)
report={'status':'PASS','blend_mesh_objects':len(boat),'gltf_mesh_objects':len(imported),'packed_textures':7,'gltf_materials':len(doc['materials']),'external_resources_found':True,'finite_geometry':True,'bounds_round_trip_tolerance_m':0.03,'dimensions_after_import_m':[round(actual[1][i]-actual[0][i],3) for i in range(3)]}
(out/'validation.json').write_text(json.dumps(report,indent=2))
print(json.dumps(report))
