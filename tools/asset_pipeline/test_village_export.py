"""Fast format tests plus disposable headless Blender round-trip checks."""
from array import array
import io
import json
import math
import os
from pathlib import Path
import shutil
import struct
import subprocess
import sys
import tempfile
import unittest

import village_export as exporter

HERE = Path(__file__).resolve().parent
BLENDER = os.environ.get('ASSET_PIPELINE_BLENDER') or shutil.which('blender')
SCRATCH = os.environ.get('ASSET_PIPELINE_TEST_TMP')


def corner(x, normal=(0, 0, 1), uv=(0, 0)):
    return (x, 0, 0, *normal, *uv)


class VillageUnitTests(unittest.TestCase):
    def test_axes_are_proper_rotations(self):
        self.assertEqual(exporter.axes((11, 22, 33), 'sandbox'), (11, 33, -22))
        self.assertEqual(exporter.axes((11, 22, 33), 'legacy'), (22, 33, 11))
        for convention in ('sandbox', 'legacy'):
            x, y, z = [exporter.axes(v, convention) for v in ((1,0,0),(0,1,0),(0,0,1))]
            cross = (x[1]*y[2]-x[2]*y[1], x[2]*y[0]-x[0]*y[2], x[0]*y[1]-x[1]*y[0])
            self.assertEqual(cross, z)

    def test_lod_groups_include_opaque_and_cutout(self):
        for name in ('house_LOD2', 'house_LOD2_cutout', 'house/LOD2', 'house/LOD2_cutout'):
            self.assertEqual(exporter.lod_group(name), (2, 'house'))
        self.assertEqual(exporter.lod_group('terrain'), (None, 'terrain'))

    def test_welding_preserves_normal_and_uv_seams(self):
        w = exporter.Weld()
        self.assertTrue(w.add([corner(0), corner(1), corner(2)]))
        self.assertTrue(w.add([corner(0), corner(0, (0,1,0)), corner(0, uv=(1,1))]))
        self.assertEqual(len(w.vertices)//8, 5)
        self.assertEqual(w.indices.tolist(), [0,1,2,0,3,4])
        with self.assertRaises(ValueError):
            w.add([corner(float('nan'))]*3)

    def test_split_is_triangle_atomic_and_unsigned_limit(self):
        w = exporter.Weld(limit=4)
        self.assertTrue(w.add([corner(0),corner(1),corner(2)]))
        self.assertFalse(w.add([corner(2),corner(3),corner(4)]))
        self.assertEqual(len(w.indices), 3)
        w = exporter.Weld()
        for i in range(0, 65535, 3):
            self.assertTrue(w.add([corner(i),corner(i+1),corner(i+2)]))
        self.assertEqual(max(w.indices), 65534)
        self.assertFalse(w.add([corner(65535)]*3))

    def test_ubjson_typed_bytes_are_deterministic_and_big_endian(self):
        stream = io.BytesIO()
        exporter.ub_write(stream, {'v': array('f', [1, -2]), 'i': array('H', [0,32768,65534])})
        expected = (b'{l\0\0\0\1v[$d#l\0\0\0\2' + struct.pack('>2f',1,-2) +
                    b'l\0\0\0\1i[$i#l\0\0\0\3' + struct.pack('>3H',0,32768,65534) + b'}')
        self.assertEqual(stream.getvalue(), expected)
        other = io.BytesIO()
        exporter.ub_write(other, {'v': array('f', [1, -2]), 'i': array('H', [0,32768,65534])})
        self.assertEqual(other.getvalue(), expected)


@unittest.skipUnless(BLENDER, 'set ASSET_PIPELINE_BLENDER for headless integration')
class VillageBlenderTests(unittest.TestCase):
    def test_fixture_export_determinism_and_failure_preserves_output(self):
        with tempfile.TemporaryDirectory(dir=SCRATCH, prefix='village-test-') as temp:
            root = Path(temp)
            def run(command, success=True):
                result = subprocess.run([str(x) for x in command], capture_output=True, text=True)
                self.assertEqual(result.returncode == 0, success, result.stdout[-3000:]+result.stderr[-3000:])
            run([BLENDER, '-b', '--factory-startup', '--disable-autoexec', '--threads', '1',
                 '--python-exit-code', '2', '--python', HERE/'village_fixture.py', '--', root/'source'])
            command = [sys.executable, '-B', HERE/'village_export.py', '--blender', BLENDER,
                       '--source', root/'source/asset.blend', '--collection', 'Export',
                       '--output', root/'out', '--name', 'test', '--axes', 'sandbox', '--also-json']
            run(command)
            binary = (root/'out/test.g3db').read_bytes()
            model = json.loads((root/'out/test.g3dj').read_text())
            manifest = json.loads((root/'out/test.manifest.json').read_text())
            self.assertEqual(manifest['totals']['triangles'], 40)
            self.assertEqual(len(model['nodes']), 6)
            self.assertEqual(len(model['meshes'][0]['vertices'])//8, 24)
            meshes_by_part = {p['id']: mesh for mesh in model['meshes'] for p in mesh['parts']}
            for node, meta in zip(model['nodes'], manifest['nodes']):
                points = [mesh['vertices'][i:i+3] for part in node['parts']
                          for mesh in [meshes_by_part[part['meshpartid']]]
                          for i in range(0, len(mesh['vertices']), 8)]
                self.assertEqual(meta['bounds'], {'min': [min(p[i] for p in points) for i in range(3)],
                                                  'max': [max(p[i] for p in points) for i in range(3)]})
            marker = next(n for n in manifest['nodes'] if n['id']=='marker')
            self.assertEqual(marker['bounds'], {'min':[11,33,-26], 'max':[14,33,-22]})
            flags = next(m for m in manifest['materials'] if m['source_material']=='leaves')
            self.assertEqual(flags['cutout_threshold'], .45)
            self.assertTrue(flags['double_sided'])
            mirror_node = next(n for n in model['nodes'] if n['id']=='mirror/LOD0')
            mirror_part = mirror_node['parts'][0]['meshpartid']
            mirror_mesh = next(m for m in model['meshes'] if m['parts'][0]['id']==mirror_part)
            expected = (-.1, 1, -1/30)
            length = math.sqrt(sum(v*v for v in expected))
            for actual, value in zip(mirror_mesh['vertices'][3:6], expected):
                self.assertAlmostEqual(actual, value/length, places=4)
            run(command, False)
            run(command+['--force'])
            self.assertEqual((root/'out/test.g3db').read_bytes(), binary)
            bad = command.copy()
            bad[bad.index('Export')] = 'Missing'
            run(bad+['--force'], False)
            self.assertEqual((root/'out/test.g3db').read_bytes(), binary)
            legacy = command.copy()
            legacy[legacy.index('sandbox')] = 'legacy'
            legacy[legacy.index(root/'out')] = root/'legacy'
            run(legacy)
            legacy_manifest = json.loads((root/'legacy/test.manifest.json').read_text())
            marker = next(n for n in legacy_manifest['nodes'] if n['id']=='marker')
            self.assertEqual(marker['bounds'], {'min':[22,33,11], 'max':[26,33,14]})


if __name__ == '__main__':
    unittest.main()
