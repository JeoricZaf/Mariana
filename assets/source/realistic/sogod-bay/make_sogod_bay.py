"""Build the authored full-scale Sogod Bay silhouette for the backdrop camera."""
import json
import math
from pathlib import Path

import bpy

SOURCE = Path(__file__).resolve().parent
ROOT = SOURCE.parents[3]
DATA = json.loads((SOURCE / "SOGOD_BAY_LAYOUT.json").read_text(encoding="utf-8-sig"))
PLAN = ROOT / "src/main/resources/models/trintsera/layout.properties"

MATERIALS = {
    "Coastal shelf": (.203, .239, .155),
    "Low forest": (.147, .227, .148),
    "Upland forest": (.124, .202, .146),
    "Ravines": (.102, .170, .126),
}


def lerp(a, b, t):
    return a + (b - a) * t


def mix(a, b, t):
    return tuple(lerp(x, y, t) for x, y in zip(a, b))


def smooth(t):
    return t * t * (3 - 2 * t)


def shore_points():
    for line in PLAN.read_text(encoding="utf-8-sig").splitlines():
        if line.startswith("shore="):
            return [tuple(map(float, point.split(","))) for point in line[6:].split(";")]
    raise ValueError("Missing shore in shared Trintsera layout")


def local_shore(shore, z):
    for a, b in zip(shore, shore[1:]):
        if z <= b[1]:
            fraction = max(0, (z - a[1]) / (b[1] - a[1]))
            return lerp(a[0], b[0], fraction)
    return shore[-1][0]


def sample(rows, step, mainland):
    output = []
    for a, b in zip(rows, rows[1:]):
        length = math.hypot(b[0]-a[0], b[1]-a[1]) if mainland else b[0]-a[0]
        count = max(1, math.ceil(length / step))
        for i in range(count):
            t = i / count
            row = mix(a, b, t)
            output.append((*row[:3], *mix(a[3:], b[3:], smooth(t))))
    return output + [rows[-1]]


def village_grade(x, z, shore_x):
    # Match the M3 hillside at the regional mesh seam.
    ground = .28 + min(1.12, max(0, shore_x - x) * .055)
    inland = max(0, -29 - x)
    return ground + inland * (.09 + .048 * math.sin(z * .045)) + inland**1.45 * .016


def mainland_profiles():
    coast = list(DATA["mainland_west_and_head"] + DATA["mainland_east"])
    insertion = next(i for i, point in enumerate(coast) if point[1] == -235)
    shore = shore_points()
    village_z = [136, 106, 82, *[point[1] for point in reversed(shore)], -82, -106, -136]
    joins = []
    for z in village_z:
        x = local_shore(shore, z)
        if z > 82:
            x = lerp(x, coast[insertion-1][0], (z-82)/(240-82))
        elif z < -82:
            x = lerp(x, coast[insertion][0], (-z-82)/(235-82))
        joins.append((x, z, 102, 3450, lerp(283, 295, (240-z)/475)))
    coast[insertion:insertion] = joins
    sampled = sample(coast, 175, mainland=True)
    profiles = []
    for i, (x, z, plain, ridge, height) in enumerate(sampled):
        before = sampled[max(0, i - 1)]
        after = sampled[min(i + 1, len(sampled) - 1)]
        dx, dz = after[0]-before[0], after[1]-before[1]
        length = math.hypot(dx, dz)
        nx, nz = dz/length, -dx/length
        local = abs(z) < 840 and abs(x) < 170
        if local:
            blend = smooth(max(0, (abs(z)-82)/758))
            nx, nz = mix((-1, 0), (nx, nz), blend)
        crest = height * (1 - .032*(1 + math.sin(z*.0043+x*.00067)))
        gullies = .53 + .14*math.sin(z*.00145+x*.00105) + .045*math.sin(z*.0064)
        ridge_back = min(968, crest * (.83 + .12*math.cos(z*.00082)) + 105)
        foot_y = plain * .068
        coast_y = -1.1
        if local:
            foot_y = lerp(village_grade(x-102, z, x), foot_y, blend)
            coast_y = lerp(.28, coast_y, blend)

        distances = (0, plain*.21, plain, lerp(plain, ridge, .30), lerp(plain, ridge, .65),
                     ridge, ridge+920, ridge+2660, ridge+5580)
        heights = (coast_y, max(1.7, foot_y*.17), foot_y, crest*gullies*.52,
                   crest*(.69+.11*math.sin(z*.0018)), crest, crest*.73, ridge_back, crest*.37)
        profiles.append([(x+nx*d, y, z+nz*d) for d, y in zip(distances, heights)])
    gaps = {i for i, (a, b) in enumerate(zip(sampled, sampled[1:]))
            if abs(a[0]) < 170 and abs(b[0]) < 170 and -82 <= a[1] <= 82 and -82 <= b[1] <= 82}
    # The village renders in a separate depth pass. Extend a low, short shelf
    # beneath its boundary so the sky cannot show through the two terrain edges.
    underlap = []
    for x, z, _, _, _ in sampled:
        if abs(z) <= 136 and abs(x) < 170:
            distances = (.45, 7, 17, 25, 34, 48, 67, 87, 103, 114)
            underlap.append([(x-d, village_grade(x-d, z, x)-.36, z) for d in distances])
    return profiles, gaps, underlap


def island_profiles(key, step):
    profiles = []
    for z, west, east, fraction, height in sample(DATA[key], step, mainland=False):
        crest = lerp(west, east, fraction)
        h = height * (.969 + .031*math.cos(z*.0031))
        lower = .38 + .094*math.sin(z*.0023)
        left = [(lerp(west, crest, t), y, z) for t, y in
                [(0, -1.35), (.07, h*.06), (.34, h*lower), (.65, h*.68), (.87, h*.83)]]
        right = [(lerp(crest, east, t), y, z) for t, y in
                 [(.19, h*.77), (.43, h*.55), (.79, h*.14), (1, -1.35)]]
        profiles.append(left + [(crest, h, z)] + right)
    return profiles


def choose_material(points):
    z, x, y = (sum(values) / len(values) for values in zip(*points))
    pattern = math.sin(x*.0037+z*.0011) + .52*math.sin(z*.0036-x*.00092)
    if y < 14 and pattern > -.82:
        return 0
    if y < 180 and pattern > -.30:
        return 1
    return 2 if pattern > -.82 else 3


def build_land(name, profiles, materials, collection, gaps=(), underlap=None):
    vertices, faces, face_materials = [], [], []
    grids = [(profiles, gaps)]
    if underlap:
        grids.append((underlap, ()))
    for grid, omitted in grids:
        columns = len(grid[0])
        offset = len(vertices)
        vertices.extend((z, x, y) for row in grid for x, y, z in row)
        for row in range(len(grid) - 1):
            for column in range(2 if row in omitted else 0, columns - 1):
                a = offset + row*columns + column
                indices = (a, a + columns, a + columns + 1, a + 1)
                points = tuple(vertices[i] for i in indices)
                p, q, r = points[:3]
                normal_z = (q[0]-p[0])*(r[1]-p[1]) - (q[1]-p[1])*(r[0]-p[0])
                if normal_z < 0:
                    indices = tuple(reversed(indices))
                faces.append(indices)
                face_materials.append(choose_material(points))
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(vertices, [], faces)
    mesh.update()
    uv = mesh.uv_layers.new(name="Diffuse")
    for material in materials:
        mesh.materials.append(material)
    for polygon, index in zip(mesh.polygons, face_materials):
        polygon.material_index = index
        polygon.use_smooth = True
        for loop, vertex_index in zip(polygon.loop_indices, polygon.vertices):
            z, x, _ = vertices[vertex_index]
            uv.data[loop].uv = (x / 500, z / 500)
    obj = bpy.data.objects.new(name, mesh)
    collection.objects.link(obj)
    print(f"{name}: {len(faces)*2} triangles")


def main():
    scene = bpy.context.scene
    for obj in tuple(scene.objects):
        bpy.data.objects.remove(obj, do_unlink=True)
    bpy.context.preferences.filepaths.save_version = 0
    scene.unit_settings.system = "METRIC"
    scene.unit_settings.scale_length = 1
    collection = bpy.data.collections.new("Sogod Bay Skyline")
    scene.collection.children.link(collection)
    materials = []
    for name, color in MATERIALS.items():
        material = bpy.data.materials.new(name)
        material.use_nodes = True
        shader = material.node_tree.nodes.get("Principled BSDF")
        shader.inputs["Base Color"].default_value = (*color, 1)
        shader.inputs["Roughness"].default_value = .91
        materials.append(material)
    mainland, gaps, underlap = mainland_profiles()
    build_land("Southern Leyte mainland", mainland, materials, collection, gaps, underlap)
    build_land("Panaon Island", island_profiles("panaon", 148), materials, collection)
    build_land("Limasawa Island", island_profiles("limasawa", 110), materials, collection)
    bpy.ops.wm.save_as_mainfile(filepath=str(SOURCE / "source" / "asset.blend"), compress=True, relative_remap=False)


if __name__ == "__main__":
    main()
