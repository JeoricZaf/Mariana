"""Synthetic G3DJ coverage for the exported-mesh z-fighting gate."""
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

from check_zfight import check_model

CHECKER = Path(__file__).with_name("check_zfight.py")


def model(nodes, indices=(0, 1, 2)):
    return {
        "id": "fixture",
        "meshes": [{
            "id": "mesh",
            "attributes": ["NORMAL", "POSITION", "TEXCOORD0"],
            "vertices": [0, 0, 1, 0, 0, 0, 0, 0,
                         0, 0, 1, 1, 0, 0, 1, 0,
                         0, 0, 1, 0, 1, 0, 0, 1],
            "parts": [{"id": "tile", "type": "TRIANGLES", "indices": list(indices)}],
        }],
        "nodes": nodes,
    }


def node(name, **transform):
    return {"id": name, "parts": [{"meshpartid": "tile"}], **transform}


class ZFightTests(unittest.TestCase):
    def run_cli(self, model_data):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "tiles.g3dj"
            path.write_text(json.dumps(model_data), encoding="utf-8")
            return subprocess.run([sys.executable, str(CHECKER), str(path)],
                                  capture_output=True, text=True)

    def test_cli_rejects_near_coplanar_overlap_with_world_coordinates(self):
        nested = {"id": "parent", "translation": [2, 1, 1],
                  "children": [node("tile A"), node("tile B", translation=[.25, .25, .00005])]}
        result = self.run_cli(model([nested]))
        self.assertEqual(result.returncode, 1)
        for expected in ("tiles.g3dj", "tile A [mesh] / tile B [mesh]", "1 triangle pairs",
                         "overlap 0.12500000 m^2", "0.0000500", "(2.416667, 1.416667, 1.000000)"):
            self.assertIn(expected, result.stderr)

    def test_cli_passes_edge_contacts_and_parallel_separated_faces(self):
        result = self.run_cli(model([node("tile A"), node("edge", translation=[1, 0, 0]),
                                     node("layer", translation=[0, 0, .005])]))
        self.assertEqual(result.returncode, 0, result.stderr)

    def test_duplicate_triangles_inside_one_mesh_fail(self):
        self.assertEqual(check_model(model([node("tile")], (0, 1, 2, 0, 1, 2)))[0][1][0], 1)

    def test_intersecting_planes_and_opposite_normals_pass(self):
        rotated = node("rotated", rotation=[0.7071067811865476, 0, 0, 0.7071067811865476])
        self.assertFalse(check_model(model([node("flat"), rotated])))
        self.assertFalse(check_model(model([node("tile")], (0, 1, 2, 0, 2, 1))))

    def test_only_the_house_tv_feeds_are_exclusive(self):
        feeds = model([node("TV_News"), node("TV_Weather")])
        self.assertTrue(check_model(feeds))
        feeds["id"] = "barangay-house"
        self.assertFalse(check_model(feeds))
        feeds["nodes"].append(node("TV_Glass"))
        self.assertEqual(len(check_model(feeds)), 2)


if __name__ == "__main__":
    unittest.main()
