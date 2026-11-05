"""Run in Blender: exec(compile(open(PATH).read(), PATH, 'exec')).
Creates a new scene, preserving any scene already open.
"""
from pathlib import Path
from math import sin, cos, pi, sqrt
import json
import bpy
import bmesh
import numpy as np
from mathutils import Vector

OUT = Path(__file__).resolve().parent
TEX = OUT / 'textures'
TEX.mkdir(exist_ok=True)
scene = bpy.data.scenes.new('Philippine Fishing Boat')
bpy.context.window.scene = scene
scene.unit_settings.system = 'METRIC'
scene.unit_settings.length_unit = 'METERS'
scene['Reference'] = 'https://sketchfab.com/3d-models/philippine-fishing-boat-e940864d97f7466b9c1a61faae86c94e'
scene['Notes'] = 'Independent visual reconstruction. Approximate dimensions. Bow is +X, Z is up.'
groups = {}
for name in ['01 Hull', '02 Deck and benches', '03 Outriggers', '04 Canopy and poles', '05 Rigging', '06 Side nets', '07 Boarding plank', 'Studio - excluded from export']:
    col = bpy.data.collections.new(name)
    scene.collection.children.link(col)
    groups[name] = col
root = bpy.data.objects.new('BOAT - move this to transform the whole model', None)
groups['01 Hull'].objects.link(root)
root.empty_display_type = 'PLAIN_AXES'
root.empty_display_size = 0.5

def material(name, color, kind='paint', roughness=0.6):
    """Small original image textures keep the same finish in glTF and Blender."""
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    m.diffuse_color = (*color, 1)
    bs = m.node_tree.nodes.get('Principled BSDF')
    bs.inputs['Roughness'].default_value = roughness
    if kind == 'plain':
        bs.inputs['Base Color'].default_value = (*color, 1)
        return m
    n = 512
    rng = np.random.default_rng(31 + len(bpy.data.materials))
    yy, xx = np.mgrid[0:n, 0:n].astype(np.float32) / n
    noise = rng.random((n, n)).astype(np.float32)
    if kind == 'wood':
        grain = sin(1.0) + np.sin(yy * 230 + np.sin(xx * 15) * 2 + np.sin(xx * 41) * 0.4)
        variation = 0.88 + 0.07 * grain + 0.08 * noise
        streak = np.sin(yy * 570 + 3 * np.sin(xx * 10)) > 0.985
        variation -= streak * 0.11
    elif kind == 'cloth':
        weave = (np.sin(xx * pi * 512) * np.sin(yy * pi * 512))
        variation = 0.94 + 0.025 * noise + 0.025 * weave
    else:
        variation = 0.91 + 0.06 * noise + 0.025 * np.sin(yy * 340 + np.sin(xx * 35))
        variation -= (np.sin(yy * 690 + np.sin(xx * 19)) > 0.995) * 0.055
    rgba = np.ones((n, n, 4), dtype=np.float32)
    rgba[:, :, :3] = np.clip(variation[:, :, None] * np.array(color), 0, 1)
    im = bpy.data.images.new(name + ' finish', width=n, height=n)
    im.pixels.foreach_set(rgba.ravel())
    im.filepath_raw = str(TEX / (name.replace(' ', '_') + '.png'))
    im.file_format = 'PNG'
    im.save()
    im.pack()
    tex = m.node_tree.nodes.new('ShaderNodeTexImage')
    tex.image = im
    m.node_tree.links.new(tex.outputs['Color'], bs.inputs['Base Color'])
    return m

white = material('Ivory painted timber', (0.72, 0.73, 0.67), roughness=0.67)
blue = material('Cobalt blue paint', (0.022, 0.028, 0.45), roughness=0.49)
blue_edge = material('Blue gunwale', (0.029, 0.038, 0.54), roughness=0.52)
wood = material('Honey boarding timber', (0.38, 0.22, 0.085), 'wood', 0.76)
floor_mat = material('Weathered floor boards', (0.30, 0.32, 0.29), 'wood', 0.81)
bamboo = material('Pale bamboo spars', (0.68, 0.67, 0.55), 'wood', 0.69)
cloth = material('Off white woven canopy', (0.88, 0.88, 0.83), 'cloth', 0.88)
rope_mat = material('Natural rope', (0.34, 0.31, 0.23), 'plain', 0.88)
net_mat = material('Side net cord', (0.34, 0.37, 0.33), 'plain', 0.9)
seam_mat = material('Timber seams', (0.22, 0.24, 0.22), 'plain', 0.83)
metal = material('Galvanised hardware', (0.25, 0.29, 0.30), 'plain', 0.36)
metal.node_tree.nodes.get('Principled BSDF').inputs['Metallic'].default_value = 0.7

def mesh(name, verts, faces, mat, group, uv=None, smooth=False, recalc=False):
    data = bpy.data.meshes.new(name + ' mesh')
    center = Vector([(min(v[i] for v in verts)+max(v[i] for v in verts))/2 for i in range(3)])
    data.from_pydata([Vector(v)-center for v in verts], [], faces)
    assert not data.validate(), 'Invalid geometry: ' + name
    if recalc:
        bm = bmesh.new()
        bm.from_mesh(data)
        bmesh.ops.recalc_face_normals(bm, faces=list(bm.faces))
        bm.to_mesh(data)
        bm.free()
    data.update()
    if uv is None:
        uv = [(p[0] / 4, p[1] / 2 + p[2] / 2) for p in verts]
    layer = data.uv_layers.new(name='UVMap')
    for poly in data.polygons:
        poly.use_smooth = smooth
        for li in poly.loop_indices:
            layer.data[li].uv = uv[data.loops[li].vertex_index]
    data.materials.append(mat)
    ob = bpy.data.objects.new(name, data)
    groups[group].objects.link(ob)
    ob.location = center
    if not group.startswith('Studio'):
        ob.parent = root
    return ob

def bevel(ob, width=0.015, segments=2):
    mod = ob.modifiers.new('Soft timber edges - adjustable', 'BEVEL')
    mod.width = width
    mod.segments = segments

def box(name, loc, size, mat, group, edge=0.015):
    x, y, z = [v / 2 for v in size]
    verts = [(-x,-y,-z),(-x,-y,z),(-x,y,-z),(-x,y,z),(x,-y,-z),(x,-y,z),(x,y,-z),(x,y,z)]
    faces = [(0,4,6,2),(1,3,7,5),(0,1,5,4),(2,6,7,3),(0,2,3,1),(4,5,7,6)]
    ob = mesh(name, verts, faces, mat, group, recalc=True)
    ob.location = loc
    if edge:
        bevel(ob, edge)
    return ob

def tubes(name, paths, radius, mat, group, sides=8):
    verts, faces, uv = [], [], []
    for path in paths:
        points = [Vector(p) for p in path]
        start = len(verts)
        distance = 0
        for i, p in enumerate(points):
            tangent = points[min(i + 1, len(points)-1)] - points[max(0, i-1)]
            tangent.normalize()
            axis = Vector((0,0,1)) if abs(tangent.z) < 0.9 else Vector((0,1,0))
            u = tangent.cross(axis).normalized()
            v = tangent.cross(u).normalized()
            if i:
                distance += (p - points[i-1]).length
            for j in range(sides):
                q = p + radius * (cos(2*pi*j/sides)*u + sin(2*pi*j/sides)*v)
                verts.append(tuple(q))
                uv.append((distance / 2, j / sides))
            if i:
                a = start + (i-1)*sides
                b = start + i*sides
                for j in range(sides):
                    k = (j+1) % sides
                    faces.append((a+j,a+k,b+k,b+j))
        faces.append(tuple(start+j for j in reversed(range(sides))))
        end = start + (len(points)-1)*sides
        faces.append(tuple(end+j for j in range(sides)))
    return mesh(name, verts, faces, mat, group, uv, smooth=True)

def tube(name, points, radius, mat, group, sides=10):
    return tubes(name, [points], radius, mat, group, sides)

def rope(name, a, b, sag=0.04, radius=0.009):
    a, b = Vector(a), Vector(b)
    return tube(name, [tuple(a.lerp(b,t/16) - Vector((0,0,sag*sin(pi*t/16)))) for t in range(17)], radius, rope_mat, '05 Rigging', 6)

def lashing(name, center, axis='X', radius=0.085, turns=4):
    x,y,z = center
    path=[]
    for j in range(turns*24+1):
        t=j/24*2*pi
        d=(j/(turns*24)-0.5)*0.13
        if axis=='X':
            path.append((x+d,y+radius*cos(t),z+radius*sin(t)))
        else:
            path.append((x+radius*cos(t),y+d,z+radius*sin(t)))
    return tube(name,path,0.012,rope_mat,'05 Rigging',6)

def hull_values(x):
    t=x/6.5
    w=0.99 * max(0.0001, 1-t*t)**0.62
    sheer=1.31 + 0.27*abs(t)**3 + 0.12*t
    keel=0.12 + 0.77*abs(t)**4 + 0.12*t
    return w,sheer,keel

xs=np.linspace(-6.48,6.48,65).tolist()
us=[-1,-0.97,-0.88,-0.73,-0.52,-0.28,0,0.28,0.52,0.73,0.88,0.97,1]
verts,uv=[],[]
for x in xs:
    w,sheer,keel=hull_values(x)
    for u in us:
        verts.append((x,w*u,keel+(sheer-keel)*abs(u)**2.25))
        uv.append(((x+6.5)/13,(u+1)/2))
faces=[]
for i in range(len(xs)-1):
    for j in range(len(us)-1):
        a=i*len(us)+j
        faces.append((a,a+1,a+1+len(us),a+len(us)))
hull=mesh('Hull - open editable quad shell',verts,faces,white,'01 Hull',uv,True)
solid=hull.modifiers.new('Timber shell thickness - 45 mm','SOLIDIFY')
solid.thickness=0.045
solid.offset=-1
bevel(hull,0.008)

for side,label in [(-1,'Port'),(1,'Starboard')]:
    tube(label+' blue gunwale',[(x,side*hull_values(x)[0],hull_values(x)[1]+0.008) for x in xs],0.058,blue_edge,'01 Hull',12)
    for u in [0.68,0.86]:
        tube(label+' hull plank joint '+str(u),[(x,side*hull_values(x)[0]*u,hull_values(x)[2]+(hull_values(x)[1]-hull_values(x)[2])*u**2.25) for x in xs[2:-2]],0.005, seam_mat,'01 Hull',5)
    v,f=[],[]
    for x in xs:
        w,s,k=hull_values(x)
        v.extend([(x,side*(w+0.006),s),(x,side*(w*0.977+0.007),s-0.105)])
    for i in range(len(xs)-1):
        f.append((2*i,2*i+1,2*i+3,2*i+2))
    band=mesh(label+' blue sheer stripe',v,f,blue,'01 Hull',smooth=True)
    band.modifiers.new('Paint band thickness','SOLIDIFY').thickness=0.006

# Covered pointed ends, with the middle left open and accessible.
for lo,hi,label in [(3.25,6.48,'Bow'),(-6.48,-4.45,'Stern')]:
    v,f=[],[]
    for i,x in enumerate(np.linspace(lo,hi,28)):
        w,s,k=hull_values(float(x))
        for j in range(9):
            u=j/4-1
            v.append((float(x),w*u,s-0.035+0.018*(1-u*u)))
        if i:
            for j in range(8):
                a=(i-1)*9+j
                f.append((a,a+9,a+10,a+1))
    ob=mesh(label+' blue deck',v,f,blue,'02 Deck and benches')
    ob.modifiers.new('Deck plank thickness','SOLIDIFY').thickness=0.055
    bevel(ob,0.008)

for j in range(11):
    y=(j-5)*0.116
    box('Cockpit floor plank %02d'%(j+1),(-0.55,y,0.66),(7.65,0.111,0.055),floor_mat,'02 Deck and benches',0.006)
for side,label in [(-1,'Port'),(1,'Starboard')]:
    box(label+' long bench seat',(-0.55,side*0.73,1.01),(7.7,0.30,0.07),white,'02 Deck and benches',0.012)
    box(label+' blue seat edging',(-0.55,side*0.565,1.005),(7.7,0.035,0.08),blue,'02 Deck and benches',0.006)
    for i,x in enumerate([-4,-2.6,-1.2,0.2,1.6,3.0]):
        box(label+' bench leg %02d'%i,(x,side*0.73,0.82),(0.09,0.16,0.30),white,'02 Deck and benches')
    tube(label+' inside top rail',[(x,side*hull_values(x)[0]*0.94,hull_values(x)[1]-0.06) for x in np.linspace(-4.5,3.3,34)],0.035,white,'02 Deck and benches')
for x in [-4.3,3.2]:
    box('Cockpit end bulkhead '+str(x),(x,0,1.0),(0.065,1.29,0.63),blue,'02 Deck and benches')

# Blue double outriggers with a raised forward tip.
float_x=[-5.85,-5.76,-5.5,-5.1,-3.5,0,3.5,4.8,5.35,5.68,5.82]
float_z=[0.37,0.33,0.30,0.285,0.28,0.28,0.30,0.36,0.46,0.58,0.62]
float_r=[0.018,0.09,0.14,0.15,0.15,0.15,0.15,0.15,0.135,0.09,0.018]
arm_x=[-4.45,-1.65,1.20,3.98]
for side,label in [(-1,'Port'),(1,'Starboard')]:
    v,f,uv=[],[],[]
    for i,(x,z,r) in enumerate(zip(float_x,float_z,float_r)):
        for j in range(16):
            a=j/16*2*pi
            v.append((x,side*3.72+r*cos(a),z+r*sin(a)))
            uv.append(((x+6)/12,j/16))
        if i:
            for j in range(16):
                a=(i-1)*16+j
                f.append((a,(i-1)*16+(j+1)%16,i*16+(j+1)%16,i*16+j))
    f.extend([tuple(reversed(range(16))),tuple((len(float_x)-1)*16+j for j in range(16))])
    mesh(label+' blue outrigger float',v,f,blue,'03 Outriggers',uv,True,True)
    for i,x in enumerate(arm_x):
        tube(label+' sloping blue outrigger arm %d'%(i+1),[(x,side*2.52,1.19),(x,side*2.67,1.13),(x,side*2.86,0.96),(x,side*3.35,0.51),(x,side*3.72,0.37)],0.061,blue,'03 Outriggers',12)
        lashing(label+' float binding %d'%(i+1),(x,side*3.72,0.36),'X',0.09,4)
        lashing(label+' spar binding %d'%(i+1),(x,side*2.63,1.17),'Y',0.087,4)
    for y in [1.55,2.58]:
        tube(label+' longitudinal bamboo rail '+str(y),[(-4.8,side*y,1.205),(4.35,side*y,1.205)],0.042,white,'03 Outriggers',10)
    for x in [-4.45,3.98]:
        rope(label+' outer frame diagonal '+str(x),(x,side*2.58,1.22),(x+(1.1 if x<0 else -1.1),side*1.05,1.27),0.015,0.018)
for i,x in enumerate(arm_x):
    tube('Transverse bamboo spar %d'%(i+1),[(x,-2.75,1.22),(x,2.75,1.22)],0.062,white,'03 Outriggers',12)
    for side in [-1,1]:
        lashing('Hull to spar binding %d %s'%(i,side),(x,side*0.97,1.25),'Y',0.082,4)

# The side cargo nets are real open mesh cord, not opaque planes.
for side,label in [(-1,'Port'),(1,'Starboard')]:
    paths=[]
    x0,x1,y0,y1=-1.59,1.14,1.12,2.56
    def netpoint(x,y):
        sag=0.13*sin(pi*(x-x0)/(x1-x0))*sin(pi*(y-y0)/(y1-y0))
        return (x,side*y,1.195-sag)
    for gradient in [-0.8,0.8]:
        for intercept in np.arange(y0-3.2,y1+3.2,0.135):
            # Clip diagonal cords to the rectangular bamboo frame.
            hits=[]
            for x in [x0,x1]:
                y=gradient*x+intercept
                if y0-1e-5 <= y <= y1+1e-5:
                    hits.append((x,y))
            for y in [y0,y1]:
                x=(y-intercept)/gradient
                if x0-1e-5 <= x <= x1+1e-5:
                    hits.append((x,y))
            if len(hits)==2 and Vector(hits[0]).__sub__(Vector(hits[1])).length>0.01:
                a,b=hits
                paths.append([netpoint(a[0]+(b[0]-a[0])*t/10,a[1]+(b[1]-a[1])*t/10) for t in range(11)])
    tubes(label+' woven cargo net',paths,0.006,net_mat,'06 Side nets',5)
    tube(label+' net perimeter cord',[netpoint(x0,y0),netpoint(x1,y0),netpoint(x1,y1),netpoint(x0,y1),netpoint(x0,y0)],0.017,rope_mat,'06 Side nets',8)

# Open-sided canopy. Separate posts, spars, fabric, and sewn hems.
for x in [-3.55,-0.55,2.45]:
    for side in [-1,1]:
        tube('Canopy upright %.2f %s'%(x,side),[(x,side*0.82,0.70),(x,side*0.98,2.68)],0.029,bamboo,'04 Canopy and poles',10)
    tube('Canopy arched rib %.2f'%x,[(x,y,2.9-0.20*(abs(y)/1.14)**1.5) for y in np.linspace(-1.14,1.14,17)],0.024,bamboo,'04 Canopy and poles',10)
for y in [-1.1,0,1.1]:
    tube('Canopy longitudinal support '+str(y),[(-3.7,y,2.9-0.20*(abs(y)/1.14)**1.5),(2.7,y,2.9-0.20*(abs(y)/1.14)**1.5)],0.022,bamboo,'04 Canopy and poles')

def tarp_z(x,y):
    t=(x+3.7)/6.4
    return 2.91-0.20*(abs(y)/1.14)**1.5-0.09*sin(pi*t)**2+0.012*sin(x*13+y*19)*(abs(y)/1.14)**2
v,f,uv=[],[],[]
for i,x in enumerate(np.linspace(-3.7,2.7,49)):
    for j,y in enumerate(np.linspace(-1.14,1.14,25)):
        v.append((float(x),float(y),float(tarp_z(x,y))))
        uv.append((i/48*2,j/24))
        if i and j:
            a=(i-1)*25+j-1
            f.append((a,a+25,a+26,a+1))
tarp=mesh('Canopy - editable draped fabric grid',v,f,cloth,'04 Canopy and poles',uv,True)
tarp.modifiers.new('Fabric thickness','SOLIDIFY').thickness=0.012
for side in [-1,1]:
    tube('Canopy sewn side hem '+str(side),[(float(x),side*1.14,float(tarp_z(x,side*1.14))) for x in np.linspace(-3.7,2.7,65)],0.016,cloth,'04 Canopy and poles',8)
    for x in np.linspace(-3.5,2.5,7):
        rope('Canopy tie %.1f %s'%(x,side),(x,side*1.14,tarp_z(x,side*1.14)),(x,side*1.02,2.52),0.02,0.006)
for x in [-3.7,-1.56,0.57,2.7]:
    tube('Canopy panel seam '+str(x),[(x,float(y),float(tarp_z(x,y)+0.008)) for y in np.linspace(-1.14,1.14,31)],0.005,white,'04 Canopy and poles',5)

for x,label in [(-4.12,'Aft'),(3.52,'Forward')]:
    tube(label+' rigging pole',[(x,0,1.26),(x-0.06,0,4.06)],0.032,bamboo,'04 Canopy and poles',12)
    lashing(label+' mast foot binding',(x,0,1.43),'X',0.046,5)
    tip=(x-0.06,0,3.95)
    for side in [-1,1]:
        for anchorx in [-4.45,3.98]:
            rope(label+' outrigger stay %s %.2f'%(side,anchorx),tip,(anchorx,side*2.65,1.23),0.055,0.008)
    rope(label+' stem stay',tip,(-6.05 if x<0 else 6.12,0,1.63),0.035,0.009)
rope('Upper ridge lifeline',(-4.18,0,3.95),(3.46,0,3.95),0.12,0.012)
for side in [-1,1]:
    rope('Side overhead lifeline '+str(side),(-4.18,side*0.05,3.94),(3.46,side*0.05,3.94),0.27,0.006)

# Removable wooden boarding plank resting along the foredeck.
for j in range(5):
    ob=box('Boarding plank board %d'%(j+1),(4.17,(j-2)*0.127,1.49),(2.78,0.12,0.055),wood,'07 Boarding plank',0.007)
    ob.rotation_euler.y=-0.045
for i,x in enumerate(np.linspace(2.91,5.43,10)):
    z=1.53+(x-4.17)*0.045
    box('Boarding plank cross cleat %02d'%(i+1),(float(x),0,float(z)),(0.055,0.67,0.032),wood,'07 Boarding plank',0.005)
    for y in [-0.26,0.26]:
        tube('Boarding plank nail %02d %.2f'%(i,y),[(float(x),y,float(z+0.016)),(float(x),y,float(z+0.02))],0.009,metal,'07 Boarding plank',8)
box('Bow boarding plank resting beam',(3.62,0,1.36),(0.15,1.64,0.15),bamboo,'02 Deck and benches')
for x in [-5.45,5.8]:
    z=hull_values(x)[1]+0.07
    tube('Deck mooring cleat '+str(x),[(x,-0.14,z),(x,0.14,z)],0.035,white,'02 Deck and benches')
    for y in [-0.075,0.075]:
        tube('Cleat foot %.2f %.2f'%(x,y),[(x,y,z-0.11),(x,y,z)],0.027,white,'02 Deck and benches')

# Neutral reference-style studio; the exported asset contains only BOAT.
studio='Studio - excluded from export'
ground=material('Studio pale blue',(0.32,0.65,0.73),'plain',0.83)
box('Studio ground',(0,0,-0.12),(200,200,0.1),ground,studio,0)
world=bpy.data.worlds.new('Soft daylight')
world.use_nodes=True
world.node_tree.nodes['Background'].inputs['Color'].default_value=(0.68,0.78,0.84,1)
world.node_tree.nodes['Background'].inputs['Strength'].default_value=0.45
scene.world=world
for name,loc,power,size in [('Key',(1,-6,11),1900,8),('Fill',(-6,3,7),1400,7),('Rim',(6,6,9),1600,6)]:
    data=bpy.data.lights.new(name,'AREA')
    data.energy=power
    data.shape='DISK'
    data.size=size
    ob=bpy.data.objects.new(name,data)
    groups[studio].objects.link(ob)
    ob.location=loc
    ob.rotation_euler=(Vector((0,0,1))-ob.location).to_track_quat('-Z','Y').to_euler()
cam_data=bpy.data.cameras.new('Boat presentation camera')
cam=bpy.data.objects.new('Boat presentation camera',cam_data)
groups[studio].objects.link(cam)
cam.location=(12,-19,10)
target=Vector((0,0,1.6))
cam.rotation_euler=(target-cam.location).to_track_quat('-Z','Y').to_euler()
cam_data.type='ORTHO'
cam_data.ortho_scale=17.7
cam_data.lens=48
scene.camera=cam
scene.render.engine='CYCLES'
scene.cycles.samples=48
scene.cycles.use_denoising=True
scene.render.resolution_x=1800
scene.render.resolution_y=1200
scene.render.resolution_percentage=100
scene.render.image_settings.file_format='PNG'
scene.view_settings.view_transform='AgX'
scene.render.filepath=str(OUT/'Boat_preview.png')

bpy.context.view_layer.update()
for ob in bpy.context.selected_objects:
    ob.select_set(False)
for ob in root.children_recursive:
    ob.select_set(True)
root.select_set(True)
bpy.context.view_layer.objects.active=hull
for screen in bpy.data.screens:
    for area in screen.areas:
        if area.type=='VIEW_3D':
            sp=area.spaces.active
            sp.region_3d.view_rotation=cam.rotation_euler.to_quaternion()
            sp.region_3d.view_distance=19
            sp.region_3d.view_location=target
            sp.shading.type='MATERIAL'
            sp.overlay.show_overlays=True
            sp.overlay.show_floor=False
            sp.overlay.show_axis_x=False
            sp.overlay.show_axis_y=False
            sp.overlay.show_extras=False
            sp.overlay.show_relationship_lines=False
scene['Boat mesh objects']=len([o for o in root.children_recursive if o.type=='MESH'])
assert scene['Boat mesh objects']>100
assert all(len(o.data.vertices)>0 for o in root.children_recursive if o.type=='MESH')
bpy.ops.export_scene.gltf(filepath=str(OUT/'Philippine_Fishing_Boat.gltf'), export_format='GLTF_SEPARATE', use_selection=True, use_active_scene=True, export_apply=True, export_animations=False, export_cameras=False, export_lights=False, export_texture_dir='textures', export_extras=True)
for ob in bpy.context.selected_objects:
    ob.select_set(False)
hull.select_set(True)
groups[studio].hide_select=True
bpy.ops.wm.save_as_mainfile(filepath=str(OUT/'Philippine_Fishing_Boat.blend'))
stats={'boat_meshes':scene['Boat mesh objects'],'base_vertices':sum(len(o.data.vertices) for o in root.children_recursive if o.type=='MESH'),'base_faces':sum(len(o.data.polygons) for o in root.children_recursive if o.type=='MESH'),'dimensions_m':{'hull_length':12.96,'overall_beam':7.74,'mast_height':4.06},'blend':str(OUT/'Philippine_Fishing_Boat.blend'),'gltf':str(OUT/'Philippine_Fishing_Boat.gltf')}
(OUT/'model_stats.json').write_text(json.dumps(stats,indent=2))
print(json.dumps(stats))
