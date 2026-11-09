"""Integration contract for the project-local edited boat, opt-in Blender test."""
import os
import json
from tools.boat_materials import geometry_digest, GEOMETRY
from pathlib import Path
import shutil
import tempfile
import unittest
import pipeline

ROOT = Path(__file__).resolve().parents[2]
BLENDER = os.environ.get('ASSET_PIPELINE_BLENDER')

@unittest.skipUnless(BLENDER, 'set ASSET_PIPELINE_BLENDER for the real full-rig export')
class FullRigBoatTests(unittest.TestCase):
    def test_project_source_exports_approved_geometry_and_packed_textures(self):
        scratch = ROOT / 'build/verification/2026-11-09-boat-review'
        scratch.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=scratch, prefix='full-rig-test-') as tmp:
            root = Path(tmp)
            source = root / 'input/boat.blend'
            source.parent.mkdir()
            original = ROOT / 'assets/source/boat'
            shutil.copyfile(original / 'boat.blend', source)
            shutil.copytree(original / 'originals/textures', source.parent / 'originals/textures')
            bundle = root / 'export'
            result = pipeline.export_bundle(blender=BLENDER, source=source, output=bundle,
                asset_id='boat', collections=['01 Hull','02 Deck and benches','03 Outriggers',
                    '04 Canopy and poles','05 Rigging','06 Side nets','07 Boarding plank'])
            names = {obj['name'] for obj in result['objects']}
            self.assertEqual(len(names), 158)
            self.assertTrue({'Hull - open editable quad shell', 'Canopy - editable draped fabric grid',
                'Aft mast foot binding'}.issubset(names))
            self.assertTrue({'Aft rigging pole', 'Forward rigging pole', 'Upper ridge lifeline'}.isdisjoint(names))
            self.assertFalse(any('studio' in name.lower() for name in names))
            self.assertEqual(len(result['textures']), 7)
            model = json.loads((bundle / 'runtime/boat.g3dj').read_text())
            self.assertEqual(geometry_digest(model), GEOMETRY)
            self.assertEqual(pipeline.sha256(source), pipeline.sha256(bundle / 'source/asset.blend'))
