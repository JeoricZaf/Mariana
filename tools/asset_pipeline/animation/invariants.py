"""Shared character animation limits, independent of Blender."""
import math

FACE_PREFIXES = ("jaw", "lip", "eye", "brow", "cheek", "mouth", "tongue", "teeth", "face", "nose")
CLIP_CATEGORIES = ("idle", "walk", "turn", "sit", "crouch", "gesture")
WRIST_MAX_DEGREES = 48.0
ELBOW_MIN_DEGREES = 8.0
SCALE_TOLERANCE = 1e-3
TRANSLATION_TOLERANCE_M = 1e-4


def bone_name(name):
    return name.lower().rsplit(":", 1)[-1]


def facial_bone(name):
    return bone_name(name).startswith(FACE_PREFIXES)


def rigid_violations(scale, offset, allow_translation=False):
    failures = {}
    scale_error = max(abs(value - 1) for value in scale) if all(map(math.isfinite, scale)) else math.inf
    drift = math.hypot(*offset)
    if scale_error > SCALE_TOLERANCE + 1e-12:
        failures["scale_error"] = scale_error if math.isfinite(scale_error) else "non-finite"
    if not math.isfinite(drift) or (not allow_translation and drift > TRANSLATION_TOLERANCE_M + 1e-12):
        failures["translation_drift_m"] = drift if math.isfinite(drift) else "non-finite"
    return failures


def category_assertions(category, knees, elbows, splay, wrists):
    if category is None:
        return {}
    if category not in CLIP_CATEGORIES:
        raise ValueError(f"Unknown clip_category: {category!r}")
    knee_values = [value for side in knees.values() for value in side]
    elbow_values = [value for side in elbows.values() for value in side]
    # Blender computes pose transforms in single precision.
    rounding = 1e-4
    if category == "idle":
        return {
            "idle_knee_bend": all(2 - rounding <= value <= 22 + rounding for value in knee_values),
            "idle_knee_symmetry": all(abs(left - right) <= 12 + rounding
                                     for left, right in zip(knees["l"], knees["r"], strict=True)),
            "idle_leg_splay": all(value <= 8 + rounding for segment in splay.values() for value in segment),
            "idle_elbow_bend": all(8 - rounding <= value <= 65 + rounding for value in elbow_values),
        }
    if category in ("walk", "turn"):
        return {
            "moving_elbow_bend": all(value >= 6 - rounding for value in elbow_values),
            "moving_knee_bend": all(value >= -5 - rounding for value in knee_values),
            "moving_wrist_bend": all(value <= 50 + rounding for value in wrists.values()),
        }
    return {}


def stance_seam(endpoints, reference):
    """Compare each endpoint with the start pose of the primary STAND clip."""
    seams = {}
    for endpoint, (feet, splay) in endpoints.items():
        stand_feet, stand_splay = reference
        shift = {side: math.dist(feet[side], stand_feet[side]) for side in feet}
        delta = {name: abs(value - stand_splay[name]) for name, value in splay.items()}
        seams[endpoint] = {
            "foot_xy_delta_m": shift, "leg_splay_delta_degrees": delta,
            "pass": max(shift.values()) <= .15 + 1e-12 and max(delta.values()) <= 5 + 1e-12,
        }
    return seams
