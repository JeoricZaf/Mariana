from pathlib import Path
import bpy,json
OUT=Path(__file__).resolve().parent
source=OUT.parents[2].parent/'3d models/Philippine_Fishing_Boat.blend'
name='Hull - open editable quad shell'
def snapshot(o):
    return {'v':[list(v.co) for v in o.data.vertices],'p':[list(p.vertices) for p in o.data.polygons],'uv':[[list(d.uv) for d in u.data] for u in o.data.uv_layers],'matrix':[list(r) for r in o.matrix_world],'parent':o.parent.name if o.parent else None}
bpy.ops.wm.open_mainfile(filepath=str(source))
a=snapshot(bpy.data.objects[name]); bpy.context.view_layer.update(); a2=snapshot(bpy.data.objects[name])
bpy.ops.wm.open_mainfile(filepath=str(OUT/'Fifth_Tide_Moderate_Material_Studies.blend'))
b=snapshot(bpy.data.objects[name]); bpy.context.window.scene=bpy.data.scenes['00 Supplied boat reference']; bpy.context.view_layer.update(); b2=snapshot(bpy.data.objects[name]); c=snapshot(bpy.data.objects['BOAT STUDY | '+name])
for label,other in [('source evaluated',a2),('saved',b),('saved evaluated',b2),('copy',c)]:
    print(label)
    for k in a:
        if a[k]!=other[k]:
            if k in {'v','p','uv'}:
                diffs=[(i,x,y) for i,(x,y) in enumerate(zip(a[k],other[k])) if x!=y]
                print(k,'different length',len(a[k]),len(other[k]),'first',str(diffs[:2])[:300])
            else: print(k,a[k],other[k])
