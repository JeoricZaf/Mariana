"""Original swimming-pose flying fish for Fifth Tide; run with Blender 5.2."""
import math
from pathlib import Path
import shutil

import bpy
import numpy as np
from mathutils import Vector

ROOT = Path(__file__).resolve().parents[1]
for folder in ("source", "textures", "staged", "renders", "logs"):
    (ROOT / folder).mkdir(parents=True, exist_ok=True)
bpy.ops.object.select_all(action="SELECT")
bpy.ops.object.delete(use_global=False)


def texture(name, size, kind):
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    u, v = xx / (size - 1), yy / (size - 1)
    if kind == "color":
        if name == "flying-fish-skin":
            top = np.maximum(np.cos(2 * np.pi * v), 0) ** 3
            belly = np.maximum(-np.cos(2 * np.pi * v), 0) ** 2
            stripe = np.exp(-((np.minimum(abs(v - .24), abs(v - .76))) / .025) ** 2)
            grain = .012 * np.sin(165 * u + 11 * np.sin(18 * v)) * np.sin(155 * v)
            rgb = np.stack((.63 - .49 * top + .24 * belly - .12 * stripe + grain,
                            .75 - .45 * top + .19 * belly - .09 * stripe + grain,
                            .79 - .36 * top + .13 * belly + .01 * stripe + grain), axis=-1)
        elif name == "flying-fish-fin":
            rib = np.exp(-(np.sin(11 * np.pi * v) / .16) ** 2)
            edge = np.minimum(v, 1 - v)
            glow = .12 * np.sin(np.pi * u)
            rgb = np.stack((.11 + .09 * rib + .06 * edge + glow,
                            .23 + .14 * rib + .08 * edge + glow,
                            .32 + .16 * rib + .09 * edge + glow), axis=-1)
        else:
            iris = (u > .5).astype(np.float32)
            rgb = np.stack((.035 + .48 * iris, .07 + .57 * iris, .105 + .57 * iris), axis=-1)
    elif kind == "surface":
        if name == "flying-fish-skin":
            rgb = np.stack((np.full_like(u, .37), np.full_like(u, .28), np.full_like(u, .97)), axis=-1)
        elif name == "flying-fish-fin":
            rgb = np.stack((np.full_like(u, .53), np.full_like(u, .14), np.full_like(u, .95)), axis=-1)
        else:
            rgb = np.stack((np.full_like(u, .21), np.full_like(u, .05), np.full_like(u, 1.)), axis=-1)
    else:
        if name == "flying-fish-fin":
            nx = .025 * np.sin(22 * np.pi * v)
            ny = np.zeros_like(u)
        else:
            nx = np.zeros_like(u)
            ny = np.zeros_like(u)
        rgb = np.stack((.5 + nx, .5 + ny, np.full_like(u, 1.)), axis=-1)
    rgba = np.concatenate((np.clip(rgb, 0, 1), np.ones((size, size, 1), np.float32)), axis=-1)
    path = ROOT / "textures" / f"{name}-{kind}.png"
    image = bpy.data.images.new(path.stem, width=size, height=size, alpha=True)
    image.pixels.foreach_set(rgba.ravel())
    image.filepath_raw = str(path)
    image.file_format = "PNG"
    image.save()
    image.pack()
    shutil.copyfile(path, ROOT / "staged" / path.name)
    return image


materials = {}
for name, size in (("flying-fish-skin", 768), ("flying-fish-fin", 512), ("flying-fish-detail", 128)):
    maps = {kind: texture(name, size if kind == "color" else min(size, 512), kind)
            for kind in ("color", "surface", "normal")}
    mat = bpy.data.materials.new("real-" + name)
    mat.use_nodes = True
    mat.use_backface_culling = False
    nodes = mat.node_tree.nodes
    nodes.clear()
    out = nodes.new("ShaderNodeOutputMaterial")
    bsdf = nodes.new("ShaderNodeBsdfPrincipled")
    mat.node_tree.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    imgs = {}
    for kind, im in maps.items():
        node = nodes.new("ShaderNodeTexImage")
        node.image = im
        if kind != "color":
            im.colorspace_settings.name = "Non-Color"
        imgs[kind] = node
    mat.node_tree.links.new(imgs["color"].outputs["Color"], bsdf.inputs["Base Color"])
    split = nodes.new("ShaderNodeSeparateColor")
    mat.node_tree.links.new(imgs["surface"].outputs["Color"], split.inputs["Color"])
    mat.node_tree.links.new(split.outputs["Red"], bsdf.inputs["Roughness"])
    mat.node_tree.links.new(split.outputs["Green"], bsdf.inputs["Metallic"])
    normal = nodes.new("ShaderNodeNormalMap")
    normal.inputs["Strength"].default_value = .45
    mat.node_tree.links.new(imgs["normal"].outputs["Color"], normal.inputs["Color"])
    mat.node_tree.links.new(normal.outputs["Normal"], bsdf.inputs["Normal"])
    materials[name] = mat


def mesh_object(name, verts, faces, uvs, material):
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(verts, [], faces)
    mesh.update()
    layer = mesh.uv_layers.new(name="UVMap")
    for poly, face_uv in zip(mesh.polygons, uvs):
        for li, uv in zip(poly.loop_indices, face_uv):
            layer.data[li].uv = uv
        poly.use_smooth = True
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.collection.objects.link(obj)
    mesh.materials.append(materials[material])
    return obj


def body():
    # The nose sits at +Y; Blender Z becomes runtime up.
    stations = [(.220, .0018, .003), (.210, .009, .011), (.190, .015, .016),
                (.168, .019, .020), (.142, .024, .025), (.113, .029, .029),
                (.080, .032, .031), (.046, .033, .032), (.010, .033, .032),
                (-.030, .030, .029), (-.069, .026, .025), (-.110, .020, .020),
                (-.148, .013, .014), (-.177, .007, .009), (-.204, .004, .005)]
    verts, faces, uvs = [], [], []
    sides = 20
    for y, rx, rz in stations:
        for k in range(sides + 1):
            theta = 2 * math.pi * k / sides
            verts.append((rx * math.sin(theta), y, rz * math.cos(theta)))
    for j in range(len(stations) - 1):
        for k in range(sides):
            a, b = j * (sides + 1) + k, (j + 1) * (sides + 1) + k
            faces.append((a, b, b + 1, a + 1))
            uv0, uv1 = j / (len(stations) - 1), (j + 1) / (len(stations) - 1)
            v0, v1 = k / sides, (k + 1) / sides
            uvs.append(((uv0, v0), (uv1, v0), (uv1, v1), (uv0, v1)))
    faces.extend((tuple(reversed(tuple(range(sides)))), tuple((len(stations) - 1) * (sides + 1) + k for k in range(sides))))
    uvs.extend((tuple((0, k / sides) for k in range(sides)),
                tuple((1, k / sides) for k in range(sides))))
    mesh_object("Slender silver blue body", verts, faces, uvs, "flying-fish-skin")


def thick_polygon(name, points, thickness=.003):
    # One solid prism gives the thin fins explicit front, back and edge faces.
    n = len(points)
    verts = [(thickness / 2, y, z) for y, z in points] + [(-thickness / 2, y, z) for y, z in points]
    faces = [tuple(range(n)), tuple(reversed(tuple(range(n, 2 * n))))]
    faces += [(i, (i + 1) % n, (i + 1) % n + n, i + n) for i in range(n)]
    ys = [p[0] for p in points]
    zs = [p[1] for p in points]
    def uv(i):
        return ((ys[i % n] - min(ys)) / max(max(ys) - min(ys), 1e-5),
                (zs[i % n] - min(zs)) / max(max(zs) - min(zs), 1e-5))
    return mesh_object(name, verts, faces, [tuple(uv(i) for i in face) for face in faces], "flying-fish-fin")


def pectoral(side):
    # Long fan is held rearward beside the body, as during swimming.
    verts, faces, uvs = [], [], []
    segments = 24
    for i in range(segments + 1):
        t = i / segments
        center = Vector((side * (.025 + .057 * t ** 1.25), .105 - .270 * t, .006 + .009 * math.sin(math.pi * t)))
        tangent = Vector((side * (.057 * 1.25 * max(t, .01) ** .25), -.270, 0)).normalized()
        cross = Vector((-tangent.y, tangent.x, 0))
        width = (.004 + .030 * math.sin(math.pi * t) ** .7) * (1 - .60 * t)
        for layer in (1, -1):
            for j in range(7):
                q = j / 6
                rib = .0009 * math.cos(q * 10 * math.pi) * math.sin(math.pi * t)
                p = center + cross * ((q - .5) * width) + Vector((0, 0, layer * (.0013 + rib)))
                verts.append(tuple(p))
    row = 14
    for i in range(segments):
        for layer in range(2):
            for j in range(6):
                a = i * row + layer * 7 + j
                b = a + row
                face = (a, b, b + 1, a + 1) if layer == 0 else (a + 1, b + 1, b, a)
                faces.append(face)
                uvs.append(tuple((index // row / segments, (index % 7) / 6) for index in face))
    for i in range(segments):
        for j in (0, 6):
            a = i * row + j
            b = a + row
            face = (a, a + 7, b + 7, b) if j == 0 else (a + 7, a, b, b + 7)
            faces.append(face)
            uvs.append(tuple((index // row / segments, (index % 7) / 6) for index in face))
    for i in (0, segments):
        start = i * row
        face = (start, start + 6, start + 13, start + 7)
        faces.append(face)
        uvs.append(tuple((i / segments, (index % 7) / 6) for index in face))
    mesh_object("Folded pectoral " + ("left" if side < 0 else "right"), verts, faces, uvs, "flying-fish-fin")


def eye_disc(name, side, y, z, radius, x, pale=False):
    verts = [(side * x, y, z)]
    for k in range(17):
        a = 2 * math.pi * k / 16
        verts.append((side * x, y + radius * math.cos(a), z + radius * math.sin(a)))
    faces, uvs = [], []
    for k in range(16):
        faces.append((0, k + 1, k + 2))
        u = .75 if pale else .25
        uvs.append(((u, .5), (u, .5), (u, .5)))
    mesh_object(name, verts, faces, uvs, "flying-fish-detail")


def tube(name, points, radius, pale=False):
    verts, faces, uvs = [], [], []
    sides = 6
    for i, p in enumerate(points):
        forward = Vector(points[min(i + 1, len(points) - 1)]) - Vector(points[max(i - 1, 0)])
        forward.normalize()
        cross = forward.cross(Vector((1, 0, 0))).normalized()
        other = forward.cross(cross).normalized()
        for k in range(sides):
            a = 2 * math.pi * k / sides
            verts.append(tuple(Vector(p) + radius * (cross * math.cos(a) + other * math.sin(a))))
    for i in range(len(points) - 1):
        for k in range(sides):
            a = i * sides + k
            b = (i + 1) * sides + k
            face = (a, b, (i + 1) * sides + (k + 1) % sides, i * sides + (k + 1) % sides)
            faces.append(face)
            uvs.append(((.75 if pale else .25, .5),) * 4)
    mesh_object(name, verts, faces, uvs, "flying-fish-detail")


body()
thick_polygon("Forked caudal web", [(-.196, 0), (-.220, .022), (-.220, -.029)], .006)
thick_polygon("Upper caudal lobe", [(-.199, .003), (-.216, .016), (-.240, .072), (-.229, .078), (-.208, .055)], .003)
thick_polygon("Long lower caudal lobe", [(-.199, -.004), (-.216, -.017), (-.250, -.084), (-.238, -.088), (-.208, -.060)], .003)
thick_polygon("Low dorsal fin", [(-.013, .030), (-.070, .041), (-.104, .059), (-.119, .054), (-.119, .022)], .0028)
thick_polygon("Anal fin", [(-.126, -.018), (-.164, -.027), (-.184, -.046), (-.187, -.040), (-.176, -.010)], .0025)
for side in (-1, 1):
    pectoral(side)
    # Small pelvic pair, pointed aft; the pectorals own the silhouette.
    obj = thick_polygon("Pelvic fin " + str(side), [(-.077, -.019), (-.115, -.024), (-.140, -.043), (-.123, -.021)], .002)
    obj.location.x = side * .015
    eye_disc("Iris rim " + str(side), side, .172, .009, .0075, .0175, True)
    eye_disc("Black pupil " + str(side), side, .172, .009, .0055, .0185)
    eye_disc("Eye glint " + str(side), side, .174, .011, .0012, .0192, True)
    tube("Operculum curve " + str(side), [(side * .022, .146, .017), (side * .026, .135, .011),
         (side * .028, .123, .002), (side * .028, .116, -.010), (side * .025, .121, -.018)], .0009)
    tube("Mouth seam " + str(side), [(side * .003, .219, -.002), (side * .008, .216, -.003),
         (side * .012, .209, -.004)], .0007)

# Camera and lights live in the editable file; mesh exporter ignores them.
world = bpy.context.scene.world
world.color = (.35, .42, .48)
world.use_nodes = True
world.node_tree.nodes["Background"].inputs["Color"].default_value = (.23, .32, .42, 1)
world.node_tree.nodes["Background"].inputs["Strength"].default_value = .45


def area(name, pos, power, size):
    data = bpy.data.lights.new(name, "AREA")
    data.energy = power
    data.shape = "DISK"
    data.size = size
    obj = bpy.data.objects.new(name, data)
    bpy.context.collection.objects.link(obj)
    obj.location = pos
    obj.rotation_euler = (Vector((0, 0, 0)) - obj.location).to_track_quat("-Z", "Y").to_euler()


area("Broad upper softbox", (0, .1, .75), 14, 1.2)
area("Side highlight", (.65, -.1, .2), 9, .8)
area("Soft fill", (-.5, .25, .2), 7, .8)
camera_data = bpy.data.cameras.new("Orthographic review camera")
camera = bpy.data.objects.new("Orthographic review camera", camera_data)
bpy.context.collection.objects.link(camera)
bpy.context.scene.camera = camera
camera_data.type = "ORTHO"
camera_data.ortho_scale = .82
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.samples = 32
scene.render.resolution_x = 1000
scene.render.resolution_y = 700
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = "PNG"
scene.render.film_transparent = False

blend = ROOT / "source" / "flying-fish.blend"
bpy.context.preferences.filepaths.save_version = 0
bpy.ops.wm.save_as_mainfile(filepath=str(blend))
for label, position in (("side", (.75, 0, .16)), ("top", (0, 0, .8)),
                        ("three-quarter", (.54, .38, .33))):
    camera.location = position
    camera.rotation_euler = (Vector((0, -.012, 0)) - camera.location).to_track_quat("-Z", "Y").to_euler()
    scene.render.filepath = str(ROOT / "renders" / f"flying-fish-{label}.png")
    bpy.ops.render.render(write_still=True)
print("BUILT", blend, flush=True)
