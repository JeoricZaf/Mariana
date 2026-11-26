"""Bake declarative corrections to retargeted actions on a disposable Blender rig."""
import argparse
import json
import math
import sys
from pathlib import Path

import bpy
from mathutils import Matrix, Quaternion, Vector

sys.path.insert(0, str(Path(__file__).resolve().parent))
from retarget import action_curves, euler_degrees


AXIS = Vector((0, 1, 0))
POSE_PATHS = ("location", "rotation_quaternion", "scale")
IDENTITY = (Vector((0, 0, 0)), Quaternion(), Vector((1, 1, 1)))


def ease(time):
    time = max(0.0, min(time, 1.0))
    return time * time * (3 - 2 * time)


def amount(time, window):
    if window is None:
        return 1.0
    start, full, release, end = window
    if time < start or time > end:
        return 0.0
    rise = ease((time - start) / (full - start)) if full > start else 1.0
    fall = ease((end - time) / (end - release)) if end > release else 1.0
    return min(rise, fall)


def validated_window(rule):
    window = rule.get("window")
    if window is not None and (
        len(window) != 4 or sorted(window) != window or not 0 <= window[0] <= window[-1] <= 1
    ):
        raise ValueError("Expected [start, full, release, end] in normalized time")
    return window


class PoseAction:
    """Sample local pose channels without evaluating constraints a second time."""

    def __init__(self, action, rig):
        self.start, self.end = action.frame_range
        slots = [slot for slot in action.slots if slot.target_id_type == "OBJECT"]
        if len(slots) != 1:
            raise ValueError(f"{action.name}: expected one Object slot")
        curves = {(curve.data_path, curve.array_index): curve
                  for curve in action_curves(action, slots[0])}
        self.channels = {}
        for bone in rig.pose.bones:
            channels = [
                [curves.get((bone.path_from_id(path), i)) for i in range(len(default))]
                for path, default in zip(POSE_PATHS, IDENTITY)
            ]
            if any(curve for group in channels for curve in group):
                self.channels[bone.name] = channels

    def sample(self, name, time):
        if name not in self.channels:
            return IDENTITY
        frame = self.start + (self.end - self.start) * time
        location, rotation, scale = [
            [curve.evaluate(frame) if curve else value for curve, value in zip(group, default)]
            for group, default in zip(self.channels[name], IDENTITY)
        ]
        return Vector(location), Quaternion(rotation).normalized(), Vector(scale)


def blend(base, target, weight):
    loc, rot, scale = base
    other_loc, other_rot, other_scale = target
    return loc.lerp(other_loc, weight), rot.slerp(other_rot, weight), scale.lerp(other_scale, weight)


def add_delta(base, source, reference, weight):
    loc, rot, scale = base
    source_loc, source_rot, source_scale = source
    ref_loc, ref_rot, ref_scale = reference
    delta = ref_rot.inverted() @ source_rot
    return (loc + (source_loc - ref_loc) * weight,
            rot @ Quaternion().slerp(delta, weight),
            scale + (source_scale - ref_scale) * weight)


def wrist_limits(rig, rules):
    limits = {}
    for rule in rules:
        name = rule["hand"]
        hand = rig.pose.bones[name]
        if hand.parent is None or hand.parent.name != rule["forearm"]:
            raise ValueError(f"{name}: forearm must be the hand's direct parent")
        limit = float(rule["max_degrees"])
        if not 0 < limit < 180:
            raise ValueError(f"{name}: expected a wrist limit between 0 and 180 degrees")
        rest = (hand.parent.bone.matrix_local.inverted() @ hand.bone.matrix_local).to_quaternion()
        limits[name] = rest, math.radians(limit)
    return limits


def clamp_bend(rotation, rest, limit):
    # Measure swing between the forearm and hand axes, leaving axial roll free.
    relative = rest @ rotation
    direction = relative @ AXIS
    bend = AXIS.angle(direction)
    if bend <= limit:
        return rotation
    swing = AXIS.rotation_difference(direction)
    allowed = Quaternion().slerp(swing, limit / bend)
    return (rest.inverted() @ allowed @ swing.inverted() @ relative).normalized()


def bake(rig, spec):
    scene = bpy.context.scene
    animation = rig.animation_data_create()
    animation.action = None
    animation.use_nla = False
    fps = float(spec.get("fps", scene.render.fps / scene.render.fps_base))
    if not math.isfinite(fps) or fps <= 0:
        raise ValueError("fps must be positive")
    scene.render.fps = math.ceil(fps)
    scene.render.fps_base = scene.render.fps / fps

    def source(name):
        action = bpy.data.actions.get(name)
        if action is None:
            raise ValueError(f"Missing source action {name}")
        return PoseAction(action, rig)

    limits = wrist_limits(rig, spec.get("wrist_limits", []))
    required = set(spec.get("required_bones", []))
    for name in required:
        if not rig.data.bones[name].use_deform:
            raise ValueError(f"{name}: required bone must deform")
    # Twist drivers on the export rig stay live. Key their inputs only.
    driven = {curve.data_path for curve in animation.drivers}
    key_paths = {
        bone.name: [path for path in POSE_PATHS if bone.path_from_id(path) not in driven
                    and (path != "rotation_quaternion" or bone.path_from_id("rotation_euler") not in driven)]
        for bone in rig.pose.bones
    }
    if any("rotation_quaternion" not in key_paths[name] for name in required | set(limits)):
        raise ValueError("Required and wrist bones need an editable quaternion channel")
    for bone in rig.pose.bones:
        if "rotation_quaternion" in key_paths[bone.name]:
            bone.rotation_mode = "QUATERNION"
        for path in key_paths[bone.name]:
            setattr(bone, path, IDENTITY[POSE_PATHS.index(path)])

    names = set(rig.pose.bones.keys())
    for clip, config in spec["clips"].items():
        if clip in bpy.data.actions:
            raise ValueError(f"Output action already exists: {clip}")
        base = source(config["base"])
        base_time = config.get("base_time")
        layers = []
        for rule in config.get("layers", []):
            bones = set(rule["bones"])
            weight = float(rule.get("weight", 1))
            if not bones <= names or not 0 <= weight <= 1:
                raise ValueError(f"{clip}: invalid layer bone or weight")
            action = source(rule["action"])
            first, last = rule.get("sample_range", [0, 1])
            reference = rule.get("reference_time")
            if not 0 <= first <= last <= 1 or (reference is not None and not 0 <= reference <= 1):
                raise ValueError(f"{clip}: invalid normalized source sample time")
            layers.append((action, bones, weight, validated_window(rule), reference, first, last))

        offsets = {}
        for rule in config.get("offsets", []):
            bone = rule["bone"]
            if bone not in names:
                raise ValueError(f"{clip}: unknown offset bone {bone}")
            offsets.setdefault(bone, []).append((
                euler_degrees(rule.get("rotation_deg", [0, 0, 0])),
                Vector(rule.get("translation_m", [0, 0, 0])),
                validated_window(rule),
            ))

        fade_in, fade_out = config.get("fade", [0, 0])
        duration = float(config["duration"])
        if not 0 <= fade_in <= 1 or not 0 <= fade_out <= 1 or not math.isfinite(duration) or duration <= 0:
            raise ValueError(f"{clip}: invalid fade or duration")
        last = duration * fps
        if math.isclose(last, round(last), abs_tol=1e-5):
            last = float(round(last))
        steps = math.ceil(last)
        previous = {}
        action = bpy.data.actions.new(clip)
        action.use_fake_user = True
        animation.action = action
        animation.action_slot = action.slots.new("OBJECT", rig.name)
        for index in range(steps + 1):
            frame = min(index, last)
            time = frame / last
            start = ease(time / fade_in) if fade_in else 1
            end = ease((1 - time) / fade_out) if fade_out else 1
            for bone in rig.pose.bones:
                name = bone.name
                resting = base.sample(name, time if base_time is None else base_time)
                pose = resting
                for layer, mask, weight, window, ref_time, first, last_sample in layers:
                    if name not in mask:
                        continue
                    sample = layer.sample(name, first + (last_sample - first) * time)
                    influence = weight * amount(time, window)
                    if ref_time is None:
                        pose = blend(pose, sample, influence)
                    else:
                        pose = add_delta(pose, sample, layer.sample(name, ref_time), influence)
                loc, rot, scale = pose
                for correction, move, window in offsets.get(name, []):
                    factor = amount(time, window)
                    loc = loc + move * factor
                    rot = rot @ Quaternion().slerp(correction, factor)
                loc, rot, scale = blend(resting, (loc, rot, scale), min(start, end))
                if name in limits:
                    rot = clamp_bend(rot, *limits[name])
                if name in previous:
                    rot.make_compatible(previous[name])
                previous[name] = rot
                for path, value in zip(POSE_PATHS, (loc, rot, scale)):
                    if path in key_paths[name]:
                        setattr(bone, path, value)
                        bone.keyframe_insert(path, frame=frame, group=name)
        for curve in action_curves(action, animation.action_slot):
            for key in curve.keyframe_points:
                key.interpolation = "LINEAR"
        print(f"{clip}: {steps + 1} samples")
    animation.action = None
    for bone in rig.pose.bones:
        bone.matrix_basis = Matrix.Identity(4)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--spec", type=Path, required=True)
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args(sys.argv[sys.argv.index("--") + 1:])
    if args.out.suffix.lower() != ".blend" or args.out.resolve() == Path(bpy.data.filepath).resolve():
        parser.error("--out must name a separate .blend file")
    rigs = [obj for obj in bpy.context.scene.objects if obj.type == "ARMATURE"]
    if len(rigs) != 1:
        parser.error("The active scene must contain one armature")
    bake(rigs[0], json.loads(args.spec.read_text(encoding="utf-8-sig")))
    bpy.ops.wm.save_as_mainfile(filepath=str(args.out.resolve()), copy=True)


if __name__ == "__main__":
    main()
