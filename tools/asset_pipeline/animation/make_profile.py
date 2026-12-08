"""Build a rig_profile.json from inspect_inputs.py output. Plain Python, no Blender.

Run: python make_profile.py --inspection inspection.json --clip-name idle_dock --map root=Root --out rig_profile.json

Bones with the same name on both rigs map 1:1. Twist and face bones follow the
UE-style naming of Augustin's rig. Defaults are the values the Augustin prototypes used.
"""
import argparse
import json
from pathlib import Path

if __package__:
    from .invariants import CLIP_CATEGORIES, ELBOW_MIN_DEGREES, WRIST_MAX_DEGREES, facial_bone
else:
    from invariants import CLIP_CATEGORIES, ELBOW_MIN_DEGREES, WRIST_MAX_DEGREES, facial_bone

FINGER_PREFIXES = ("thumb_", "index_", "middle_", "ring_", "pinky_")
PROBE_BONES = ["head", "hand_l", "hand_r", "lowerarm_l", "lowerarm_r",
               "calf_l", "calf_r", "foot_l", "foot_r"]
LIMB_SEGMENTS = [f"{limb}_{side}" for side in "lr" for limb in ("upperarm", "lowerarm", "thigh", "calf")]
PALM_LANDMARKS = {f"hand_{s}": [f"middle_01_{s}", f"index_01_{s}", f"pinky_01_{s}"] for s in "lr"}


def build(target_bones, source_bones, args):
    face = sorted(name for name in target_bones if facial_bone(name))
    twist = {}
    for side in ("l", "r"):
        for limb, driver, fraction in (("upperarm", "upperarm", -.25),
                                       ("lowerarm", "hand", .40), ("thigh", "thigh", -.25)):
            name = f"{limb}_twist_01_{side}"
            if name in target_bones:
                twist[name] = {"driver": f"{driver}_{side}", "fraction": fraction, "target_axis": [0, 1, 0]}
    mapping = {name: name for name in target_bones if name in source_bones and name not in face and name not in twist}
    for pair in args.map:
        source, target = pair.split("=", 1)
        mapping[source] = target
    unmapped = set(target_bones) - set(mapping.values()) - set(twist) - set(face)
    if unmapped:
        raise SystemExit(f"Target bones with no rule: {sorted(unmapped)}. Add --map SOURCE=TARGET.")
    if len(mapping) != len(set(mapping.values())):
        raise SystemExit("Mapping is not one-to-one")
    alignment = {
        "method": "World rest rotation deltas with limb segment and palm alignment; Blender Z up and -Y forward.",
        "source_to_target_world_euler_degrees": [0, 0, 0],
        "segment_alignment": LIMB_SEGMENTS,
        "palm_landmarks": PALM_LANDMARKS,
        "wrist_max_local_degrees": args.wrist_max_degrees,
        "elbow_min_flexion_degrees": ELBOW_MIN_DEGREES,
        "clavicle_local_delta_fraction": args.clavicle_fraction,
        "target_calibration_rest_heads": {n: target_bones[n]["head"] for n in PROBE_BONES},
        "source_calibration_rest_heads": {n: source_bones[n]["head"] for n in PROBE_BONES},
        "finger_local_delta_fraction": args.finger_fraction,
        "finger_bones": [n for n in mapping.values() if n.startswith(FINGER_PREFIXES)],
    }
    moving = args.category in ("walk", "turn")
    deep_knees = moving or args.category in ("sit", "crouch")
    return {
        "clip_name": args.clip_name,
        "clip_category": args.category,
        "mapping_source_to_target": mapping, "face_bone_blocklist": face, "twist_rules": twist,
        "alignment": alignment,
        "source_root": "root", "target_pelvis": "pelvis", "source_pelvis": "pelvis",
        "fps": args.fps, "sole_mesh": args.sole_mesh, "ground_z_m": 0.0,
        "thresholds": {"pelvis_xy_m": 0.002, "sole_min_z_m": -0.012,
                       "sole_max_z_m": 0.4 if deep_knees else 0.025,
                       "foot_xy_m": 1.0 if deep_knees else 0.035,
                       "rotation_from_rest_degrees": {
                           "Root": 25, "pelvis": 180 if args.category == "turn" else 45,
                           "spine": 50, "neck": 55, "head": 55,
                           "clavicle": 35, "upperarm": 125, "lowerarm": 125, "hand": 65,
                           "thigh": 135 if deep_knees else 55, "calf": 155 if deep_knees else 70,
                           "foot": 90 if deep_knees else 45, "ball": 50, "default": 95},
                       "knee_bend_degrees": [-9, 155 if deep_knees else 65], "elbow_bend_degrees": [0, 125],
                       "upperarm_max_degrees_from_down": (
                           args.upperarm_max_degrees if args.upperarm_max_degrees is not None
                           else 48 if args.category == "idle" else 155)},
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--inspection", type=Path, required=True, help="inspect_inputs.py report")
    parser.add_argument("--target-index", type=int, default=0, help="Report entry for the target rig")
    parser.add_argument("--source-index", type=int, default=1, help="Report entry for a source clip")
    parser.add_argument("--clip-name", required=True, help="Exported action name; verify.py requires it")
    parser.add_argument("--map", action="append", default=[], metavar="SOURCE=TARGET")
    parser.add_argument("--category", choices=CLIP_CATEGORIES, default="idle")
    parser.add_argument("--upperarm-max-degrees", type=float,
                        help="QA arm limit from straight down. 48 for idles, 155 for gestures")
    parser.add_argument("--wrist-max-degrees", type=float, default=WRIST_MAX_DEGREES,
                        help="Maximum local wrist rotation in degrees (default: 48)")
    parser.add_argument("--finger-fraction", type=float, default=.65)
    parser.add_argument("--clavicle-fraction", type=float, default=.55)
    parser.add_argument("--sole-mesh", default="Sandals")
    parser.add_argument("--fps", type=int, default=30)
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    if not 0 < args.wrist_max_degrees <= 180:
        parser.error("--wrist-max-degrees must be in (0, 180]")
    report = json.loads(args.inspection.read_text(encoding="utf-8-sig"))
    target = report[args.target_index]["armatures"][0]["bones"]
    source = report[args.source_index]["armatures"][0]["bones"]
    args.out.write_text(json.dumps(build(target, source, args), indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
