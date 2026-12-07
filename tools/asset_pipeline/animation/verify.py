"""Numeric QA for a retargeted GLB. Exit code 2 on FAIL.

Run: blender --background --python verify.py -- --input result.glb --profile rig_profile.json --report qa_report.json
"""
import argparse
import json
import math
import struct
import sys
from pathlib import Path

import bpy
from mathutils import Vector

sys.path.insert(0, str(Path(__file__).resolve().parent))
from retarget import action_curves, limb_axes, load_asset, motion_action, scene_frame, sole_minima, world_rest


def raw_channels(path):
    with path.open("rb") as stream:
        magic, version, _ = struct.unpack("<4sII", stream.read(12))
        size, kind = struct.unpack("<I4s", stream.read(8))
        if (magic, version, kind) != (b"glTF", 2, b"JSON"):
            raise ValueError("Expected a glTF 2 binary file")
        doc = json.loads(stream.read(size))
    tracks = {}
    scene = doc["scenes"][doc.get("scene", 0)]
    scene_nodes = set()
    todo = list(scene["nodes"])
    while todo:
        index = todo.pop()
        if index not in scene_nodes:
            scene_nodes.add(index)
            todo.extend(doc["nodes"][index].get("children", []))
    joint_nodes = {joint for index in scene_nodes if "skin" in doc["nodes"][index]
                   for joint in doc["skins"][doc["nodes"][index]["skin"]]["joints"]}
    skinned_tracks = {}
    non_skin_channels = []
    for animation in doc.get("animations", []):
        for channel in animation["channels"]:
            target = channel["target"]
            node = doc["nodes"][target["node"]]["name"]
            sampler = animation["samplers"][channel["sampler"]]
            key_count = doc["accessors"][sampler["input"]]["count"]
            entry = (target["path"], key_count)
            tracks.setdefault(node, []).append(entry)
            if target["node"] in joint_nodes:
                skinned_tracks.setdefault(node, []).append(entry)
            else:
                non_skin_channels.append(node)
    return (tracks, skinned_tracks, non_skin_channels,
            [a.get("name") for a in doc.get("animations", [])], len(doc["scenes"]))


def shortest_degrees(rotation):
    return math.degrees(2 * math.acos(min(1, abs(rotation.normalized().w))))


def bend(rig, upper, lower, end, knee_axis=None):
    a, b, c = (rig.matrix_world @ rig.pose.bones[name].head for name in (upper, lower, end))
    first, second = (b - a).normalized(), (c - b).normalized()
    if knee_axis is not None:
        # Measure flexion in the thigh's plane so a turn cannot reverse its sign.
        rotation = (rig.matrix_world @ rig.pose.bones[upper].matrix).to_quaternion()
        return math.degrees(math.atan2(first.cross(second).dot(rotation @ knee_axis), first.dot(second)))
    return math.degrees(first.angle(second))


def evaluate(args):
    profile = json.loads(args.profile.read_text(encoding="utf-8-sig"))
    body = set(profile["mapping_source_to_target"].values())
    twist = set(profile["twist_rules"])
    face = set(profile["face_bone_blocklist"])
    tracks, skinned_tracks, non_skin_channels, animations, scene_count = raw_channels(args.input)
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.fps = profile["fps"]
    load_asset(args.input)
    rig = next(o for o in scene.objects if o.type == "ARMATURE" and body <= set(o.data.bones.keys()))
    action, slot = motion_action(rig)
    curves = action_curves(action, slot)
    invalid_curves = [c.data_path for c in curves
                      if len(c.keyframe_points) < 2 or
                      any(not math.isfinite(v) for k in c.keyframe_points for v in k.co)]
    missing = sorted(n for n in body | twist if not any(path == "rotation" and count >= 2
                                                        for path, count in skinned_tracks.get(n, [])))
    face_tracks = {name: tracks[name] for name in face & tracks.keys()}
    unexpected_tracks = sorted(tracks.keys() - body - twist)
    missing_face = sorted(face - set(rig.data.bones.keys()))
    start, end = action.frame_range
    frame_count = round(end - start)
    initial = {}
    pelvis_xy, pelvis_z, feet, foot_xy = [], [], [[], []], [[], []]
    angles = {name: 0.0 for name in body | twist}
    knees = {s: [] for s in "lr"}
    elbows = {s: [] for s in "lr"}
    upperarms = {s: [] for s in "lr"}
    rest = {name: world_rest(rig, name) for name in body}
    knee_axes = {}
    for side in "lr":
        thigh, _, flex = limb_axes(rest, ("thigh", "calf", "foot"), side)
        knee_axes[side] = thigh.cross(flex)
    peak_frame, peak_score = start, -1.0
    peak_bones = [f"{name}_{s}" for s in "lr" for name in ("hand", "lowerarm", "calf", "foot")]
    for i in range(frame_count * 2 + 1):
        frame = start + (end - start) * i / (frame_count * 2)
        scene_frame(scene, frame)
        names = [profile["target_pelvis"], *peak_bones]
        current = {name: (rig.matrix_world @ rig.pose.bones[name].head).copy() for name in names}
        if i == 0:
            initial = current
        pelvis = current[profile["target_pelvis"]]
        pelvis_xy.append((pelvis.xy - initial[profile["target_pelvis"]].xy).length)
        pelvis_z.append(pelvis.z)
        for j, z in enumerate(sole_minima(scene, profile["sole_mesh"])):
            feet[j].append(z - profile["ground_z_m"])
        for j, s in enumerate("lr"):
            name = f"foot_{s}"
            foot_xy[j].append((current[name].xy - initial[name].xy).length)
            knees[s].append(bend(rig, f"thigh_{s}", f"calf_{s}", name, knee_axes[s]))
            shoulder = rig.matrix_world @ rig.pose.bones[f"upperarm_{s}"].head
            upperarms[s].append(math.degrees((current[f"lowerarm_{s}"] - shoulder).angle(Vector((0, 0, -1)))))
            elbows[s].append(bend(rig, f"upperarm_{s}", f"lowerarm_{s}", f"hand_{s}"))
        for name in angles:
            angles[name] = max(angles[name], shortest_degrees(rig.pose.bones[name].matrix_basis.to_quaternion()))
        movement = max((current[name] - initial[name]).length for name in peak_bones)
        if movement > peak_score:
            peak_frame, peak_score = frame, movement

    thresholds = profile["thresholds"]
    limits = thresholds["rotation_from_rest_degrees"]
    rotation_failures = {name: value for name, value in angles.items()
                         if value > next((limit for prefix, limit in limits.items() if name.startswith(prefix)), limits["default"])}
    knee_ranges = {s: [min(v), max(v)] for s, v in knees.items()}
    elbow_ranges = {s: [min(v), max(v)] for s, v in elbows.items()}
    joints_ok = all(thresholds[key][0] <= lo <= hi <= thresholds[key][1]
                    for key, ranges in (("knee_bend_degrees", knee_ranges), ("elbow_bend_degrees", elbow_ranges))
                    for lo, hi in ranges.values())
    assertions = {
        "single_scene_and_expected_action": scene_count == 1 and animations == [profile["clip_name"]],
        "animated_nodes_skin_the_default_scene": not non_skin_channels,
        "arms_down_in_idle": all(max(v) <= thresholds["upperarm_max_degrees_from_down"] for v in upperarms.values()),
        "body_and_twist_keyframes": bool(animations) and not missing and not invalid_curves,
        "zero_facial_curves": not face_tracks and not missing_face,
        "mapped_tracks_only": not unexpected_tracks,
        "pelvis_in_place": max(pelvis_xy) <= thresholds["pelvis_xy_m"],
        "both_soles_near_ground": all(thresholds["sole_min_z_m"] <= z <= thresholds["sole_max_z_m"]
                                      for series in feet for z in series),
        "foot_horizontal_stability": all(max(series) <= thresholds["foot_xy_m"] for series in foot_xy),
        "joint_rotation_limits": not rotation_failures and joints_ok,
    }
    return {
        "status": "PASS" if all(assertions.values()) else "FAIL", "assertions": assertions,
        "result": str(args.input), "animations": animations, "armature": rig.name,
        "scene_count": scene_count, "non_skin_channels": non_skin_channels,
        "upperarm_max_degrees_from_down": {s: max(v) for s, v in upperarms.items()},
        "mapped_body_bones": len(body), "twist_bones": len(twist), "blocked_face_bones": len(face),
        "missing_rotation_tracks": missing, "face_curve_count": sum(len(v) for v in face_tracks.values()),
        "facial_tracks": face_tracks, "missing_face_bones": missing_face,
        "invalid_curves": invalid_curves, "unexpected_tracks": unexpected_tracks,
        "pose_samples": frame_count * 2 + 1, "fps": profile["fps"],
        "frame_range": [start, end], "duration_seconds": (end - start) / profile["fps"],
        "pelvis_max_horizontal_drift_m": max(pelvis_xy),
        "pelvis_vertical_range_m": max(pelvis_z) - min(pelvis_z),
        "sole_height_range_m": {s: [min(z), max(z)] for s, z in zip(("left", "right"), feet)},
        "foot_max_horizontal_drift_m": {s: max(xy) for s, xy in zip(("left", "right"), foot_xy)},
        "maximum_local_rotation_degrees": dict(sorted(angles.items())),
        "joint_rotation_failures_degrees": rotation_failures,
        "signed_knee_flexion_range_degrees": knee_ranges, "elbow_bend_range_degrees": elbow_ranges,
        "peak_limb_movement_frame": peak_frame, "peak_limb_displacement_m": peak_score,
        "thresholds": thresholds,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("input", "profile", "report"):
        parser.add_argument(f"--{name}", type=Path, required=True)
    args = parser.parse_args(sys.argv[sys.argv.index("--") + 1:])
    report = evaluate(args)
    args.report.write_text(json.dumps(report, indent=2, allow_nan=False), encoding="utf8")
    print(report["status"], report["assertions"])
    if report["status"] != "PASS":
        raise SystemExit(2)


if __name__ == "__main__":
    main()
