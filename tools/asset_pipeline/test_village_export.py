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
_b_env = os.environ.get('ASSET_PIPELINE_BLENDER')
BLENDER = _b_env.strip() if _b_env else shutil.which('blender')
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

    def test_lod_distances_validation(self):
        # Both present and ordered -> valid distances
        valid = {'name': 'hut_LOD0', 'mariana_lod0_max': 10.0, 'mariana_lod1_max': 30.0}
        self.assertEqual(exporter.group_lod_distances(valid), [10.0, 30.0])

        # Without mariana_ prefix
        valid_bare = {'name': 'hut_LOD0', 'lod0_max': 15.5, 'lod1_max': 45.0}
        self.assertEqual(exporter.group_lod_distances(valid_bare), [15.5, 45.0])

        # Neither present -> None
        none_obj = {'name': 'hut_LOD0'}
        self.assertIsNone(exporter.group_lod_distances(none_obj))

        # Only one present -> error naming object
        only_lod0 = {'name': 'bad_obj_0', 'mariana_lod0_max': 10.0}
        with self.assertRaises(exporter.AssetError) as cm:
            exporter.group_lod_distances(only_lod0)
        self.assertIn('bad_obj_0', str(cm.exception))

        only_lod1 = {'name': 'bad_obj_1', 'mariana_lod1_max': 30.0}
        with self.assertRaises(exporter.AssetError) as cm:
            exporter.group_lod_distances(only_lod1)
        self.assertIn('bad_obj_1', str(cm.exception))

        # Wrong order: lod0_max >= lod1_max -> error naming object
        reversed_order = {'name': 'inverted_obj', 'mariana_lod0_max': 30.0, 'mariana_lod1_max': 10.0}
        with self.assertRaises(exporter.AssetError) as cm:
            exporter.group_lod_distances(reversed_order)
        self.assertIn('inverted_obj', str(cm.exception))

        equal_order = {'name': 'equal_obj', 'mariana_lod0_max': 20.0, 'mariana_lod1_max': 20.0}
        with self.assertRaises(exporter.AssetError) as cm:
            exporter.group_lod_distances(equal_order)
        self.assertIn('equal_obj', str(cm.exception))

        # Non-positive values -> error naming object
        zero_lod0 = {'name': 'zero_obj', 'mariana_lod0_max': 0.0, 'mariana_lod1_max': 20.0}
        with self.assertRaises(exporter.AssetError) as cm:
            exporter.group_lod_distances(zero_lod0)
        self.assertIn('zero_obj', str(cm.exception))

        neg_lod0 = {'name': 'neg_obj', 'mariana_lod0_max': -5.0, 'mariana_lod1_max': 20.0}
        with self.assertRaises(exporter.AssetError) as cm:
            exporter.group_lod_distances(neg_lod0)
        self.assertIn('neg_obj', str(cm.exception))

        # Group precedence: LOD0 object property is preferred over other group members
        group_objs = [
            {'name': 'hut_LOD0', 'mariana_lod0_max': 10.0, 'mariana_lod1_max': 30.0},
            {'name': 'hut_LOD1', 'mariana_lod0_max': 20.0, 'mariana_lod1_max': 40.0}
        ]
        self.assertEqual(exporter.group_lod_distances(group_objs), [10.0, 30.0])

        # If LOD0 has no properties, first object with properties is used
        group_fallback = [
            {'name': 'hut_LOD0'},
            {'name': 'hut_LOD1', 'mariana_lod0_max': 25.0, 'mariana_lod1_max': 50.0}
        ]
        self.assertEqual(exporter.group_lod_distances(group_fallback), [25.0, 50.0])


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
            self.assertEqual(manifest['totals']['triangles'], 46)
            self.assertEqual(len(model['nodes']), 12)
            explicit_node = next(n for n in manifest['nodes'] if n['id'] == 'explicit_LOD0')
            self.assertEqual(explicit_node['lod_distances'], [10.0, 30.0])
            ctrl_node = next(n for n in manifest['nodes'] if n['id'] == 'ctrl_LOD0')
            meshes_by_part = {p['id']: mesh for mesh in model['meshes'] for p in mesh['parts']}
            house_node = next(n for n in model['nodes'] if n['id'] == 'house_LOD0')
            self.assertEqual(len(meshes_by_part[house_node['parts'][0]['meshpartid']]['vertices'])//8, 24)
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

    def test_instanced_export(self):
        with tempfile.TemporaryDirectory(dir=SCRATCH, prefix='village-inst-') as temp:
            root = Path(temp)
            blend_file = root / 'inst.blend'
            script = root / 'make_inst.py'
            script.write_text(f'''
from pathlib import Path
import bpy

root = Path(r"{root}")
(root / "textures").mkdir(parents=True, exist_ok=True)
img = bpy.data.images.new("base", width=4, height=4, alpha=True)
img.pixels[:] = [1.0] * 64
img.filepath_raw = str(root / "textures" / "base.png")
img.file_format = "PNG"
img.save()
img.filepath = "//textures/base.png"

mat = bpy.data.materials.new("inst_mat")
mat.use_nodes = True
bsdf = mat.node_tree.nodes.get("Principled BSDF")
tex = mat.node_tree.nodes.new("ShaderNodeTexImage")
tex.image = img
mat.node_tree.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])

col = bpy.data.collections.new("Export")
bpy.context.scene.collection.children.link(col)

mesh = bpy.data.meshes.new("proto_mesh")
mesh.from_pydata([(0,0,0), (1,0,0), (0,1,0)], [], [(0,1,2)])
mesh.materials.append(mat)
uv = mesh.uv_layers.new(name="UVMap")
uv.data[0].uv = (0, 0)
uv.data[1].uv = (1, 0)
uv.data[2].uv = (0, 1)

obj1 = bpy.data.objects.new("house_00/LOD0", mesh)
obj1.location = (10, 20, 5)
col.objects.link(obj1)

obj2 = bpy.data.objects.new("house_01/LOD0", mesh)
obj2.location = (-15, 30, 2)
col.objects.link(obj2)

bpy.ops.wm.save_as_mainfile(filepath=str(root / "inst.blend"))
''')
            subprocess.run([BLENDER, '-b', '--factory-startup', '--disable-autoexec', '--threads', '1',
                            '--python-exit-code', '2', '--python', str(script)], check=True, capture_output=True)
            command = [sys.executable, '-B', HERE/'village_export.py', '--blender', BLENDER,
                       '--source', root/'inst.blend', '--collection', 'Export',
                       '--output', root/'out', '--name', 'inst', '--axes', 'sandbox']
            res = subprocess.run(command, capture_output=True, text=True)
            self.assertEqual(res.returncode, 0, res.stdout + res.stderr)
            manifest = json.loads((root/'out/inst.manifest.json').read_text())
            self.assertIn('instances', manifest)
            self.assertEqual(len(manifest['instances']), 2)
            self.assertEqual(len(manifest['nodes']), 1)  # Prototype stored once!
            inst_gids = {inst['group_id'] for inst in manifest['instances']}
            self.assertEqual(inst_gids, {'house_00', 'house_01'})
            for inst in manifest['instances']:
                self.assertEqual(len(inst['transform']), 16)
                self.assertEqual(inst['prototype_id'], manifest['nodes'][0]['prototype_id'])



if __name__ == '__main__':
    unittest.main()
