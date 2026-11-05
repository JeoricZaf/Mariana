"""Build an original, editable galunggong mesh in Blender metres."""
import bpy
import math
from pathlib import Path
from mathutils import Vector
from mathutils.geometry import tessellate_polygon

ROOT = Path(__file__).resolve().parents[1]
bpy.ops.object.select_all(action="SELECT")
bpy.ops.object.delete(use_global=False)


def material(name, roughness, metallic):
    mat = bpy.data.materials.new("real-round-scad-" + name)
    mat.diffuse_color = (1, 1, 1, 1)
    mat.use_nodes = True
    nodes = mat.node_tree.nodes
    bsdf = nodes.get("Principled BSDF")
    image = bpy.data.images.load(str(ROOT / "textures" / f"round-scad-{name}-color.png"), check_existing=True)
    image.pack()
    tex = nodes.new("ShaderNodeTexImage")
    tex.image = image
    mat.node_tree.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    bsdf.inputs["Roughness"].default_value = roughness
    bsdf.inputs["Metallic"].default_value = metallic
    return mat


skin = material("skin", .34, .17)
fin = material("fin", .47, .07)
detail = material("detail", .36, .12)


def mesh_object(name, verts, faces, uvs, mat):
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(verts, [], faces)
    mesh.materials.append(mat)
    mesh.update()
    layer = mesh.uv_layers.new(name="UVMap")
    for polygon, face_uv in zip(mesh.polygons, uvs):
        for loop_index, uv in zip(polygon.loop_indices, face_uv):
            layer.data[loop_index].uv = uv
        polygon.use_smooth = True
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.scene.collection.objects.link(obj)
    return obj


PROFILE = [(-.177, .009, .010), (-.158, .014, .016), (-.125, .027, .029),
           (-.080, .039, .043), (-.025, .047, .052), (.030, .048, .053),
           (.080, .043, .048), (.125, .037, .042), (.165, .031, .035),
           (.200, .024, .028), (.229, .012, .015), (.239, .002, .003)]


def radii(y):
    for a, b in zip(PROFILE, PROFILE[1:]):
        if a[0] <= y <= b[0]:
            t = (y - a[0]) / (b[0] - a[0])
            t = t * t * (3 - 2 * t)
            return (a[1] * (1-t) + b[1] * t,
                    a[2] * (1-t) + b[2] * t)
    return PROFILE[0][1:] if y < PROFILE[0][0] else PROFILE[-1][1:]


def center_x(y):
    return -.003 * max(0, (.045 - y) / .22) ** 2


def body():
    sides = 32
    stations = 43
    verts, faces, uvs = [], [], []
    for i in range(stations):
        y = .239 - i * (.416 / (stations - 1))
        rx, rz = radii(y)
        for j in range(sides):
            a = 2 * math.pi * j / sides
            verts.append((center_x(y) + rx * math.cos(a), y, rz * math.sin(a)))
    for i in range(stations - 1):
        for j in range(sides):
            k = (j + 1) % sides
            a, b, c, d = i*sides+j, i*sides+k, (i+1)*sides+k, (i+1)*sides+j
            faces.append((a, b, c, d))
            uvs.append(((i/(stations-1), j/sides), (i/(stations-1), (j+1)/sides),
                        ((i+1)/(stations-1), (j+1)/sides), ((i+1)/(stations-1), j/sides)))
    for i, reverse in ((0, False), (stations-1, True)):
        verts.append((center_x(verts[i*sides][1]), verts[i*sides][1], 0))
        cap = len(verts)-1
        for j in range(sides):
            a, b = i*sides+j, i*sides+(j+1)%sides
            faces.append((cap, b, a) if reverse else (cap, a, b))
            uvs.append(((i/(stations-1), .5), (i/(stations-1), j/sides),
                        (i/(stations-1), (j+1)/sides)))
    mesh_object("Fusiform body", verts, faces, uvs, skin)


def prism(name, points, axis, thick=.0016):
    # Fin polygons are opaque solids with individually modeled front, back, and edge.
    n = len(points)
    delta = Vector(axis).normalized() * thick
    verts = [tuple(Vector(p) + delta) for p in points] + [tuple(Vector(p) - delta) for p in points]
    triangles = tessellate_polygon([[Vector(p) for p in points]])
    tris = [[v if isinstance(v, int) else points.index(tuple(v)) for v in tri]
            for tri in triangles]
    faces, uvs = [], []
    ys = [p[1] for p in points]
    zs = [p[2] for p in points]
    xs = [p[0] for p in points]
    horiz = max(xs)-min(xs) > max(zs)-min(zs)
    def uv(i):
        p = points[i % n]
        a = (p[0]-min(xs))/(max(xs)-min(xs)+1e-9) if horiz else (p[1]-min(ys))/(max(ys)-min(ys)+1e-9)
        b = (p[1]-min(ys))/(max(ys)-min(ys)+1e-9) if horiz else (p[2]-min(zs))/(max(zs)-min(zs)+1e-9)
        return (.04 + .92*a, .04 + .92*b)
    for tri in tris:
        faces.append(tuple(tri))
        uvs.append(tuple(uv(i) for i in tri))
        faces.append(tuple(i+n for i in reversed(tri)))
        uvs.append(tuple(uv(i) for i in reversed(tri)))
    for i in range(n):
        j = (i+1)%n
        faces.append((i, j, j+n, i+n))
        uvs.append((uv(i), uv(j), uv(j+n), uv(i+n)))
    mesh_object(name, verts, faces, uvs, fin)


def fins():
    prism("Spined first dorsal", [(0,.077,.045),(0,.058,.066),(0,.046,.088),
          (0,.030,.094),(0,.011,.074),(0,-.007,.061),(0,-.012,.053)], (1,0,0), .0017)
    prism("Long low second dorsal", [(0,-.013,.052),(0,-.026,.067),(0,-.048,.070),
          (0,-.070,.060),(0,-.104,.049),(0,-.130,.032),(0,-.116,.032)], (1,0,0), .0015)
    prism("Anal fin", [(0,-.040,-.049),(0,-.060,-.069),(0,-.083,-.079),
          (0,-.091,-.065),(0,-.130,-.033),(0,-.111,-.035)], (1,0,0), .0015)
    for side in (1,-1):
        prism("Pectoral fin " + str(side), [(side*.031,.147,.009),
              (side*.047,.119,.009),(side*.064,.062,.016),
              (side*.083,.003,.024),(side*.075,.055,.017),
              (side*.042,.131,.012)], (0,0,1), .0014)
        prism("Pelvic fin " + str(side), [(side*.022,.062,-.041),
              (side*.042,.035,-.050),(side*.054,-.007,-.060),
              (side*.026,.020,-.043)], (0,0,1), .0012)
    # Split crescent lobes leave a genuinely deep fork and end exactly at -.240 m.
    prism("Caudal upper lobe", [(0,-.169,0),(0,-.202,.020),(0,-.240,.082),
          (0,-.220,.066),(0,-.195,.046),(0,-.202,.004)], (1,0,0), .0022)
    prism("Caudal lower lobe", [(0,-.169,0),(0,-.202,-.020),(0,-.240,-.082),
          (0,-.220,-.066),(0,-.195,-.046),(0,-.202,-.004)], (1,0,0), .0022)


def ribbon(name, points, width, band=.3):
    verts, faces, uvs = [], [], []
    for x,y,z in points:
        verts.extend(((x, y, z-width/2), (x, y, z+width/2)))
    for i in range(len(points)-1):
        faces.append((2*i,2*i+1,2*i+3,2*i+2))
        uvs.append(((band-.025,0),(band+.025,0),(band+.025,1),(band-.025,1)))
    mesh_object(name, verts, faces, uvs, detail)


def head_and_line():
    for side in (1,-1):
        # Gill arc sweeps backward under the eye.
        gill = []
        for i in range(19):
            z = .025-i*.00315
            y = .146 - .016 * math.sin(math.pi*i/18) - .009*i/18
            rx, rz = radii(y)
            x = side*(rx*math.sqrt(max(.08,1-(z/rz)**2))+.001)
            gill.append((x,y,z))
        ribbon("Gill cover " + str(side), gill, .0019, .30)
        # Scad lateral line bends down from the shoulder, then follows the scute row.
        line = []
        for i in range(39):
            y = .163-i*.0086
            z = .008 + .010*math.exp(-((y-.10)/.052)**2)
            rx, rz = radii(y)
            x = side*(rx*math.sqrt(max(.05,1-(z/rz)**2))+.001)
            line.append((x,y,z))
        ribbon("Curved lateral line " + str(side), line, .0012, .30)
        # Twenty-four raised, overlapping diamond scutes over the posterior line.
        verts, faces, uvs = [], [], []
        for i in range(24):
            y = .035-i*.008
            z = .006 + .002*math.sin(i*.36)
            rx, rz = radii(y)
            x = side*(rx*math.sqrt(1-(z/rz)**2)+.0013)
            base = len(verts)
            verts.extend(((x,y+.005,z), (x,y,z+.0035),
                          (x+side*.0017,y-.001,z), (x,y,z-.0035), (x,y-.005,z)))
            for face in ((0,1,2),(2,3,4),(0,2,3),(0,3,4)):
                faces.append(tuple(base+j for j in face))
                uvs.append(tuple((.10,.18+.6*((i+j)%3)/3) for j in face))
        mesh_object("Armoured lateral scutes " + str(side), verts, faces, uvs, detail)


def sphere(name, center, scale, band, mat=detail, rings=10, sides=16):
    verts, faces, uvs = [], [], []
    for i in range(rings+1):
        phi = math.pi*i/rings
        for j in range(sides):
            theta = 2*math.pi*j/sides
            verts.append((center[0]+scale[0]*math.sin(phi)*math.cos(theta),
                          center[1]+scale[1]*math.sin(phi)*math.sin(theta),
                          center[2]+scale[2]*math.cos(phi)))
    for i in range(rings):
        for j in range(sides):
            a=i*sides+j; b=i*sides+(j+1)%sides
            c=(i+1)*sides+(j+1)%sides; d=(i+1)*sides+j
            faces.append((a,b,c,d))
            uvs.append(tuple((band+.04+(.12*k/sides), .1+.8*i/rings)
                             for k in (j,(j+1)%sides,(j+1)%sides,j)))
    mesh_object(name, verts, faces, uvs, mat)


def eyes_and_mouth():
    for side in (1,-1):
        # Inset pale orbital rim, amber iris and glossy black pupil.
        sphere("Eye rim " + str(side), (side*.0268,.182,.018), (.0035,.011,.011), .84)
        sphere("Amber iris " + str(side), (side*.0298,.182,.018), (.0025,.0075,.0075), .44)
        sphere("Black pupil " + str(side), (side*.0316,.183,.018), (.0017,.0044,.0044), .64)
        # Slightly parted projecting jaw, visible below the blunt pointed snout.
        ribbon("Mouth corner " + str(side), [(side*.008,.228,-.007),
               (side*.014,.219,-.010), (side*.017,.207,-.010)], .0018, .30)


body()
fins()
head_and_line()
eyes_and_mouth()

for obj in bpy.context.scene.objects:
    if obj.type == "MESH":
        obj.select_set(True)
        bpy.context.view_layer.objects.active = obj

# The source scene includes a camera and lights solely for inspectable previews.
bpy.ops.object.select_all(action="DESELECT")
def aim(obj, target):
    obj.rotation_euler = (Vector(target)-obj.location).to_track_quat("-Z", "Y").to_euler()

bpy.ops.object.camera_add(location=(.83,.19,.35))
camera = bpy.context.object
camera.name = "Preview camera right quarter"
aim(camera, (0,0,0))
camera.data.type = "ORTHO"
camera.data.ortho_scale = .62
bpy.context.scene.camera = camera
for name, loc, power, size in (("Softbox",(.32,.20,.36),28,.40),
                               ("Rim",(-.35,-.19,.22),18,.32)):
    bpy.ops.object.light_add(type="AREA", location=loc)
    lamp = bpy.context.object
    lamp.name = name
    lamp.data.energy = power
    lamp.data.shape = "DISK"
    lamp.data.size = size
    aim(lamp, (0,0,0))

scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.samples = 32
scene.render.resolution_x = 900
scene.render.resolution_y = 650
scene.render.resolution_percentage = 100
scene.world.color = (.18,.22,.26)
scene.view_settings.view_transform = "AgX"
scene.render.image_settings.file_format = "PNG"
source = ROOT / "source" / "round-scad.blend"
bpy.ops.wm.save_as_mainfile(filepath=str(source))

for name, location in (("quarter",(.83,.19,.35)),
                       ("side",(.90,0,.08)),
                       ("top",(.10,0,.87))):
    camera.location = location
    aim(camera,(0,0,0))
    scene.render.filepath = str(ROOT / "renders" / (name + ".png"))
    bpy.ops.render.render(write_still=True)
print("SOURCE_AND_RENDERS", source, flush=True)
