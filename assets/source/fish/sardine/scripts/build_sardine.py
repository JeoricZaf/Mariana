"""Build the original, metre-scale tamban asset and two review renders.

Run with Blender 5.2 from the repository root. No external assets are used.
"""
from pathlib import Path
import math
import bpy
import numpy as np
from mathutils import Vector

ROOT = Path(__file__).resolve().parents[1]
TEX = ROOT / "textures"
STAGED = ROOT / "staged"
SOURCE = ROOT / "source"
RENDERS = ROOT / "renders"
for folder in (TEX, STAGED, SOURCE, RENDERS):
    folder.mkdir(parents=True, exist_ok=True)

bpy.ops.object.select_all(action="SELECT")
bpy.ops.object.delete(use_global=False)


def png(name, kind, size):
    w, h = size
    yy, xx = np.mgrid[0:h, 0:w]
    u = xx / (w - 1)
    v = yy / (h - 1)
    rng = np.random.default_rng(27)
    noise = rng.normal(0, 1, (h, w))
    if name == "sardine-skin":
        top = np.sin(u * 2 * math.pi)
        back = np.clip((top - .07) / .33, 0, 1)[..., None]
        lower = np.clip((-top - .12) / .55, 0, 1)[..., None]
        silver = np.stack((.67 + .11 * top, .78 + .08 * top, .80 + .06 * top), axis=-1)
        blue = np.array([.035, .17, .26])
        belly = np.array([.83, .86, .80])
        stripe = np.exp(-((top - .20) / .12) ** 2)[..., None]
        scale = np.sin(2 * math.pi * (v * 41 + .5 * (xx // 14) % 2)) * np.sin(2 * math.pi * u * 64)
        if kind == "color":
            rgb = silver * (1 - back) + blue * back
            rgb = rgb * (1 - lower * .65) + belly * lower * .65
            rgb += stripe * np.array([-.03, .025, .035])
            rgb += (scale * .024 + noise * .012)[..., None]
            # A narrow dark gill margin painted onto both flanks.
            gill = np.exp(-((v - (.73 - .055 * top)) / .006) ** 2) * np.exp(-((top - .02) / .55) ** 4)
            rgb -= gill[..., None] * .10
        elif kind == "surface":
            rgb = np.stack((.35 - back[..., 0] * .08 + scale * .015,
                            .20 + back[..., 0] * .02 + scale * 0,
                            .96 + scale * .018), axis=-1)
        else:
            rgb = np.stack((.5 + .012 * np.sin(2 * math.pi * u * 64) * np.cos(v * 260),
                            .5 + .012 * np.cos(v * 260), np.full((h, w), 1.0)), axis=-1)
    elif name == "sardine-fin":
        rays = np.sin((u * 16 + v * 2) * math.pi) ** 12
        if kind == "color":
            rgb = np.stack((.38 + .17 * v - .10 * rays,
                            .46 + .16 * v - .11 * rays,
                            .48 + .16 * v - .09 * rays), axis=-1)
            rgb *= (1 - .10 * np.sin(v * math.pi))[..., None]
        elif kind == "surface":
            rgb = np.stack((.53 - rays * .06, np.full((h, w), .07), np.full((h, w), .94)), axis=-1)
        else:
            rgb = np.stack((.5 + .008 * np.sin(u * 16 * math.pi),
                            np.full((h, w), .5), np.full((h, w), 1.0)), axis=-1)
    else:
        swatch = np.stack((np.full((h, w), .85), np.full((h, w), .88), np.full((h, w), .80)), axis=-1)
        swatch[u >= .25] = [.30, .35, .34]
        swatch[u >= .50] = [.47, .33, .12]
        swatch[u >= .75] = [.012, .022, .027]
        if kind == "color":
            rgb = swatch
        elif kind == "surface":
            rgb = np.stack((np.full((h, w), .38), np.full((h, w), .12), np.full((h, w), .96)), axis=-1)
        else:
            rgb = np.stack((np.full((h, w), .5), np.full((h, w), .5), np.full((h, w), 1.0)), axis=-1)
    rgba = np.concatenate((np.clip(rgb, 0, 1), np.ones((h, w, 1))), axis=-1).astype(np.float32)
    image = bpy.data.images.new(f"{name}-{kind}", width=w, height=h, alpha=True, float_buffer=False)
    if kind != "color":
        image.colorspace_settings.name = "Non-Color"
    image.use_fake_user = True
    image.pixels.foreach_set(rgba.ravel())
    image.filepath_raw = str(TEX / f"{name}-{kind}.png")
    image.file_format = "PNG"
    image.save()
    image.pack()
    (STAGED / f"{name}-{kind}.png").write_bytes((TEX / f"{name}-{kind}.png").read_bytes())
    return image


def material(name, color_size, other_size):
    images = {kind: png(name, kind, color_size if kind == "color" else other_size)
              for kind in ("color", "surface", "normal")}
    mat = bpy.data.materials.new("real-" + name)
    mat.use_nodes = True
    nodes = mat.node_tree.nodes
    bsdf = nodes.get("Principled BSDF")
    tex = nodes.new("ShaderNodeTexImage")
    tex.image = images["color"]
    mat.node_tree.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    bsdf.inputs["Roughness"].default_value = .37 if name == "sardine-skin" else .55
    return mat


skin = material("sardine-skin", (1024, 512), (512, 256))
fin = material("sardine-fin", (512, 512), (256, 256))
detail = material("sardine-detail", (256, 64), (256, 64))


def mesh_object(name, vertices, faces, uvs, mat, smooth=True):
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(vertices, [], faces)
    mesh.update()
    mesh.materials.append(mat)
    uv = mesh.uv_layers.new(name="UVMap")
    for poly, coords in zip(mesh.polygons, uvs):
        for loop_index, point in zip(poly.loop_indices, coords):
            uv.data[loop_index].uv = point
        poly.use_smooth = smooth
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.collection.objects.link(obj)
    return obj


# Rings run from peduncle to snout; +Y is forward and +Z is dorsal in Blender.
rings = [(-.145, .0045, .0065, 0), (-.132, .008, .010, 0),
         (-.105, .013, .018, 0), (-.075, .019, .025, 0),
         (-.040, .023, .031, 0), (-.005, .025, .034, 0),
         (.030, .024, .033, 0), (.065, .022, .030, 0),
         (.100, .019, .026, .001), (.130, .016, .021, .001),
         (.155, .011, .015, .001), (.175, .006, .008, 0),
         (.188, .0008, .0018, -.001)]
SEG = 32
verts = [(width * math.cos(2 * math.pi * j / SEG), y,
          center + height * math.sin(2 * math.pi * j / SEG))
         for y, width, height, center in rings for j in range(SEG)]
faces, uvfaces = [], []
for i in range(len(rings) - 1):
    for j in range(SEG):
        a, b = i * SEG + j, i * SEG + (j + 1) % SEG
        c, d = (i + 1) * SEG + j, (i + 1) * SEG + (j + 1) % SEG
        faces.append((a, c, d, b))
        uvfaces.append(((j / SEG, (rings[i][0] + .19) / .38),
                        (j / SEG, (rings[i+1][0] + .19) / .38),
                        ((j+1) / SEG, (rings[i+1][0] + .19) / .38),
                        ((j+1) / SEG, (rings[i][0] + .19) / .38)))
faces.extend((tuple(reversed(tuple(range(SEG)))),
              tuple((len(rings)-1)*SEG+j for j in range(SEG))))
uvfaces.extend((tuple((j/SEG, .119) for j in range(SEG)),
                tuple((j/SEG, .995) for j in range(SEG))))
mesh_object("Tamban fusiform body", verts, faces, uvfaces, skin)


def fin_prism(name, outline, thickness, uv_axis="yz"):
    """Opaque two-sided convex fin membrane with edge thickness."""
    n = len(outline)
    normal = Vector((0, 0, 1)) if uv_axis == "xy" else Vector((1, 0, 0))
    vertices = [tuple(Vector(p) + normal * thickness / 2) for p in outline]
    vertices += [tuple(Vector(p) - normal * thickness / 2) for p in outline]
    coords = [(p[1], p[0] if uv_axis == "xy" else p[2]) for p in outline]
    min_a, max_a = min(p[0] for p in coords), max(p[0] for p in coords)
    min_b, max_b = min(p[1] for p in coords), max(p[1] for p in coords)
    tex = [(.08 + .84*(a-min_a)/(max_a-min_a), .08 + .84*(b-min_b)/(max_b-min_b)) for a,b in coords]
    faces, uvs = [], []
    for j in range(1, n-1):
        faces.extend(((0,j,j+1), (n,n+j+1,n+j)))
        uvs.extend(((tex[0],tex[j],tex[j+1]), (tex[0],tex[j+1],tex[j])))
    for j in range(n):
        k = (j+1)%n
        faces.append((j,k,n+k,n+j))
        uvs.append((tex[j],tex[k],tex[k],tex[j]))
    return mesh_object(name, vertices, faces, uvs, fin, smooth=False)


# Slightly swept fork: separate upper and lower lobes leave a clear notch.
fin_prism("Caudal upper lobe", [(0,-.140,.002),(0,-.166,.012),(0,-.190,.036),
                                (0,-.179,.014),(0,-.163,0)], .0018)
fin_prism("Caudal lower lobe", [(0,-.140,-.002),(0,-.166,-.012),(0,-.190,-.034),
                                (0,-.179,-.013),(0,-.163,0)], .0018)
fin_prism("Dorsal fin", [(0,-.080,.027),(0,.005,.034),
                         (0,-.022,.057),(0,-.050,.044)], .0015)
fin_prism("Anal fin", [(0,-.090,-.020),(0,-.071,-.027),(0,-.050,-.031),
                       (0,-.070,-.043),(0,-.087,-.039),(0,-.111,-.015)], .0013)
for side in (-1, 1):
    fin_prism(f"Pectoral {'left' if side < 0 else 'right'}",
              [(side*.018,.078,.003),(side*.022,.069,.008),
               (side*.040,.014,-.006),(side*.034,.020,-.012),
               (side*.019,.070,-.005)], .0011, "xy")
    fin_prism(f"Pelvic {'left' if side < 0 else 'right'}",
              [(side*.014,-.032,-.028),(side*.021,-.052,-.029),
               (side*.027,-.076,-.039),(side*.012,-.054,-.031)], .0011, "xy")


def ball(name, location, radius, swatch, scale=(1,1,1)):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=16, ring_count=8, radius=radius, location=location)
    obj = bpy.context.object
    obj.name = name
    obj.scale = scale
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    obj.data.materials.append(detail)
    for polygon in obj.data.polygons:
        polygon.use_smooth = True
    for uv in obj.data.uv_layers.active.data:
        uv.uv = (swatch, .5)
    return obj


def tube(name, points, radius, swatch):
    sides, vertices, faces, uvs = 6, [], [], []
    for i, p in enumerate(points):
        direction = Vector(points[min(i+1,len(points)-1)]) - Vector(points[max(i-1,0)])
        direction.normalize()
        tangent = direction.cross(Vector((0,0,1)))
        if tangent.length < .01:
            tangent = direction.cross(Vector((0,1,0)))
        tangent.normalize()
        bitangent = direction.cross(tangent).normalized()
        for j in range(sides):
            q = Vector(p) + radius*(tangent*math.cos(2*math.pi*j/sides)+bitangent*math.sin(2*math.pi*j/sides))
            vertices.append(tuple(q))
    for i in range(len(points)-1):
        for j in range(sides):
            a = i*sides+j; b = i*sides+(j+1)%sides
            faces.append((a,b,b+sides,a+sides))
            uvs.append(((swatch,.5),)*4)
    return mesh_object(name, vertices, faces, uvs, detail)


for side in (-1, 1):
    label = "left" if side < 0 else "right"
    # Eye sits just behind the short pointed snout, with a bronze iris.
    ball(label+" orbit", (side*.0153,.139,.009), .0056, .875, (.45,1,1))
    ball(label+" iris", (side*.0176,.139,.009), .0040, .625, (.35,1,1))
    ball(label+" pupil", (side*.0187,.140,.009), .0025, .875, (.35,1,1))
    ball(label+" catchlight", (side*.0195,.141,.010), .0007, .125, (.3,1,1))
    gill = [(side*x,y,z) for x,y,z in
            ((.0138,.109,.021),(.0185,.096,.015),(.0217,.084,.006),
             (.0215,.075,-.006),(.017,.073,-.018),(.012,.078,-.024))]
    tube(label+" operculum margin", gill, .00045, .875)
    tube(label+" jaw crease", [(side*.003,.187,-.002),(side*.006,.181,-.004),
                               (side*.010,.171,-.005)], .0007, .875)
# Save authoring source with packed images and relative external paths.
for image in bpy.data.images:
    if image.source == "FILE":
        image.filepath = "//../textures/" + Path(image.filepath).name
bpy.ops.wm.save_as_mainfile(filepath=str(SOURCE / "sardine.blend"))

# Temporary render-only setup, excluded from the saved fish source.
world = bpy.context.scene.world
world.color = (.22,.22,.22)
world.use_nodes = True
world.node_tree.nodes["Background"].inputs["Color"].default_value = (.20,.27,.32,1)
world.node_tree.nodes["Background"].inputs["Strength"].default_value = .6
for name, loc, power, size in (("softbox",(.2,.4,.55),48,.42),
                               ("rim",(-.2,-.4,.3),32,.3)):
    bpy.ops.object.light_add(type="AREA", location=loc)
    light = bpy.context.object
    light.name = name
    light.data.energy = power
    light.data.shape = "DISK"
    light.data.size = size
    direction = Vector((0,0,0)) - light.location
    light.rotation_euler = direction.to_track_quat('-Z','Y').to_euler()
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.samples = 32
scene.render.resolution_x = 1100
scene.render.resolution_y = 760
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = "PNG"
scene.view_settings.view_transform = "AgX"
for title, pos in (("side",(.66,.08,.13)), ("three-quarter",(.43,.48,.20))):
    bpy.ops.object.camera_add(location=pos)
    cam = bpy.context.object
    cam.name = "review camera"
    target = Vector((0,0,0))
    cam.rotation_euler = (target - cam.location).to_track_quat('-Z','Y').to_euler()
    cam.data.type = "ORTHO"
    cam.data.ortho_scale = .48
    scene.camera = cam
    scene.render.filepath = str(RENDERS / f"sardine-{title}.png")
    bpy.ops.render.render(write_still=True)
    bpy.data.objects.remove(cam, do_unlink=True)
print("BUILT", SOURCE / "sardine.blend", flush=True)
