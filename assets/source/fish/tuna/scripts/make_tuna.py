"""Original yellowfin-like tuna for Fifth Tide, authored in Blender metres."""
import math
import shutil
from pathlib import Path

import bpy
from mathutils import Vector
from mathutils.geometry import tessellate_polygon

ROOT = Path(__file__).resolve().parents[1]
for folder in ("source", "textures", "staged", "renders", "logs"):
    (ROOT / folder).mkdir(exist_ok=True)

bpy.ops.object.select_all(action="SELECT")
bpy.ops.object.delete(use_global=False)


def clamp(x):
    return max(0.0, min(1.0, x))


def mix(a, b, t):
    return tuple(a[i] * (1 - t) + b[i] * t for i in range(3))


def smooth(a, b, x):
    t = clamp((x - a) / (b - a))
    return t * t * (3 - 2 * t)


def make_image(name, suffix, size, color):
    image = bpy.data.images.new(f"tuna-{name}-{suffix}", size, size, alpha=False)
    if suffix != "color":
        image.colorspace_settings.name = "Non-Color"
    pixels = []
    for y in range(size):
        v = (y + .5) / size
        for x in range(size):
            u = (x + .5) / size
            pixels.extend((*color(u, v), 1.0))
    image.pixels[:] = pixels
    path = ROOT / "textures" / f"tuna-{name}-{suffix}.png"
    image.filepath_raw = str(path)
    image.file_format = "PNG"
    image.save()
    image.pack()
    image.use_fake_user = True
    shutil.copy2(path, ROOT / "staged" / path.name)
    return image


def skin_color(u, v):
    vertical = math.sin(v * 2 * math.pi)
    belly = (.79, .83, .79)
    silver = (.39, .56, .63)
    blue = (.027, .075, .145)
    c = mix(belly, silver, smooth(-.64, -.05, vertical))
    c = mix(c, blue, smooth(.22, .57, vertical))
    stripe = math.exp(-((vertical - .24) / .075) ** 2) * smooth(.05, .2, u) * (1 - smooth(.78, .96, u))
    c = mix(c, (.84, .66, .18), stripe * .7)
    scale = 1 + .025 * math.sin(u * 195) * math.sin(v * 101)
    return tuple(clamp(k * scale) for k in c)


def fin_color(u, v):
    if u > .79:
        c = mix((.035, .09, .17), (.10, .18, .24), v)
    elif u > .46:
        c = mix((.32, .25, .10), (.74, .57, .13), smooth(.46, .79, u))
    else:
        c = mix((.65, .46, .075), (1.0, .82, .19), smooth(0, .46, u))
    return tuple(clamp(k * (.96 + .04 * math.sin(v * 64))) for k in c)


def detail_color(u, v):
    return (.012 + .012 * v, .026 + .017 * v, .046 + .026 * v)


def material(name, color_fn, rough, metal):
    images = {
        "color": make_image(name, "color", 512, color_fn),
        "surface": make_image(name, "surface", 128, lambda u, v: (rough, metal, .96)),
        "normal": make_image(name, "normal", 128, lambda u, v: (.5, .5, 1.0)),
    }
    mat = bpy.data.materials.new("real-tuna-" + name)
    mat.use_nodes = True
    nodes = mat.node_tree.nodes
    bsdf = nodes.get("Principled BSDF")
    tex = nodes.new("ShaderNodeTexImage")
    tex.image = images["color"]
    mat.node_tree.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    bsdf.inputs["Roughness"].default_value = rough
    bsdf.inputs["Metallic"].default_value = metal
    return mat


SKIN = material("skin", skin_color, .31, .16)
FIN = material("fin", fin_color, .43, .04)
DETAIL = material("detail", detail_color, .23, .03)


def mesh_object(name, vertices, faces, uvs, mat, smooth_faces=False):
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(vertices, [], faces)
    mesh.update()
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.scene.collection.objects.link(obj)
    mesh.materials.append(mat)
    uv_layer = mesh.uv_layers.new(name="UVMap")
    for polygon, coords in zip(mesh.polygons, uvs):
        polygon.use_smooth = smooth_faces
        for loop_index, uv in zip(polygon.loop_indices, coords):
            uv_layer.data[loop_index].uv = uv
    return obj


profiles = [
    (-.423, .014, .018, -.006), (-.382, .026, .030, -.006),
    (-.34, .047, .057, -.002), (-.28, .071, .083, 0),
    (-.20, .101, .117, 0), (-.10, .125, .146, .002),
    (.02, .139, .166, .001), (.14, .129, .155, 0),
    (.26, .105, .127, -.002), (.36, .076, .089, -.004),
    (.44, .043, .050, -.007), (.496, .017, .022, -.008),
    (.525, .002, .006, -.008),
]


def shape(y):
    for i in range(len(profiles) - 1):
        lo, hi = profiles[i:i+2]
        if lo[0] <= y <= hi[0]:
            t = (y - lo[0]) / (hi[0] - lo[0])
            before = profiles[max(0, i - 1)]
            after = profiles[min(len(profiles) - 1, i + 2)]
            result = []
            for j in (1, 2, 3):
                slope0 = (hi[j] - before[j]) / (hi[0] - before[0]) * (hi[0] - lo[0])
                slope1 = (after[j] - lo[j]) / (after[0] - lo[0]) * (hi[0] - lo[0])
                result.append((2*t**3 - 3*t*t + 1)*lo[j] + (t**3 - 2*t*t + t)*slope0
                              + (-2*t**3 + 3*t*t)*hi[j] + (t**3 - t*t)*slope1)
            return tuple(result)
    return profiles[0][1:] if y < profiles[0][0] else profiles[-1][1:]


RINGS, SIDES = 52, 32
verts = []
for j in range(RINGS + 1):
    y = -.423 + (.525 + .423) * j / RINGS
    rx, rz, z0 = shape(y)
    for k in range(SIDES + 1):
        a = 2 * math.pi * k / SIDES
        # Slight left-right swimming bend, strongest toward the tail.
        bend = .008 * math.sin((.525 - y) * 5) * smooth(.1, .4, -y)
        verts.append((rx * math.cos(a) + bend, y, z0 + rz * math.sin(a)))
faces, uvs = [], []
for j in range(RINGS):
    for k in range(SIDES):
        a, b = j * (SIDES + 1) + k, (j + 1) * (SIDES + 1) + k
        faces.append((a, b, b + 1, a + 1))
        u0, u1 = j / RINGS, (j + 1) / RINGS
        v0, v1 = k / SIDES, (k + 1) / SIDES
        uvs.append(((u0, v0), (u1, v0), (u1, v1), (u0, v1)))
for ring, reverse in ((0, True), (RINGS, False)):
    indices = [ring * (SIDES + 1) + k for k in range(SIDES)]
    faces.append(tuple(reversed(indices)) if reverse else tuple(indices))
    uvs.append(tuple((ring / RINGS, k / SIDES) for k in (range(SIDES - 1, -1, -1) if reverse else range(SIDES))))
body = mesh_object("Muscular torpedo body", verts, faces, uvs, SKIN, True)


def thick_fin(name, outline, material, axis="x", uv_band=(0, .44), thickness=.004):
    outline = [Vector(p) for p in outline]
    n = len(outline)
    offset = Vector((thickness / 2, 0, 0)) if axis == "x" else Vector((0, 0, thickness / 2))
    vertices = [tuple(p + offset) for p in outline] + [tuple(p - offset) for p in outline]
    triangles = tessellate_polygon([outline])
    faces = []
    for tri in triangles:
        ids = tuple(tri)
        a, b, c = (outline[i] for i in ids)
        face_normal = (b - a).cross(c - a)
        if face_normal.x < 0 if axis == "x" else face_normal.z < 0:
            ids = (ids[0], ids[2], ids[1])
        faces.extend((ids, tuple(i + n for i in reversed(ids))))
    for i in range(n):
        j = (i + 1) % n
        faces.append((i, j, j + n, i + n))
    if axis == "x":
        xy = [(p.y, p.z) for p in outline]
    else:
        xy = [(p.x, p.y) for p in outline]
    us, vs = zip(*xy)
    def uv(i):
        a, b = xy[i % n]
        u = (a - min(us)) / max(max(us) - min(us), 1e-6)
        v = (b - min(vs)) / max(max(vs) - min(vs), 1e-6)
        return (uv_band[0] + (uv_band[1] - uv_band[0]) * u, v)
    return mesh_object(name, vertices, faces, [tuple(uv(i) for i in face) for face in faces], material)


# First dorsal and paired ventral keel are dark; second dorsal and anal are long yellow sickles.
thick_fin("First dorsal", [(-.004, .27, .115), (-.004, .19, .20), (-.004, .12, .205), (-.004, -.025, .153), (-.004, -.10, .14), (-.004, .10, .145)], FIN, uv_band=(.80, .99), thickness=.009)
thick_fin("Second dorsal yellow sickle", [(-.004, -.105, .14), (-.004, -.16, .178), (-.004, -.28, .265), (-.004, -.24, .215), (-.004, -.21, .15)], FIN, thickness=.006)
thick_fin("Anal yellow sickle", [(-.004, -.09, -.135), (-.004, -.16, -.17), (-.004, -.285, -.255), (-.004, -.245, -.205), (-.004, -.205, -.145)], FIN, thickness=.006)
thick_fin("Pelvic fin left", [(.028, .27, -.103), (.06, .15, -.19), (.045, .02, -.17), (.02, .15, -.13)], FIN, axis="z", uv_band=(.80, .99), thickness=.006)
thick_fin("Pelvic fin right", [(-.028, .27, -.103), (-.06, .15, -.19), (-.045, .02, -.17), (-.02, .15, -.13)], FIN, axis="z", uv_band=(.80, .99), thickness=.006)

for side in (-1, 1):
    thick_fin("Long swept pectoral " + str(side), [
        (side * .083, .265, .028), (side * .15, .17, .012),
        (side * .29, -.20, .002), (side * .225, -.13, .013),
        (side * .11, .02, .024),
    ], FIN, axis="z", uv_band=(.80, .99), thickness=.006)

for i in range(6):
    y = -.225 - i * .032
    _, rz, z0 = shape(y)
    for sign, label in ((1, "upper"), (-1, "lower")):
        z = z0 + sign * rz
        thick_fin(f"{label} finlet {i+1}", [
            (0, y + .012, z), (0, y - .004, z + sign * .027),
            (0, y - .016, z + sign * .005),
        ], FIN, thickness=.004)

# Narrow peduncle and an open crescent caudal fin, with swept, pointed tips.
for sign, label in ((1, "upper"), (-1, "lower")):
    thick_fin(label + " lunate tail lobe", [
        (0, -.405, sign * .01), (0, -.455, sign * .068),
        (0, -.500, sign * .146), (0, -.525, sign * .200),
        (0, -.485, sign * .178), (0, -.443, sign * .078),
        (0, -.465, 0),
    ], FIN, uv_band=(.48, .77), thickness=.007)
thick_fin("Caudal keel", [(0, -.36, -.019), (0, -.40, -.025), (0, -.45, 0), (0, -.40, .024), (0, -.36, .018)], FIN, uv_band=(.80, .99), thickness=.006)


def sphere(name, center, scale, material):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=16, ring_count=8, location=center)
    obj = bpy.context.object
    obj.name = name
    obj.scale = scale
    obj.data.materials.append(material)
    for face in obj.data.polygons:
        face.use_smooth = True


def tube(name, path, radius, material):
    curve = bpy.data.curves.new(name, type="CURVE")
    curve.dimensions = "3D"
    curve.resolution_u = 2
    curve.bevel_depth = radius
    curve.bevel_resolution = 2
    spline = curve.splines.new("POLY")
    spline.points.add(len(path) - 1)
    for point, pos in zip(spline.points, path):
        point.co = (*pos, 1)
    obj = bpy.data.objects.new(name, curve)
    bpy.context.scene.collection.objects.link(obj)
    obj.data.materials.append(material)
    bpy.context.view_layer.objects.active = obj
    obj.select_set(True)
    bpy.ops.object.convert(target="MESH")
    obj.select_set(False)
    # Blender's curve conversion supplies a regular UV map.
    assert obj.data.uv_layers.active, name


for side in (-1, 1):
    sphere("Golden eye rim " + str(side), (side * .082, .359, .031), (.005, .017, .017), FIN)
    sphere("Black glass eye " + str(side), (side * .087, .359, .031), (.006, .010, .010), DETAIL)
    gill = []
    for i in range(10):
        t = i / 9
        y = .295 - .108 * t
        rx, rz, z0 = shape(y)
        z = .08 - .18 * t + .006 * math.sin(t * math.pi)
        x = side * (rx * math.sqrt(max(.01, 1 - ((z - z0) / rz) ** 2)) + .009)
        gill.append((x, y, z))
    tube("Gill cover edge " + str(side), gill, .0019, DETAIL)
    tube("Mouth seam " + str(side), [
        (side * .004, .522, -.011), (side * .026, .476, -.022),
        (side * .044, .444, -.024),
    ], .0016, DETAIL)

# Render cameras and lamps are hidden from the exporter because they are not meshes.
world = bpy.data.worlds.new("Blue studio")
bpy.context.scene.world = world
world.use_nodes = True
world.node_tree.nodes["Background"].inputs["Color"].default_value = (.15, .22, .31, 1)
world.node_tree.nodes["Background"].inputs["Strength"].default_value = .55


def area(name, location, energy, size):
    data = bpy.data.lights.new(name, "AREA")
    obj = bpy.data.objects.new(name, data)
    bpy.context.scene.collection.objects.link(obj)
    obj.location = location
    direction = Vector((0, 0, 0)) - obj.location
    obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    data.energy = energy
    data.shape = "DISK"
    data.size = size


area("Broad key", (1.1, .4, 1.4), 95, 2.0)
area("Silver fill", (-1.1, -.1, .45), 65, 1.5)
area("Top rim", (.1, -.9, 1.3), 70, 1.2)
camera_data = bpy.data.cameras.new("Review orthographic")
camera = bpy.data.objects.new("Review orthographic", camera_data)
bpy.context.scene.collection.objects.link(camera)
bpy.context.scene.camera = camera
camera_data.type = "ORTHO"
camera_data.ortho_scale = 1.28
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.samples = 32
scene.render.resolution_x = 1200
scene.render.resolution_y = 900
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = "PNG"
scene.view_settings.view_transform = "AgX"

for label, location in (
    ("side", (1.8, .02, .34)),
    ("quarter", (1.25, 1.18, .55)),
    ("top", (.45, .12, 1.9)),
):
    camera.location = location
    target = Vector((0, 0, 0))
    camera.rotation_euler = (target - camera.location).to_track_quat("-Z", "Y").to_euler()
    scene.render.filepath = str(ROOT / "renders" / f"tuna-{label}.png")
    bpy.ops.render.render(write_still=True)

scene.render.filepath = "//"
bpy.ops.wm.save_as_mainfile(filepath=str(ROOT / "source" / "tuna.blend"))
print("TUNA_SOURCE_READY", flush=True)
