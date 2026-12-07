"""Contract tests. Real Blender checks require explicit disposable-source paths.

Run with PYTHONDONTWRITEBYTECODE=1; temporary files live outside the repository.
"""
import copy
import importlib.util
import math
import os
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
import zipfile

HERE = Path(__file__).resolve().parent
SPEC = importlib.util.spec_from_file_location("asset_pipeline", HERE / "pipeline.py")
assert SPEC is not None and SPEC.loader is not None
pipeline = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(pipeline)
SCRATCH = Path(os.environ.get("ASSET_PIPELINE_TEST_TMP", Path.home() / "AppData/Local/hermes/cache/scratch"))
SCRATCH.mkdir(parents=True, exist_ok=True)


def triangle():
    return {
        "version": [0, 1], "id": "test",
        "meshes": [{"id": "mesh", "attributes": ["POSITION", "NORMAL", "TEXCOORD0"],
                    "vertices": [0, 0, 0, 0, 0, 1, 0, 1,
                                 1, 0, 0, 0, 0, 1, 1, 1,
                                 0, 1, 0, 0, 0, 1, 0, 0],
                    "parts": [{"id": "part", "type": "TRIANGLES", "indices": [0, 1, 2]}]}],
        "materials": [{"id": "paint", "diffuse": [0.2, 0.3, 0.4], "opacity": 1}],
        "nodes": [{"id": "object", "mesh": "mesh", "parts": [{"meshpartid": "part", "materialid": "paint"}]}],
    }


class SourceFolderNameTests(unittest.TestCase):
    def test_kind_and_slug_folders_are_lowercase_kebab(self):
        tracked = ["assets/source/boat/boat.blend", "assets/source/fish/scad/model.blend",
                   "assets/source/Birds/tern/a.blend", "assets/source/houses/barangay_house/b.blend",
                   "assets/source/houses/barangay-house/Textures/c.png", "tools/Other/x.py"]
        self.assertEqual(pipeline.misnamed_source_folders(tracked, "assets/source"), ["Birds", "barangay_house"])


class ModelValidationTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(dir=SCRATCH, prefix="asset-unit-")
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.model = triangle()

    def invalid(self, text=None):
        with self.assertRaises(pipeline.AssetError) as caught:
            pipeline.validate_model(self.model, self.root)
        if text:
            self.assertIn(text, str(caught.exception).lower())

    def test_valid_triangle_statistics_and_bounds(self):
        result = pipeline.validate_model(self.model, self.root)
        self.assertEqual((result["triangles"], result["vertices"], result["nodes"]), (1, 3, 1))
        self.assertEqual(result["bounds_m"], {"min": [0, 0, 0], "max": [1, 1, 0], "size": [1, 1, 0]})

    def test_reject_bad_version_empty_arrays_and_duplicate_ids(self):
        for key, value in [("version", [2, 0]), ("meshes", []), ("nodes", []), ("materials", [])]:
            with self.subTest(key=key):
                self.model = triangle()
                self.model[key] = value
                self.invalid()
        for key in ["meshes", "nodes", "materials"]:
            with self.subTest(duplicate=key):
                self.model = triangle()
                self.model[key].append(copy.deepcopy(self.model[key][0]))
                self.invalid("duplicate")

    def test_reject_nan_infinity_bad_stride_and_normals(self):
        for value in [math.nan, math.inf, "0", True]:
            with self.subTest(value=value):
                self.model = triangle()
                self.model["meshes"][0]["vertices"][0] = value
                self.invalid()
        self.model = triangle()
        self.model["meshes"][0]["vertices"].pop()
        self.invalid("stride")
        self.model = triangle()
        self.model["meshes"][0]["vertices"][3:6] = [0, 0, 0]
        self.invalid("normal")

    def test_reject_out_of_range_noninteger_and_nontriangle_indices(self):
        for indices in [[0, 1, 3], [0, 1, -1], [0, 1, True], [0, 1, 1.5], [0, 1], []]:
            with self.subTest(indices=indices):
                self.model = triangle()
                self.model["meshes"][0]["parts"][0]["indices"] = indices
                self.invalid()

    def test_reject_degenerate_triangles(self):
        self.model["meshes"][0]["parts"][0]["indices"] = [0, 0, 2]
        self.invalid("degenerate")

    def test_reject_unsupported_attributes_animation_and_node_transforms(self):
        for mutate in [lambda m: m["meshes"][0].update(attributes=["POSITION"]),
                       lambda m: m.update(animations=[{"id": "walk"}]),
                       lambda m: m["nodes"][0].update(translation=[1, 0, 0]),
                       lambda m: m["nodes"][0].update(children=[{}])]:
            self.model = triangle()
            mutate(self.model)
            self.invalid()

    def test_reject_broken_and_unreferenced_parts_materials_meshes(self):
        for mutate in [lambda m: m["nodes"][0]["parts"][0].update(materialid="missing"),
                       lambda m: m["nodes"][0]["parts"][0].update(meshpartid="missing"),
                       lambda m: m["nodes"][0].update(mesh="missing"),
                       lambda m: m["nodes"][0].update(parts=[]),
                       lambda m: m["materials"].append({"id": "unused", "diffuse": [1, 1, 1]})]:
            self.model = triangle()
            mutate(self.model)
            self.invalid()

    def test_reject_16bit_vertex_overflow(self):
        self.model["meshes"][0]["vertices"] *= 21846
        self.invalid("65535")

    def test_reject_missing_invalid_and_escaping_textures(self):
        for filename in ["missing.png", "../outside.png", "C:/outside.png", "textures\\bad.png", "/outside.png"]:
            self.model = triangle()
            self.model["materials"][0]["textures"] = [{"id": "tex", "filename": filename, "type": "DIFFUSE"}]
            self.invalid()
        (self.root / "broken.png").write_bytes(b"not a PNG")
        self.model["materials"][0]["textures"][0]["filename"] = "broken.png"
        self.invalid("png")

    def test_uv_quantization_is_binary_stable_and_bounded(self):
        for a, b in [(-0.345750034, -0.345750064), (0.81433498, 0.81433504),
                     (0.81154496, 0.81154507), (0.62450498, 0.62450504)]:
            self.assertEqual(pipeline.canonical_uv(a), pipeline.canonical_uv(b))
        for value in [-10, -0.3, 0, 0.123456, 1, 5.6789]:
            self.assertLessEqual(abs(pipeline.canonical_uv(value) - value), 1 / 8192)
        with self.assertRaises(pipeline.AssetError):
            pipeline.canonical_uv(math.nan)

    def test_png_crc_and_truncation_are_rejected(self):
        import struct
        import zlib
        def chunk(kind, data):
            return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data) & 0xffffffff)
        image = (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', 1, 1, 8, 2, 0, 0, 0)) +
                 chunk(b'IDAT', zlib.compress(b'\x00\xff\x00\x00')) + chunk(b'IEND', b''))
        path = self.root / 'pixel.png'
        path.write_bytes(image)
        self.assertEqual(pipeline.png_info(path), [1, 1])
        for broken in [image[:-1], image + b'x', image[:35] + b'bad-crc' + image[42:]]:
            path.write_bytes(broken)
            with self.assertRaises(pipeline.AssetError):
                pipeline.png_info(path)

    def test_reject_boolean_opacity(self):
        self.model['materials'][0]['opacity'] = True
        self.invalid('opacity')

    def test_path_and_identifier_policy(self):
        for value in ["../boat", "boat/name", "", "Boat", "boat name", "C:boat", "con", "fishing_boat"]:
            with self.subTest(value=value), self.assertRaises(pipeline.AssetError):
                pipeline.check_asset_id(value)
        self.assertEqual(pipeline.check_asset_id("fishing-boat-01"), "fishing-boat-01")


class BundleSafetyTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(dir=SCRATCH, prefix="asset-bundle-")
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)

    def test_export_rejects_missing_blender_source_and_existing_output(self):
        source = self.root / "source" / "boat.blend"
        source.parent.mkdir()
        source.write_bytes(b"not a blend")
        existing = self.root / "existing"
        existing.mkdir()
        for blender, src, output in [("missing-blender", source, self.root / "out"),
                                     (sys.executable, self.root / "missing.blend", self.root / "out"),
                                     (sys.executable, source, existing),
                                     (sys.executable, source, source.parent / "out")]:
            with self.subTest(output=output), self.assertRaises(pipeline.AssetError):
                pipeline.export_bundle(blender=blender, source=src, output=output,
                                       asset_id="boat", collections=["Boat"])
        self.assertEqual(source.read_bytes(), b"not a blend")
        self.assertEqual(list(existing.iterdir()), [])

    def test_json_rejects_duplicate_keys(self):
        path = self.root / "bad.json"
        path.write_text('{"version": [0,1], "version": [0,1]}', encoding="utf-8")
        with self.assertRaises(pipeline.AssetError):
            pipeline.read_json(path)


BLENDER = os.environ.get("ASSET_PIPELINE_BLENDER")
SOURCE = os.environ.get("ASSET_PIPELINE_SOURCE")


@unittest.skipUnless(BLENDER and SOURCE, "set explicit Blender and disposable source paths for real export tests")
class BlenderEndToEndTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        assert SOURCE is not None
        cls.temp = tempfile.TemporaryDirectory(dir=SCRATCH, prefix="asset-e2e-")
        cls.addClassCleanup(cls.temp.cleanup)
        cls.root = Path(cls.temp.name)
        cls.source_dir = cls.root / "input"
        shutil.copytree(Path(SOURCE).parent, cls.source_dir)
        cls.source = cls.source_dir / Path(SOURCE).name
        cls.before = {p.relative_to(cls.source_dir).as_posix(): pipeline.sha256(p)
                      for p in cls.source_dir.rglob("*") if p.is_file()}
        cls.collections = ["01 Hull", "02 Deck and benches", "03 Outriggers", "04 Canopy and poles",
                           "05 Rigging", "06 Side nets", "07 Boarding plank"]
        cls.bundle = cls.root / "boat"
        pipeline.export_bundle(blender=BLENDER, source=cls.source, output=cls.bundle,
                               asset_id="boat", collections=cls.collections, readme=cls.source_dir / "README.md")


    def test_real_export_preserves_source_selection_textures_scale_and_axes(self):
        manifest = pipeline.validate_bundle(self.bundle)
        self.assertEqual(manifest["selection"]["mesh_objects"], 169)
        self.assertEqual(len(manifest["objects"]), 169)
        self.assertEqual(len(manifest["textures"]), 7)
        self.assertFalse(any("Studio" in o["name"] for o in manifest["objects"]))
        self.assertGreater(manifest["statistics"]["triangles"], 1000)
        self.assertEqual(manifest["coordinates"]["mapping"], ["y", "z", "x"])
        self.assertEqual(manifest["coordinates"]["metres_per_blender_unit"], 1.0)
        for runtime_axis, source_axis in enumerate([1, 2, 0]):
            self.assertAlmostEqual(manifest["statistics"]["bounds_m"]["size"][runtime_axis],
                                   manifest["source_bounds_m"]["size"][source_axis], places=4)
        after = {p.relative_to(self.source_dir).as_posix(): pipeline.sha256(p)
                 for p in self.source_dir.rglob("*") if p.is_file()}
        self.assertEqual(self.before, after)
        self.assertEqual(pipeline.sha256(self.source), pipeline.sha256(self.bundle / "source/asset.blend"))

    def test_clean_rerun_is_byte_reproducible_and_packaging_is_portable(self):
        second = self.root / "boat-second"
        pipeline.export_bundle(blender=BLENDER, source=self.source, output=second,
                               asset_id="boat", collections=self.collections, readme=self.source_dir / "README.md")
        files = lambda r: {p.relative_to(r).as_posix(): pipeline.sha256(p) for p in r.rglob("*") if p.is_file()}
        self.assertEqual(files(self.bundle), files(second))
        with self.assertRaises(pipeline.AssetError):
            pipeline.package_bundle(self.bundle, self.root / "blocked.zip")
        a, b = self.root / "a.zip", self.root / "b.zip"
        pipeline.package_bundle(self.bundle, a, allow_unverified_license=True)
        pipeline.package_bundle(second, b, allow_unverified_license=True)
        self.assertEqual(pipeline.sha256(a), pipeline.sha256(b))
        unpacked = self.root / "unpacked"
        with zipfile.ZipFile(a) as archive:
            self.assertIsNone(archive.testzip())
            self.assertNotIn("mariana.jar", archive.namelist())
            archive.extractall(unpacked)
        self.assertEqual(files(self.bundle), files(unpacked))
        pipeline.validate_bundle(unpacked)

    def test_tampered_missing_unlisted_and_escaping_files_fail(self):
        altered = self.root / "altered"
        shutil.copytree(self.bundle, altered)
        runtime = altered / "runtime/boat.g3dj"
        runtime.write_bytes(runtime.read_bytes() + b" ")
        with self.assertRaises(pipeline.AssetError):
            pipeline.validate_bundle(altered)
        shutil.copyfile(self.bundle / "runtime/boat.g3dj", runtime)
        tex = next((altered / "runtime/textures").glob("*.png"))
        saved = tex.read_bytes()
        tex.unlink()
        with self.assertRaises(pipeline.AssetError):
            pipeline.validate_bundle(altered)
        tex.write_bytes(saved)
        (altered / "unexpected.txt").write_text("stray")
        with self.assertRaises(pipeline.AssetError):
            pipeline.validate_bundle(altered)
        (altered / "unexpected.txt").unlink()
        data = pipeline.read_json(altered / "manifest.json")
        data["files"]["../escape"] = "0" * 64
        pipeline.write_json(altered / "manifest.json", data)
        with self.assertRaises(pipeline.AssetError):
            pipeline.validate_bundle(altered)

    def test_actual_libgdx_parser_and_png_decode_without_opengl(self):
        jar = os.environ.get("ASSET_PIPELINE_GDX_JAR")
        if not jar:
            self.skipTest("set ASSET_PIPELINE_GDX_JAR to exercise the installed game dependency")
        result = pipeline.probe_libgdx(self.bundle, jar=jar, work_dir=self.root / "java-probe")
        self.assertEqual(result["textures"], 7)
        self.assertEqual(result["nodes"], 169)
        self.assertEqual(result["triangles"], pipeline.validate_bundle(self.bundle)["statistics"]["triangles"])
        self.assertEqual(result["scope"], "ModelData and PNG decode only; no OpenGL or game integration")

    def test_malformed_metadata_is_a_controlled_validation_error(self):
        altered = self.root / "bad-metadata"
        shutil.copytree(self.bundle, altered)
        original = pipeline.read_json(altered / "manifest.json")
        for key, value in [("objects", [None]), ("textures", [None]), ("coordinates", None),
                           ("selection", None), ("materials", []), ("source_bounds_m", [])]:
            with self.subTest(key=key):
                manifest = copy.deepcopy(original)
                manifest[key] = value
                pipeline.write_json(altered / "manifest.json", manifest)
                with self.assertRaises(pipeline.AssetError):
                    pipeline.validate_bundle(altered)

    def test_invalid_collection_fails_without_publishing_partial_output(self):
        output = self.root / "bad-collection"
        with self.assertRaises(pipeline.AssetError):
            pipeline.export_bundle(blender=BLENDER, source=self.source, output=output,
                                   asset_id="boat", collections=["NO SUCH COLLECTION"])
        self.assertFalse(output.exists())


@unittest.skipUnless(BLENDER, "set ASSET_PIPELINE_BLENDER for generated Blender fixtures")
class SyntheticBlenderTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(dir=SCRATCH, prefix="asset-synthetic-")
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)

    def fixture(self, variant):
        destination = self.root / variant / "fixture.blend"
        destination.parent.mkdir()
        # Source coordinates/expected transforms below are analytically known.
        script = '''
import bpy, math, sys
from pathlib import Path
path, variant = sys.argv[sys.argv.index('--')+1:]
bpy.ops.object.select_all(action='SELECT')
bpy.ops.object.delete(use_global=False)
collection = bpy.data.collections.new('Asset')
bpy.context.scene.collection.children.link(collection)
mesh = bpy.data.meshes.new('triangle')
if variant == 'chunk':
    vertices = [(x, y, 0) for i in range(21846) for x, y in [(i*3, 0), (i*3+1, 0), (i*3, 1)]]
    mesh.from_pydata(vertices, [], [(i, i+1, i+2) for i in range(0,len(vertices),3)])
else:
    mesh.from_pydata([(0,0,0),(2,0,0),(0,1,0)], [], [(0,1,2)])
obj = bpy.data.objects.new('Test triangle', mesh)
collection.objects.link(obj)
uv = mesh.uv_layers.new(name='UVMap')
for i, entry in enumerate(uv.data): entry.uv = [(0,0),(1,0),(0,1)][i%3]
mat = bpy.data.materials.new('Paint')
mat.use_nodes = True
mesh.materials.append(mat)
shader = mat.node_tree.nodes.get('Principled BSDF')
if variant == 'transform':
    parent = bpy.data.objects.new('Parent', None)
    collection.objects.link(parent)
    parent.location = (10,20,30)
    obj.parent = parent
    obj.scale = (-2,3,4)
    obj.rotation_euler.z = math.pi/2
    bpy.context.scene.unit_settings.scale_length = 0.1
if variant == 'modifier':
    modifier = obj.modifiers.new('Split triangles', 'SUBSURF')
    modifier.levels = 1
if variant == 'missing-uv': mesh.uv_layers.remove(uv)
if variant == 'transparent': shader.inputs['Alpha'].default_value = 0.5
if variant == 'animated':
    obj.keyframe_insert(data_path='location', frame=1)
    obj.location.x = 1
    obj.keyframe_insert(data_path='location', frame=2)
if variant == 'hidden': obj.hide_render = True
if variant == 'shader':
    noise = mat.node_tree.nodes.new('ShaderNodeTexNoise')
    mat.node_tree.links.new(noise.outputs['Color'], shader.inputs['Base Color'])
if variant == 'curve':
    curve = bpy.data.curves.new('Unsupported', 'CURVE')
    collection.objects.link(bpy.data.objects.new('Unsupported curve', curve))
if variant == 'missing-image':
    image = bpy.data.images.new('Missing', width=1, height=1)
    image.source = 'FILE'
    image.filepath = '//textures/missing.png'
    tex = mat.node_tree.nodes.new('ShaderNodeTexImage')
    tex.image = image
    mat.node_tree.links.new(tex.outputs['Color'], shader.inputs['Base Color'])
bpy.ops.wm.save_as_mainfile(filepath=path)
'''
        script_path = destination.parent / "make_fixture.py"
        script_path.write_text(script, encoding="utf-8")
        pipeline.run_tool([BLENDER, "--background", "--factory-startup", "--disable-autoexec",
                           "--python-exit-code", "2", "--python", script_path, "--", destination, variant], cwd=self.root)
        return destination

    def export(self, source, name="output"):
        return pipeline.export_bundle(blender=BLENDER, source=source, output=self.root / name,
                                      asset_id="fixture", collections=["Asset"])

    def test_parent_mirrored_nonuniform_transform_metres_normals_uv_and_winding(self):
        manifest = self.export(self.fixture("transform"))
        self.assertAlmostEqual(manifest["coordinates"]["metres_per_blender_unit"], 0.1, places=7)
        for a,b in zip(manifest["objects"][0]["runtime_bounds_m"]["size"], [0.4,0,0.3]):
            self.assertAlmostEqual(a,b,places=5)
        model = pipeline.read_json(self.root / "output/runtime/fixture.g3dj")
        data = model["meshes"][0]["vertices"]
        positions = [data[i:i+3] for i in range(0,len(data),8)]
        for actual, expected in zip(positions, [[2,3,1],[2,3,0.7],[1.6,3,1]]):
            for a, b in zip(actual, expected): self.assertAlmostEqual(a,b,places=5)
        for i in range(0,len(data),8):
            for a,b in zip(data[i+3:i+6],[0,1,0]): self.assertAlmostEqual(a,b,places=6)
        self.assertEqual([data[i+6:i+8] for i in range(0,len(data),8)], [[0,1],[0,0],[1,1]])
        a,b,c = positions
        u,v = [b[i]-a[i] for i in range(3)], [c[i]-a[i] for i in range(3)]
        self.assertGreater(u[2]*v[0]-u[0]*v[2],0)  # cross-product +Y, matches normal

    def test_evaluated_modifiers_are_exported_not_original_mesh(self):
        manifest = self.export(self.fixture("modifier"))
        self.assertGreater(manifest["statistics"]["triangles"], 1)
        self.assertEqual(manifest["objects"][0]["modifiers"], ["SUBSURF"])

    def test_16bit_chunking_and_real_unsigned_index_parser(self):
        manifest = self.export(self.fixture("chunk"))
        self.assertEqual(manifest["statistics"]["triangles"],21846)
        self.assertEqual(manifest["statistics"]["nodes"],2)
        self.assertEqual(len(manifest["objects"][0]["nodes"]),2)
        model = pipeline.read_json(self.root / "output/runtime/fixture.g3dj")
        self.assertEqual(len(model["meshes"][0]["vertices"])//8,65535)
        self.assertEqual(len(model["meshes"][1]["vertices"])//8,3)
        jar = os.environ.get("ASSET_PIPELINE_GDX_JAR")
        if jar:
            result = pipeline.probe_libgdx(self.root / "output", jar=jar, work_dir=self.root / "java")
            self.assertEqual(result["triangles"],21846)

    def test_unsupported_content_is_rejected_without_partial_outputs(self):
        for variant in ["missing-uv", "transparent", "animated", "hidden", "shader", "curve", "missing-image"]:
            with self.subTest(variant=variant):
                source = self.fixture(variant)
                with self.assertRaises(pipeline.AssetError):
                    self.export(source, name="rejected-"+variant)
                self.assertFalse((self.root / ("rejected-"+variant)).exists())
                self.assertEqual(list(self.root.glob(".fixture-export-*")), [])


if __name__ == "__main__":
    unittest.main(verbosity=2)
