"""Build grip-anchored tools in Blender 5.2.

Source inputs and licenses live in assets/source/viewmodels. Run with Blender's
--background --factory-startup --disable-autoexec --python-exit-code 1 flags.
"""
from pathlib import Path
import json, math, sys
import bpy
from mathutils import Vector, Matrix, Quaternion

sys.path.insert(0, str(Path(__file__).resolve().parent))
import generate_realistic_assets as old

ROOT=old.ROOT
SOURCE=ROOT/'assets/source/viewmodels'
OUT=old.OUT

def vec(v): return [round(float(x),7) for x in v]
def trs(m):
    t,q,s=m.decompose()
    return {'translation':vec(t),'rotation':vec((q.x,q.y,q.z,q.w)),'scale':vec(s)}
def runtime_matrix(m): return C.inverted()@m@C
def frame(axis,orientation):
    x=Vector(axis).normalized(); z=Vector(orientation); z=(z-x*z.dot(x)).normalized(); y=z.cross(x).normalized()
    return Matrix((x,y,z)).transposed().to_4x4()

def materials():
    with bpy.data.libraries.load(str(ROOT/'assets/source/realistic/fishing-assets.blend'),link=False) as (a,b):
        b.materials=[n for n in a.materials if n.startswith('real-')]
    for m in b.materials: old.MATERIALS[m.name.removeprefix('real-')]=m

def static_tools():
    result={}
    for name in ('bucket','spear','rod-0','rod-1','rod-2'):
        with bpy.data.libraries.load(str(ROOT/'assets/source/realistic/fishing-assets.blend'),link=False) as (a,b): b.collections=[name]
        col=b.collections[0];bpy.context.scene.collection.children.link(col)
        col.name='viewmodel-'+name
        if name=='spear':
            for obj in col.objects:
                for vertex in obj.data.vertices:
                    p=Vector(old.runtime(vertex.co))
                    if p.z>.10: p.z=.10+(p.z-.10)*.30
                    vertex.co=old.xyz(p)
        grip={'bucket':((.025,.584,0),(1,0,0),(.24,-.22,.55)),
              'spear':((0,.02,.025),(0,.078,-.997),(.24,-.18,.64))}.get(name,((.008,-.015,-.025),(0,.275,-.962),(.13,-.17,.49)))
        result[name]=export_tool(name,col,grip)
    bpy.ops.import_scene.gltf(filepath=str(SOURCE/'hammer/wooden_hammer_01_2k.gltf'))
    imported=[o for o in bpy.context.selected_objects if o.type=='MESH']
    assert imported
    col=bpy.data.collections.new('viewmodel-hammer');bpy.context.scene.collection.children.link(col)
    for obj in imported:
        for c in list(obj.users_collection):c.objects.unlink(obj)
        col.objects.link(obj)
        # glTF arrived in Blender's native Z-up coordinates; the handle is the long axis.
        obj.data.transform(obj.matrix_world);obj.matrix_world=Matrix.Identity(4)
    points=[v.co.copy() for o in imported for v in o.data.vertices]
    lo=Vector(tuple(min(p[a] for p in points) for a in range(3)));hi=Vector(tuple(max(p[a] for p in points) for a in range(3)))
    long=max(range(3),key=lambda a:hi[a]-lo[a])
    print('HAMMER_SOURCE_BOUNDS',vec(lo),vec(hi),'long',long,flush=True)
    for obj in imported:
        for vertex in obj.data.vertices:
            p=vertex.co.copy()
            height=p[long]-lo[long]
            other=[a for a in range(3) if a!=long]
            # Put the shaft on +Y, with 5 cm of handle behind the gripping center.
            vertex.co=old.xyz((p[other[0]]-(lo[other[0]]+hi[other[0]])*.5,height-.055,p[other[1]]-(lo[other[1]]+hi[other[1]])*.5))
        obj.data.materials.clear();obj.data.materials.append(hammer_material())
    result['hammer']=export_tool('hammer',col,((0,0,0),(0,1,0),(.25,-.10,.55)))
    return result

def hammer_material():
    if 'hammer-scan' in old.MATERIALS:return old.MATERIALS['hammer-scan']
    import numpy as np
    for src,dst in [('diff','color'),('nor_gl','normal')]:
        image=bpy.data.images.load(str(SOURCE/f'hammer/textures/wooden_hammer_01_{src}_2k.jpg'),check_existing=True)
        image.filepath_raw=str(OUT/f'hammer-scan-{dst}.png');image.file_format='PNG';image.save()
    image=bpy.data.images.load(str(SOURCE/'hammer/textures/wooden_hammer_01_arm_2k.jpg'),check_existing=True)
    pixels=np.asarray(image.pixels[:]).reshape(image.size[1],image.size[0],4)
    # Blender image pixels are linear for Non-Color data. Decode packed data without sRGB conversion.
    image.colorspace_settings.name='Non-Color'
    pixels=np.asarray(image.pixels[:]).reshape(image.size[1],image.size[0],4)
    old.png(OUT/'hammer-scan-surface.png',np.flipud(pixels[:,:,[1,2,0]]))
    mat=bpy.data.materials.new('real-hammer-scan');mat.use_nodes=True
    bsdf=mat.node_tree.nodes.get('Principled BSDF')
    for role,socket in [('color','Base Color'),('normal','Normal')]:
        tex=mat.node_tree.nodes.new('ShaderNodeTexImage');tex.image=bpy.data.images.load(str(OUT/f'hammer-scan-{role}.png'))
        if role=='normal':
            tex.image.colorspace_settings.name='Non-Color';normal=mat.node_tree.nodes.new('ShaderNodeNormalMap');mat.node_tree.links.new(tex.outputs['Color'],normal.inputs['Color']);mat.node_tree.links.new(normal.outputs['Normal'],bsdf.inputs[socket])
        else:mat.node_tree.links.new(tex.outputs['Color'],bsdf.inputs[socket])
    old.MATERIALS['hammer-scan']=mat
    return mat

def material_data(name):
    return {'id':'real-'+name,'diffuse':[1,1,1],'specular':[1,1,1],'shininess':32,'textures':[
        {'id':name+'-'+role,'filename':name+'-'+role+'.png','type':kind}
        for role,kind in [('color','DIFFUSE'),('surface','SPECULAR'),('normal','NORMAL')]]}

def export_tool(name,col,grip):
    groups={}
    for obj in col.objects:
        old.apply(obj);old.unwrap(obj);old.clean_normals(obj)
        d=obj.data;d.calc_loop_triangles();uv=d.uv_layers.active.data
        mat=d.materials[0].name.split('.00')[0].removeprefix('real-')
        moving='body' if name=='bucket' and not any(s in obj.name.lower() for s in ('swinging steel bail','wooden bail grip')) else 'fixed'
        if name.startswith('rod-') and any(s in obj.name.lower() for s in ('crank','rubber crank')):moving='crank'
        pivot=Vector((0,.303,0)) if moving=='body' else Vector((-.09,-.10,-.15)) if moving=='crank' else Vector()
        for tri in d.loop_triangles:
            row=[]
            for i in tri.loops:
                loop=d.loops[i];p=Vector(old.runtime(d.vertices[loop.vertex_index].co))-pivot;n=old.runtime(d.corner_normals[i].vector);t=uv[i].uv
                row.append(tuple(round(float(x),6) for x in (*p,*n,t.x,1-t.y)))
            flex=name.startswith('rod-') and moving=='fixed' and min(v[2] for v in row)<-.30
            groups.setdefault((mat,moving,flex),[]).extend(row)
    model={'version':[0,1],'id':name,'meshes':[],'materials':[],'nodes':[]}
    for mat in sorted({k[0] for k in groups}):model['materials'].append(material_data(mat))
    roots={}
    for (mat,moving,flex),vertices in groups.items():
        for start in range(0,len(vertices),60000):
            unique={};indices=[]
            for v in vertices[start:start+60000]:indices.append(unique.setdefault(v,len(unique)))
            mid=f'{name}-{mat}-'+('flex' if flex else 'fixed')+('-'+moving if moving!='fixed' else '')+f'-{start}'
            model['meshes'].append({'id':mid,'attributes':['POSITION','NORMAL','TEXCOORD0'],'vertices':[x for v in unique for x in v],'parts':[{'id':mid,'type':'TRIANGLES','indices':indices}]})
            node={'id':mid,'mesh':mid,'parts':[{'meshpartid':mid,'materialid':'real-'+mat}]}
            if moving=='fixed':model['nodes'].append(node)
            else:roots.setdefault(moving,[]).append(node)
    for moving,nodes in roots.items():model['nodes'].append({'id':moving,'translation':[0,.303,0] if moving=='body' else [-.09,-.10,-.15],'children':nodes})
    center,axis,orientation=grip
    anchor=frame(axis,orientation);anchor.translation=Vector(center)
    model['nodes'].append({'id':'grip',**trs(anchor)})
    if name=='hammer':model['nodes'].append({'id':'impact','translation':[-.055,.219,0]})
    (OUT/f'{name}.g3dj').write_text(json.dumps(model,separators=(',',':'))+'\n')
    return anchor

def main():
    import shutil
    bpy.ops.wm.read_factory_settings(use_empty=True)
    materials();static_tools()
    shutil.copyfile(SOURCE/'tool-motion.g3dj',OUT/'tool-motion.g3dj')

if __name__=='__main__':main()
