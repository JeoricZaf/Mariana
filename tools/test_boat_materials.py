"""Boat-only resource contract; no display, Blender or image dependencies."""
import hashlib
import json
from pathlib import Path
import struct
import unittest

if __package__:
    from .asset_pipeline.village_import import VillageReader
else:
    from asset_pipeline.village_import import VillageReader

ROOT = Path(__file__).resolve().parents[1]
BOAT = ROOT / 'src/main/resources/models/boat'


def geometry_digest(model):
    """UVs/materials may change; positions, normals, topology and nodes may not."""
    h = hashlib.sha256()
    for mesh in model['meshes']:
        h.update(json.dumps({k: v for k, v in mesh.items() if k != 'vertices'}, sort_keys=True).encode())
        for i in range(0, len(mesh['vertices']), 8):
            h.update(struct.pack('<6d', *mesh['vertices'][i:i + 6]))
    h.update(json.dumps(model['nodes'], sort_keys=True).encode())
    return h.hexdigest()


class BoatMaterialTests(unittest.TestCase):
    def test_complete_mapped_material_set_preserves_geometry(self):
        with (BOAT / 'boat.g3db').open('rb') as stream:
            model = VillageReader(stream).value(stream.read(1))
            self.assertFalse(stream.read(1))
        for mesh in model['meshes']:
            mesh['vertices'] = mesh['vertices'].tolist()
            for part in mesh['parts']:
                part['indices'] = part['indices'].tolist()
        self.assertTrue((BOAT / 'materials.json').is_file(), 'Missing boat material/UV recipe')
        recipes = json.loads((BOAT / 'materials.json').read_text())
        self.assertEqual(recipes['geometry_sha256'], 'fb6895880af0d1c788759101429e281d7149f30a8f8becf5f5d5a4f744fb90ad')
        self.assertEqual(geometry_digest(model), 'a52da988d479c4a28bcd723741420de6d9fca58e48da5a028f79d260b7238a5c')
        self.assertEqual(len(model['nodes']), 158)
        self.assertEqual(len(model['materials']), 11)
        self.assertEqual(len(recipes['objects']), 158)
        floor_charts = [c for c in recipes['charts'] if c['name'].startswith('Cockpit floor plank')]
        self.assertEqual(len(floor_charts), 33, 'Floor planks need top, side and end charts')
        self.assertTrue(all(c['mode'] == 'planar' for c in floor_charts))
        self.assertTrue(any(c['metres'][0] > 7.6 for c in floor_charts), 'Floor grain must use actual member length')
        for material in model['materials']:
            self.assertEqual(material['diffuse'], [1, 1, 1])
            self.assertEqual(material['specular'], [0, 0, 0] if material['id'] != 'material_002' else [.08, .085, .09])
            self.assertEqual(len(material['textures']), 1)
            self.assertEqual(material['textures'][0]['type'], 'DIFFUSE')
            image = BOAT / material['textures'][0]['filename']
            self.assertEqual(hashlib.sha256(image.read_bytes()).hexdigest(), recipes['atlas_sha256'])
            self.assertEqual(struct.unpack('>II', image.read_bytes()[16:24]), (4096, 2048))
        self.assertEqual({p.name for p in (BOAT / 'textures').glob('*.png')}, {'working-bangka-albedo.png'})
        self.assertEqual(len(recipes['charts']), len({c['id'] for c in recipes['charts']}))
        for mesh in model['meshes']:
            for i in range(0, len(mesh['vertices']), 8):
                self.assertTrue(all(0 < uv < 1 for uv in mesh['vertices'][i + 6:i + 8]))
        self.assertTrue((BOAT / 'TEXTURE_SOURCES.md').is_file())
        self.assertTrue((ROOT / 'src/main/resources/META-INF/licenses/boat-wood-CC0.txt').is_file())

    def test_atlas_gutters_do_not_overlap_and_donor_is_preserved(self):
        recipes = json.loads((BOAT / 'materials.json').read_text())
        boxes = []
        padding = recipes['padding_px']
        for chart in recipes['charts']:
            x, y = chart['origin']
            w, h = chart['size']
            box = x-padding, y-padding, x+w+padding, y+h+padding
            self.assertTrue(0 <= box[0] < box[2] <= 4096)
            self.assertTrue(0 <= box[1] < box[3] <= 2048)
            for other in boxes:
                self.assertFalse(box[0] < other[2] and other[0] < box[2]
                                 and box[1] < other[3] and other[1] < box[3], chart['id'])
            boxes.append(box)
        donor = ROOT / 'third-party-sources/boat-materials/wood_planks_grey_diff_2k.jpg'
        self.assertEqual(hashlib.sha256(donor.read_bytes()).hexdigest(), recipes['donor_sha256'])
        license_file = ROOT / 'third-party-licenses/boat-wood-CC0.txt'
        self.assertEqual(license_file.read_bytes(), (ROOT / 'src/main/resources/META-INF/licenses/boat-wood-CC0.txt').read_bytes())


if __name__ == '__main__':
    unittest.main()
