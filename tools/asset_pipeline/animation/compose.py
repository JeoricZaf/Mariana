"""Join several source clips (same source skeleton) into one looping source action.

Run: blender --background --python compose.py -- --spec compose.json --pool POOL_DIR --out-blend combined_source.blend --segments segments.json

Clips play whole, joined by smoothstep bridges, and the last bridge returns to the
first pose. With "stance_from_first_clip", the first clip's lower body cycles under
the whole loop, which stops foot slide but drops each later clip's own stance.
Feed the saved .blend to retarget.py as --clip.
"""
import argparse
import json
import math
import sys
from pathlib import Path

import bpy

sys.path.insert(0, str(Path(__file__).resolve().parent))
from retarget import action_curves, load_asset, motion_action, scene_frame

STANCE_PREFIXES = ("thigh_", "calf_", "foot_", "ball_")


def main():
    parser = argparse.ArgumentParser()
    for name in ("spec", "pool", "out-blend", "segments"):
        parser.add_argument(f"--{name}", type=Path, required=True)
    args = parser.parse_args(sys.argv[sys.argv.index("--") + 1:])
    spec = json.loads(args.spec.read_text(encoding="utf-8-sig"))
    profile = json.loads(Path(spec["profile"] if Path(spec["profile"]).is_absolute()
                              else args.spec.parent / spec["profile"]).read_text(encoding="utf-8-sig"))
    fps, blend_frames = spec["fps"], spec["blend_frames"]
    names = list(profile["mapping_source_to_target"])

    segments, reference = [], None
    for clip in spec["clips"]:
        bpy.ops.wm.read_factory_settings(use_empty=True)
        scene = bpy.context.scene
        scene.render.fps = fps
        path = args.pool / clip["file"]
        load_asset(path)
        rig = next(o for o in scene.objects if o.type == "ARMATURE")
        action, slot = motion_action(rig)
        start, end = action.frame_range
        assert end > start and action_curves(action, slot), f"No skeletal animation in {path}"
        rest = {name: rig.data.bones[name].matrix_local.copy() for name in names}
        if reference is None:
            reference = rest
        elif any(abs(rest[n][i][j] - reference[n][i][j]) > 1e-4 for n in names
                 for i in range(4) for j in range(4)):
            raise ValueError(f"Different bind matrices in {path}")
        count = round(end - start)
        samples = []
        for i in range(count + 1):
            scene_frame(scene, start + (end - start) * i / count)
            samples.append({name: rig.pose.bones[name].matrix_basis.decompose() for name in names})
        segments.append((clip["label"], samples))

    sequence, markers = [], []
    for i, (label, samples) in enumerate(segments):
        markers.append({"name": label, "frame": len(sequence)})
        sequence.extend(sample.copy() for sample in samples)
        after = segments[(i + 1) % len(segments)][1][0]
        before = samples[-1]
        for k in range(1, blend_frames):
            t = k / blend_frames
            blend = t * t * (3 - 2 * t)
            sequence.append({name: (a.lerp(b, blend), q.slerp(r, blend), s.lerp(u, blend))
                             for name in names for (a, q, s), (b, r, u) in [(before[name], after[name])]})
    sequence.append(segments[0][1][0].copy())

    if spec.get("stance_from_first_clip"):
        # A whole number of lower-body cycles keeps the final and opening poses identical.
        base = segments[0][1]
        period = len(base) - 1
        cycles = max(1, round((len(sequence) - 1) / period))
        stance = [n for n in names if n in {"root", "pelvis"} or n.startswith(STANCE_PREFIXES)]
        for i, sample in enumerate(sequence):
            phase = ((i * cycles / (len(sequence) - 1)) % 1) * period
            idx = math.floor(phase)
            t = phase - idx
            for name in stance:
                a, q, s = base[idx][name]
                b, r, u = base[idx + 1][name]
                sample[name] = a.lerp(b, t), q.slerp(r, t), s.lerp(u, t)

    rig.animation_data_clear()
    previous = {}
    for frame, sample in enumerate(sequence):
        for name, (location, rotation, scale) in sample.items():
            pose = rig.pose.bones[name]
            pose.rotation_mode = "QUATERNION"
            rotation = rotation.copy()
            if name in previous:
                rotation.make_compatible(previous[name])
            previous[name] = rotation
            pose.location, pose.rotation_quaternion, pose.scale = location, rotation, scale
            for channel in ("location", "rotation_quaternion", "scale"):
                pose.keyframe_insert(channel, frame=frame, group=name)

    action, slot = motion_action(rig)
    action.name = spec.get("action_name", "Composed loop")
    for curve in action_curves(action, slot):
        for point in curve.keyframe_points:
            point.interpolation = "LINEAR"
    scene.frame_start, scene.frame_end = 0, len(sequence) - 1
    scene.frame_set(0)
    args.segments.write_text(json.dumps(
        {"fps": fps, "last_frame": scene.frame_end, "blend_seconds": blend_frames / fps,
         "markers": markers}, indent=2), encoding="utf-8")
    bpy.ops.wm.save_as_mainfile(filepath=str(args.out_blend.resolve()))


if __name__ == "__main__":
    main()
