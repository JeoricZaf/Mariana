"""Headless verification fixture: blender -b --python this.py -- OUTPUT [--stress]."""
import math
from pathlib import Path
import sys
import bpy


def main():
    arguments = sys.argv[sys.argv.index('--') + 1:]
    root = Path(arguments[0]).resolve()
    root.mkdir(parents=True, exist_ok=True)
    (root / 'textures').mkdir(exist_ok=True)
    bpy.ops.wm.read_factory_settings(use_empty=True)
    collection = bpy.data.collections.new('Export')
    bpy.context.scene.collection.children.link(collection)

    def image(name, color):
        img = bpy.data.images.new(name, width=4, height=4, alpha=True)
        if name in {'normal', 'orm'}:
            img.colorspace_settings.name = 'Non-Color'
        img.pixels[:] = [value for i in range(16) for value in
                         (*color[:3], (0 if i % 3 == 0 else color[3]))]
        img.filepath_raw = str(root / 'textures' / (name + '.png'))
        img.file_format = 'PNG'
        img.save()
        img.filepath = '//textures/' + name + '.png'
        return img

    base = image('base', (.7, .3, .1, 1))
    normal = image('normal', (.5, .5, 1, 1))
    normal.colorspace_settings.name = 'Non-Color'
    image('orm', (.8, .1, 1, 1))

    def material(name, cutout=False):
        mat = bpy.data.materials.new(name)
        mat.use_nodes = True
        nodes, links = mat.node_tree.nodes, mat.node_tree.links
        bsdf = nodes.get('Principled BSDF')
        tex = nodes.new('ShaderNodeTexImage')
        tex.image = base
        links.new(tex.outputs['Color'], bsdf.inputs['Base Color'])
        tex_normal = nodes.new('ShaderNodeTexImage')
        tex_normal.image = normal
        nm = nodes.new('ShaderNodeNormalMap')
        links.new(tex_normal.outputs['Color'], nm.inputs['Color'])
        links.new(nm.outputs['Normal'], bsdf.inputs['Normal'])
        mat['mariana_orm'] = 'orm.png'
        mat['mariana_cutout'] = .45 if cutout else 0.0
        mat['mariana_double_sided'] = int(cutout)
        if cutout:
            links.new(tex.outputs['Alpha'], bsdf.inputs['Alpha'])
        return mat

    opaque, cutout = material('house'), material('leaves', True)

    def mesh_object(name, vertices, faces, mat, smooth=False):
        mesh = bpy.data.meshes.new(name)
        mesh.from_pydata(vertices, [], faces)
        mesh.materials.append(mat)
        uv = mesh.uv_layers.new(name='UVMap')
        for loop in mesh.loops:
            co = mesh.vertices[loop.vertex_index].co
            uv.data[loop.index].uv = (co.x, co.y)
        for face in mesh.polygons:
            face.use_smooth = smooth
        obj = bpy.data.objects.new(name, mesh)
        collection.objects.link(obj)
        return obj

    if '--stress' in arguments:
        n = 501
        vertices = [(x * .1, y * .1, .1 * math.sin(x * .1) * math.cos(y * .1))
                    for y in range(n + 1) for x in range(n + 1)]
        faces = [(y * (n + 1) + x, y * (n + 1) + x + 1,
                  (y + 1) * (n + 1) + x + 1, (y + 1) * (n + 1) + x)
                 for y in range(n) for x in range(n)]
        mesh_object('terrain', vertices, faces, opaque, True)
    else:
        for lod in range(3):
            bpy.ops.mesh.primitive_cube_add()
            obj = bpy.context.object
            for coll in list(obj.users_collection):
                coll.objects.unlink(obj)
            collection.objects.link(obj)
            obj.name = 'house_LOD' + str(lod)
            obj.data.uv_layers.active.name = 'UVMap'
            obj.data.materials.append(opaque)
            obj.location = (3, 5, 2)
            obj.rotation_euler = (.15, .2, .4)
            obj.scale = (2, 1, 1.5)
            for edge in obj.data.edges:
                edge.use_edge_sharp = True
        mesh_object('house_LOD0_cutout', [(0, 0, 0), (1, 0, 0), (1, 0, 2), (0, 0, 2)], [(0, 1, 2, 3)], cutout)
        marker = mesh_object('marker', [(1, 2, 3), (4, 2, 3), (1, 6, 3)], [(0, 1, 2)], opaque)
        marker.location = (10, 20, 30)
        mirror = mesh_object('mirror/LOD0', [(0, 0, 0), (1, 0, 0), (0, 1, 0)], [(0, 1, 2)], opaque)
        mirror.scale = (-2, 3, 1)
        mirror.data.polygons[0].use_smooth = True
        mirror.data.normals_split_custom_set([(.2, .1, 1)] * 3)
        for lod in range(3):
            obj = mesh_object(f'ctrl_LOD{lod}', [(0, 0, 0), (0.5, 0, 0), (0, 0.5, 0)], [(0, 1, 2)], opaque)
            obj.location = (100, 0, 0)
        for lod in range(3):
            obj = mesh_object(f'explicit_LOD{lod}', [(0, 0, 0), (0.5, 0, 0), (0, 0.5, 0)], [(0, 1, 2)], opaque)
            obj.location = (120, 0, 0)
            if lod == 0:
                obj['mariana_lod0_max'] = 10.0
                obj['mariana_lod1_max'] = 30.0
    bpy.ops.wm.save_as_mainfile(filepath=str(root / 'asset.blend'))
    print('FIXTURE_SAVED', root / 'asset.blend')


if __name__ == '__main__':
    main()
