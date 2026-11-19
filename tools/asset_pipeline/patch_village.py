"""Barangay roof + utility wire patch for an assembled village_game.blend (name-keyed, idempotent).

blender -b --factory-startup <village_game.blend> --python patch_village.py -- [--save] [--report out.json]

1. Opaque materials whose roof sheets are open single-sided cards get mariana_double_sided=1
   (house_plank/house_masonry: sheets face down or alternate, so back-face culling showed bare
   framing; utility_pole: the wire strips use this material and are single vertical quads;
   barangay_hall: the south roof slope and ridge caps are down-facing cards, culled from above).
2. Free-ended wire stubs baked into the shared utility_pole LOD meshes are cut out (HV tails,
   the dead secondary bundle and the 14 drop tails). Jumpers, coils and hardware stay.
3. overhead_catenary_wires / electric_drop_wires are regenerated from the placed poles and
   buildings in this file: three primaries over the insulators, a secondary between the
   J-bracket spools, and service drops from a pole spool to a wall bracket with a drip loop,
   routed clear of every building and pole with 0.45 m clearance from roofs they do not serve.
4. The boathouse LOD1/LOD2 footing blocks, crushed by decimation, are replaced with LOD0 copies.
"""
import sys, json, math, hashlib
import bpy, bmesh
from mathutils import Vector
from mathutils.bvhtree import BVHTree

argv = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
SAVE = '--save' in argv
REPORT_PATH = argv[argv.index('--report') + 1] if '--report' in argv else None
REPORT = {'materials': {}, 'pole_stubs': {}, 'wires': {}, 'drops': [], 'skipped_drops': []}

DOUBLE_SIDED = ('house_plank_opaque', 'house_masonry_opaque', 'boathouse_opaque', 'utility_pole_opaque', 'barangay_hall_opaque')
RESIDENCES = ('house_plank', 'house_masonry', 'house_amakan', 'house_raised', 'store_sari')
ROOFED = RESIDENCES + ('barangay_hall', 'boathouse', 'shelter_nipa')
# Collision set: everything solid a wire could pass through.
SOLID_SKIP = ('terrain', 'palm', 'grass', 'scrub', 'banana', 'tree', 'ground_detail', 'wire', 'laundry')

def rnd(*key):
    """Deterministic 0..1 from a key."""
    return int(hashlib.sha256(repr(key).encode()).hexdigest()[:8], 16) / 0xFFFFFFFF

# ---------------------------------------------------------------- 1. materials
for name in DOUBLE_SIDED:
    m = bpy.data.materials.get(name)
    assert m is not None, 'missing material ' + name
    REPORT['materials'][name] = {'before': int(m.get('mariana_double_sided', 0)), 'after': 1}
    m['mariana_double_sided'] = 1

# ---------------------------------------------------------------- 2. pole stubs
def catenary(p0, p1, sag, n):
    p0, p1 = Vector(p0), Vector(p1)
    out = []
    for i in range(n):
        t = i / (n - 1)
        p = p0.lerp(p1, t); p.z -= 4.0 * sag * t * (1.0 - t); out.append(p)
    return out

def pole_stub_lines():
    """Free-ended wire polylines of assets/utility_pole/build.py (pole local frame) with tube radius."""
    cz = 6.90; lines = []
    for ix in (-0.75, 0.0, 0.75):
        p = Vector((ix, 0.0, cz + 0.23))
        lines.append(([Vector((ix + 0.05, -0.85, cz + 0.16)), p + Vector((0, -0.2, -0.02)), p,
                       p + Vector((0, 0.2, -0.02)), Vector((ix - 0.05, 0.85, cz + 0.14))], 0.0055))
    sec = Vector((0.0, 0.21, 5.45))
    lines.append((catenary((-0.88, 0.15, 5.32), sec, 0.05, 12), 0.011))
    lines.append((catenary(sec, (0.90, 0.22, 5.28), 0.05, 12), 0.011))
    drops = [((0.05, 0.16, 5.65), (0.85, 0.75, 4.55), 0.20, True), ((-0.05, 0.16, 5.60), (-0.88, 0.78, 4.70), 0.22, True),
             ((0.06, 0.14, 5.45), (0.86, -0.68, 4.45), 0.26, True), ((-0.06, 0.14, 5.40), (-0.84, -0.72, 4.40), 0.22, True),
             ((0.08, -0.10, 5.55), (0.90, 0.12, 4.85), 0.18, False), ((-0.08, -0.10, 5.50), (-0.90, -0.18, 4.80), 0.24, False),
             ((0.04, 0.18, 5.30), (0.24, 0.82, 4.60), 0.21, True), ((-0.04, 0.18, 5.25), (-0.28, -0.80, 4.35), 0.23, True),
             ((0.0, 0.20, 5.10), (0.74, 0.45, 4.65), 0.24, False), ((0.0, -0.16, 5.20), (-0.76, 0.35, 4.60), 0.19, False),
             ((0.03, 0.15, 5.05), (0.80, -0.40, 4.30), 0.28, True), ((-0.03, 0.15, 5.00), (-0.82, 0.40, 4.50), 0.25, True),
             ((0.02, 0.17, 4.85), (0.65, 0.70, 4.40), 0.22, False), ((-0.02, 0.17, 4.80), (-0.68, -0.65, 4.25), 0.27, True)]
    for o, t, sag, drip in drops:
        pts = catenary(o, t, sag, 14)
        if drip:
            end = pts[-1]; out = Vector((t[0], t[1], 0)).normalized()
            for a in range(36, 190, 36):
                r = math.radians(a)
                pts.append(end + out * (0.06 * (1 - math.cos(r)) * 0.5) + Vector((0, 0, -0.10 * math.sin(r))))
        lines.append((pts, 0.0042))
    return lines

TOL = 0.09  # decimated LOD2 drip loops drift up to ~8 cm off the source centreline; the extent test keeps spools and pins
def seg_dist(p, a, b):
    ab = b - a; t = max(0.0, min(1.0, (p - a).dot(ab) / max(ab.length_squared, 1e-12)))
    return (a + ab * t - p).length

def strip_pole_stubs(me, lines):
    bm = bmesh.new(); bm.from_mesh(me); bm.verts.ensure_lookup_table()
    seen = set(); remove = []; comps = 0
    for v in bm.verts:
        if v.index in seen: continue
        comp = []; stack = [v]; seen.add(v.index)
        while stack:
            u = stack.pop(); comp.append(u)
            for e in u.link_edges:
                w = e.other_vert(u)
                if w.index not in seen: seen.add(w.index); stack.append(w)
        comps += 1
        for pts, r in lines:
            lo = Vector([min(p[i] for p in pts) - r - .03 for i in range(3)])
            hi = Vector([max(p[i] for p in pts) + r + .03 for i in range(3)])
            if not all(lo[i] <= u.co[i] <= hi[i] for u in comp for i in range(3)): continue
            span_ = max((u.co - w.co).length for u in comp[:1] for w in comp)  # extent: a stub tube, not a spool or pin
            if span_ < 0.5 * (pts[-1] - pts[0]).length: continue
            if all(min(seg_dist(u.co, a, b) for a, b in zip(pts, pts[1:])) <= r + TOL for u in comp):
                remove.append(comp); break
    faces = {f for comp in remove for u in comp for f in u.link_faces}
    bmesh.ops.delete(bm, geom=list({u for comp in remove for u in comp}), context='VERTS')
    bm.to_mesh(me); me.update(); bm.free()
    return dict(components_before=comps, removed_components=len(remove), removed_faces=len(faces))

lines = pole_stub_lines()
pole_meshes = {o.data for o in bpy.data.objects if o.type == 'MESH' and o.name.startswith('pole_') and '/LOD' in o.name and 'cutout' not in o.name}
for me in sorted(pole_meshes, key=lambda m: m.name):
    REPORT['pole_stubs'][me.name] = strip_pole_stubs(me, lines)

# ---------------------------------------------------------------- 3. wires
objs = bpy.data.objects
groups = {}
for o in objs:
    if o.type != 'MESH' or '/LOD' not in o.name: continue
    g, suffix = o.name.split('/', 1)
    groups.setdefault(g, []).append(o)

def lowest(g):
    """Objects of the finest LOD present for a placement (opaque and cutout)."""
    lv = min(int(o.name.split('/LOD')[1][0]) for o in groups[g])
    return [o for o in groups[g] if int(o.name.split('/LOD')[1][0]) == lv]

def bvh_of(objects):
    verts, polys = [], []
    for o in objects:
        W = o.matrix_world; n0 = len(verts)
        verts += [W @ v.co for v in o.data.vertices]
        polys += [tuple(n0 + i for i in p.vertices) for p in o.data.polygons]
    return BVHTree.FromPolygons(verts, polys) if polys else None

def asset_of(g):
    m = groups[g][0].active_material
    return m.name.rsplit('_', 1)[0] if m else ''

poles = sorted((g for g in groups if asset_of(g) == 'utility_pole'), key=lambda g: groups[g][0].matrix_world.translation.y)
PM = {g: groups[g][0].matrix_world.copy() for g in poles}
solid = [g for g in groups if not any(s in g.lower() for s in SOLID_SKIP) and not any(s in asset_of(g) for s in SOLID_SKIP)]
solid_bvh = {g: bvh_of(lowest(g)) for g in solid}
def _bounds(g):
    c = [o.matrix_world @ Vector(k) for o in groups[g] for k in o.bound_box]
    return Vector([min(v[i] for v in c) for i in range(3)]), Vector([max(v[i] for v in c) for i in range(3)])
BOUNDS = {g: _bounds(g) for g in solid}

def segment_hits(pts, ignore=()):
    """(group, point) of each obstacle a polyline passes through; ignore = [(point, radius)]."""
    hits = []
    lo = Vector([min(p[i] for p in pts) - .5 for i in range(3)]); hi = Vector([max(p[i] for p in pts) + .5 for i in range(3)])
    near = []
    for g in solid:
        blo, bhi = BOUNDS[g]
        if all(blo[i] <= hi[i] and lo[i] <= bhi[i] for i in range(3)): near.append(g)
    for a, b in zip(pts, pts[1:]):
        d = b - a
        if d.length < 1e-6: continue
        for g in near:
            t = solid_bvh[g]
            if t is None: continue
            loc = t.ray_cast(a, d.normalized(), d.length)[0]
            if loc is None:
                loc2 = t.ray_cast(b, -d.normalized(), d.length)[0]
                loc = loc2
            if loc is not None and not any((loc - p).length < r for p, r in ignore):
                hits.append((g, loc))
    return hits

def too_close(pts, exempt, clearance=0.45):
    """True if the line passes within `clearance` of any building (roofs included) other than
    the last 1.5 m into its own target wall: no grazing over a neighbour's roof or its own."""
    lo = Vector([min(p[i] for p in pts) - 1 for i in range(3)]); hi = Vector([max(p[i] for p in pts) + 1 for i in range(3)])
    near = [g for g in solid if asset_of(g) != 'utility_pole' and all(BOUNDS[g][0][i] <= hi[i] and lo[i] <= BOUNDS[g][1][i] for i in range(3))]
    for a, b in zip(pts, pts[1:]):
        for k in range(4):
            p = a.lerp(b, k / 4)
            for g in near:
                if any(g == eg and (p - ep).length < 1.5 for eg, ep in exempt): continue
                d = solid_bvh[g].find_nearest(p, clearance)[3] if solid_bvh[g] else None
                if d is not None: return g
    # No span over a roof: look straight down from every sample at every building in plan.
    over = [g for g in solid if asset_of(g) in ROOFED and all(BOUNDS[g][0][i] <= hi[i] and lo[i] <= BOUNDS[g][1][i] for i in range(2))]
    for a, b in zip(pts, pts[1:]):
        for k in range(4):
            p = a.lerp(b, k / 4)
            for g in over:
                if any(g == eg and (p.xy - ep.xy).length < 1.5 for eg, ep in exempt): continue
                if solid_bvh[g].ray_cast(p, Vector((0, 0, -1)), 15)[0] is not None: return 'over ' + g
    return None

def span(a, b, sag_ratio, n):
    return catenary(a, b, (b - a).length * sag_ratio, n)

def strip_mesh(name, lines, boxes):
    verts, faces = [], []
    off = Vector((0, 0, .012))
    for pts in lines:
        for a, b in zip(pts, pts[1:]):
            k = len(verts); verts += [a - off, b - off, b + off, a + off]; faces.append((k, k + 1, k + 2, k + 3))
    for c, axis, half in boxes:  # small bracket boxes: centre, long axis (unit), half extents (long, side)
        up = Vector((0, 0, 1)); side = axis.cross(up).normalized()
        k = len(verts)
        for sx in (-1, 1):
            for sy in (-1, 1):
                for sz in (-1, 1):
                    verts.append(c + axis * sx * half[0] + side * sy * half[1] + up * sz * half[1])
        for f in ((0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)):
            faces.append(tuple(k + i for i in f))
    me = bpy.data.meshes.new(name + '_mesh'); me.from_pydata(verts, [], faces); me.update()
    uv = me.uv_layers.new(name='UVMap')
    for f in me.polygons:  # same atlas texel convention as the assembly
        for li, co in zip(f.loop_indices, [(.5, .5), (.51, .5), (.51, .51), (.5, .51)]): uv.data[li].uv = co
    return me

# Primaries: three conductors tied over the pin insulators, one continuous polyline each.
primaries = []
for c, ix in enumerate((-0.75, 0.0, 0.75)):
    line = []
    for i in range(len(poles) - 1):
        a = PM[poles[i]] @ Vector((ix, 0, 7.15)); b = PM[poles[i + 1]] @ Vector((ix, 0, 7.15))
        pts = span(a, b, 0.024 + 0.014 * rnd('p', i, c), 20)
        line += pts if not line else pts[1:]
    primaries.append(line)
# Secondary: north-east spool of one pole to the south-east spool of the next.
secondary = []
for i in range(len(poles) - 1):
    a = PM[poles[i]] @ Vector((0.15, 0.22, 5.2)); b = PM[poles[i + 1]] @ Vector((0.18, -0.15, 5.3))
    secondary.append(span(a, b, 0.045 + 0.02 * rnd('s', i), 20))
for name, ls in (('primaries', primaries), ('secondary', secondary)):
    REPORT['wires'][name] = [dict(points=len(l), hits=[(g, list(map(lambda v: round(v, 2), p))) for g, p in segment_hits(l, [(PM[q] @ Vector((x, y, z)), .2) for q in poles for x, y, z in ((-0.75, 0, 7.15), (0, 0, 7.15), (0.75, 0, 7.15), (0.15, 0.22, 5.2), (0.18, -0.15, 5.3))])]) for l in ls]

# Service drops.
def wall_candidates(g, src):
    b = lowest(g); t = solid_bvh[g]
    if g == 'store':
        # The pole-facing end of the shop's eave keeps the drop off the TINDAHAN fascia.
        transform = groups[g][0].matrix_world
        origin = transform @ Vector((3.35, 3.90, 2.10))
        inward = (transform.to_3x3() @ Vector((-1, 0, 0))).normalized()
        loc, normal, _, _ = t.ray_cast(origin, inward, 1.1)
        assert loc is not None and normal.dot(inward) < -0.9, 'Missing shop eave bracket surface'
        return [(loc, -inward)]
    corners = [o.matrix_world @ Vector(k) for o in b for k in o.bound_box]
    centre = sum(corners, Vector()) / len(corners); base = groups[g][0].matrix_world.translation.z
    flat = (centre - src); flat.z = 0; flat.normalize(); side = flat.cross(Vector((0, 0, 1)))
    out = []
    for h in (2.75, 2.55, 2.35, 2.95, 2.15):
        for s in (0.0, 0.9, -0.9, 1.8, -1.8, 2.7, -2.7):
            o = Vector((src.x, src.y, base + h)) + side * s
            aim = Vector((centre.x, centre.y, base + h)) + side * s
            d = (aim - o).normalized()
            loc, n, _, dist = t.ray_cast(o, d, 60)
            if loc is None or abs(n.z) > 0.3: continue
            if n.dot(d) > 0: n = -n
            n.z = 0; n.normalize()
            out.append((loc, n))
    return out

def drop_points(src, wall, n, sag):
    bracket = wall + n * 0.10
    pts = span(src, bracket, sag, 16)
    entry = wall + n * 0.02 + Vector((0, 0, -0.06))
    pts += [bracket + n * 0.01 + Vector((0, 0, -0.12)), (bracket + entry) / 2 + Vector((0, 0, -0.18)), entry]
    return pts, (wall + n * 0.05, n, (0.05, 0.022))

buildings = sorted((g for g in groups if asset_of(g) in RESIDENCES), key=lambda g: groups[g][0].matrix_world.translation.y)
# Drop origins: the north-west J-bracket spool and the three rack spools (pole local frame).
DROP_SPOOLS = (Vector((-0.15, 0.22, 5.15)), Vector((0.0, 0.17, 5.23)), Vector((0.0, 0.17, 5.45)), Vector((0.0, 0.17, 5.67)))
drop_lines, boxes, attached = [], [], {}
for g in buildings:
    pos = groups[g][0].matrix_world.translation
    pole = min(poles, key=lambda p: (PM[p].translation.xy - pos.xy).length)
    if (PM[pole].translation.xy - pos.xy).length > 25:
        REPORT['skipped_drops'].append(dict(building=g, reason='nearest pole over 25 m')); continue
    best, why = None, {}
    for k in sorted(range(len(DROP_SPOOLS)), key=lambda k: rnd('o', g, k)):  # varied spool per house
        src = PM[pole] @ DROP_SPOOLS[k] + Vector((0, 0, 0.03 * (rnd('z', g) - .5)))
        for wall, n in wall_candidates(g, src):
            pts, box = drop_points(src, wall, n, 0.02 + 0.035 * rnd('d', g, round(wall.z, 2)))
            length = sum((b - a).length for a, b in zip(pts, pts[1:]))
            if min((p.z for p in pts[:-3] if (p.xy - wall.xy).length > 2.5), default=99) < max(PM[pole].translation.z, pos.z) + 2.5: why['under 2.5 m head clearance'] = why.get('under 2.5 m head clearance', 0) + 1; continue
            if best is not None and length >= best[0]: continue
            if segment_hits(pts, [(src, .25), (wall, .06)]): why['passes through geometry'] = why.get('passes through geometry', 0) + 1; continue
            close = too_close(pts, [(g, wall), (pole, src)])
            if close: why[close] = why.get(close, 0) + 1; continue
            best = (length, pts, box, wall, k)
        if best: break
    if best:
        attached[g] = best[1][-4]
        drop_lines.append(best[1]); boxes.append(best[2])
        REPORT['drops'].append(dict(building=g, pole=pole, spool=best[4], length=round(best[0], 2),
                                    bracket=[round(v, 2) for v in best[1][-4]], wall_height=round(best[3].z - pos.z, 2)))
    else:
        assert g != 'store', ('Shop eave service drop failed clearance checks', why)
        REPORT['skipped_drops'].append(dict(building=g, reason=why))

def replace(name, me):
    o = objs.get(name)
    assert o is not None, 'missing wire object ' + name
    old = o.data; mat = old.materials[0]
    me.materials.append(mat); o.data = me
    if old.users == 0: bpy.data.meshes.remove(old)
    me.name = 'wire_strip_mesh'
    REPORT['wires'][name + '_triangles'] = len(me.polygons) * 2

replace('overhead_catenary_wires', strip_mesh('overhead_catenary_wires', primaries + secondary, []))
replace('electric_drop_wires', strip_mesh('electric_drop_wires', drop_lines, boxes))
REPORT['wires']['combined_triangles'] = REPORT['wires']['overhead_catenary_wires_triangles'] + REPORT['wires']['electric_drop_wires_triangles']

# ---------------------------------------------------------------- 4. boathouse footings
# LOD1/LOD2 decimation crushed the bevelled concrete footing blocks (buried slab, plinth, cap) into
# twisted 8-vertex shells whose slanted sides open dark wedges at every post base. They are swapped
# for copies of the intact LOD0 blocks (same material and atlas; 16 more triangles per block).
REPORT['footings'] = {}

def blocks(bm, base_z):
    """Closed islands within 0.5 m of the asset base, 0.3-1.0 m across: the footing blocks."""
    bm.faces.ensure_lookup_table(); seen = set(); out = []
    for f in bm.faces:
        if f.index in seen: continue
        isl = [f]; seen.add(f.index); i = 0
        while i < len(isl):
            for e in isl[i].edges:
                for h in e.link_faces:
                    if h.index not in seen: seen.add(h.index); isl.append(h)
            i += 1
        vs = {v for g in isl for v in g.verts}
        lo = Vector([min(v.co[j] for v in vs) for j in range(3)]); hi = Vector([max(v.co[j] for v in vs) for j in range(3)])
        if hi.z < base_z + 0.5 and 0.3 < max(hi.x - lo.x, hi.y - lo.y) < 1.0 and all(len(e.link_faces) == 2 for g in isl for e in g.edges):
            out.append(((lo + hi) / 2, isl))
    return out

def with_normals(o):
    """World-space bmesh of o carrying its corner normals in a temporary loop layer."""
    me = o.data.copy(); me.transform(o.matrix_world)
    n = me.attributes.new('tmp_n', 'FLOAT_VECTOR', 'CORNER')
    n.data.foreach_set('vector', [c for cn in me.corner_normals for c in cn.vector])
    bm = bmesh.new(); bm.from_mesh(me); bpy.data.meshes.remove(me)
    return bm

src = groups['boathouse']
lod0 = next(o for o in src if o.name == 'boathouse/LOD0')
base_z = min((lod0.matrix_world @ Vector(c)).z for c in lod0.bound_box)
for o in sorted((o for o in src if o.name in ('boathouse/LOD1', 'boathouse/LOD2')), key=lambda o: o.name):
    good = with_normals(lod0); keep = blocks(good, base_z)
    bm = with_normals(o); bad = blocks(bm, base_z)
    gone = [isl for c, isl in bad if min((c - k).length for k, _ in keep) < 0.1]
    bmesh.ops.delete(bm, geom=list({g for isl in gone for g in isl}), context='FACES')
    keep_faces = {g for _, isl in keep for g in isl}
    bmesh.ops.delete(good, geom=[g for g in good.faces if g not in keep_faces], context='FACES')
    tmp = bpy.data.meshes.new('tmp_footings'); good.to_mesh(tmp); good.free()
    bm.from_mesh(tmp); bpy.data.meshes.remove(tmp)
    bm.transform(o.matrix_world.inverted())
    me = o.data; bm.to_mesh(me); bm.free()
    m = o.matrix_world.to_3x3()
    vec = [0.0] * (len(me.loops) * 3); me.attributes['tmp_n'].data.foreach_get('vector', vec)
    me.normals_split_custom_set([tuple((m.inverted() @ Vector(vec[i*3:i*3+3])).normalized()) for i in range(len(me.loops))])
    me.attributes.remove(me.attributes['tmp_n']); me.update()
    REPORT['footings'][o.name] = dict(removed=len(gone), added=len(keep), triangles=sum(len(p.vertices) - 2 for p in me.polygons))

if SAVE:
    bpy.ops.wm.save_as_mainfile(filepath=bpy.data.filepath, check_existing=False)
print('PATCH_REPORT ' + json.dumps(REPORT))
if REPORT_PATH:
    open(REPORT_PATH, 'w', encoding='utf-8').write(json.dumps(REPORT, indent=1))
