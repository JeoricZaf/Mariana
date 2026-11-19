"""Swap rebaked store_sari / barangay_hall meshes and textures into a copy of the assembled village.
blender -b --factory-startup --disable-autoexec --python-exit-code 2 village/village_game.blend
    -P swap_village_signs.py -- OUT_BLEND OLD_EXPORT_DIR REPAIRED_EXPORT_DIR
Keeps every other object, mesh name, object name/transform/custom property; reuses the village material."""
import bpy, sys, hashlib, shutil, json
from pathlib import Path

out, old_export, repaired_export = (Path(arg).resolve() for arg in sys.argv[sys.argv.index('--') + 1:])
village = Path(bpy.data.filepath).parent
assert out.parent == village and not out.exists(), out
tex_dir = village / 'textures'
sha = lambda p: hashlib.sha256(p.read_bytes()).hexdigest() + '.png'
report = {}
for asset in ('store_sari', 'barangay_hall'):
    folder = repaired_export / asset
    # old -> new texture file names (village textures are content-addressed)
    rename = {}
    for kind in ('base', 'normal', 'orm'):
        new = folder / 'textures' / f'{asset}_{kind}.png'
        name = sha(new)
        if not (tex_dir / name).exists():
            shutil.copyfile(new, tex_dir / name)
        rename[sha(old_export / asset / 'textures' / f'{asset}_{kind}.png')] = name
    with bpy.data.libraries.load(str(folder / f'{asset}_game.blend'), link=False) as (src, dst):
        dst.collections = ['GAME_' + asset]
    game = dst.collections[0]
    lods = {o.name.rsplit('_LOD', 1)[1]: o for o in game.all_objects if o.type == 'MESH'}
    assert set(lods) == {'0', '1', '2'}, lods.keys()
    new_mat = lods['0'].active_material
    users = [o for o in bpy.data.objects if o.type == 'MESH' and o.active_material and o.active_material.name == asset + '_opaque'
             and o.name.rsplit('/', 1)[-1].startswith('LOD')]
    assert users, asset
    mat = users[0].active_material
    for node in mat.node_tree.nodes:
        if node.type == 'TEX_IMAGE' and node.image:
            base = node.image.filepath.replace('\\', '/').split('/')[-1]  # Path('//x') is UNC on Windows
            assert base in rename, (asset, base)
            node.image.filepath = '//textures/' + rename[base]
            node.image.reload()
    assert mat['mariana_orm'] in rename, mat['mariana_orm']
    mat['mariana_orm'] = rename[mat['mariana_orm']]
    mat['mariana_double_sided'] = new_mat['mariana_double_sided']
    mat['mariana_cutout'] = new_mat['mariana_cutout']
    mat.use_backface_culling = new_mat.use_backface_culling
    swapped = {}
    for o in users:
        level = o.name.rsplit('/LOD', 1)[1]
        old = o.data
        if old.name in swapped:
            continue
        mesh = lods[level].data.copy()
        mesh.materials.clear(); mesh.materials.append(mat)
        name = old.name
        old.user_remap(mesh)
        bpy.data.meshes.remove(old)
        mesh.name = name
        swapped[name] = (level, len(mesh.polygons))
    report[asset] = dict(objects=sorted(o.name for o in users), meshes=swapped, textures=rename,
                         double_sided=mat['mariana_double_sided'])
    for o in list(game.all_objects):
        bpy.data.objects.remove(o, do_unlink=True)
    bpy.data.collections.remove(game)
bpy.data.orphans_purge(do_recursive=True)
bpy.ops.wm.save_as_mainfile(filepath=str(out), check_existing=False, copy=True)
print('SWAP ' + json.dumps(report))
