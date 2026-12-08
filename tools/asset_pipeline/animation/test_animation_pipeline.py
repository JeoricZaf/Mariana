"""Fast character animation checks that run without Blender."""
from array import array
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

from tools import verify_character
from tools.asset_pipeline.animation.invariants import category_assertions, rigid_violations, stance_seam
from tools.asset_pipeline.animation.make_profile import LIMB_SEGMENTS, PALM_LANDMARKS, PROBE_BONES
from tools.asset_pipeline.g3db_animation import read_animation_model
from tools.asset_pipeline.village_export import ub_write


class AnimationPipelineTests(unittest.TestCase):
    def setUp(self):
        build = verify_character.ROOT / "build"
        build.mkdir(exist_ok=True)
        scratch = tempfile.TemporaryDirectory(dir=build)
        self.addCleanup(scratch.cleanup)
        self.work = Path(scratch.name)

    def test_profile_cli_defaults_and_category(self):
        names = {*LIMB_SEGMENTS, *PROBE_BONES, "jaw",
                 *(marker for markers in PALM_LANDMARKS.values() for marker in markers)}
        bones = {name: {"head": [0, 0, 0]} for name in names}
        inspection = self.work / "inspection.json"
        inspection.write_text(json.dumps([{"armatures": [{"bones": bones}]}] * 2), encoding="utf8")
        profile = self.work / "rig_profile.json"
        command = [sys.executable, str(verify_character.SCRIPTS / "make_profile.py"),
                   "--inspection", str(inspection), "--clip-name", "test-clip", "--out", str(profile)]
        subprocess.run(command, check=True)
        doc = json.loads(profile.read_text(encoding="utf8"))
        self.assertEqual(doc["clip_category"], "idle")
        self.assertEqual(set(doc["alignment"]["segment_alignment"]),
                         {"upperarm_l", "upperarm_r", "lowerarm_l", "lowerarm_r",
                          "thigh_l", "thigh_r", "calf_l", "calf_r"})
        self.assertEqual(doc["alignment"]["palm_landmarks"], PALM_LANDMARKS)
        self.assertEqual(doc["alignment"]["wrist_max_local_degrees"], 48.0)
        self.assertGreaterEqual(doc["alignment"]["elbow_min_flexion_degrees"], 8)
        self.assertEqual(doc["face_bone_blocklist"], ["jaw"])
        for category in ("turn", "walk", "sit", "crouch", "gesture"):
            subprocess.run([*command, "--category", category], check=True)
            self.assertEqual(json.loads(profile.read_text(encoding="utf8"))["clip_category"], category)
        self.assertEqual(subprocess.run([*command, "--category", "slide"], capture_output=True).returncode, 2)

    def test_rigid_limits_apply_to_scale_and_translation_vector(self):
        self.assertEqual(rigid_violations((1.001, .999, 1), (.0001, 0, 0)), {})
        self.assertEqual(rigid_violations((1, 1, 1), (.05, 0, 0), allow_translation=True), {})
        self.assertEqual(set(rigid_violations((1, -1, 1), (.00009, .00009, 0))),
                         {"scale_error", "translation_drift_m"})
        self.assertEqual(rigid_violations((1, 1, 1), (0, 0, float("nan")))["translation_drift_m"],
                         "non-finite")

    def test_idle_category_checks_synchronized_poses(self):
        knees = {"l": [2, 22], "r": [14, 10]}
        elbows = {"l": [8, 65], "r": [10, 60]}
        splay = {"thigh_l": [8, -10], "calf_l": [5, 7]}
        self.assertTrue(all(category_assertions("idle", knees, elbows, splay, {}).values()))
        knees["r"] = [22, 2]
        elbows["r"][0] = 7
        splay["calf_l"][0] = 9
        report = category_assertions("idle", knees, elbows, splay, {})
        self.assertTrue(report["idle_knee_bend"])
        for name in ("idle_knee_symmetry", "idle_elbow_bend", "idle_leg_splay"):
            self.assertFalse(report[name])

    def test_walk_and_turn_limits_and_legacy_fallback(self):
        knees, elbows, wrists = {"l": [-5], "r": [45]}, {"l": [6], "r": [60]}, {"l": 50, "r": 45}
        for category in ("walk", "turn"):
            self.assertTrue(all(category_assertions(category, knees, elbows, {}, wrists).values()))
        knees["l"][0], elbows["l"][0], wrists["l"] = -5.5, 0, 50.1
        self.assertFalse(any(category_assertions("walk", knees, elbows, {}, wrists).values()))
        self.assertEqual(category_assertions(None, {}, {}, {}, {}), {})
        with self.assertRaisesRegex(ValueError, "clip_category"):
            category_assertions("slide", {}, {}, {}, {})

    def test_stand_seams_check_both_endpoints_and_feet(self):
        reference = ({"l": (1, 0), "r": (-1, 0)}, {"calf_l": 2, "calf_r": 0})
        report = stance_seam({
            "start": ({"l": (1, .15), "r": (-1, 0)}, {"calf_l": -3, "calf_r": 0}),
            "end": ({"l": (1, 0), "r": (-1.1, .13)}, {"calf_l": 2, "calf_r": 5.1}),
        }, reference)
        self.assertTrue(report["start"]["pass"])
        self.assertFalse(report["end"]["pass"])
        self.assertGreater(report["end"]["foot_xy_delta_m"]["r"], .15)
        self.assertEqual(report["end"]["leg_splay_delta_degrees"]["calf_r"], 5.1)

    def write_g3db(self, path, bad=False):
        doc = {
            "meshes": [{"vertices": array("f", [1.5, -2, 3]), "indices": array("H", [0, 2, 1])}],
            "nodes": [{"id": "Root", "children": [{"id": "pelvis"}, {"id": "jaw"},
                       {"id": "thigh_l", "translation": [0.1, 0, 0]}]}],
            "animations": [{"id": "stand", "bones": [
                {"boneId": "pelvis", "keyframes": [{"keytime": 0, "translation": [0, 0.04, 0]}]},
                {"boneId": "thigh_l", "keyframes": [{"keytime": 0, "translation": [.1002 if bad else .1, 0, 0],
                                                    "scale": [1, 1.05 if bad else 1, 1]}]},
            ]}],
        }
        if bad:
            doc["animations"][0]["bones"].append({"boneId": "jaw", "keyframes": [{"keytime": 0}]})
        with path.open("wb") as stream:
            ub_write(stream, doc)

    def test_g3db_audits_bind_local_transforms_and_face_tracks(self):
        model = self.work / "fixture.g3db"
        self.write_g3db(model, bad=True)
        findings = verify_character.runtime_audit(read_animation_model(model))["failures"]
        self.assertEqual(set(findings["stand/thigh_l"]), {"scale_error", "translation_drift_m"})
        self.assertEqual(findings["stand/jaw"], {"facial_track": True})
        self.assertNotIn("stand/pelvis", findings)

    def test_runtime_cli_audits_every_character_and_returns_failure_status(self):
        runtime = self.work / "runtime"
        runtime.mkdir()
        self.write_g3db(runtime / "good.g3db")
        self.write_g3db(runtime / "bad.g3db", bad=True)
        with patch.object(verify_character, "RUNTIME", runtime), patch.object(verify_character, "OUTPUT", self.work):
            self.assertEqual(verify_character.main(["--all-g3db"]), 2)
            self.assertEqual(json.loads((self.work / "good/audit.json").read_text())["status"], "PASS")
            self.assertEqual(json.loads((self.work / "bad/audit.json").read_text())["status"], "FAIL")

    def test_slug_cli_checks_required_args_and_output_path(self):
        command = [sys.executable, str(verify_character.ROOT / "tools/verify_character.py")]
        for args in (["--slug", "../escape"], ["--slug", "vincent"], ["--all-g3db", "--render"]):
            self.assertEqual(subprocess.run([*command, *args], capture_output=True).returncode, 2)

    def test_seat_schema_checks_current_and_older_metadata(self):
        legacy = {"bindHeight_m": 1.7, "standingHeight_m": 1.6, "seatY_m": .42}
        self.assertEqual(verify_character.seat_issues(legacy, "fisherman-ashore"), [])
        seat = {"slug": "vincent", "units": "m", "bindHeight": 1.7, "standingHeight": 1.6,
                "seatY": .42, "contacts": {"sitting-idle": {"seatY": {
                    "median": .42, "range": [.41, .43], "samples": 5}}}}
        self.assertEqual(verify_character.seat_issues(seat, "vincent"), [])
        seat["contacts"]["sitting-idle"]["seatY"]["range"] = [.39, .40]
        self.assertIn("contacts.sitting-idle.seatY.median must be inside its range",
                      verify_character.seat_issues(seat, "vincent"))


if __name__ == "__main__":
    unittest.main()
