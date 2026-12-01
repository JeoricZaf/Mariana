"""Author the original Trintsera scene in Blender from its runtime metre plan."""
from collections import Counter, defaultdict
import json
import math
from pathlib import Path
import random
import sys

import bpy
from mathutils import Vector

SOURCE = Path(__file__).resolve().parent
LAYOUT = SOURCE.parents[2] / "src/main/resources/models/trintsera/layout.properties"
DESIGNS = ("Plank house", "Amakan house", "Masonry house", "Raised house",
           "General store", "Nipa service shelter")


def load_plan():
    plan = {}
    for line in LAYOUT.read_text(encoding="utf-8-sig").splitlines():
        line = line.strip()
        if line and not line.startswith("#"):
            key, value = line.split("=", 1)
            plan[key] = [tuple(float(number) for number in row.split(",")) for row in value.split(";")]
    return plan


PLAN = load_plan()
RNG = random.Random(1031)

# Each entry is the physical size of a tile in metres.
TILES = {
    "sand": 1.8, "pebbles": 1.6, "earth": 3.4, "concrete": 1.1, "block": .8,
    "wood": .65, "painted-wood": .80, "amakan": .68, "roof-zinc": 1.25,
    "roof-painted": 1.25, "nipa": .9, "rock": 1.8,
}
SOLIDS = {
    "dark-recess": (.061, .068, .064), "glass": (.15, .23, .22),
    "trim": (.66, .59, .45), "faded-green": (.21, .35, .23),
    "leaf-light": (.30, .41, .15), "leaf-green": (.17, .29, .095),
    "leaf-shadow": (.094, .19, .067), "fibre": (.48, .37, .20),
    "worn-paint": (.50, .27, .13), "float": (.58, .34, .12),
    "lamp": (.89, .62, .30), "linen": (.57, .60, .54), "rust-cloth": (.47, .22, .18),
}


class VillageMeshes:
    def __init__(self):
        self.batches = defaultdict(list)
        self.triangles = Counter()
        self.group = ""

    def face(self, material, corners, toward=None, uv=None, two_sided=False):
        if toward is not None:
            a, b, c = (Vector(point) for point in corners[:3])
            if (b - a).cross(c - a).dot(Vector(toward)) < 0:
                corners = tuple(reversed(corners))
                if uv is not None:
                    uv = tuple(reversed(uv))
        self.batches[material].append((corners, uv))
        self.triangles[self.group] += len(corners) - 2
        if two_sided:
            self.face(material, tuple(reversed(corners)), uv=None if uv is None else tuple(reversed(uv)))

    def box(self, material, centre, size):
        x, y, z = centre
        dx, dy, dz = (value / 2 for value in size)
        a, b, c, d = (x-dx, y-dy, z-dz), (x+dx, y-dy, z-dz), (x+dx, y-dy, z+dz), (x-dx, y-dy, z+dz)
        e, f, g, h = (x-dx, y+dy, z-dz), (x+dx, y+dy, z-dz), (x+dx, y+dy, z+dz), (x-dx, y+dy, z+dz)
        for face in ((a, b, c, d), (h, g, f, e), (a, e, f, b),
                     (b, f, g, c), (c, g, h, d), (d, h, e, a)):
            self.face(material, face)

    def pole(self, material, start, end, radius, tip=None, sides=6, caps=True):
        start, end = Vector(start), Vector(end)
        direction = (end - start).normalized()
        ref = Vector((0, 0, 1) if abs(direction.z) < .9 else (1, 0, 0))
        u = direction.cross(ref).normalized()
        v = direction.cross(u)
        tip = radius if tip is None else tip
        ring = [u * math.cos(i * math.tau / sides) + v * math.sin(i * math.tau / sides) for i in range(sides)]
        bottom = [tuple(start + vertex * radius) for vertex in ring]
        top = [tuple(end + vertex * tip) for vertex in ring]
        for i in range(sides):
            j = (i + 1) % sides
            self.face(material, (bottom[i], bottom[j], top[j], top[i]))
        if caps:
            self.face(material, tuple(reversed(bottom)))
            self.face(material, tuple(top))

    def stone(self, material, position, size):
        x, y, z = position
        width, height, depth = size
        angle = RNG.random() * math.tau
        bottom, top = [], []
        for i in range(7):
            a = angle + i * math.tau / 7
            u, v = math.cos(a) * width / 2, math.sin(a) * depth / 2
            bottom.append((x + u, y, z + v))
            top.append((x + .66*u, y + height*RNG.uniform(.65, 1), z + .73*v))
        crown = (x + width*.08, y + height, z - depth*.13)
        for i in range(len(bottom)):
            j = (i + 1) % len(bottom)
            self.face(material, (bottom[i], top[i], top[j], bottom[j]))
            self.face(material, (top[i], crown, top[j]), (0, 1, 0))

    def compile(self, collection):
        for material, faces in sorted(self.batches.items()):
            vertices, polygons = [], []
            for corners, uv in faces:
                start = len(vertices)
                vertices.extend((z, x, y) for x, y, z in corners)
                polygons.append(tuple(range(start, len(vertices))))
            mesh = bpy.data.meshes.new(material)
            mesh.from_pydata(vertices, [], polygons)
            mesh.update()
            layer = mesh.uv_layers.new(name="Diffuse")
            scale = TILES.get(material, 1)
            for polygon, (corners, uv) in zip(mesh.polygons, faces):
                if uv is None:
                    nx, ny, nz = abs(polygon.normal.y), abs(polygon.normal.z), abs(polygon.normal.x)
                    if ny > max(nx, nz):
                        uv = [(x/scale, z/scale) for x, y, z in corners]
                    elif nx > nz:
                        uv = [(z/scale, y/scale) for x, y, z in corners]
                    else:
                        uv = [(x/scale, y/scale) for x, y, z in corners]
                for index, coords in zip(polygon.loop_indices, uv):
                    layer.data[index].uv = coords
            mesh.materials.append(diffuse_material(material))
            obj = bpy.data.objects.new("Village " + material, mesh)
            collection.objects.link(obj)


def diffuse_material(name):
    material = bpy.data.materials.new(name)
    material.use_nodes = True
    shader = material.node_tree.nodes.get("Principled BSDF")
    shader.inputs["Roughness"].default_value = .83
    if name in TILES:
        texture = material.node_tree.nodes.new("ShaderNodeTexImage")
        texture.image = bpy.data.images.load(str(SOURCE / "source" / "textures" / (name + ".png")))
        texture.image.filepath = "//textures/" + name + ".png"
        material.node_tree.links.new(texture.outputs["Color"], shader.inputs["Base Color"])
        if name.startswith("roof"):
            shader.inputs["Roughness"].default_value = .54
            shader.inputs["Metallic"].default_value = .25
    else:
        shader.inputs["Base Color"].default_value = (*SOLIDS[name], 1)
    return material


def shore_x(z):
    for a, b in zip(PLAN["shore"], PLAN["shore"][1:]):
        if z <= b[1]:
            t = max(0, (z - a[1]) / (b[1] - a[1]))
            return a[0] + t * (b[0] - a[0])
    return PLAN["shore"][-1][0]


def ground(x, z):
    shore_y, slope, limit, _ = PLAN["ground"][0]
    inland = max(0, shore_x(z) - x)
    return shore_y + min(limit, inland * slope)


def grade(x, z):
    distance = x - shore_x(z)
    if distance > 0:
        shore_y = PLAN["ground"][0][0]
        slope, underwater_slope, amplitude, slope_break = PLAN["foreshore"][0]
        base = shore_y - slope * min(distance, slope_break) - underwater_slope * max(0, distance - slope_break)
        cusp = amplitude * (.6 * math.sin(z * .33 + .7) + .4 * math.sin(z * .47 + 2.1))
        t = max(0, min(1, distance / 1.5))
        return base + cusp * t * t * (3 - 2 * t)
    foothill = max(0, -29 - x)
    return ground(x, z) + foothill * (.09 + .048 * math.sin(z * .045)) + foothill**1.45 * .016


def terrain(mesh):
    mesh.group = "Shore and coastal strip"
    strips = [(-102, "earth"), (-80, "earth"), (-60, "earth"), (-43, "earth"),
              (-30, "earth"), (-21, "earth"), (-12, "earth"), (-7, "sand"),
              (-3.2, "pebbles"), (-1.1, "pebbles"), (0, "pebbles"), (.75, "pebbles"),
              (1.5, "pebbles"), (2.6, "pebbles"), (3.6, "pebbles"), (4.1, "pebbles"), (4.6, "pebbles"), (5.3, "pebbles"), (6, "pebbles"), (7, "pebbles"), (80, None)]
    rows = sorted(set([-82, 82] + [p[1] for p in PLAN["shore"]] + list(range(-80, 81, 2))))
    for a, b in zip(rows, rows[1:]):
        for (left, material), (right, _) in zip(strips, strips[1:]):
            def vertex(distance, z):
                x = shore_x(z) + distance
                if distance in (-7, -3.2, -1.1):
                    x += .28 * math.sin(z * .31 + distance)
                return (x, grade(x, z), z)

            p, q, r, s = vertex(left, a), vertex(left, b), vertex(right, b), vertex(right, a)
            mesh.face(material, (p, q, r), (0, 1, 0))
            mesh.face(material, (p, r, s), (0, 1, 0))

    # Swash foam is depth-tested. Flat surfaces raised above the sand within .5 m of the beach lip
    # need a matching quad at the same height in WaterBreakers.landDressingMesh, or they hide the foam.
    mesh.group = "Path and drainage"
    for z in range(-36, 34):
        def road(fraction, pz):
            width = 1.75 + .13 * math.cos(pz * .16)
            x = -4.05 + .42 * math.sin(pz * .21) + fraction * width
            return (x, ground(x, pz) + .015, pz)

        mesh.face("concrete", (road(-.5, z+.012), road(-.5, z+.985), road(.5, z+.985),
                                road(.5, z+.012)), (0, 1, 0))
    for x, z, width, depth in [(-1.95, 11, 3.05, 2.6), (-2.55, -1, 1.55, 2.35)]:
        corners = [(px, ground(px, pz)+.021, pz) for px, pz in
                   [(x-width/2, z-depth/2), (x-width/2, z+depth/2),
                    (x+width/2, z+depth/2), (x+width/2, z-depth/2)]]
        mesh.face("concrete", tuple(corners), (0, 1, 0))

    mesh.group = "Shore stones and outcrops"
    for _ in range(72):
        z = RNG.uniform(-69, 70)
        if -15 < z < 15:
            continue
        x = shore_x(z) + RNG.uniform(.16, .56)
        size = RNG.uniform(.15, .72)
        mesh.stone("rock", (x, grade(x, z)-.09, z),
                   (size, size*RNG.uniform(.25, .60), size*RNG.uniform(.6, 1.5)))
    for x, z in [(-.3, 39), (.18, 40.3), (-.5, -46), (-1.4, -48.2), (-30, -17), (-31, -15)]:
        mesh.stone("rock", (x, grade(x, z)-.13, z), (1.25, .54, .84))


def gabled_roof(mesh, x, z, width, depth, eave, rise, material):
    xmin, xmax = x-width/2, x+width/2
    rear, front = z-depth/2, z+depth/2
    n = max(6, round(width/.24)) * 4

    for zedge in (rear, front):
        for i in range(n):
            def point(j, at_eave):
                dx = width*j/n
                corrugation = .029 * (1 + math.cos(j * math.tau/4)) if material != "nipa" else .02 * (j % 4)
                y = eave if at_eave else eave + rise
                return (xmin+dx, y+corrugation, zedge if at_eave else z)

            corners = (point(i, False), point(i, True), point(i+1, True), point(i+1, False))
            uv = ((i/12, 0), (i/12, depth/2), ((i+1)/12, depth/2), ((i+1)/12, 0))
            mesh.face(material, corners, (0, 1, 0), uv=uv, two_sided=True)
        for end_x in (xmin, xmax):
            mesh.pole("wood", (end_x, eave-.04, zedge), (end_x, eave+rise-.04, z), .065, sides=4)
    mesh.box(material, (x, eave+rise+.047, z), (width, .085, .28))
    for edge in (rear, front):
        mesh.box("wood", (x, eave-.035, edge), (width, .115, .10))


def shutter(mesh, x, y, z, width=.98, height=.89):
    mesh.box("dark-recess", (x+.013, y, z), (.037, height, width))
    mesh.box("glass", (x+.039, y+.01, z), (.016, height*.82, width*.80))
    for side in (-1, 1):
        mesh.box("wood", (x+.063, y, z+side*width/2), (.12, height+.15, .085))
        mesh.box("wood", (x+.063, y+side*height/2, z), (.12, .082, width+.09))
    for n in range(4):
        mesh.box("trim", (x+.057, y-height*.3+n*height*.19, z), (.049, .039, width*.83))
    mesh.box("concrete", (x+.11, y-height*.53, z), (.19, .10, width+.20))


def house(mesh, entry, style):
    mesh.group = DESIGNS[style]
    x, z, full_width, full_depth = entry
    width, depth = full_width-.80, full_depth-.74
    face = x+width/2
    floor = ground(x-width/2, z) + (.50 if style == 3 else .04)
    lower = .95 if style in (0, 1, 4) else (2.38 if style == 2 else .14)
    wall_h = 2.57 if style == 4 else 2.86
    upper = ["wood", "amakan", "concrete", "painted-wood", "painted-wood", "amakan"][style]
    roofing = ["roof-zinc", "roof-painted", "roof-zinc", "roof-zinc", "roof-painted", "nipa"][style]
    plinth = "block" if style in (1, 2) else "concrete"
    if style in (3, 5):
        for px in (x-width*.42, x+width*.42):
            for pz in (z-depth*.39, z+depth*.39):
                base = ground(px, pz)-.10
                mesh.box("wood", (px, (floor+base)/2, pz), (.18, floor-base, .18))
        mesh.box("wood", (x, floor-.065, z), (width, .13, depth))
    else:
        mesh.box(plinth, (x, floor-.26, z), (width, .52, depth))

    mesh.box(plinth, (x, floor+lower/2, z), (width, lower, depth))
    mesh.box(upper, (x, floor+(lower+wall_h)/2, z), (width, wall_h-lower, depth))
    for dx in (-1, 1):
        for dz in (-1, 1):
            mesh.box("wood" if style != 2 else "concrete",
                     (x+dx*width*.493, floor+wall_h/2, z+dz*depth*.489),
                     (.18, wall_h+.12, .18))
    eave = floor+wall_h+.08
    roof_rise = (1.44 if style == 5 else 1.06) + depth*.066
    for sign in (-1, 1):
        px = x+sign*width/2
        mesh.face(upper, ((px, eave-.14, z-depth/2), (px, eave+roof_rise-.16, z),
                          (px, eave-.14, z+depth/2)), (sign, 0, 0))
    gabled_roof(mesh, x, z, width+1.09, depth+1.12, eave, roof_rise, roofing)

    door_z = z+depth*.19
    mesh.box("dark-recess", (face+.035, floor+1, door_z), (.10, 2.02, .91))
    mesh.box("wood" if style in (1, 2, 5) else "faded-green",
             (face+.090, floor+.99, door_z), (.028, 1.87, .75))
    for pz in (door_z-.46, door_z+.46):
        mesh.box("trim", (face+.108, floor+1.04, pz), (.081, 2.1, .09))
    mesh.box("trim", (face+.108, floor+2.06, door_z), (.081, .09, 1.02))
    mesh.box("float", (face+.126, floor+1.01, door_z-.25), (.035, .048, .045))
    step_y = ground(face+.15, door_z)
    step_rise = min(.72, floor-step_y)
    if step_rise > .11:
        mesh.box("concrete" if style < 3 else "wood",
                 (face+.15, step_y+step_rise*.26, door_z), (.27, step_rise*.65, 1.05))
    if style == 4:
        sill_y = floor+1.09
        window_z = z-depth*.23
        mesh.box("dark-recess", (face+.035, sill_y+.48, window_z), (.09, .96, 1.76))
        mesh.box("wood", (face+.155, sill_y, window_z), (.38, .08, 1.87))
        mesh.box("trim", (face+.12, sill_y+.99, window_z), (.13, .085, 1.87))
        for side in (-1, 1):
            mesh.box("wood", (face+.097, sill_y+.49, window_z+.91*side), (.10, .99, .11))
        mesh.box("faded-green", (face+.22, sill_y+1.29, window_z), (.43, .17, 1.96))
    else:
        shutter(mesh, face, floor+1.65, z-depth*.22, min(1.22, depth*.30))
    mesh.box("wood", (x, floor+1.53, z-depth/2-.013), (1.20, .86, .038))
    for n in range(5):
        mesh.box("trim", (x, floor+1.24+n*.14, z-depth/2-.039), (1.09, .03, .046))


def fence_and_utilities(mesh):
    mesh.group = "Fences"
    for x, z, width, depth in PLAN["fences"]:
        along_x = width > depth
        length = width if along_x else depth
        segments = math.ceil(length / 1.6)
        positions = []
        for i in range(segments+1):
            offset = -.5*length + .1 + (length-.2)*i/segments
            px, pz = (x+offset, z) if along_x else (x, z+offset)
            base = ground(px, pz)-.03
            positions.append((px, base, pz))
            mesh.box("wood", (px, base+.46, pz), (.17, .92, .17))
        for a, b in zip(positions, positions[1:]):
            for h in (.36, .68):
                mesh.pole("wood", (a[0], a[1]+h, a[2]), (b[0], b[1]+h, b[2]), .061, sides=4)
    mesh.group = "Utility poles and laundry"
    poles = [(-27.9, -43), (-27.8, -17), (-28.5, 13), (-25.5, 39)]
    tops = []
    for x, z in poles:
        y = grade(x, z)
        top = (x+.09, y+5.25, z-.06)
        mesh.pole("wood", (x, y-.19, z), top, .145, .095, sides=8)
        mesh.box("wood", (x+.06, y+4.88, z), (1.05, .14, .15))
        tops.append((x+.06, y+4.95, z))
    for a, b in zip(tops, tops[1:]):
        for offset in (-.35, .35):
            rope(mesh, "dark-recess", (a[0]+offset, a[1], a[2]), (b[0]+offset, b[1], b[2]), .46, .014, 8)
    z = 26
    a, b = (-19.8, 3.1, z), (-12.3, 3.1, z)
    rope(mesh, "dark-recess", a, b, .24, .012, 12)
    for i in range(6):
        x = -19.0+i*1.10
        y = 3.1-.96*((x-a[0])/(b[0]-a[0]))*(1-(x-a[0])/(b[0]-a[0]))
        material = ("linen", "rust-cloth", "faded-green")[i % 3]
        mesh.face(material, ((x,y,z-.004), (x+.67,y-.012,z), (x+.65,y-.58,z+.12),
                            (x+.03,y-.54,z+.19)), two_sided=True)


def rope(mesh, material, a, b, sag, radius, count):
    def point(t):
        return tuple(a[i]*(1-t)+b[i]*t-(4*sag*t*(1-t) if i == 1 else 0) for i in range(3))
    for i in range(count):
        mesh.pole(material, point(i/count), point((i+1)/count), radius, sides=4, caps=False)


def coil(mesh, x, y, z, radius):
    points = []
    for i in range(54):
        a = i*math.tau/16
        r = radius*(.81+.012*i)
        points.append((x+r*math.cos(a), y+.0008*i, z+r*math.sin(a)))
    for a, b in zip(points, points[1:]):
        mesh.pole("fibre", a, b, .018, sides=5, caps=False)


def basket(mesh, x, y, z, radius):
    rim = y + radius*.96
    mesh.pole("amakan", (x, y, z), (x, rim, z), radius*.69, radius, sides=12, caps=False)
    for i in range(12):
        angle, next_angle = i*math.tau/12, (i+1)*math.tau/12
        a = (x+radius*math.cos(angle), rim, z+radius*math.sin(angle))
        b = (x+radius*math.cos(next_angle), rim, z+radius*math.sin(next_angle))
        mesh.pole("fibre", a, b, .026, sides=5, caps=False)


def boathouse(mesh):
    mesh.group = "Boathouse frame and corrugated roof"
    posts = PLAN["shedPosts"]
    x0, x1 = min(p[0] for p in posts), max(p[0] for p in posts)
    z0, z1 = min(p[1] for p in posts), max(p[1] for p in posts)
    centre_x, centre_z = (x0+x1)/2, (z0+z1)/2
    eave = 4.1
    for x, z, width, depth in posts:
        base = grade(x, z)-.08 if x < 0 else -.81
        mesh.box("concrete", (x, base+.28, z), (width+.045, .62, depth+.045))
        mesh.box("wood", (x, (base+.53+eave)/2, z), (width, eave-base-.53, depth))
        for direction in (-1, 1):
            if (x == x0 and direction == 1) or (x == x1 and direction == -1):
                mesh.pole("wood", (x, eave-1.14, z), (x+direction*1.68, eave-.15, z), .082, sides=4)
        inward = 1 if z == z0 else -1
        mesh.pole("wood", (x, eave-1.13, z), (x, eave-.16, z+inward*1.25), .08, sides=4)
    for z in (z0, z1):
        mesh.box("wood", (centre_x, eave-.09, z), (x1-x0+.27, .25, .26))
    for x in (x0, x0+4.5, centre_x, x1-4.5, x1):
        mesh.box("wood", (x, eave-.12, centre_z), (.19, .26, z1-z0+.41))
        for z in (z0-.43, z1+.43):
            mesh.pole("wood", (x, eave-.19, z), (x, eave+1.56, centre_z), .094, sides=4)
        mesh.pole("wood", (x, eave+.08, centre_z), (x, eave+1.61, centre_z), .07, sides=4)
    for z in (z0+1.6, z1-1.6):
        mesh.box("wood", (centre_x, eave+.32, z), (x1-x0+.60, .14, .15))
    gabled_roof(mesh, centre_x, centre_z, x1-x0+1.26, z1-z0+1.32, eave, 1.73, "roof-zinc")

    mesh.group = "Boathouse bench and gear"
    # This narrow work platform is above the foreshore on the south side of the shed.
    # It clears the existing 7.74 m beam and the shore-side walking route.
    for i in range(15):
        mesh.box("wood", (.15+i*.205, .42, .10), (.20, .10, 1.38))
    for x in (.49, 2.54):
        for z in (-.50, .64):
            mesh.pole("wood", (x,-1.04,z), (x,.43,z), .088, sides=7)
    for x in (1.23, 2.62):
        for z in (-.24, .48):
            mesh.box("wood", (x, .92, z), (.11, .96, .10))
    mesh.box("wood", (1.925, 1.44, .12), (1.65, .12, .87))
    mesh.box("dark-recess", (1.66, 1.525, .10), (.38, .075, .08))
    mesh.box("trim", (1.86, 1.57, .10), (.086, .116, .20))
    mesh.pole("wood", (2.12,1.529,-.08), (2.46,1.529,.32), .032, sides=7)
    coil(mesh, 2.38, .49, -.33, .19)
    basket(mesh, 2.87, .47, .39, .27)
    for x, z in [(1.16,-.31), (2.40,.34), (.69,.18)]:
        mesh.pole("float", (x,1.50,z), (x,1.60,z), .072, .047, sides=8)

    lx, ly, lz = PLAN["lamp"][0]
    mesh.pole("dark-recess", (lx,ly+.09,lz), (lx, eave+1.28, lz), .018, sides=5)
    mesh.pole("dark-recess", (lx,ly+.05,lz), (lx,ly+.14,lz), .23, .074, sides=12)
    mesh.pole("lamp", (lx,ly-.13,lz), (lx,ly+.06,lz), .092, .111, sides=10)


def drawn_bangka(mesh, x, z, angle, size):
    y = grade(x, z)+.08
    half_length, half_beam = size*2.3, size*.53
    c, s = math.cos(angle), math.sin(angle)

    def local(u, v, h):
        return (x + u*c - v*s, y+h*size, z + u*s + v*c)

    rails = []
    for i in range(9):
        along = (i-4)/4
        width = half_beam*(.09 + .91 * max(0, 1-along**2)**.65)
        rails.append((along*half_length, width, .43+.29*abs(along)**3))
    for (ua, wa, ha), (ub, wb, hb) in zip(rails, rails[1:]):
        for side in (-1, 1):
            btm_a, btm_b = local(ua,side*wa*.35,.14), local(ub,side*wb*.35,.14)
            top_a, top_b = local(ua,side*wa,ha), local(ub,side*wb,hb)
            mesh.face("painted-wood", (btm_a,btm_b,top_b,top_a),
                      (-s*side,0,c*side), two_sided=True)
            mesh.pole("trim", top_a, top_b, .039*size, sides=5, caps=False)
        mesh.face("wood", (local(ua,-wa*.35,.14), local(ub,-wb*.35,.14),
                           local(ub,wb*.35,.14), local(ua,wa*.35,.14)), (0,1,0))
    for offset in (-.48, .62):
        u = offset*half_length
        mesh.pole("wood", local(u,-1.39*size,.57), local(u,1.39*size,.57), .061*size, sides=7)
        mesh.pole("trim", local(u,-half_beam*.81,.42), local(u,half_beam*.81,.42), .093*size, sides=4)
    for side in (-1, 1):
        v = side*1.32*size
        mesh.pole("wood", local(-half_length*.76,v,.28), local(half_length*.80,v,.32), .093*size,
                  .062*size, sides=8)
        for u in (-half_length*.48, half_length*.62):
            mesh.pole("wood", local(u,v,.32), local(u,v*.86,.57), .045*size, sides=6)


def working_shore(mesh):
    mesh.group = "Beached bangkas"
    for x, z, heading, scale in [(-4.6, 41.5, .18, 1.12), (-4.7, -48, -.21, .83)]:
        drawn_bangka(mesh, x, z, heading, scale)
    mesh.group = "Net rack, floats and fish baskets"
    a = (-7.7, grade(-7.7, 44), 44)
    b = (-7.7, grade(-7.7, 49.4), 49.4)
    for x, y, z in (a, b):
        mesh.pole("wood", (x,y-.18,z), (x,y+2.24,z), .067, sides=7)
    top = [(x,y+2.12,z) for x,y,z in (a,b)]
    mesh.pole("wood", top[0], top[1], .048, sides=7)
    for i in range(41):
        t = i/40
        z = a[2]*(1-t)+b[2]*t
        start_y = (a[1]*(1-t)+b[1]*t)+2.1
        height = 1.39+.28*math.sin(math.pi*t)
        rope(mesh, "faded-green", (a[0]+.055,start_y,z), (a[0]+.40,start_y-height,z), .03, .011, 3)
    for i in range(14):
        t = i/13
        rope(mesh, "faded-green", (a[0]+.055+.35*t,a[1]+2.1-1.39*t,a[2]),
             (b[0]+.055+.35*t,b[1]+2.1-1.39*t,b[2]), .23*t, .011, 10)
    for i in range(11):
        z = a[2]+i*.54
        mesh.pole("float", (a[0]+.05,a[1]+2.04,z), (a[0]+.05,a[1]+2.14,z), .063, .051, sides=6)
    for x, z, radius in [(-7, 45.9, .35), (-7.1, 46.7, .28), (-9.4, -48.1, .31)]:
        basket(mesh, x, grade(x,z), z, radius)
    coil(mesh, -8.3, grade(-8.3,44)+.05, 44, .29)


def palm(mesh, x, z, height, bend, variation):
    y = grade(x, z)
    stem = []
    for i in range(7):
        t = i/6
        stem.append((x+bend*t*t, y+height*t, z+.52*bend*t*t))
    for i, (a, b) in enumerate(zip(stem, stem[1:])):
        radius = .21-.018*i
        mesh.pole("wood", a, b, radius, radius-.012, sides=8, caps=False)
        ring = tuple(a[k]*.24+b[k]*.76 for k in range(3))
        ring_top = (ring[0], ring[1]+.045, ring[2])
        mesh.pole("fibre", ring, ring_top, radius+.014, radius+.007, sides=8, caps=False)
    crown = Vector(stem[-1])
    for i in range(8):
        angle = variation + i*math.tau/8 + RNG.uniform(-.19, .19)
        length = RNG.uniform(1.68, 2.67)
        reach = Vector((math.cos(angle),0,math.sin(angle)))
        wing = Vector((-reach.z,0,reach.x))
        arch = RNG.uniform(.33, .74)
        drop = RNG.uniform(.23, .85)

        def rachis(t):
            return crown + reach*length*t + Vector((0, 4*arch*t*(1-t)-drop*t**2, 0))

        for j in range(4):
            mesh.pole("leaf-light", rachis(j/4), rachis((j+1)/4), .029-j*.004, sides=4, caps=False)
        for j in range(7):
            t = .13 + j*.114
            root = rachis(t)
            leaflet_width = length * (.32 * math.sin(math.pi*t)**.74)
            for side in (-1, 1):
                tip = root + wing*(leaflet_width*side) + reach*.21 + Vector((0,-.19-j*.012,0))
                central = root*.50 + tip*.50 + Vector((0,.061,0))
                a = root - reach*.059
                b = root + reach*.098
                color = ("leaf-green", "leaf-light", "leaf-shadow")[(i+j+(side+1)//2)%3]
                mesh.face(color, (a, b, tip, central), (0,1,0), two_sided=True)


def banana(mesh, x, z, height, variation, detail=True):
    y = grade(x, z)
    crown = Vector((x, y+height, z))
    mesh.pole("leaf-shadow", (x,y-.06,z), crown, .13, .074, sides=8)
    leaves, sections = (7, 6) if detail else (5, 2)
    for i in range(leaves):
        angle = variation + i*math.tau/leaves
        reach = Vector((math.cos(angle),0,math.sin(angle)))
        width = Vector((-reach.z,0,reach.x))
        length = RNG.uniform(.91, 1.58)
        growth = RNG.uniform(.29,.61)
        stem = crown + reach*.42 + Vector((0,growth,0))
        mesh.pole("leaf-light", crown, stem, .028, .018, sides=5, caps=False)
        rows = []
        for j in range(sections+1):
            t = j/sections
            middle = stem + reach*t*length + Vector((0,growth*t-.87*t*t,0))
            spread = .055 + .32*math.sin(t*math.pi)**.65
            rows.append((middle, middle-width*spread-Vector((0,.075,0)),
                         middle+width*spread-Vector((0,.053,0))))
        for j, (a,b) in enumerate(zip(rows,rows[1:])):
            for side in (1,2):
                if (i+j+side)%7 == 0:
                    edge = a[side]*.78+b[side]*.22
                    polygon = (a[0], a[side], edge, b[0])
                else:
                    polygon = (a[0], a[side], b[side], b[0])
                mesh.face("leaf-green" if side==1 else "leaf-light", polygon, (0,1,0), two_sided=True)


def vegetation(mesh):
    mesh.group = "Coconut palms"
    positions = [(-8,-57),(-14,-46),(-22,-43),(-27,-32),(-29,-18),(-29,-4),(-29,9),
                 (-30,21),(-29,31),(-20,42),(-10,56),(-6,54),(-15,60),(-33,44)]
    for i, (x,z) in enumerate(positions):
        palm(mesh, x, z, RNG.uniform(6.2,10.1), RNG.uniform(-.65,.76), i*1.52)
    mesh.group = "Banana plants and coastal scrub"
    for i, (x,z) in enumerate([(-30,-28),(-29,-23),(-28,4),(-29,5.5),(-27,32),
                              (-24,39),(-23.5,40),(-17,42),(-17,-43),(-15,-44)]):
        banana(mesh, x, z, RNG.uniform(1.25,2.30), i*1.59)
    for i in range(34):
        z = RNG.uniform(-75,75)
        x = RNG.uniform(-91,-35)
        height = RNG.uniform(.44,1.55)
        banana(mesh, x, z, height, i*1.32, detail=False)


def main():
    scene = bpy.context.scene
    for obj in tuple(scene.objects):
        bpy.data.objects.remove(obj, do_unlink=True)
    bpy.context.preferences.filepaths.save_version = 0
    scene.unit_settings.system = "METRIC"
    scene.unit_settings.scale_length = 1
    collection = bpy.data.collections.new("Trintsera Village")
    scene.collection.children.link(collection)
    mesh = VillageMeshes()
    terrain(mesh)
    for style, entry in enumerate(PLAN["buildings"]):
        house(mesh, entry, style)
    fence_and_utilities(mesh)
    boathouse(mesh)
    working_shore(mesh)
    vegetation(mesh)
    mesh.compile(collection)
    output = SOURCE / "source" / "asset.blend"
    bpy.ops.wm.save_as_mainfile(filepath=str(output), compress=True, relative_remap=False)
    print("TRINTSERA_TRIANGLES " + json.dumps(mesh.triangles, sort_keys=True))


if __name__ == "__main__":
    main()

