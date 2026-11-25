"""Dump rig hierarchy, rest matrices and actions for each input.

Run: blender --background --python inspect_inputs.py -- --report inspection.json target.blend clip1.glb ...
"""
import argparse
import json
import math
import sys
from pathlib import Path

import bpy

sys.path.insert(0, str(Path(__file__).resolve().parent))
from retarget import load_asset, action_curves


def inspect(path, fps):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.fps = fps
    load_asset(path)
    scene = bpy.context.scene
    report = {"file": str(path), "format": path.suffix, "armatures": [], "actions": []}
    for rig in (obj for obj in scene.objects if obj.type == "ARMATURE"):
        report["armatures"].append({
            "name": rig.name, "world": [list(row) for row in rig.matrix_world],
            "bones": {b.name: {"parent": b.parent.name if b.parent else None,
                               "head": list(b.head_local), "tail": list(b.tail_local),
                               "rest": [list(row) for row in b.matrix_local]}
                      for b in rig.data.bones},
        })
    for obj in scene.objects:
        anim = obj.animation_data
        if not anim:
            continue
        entries = [(anim.action, anim.action_slot)] if anim.action else []
        entries += [(strip.action, strip.action_slot) for track in anim.nla_tracks for strip in track.strips]
        for action, slot in dict.fromkeys(entries):
            curves = action_curves(action, slot)
            report["actions"].append({
                "object": obj.name, "action": action.name, "range": list(action.frame_range),
                "fps": scene.render.fps / scene.render.fps_base, "curves": len(curves),
                "valid": bool(curves) and all(math.isfinite(v) for c in curves for k in c.keyframe_points for v in k.co),
            })
    report["objects"] = [(o.name, o.type, o.parent.name if o.parent else None) for o in scene.objects]
    return report


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--fps", type=int, default=30)
    parser.add_argument("inputs", type=Path, nargs="+")
    args = parser.parse_args(sys.argv[sys.argv.index("--") + 1:])
    results = []
    for item in args.inputs:
        try:
            results.append(inspect(item.resolve(), args.fps))
        except Exception as error:
            results.append({"file": str(item.resolve()), "error": str(error)})
    args.report.write_text(json.dumps(results, indent=2, allow_nan=False), encoding="utf-8")
