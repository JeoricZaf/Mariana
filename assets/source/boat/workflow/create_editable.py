"""Save a new project editable file from the retained complete backup.
Run only inside Blender with --background --factory-startup --disable-autoexec.
Refuses to overwrite an existing editable file. Never saves any source snapshot.
"""
from pathlib import Path
import hashlib
import json
import bpy

BASE = Path(__file__).resolve().parents[1]
SOURCE = BASE / 'originals' / 'Philippine_Fishing_Boat.blend1'
TARGET = BASE / 'boat.blend'


def main():
    if TARGET.exists():
        raise RuntimeError('Editable boat.blend already exists; refusing overwrite')
    manifest = json.loads((BASE / 'evidence/source_manifest.json').read_text())
    digest = hashlib.sha256(SOURCE.read_bytes()).hexdigest()
    assert digest == manifest['files'][SOURCE.name]['sha256']
    bpy.ops.wm.open_mainfile(filepath=str(SOURCE), load_ui=False, use_scripts=False)
    root = next(o for o in bpy.context.scene.objects if o.type == 'EMPTY' and o.name.startswith('BOAT'))
    boat = list(root.children_recursive)
    assert len([o for o in boat if o.type == 'MESH']) == 184
    assert all(o.type == 'MESH' for o in boat)
    assert not bpy.data.libraries, 'Unexpected linked library dependency'
    images = [im for im in bpy.data.images if im.source == 'FILE']
    assert len(images) == 7
    for im in images:
        # Reading size forces Blender's lazy packed-image decode in background mode.
        assert im.packed_file and tuple(im.size) == (512, 512) and im.has_data, im.name
        texture_name = Path(bpy.path.abspath(im.filepath)).name
        texture = BASE / 'originals/textures' / texture_name
        assert texture.is_file(), texture
        # Pack data already exist; retain their bytes, rather than reload/re-encode.
        im.filepath = '//originals/textures/' + texture_name
    # Redirect render outputs only in this new copy; never leave source output targets.
    for scene in bpy.data.scenes:
        safe_name = ''.join(c if c.isalnum() else '_' for c in scene.name)
        scene.render.filepath = '//evidence/' + safe_name + '_render.png'
        tree = getattr(scene, 'compositing_node_group', None) or getattr(scene, 'node_tree', None)
        if tree:
            assert not any(n.type == 'OUTPUT_FILE' for n in tree.nodes), 'Unhandled compositor file output'
    scene = bpy.context.scene
    scene['Project source snapshot'] = 'originals/Philippine_Fishing_Boat.blend1'
    scene['Project source SHA256'] = digest
    scene['Project source selection'] = 'Complete 184-mesh backup retained; supplied main .blend has 169 boat meshes and omits 15 rigging/pole meshes. Both supplied versions remain byte-preserved.'
    scene['Project rights status'] = 'No explicit source license supplied; rights not inferred. See README.md and evidence/source_manifest.json.'
    status = bpy.ops.wm.save_as_mainfile(filepath=str(TARGET), check_existing=False, relative_remap=False)
    assert status == {'FINISHED'}
    print('CREATE_RESULT', json.dumps({'editable': str(TARGET), 'source': str(SOURCE),
          'source_sha256': digest, 'boat_meshes': 184, 'packed_images': len(images),
          'geometry_modified': False, 'modifiers_applied': False}))


if __name__ == '__main__':
    main()
