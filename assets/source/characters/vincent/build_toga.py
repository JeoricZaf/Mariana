"""Build Vincent's editable graduation portrait outfit. Add -- --review for stills."""
import math
import sys
from pathlib import Path

import bpy
from mathutils import Vector

HERE = Path(__file__).resolve().parent
bpy.ops.wm.open_mainfile(filepath=str(HERE / "vincent.blend"))
scene = bpy.context.scene
rig = bpy.data.objects["vincent"]
rig.animation_data.action = bpy.data.actions["idle-subtle"]
scene.frame_set(0)
bpy.data.objects["namuhekam_male_polo_shirt"].hide_render = True
bpy.data.objects["namuhekam_male_polo_shirt"].hide_viewport = True
skin = bpy.data.objects["Skin"]
visible = skin.vertex_groups.new(name="Portrait exposed skin")
for v in skin.data.vertices:
    x, y, z = skin.matrix_world @ v.co
    if 1.39 < z < 1.465 and abs(x) < .14:
        # Taper concealed skin gradually inside the standing collar.
        scale = .64 + .36 * max(0, (z-1.43)/.035)
        v.co = skin.matrix_world.inverted() @ Vector((x*scale, -.021+(y+.021)*scale, z))
    if (z > 1.424 and abs(x) < .10) or z > 1.46 or abs(x) > .585 or z < .57:
        visible.add([v.index], 1, 'REPLACE')
mask = skin.modifiers.new("Conceal skin under gown", 'MASK')
mask.vertex_group = visible.name
mask.use_smooth = True
outfit = bpy.data.collections.new("Graduation regalia")
scene.collection.children.link(outfit)
pi = math.pi
sin, cos = math.sin, math.cos


def cloth(name, rgb, sheen=.18):
    mat = bpy.data.materials.new(name)
    mat.diffuse_color = (*rgb, 1)
    mat.use_nodes = True
    tree = mat.node_tree
    shader = tree.nodes.get("Principled BSDF")
    shader.inputs["Base Color"].default_value = (*rgb, 1)
    shader.inputs["Specular IOR Level"].default_value = .15
    shader.inputs["Roughness"].default_value = .75
    shader.inputs["Sheen Weight"].default_value = sheen
    grain = tree.nodes.new("ShaderNodeTexNoise")
    grain.inputs["Scale"].default_value = 185
    bump = tree.nodes.new("ShaderNodeBump")
    bump.inputs["Distance"].default_value = .00035
    bump.inputs["Strength"].default_value = .17
    tree.links.new(grain.outputs["Fac"], bump.inputs["Height"])
    tree.links.new(bump.outputs["Normal"], shader.inputs["Normal"])
    return mat


black = cloth("Midnight gown wool", (.008, .009, .013), .035)
wine = cloth("Oxblood satin", (.22, .016, .038), .32)
gold = cloth("Old gold embroidery", (.72, .36, .064), .38)
ivory = cloth("Ivory cotton", (.86, .83, .75))
tie = cloth("Midnight silk", (.022, .033, .052), .32)


def panel(name, rows, mat, weights, smooth=True):
    width = len(rows[0])
    verts = [tuple(v) for row in rows for v in row]
    faces = [(i, i+1, i+1+width, i+width) for i in range(len(verts)-width)
             if i % width != width-1]
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(verts, [], faces)
    mesh.update()
    obj = bpy.data.objects.new(name, mesh)
    outfit.objects.link(obj)
    obj.parent = rig
    mesh.materials.append(mat)
    for p in mesh.polygons:
        p.use_smooth = smooth
    for i, v in enumerate(verts):
        for bone, w in weights(*v).items():
            if w > 0:
                group = obj.vertex_groups.get(bone) or obj.vertex_groups.new(name=bone)
                group.add([i], w, 'REPLACE')
    obj.modifiers.new("Vincent", 'ARMATURE').object = rig
    solid = obj.modifiers.new("Fabric thickness", 'SOLIDIFY')
    solid.thickness = .0014
    return obj


def torso(x, y, z):
    t = max(0, min(1, (z-.95)/.19))
    return {"spine_03": t, "pelvis": 1-t}


def head(*_):
    return {"head": 1}


def ring(fn, n=72):
    return [fn(2*pi*i/n) for i in range(n+1)]


# Cross-sections from hem to collar. The open edges separate into a V at the chest.
levels = [(.49,.297,.177,.025),(.74,.262,.157,.020),(1,.214,.147,.012),
          (1.18,.213,.150,.016),(1.28,.209,.144,.22),(1.345,.192,.117,.38),
          (1.377,.156,.089,.52),(1.410,.105,.081,.69),(1.428,.074,.071,.79)]


def surface(level, a, offset=0):
    z, rx, ry, gap = level
    fold = (.003+.009*min(1,max(0,(1.38-z)/.3))) * cos(22*a+.7*z)
    return ((rx+fold+offset)*sin(a), -.012-(ry+fold+offset)*cos(a), z)


panel("Pleated open gown", [[surface(l, l[3]+(2*pi-2*l[3])*i/160)
       for i in range(161)] for l in levels], black, torso)
for side in (-1, 1):
    for name, start, end, mat in [("Satin facing",0,.33,wine),("Gold piping",.31,.34,gold)]:
        panel(name, [[surface(l,side*(l[3]+start+(end-start)*i/8),.007 if mat==wine else .009)
                      for i in range(9)] for l in levels], mat, torso)
panel("Dress shirt", [[surface(l, (2*i/32-1)*(l[3]+.018),-.001) for i in range(33)]
                      for l in levels[2:]], ivory, torso)
panel("Standing shirt collar", [ring(lambda a:(rx*sin(a),-.021-ry*cos(a),z))
      for z,rx,ry in [(1.398,.090,.087),(1.424,.081,.077),(1.448,.073,.067)]], ivory, torso)
for side in (-1,1):
    panel("Turn-down collar", [[(side*.003,-.087,1.44),(side*.050,-.066,1.449)],
          [(side*.023,-.114,1.361),(side*.066,-.091,1.390)]], ivory, torso, False)
panel("Four-in-hand tie", [[(-w,y,z),(0,y-.003,z),(w,y,z)] for z,y,w in
      [(1.186,-.183,.001),(1.206,-.184,.019),(1.28,-.178,.015),(1.345,-.148,.012),(1.36,-.138,.011),
       (1.375,-.132,.009),(1.397,-.119,.017),(1.433,-.101,.014)]], tie, torso)

for sign, suffix in [(1,"l"),(-1,"r")]:
    def arm(x,y,z):
        x = abs(x)
        shoulder = min(1,max(0,(x-.13)/.09))
        elbow = min(1,max(0,(x-.39)/.075))
        return {"clavicle_"+suffix:1-shoulder,"upperarm_"+suffix:shoulder-elbow,
                "lowerarm_"+suffix:elbow}

    rows = []
    for x,y,z,ry,rz in [(.132,0,1.326,.076,.055),(.18,-.006,1.327,.092,.073),
            (.215,-.009,1.323,.090,.075),(.31,-.010,1.323,.077,.069),
            (.426,-.012,1.32,.077,.077),(.505,-.09,1.316,.086,.09),
            (.594,-.183,1.31,.095,.105)]:
        tilt = .74 if x>.426 else 0
        rows.append(ring(lambda a:(sign*(x+tilt*ry*cos(a)),y+ry*cos(a),
                                    z+(rz+.005*cos(8*a))*sin(a))))
    panel("Bell sleeve "+suffix, rows, black, arm)

cx,cy = -.007,-.031
panel("Mortarboard crown", [ring(lambda a:(cx+rx*cos(a),cy+ry*sin(a),
      z+.008*sin(a))) for z,rx,ry in [(1.632,.104,.118),(1.66,.107,.12),
      (1.699,.099,.109),(1.714,.086,.099)]], black, head)
def square(r,z):
    return [(cx+r*cos(pi/4+i*pi/2+.34),cy+r*sin(pi/4+i*pi/2+.34),z) for i in range(5)]
panel("Mortarboard", [square(.00001,1.716),square(.174,1.716),square(.174,1.722),
                      square(.00001,1.722)], black, head,False)


def cord(name, points, radii, mat):
    rows = []
    points = list(map(Vector, points))
    for i,p in enumerate(points):
        axis = (points[min(i+1,len(points)-1)]-points[max(0,i-1)]).normalized()
        u = axis.cross(Vector((0,1,0))).normalized()
        v = axis.cross(u)
        rows.append(ring(lambda a:p+radii[i]*(u*cos(a)+v*sin(a)),16))
    panel(name,rows,mat,head)

cord("Silk tassel cord",[(cx,cy,1.725),(.065,-.060,1.725),(.148,-.088,1.724),
     (.153,-.089,1.710),(.154,-.090,1.642)],[.0025]*5,gold)
cord("Tassel binding",[(.154,-.09,1.646),(.154,-.09,1.638),(.154,-.09,1.632)],
     [.003,.006,.004],gold)
for i in range(14):
    a=2*pi*i/14
    cord("Tassel silk",[(.154+.003*cos(a),-.09+.003*sin(a),1.635),
         (.155+.005*cos(a),-.09+.005*sin(a),1.611),
         (.156+.007*cos(a),-.09+.007*sin(a),1.582+.003*cos(3*a))],[.0016]*3,gold)

bpy.context.preferences.filepaths.save_version = 0
bpy.ops.wm.save_as_mainfile(filepath=str(HERE/"vincent-toga.blend"),compress=True)
if "--review" in sys.argv:
    output = HERE.parents[3]/"build/vincent-toga/views"
    output.mkdir(parents=True,exist_ok=True)
    scene.render.engine = 'CYCLES'
    scene.cycles.samples = 6
    scene.cycles.use_denoising = True
    scene.world = bpy.data.worlds.new("Portrait studio")
    scene.world.color = (.24,.27,.32)
    scene.render.resolution_x = scene.render.resolution_y = 560
    scene.render.resolution_percentage = 100
    scene.render.film_transparent = False
    def aim(obj,target):
        obj.rotation_euler=(Vector(target)-obj.location).to_track_quat('-Z','Y').to_euler()
    for pos,power,size in [((-.9,-1.3,2.25),48,1.2),((.9,-.9,1.85),29,1),
                           ((.4,.85,2.1),54,.8)]:
        bpy.ops.object.light_add(type='AREA',location=pos)
        light=bpy.context.object
        light.data.energy=power
        light.data.shape='DISK'
        light.data.size=size
        aim(light,(0,0,1.4))
    bpy.ops.object.camera_add()
    cam=scene.camera=bpy.context.object
    cam.data.type='ORTHO'
    cam.data.ortho_scale=.71
    for name,a in [('01-front',0),('02-three-quarter',.66),('03-side',pi/2)]:
        cam.location=(2*sin(a),-2*cos(a),1.70)
        aim(cam,(0,-.025,1.45))
        scene.render.filepath=str(output/(name+'.png'))
        bpy.ops.render.render(write_still=True)






