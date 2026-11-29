# Adds the engine bed, drive line, fuel hose and propeller to boat.blend (own work, project 2026).
# Usage: blender -b assets/source/boat/boat.blend --python assets/source/boat/build_drive_line.py -- <anchors.json>
# Only (re)builds collections "08 Engine bed and drive line" and "09 Propeller"; never touches 01-07,
# so the measured hull export (tools/boat_materials.py GEOMETRY) stays the same.
# Every number below is boat-local runtime metres (BoatDeck frame: +X port, +Y up, +Z aft).
# Blender boat frame is +X bow, +Z up: blender = (-z, -x, y). The engine and jerrycan are separate props
# drawn by the game at the anchors written to <anchors.json>; BoatDeck must match them (Java test).
import bpy, bmesh, sys, json, math
from mathutils import Vector, Matrix

FLOOR_Y = 0.688
BED_H = 0.06
ENGINE = (0.125, FLOOR_Y + BED_H, 3.75)        # engine prop origin: bottom centre
STUB = (-0.125, 0.252, 0.45)                   # engine-local shaft stub end (bangka-engine.blend +X)
TANK_CAP = (-0.09, 0.651, -0.145)              # engine-local top of the fuel cap
JERRYCAN = (0.05, 1.37, 5.60)                  # jerrycan prop origin on the stern deck
JERRY_CAP = (-0.059, 0.315, 0.0)               # jerrycan-local top of its cap
CRATE = (0.0, 1.31, 4.85)                      # crate bottom centre on the stern deck
CRATE_PITCH = -3.5                             # degrees about X: follows the deck's rise aft
HUB = (0.0, 0.28, 6.15)                        # propeller hub centre, under the stern overhang
PROP_R, HUB_R = 0.15, 0.035

V = lambda p: Vector(p)
start = V(ENGINE) + V(STUB)                    # u-joint / shaft start
axis = (V(HUB) - start).normalized()           # aft and down
tilt = math.degrees(math.asin(-axis.y))
C = Matrix(((0, 0, -1, 0), (-1, 0, 0, 0), (0, 1, 0, 0), (0, 0, 0, 1)))  # boat-local -> blender


def to_b(p):
    return (C @ Vector((*p, 1))).xyz


def collection(name):
    old = bpy.data.collections.get(name)
    if old:
        for o in list(old.all_objects):
            bpy.data.objects.remove(o)
        bpy.data.collections.remove(old)
    col = bpy.data.collections.new(name)
    bpy.context.scene.collection.children.link(col)
    return col


def material(name, color, rough):
    m = bpy.data.materials.get(name) or bpy.data.materials.new(name)
    m.use_nodes = True
    p = m.node_tree.nodes['Principled BSDF']
    p.inputs['Base Color'].default_value = (*color, 1)
    p.inputs['Roughness'].default_value = rough
    return m


def finish(bm, name, mat, col, smooth=False):
    me = bpy.data.meshes.new(name)
    bm.transform(C)
    bm.to_mesh(me); bm.free()
    me.uv_layers.new(name='UVMap')
    me.materials.append(mat)
    for poly in me.polygons:
        poly.use_smooth = smooth
    o = bpy.data.objects.new(name, me)
    col.objects.link(o)
    return o


def box(name, mat, col, centre, size, rot=Matrix.Identity(4)):
    bm = bmesh.new()
    bmesh.ops.create_cube(bm, size=1.0)
    bm.transform(Matrix.Translation(centre) @ rot @ Matrix.Diagonal((*size, 1)))
    return finish(bm, name, mat, col)


def tube(name, mat, col, a, b, r, seg=16):
    a, b = V(a), V(b)
    d = b - a
    bm = bmesh.new()
    bmesh.ops.create_cone(bm, cap_ends=True, segments=seg, radius1=r, radius2=r, depth=d.length)
    rot = d.normalized().to_track_quat('Z', 'Y').to_matrix().to_4x4()
    bm.transform(Matrix.Translation((a + b) / 2) @ rot)
    return finish(bm, name, mat, col, smooth=True)


def hose(name, mat, col, pts, r, seg=8):
    pts = [V(p) for p in pts]
    # Catmull-Rom through the points, then a ring per sample.
    samples = []
    for i in range(len(pts) - 1):
        p0, p1, p2, p3 = pts[max(i - 1, 0)], pts[i], pts[i + 1], pts[min(i + 2, len(pts) - 1)]
        for k in range(8):
            t = k / 8
            samples.append(0.5 * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t
                                  + (-p0 + 3 * p1 - 3 * p2 + p3) * t ** 3))
    samples.append(pts[-1])
    bm = bmesh.new()
    rings = []
    for i, s in enumerate(samples):
        fwd = (samples[min(i + 1, len(samples) - 1)] - samples[max(i - 1, 0)]).normalized()
        side = fwd.cross(V((0, 1, 0)) if abs(fwd.y) < .9 else V((1, 0, 0))).normalized()
        up = side.cross(fwd)
        rings.append([bm.verts.new(s + (side * math.cos(a) + up * math.sin(a)) * r)
                      for a in (2 * math.pi * j / seg for j in range(seg))])
    for r0, r1 in zip(rings, rings[1:]):
        for j in range(seg):
            bm.faces.new((r0[j], r0[(j + 1) % seg], r1[(j + 1) % seg], r1[j]))
    bm.faces.new(rings[0][::-1]); bm.faces.new(rings[-1])
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    return finish(bm, name, mat, col, smooth=True)


def anchor(name, col, p, rot_x=0.0):
    e = bpy.data.objects.new(name, None)
    e.empty_display_type = 'ARROWS'; e.empty_display_size = 0.15
    e.matrix_world = C @ Matrix.Translation(p) @ Matrix.Rotation(math.radians(rot_x), 4, 'X')
    col.objects.link(e)


timber = material('Drive - engine bed timber', (0.23, 0.15, 0.085), 0.85)
steel = material('Drive - shaft steel', (0.16, 0.16, 0.155), 0.45)
grease = material('Drive - greased bearing', (0.07, 0.065, 0.06), 0.6)
rubber = material('Drive - fuel hose', (0.035, 0.035, 0.035), 0.7)
bronze = material('Drive - propeller bronze', (0.47, 0.33, 0.16), 0.4)

drive = collection('08 Engine bed and drive line')
ex, ey, ez = ENGINE
for i, dx in enumerate((-0.22, 0.22)):
    box(f'Engine bed rail {i}', timber, drive, (ex + dx, FLOOR_Y + BED_H / 2, ez), (0.085, BED_H, 0.88))
for i, dz in enumerate((-0.30, 0.30)):
    box(f'Engine bed bearer {i}', timber, drive, (ex, FLOOR_Y + 0.012, ez + dz), (0.56, 0.024, 0.07))
    for j, dx in enumerate((-0.22, 0.22)):
        tube(f'Engine bed bolt {i}{j}', steel, drive, (ex + dx, FLOOR_Y + BED_H, ez + dz),
             (ex + dx, FLOOR_Y + BED_H + 0.012, ez + dz), 0.012, 6)
tube('Drive universal joint', steel, drive, start, start + axis * 0.07, 0.034)
end = V(HUB) - axis * 0.05
tube('Drive propeller shaft', steel, drive, start + axis * 0.05, end, 0.0125)
# Packing gland where the shaft passes the cockpit end bulkhead (z 4.27..4.33).
gland = start + axis * ((4.27 - start.z) / axis.z)
tube('Drive bulkhead gland', grease, drive, gland - axis * 0.03, gland + axis * 0.05, 0.035)
# Stern tube where the shaft leaves the keel (~z 5.6), and a strut bearing just ahead of the propeller.
keel_exit = start + axis * ((5.62 - start.z) / axis.z)
tube('Drive stern tube', grease, drive, keel_exit - axis * 0.20, keel_exit + axis * 0.10, 0.03)
strut_at = V(HUB) - axis * 0.17
tube('Drive strut bearing', grease, drive, strut_at - axis * 0.05, strut_at + axis * 0.05, 0.026)
box('Drive strut', steel, drive, (0, (strut_at.y + 0.60) / 2, strut_at.z), (0.018, 0.60 - strut_at.y, 0.05))
cap = V(ENGINE) + V(TANK_CAP)
jcap = V(JERRYCAN) + V(JERRY_CAP)
hose('Drive fuel hose', rubber, drive, [
    jcap, jcap + V((0.05, 0.05, -0.08)), (0.30, 1.45, 5.30), (0.40, 1.335, 5.10), (0.42, 1.325, 4.70),
    (0.38, 1.32, 4.47), (0.25, 1.48, 4.05), (0.10, 1.47, 3.70), cap + V((0, 0.05, 0)), cap + V((0, 0.005, 0))], 0.008)
anchor('engine', drive, ENGINE)
anchor('jerrycan', drive, JERRYCAN)
anchor('crate', drive, CRATE, CRATE_PITCH)

prop = collection('09 Propeller')
bm = bmesh.new()
local = Matrix.Translation(HUB) @ Matrix.Rotation(math.radians(tilt), 4, 'X')  # local +Z -> shaft axis
pitch = 0.22
for b in range(3):
    th = 2 * math.pi * b / 3
    er, et = V((math.cos(th), math.sin(th), 0)), V((-math.sin(th), math.cos(th), 0))
    nr, ns = 7, 6
    grid = []
    for i in range(nr + 1):
        r = HUB_R * 0.8 + (PROP_R - HUB_R * 0.8) * i / nr
        f = i / nr
        chord = 0.035 + 0.075 * math.sin(math.pi * min(f, 0.93)) ** 0.7
        phi = math.atan2(pitch, 2 * math.pi * r)
        row = []
        for j in range(ns + 1):
            s = (j / ns - 0.5) * chord
            row.append(bm.verts.new(local @ (er * r + (et * math.cos(phi) + V((0, 0, 1)) * math.sin(phi)) * s)))
        grid.append(row)
    for i in range(nr):
        for j in range(ns):
            bm.faces.new((grid[i][j], grid[i][j + 1], grid[i + 1][j + 1], grid[i + 1][j]))
blades = bpy.data.meshes.new('tmp'); bm.to_mesh(blades); bm.free()
bm = bmesh.new(); bm.from_mesh(blades); bpy.data.meshes.remove(blades)
bmesh.ops.solidify(bm, geom=bm.faces[:], thickness=0.006)
bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
bmesh.ops.create_cone(bm, cap_ends=True, segments=16, radius1=HUB_R, radius2=HUB_R, depth=0.09,
                      matrix=local)
bmesh.ops.create_cone(bm, cap_ends=True, segments=16, radius1=HUB_R, radius2=0.008, depth=0.05,
                      matrix=local @ Matrix.Translation((0, 0, 0.07)))
finish(bm, 'Propeller - three blade bronze', bronze, prop, smooth=False)
anchor('propeller', prop, HUB, tilt)

tris = {c.name: sum(len(p.vertices) - 2 for o in c.all_objects if o.type == 'MESH' for p in o.data.polygons)
        for c in (drive, prop)}
out = {'frame': 'boat-local runtime metres: +X port, +Y up, +Z aft (BoatDeck); hull g3dj = (-x, y, -z)',
       'floor_y': FLOOR_Y, 'engine_bed_h': BED_H, 'engine': ENGINE, 'shaft_start': list(start),
       'propeller_hub': HUB, 'propeller_axis': list(axis), 'shaft_tilt_deg': tilt, 'jerrycan': JERRYCAN,
       'crate': CRATE, 'crate_pitch_deg': CRATE_PITCH, 'triangles': tris}
args = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
if args:
    with open(args[0], 'w', encoding='utf-8') as f:
        json.dump(out, f, indent=2)
        f.write('\n')
bpy.ops.wm.save_mainfile()
print('DRIVE', json.dumps(out))
