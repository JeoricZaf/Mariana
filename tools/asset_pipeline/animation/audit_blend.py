"""Audit the skeletal actions on an editable character rig in Blender."""
import argparse
import json
import math
import sys
from pathlib import Path

import bpy

sys.path.insert(0, str(Path(__file__).resolve().parent))
from invariants import bone_name, facial_bone
from retarget import (action_curves, check_rigid_pose, curve_bone, load_asset, rest_local,
                      rig_meshes, scene_frame)


def audit(path):
    load_asset(path)
    scene = bpy.context.scene
    rigs = [obj for obj in scene.objects if obj.type == "ARMATURE" and rig_meshes(scene, obj)]
    if not rigs:
        raise ValueError(f"No skinned armature in {path}")
    report = {"rigs": {}, "failures": {}}
    for rig in rigs:
        anim = rig.animation_data_create()
        bound_slots = {(strip.action.name, strip.action_slot.handle) for track in anim.nla_tracks
                       for strip in track.strips if strip.action and strip.action_slot}
        if anim.action and anim.action_slot:
            bound_slots.add((anim.action.name, anim.action_slot.handle))
        anim.use_nla = False
        binds = {bone.name: rest_local(bone).translation for bone in rig.data.bones}
        pelvis = next((name for name in binds if bone_name(name) == "pelvis"), None)
        checked = []
        for action in bpy.data.actions:
            for slot in action.slots:
                curves = action_curves(action, slot)
                names = {name for curve in curves if (name := curve_bone(curve))}
                if not names or not (names <= binds.keys() or (action.name, slot.handle) in bound_slots):
                    continue
                # An explicitly named slot for another scene armature belongs to that armature.
                if ((action.name, slot.handle) not in bound_slots and slot.name_display != rig.name and
                        any(other.name == slot.name_display for other in rigs)):
                    continue
                anim.action, anim.action_slot = action, slot
                keyed = {name: binds[name] for name in names & binds.keys()}
                start, end = action.frame_range
                steps = max(1, math.ceil(2 * (end - start)))
                frames = {start + (end - start) * step / steps for step in range(steps + 1)}
                frames.update(float(point.co.x) for curve in curves for point in curve.keyframe_points)
                rigid = {}
                for frame in sorted(frames):
                    scene_frame(scene, frame)
                    check_rigid_pose(rig, keyed, pelvis, rigid, frame)
                face = sorted(name for name in names if facial_bone(name))
                unknown = sorted(names - binds.keys())
                label = f"{action.name}/{slot.identifier}"
                checked.append(label)
                if face or rigid or unknown:
                    report["failures"][f"{rig.name}/{label}"] = {
                        "facial_tracks": face, "rigid_bones": rigid, "unknown_bones": unknown,
                    }
        report["rigs"][rig.name] = checked
    for obj in scene.objects:
        if obj.type != "MESH" or not obj.data.shape_keys or not obj.data.shape_keys.animation_data:
            continue
        anim = obj.data.shape_keys.animation_data
        if anim.action or anim.drivers or any(track.strips for track in anim.nla_tracks):
            report["failures"][f"{obj.name}/shape_keys"] = {"facial_tracks": ["animated shape keys"]}
    return report


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", type=Path, required=True)
    parser.add_argument("--report", type=Path, required=True)
    args = parser.parse_args(sys.argv[sys.argv.index("--") + 1:])
    report = audit(args.input)
    args.report.write_text(json.dumps(report, indent=2, allow_nan=False), encoding="utf8")
