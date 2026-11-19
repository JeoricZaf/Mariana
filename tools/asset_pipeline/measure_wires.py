# Read-only: wire polylines in village_game.blend vs poles and buildings.
import bpy, json, re
from mathutils import Vector
from mathutils.bvhtree import BVHTree
objs = bpy.data.objects
names = sorted({o.name.split('/')[0] for o in objs})
poles = sorted({o.name.split('/')[0] for o in objs if 'pole' in o.name.lower() and '/LOD' in o.name})
out = {'poles': {}}
for p in poles:
    o = next(o for o in objs if o.name.startswith(p + '/LOD'))
    out['poles'][p] = [list(o.matrix_world.translation), o.matrix_world.to_euler().z]
def polylines(o):
    segs = []
    me = o.data
    for f in me.polygons:
        v = [o.matrix_world @ me.vertices[i].co for i in f.vertices]
        segs.append(((v[0] + v[3]) / 2, (v[1] + v[2]) / 2))
    lines = []
    for a, b in segs:
        if lines and (lines[-1][-1] - a).length < 1e-4:
            lines[-1].append(b)
        else:
            lines.append([a, b])
    return lines
# building BVH from LOD0 opaque meshes (not plants/terrain/wires/poles)
skip = ('terrain', 'palm', 'grass', 'scrub', 'banana', 'tree', 'wire', 'pole', 'ground_detail')
verts, polys, owner = [], [], []
best = {}
for o in objs:
    if o.type != 'MESH' or '/LOD' not in o.name or 'cutout' in o.name or any(s in o.name.lower() for s in skip): continue
    g, lvl = o.name.split('/')[0], int(o.name.split('/LOD')[1][0])
    if g not in best or lvl < best[g][0]: best[g] = (lvl, o)
for lvl, o in best.values():
    W = o.matrix_world; n0 = len(verts)
    verts += [W @ v.co for v in o.data.vertices]
    for p in o.data.polygons:
        polys.append(tuple(n0 + i for i in p.vertices)); owner.append(o.name.split('/')[0])
bvh = BVHTree.FromPolygons(verts, polys)
for wn in ('overhead_catenary_wires', 'electric_drop_wires'):
    o = objs.get(wn)
    if not o: out[wn] = None; continue
    res = []
    for line in polylines(o):
        hits = set()
        for a, b in zip(line, line[1:]):
            d = b - a
            loc, n, idx, dist = bvh.ray_cast(a, d.normalized(), d.length)
            if loc is not None: hits.add(owner[idx])
        ends = []
        for e in (line[0], line[-1]):
            loc, n, idx, dist = bvh.find_nearest(e)
            pd = min(((Vector(v[0]).xy - e.xy).length, k) for k, v in out['poles'].items())
            ends.append(dict(p=[round(c, 2) for c in e], building=owner[idx] if idx is not None else None, bdist=round(dist, 3) if dist is not None else None, pole=pd[1], pole_xy=round(pd[0], 2)))
        sag = max((line[0].lerp(line[-1], i / (len(line) - 1)).z - q.z) for i, q in enumerate(line))
        under = set()
        for a, b in zip(line, line[1:]):
            for k in range(4):
                q = a.lerp(b, k / 4)
                if (q.xy - line[-1].xy).length < 1.5: continue
                loc, n, idx, dist = bvh.ray_cast(q, Vector((0, 0, -1)), 15)
                if loc is not None and dist < 4: under.add(owner[idx])
        res.append(dict(under=sorted(under), n=len(line), len=round(sum((b - a).length for a, b in zip(line, line[1:])), 2), sag=round(sag, 3), ends=ends, cuts=sorted(hits)))
    out[wn] = res
print('JSON' + json.dumps(out))
