"""Independent saved-source/preview/dependency/preservation checks in Blender.
Only report files and a small portability proof are written beside this script.
"""
from pathlib import Path
import bpy, json, hashlib, math, re, struct
import numpy as np
from mathutils import Vector
OUT=Path(__file__).resolve().parent
manifest=json.loads((OUT/'study-manifest.json').read_text())
blend=OUT/manifest['blend']
bpy.ops.wm.open_mainfile(filepath=str(blend))
assert set(s.name for s in bpy.data.scenes)=={'00 Supplied boat reference',*manifest['study_scene_names']}

def digest(o):
    m=o.data
    p={'vertices':[list(v.co) for v in m.vertices],'faces':[list(f.vertices) for f in m.polygons],
       'uv':[[list(d.uv) for d in uv.data] for uv in m.uv_layers],
       'matrix':[list(r) for r in o.matrix_world]}
    return hashlib.sha256(json.dumps(p,sort_keys=True).encode()).hexdigest()

def modifier_signature(o):
    props={'BEVEL':('width','segments','limit_method'),'SOLIDIFY':('thickness','offset'),'WEIGHTED_NORMAL':('weight',)}
    return [(m.type,{k:getattr(m,k) for k in props.get(m.type,())}) for m in o.modifiers]

reference=bpy.data.scenes['00 Supplied boat reference']
boat=bpy.data.scenes['01 Boat material application']
assert len(manifest['source_mesh_digests'])==169
# Blender only evaluates world matrices for the active scene's dependency graph.
bpy.context.window.scene=reference; bpy.context.view_layer.update()
reference_digests={name:digest(reference.objects[name]) for name in manifest['source_mesh_digests']}
bpy.context.window.scene=boat; bpy.context.view_layer.update()
for name,expected in manifest['source_mesh_digests'].items():
    a=reference.objects[name]; b=boat.objects['BOAT STUDY | '+name]
    assert reference_digests[name]==expected,('reference geometry',name)
    assert digest(b)==expected,('study geometry',name)
    assert modifier_signature(a)==modifier_signature(b),('modifiers',name)
    assert a.data!=b.data,('independent editability',name)
    assert all(v.is_finite if hasattr(v,'is_finite') else all(math.isfinite(f) for f in v.co) for v in b.data.vertices)
    assert len(a.data.materials)==len(b.data.materials)
assert not list(bpy.data.libraries),'Linked external blend libraries'
fileimages=[i for i in bpy.data.images if i.source=='FILE']
assert len(fileimages)==7,len(fileimages)
assert all(i.packed_file and len(i.packed_file.data)>0 for i in fileimages),'Unpacked texture dependency'
assert all(f.filepath=='<builtin>' or f.packed_file for f in bpy.data.fonts),'External font dependency'
assert not list(bpy.data.movieclips) and not list(bpy.data.volumes)
families={}
for family,names in manifest['family_materials'].items():
    assert names,('Missing family',family)
    families[family]=len(names)
    for name in names:
        m=bpy.data.materials[name]; nodes=m.node_tree.nodes; bs=nodes['Physical surface']
        assert all(bs.inputs[k].is_linked for k in ('Base Color','Roughness','Normal'))
        assert nodes['WEAR STRENGTH - moderate'].outputs[0].is_linked
        assert nodes['Wear amount'].outputs[0].is_linked
        assert len(m.node_tree.links)>15
for sname in manifest['study_scene_names']:
    s=bpy.data.scenes[sname]
    assert s.camera and s.render.engine=='CYCLES'
    for o in s.objects:
        if o.type in {'MESH','CURVE'}:
            assert not re.search(r'\b(dog|hands?|glove|sleeve|fisherman)\b',o.name,re.I),o.name
            assert all(m is not None for m in o.data.materials),(sname,o.name)
            if o.type=='MESH': assert not o.data.validate(verbose=True),o.name

# Decode the real PNGs, not merely their filenames or Blender render-return codes.
previews=[]
for filename in manifest['previews']:
    p=OUT/filename
    assert p.stat().st_mtime>=blend.stat().st_mtime,('Stale preview',filename)
    raw=p.read_bytes(); assert raw[:8]==b'\x89PNG\r\n\x1a\n'
    dimensions=list(struct.unpack('>II',raw[16:24])); assert dimensions==[1600,1100]
    image=bpy.data.images.load(str(p),check_existing=False)
    pixels=np.empty(len(image.pixels),dtype=np.float32); image.pixels.foreach_get(pixels)
    rgb=pixels.reshape(-1,4)[:,:3]
    assert np.isfinite(rgb).all()
    std=float(rgb.std()); assert std>.03,('Blank/flat preview',filename,std)
    previews.append({'file':filename,'dimensions':dimensions,'bytes':len(raw),'sha256':hashlib.sha256(raw).hexdigest(),'decoded_rgb_stddev':std})
    bpy.data.images.remove(image)

# Make external image paths intentionally unavailable IN MEMORY, then prove a
# real background render still works. Saved .blend and external files untouched.
for image in fileimages: image.filepath='Z:/UNAVAILABLE_FOR_SELF_CONTAINMENT_TEST/'+image.name+'.png'
proof=bpy.data.scenes['02 Six material specimens']; bpy.context.window.scene=proof
proof.render.resolution_percentage=25; proof.cycles.samples=16
proof.render.filepath=str(OUT/'self-containment-check.png')
bpy.ops.render.render(write_still=True,scene=proof.name)
assert (OUT/'self-containment-check.png').stat().st_size>10000
# The retained reference actually USES the seven packed source image textures.
bpy.context.window.scene=reference
reference.render.engine='CYCLES'; reference.cycles.device='CPU'; reference.cycles.samples=16
reference.render.resolution_x=400; reference.render.resolution_y=275; reference.render.resolution_percentage=100
reference.render.image_settings.file_format='PNG'
reference.render.filepath=str(OUT/'packed-reference-check.png')
bpy.ops.render.render(write_still=True,scene=reference.name)
assert (OUT/'packed-reference-check.png').stat().st_size>10000
baseline=json.loads((OUT/'preservation-before.json').read_text())
changed=[p for p,sha in baseline.items() if not Path(p).exists() or hashlib.sha256(Path(p).read_bytes()).hexdigest()!=sha]
# Query metadata can be refreshed by Graphify/concurrent workers. Do not write
# outside ownership to conceal or restore that observed difference.
volatile=[p for p in changed if Path(p).as_posix().endswith('graphify-out/cache/last_query_stamp')]
critical=[p for p in changed if p not in volatile]
assert not critical,('Source/runtime/graph content changed',critical)
# Source actual bounds; excluded startup cube is intentionally not counted.
bpy.context.window.scene=boat; bpy.context.view_layer.update()
boatobjects=[o for o in boat.objects if o.type=='MESH' and o.get('source_object')]
points=[o.matrix_world@Vector(v) for o in boatobjects for v in o.bound_box]
dimensions=[max(v[i] for v in points)-min(v[i] for v in points) for i in range(3)]
report={'status':'PASS_WITH_SCOPE_OBSERVATION' if volatile else 'PASS','blender':bpy.app.version_string,'blend':blend.name,'blend_bytes':blend.stat().st_size,
'blend_sha256':hashlib.sha256(blend.read_bytes()).hexdigest(),'scenes':[s.name for s in bpy.data.scenes],
'boat_meshes_unchanged':len(boatobjects),'boat_bounds_m':dimensions,'modifiers_preserved':True,
'families':families,'packed_source_images':len(fileimages),'linked_libraries':0,
'previews':previews,'self_containment_render':'self-containment-check.png',
'packed_reference_render':'packed-reference-check.png',
'preservation_files_checked':len(baseline),'preservation_content_mismatches':critical,
'observed_query_metadata_changes':volatile,
'notes':['Source README claims 184 meshes; actual seven boat collections contain 169 mesh objects. Unrelated default cube is not part of the boat.','Procedural Blender shaders are not runtime-ready PBR maps. No game integration, gameplay verification or realism signoff.']}
(OUT/'verification.json').write_text(json.dumps(report,indent=2))
print('VERIFICATION_PASS',json.dumps(report,indent=2))
