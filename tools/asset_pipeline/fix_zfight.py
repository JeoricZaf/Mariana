"""Remove z-fighting from an assembled village_game.blend (run after patch_village.py).

blender -b --factory-startup <village_game.blend> --python fix_zfight.py -- [--save] [--report out.json]

1. Ground lift: small parts (pads, sills, footings) whose up-facing faces sit flush with the terrain
   are raised so they clear it by LIFT; ground_detail_* drapes are lifted per vertex. Boats and
   tall parts (rocks) are left alone.
2. Self overlaps: in every LOD mesh, same-facing faces closer than FIX are separated. The smaller
   loose part is pushed out along the shared normal to a PUSH gap. Exact duplicates inside one
   part are deleted. Overlaps inside one part that are not duplicates are only reported.
Repeats until a rescan is clean (max 10 passes). Name-keyed and idempotent: a second run finds nothing.
"""
import sys, json, collections
import bpy, bmesh
import numpy as np
from mathutils import Vector
from mathutils.bvhtree import BVHTree

argv = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
SAVE = '--save' in argv
REPORT_PATH = argv[argv.index('--report') + 1] if '--report' in argv else None
FIX, PUSH = 0.0015, 0.005      # m: fix gaps under 1.5 mm, separate to 5 mm (LOD0 shows only within ~8 m)
LIFT, FLUSH = 0.025, 0.02      # m: ground parts within 2 cm of terrain end up 2.5 cm above it
SKIP = ('terrain_', 'grass', 'scrub', 'palm', 'banana', 'tree_broadleaf', 'hedge', 'wire')
NO_LIFT = ('boat_small', 'boat_mid', 'boat_moored', 'rocks')
FROZEN = {}


def _rot(ax, ay, az):
    cx, sx, cy, sy, cz, sz = np.cos(ax), np.sin(ax), np.cos(ay), np.sin(ay), np.cos(az), np.sin(az)
    return (np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
            @ np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]))


FRAMES = [(_rot(0.31, 0.17, 0.53), np.array([1.37, 0.71, 0.0053])), (_rot(-0.6, 0.41, 1.1), np.array([0.29, 1.91, 0.0031]))]
REPORT = {'lift': {}, 'self': {}, 'unresolved': {}, 'passes': []}


def tris(me):
    me.calc_loop_triangles()
    n = len(me.loop_triangles)
    co = np.empty(len(me.vertices) * 3); me.vertices.foreach_get('co', co); co = co.reshape(-1, 3)
    vi = np.empty(n * 3, int); me.loop_triangles.foreach_get('vertices', vi)
    pi = np.empty(n, int); me.loop_triangles.foreach_get('polygon_index', pi)
    vi = vi.reshape(-1, 3)
    return co[vi], pi, vi


def inside(p, tri):
    a, b, c = tri
    v0, v1, v2 = c - a, b - a, p - a
    d00, d01, d02, d11, d12 = v0 @ v0, v0 @ v1, v0 @ v2, v1 @ v1, v1 @ v2
    den = d00 * d11 - d01 * d01
    if abs(den) < 1e-12:
        return False
    u = (d11 * d02 - d01 * d12) / den; v = (d00 * d12 - d01 * d02) / den
    return u > 0.02 and v > 0.02 and u + v < 0.98


def pairs(T, gap):
    """Same-facing overlapping triangle pairs closer than gap (same test as build/zfight-survey/geo/coplanar.py)."""
    cr = np.cross(T[:, 1] - T[:, 0], T[:, 2] - T[:, 0]); area = np.linalg.norm(cr, axis=1) / 2
    ok = np.where(area > 2e-4)[0]
    nrm = np.zeros_like(cr); nrm[ok] = cr[ok] / (2 * area[ok, None])
    d = (nrm * T[:, 0]).sum(1); cen = T.mean(1)
    key = collections.defaultdict(list)
    qn = np.round(nrm * 25).astype(int); qd = np.floor(d / 0.012).astype(int); cell = np.floor(cen / 3.0).astype(int)
    for i in ok:
        key[(*qn[i], qd[i], *cell[i])].append(i)
    out = []
    for k, idx in key.items():
        own = set(idx); cand = idx + key.get((k[0], k[1], k[2], k[3] + 1, k[4], k[5], k[6]), [])
        for a in idx:
            for b in cand:
                if (b <= a and b in own) or abs(d[a] - d[b]) > max(gap, 0.012) or nrm[a] @ nrm[b] < 0.998:
                    continue
                # true plane separation: |d| alone misreads nearly parallel faces far from the origin
                if max(abs(nrm[b] @ cen[a] - d[b]), abs(nrm[a] @ cen[b] - d[a])) > gap:
                    continue
                if inside(cen[a], T[b]) or inside(cen[b], T[a]):
                    out.append((a, b))
    return out, area, nrm, d


def islands(me):
    """Loose part id per polygon (parts joined by shared vertices)."""
    parent = list(range(len(me.vertices)))
    def find(x):
        while parent[x] != x:
            parent[x] = parent[parent[x]]; x = parent[x]
        return x
    for e in me.edges:
        a, b = find(e.vertices[0]), find(e.vertices[1])
        if a != b:
            parent[a] = b
    return np.array([find(p.vertices[0]) for p in me.polygons]), find


def targets():
    meshes = {}
    for o in bpy.data.objects:
        if o.type == 'MESH' and not any(s in o.name for s in SKIP) and len(o.data.polygons):
            meshes.setdefault(o.data.name, []).append(o)
    return meshes


def preserve_drape_normals(me, original, original_normals, moved):
    """Keep lifted triangles' normals facing the same side of the surface."""
    me.calc_loop_triangles()
    current_normals = [n.vector.copy() for n in me.corner_normals]
    normals = current_normals.copy() if me.has_custom_normals else [(0.0, 0.0, 0.0)] * len(me.loops)
    corrected = False
    for tri in me.loop_triangles:
        if not any(v in moved for v in tri.vertices):
            continue
        a, b, c = original[list(tri.vertices)]
        old_normal = Vector(np.cross(b - a, c - a))
        for loop in tri.loops:
            if old_normal.dot(original_normals[loop]) > 0 and tri.normal.dot(current_normals[loop]) <= 0:
                normals[loop] = tri.normal.copy()
                corrected = True
    if corrected:
        me.normals_split_custom_set(normals)


def carry_plank_sandals(vertices, part_for, lift, parts):
    """Carry the loose sandals on each lifted doorstep by the same amount."""
    groups = collections.defaultdict(list)
    for v in range(len(vertices)):
        groups[part_for(v)].append(v)
    slabs = []
    small = []
    for part, indices in groups.items():
        coords = vertices[indices]
        low, high = coords.min(0), coords.max(0)
        width, depth, height = high - low
        if part in parts and min(width, depth) > 0.4 and height < 0.16:
            slabs.append((low, high, lift[part]))
        elif 0.2 < max(width, depth) < 0.3 and 0.008 < height < 0.04:
            small.append((indices, low, high))
    moved = {}
    for indices, low, high in small:
        support = [dz for base, top, dz in slabs if abs(low[2] - top[2]) < 0.012
                   and np.all(low[:2] >= base[:2]) and np.all(high[:2] <= top[:2])]
        if support:
            moved.update(dict.fromkeys(indices, max(support)))
    return moved


def ground_lift(meshes):
    ter = [o for o in bpy.data.objects if o.type == 'MESH' and o.name.startswith('terrain_')]
    verts, faces = [], []
    for o in ter:
        base = len(verts); M = o.matrix_world
        verts += [M @ v.co for v in o.data.vertices]
        faces += [[base + i for i in p.vertices] for p in o.data.polygons]
    bvh = BVHTree.FromPolygons(verts, faces)
    for name, objs in meshes.items():
        if any(s in objs[0].name for s in NO_LIFT):
            continue
        me = objs[0].data
        T, pi, vi = tris(me)
        cr = np.cross(T[:, 1] - T[:, 0], T[:, 2] - T[:, 0]); ln = np.linalg.norm(cr, axis=1)
        up = np.where((ln > 4e-4) & (cr[:, 2] > 0.95 * ln))[0]
        if not len(up):
            continue
        drape = objs[0].name.startswith('ground_detail')
        footing = objs[0].name.startswith('boathouse/')
        comp, part_for = islands(me)
        co = np.array([v.co[:] for v in me.vertices])
        lift = collections.defaultdict(float)   # part id (or vertex id for drapes) -> metres
        for o in objs:
            M = o.matrix_world
            if abs(M[2][2] - 1) > 1e-4:   # tilted or scaled: not a ground pad
                continue
            for t in up:
                for j, p in enumerate([T[t].mean(0)] if not drape else T[t]):
                    w = M @ Vector(p)
                    hit = bvh.ray_cast(w + Vector((0, 0, 1)), Vector((0, 0, -1)), 2.0)
                    if hit[0] is None or hit[1].z < 0.95:
                        continue
                    dz = w.z - hit[0].z
                    if -0.005 < dz < FLUSH:
                        if drape:
                            vid = int(vi[t][j])
                            lift[vid] = max(lift[vid], LIFT - dz)
                        else:
                            lift[comp[pi[t]]] = max(lift[comp[pi[t]]], LIFT - dz)
        if not lift:
            continue
        if not drape:
            zr = {}
            for i, c in enumerate(comp):
                if c in lift:
                    z = [co[v][2] for v in me.polygons[i].vertices]
                    lo, hi = zr.get(c, (9e9, -9e9)); zr[c] = (min(lo, *z), max(hi, *z))
            # ponytail: height cap keeps rocks/posts/walls planted; raise the cap if a taller slab shows up
            parts = {c for c, (lo, hi) in zr.items() if hi - lo < 0.3}
            if not parts:
                continue
            moved = {}
            for i, c in enumerate(comp):
                if c in parts:
                    for v in me.polygons[i].vertices:
                        if not footing or abs(co[v][2] - zr[c][1]) < 1e-5:
                            moved[v] = lift[c]
            if footing:
                # Lift the shared plinth/cap seam, keeping the footing's top and base planted.
                seam = {tuple(co[v].round(5)): dz for v, dz in moved.items()}
                moved = {v: seam[tuple(p)] for v, p in enumerate(co.round(5)) if tuple(p) in seam}
            if objs[0].name.startswith('house_plank'):
                moved.update(carry_plank_sandals(co, part_for, lift, parts))
        else:
            moved = dict(lift)
            original_normals = [n.vector.copy() for n in me.corner_normals]
        for v, dzv in moved.items():
            me.vertices[v].co.z += dzv
        me.update()
        if drape:
            preserve_drape_normals(me, co, original_normals, moved)
        REPORT['lift'][name] = {'objects': [o.name for o in objs], 'vertices': len(moved),
                                'max_lift_mm': round(max(moved.values()) * 1000, 1)}


def separate(meshes):
    fixed = 0
    for name, objs in meshes.items():
        me = objs[0].data
        T, pi, _ = tris(me)
        ps, area, nrm, d = pairs(T, FIX)
        for R, t in FRAMES:   # hash buckets split some pairs; rescan in tilted frames and merge
            ps = sorted(set(ps) | set(pairs(T @ R + t, FIX)[0]))
        if not ps:
            continue
        comp, _ = islands(me)
        frozen = FROZEN.setdefault(name, collections.Counter())
        part_area = collections.Counter()
        for t in range(len(T)):
            part_area[comp[pi[t]]] += area[t]
        delete, items, bad = set(), [], 0
        rank = lambda c: (part_area[c], c)
        for a, b in ps:
            ca, cb = comp[pi[a]], comp[pi[b]]
            if ca == cb:
                if np.allclose(np.sort(T[a].round(5), 0), np.sort(T[b].round(5), 0)) and pi[a] != pi[b]:
                    delete.add(int(max(pi[a], pi[b])))
                else:
                    bad += 1
                continue
            s, big = (a, b) if rank(ca) < rank(cb) else (b, a)
            sign = 1
            if frozen[comp[pi[s]]] >= 3:        # a part moves at most 3 times (no endless ping-pong):
                if frozen[comp[pi[big]]] >= 3:  # then the bigger one steps back instead
                    bad += 1
                    continue
                s, big, sign = big, s, -1
            items.append((rank(comp[pi[s]]), comp[pi[s]], comp[pi[big]], sign * nrm[s], sign * d[s], sign * d[big]))
        # Layer coincident parts per facing direction, biggest first: a clearly smaller part goes one
        # layer in front of the bigger one; similar-sized neighbours (overlapping rows of slats) only take
        # a different layer, so a row alternates 0/1 instead of climbing.
        level, corr = {}, {}      # (part, rounded normal) -> layer, plane correction
        nbrs = collections.defaultdict(list)
        for _, cs, cb, n, ds, db in items:
            k = tuple(np.round(n, 1))
            nbrs[(cs, k)].append((cb, n, db - ds, ds))
        for (cs, k) in sorted(nbrs, key=lambda x: rank(x[0]), reverse=True):
            taken, floor = set(), 0
            for cb, n, dd, _ in nbrs[(cs, k)]:
                lb = level.get((cb, k), 0); taken.add(lb)
                if part_area[cs] < 0.8 * part_area[cb]:
                    floor = max(floor, lb + 1)
            lv = floor
            while lv in taken:
                lv += 1
            level[(cs, k)] = lv
            nb = nbrs[(cs, k)]
            corr[(cs, k)] = (nb[0][1], max(0.0, max(x[2] for x in nb)), nb[0][3])
        shift = collections.defaultdict(dict)   # part -> {k: (normal, offset)}
        for key, lv in level.items():
            n, c, ds = corr[key]
            if lv:
                shift[key[0]][key[1]] = (n, lv * PUSH + c, ds)
        if bad:
            REPORT['unresolved'][name] = bad
        if not shift and not delete:
            continue
        vparts = collections.defaultdict(set)
        for i, c in enumerate(comp):
            if c in shift:
                vparts[c].update(me.polygons[i].vertices)
        for c, dirs in shift.items():
            # One translation per part. Flush on both sides (a board between two walls, or a sheet whose
            # top and bottom both match its neighbour): moving either way separates both faces.
            n, off, _ = max(dirs.values(), key=lambda x: x[1])
            dv = Vector(n * off)
            for v in vparts[c]:
                me.vertices[v].co += dv
            frozen[c] += 1
        move = shift
        if delete:
            bm = bmesh.new(); bm.from_mesh(me); bm.faces.ensure_lookup_table()
            bmesh.ops.delete(bm, geom=[bm.faces[i] for i in delete], context='FACES_ONLY')
            bm.to_mesh(me); bm.free()
        me.update()
        r = REPORT['self'].setdefault(name, {'objects': [o.name for o in objs], 'pairs': 0, 'parts_moved': 0, 'faces_deleted': 0})
        r['pairs'] += len(ps); r['parts_moved'] += len(move); r['faces_deleted'] += len(delete)
        fixed += len(move) + len(delete)
        REPORT.setdefault('log', []).append([len(REPORT['passes']), name, len(ps), len(move), len(delete)])
    return fixed


meshes = targets()
ground_lift(meshes)
for n in range(10):
    REPORT['unresolved'] = {}
    changed = separate(meshes)
    REPORT['passes'].append(changed)
    if not changed:
        break
print('ZFIGHT', json.dumps({'lifted': len(REPORT['lift']), 'self': len(REPORT['self']), 'passes': REPORT['passes'],
                            'unresolved': REPORT['unresolved']}))
if SAVE:
    bpy.ops.wm.save_as_mainfile(filepath=bpy.data.filepath, check_existing=False)
if REPORT_PATH:
    open(REPORT_PATH, 'w', encoding='utf-8').write(json.dumps(REPORT, indent=1))
