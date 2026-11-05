"""Author and render an original 0.56 m Indian mackerel (Alumahan)."""
from pathlib import Path
import math
import bpy
from mathutils import Vector

ROOT = Path(__file__).resolve().parents[1]
TEX = ROOT / "textures"
bpy.ops.object.select_all(action="SELECT")
bpy.ops.object.delete(use_global=False)


def material(name, rough=.36, metal=.10):
    mat = bpy.data.materials.new("real-mackerel-" + name)
    mat.use_nodes = True
    mat.diffuse_color = (.38, .56, .58, 1)
    mat.use_backface_culling = False
    nodes = mat.node_tree.nodes
    bsdf = nodes.get("Principled BSDF")
    for suffix in ("color", "surface", "normal"):
        img = bpy.data.images.load(str(TEX / f"mackerel-{name}-{suffix}.png"))
        if suffix != "color":
            img.colorspace_settings.name = "Non-Color"
        img.pack()
        img.filepath = f"//../textures/mackerel-{name}-{suffix}.png"
        node = nodes.new("ShaderNodeTexImage")
        node.label = suffix
        node.image = img
        if suffix == "color":
            mat.node_tree.links.new(node.outputs["Color"], bsdf.inputs["Base Color"])
        elif suffix == "surface":
            split = nodes.new("ShaderNodeSeparateColor")
            mat.node_tree.links.new(node.outputs["Color"], split.inputs["Color"])
            mat.node_tree.links.new(split.outputs["Red"], bsdf.inputs["Roughness"])
            mat.node_tree.links.new(split.outputs["Green"], bsdf.inputs["Metallic"])
        else:
            normal = nodes.new("ShaderNodeNormalMap")
            mat.node_tree.links.new(node.outputs["Color"], normal.inputs["Color"])
            mat.node_tree.links.new(normal.outputs["Normal"], bsdf.inputs["Normal"])
    return mat


skin = material("skin", .31, .13)
fin_mat = material("fin", .45, .06)
detail_mat = material("detail", .40, .03)


def mesh_object(name, verts, faces, uvs, mat, smooth=True):
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(verts, [], faces)
    mesh.update()
    layer = mesh.uv_layers.new(name="UVMap")
    for face in mesh.polygons:
        face.material_index = 0
        face.use_smooth = smooth
        for loop_id in face.loop_indices:
            layer.data[loop_id].uv = uvs[mesh.loops[loop_id].vertex_index]
    mesh.materials.append(mat)
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.collection.objects.link(obj)
    return obj


# Rounded, moderate depth: fuller than an Atlantic mackerel, with a narrow tail wrist.
profile = [(-.237, .007, .009), (-.218, .014, .017), (-.185, .026, .035),
           (-.130, .040, .055), (-.065, .050, .069), (.005, .055, .073),
           (.075, .054, .069), (.135, .045, .057), (.195, .032, .042),
           (.242, .016, .023), (.273, .004, .006), (.279, 0, 0)]


def profile_at(y):
    for a, b in zip(profile, profile[1:]):
        if a[0] <= y <= b[0]:
            t = (y - a[0]) / (b[0] - a[0])
            t = t * t * (3 - 2 * t)
            return (a[1] * (1 - t) + b[1] * t,
                    a[2] * (1 - t) + b[2] * t)
    return profile[0][1:] if y < profile[0][0] else profile[-1][1:]


rings, sides = 49, 32
verts, faces, uvs = [], [], []
for i in range(rings):
    y = -.237 + (.279 + .237) * i / (rings - 1)
    width, height = profile_at(y)
    for j in range(sides + 1):
        theta = 2 * math.pi * j / sides
        verts.append((width * math.sin(theta), y, height * math.cos(theta)))
        uvs.append(((y + .24) / .52, j / sides))
for i in range(rings - 1):
    for j in range(sides):
        a = i * (sides + 1) + j
        b = a + sides + 1
        faces.append((a, a + 1, b + 1, b))
faces.append(tuple(reversed(tuple(range(sides)))))
mesh_object("Alumahan rounded body", verts, faces, uvs, skin)


def fin(name, points, thickness=.0022):
    points = [Vector(p) for p in points]
    normal = (points[1] - points[0]).cross(points[2] - points[0]).normalized()
    n = len(points)
    vertices = [tuple(p + normal * thickness / 2) for p in points]
    vertices += [tuple(p - normal * thickness / 2) for p in points]
    polygons = [tuple(range(n)), tuple(range(2 * n - 1, n - 1, -1))]
    polygons += [(i, (i + 1) % n, (i + 1) % n + n, i + n) for i in range(n)]
    ymin, ymax = min(p.y for p in points), max(p.y for p in points)
    zmin, zmax = min(p.z for p in points), max(p.z for p in points)
    xmin, xmax = min(p.x for p in points), max(p.x for p in points)
    uv = []
    for p in points:
        u = (p.y - ymin) / max(.001, ymax - ymin)
        v = (p.z - zmin) / max(.001, zmax - zmin) if zmax - zmin > .004 else (p.x - xmin) / max(.001, xmax - xmin)
        uv.append((u, v))
    return mesh_object(name, vertices, polygons, uv + uv, fin_mat, smooth=False)


fin("First dorsal sail", [(0,.074,.061),(0,.029,.125),(0,-.014,.112),(0,-.077,.067)], .0030)
fin("Second dorsal", [(0,-.116,.055),(0,-.151,.083),(0,-.174,.043)], .0025)
fin("Anal fin", [(0,-.101,-.061),(0,-.153,-.093),(0,-.171,-.043)], .0025)
fin("Pelvic left", [(-.020,.065,-.057),(-.035,.022,-.083),(-.039,-.029,-.060)], .0022)
fin("Pelvic right", [(.020,.065,-.057),(.035,.022,-.083),(.039,-.029,-.060)], .0022)
fin("Left swept pectoral", [(-.042,.121,.008),(-.062,.072,.005),(-.076,-.064,-.018),(-.050,.004,-.019)], .0025)
fin("Right swept pectoral", [(.042,.121,.008),(.062,.072,.005),(.076,-.064,-.018),(.050,.004,-.019)], .0025)
fin("Caudal upper lobe", [(0,-.224,.010),(0,-.250,.018),(0,-.281,.079),(0,-.267,.047),(0,-.244,.009)], .0032)
fin("Caudal lower lobe", [(0,-.224,-.010),(0,-.250,-.018),(0,-.281,-.079),(0,-.267,-.047),(0,-.244,-.009)], .0032)
for i, y in enumerate((-.173, -.192, -.209)):
    top = profile_at(y)[1]
    fin(f"Dorsal finlet {i+1}", [(0,y+.010,top-.003),(0,y-.005,top+.012),(0,y-.014,top-.002)], .0020)
    fin(f"Anal finlet {i+1}", [(0,y+.010,-top+.003),(0,y-.005,-top-.012),(0,y-.014,-top+.002)], .0020)


def solid_uv(obj, u):
    layer = obj.data.uv_layers.active
    if not layer:
        layer = obj.data.uv_layers.new()
    for loop in layer.data:
        loop.uv = (u, .5)
    obj.data.materials.clear()
    obj.data.materials.append(detail_mat)


def bead(name, pos, radius, color_u):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=16, ring_count=8, radius=1, location=pos)
    obj = bpy.context.object
    obj.name = name
    obj.scale = radius
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    for f in obj.data.polygons:
        f.use_smooth = True
    solid_uv(obj, color_u)
    return obj


def tube(name, points, radius, color_u):
    curve = bpy.data.curves.new(name, "CURVE")
    curve.dimensions = "3D"
    curve.resolution_u = 16
    curve.bevel_depth = radius
    curve.bevel_resolution = 2
    spline = curve.splines.new("POLY")
    spline.points.add(len(points) - 1)
    for p, xyz in zip(spline.points, points):
        p.co = (*xyz, 1)
    obj = bpy.data.objects.new(name, curve)
    bpy.context.collection.objects.link(obj)
    bpy.ops.object.select_all(action="DESELECT")
    obj.select_set(True)
    bpy.context.view_layer.objects.active = obj
    bpy.ops.object.convert(target="MESH")
    obj = bpy.context.object
    solid_uv(obj, color_u)
    return obj


for side in (-1, 1):
    bead(f"{'Left' if side<0 else 'Right'} iris", (side*.0355,.195,.027), (.011,.0065,.011), .50)
    bead(f"{'Left' if side<0 else 'Right'} pupil", (side*.0410,.195,.027), (.0064,.0045,.0064), .16)
    gill = []
    for k in range(17):
        t = k / 16
        z = .046 - .099 * t
        y = .137 - .019 * math.sin(math.pi*t) + .018*t
        width, height = profile_at(y)
        x = side * (width * math.sqrt(max(0, 1 - (z / height)**2)) + .001)
        gill.append((x, y, z))
    tube(f"{'Left' if side<0 else 'Right'} operculum", gill, .00125, .83)
    # Recessed mouth seam follows the narrowing rostrum on each side.
    tube(f"{'Left' if side<0 else 'Right'} mouth corner",
         [(side*.002,.277,-.002),(side*.009,.265,-.006),(side*.017,.246,-.007)], .0012, .16)

# Render staging: cameras/lights export no mesh geometry.
world = bpy.context.scene.world or bpy.data.worlds.new("Studio sea light")
bpy.context.scene.world = world
world.use_nodes = True
world.node_tree.nodes["Background"].inputs["Color"].default_value = (.11,.17,.20,1)
world.node_tree.nodes["Background"].inputs["Strength"].default_value = .65


def light(name, loc, power, size, color):
    data = bpy.data.lights.new(name, "AREA")
    data.energy, data.shape, data.size, data.color = power, "DISK", size, color
    obj = bpy.data.objects.new(name, data)
    bpy.context.collection.objects.link(obj)
    obj.location = loc
    obj.rotation_euler = (Vector((0,0,0))-obj.location).to_track_quat("-Z","Y").to_euler()


light("Long softbox", (.40,.24,.44), 24, .50, (0.75,.89,1.0))
light("Pearl fill", (.20,-.30,-.12), 16, .42, (1.0,.92,.79))
light("Back rim", (-.25,-.11,.26), 18, .36, (.56,.83,1.0))
camera_data = bpy.data.cameras.new("Inspection camera")
camera = bpy.data.objects.new("Inspection camera", camera_data)
bpy.context.collection.objects.link(camera)
bpy.context.scene.camera = camera
camera_data.type = "ORTHO"
camera_data.ortho_scale = .75
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.samples = 24
scene.render.resolution_x = 1100
scene.render.resolution_y = 700
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = "PNG"
scene.render.film_transparent = False
scene.view_settings.view_transform = "AgX"
scene.view_settings.exposure = -1.0


def render(name, position):
    camera.location = position
    camera.rotation_euler = (-camera.location).to_track_quat("-Z","Y").to_euler()
    scene.render.filepath = str(ROOT / "renders" / name)
    bpy.ops.render.render(write_still=True)


blend_path = ROOT / "source" / "mackerel.blend"
blend_path.parent.mkdir(exist_ok=True)
bpy.ops.wm.save_as_mainfile(filepath=str(blend_path))
render("mackerel-side.png", Vector((.83, .015, .12)))
render("mackerel-three-quarter.png", Vector((.64, .52, .20)))
print("SAVED", blend_path)
