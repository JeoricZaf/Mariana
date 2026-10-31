"""Read-only Blender source inspection; report is written only beside this script."""
import bpy, json
from pathlib import Path
from mathutils import Vector
OUT=Path(__file__).resolve().parent
src=OUT.parents[2].parent/'3d models'/'Philippine_Fishing_Boat.blend'
bpy.ops.wm.open_mainfile(filepath=str(src))
meshes=[o for o in bpy.data.objects if o.type=='MESH' and any(c.name[:2] in {'01','02','03','04','05','06','07'} for c in o.users_collection)]
points=[o.matrix_world@Vector(v) for o in meshes for v in o.bound_box]
report={'blender':bpy.app.version_string,'source':str(src),'scenes':[s.name for s in bpy.data.scenes],'boat_mesh_count':len(meshes),'bounds_min':[min(v[i] for v in points) for i in range(3)],'bounds_max':[max(v[i] for v in points) for i in range(3)],'collections':[c.name for c in bpy.data.collections],'images':[{'name':i.name,'packed':bool(i.packed_file),'filepath':i.filepath} for i in bpy.data.images],'materials':[m.name for m in bpy.data.materials],'objects':[{'name':o.name,'materials':[m.name if m else None for m in o.data.materials],'vertices':len(o.data.vertices),'dimensions':list(o.dimensions),'collections':[c.name for c in o.users_collection]} for o in meshes]}
(OUT/'source-inspection.json').write_text(json.dumps(report,indent=2))
print('SOURCE_INSPECTION',json.dumps({k:v for k,v in report.items() if k!='objects'},indent=2))
