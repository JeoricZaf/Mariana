"""Reopen the saved self-contained .blend and render three actual previews."""
from pathlib import Path
import bpy, json, sys, time
OUT=Path(__file__).resolve().parent
bpy.ops.wm.open_mainfile(filepath=str(OUT/'Fifth_Tide_Moderate_Material_Studies.blend'))
scenes=['02 Six material specimens','01 Boat material application','03 In-scope tool finish studies']
if '--' in sys.argv:
    selected=sys.argv[sys.argv.index('--')+1:]
    if selected: scenes=[s for s in scenes if s[:2] in selected]
report=[]
for name in scenes:
    s=bpy.data.scenes[name]; bpy.context.window.scene=s
    target=OUT/s.render.filepath.replace('\\','/').rsplit('/',1)[-1]
    assert target.parent==OUT
    s.render.filepath=str(target)
    start=time.monotonic()
    bpy.ops.render.render(write_still=True,scene=name)
    assert target.exists() and target.stat().st_size>10000
    report.append({'scene':name,'preview':target.name,'bytes':target.stat().st_size,'seconds':round(time.monotonic()-start,2),'engine':s.render.engine,'samples':s.cycles.samples,'resolution':[s.render.resolution_x,s.render.resolution_y]})
    print('RENDERED_PREVIEW',json.dumps(report[-1]))
(OUT/'render-results.json').write_text(json.dumps(report,indent=2))
