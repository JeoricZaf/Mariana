"""Open the isolated blend in a fresh Blender process, without external PNGs.
No geometry, images, scenes or .blend files are saved or altered by this probe.
"""
from pathlib import Path
import array
import hashlib
import json
import math
import sys
import bpy

BASE = Path(__file__).resolve().parents[1]


def main():
    args = sys.argv[sys.argv.index('--') + 1:]
    source, output = map(Path, args)
    bpy.ops.wm.open_mainfile(filepath=str(source.resolve()), load_ui=False, use_scripts=False)
    root = next(o for o in bpy.context.scene.objects if o.type == 'EMPTY' and o.name.startswith('BOAT'))
    meshes = [o for o in root.children_recursive if o.type == 'MESH']
    assert len(meshes) == 184
    assert not bpy.data.libraries
    images = [im for im in bpy.data.images if im.source == 'FILE']
    assert len(images) == 7
    results = []
    for im in images:
        disk_path = Path(bpy.path.abspath(im.filepath))
        assert not disk_path.exists(), ('Probe must not have external texture access at its resolved path', disk_path)
        assert im.packed_file
        assert tuple(im.size) == (512, 512)  # Decode lazily loaded packed data first.
        assert im.has_data
        pixels = array.array('f', [0]) * len(im.pixels)
        im.pixels.foreach_get(pixels)
        assert len(pixels) == 512 * 512 * 4
        assert all(math.isfinite(v) for v in pixels)
        assert max(pixels) > min(pixels), im.name
        results.append({'name': im.name, 'resolved_path': str(disk_path),
            'external_file_exists': False, 'size': list(im.size),
            'packed_bytes': im.packed_file.size,
            'packed_sha256': hashlib.sha256(bytes(im.packed_file.data)).hexdigest(),
            'decoded_pixel_values': len(pixels), 'finite_pixels': True,
            'pixel_min': min(pixels), 'pixel_max': max(pixels)})
    data = {'status': 'PASS', 'blender_version': bpy.app.version_string,
        'opened': str(source.resolve()), 'boat_meshes': len(meshes),
        'linked_libraries': 0, 'packed_textures_decoded_without_external_files': len(results),
        'images': results}
    output.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8')
    print('PACKED_PROBE', json.dumps(data))


if __name__ == '__main__':
    main()
