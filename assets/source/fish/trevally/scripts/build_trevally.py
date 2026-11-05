"""Build an original talakitok-inspired trevally with stock Blender."""
import math
import shutil
from pathlib import Path

import bpy
from mathutils import Vector


ROOT = Path(__file__).resolve().parents[1]
for folder in ("source", "textures", "staged", "renders"):
    (ROOT / folder).mkdir(exist_ok=True)
bpy.ops.object.select_all(action="SELECT")
bpy.ops.object.delete(use_global=False)


def image(name, size, sample, space="sRGB"):
    im = bpy.data.images.new(name, width=size, height=size, alpha=False)
    pixels = []
    for row in range(size):
        v = (row + 0.5) / size
        for col in range(size):
            u = (col + 0.5) / size
            pixels.extend((*sample(u, v), 1.0))
    im.pixels.foreach_set(pixels)
    im.filepath_raw = str(ROOT / "textures" / (name + ".png"))
    im.file_format = "PNG"
    im.save()
    im.colorspace_settings.name = space
    im.pack()
    shutil.copy2(ROOT / "textures" / (name + ".png"), ROOT / "staged" / (name + ".png"))
    return im


def clamp(x):
    return min(1, max(0, x))


def skin_color(u, v):
    angle = v * 2 * math.pi
    height = math.cos(angle)
    top = clamp((height + 0.10) / 0.80)
    belly = clamp((-height + 0.03) / 0.75)
    # Dark olive-blue back, warm silver flanks, pearly belly.
    rgb = [.37 - .30 * top + .08 * belly,
           .39 - .27 * top + .08 * belly,
           .38 - .25 * top + .11 * belly]
    gold = math.exp(-((height - .07) / .24) ** 2) * .10
    rgb[0] += gold
    rgb[1] += gold * .75
    rgb[2] -= gold * .6
    # Uneven metallic scale flashes and a darker caudal scute track.
    ripple = math.sin(u * 108 + math.sin(v * 167) * 1.4) * math.sin(v * 235)
    flash = .015 * ripple * (1 - .5 * top)
    scute = clamp((.24 - u) * 12) * math.exp(-(height / .15) ** 2)
    return tuple(clamp(c + flash - .15 * scute) for c in rgb)


def fin_color(u, v):
    ray = math.sin(u * 95) ** 2
    edge = clamp(abs(v - .5) * 2)
    dark = .12 * edge + .07 * ray
    return (.30 - dark, .29 - dark, .21 - dark)


def eye_color(u, v):
    r = math.hypot(u - .5, v - .5)
    if r < .23:
        return (.014, .019, .021)
    if r < .38:
        t = .04 * math.sin(math.atan2(v - .5, u - .5) * 30)
        return (.68 + t, .55 + t, .27)
    return (.12, .10, .065)


def constant(rgb):
    return lambda _u, _v: rgb


def material(label, color_fn, roughness, metal, size=512):
    name = "trevally-" + label
    color = image(name + "-color", size, color_fn)
    surface = image(name + "-surface", 256, constant((roughness, metal, .96)), "Non-Color")
    normal = image(name + "-normal", 256, constant((.5, .5, 1)), "Non-Color")
    mat = bpy.data.materials.new("real-" + name)
    mat.use_nodes = True
    nodes = mat.node_tree.nodes
    bsdf = nodes.get("Principled BSDF")
    bsdf.inputs["Roughness"].default_value = roughness
    bsdf.inputs["Metallic"].default_value = metal
    tex = nodes.new("ShaderNodeTexImage")
    tex.image = color
    mat.node_tree.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    return mat


skin = material("skin", skin_color, .34, .17)
fin = material("fin", fin_color, .48, .06)
detail = material("eye", eye_color, .31, .10, 256)


def mesh_object(name, vertices, faces, uv_points, mat, smooth=True):
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(vertices, [], faces)
    mesh.update()
    mesh.materials.append(mat)
    uv = mesh.uv_layers.new(name="UVMap")
    for poly in mesh.polygons:
        poly.use_smooth = smooth
        for loop in poly.loop_indices:
            uv.data[loop].uv = uv_points[mesh.loops[loop].vertex_index]
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.collection.objects.link(obj)
    return obj


# Blender: X lateral, Y toward snout, Z up. The foremost nose is at +0.33 Y.
profile = [
    (-.276, .014, .013, -.002), (-.255, .029, .019, 0),
    (-.220, .056, .028, 0), (-.175, .082, .039, .002),
    (-.120, .113, .051, .003), (-.065, .139, .060, .004),
    (0, .153, .066, .006), (.065, .158, .069, .008),
    (.125, .155, .066, .008), (.175, .141, .061, .004),
    (.220, .119, .052, -.002), (.260, .089, .042, -.009),
    (.295, .052, .030, -.017), (.320, .023, .018, -.023),
    (.333, .008, .010, -.025),
]
verts, uvs, faces = [], [], []
sides = 40
for j, (y, height, width, center) in enumerate(profile):
    for i in range(sides + 1):
        theta = 2 * math.pi * i / sides
        verts.append((width * math.sin(theta), y, center + height * math.cos(theta)))
        uvs.append(((y + .276) / .609, i / sides))
for j in range(len(profile) - 1):
    for i in range(sides):
        a, b = j * (sides + 1) + i, j * (sides + 1) + i + 1
        c, d = (j + 1) * (sides + 1) + i, (j + 1) * (sides + 1) + i + 1
        faces.extend(((a, b, c), (b, d, c)))
faces.append(tuple(reversed(tuple(range(sides)))))
faces.append(tuple((len(profile) - 1) * (sides + 1) + i for i in range(sides)))
body = mesh_object("01 deep compressed body", verts, faces, uvs, skin)


def thick_fin(name, outline, thickness=.003, uv_scale=1):
    """Triangulated convex fan with physical side walls and both outward faces."""
    n = len(outline)
    centre = tuple(sum(p[k] for p in outline) / n for k in range(3))
    direction = Vector(outline[1]) - Vector(outline[0])
    other = Vector(outline[2]) - Vector(outline[0])
    normal = direction.cross(other).normalized()
    vertices = [tuple(Vector(p) + normal * thickness / 2) for p in outline]
    vertices += [tuple(Vector(p) - normal * thickness / 2) for p in outline]
    vertices += [tuple(Vector(centre) + normal * thickness / 2), tuple(Vector(centre) - normal * thickness / 2)]
    ys = [p[1] for p in outline]
    zs = [p[2] for p in outline]
    ymin, ymax = min(ys), max(ys)
    zmin, zmax = min(zs), max(zs)
    uv_one = [((p[1] - ymin) / max(.001, ymax-ymin), (p[2] - zmin) / max(.001, zmax-zmin)) for p in outline]
    uv_center = (sum(u for u, _ in uv_one) / n, sum(v for _, v in uv_one) / n)
    uv = uv_one + uv_one + [uv_center, uv_center]
    polygons = []
    for i in range(n):
        k = (i + 1) % n
        polygons += [(2*n, i, k), (2*n+1, n+k, n+i), (i, n+i, k), (k, n+i, n+k)]
    return mesh_object(name, vertices, polygons, uv, fin, False)


# Tall anterior dorsal, long low posterior dorsal, mirrored anal, forked caudal.
thick_fin("02 dorsal fin", [(-.005,.185,.137), (-.005,.100,.164), (-.005,.033,.222),
          (-.005,-.022,.225), (-.005,-.085,.199), (-.005,-.205,.082),
          (-.005,-.145,.103)], .004)
thick_fin("03 anal fin", [(-.005,.104,-.142),(-.005,.035,-.154),(-.005,-.015,-.213),
          (-.005,-.075,-.218),(-.005,-.130,-.184),(-.005,-.218,-.054)], .004)
thick_fin("04 tail upper fork", [(0,-.270,.005),(0,-.290,.034),(0,-.317,.095),
          (0,-.340,.165),(0,-.309,.143),(0,-.269,.081),(0,-.273,.029)], .004)
thick_fin("05 tail lower fork", [(0,-.270,-.005),(0,-.290,-.034),(0,-.317,-.095),
          (0,-.340,-.165),(0,-.309,-.143),(0,-.269,-.081),(0,-.273,-.029)], .004)
for side in (-1, 1):
    # Sickle-like pectoral fin sweeps aft and laterally from the operculum.
    s = side
    thick_fin(f"06 pectoral {s:+d}", [(s*.047,.180,.040), (s*.079,.127,.051),
        (s*.147,-.025,.009), (s*.164,-.173,-.010), (s*.121,-.065,-.040),
        (s*.061,.115,-.022)], .0035)
    thick_fin(f"07 pelvic {s:+d}", [(s*.024,.153,-.111),(s*.061,.082,-.130),
        (s*.090,.025,-.172),(s*.055,.070,-.147)], .0028)


def sphere(name, location, scale, mat, uv_offset=None):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=24, ring_count=12, location=location)
    obj = bpy.context.object
    obj.name = name
    obj.scale = scale
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    obj.data.materials.append(mat)
    for poly in obj.data.polygons:
        poly.use_smooth = True
    if uv_offset:
        for loop in obj.data.uv_layers.active.data:
            loop.uv = uv_offset
    return obj


for side in (-1, 1):
    s = side
    # A gold orbital rim and dark centered pupil; gill seam lies behind it.
    sphere(f"08 eye rim {s:+d}", (s*.047,.237,.054), (.004,.018,.018), detail, (.78,.5))
    sphere(f"09 eye pupil {s:+d}", (s*.051,.237,.054), (.003,.011,.011), detail, (.5,.5))
    # Operculum arc is a narrow solid tube; intentional separate mesh, same dark detail map.
    points = [(s*x,y,z) for x,y,z in [(.043,.218,.092),(.057,.188,.066),(.063,.159,.025),
             (.063,.147,-.025),(.055,.165,-.077),(.042,.204,-.099)]]
    curve = bpy.data.curves.new("gill curve", "CURVE")
    curve.dimensions = "3D"
    curve.bevel_depth = .0014
    curve.bevel_resolution = 2
    spline = curve.splines.new("POLY")
    spline.points.add(len(points)-1)
    for p, co in zip(spline.points, points):
        p.co = (*co, 1)
    obj = bpy.data.objects.new(f"10 gill seam {s:+d}", curve)
    bpy.context.collection.objects.link(obj)
    bpy.context.view_layer.objects.active = obj
    obj.select_set(True)
    bpy.ops.object.convert(target="MESH")
    obj.select_set(False)
    obj.data.materials.append(detail)
    uv = obj.data.uv_layers.active or obj.data.uv_layers.new()
    for loop in uv.data:
        loop.uv = (.01,.01)

# Small mouth opening at the blunt nose.
sphere("11 mouth", (0,.329,-.037), (.013,.003,.005), detail, (.5,.5))

# Save before rendering. Image sources remain relative and packed in the blend.
bpy.context.scene.render.engine = "BLENDER_EEVEE"
world = bpy.context.scene.world
world.color = (.18,.19,.21)
def area(name, location, energy, size):
    light = bpy.data.lights.new(name, "AREA")
    light.energy = energy
    light.shape = "DISK"
    light.size = size
    obj = bpy.data.objects.new(name, light)
    bpy.context.collection.objects.link(obj)
    obj.location = location
    obj.rotation_euler = (Vector((0,0,0)) - obj.location).to_track_quat("-Z","Y").to_euler()
area("key", (0.8,.4,.8), 240, 1.4)
area("fill", (-.6,-.4,.4), 130, 1.2)
area("rim", (0,-.7,.8), 200, 1.0)
camera = bpy.data.cameras.new("Camera")
cam = bpy.data.objects.new("Camera", camera)
bpy.context.collection.objects.link(cam)
bpy.context.scene.camera = cam
camera.type = "ORTHO"
camera.ortho_scale = .85
bpy.context.scene.render.resolution_x = 1000
bpy.context.scene.render.resolution_y = 850
bpy.context.scene.render.resolution_percentage = 100
bpy.context.scene.render.image_settings.file_format = "PNG"
bpy.context.scene.render.film_transparent = False
bpy.context.scene.world.color = (.06,.09,.12)
bpy.context.scene.view_settings.view_transform = "AgX"
blend = ROOT / "source" / "trevally.blend"
bpy.context.preferences.filepaths.save_version = 0
bpy.ops.wm.save_as_mainfile(filepath=str(blend))
for name, pos in (("side", (.85,0,.13)), ("three-quarter", (.64,.57,.20)), ("top", (.55,.25,.78))):
    cam.location = pos
    cam.rotation_euler = (Vector((0,0,0)) - cam.location).to_track_quat("-Z","Y").to_euler()
    bpy.context.scene.render.filepath = str(ROOT / "renders" / (name + ".png"))
    bpy.ops.render.render(write_still=True)
print("BUILT", blend, "meshes", len([o for o in bpy.context.scene.objects if o.type == "MESH"]))
