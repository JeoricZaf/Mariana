"""Smoke checks for adjust.py on a tiny generated rig.

Run: ASSET_PIPELINE_BLENDER=<blender.exe> python -m unittest tools/asset_pipeline/animation/test_adjust.py
"""
import json
import os
from pathlib import Path
import subprocess
import tempfile
import textwrap
import unittest


HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
BLENDER = os.environ.get("ASSET_PIPELINE_BLENDER")

FIXTURE = textwrap.dedent("""
    import sys
    import bpy
    from mathutils import Euler

    bpy.ops.wm.read_factory_settings(use_empty=True)
    data = bpy.data.armatures.new("rig")
    rig = bpy.data.objects.new("rig", data)
    bpy.context.scene.collection.objects.link(rig)
    bpy.context.view_layer.objects.active = rig
    bpy.ops.object.mode_set(mode="EDIT")
    forearm = data.edit_bones.new("lowerarm")
    forearm.head, forearm.tail = (0, 0, 0), (0, 0, 1)
    hand = data.edit_bones.new("hand")
    hand.head, hand.tail, hand.parent = (0, 0, 1), (0, 0, 1.5), forearm
    bpy.ops.object.mode_set(mode="OBJECT")

    def action(name, poses):
        rig.animation_data_create().action = bpy.data.actions.new(name)
        rig.animation_data.action.use_fake_user = True
        for frame in (0, 10):
            for bone in rig.pose.bones:
                bone.rotation_mode = "QUATERNION"
                bone.rotation_quaternion = Euler(poses.get(bone.name, (0, 0, 0))).to_quaternion()
                bone.keyframe_insert("rotation_quaternion", frame=frame, group=bone.name)
        rig.animation_data.action = None

    action("base", {})
    action("wave", {"hand": (1.3963, 0, 0), "lowerarm": (0, 0, 0.5)})
    bpy.ops.wm.save_as_mainfile(filepath=sys.argv[-1])
""")

PROBE = textwrap.dedent("""
    import json
    import math
    import sys
    import bpy

    rig = bpy.data.objects["rig"]
    action = bpy.data.actions["waved"]
    slots = [slot for slot in action.slots if slot.target_id_type == "OBJECT"]
    rig.animation_data.action = action
    rig.animation_data.action_slot = slots[0]
    samples = {}
    for frame in (0, 5, 10):
        bpy.context.scene.frame_set(frame)
        samples[frame] = {name: math.degrees(rig.pose.bones[name].rotation_quaternion.angle)
                          for name in ("lowerarm", "hand")}
    print("PROBE " + json.dumps({
        "fake_user": action.use_fake_user,
        "slots": len(slots),
        "range": list(action.frame_range),
        "samples": samples,
    }))
""")

SPEC = {
    "fps": 10,
    "required_bones": ["lowerarm"],
    "wrist_limits": [{"hand": "hand", "forearm": "lowerarm", "max_degrees": 30}],
    "clips": {
        "waved": {
            "duration": 1.0,
            "base": "base",
            "layers": [{"action": "wave", "bones": ["hand"]}],
            "offsets": [{"bone": "lowerarm", "rotation_deg": [0, 0, 10], "window": [0.25, 0.5, 0.5, 0.75]}],
        }
    },
}


@unittest.skipUnless(BLENDER, "set ASSET_PIPELINE_BLENDER to run the clip adjustment smoke check")
class AdjustSmokeTests(unittest.TestCase):
    def setUp(self):
        build = ROOT / "build"
        build.mkdir(exist_ok=True)
        temp = tempfile.TemporaryDirectory(dir=build, prefix="adjust-smoke-")
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.assembled = self.root / "assembled.blend"
        self.blender(None, FIXTURE, str(self.assembled))

    def blender(self, blend, script, *args, check=True):
        path = self.root / f"script-{len(list(self.root.glob('script-*')))}.py"
        path.write_text(script, encoding="utf-8")
        command = [BLENDER, "--background", "--factory-startup"]
        command += [str(blend)] if blend else []
        command += ["--python-exit-code", "1", "--python", str(path), "--", *args]
        result = subprocess.run(command, capture_output=True, text=True)
        if check and result.returncode:
            self.fail(result.stdout[-2000:] + result.stderr[-2000:])
        return result

    def adjust(self, spec):
        spec_path = self.root / "adjustments.json"
        spec_path.write_text(json.dumps(spec), encoding="utf-8")
        out = self.root / "adjusted.blend"
        command = [BLENDER, "--background", "--factory-startup", str(self.assembled),
                   "--python-exit-code", "1", "--python", str(HERE / "adjust.py"),
                   "--", "--spec", str(spec_path), "--out", str(out)]
        return subprocess.run(command, capture_output=True, text=True), out

    def test_layers_offsets_and_wrist_limit_bake_into_a_saved_action(self):
        result, out = self.adjust(SPEC)
        self.assertEqual(result.returncode, 0, result.stdout[-2000:] + result.stderr[-2000:])
        probe = self.blender(out, PROBE)
        line = next(line for line in probe.stdout.splitlines() if line.startswith("PROBE "))
        report = json.loads(line[len("PROBE "):])
        self.assertTrue(report["fake_user"])
        self.assertEqual(report["slots"], 1)
        self.assertEqual(report["range"], [0.0, 10.0])
        samples = report["samples"]
        # The layer bends the hand 80 degrees; the wrist limit caps the swing at 30.
        for frame in ("0", "5", "10"):
            self.assertAlmostEqual(samples[frame]["hand"], 30, delta=0.5)
        # The forearm follows the base outside the window and peaks at the offset.
        self.assertAlmostEqual(samples["0"]["lowerarm"], 0, delta=0.01)
        self.assertAlmostEqual(samples["5"]["lowerarm"], 10, delta=0.01)
        self.assertAlmostEqual(samples["10"]["lowerarm"], 0, delta=0.01)

    def test_invalid_window_fails_without_writing_output(self):
        spec = json.loads(json.dumps(SPEC))
        spec["clips"]["waved"]["offsets"][0]["window"] = [0.5, 0.25, 0.6, 0.8]
        result, out = self.adjust(spec)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Expected [start, full, release, end]", result.stdout + result.stderr)
        self.assertFalse(out.exists())


if __name__ == "__main__":
    unittest.main()
