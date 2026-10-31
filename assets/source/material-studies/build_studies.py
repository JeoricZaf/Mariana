"""Blender 5.2 background authoring. Writes ONLY this script's directory.
No external dependencies, downloaded textures, exporters or game writes.
"""
from pathlib import Path
from math import sin, cos, pi
import bpy, json, hashlib, math, sys
from mathutils import Vector

OUT=Path(__file__).resolve().parent
SOURCE=OUT.parents[2].parent/'3d models'/'Philippine_Fishing_Boat.blend'
BLEND=OUT/'Fifth_Tide_Moderate_Material_Studies.blend'
bpy.ops.wm.open_mainfile(filepath=str(SOURCE))
bpy.context.preferences.filepaths.save_version=0
original=bpy.data.scenes['Philippine Fishing Boat']
original.name='00 Supplied boat reference'
bpy.context.window.scene=original
# The supplied file also carries an unrelated startup cube scene, not boat art.
if 'Scene' in bpy.data.scenes:
    startup=bpy.data.scenes['Scene']
    startup_objects=list(startup.objects)
    bpy.data.scenes.remove(startup)
    for obj in startup_objects:
        if obj.users==0: bpy.data.objects.remove(obj)
source_objects=[o for o in original.objects if any(c.name[:2] in {'01','02','03','04','05','06','07'} for c in o.users_collection)]
source_meshes=[o for o in source_objects if o.type=='MESH']
assert len(source_meshes)>100

def mesh_digest(o):
    m=o.data
    payload={'vertices':[list(v.co) for v in m.vertices],'faces':[list(p.vertices) for p in m.polygons],
             'uv':[[list(d.uv) for d in layer.data] for layer in m.uv_layers],
             'matrix':[list(r) for r in o.matrix_world]}
    return hashlib.sha256(json.dumps(payload,sort_keys=True).encode()).hexdigest()
source_digests={o.name:mesh_digest(o) for o in source_meshes}
# Preserve all supplied finish images, even though new study shaders are procedural.
for image in bpy.data.images:
    if image.source=='FILE':
        if not image.packed_file: image.pack()
        image.use_fake_user=True
for m in bpy.data.materials: m.use_fake_user=True

# Shaders are deliberately exposed as named nodes, not baked flat colors.
def node(tree, kind, name, x, y):
    n=tree.nodes.new(kind); n.name=name; n.label=name; n.location=(x,y); return n

def material(name, kind, lo, hi, rough=.65, metal=0, paint=None):
    m=bpy.data.materials.new(name); m.use_nodes=True; m.use_fake_user=True
    m.diffuse_color=(*hi,1); t=m.node_tree; t.nodes.clear(); L=t.links
    out=node(t,'ShaderNodeOutputMaterial','Surface output',1100,180)
    bs=node(t,'ShaderNodeBsdfPrincipled','Physical surface',820,180)
    L.new(bs.outputs['BSDF'],out.inputs['Surface'])
    bs.inputs['Metallic'].default_value=metal; bs.inputs['Roughness'].default_value=rough
    tc=node(t,'ShaderNodeTexCoord','Local coordinates / UV for fibers',-1250,200)
    stretch=node(t,'ShaderNodeVectorMath','Fiber direction - adjust to part',-1030,300); stretch.operation='MULTIPLY'
    scales={'wood':(1.4,28,28),'paint':(1.4,95,95),'bamboo':(3,180,1),'rope':(7,130,1),'fabric':(1,1,1),'metal':(1,1,1)}
    stretch.inputs[1].default_value=scales[kind]
    L.new(tc.outputs['UV' if kind in {'rope','bamboo','fabric'} else 'Object'],stretch.inputs[0])
    n=node(t,'ShaderNodeTexNoise','Directional grain / fine surface',-810,370)
    n.inputs['Scale'].default_value=4 if kind!='metal' else 130
    n.inputs['Detail'].default_value=3; n.inputs['Roughness'].default_value=.68
    L.new(stretch.outputs['Vector'],n.inputs['Vector'])
    ramp=node(t,'ShaderNodeValToRGB','Restrained tonal variation',-540,420)
    ramp.color_ramp.elements[0].position=.20; ramp.color_ramp.elements[0].color=(*lo,1)
    ramp.color_ramp.elements[1].position=.82; ramp.color_ramp.elements[1].color=(*hi,1)
    L.new(n.outputs['Fac'],ramp.inputs[0]); color=ramp.outputs['Color']
    # A continuous, editable coordinate mask localizes wear to physical ends/edges.
    sep=node(t,'ShaderNodeSeparateXYZ','Part bounds',-1030,-200); L.new(tc.outputs['Generated'],sep.inputs[0])
    def mathnode(op,name,a,b,x=-800,y=-200):
        v=node(t,'ShaderNodeMath',name,x,y); v.operation=op
        for i,value in enumerate((a,b)):
            if hasattr(value,'node'): L.new(value,v.inputs[i])
            elif value is not None: v.inputs[i].default_value=value
        return v.outputs[0]
    dx=mathnode('SUBTRACT','Distance from far end',1,sep.outputs['X'],-800,-180)
    dx=mathnode('MINIMUM','Nearest end',dx,sep.outputs['X'],-610,-180)
    endmask=mathnode('LESS_THAN','Contact at ends only',dx,.055,-420,-180)
    dy=mathnode('SUBTRACT','Distance from opposite edge',1,sep.outputs['Y'],-800,-390)
    dy=mathnode('MINIMUM','Nearest side edge',dy,sep.outputs['Y'],-610,-390)
    edgemask=mathnode('LESS_THAN','Narrow edge wear',dy,.045,-420,-390)
    contact=mathnode('MAXIMUM','End / edge exposure',endmask,edgemask,-210,-230)
    broad=node(t,'ShaderNodeTexNoise','Broken contact patches - not blanket distress',-1000,-650)
    broad.inputs['Scale'].default_value=38 if kind in {'metal','paint'} else 12
    broad.inputs['Detail'].default_value=2; L.new(tc.outputs['Object'],broad.inputs['Vector'])
    threshold=mathnode('GREATER_THAN','Sparse chip / corrosion threshold',broad.outputs['Fac'],.63 if kind=='paint' else .70,-730,-650)
    mask=mathnode('MULTIPLY','Localized wear mask',contact,threshold,-40,-190)
    amount=node(t,'ShaderNodeValue','WEAR STRENGTH - moderate',-210,-540)
    amount.outputs[0].default_value=.8 if kind=='paint' else .55
    mask=mathnode('MULTIPLY','Wear amount',mask,amount.outputs[0],150,-160)
    if kind=='paint':
        mix=node(t,'ShaderNodeMixRGB','Paint intact / exposed timber',370,430); mix.blend_type='MIX'
        L.new(mask,mix.inputs[0]); mix.inputs[1].default_value=(*paint,1); L.new(color,mix.inputs[2]); color=mix.outputs[0]
        bs.inputs['Coat Weight'].default_value=.14; bs.inputs['Coat Roughness'].default_value=.4
    elif kind=='metal':
        mix=node(t,'ShaderNodeMixRGB','Zinc / limited oxide at contacts',370,430)
        L.new(mask,mix.inputs[0]); L.new(color,mix.inputs[1]); mix.inputs[2].default_value=(.19,.085,.031,1); color=mix.outputs[0]
        metallic=mathnode('SUBTRACT','Oxide is not metallic',metal,mask,390,-250)
        L.new(metallic,bs.inputs['Metallic'])
    else:
        mix=node(t,'ShaderNodeMixRGB','Subtle contact darkening - retained serviceable surface',370,430)
        mix.blend_type='MULTIPLY'
        L.new(mask,mix.inputs[0]); L.new(color,mix.inputs[1]); mix.inputs[2].default_value=(.72,.69,.63,1)
        color=mix.outputs[0]
    L.new(color,bs.inputs['Base Color'])
    rmap=node(t,'ShaderNodeMapRange','Roughness variation',50,170)
    rmap.inputs['From Min'].default_value=0; rmap.inputs['From Max'].default_value=1
    rmap.inputs['To Min'].default_value=max(.15,rough-.07); rmap.inputs['To Max'].default_value=min(.97,rough+.07)
    L.new(n.outputs['Fac'],rmap.inputs['Value']); L.new(rmap.outputs['Result'],bs.inputs['Roughness'])
    bump=node(t,'ShaderNodeBump','Submillimetre relief',570,10)
    bump.inputs['Strength'].default_value=.25
    bump.inputs['Distance'].default_value={'wood':.0007,'paint':.00022,'metal':.00009,'rope':.00035,'bamboo':.00016,'fabric':.0004}[kind]
    height=n.outputs['Fac']
    if kind=='fabric':
        waves=[]
        for index,axis in enumerate(('X','Y')):
            w=node(t,'ShaderNodeTexWave','Weave '+axis,-800,50-index*200)
            w.wave_type='BANDS'; w.bands_direction=axis; w.inputs['Scale'].default_value=165
            w.inputs['Distortion'].default_value=.3; L.new(tc.outputs['UV'],w.inputs['Vector']); waves.append(w.outputs['Fac'])
        height=mathnode('MULTIPLY','Crossed warp and weft',*waves,180,-50)
        bs.inputs['Sheen Weight'].default_value=.24
    L.new(height,bump.inputs['Height']); L.new(bump.outputs['Normal'],bs.inputs['Normal'])
    m['study_family']=kind
    m['weathering']='Moderate contact/end/edge wear. Editable mask nodes. No uniform grunge.'
    return m

wood=material('STUDY | Wood - salt-grey deck grain','wood',(.17,.14,.105),(.33,.29,.215),.77)
honey=material('STUDY | Wood - handled honey timber','wood',(.21,.105,.042),(.42,.26,.11),.63)
blue=material('STUDY | Painted timber - marine cobalt','paint',(.20,.105,.04),(.43,.27,.12),.48,paint=(.018,.052,.24))
ivory=material('STUDY | Painted timber - warm ivory','paint',(.21,.13,.065),(.44,.29,.14),.59,paint=(.64,.65,.55))
metal=material('STUDY | Metal - galvanized zinc, limited oxide','metal',(.31,.37,.39),(.56,.60,.59),.38,.94)
steel=material('STUDY | Metal - maintained tool steel','metal',(.22,.265,.29),(.44,.49,.50),.29,.97)
steel.node_tree.nodes['WEAR STRENGTH - moderate'].outputs[0].default_value=.12
rope=material('STUDY | Rope - three strand natural fiber','rope',(.25,.18,.095),(.48,.37,.20),.88)
bamboo=material('STUDY | Bamboo - pale waxed axial fibers','bamboo',(.36,.32,.145),(.64,.59,.32),.49)
fabric=material('STUDY | Fabric - unbleached woven canopy','fabric',(.58,.55,.43),(.78,.75,.63),.87)
net=material('STUDY | Rope - net cord','rope',(.12,.15,.10),(.26,.28,.19),.89)

def plain(name,color,rough=.75,metallic=0):
    m=bpy.data.materials.new(name); m.diffuse_color=(*color,1); m.use_nodes=True
    bs=m.node_tree.nodes.get('Principled BSDF'); bs.inputs['Base Color'].default_value=(*color,1)
    bs.inputs['Roughness'].default_value=rough; bs.inputs['Metallic'].default_value=metallic
    return m
stage=plain('DISPLAY | charcoal green',(.029,.047,.044))
card=plain('DISPLAY | specimen backing',(.070,.090,.082))
letter=plain('DISPLAY | warm lettering',(.75,.78,.65))
dark=plain('STUDY | seam recess',(.04,.036,.026))
seam=plain('STUDY | canopy seam thread',(.47,.43,.32))
source_mapping={'Ivory painted timber':ivory,'Cobalt blue paint':blue,'Blue gunwale':blue,
'Honey boarding timber':honey,'Weathered floor boards':wood,'Pale bamboo spars':bamboo,
'Off white woven canopy':fabric,'Natural rope':rope,'Side net cord':net,'Timber seams':dark,'Galvanised hardware':metal}

# Scene helpers create geometry only in the currently active study scene.
def scene_new(name):
    s=bpy.data.scenes.new(name); bpy.context.window.scene=s
    s.unit_settings.system='METRIC'; s.unit_settings.length_unit='METERS'
    s.render.engine='CYCLES'; s.cycles.device='CPU'; s.cycles.samples=48
    s.cycles.use_denoising=True; s.cycles.seed=31
    s.render.resolution_x=1600; s.render.resolution_y=1100; s.render.resolution_percentage=100
    s.render.image_settings.file_format='PNG'; s.render.image_settings.color_mode='RGB'; s.render.image_settings.color_depth='8'
    s.render.threads_mode='FIXED'; s.render.threads=8
    s.render.film_transparent=False
    s.world=bpy.data.worlds.new(name+' world'); s.world.use_nodes=True
    s.world.node_tree.nodes['Background'].inputs['Color'].default_value=(.45,.53,.62,1)
    s.world.node_tree.nodes['Background'].inputs['Strength'].default_value=.28
    s.view_settings.view_transform='AgX'
    s['status']='Art/material study only. Not an integrated game asset or finished realism.'
    return s

def link_active(o):
    for c in list(o.users_collection): c.objects.unlink(o)
    bpy.context.scene.collection.objects.link(o)

def apply(o):
    bpy.context.view_layer.objects.active=o; o.select_set(True)
    bpy.ops.object.transform_apply(location=False,rotation=True,scale=True)
    o.select_set(False)

def box(name,loc,size,mat,bevel=.005):
    bpy.ops.mesh.primitive_cube_add(size=1,location=loc); o=bpy.context.object; o.name=name; o.scale=size
    apply(o); o.data.materials.append(mat)
    if bevel:
        m=o.modifiers.new('Editable softened contact edges','BEVEL'); m.width=bevel; m.segments=3
        m=o.modifiers.new('Weighted normals','WEIGHTED_NORMAL')
    return o

def cylinder(name,a,b,r,mat,r2=None,vertices=48):
    a,b=Vector(a),Vector(b); d=b-a
    bpy.ops.mesh.primitive_cone_add(vertices=vertices,radius1=r,radius2=r if r2 is None else r2,depth=d.length,location=(a+b)/2)
    o=bpy.context.object; o.name=name; o.rotation_euler=d.to_track_quat('Z','Y').to_euler(); apply(o); o.data.materials.append(mat)
    for p in o.data.polygons: p.use_smooth=len(p.vertices)==4
    bevel=o.modifiers.new('Editable tool edge bevel','BEVEL'); bevel.width=min(.002,r*.07); bevel.segments=2
    return o

def curve(name,points,r,mat):
    c=bpy.data.curves.new(name,'CURVE'); c.dimensions='3D'; c.resolution_u=1; c.bevel_depth=r; c.bevel_resolution=2
    sp=c.splines.new('POLY'); sp.points.add(len(points)-1)
    for v,p in zip(sp.points,points): v.co=(*p,1)
    o=bpy.data.objects.new(name,c); bpy.context.scene.collection.objects.link(o); c.materials.append(mat); return o

def torus(name,loc,major,minor,mat,axis='Z'):
    bpy.ops.mesh.primitive_torus_add(major_radius=major,minor_radius=minor,major_segments=48,minor_segments=10,location=loc)
    o=bpy.context.object; o.name=name
    if axis=='X': o.rotation_euler[1]=pi/2
    if axis=='Y': o.rotation_euler[0]=pi/2
    o.data.materials.append(mat)
    for p in o.data.polygons: p.use_smooth=True
    return o

def text(body,loc,size=.085):
    c=bpy.data.curves.new(body,'FONT'); c.body=body; c.size=size; c.extrude=.0002; c.space_character=1.15
    o=bpy.data.objects.new('LABEL | '+body,c); bpy.context.scene.collection.objects.link(o); o.location=loc; c.materials.append(letter); return o

def camera(s,loc,target,scale):
    d=bpy.data.cameras.new(s.name+' camera'); o=bpy.data.objects.new(d.name,d); s.collection.objects.link(o)
    o.location=loc; o.rotation_euler=(Vector(target)-o.location).to_track_quat('-Z','Y').to_euler()
    d.type='ORTHO'; d.ortho_scale=scale; d.lens=48; s.camera=o

def light(s,name,loc,power,size,target=(0,0,0),color=(1,1,1)):
    d=bpy.data.lights.new(name,'AREA'); d.energy=power; d.shape='DISK'; d.size=size; d.color=color
    o=bpy.data.objects.new(name,d); s.collection.objects.link(o); o.location=loc; o.rotation_euler=(Vector(target)-o.location).to_track_quat('-Z','Y').to_euler()

def studio(s,scale=1):
    light(s,'Key softbox',(-3*scale,-4*scale,6*scale),650*scale*scale,4*scale,color=(1,.89,.75))
    light(s,'Cool fill',(4*scale,2*scale,5*scale),500*scale*scale,3*scale,color=(.73,.86,1))
    light(s,'Long grazing reflection',(-2*scale,4*scale,3*scale),500*scale*scale,2*scale)

def bamboo_piece(name,center,length,radius):
    x,y,z=center; n=64; verts=[]
    for end in (-1,1):
        for r in (radius,radius*.73):
            for j in range(n):
                t=2*pi*j/n; verts.append((x+end*length/2,y+r*cos(t),z+r*sin(t)))
    faces=[]
    for j in range(n):
        k=(j+1)%n
        faces += [(j,k,2*n+k,2*n+j),(n+k,n+j,3*n+j,3*n+k),(j,n+j,n+k,k),(2*n+j,2*n+k,3*n+k,3*n+j)]
    me=bpy.data.meshes.new(name); me.from_pydata(verts,[],faces); me.update(); uv=me.uv_layers.new()
    for p in me.polygons:
        p.use_smooth=True
        for li in p.loop_indices:
            v=me.vertices[me.loops[li].vertex_index].co; uv.data[li].uv=((v.x-x)/length,(math.atan2(v.z-z,v.y-y)+pi)/(2*pi))
    o=bpy.data.objects.new(name,me); bpy.context.scene.collection.objects.link(o); me.materials.append(bamboo)
    for pos in (-.34,-.01,.32):
        torus(name+' | raised growth node',(x+pos*length,y,z),radius*1.018,.004,bamboo,'X')
    return o

def rope_path(name,points,r=.012):
    # Geometric 3-strand lay, not a smooth tube with a brown color.
    pts=[Vector(p) for p in points]; distance=0
    for strand in range(3):
        strandpoints=[]; distance=0
        for i,p in enumerate(pts):
            if i: distance+=(p-pts[i-1]).length
            tangent=(pts[min(i+1,len(pts)-1)]-pts[max(i-1,0)]).normalized()
            normal=tangent.cross(Vector((0,0,1)))
            if normal.length<.01: normal=tangent.cross(Vector((0,1,0)))
            normal.normalize(); bi=tangent.cross(normal).normalized(); a=distance/(r*8)*2*pi+strand*2*pi/3
            strandpoints.append(tuple(p+r*.52*(cos(a)*normal+sin(a)*bi)))
        curve(name+' | strand '+str(strand+1),strandpoints,r*.49,rope)

boat=scene_new('01 Boat material application')
copies={}
for source in source_objects:
    o=source.copy()
    if source.data: o.data=source.data.copy()
    o.name='BOAT STUDY | '+source.name; boat.collection.objects.link(o); copies[source.name]=o
    o['source_object']=source.name
    if o.type=='MESH':
        oldm=[m.name for m in source.data.materials]; o.data.materials.clear()
        for name in oldm: o.data.materials.append(source_mapping.get(name,dark))
        # The actual canopy's sewn seams should read as thread, not painted timber.
        if 'Canopy panel seam' in source.name:
            o.data.materials.clear(); o.data.materials.append(seam)
for source in source_objects:
    if source.parent and source.parent.name in copies: copies[source.name].parent=copies[source.parent.name]
bpy.context.view_layer.update()
boat.render.filepath='//boat-study.png'
box('DISPLAY | boat ground',(0,0,-.055),(200,200,.08),plain('DISPLAY | pale marine studio',(.15,.19,.19)),0)
camera(boat,(12,-16,12),(0,0,1.1),17.7); studio(boat,2.7)
# Extra camera offers an editable close review of rails/deck, no geometry removal.
d=bpy.data.cameras.new('Deck detail optional camera'); o=bpy.data.objects.new(d.name,d); boat.collection.objects.link(o); o.location=(4.8,-4.0,4.4); o.rotation_euler=(Vector((1,-.4,1.0))-o.location).to_track_quat('-Z','Y').to_euler(); d.lens=40

board=scene_new('02 Six material specimens'); board.render.filepath='//material-board.png'
box('DISPLAY | field board',(0,0,0),(6.0,4.6,.08),stage,.04)
text('FIFTH TIDE / MATERIAL FIELD NOTES',(-2.7,1.89,.051),.15)
text('MODERATE MARINE EXPOSURE  /  EDITABLE PROCEDURAL SURFACES',(-2.7,1.66,.051),.062)
centers=[(-1.85,.83),(0,.83),(1.85,.83),(-1.85,-.91),(0,-.91),(1.85,-.91)]
labels=[('01 / WOOD','Salt-grey deck / directional grain'),('02 / PAINTED TIMBER','Cobalt finish / contact-edge chips'),('03 / METAL','Galvanized zinc / restrained oxide'),('04 / ROPE','Natural fiber / three-strand lay'),('05 / BAMBOO','Axial fiber / raised growth nodes'),('06 / FABRIC','Woven canopy / sewn edge')]
for (x,y),(title,sub) in zip(centers,labels):
    box('DISPLAY | '+title,(x,y,.07),(1.71,1.52,.045),card,.02)
    text(title,(x-.73,y-.54,.101),.094); text(sub,(x-.73,y-.67,.101),.047)
for x,y in centers[:2]:
    mat=wood if x<0 else blue
    for j in range(3):
        yy=y+.11+(j-1)*.236
        box('SPECIMEN | '+mat.name+str(j),(x,yy,.145),(1.42,.22,.07),mat,.006)
        for sx in (-.60,.60):
            cylinder('SPECIMEN | recessed fastener',(x+sx,yy,.178),(x+sx,yy,.184),.013,metal)
            box('SPECIMEN | screw slot',(x+sx,yy,.185),(.018,.002,.0009),dark,.0004)
x,y=centers[2]
box('SPECIMEN | zinc fitting plate',(x,y+.08,.16),(1.23,.74,.10),metal,.018)
for sx in (-.46,.46):
    for sy in (-.22,.22):
        cylinder('SPECIMEN | hex hardware',(x+sx,y+.08+sy,.215),(x+sx,y+.08+sy,.249),.045,metal,vertices=6)
        torus('SPECIMEN | seating washer',(x+sx,y+.08+sy,.218),.051,.009,metal)
x,y=centers[3]
pts=[]
for i in range(900):
    t=i/899*2*pi*3.6; rad=.12+.013*t
    pts.append((x+rad*cos(t),y+.10+rad*sin(t)*.68,.14+.002*sin(t)))
rope_path('SPECIMEN | laid rope coil',pts,.018)
# Two short loose tails are fiber specimens, not new gameplay objects.
rope_path('SPECIMEN | rope tail',[(x-.58+i*.006,y-.26+.025*sin(i/10),.14) for i in range(130)],.018)
x,y=centers[4]
for j in range(3): bamboo_piece('SPECIMEN | hollow bamboo '+str(j),(x,y+.12+(j-1)*.24,.18),1.35,.065-.006*j)
x,y=centers[5]
verts=[]; faces=[]; nx=54; ny=36
for j in range(ny+1):
    for i in range(nx+1):
        u=i/nx; v=j/ny; z=.145+.023*sin(u*3*pi+v)*sin(v*pi)+.011*sin(v*7*pi+u*2)
        verts.append((x+(u-.5)*1.35,y+.10+(v-.5)*.80,z))
for j in range(ny):
    for i in range(nx):
        a=j*(nx+1)+i; faces.append((a,a+1,a+nx+2,a+nx+1))
me=bpy.data.meshes.new('Editable draped fabric grid'); me.from_pydata(verts,[],faces); me.update(); uv=me.uv_layers.new()
for p in me.polygons:
    p.use_smooth=True
    for li in p.loop_indices:
        vi=me.loops[li].vertex_index; uv.data[li].uv=(vi%(nx+1)/nx,vi//(nx+1)/ny)
ob=bpy.data.objects.new('SPECIMEN | sewn canvas swatch',me); board.collection.objects.link(ob); me.materials.append(fabric)
sol=ob.modifiers.new('Canvas thickness - 1.2 mm','SOLIDIFY'); sol.thickness=.0012
for edge in (-.365,.365):
    pts=[(x-.64+i/100*1.28,y+.10+edge,.155+.008*sin((edge+.4)*7*pi+i/50)) for i in range(101)]
    curve('SPECIMEN | folded hem',pts,.005,fabric)
    for i in range(45):
        a=x-.62+i*.028
        curve('SPECIMEN | seam stitch',[(a,y+.10+edge,.162),(a+.013,y+.10+edge,.162)],.0012,seam)
camera(board,(0,-5.6,9),(0,0,.1),6.6); studio(board,.95)

# These standalone tool forms follow components observed in WorldRenderer.
# No hand, glove, sleeve or character geometry is copied or recreated.
tools=scene_new('03 In-scope tool finish studies'); tools.render.filepath='//tool-studies.png'
box('DISPLAY | work surface',(0,0,-.025),(5.5,3.5,.09),stage,.03)
text('FIFTH TIDE / WORKING EQUIPMENT',(-2.45,1.42,.024),.14)
text('COMPONENT FINISH STUDIES / NO CHARACTER OR HAND GEOMETRY',(-2.45,1.19,.024),.061)
# Rod laid across the rear; exposed reel and line guides remain separate editables.
ry=.70
cylinder('ROD | timber handle',(-2.25,ry,.13),(-1.79,ry,.13),.042,honey)
cylinder('ROD | reel seat',(-1.82,ry,.13),(-1.56,ry,.13),.034,steel)
rodpts=[(-1.58+t*2.35,ry+.14*t*t,.13+.025*t) for t in [i/70 for i in range(71)]]
for i in range(7):
    a=rodpts[i*10]; b=rodpts[(i+1)*10]
    cylinder('ROD | tapered painted shaft '+str(i),a,b,.021-i*.0021,blue,r2=.019-i*.0021)
for i,t in enumerate((.16,.37,.59,.80,.98)):
    x=-1.58+2.35*t; y=ry+.14*t*t; z=.13+.025*t
    torus('ROD | line guide '+str(i),(x,y,z+.037),.025*(1-t*.55),.003,steel,'X')
    cylinder('ROD | guide foot',(x-.028,y,z),(x+.028,y,z),.022*(1-t*.65),dark)
    for j in range(8): torus('ROD | guide binding',(x-.025+j*.006,y,z),.022*(1-t*.65),.0018,rope,'X')
cylinder('ROD | reel spindle',(-1.66,ry-.045,.13),(-1.66,ry-.22,.13),.06,metal)
for yy in (ry-.21,ry-.055):
    cylinder('ROD | reel flange',(-1.66,yy-.008,.13),(-1.66,yy+.008,.13),.105,steel)
for j in range(14): torus('ROD | wound fishing line',(-1.66,ry-.19+j*.009,.13),.070,.0035,rope,'Y')
curve('ROD | reel crank',[(-1.66,ry-.235,.13),(-1.78,ry-.235,.13),(-1.78,ry-.28,.13)],.012,steel)
cylinder('ROD | crank grip',(-1.78,ry-.28,.13),(-1.78,ry-.35,.13),.022,honey)
curve('ROD | line',[(-1.62,ry-.06,.18)]+[(x,y,z+.052) for x,y,z in rodpts[::10]],.0008,letter)
text('ROD / SHAFT - GRIP - REEL - GUIDES',(-2.30,.30,.026),.057)
# Spear spans front edge, mirroring the existing straight shaft, wraps, socket, tip.
sy=-1.01
cylinder('SPEAR | timber shaft',(-2.18,sy,.105),(.43,sy,.105),.025,honey,r2=.022)
for i in range(27): torus('SPEAR | grip binding',(-1.65+i*.0105,sy,.105),.027,.004,rope,'X')
cylinder('SPEAR | metal socket',(.30,sy,.105),(.57,sy,.105),.032,steel,r2=.026)
verts=[(.53,sy-.072,.105),(.53,sy,.14),(.53,sy+.072,.105),(.53,sy,.07),(.98,sy,.105)]
me=bpy.data.meshes.new('Forged spear tip'); me.from_pydata(verts,[],[(0,1,4),(1,2,4),(2,3,4),(3,0,4),(0,3,2,1)]); me.update()
ob=bpy.data.objects.new('SPEAR | faceted steel tip',me); tools.collection.objects.link(ob); me.materials.append(steel)
text('SPEAR / TIMBER - BINDING - SOCKET - TIP',(-2.30,-1.38,.026),.057)
# Hammer: short handle and grip, maintained faces, lightly oxidized head body.
cylinder('HAMMER | wood handle',(-1.22,-.65,.10),(-1.22,-.02,.10),.037,honey,r2=.031)
for i in range(16): torus('HAMMER | grip wrap',(-1.22,-.61+i*.012,.10),.039,.003,rope,'Y')
box('HAMMER | forged head',(-1.22,.015,.14),(.43,.16,.16),metal,.016)
box('HAMMER | striking face',(-1.455,.015,.14),(.045,.175,.175),steel,.004)
curve('HAMMER | curved peen',[(-1.02,.015,.14),(-.93,-.018,.12),(-.88,-.075,.082)],.026,steel)
text('HAMMER / HEAD - FACE - HANDLE',(-2.30,-.80,.026),.052)
# Bucket is an open double-sided revolved shell; inside, rim and base are modeled.
bx,by=1.65,-.10
profile=[(.165,.055),(.165,.065),(.207,.40),(.215,.405),(.218,.395),(.214,.388),(.201,.389),(.159,.072),(.0,.072),(.0,.055)]
verts=[]; faces=[]; n=96
for r,z in profile:
    for j in range(n): a=j/n*2*pi; verts.append((bx+r*cos(a),by+r*sin(a),z))
for k in range(len(profile)-1):
    for j in range(n): a=k*n+j; b=k*n+(j+1)%n; faces.append((a,b,b+n,a+n))
me=bpy.data.meshes.new('Editable open bucket profile'); me.from_pydata(verts,[],faces); me.update(); uv=me.uv_layers.new()
for p in me.polygons:
    p.use_smooth=True
    for li in p.loop_indices:
        v=me.vertices[me.loops[li].vertex_index].co; uv.data[li].uv=((math.atan2(v.y-by,v.x-bx)+pi)/(2*pi),v.z)
ob=bpy.data.objects.new('BUCKET | inside outside rolled rim and base',me); tools.collection.objects.link(ob); me.materials.append(metal)
torus('BUCKET | reinforced base',(bx,by,.067),.164,.009,metal)
for side in (-1,1):
    cylinder('BUCKET | handle pivot',(bx+side*.203,by,.335),(bx+side*.224,by,.335),.025,steel)
pts=[(bx+.222*cos(pi*i/80),by,.335+.30*sin(pi*i/80)) for i in range(81)]
curve('BUCKET | wire carrying handle',pts,.009,steel)
cylinder('BUCKET | timber handle grip',(bx-.075,by,.635),(bx+.075,by,.635),.021,honey)
text('BUCKET / OPEN SHELL - RIM',(.99,-.63,.026),.055)
text('BASE - HANDLE - PIVOTS',(.99,-.75,.026),.055)
camera(tools,(0,-4.8,8.0),(0,0,.10),6.15); studio(tools,.9)

# No external resource is needed to OPEN or RENDER the saved deliverable.
for s in (boat,board,tools): s.render.use_file_extension=True
original['provenance']='Owner supplied independent reconstruction. See embedded STUDY_README and external source README.'
readme=bpy.data.texts.new('STUDY_README')
readme.write('''FIFTH TIDE / MODERATE MATERIAL STUDIES
Not integrated into the game. Not a declaration of finished photorealism.
00: Supplied boat reference. Source meshes/materials retained for comparison.
01: Same boat topology, UVs, object transforms and modifiers; study shaders.
02: Six labelled, editable material specimens.
03: Standalone tool component studies. No hands, gloves, sleeves or dog.

Materials: open Shader Editor; STUDY-prefixed datablocks expose named grain,
roughness, contact masks and WEAR STRENGTH controls. All geometry editable;
rope is three curve strands; cloth is a draped grid; bamboo nodes are geometry.
Boat dimensions remain metres, bow +X, +Z up. Tools use a display layout, NOT
runtime transforms. Do not transplant model axes or shader graphs into LibGDX
without a separately tested bake/import pipeline.

Owner boat README describes an independent reconstruction of the AnshiNoWara
Philippine Fishing Boat Sketchfab reference, not seller meshes/textures.
Reference https://sketchfab.com/3d-models/philippine-fishing-boat-e940864d97f7466b9c1a61faae86c94e
No explicit redistribution license was found beside the supplied source.
No new third-party images/fonts/HDRIs/packages were downloaded. New shaders
and study geometry are authored here. Original seven finish images are packed.

Excluded character/dog assets and all runtime Java remain untouched.
See build_studies.py, verify_studies.py and README.md beside this blend.
''')
script=bpy.data.texts.new('build_studies.py (reference only)'); script.write(Path(__file__).read_text())
bpy.context.window.scene=board
for screen in bpy.data.screens:
    for area in screen.areas:
        if area.type=='VIEW_3D':
            area.spaces.active.region_3d.view_perspective='CAMERA'
            area.spaces.active.shading.type='MATERIAL'
bpy.ops.file.pack_all()
bpy.ops.wm.save_as_mainfile(filepath=str(BLEND),compress=True)
# Manifest enables an independent reopen test against the actual supplied mesh.
manifest={'blender':bpy.app.version_string,'source':str(SOURCE),'source_meshes':len(source_meshes),
'source_mesh_digests':source_digests,'study_scene_names':[s.name for s in (boat,board,tools)],
'blend':BLEND.name,'previews':['boat-study.png','material-board.png','tool-studies.png'],
'family_materials':{k:[m.name for m in bpy.data.materials if m.get('study_family')==k] for k in ('wood','paint','metal','rope','bamboo','fabric')}}
(OUT/'study-manifest.json').write_text(json.dumps(manifest,indent=2))
print('STUDIES_BUILT',len(source_meshes),'source boat meshes;',len(bpy.data.materials),'materials;',BLEND)
