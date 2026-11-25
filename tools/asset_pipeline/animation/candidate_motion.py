"""Measure how much each candidate clip moves, to help pick one.

Run: blender --background --python candidate_motion.py -- --out candidate_motion.json clip1.glb clip2.glb ...
"""
import argparse
import json
import math
import sys
from pathlib import Path

import bpy

sys.path.insert(0, str(Path(__file__).resolve().parent))
from retarget import load_asset, motion_action

NAMES = ["root", "pelvis", "head", "upperarm_l", "upperarm_r",
         "lowerarm_l", "lowerarm_r", "hand_l", "hand_r", "foot_l", "foot_r"]


def measure(path, fps):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.fps = fps
    load_asset(path)
    rig = next(o for o in scene.objects if o.type == "ARMATURE")
    action, _ = motion_action(rig)
    start, end = action.frame_range
    positions = {name: [] for name in NAMES}
    orientations = {name: [] for name in NAMES}
    for i in range(math.ceil(end - start) + 1):
        frame = min(start + i, end)
        scene.frame_set(math.floor(frame), subframe=frame % 1)
        for name in NAMES:
            bone = rig.pose.bones[name]
            positions[name].append(rig.matrix_world @ bone.head)
            orientations[name].append((rig.matrix_world @ bone.matrix).to_quaternion())
    return {
        "action": action.name, "source_frame_range": list(action.frame_range),
        "duration_seconds": (end - start) / fps, "sampling_fps": fps,
        "maximum_horizontal_displacement_m": {
            name: max((p.xy - seq[0].xy).length for p in seq) for name, seq in positions.items()},
        "maximum_displacement_m": {
            name: max((p - seq[0]).length for p in seq) for name, seq in positions.items()},
        "loop_endpoint_displacement_m": {
            name: (seq[-1] - seq[0]).length for name, seq in positions.items()},
        "loop_endpoint_rotation_degrees": {
            name: math.degrees(seq[-1].rotation_difference(seq[0]).angle)
            for name, seq in orientations.items()},
        "five_body_samples": [
            {name: [round(x, 4) for x in seq[round(i * (len(seq) - 1) / 4)]]
             for name, seq in positions.items()} for i in range(5)],
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--fps", type=int, default=30)
    parser.add_argument("clips", type=Path, nargs="+")
    args = parser.parse_args(sys.argv[sys.argv.index("--") + 1:])
    results = {path.name: measure(path.resolve(), args.fps) for path in args.clips}
    args.out.write_text(json.dumps(results, indent=2), encoding="utf-8")
