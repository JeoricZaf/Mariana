"""Retarget one source clip onto a target rig and export a GLB or editable blend.

Run: blender --background --python retarget.py -- --target T.blend --clip C.glb --profile rig_profile.json --out result.glb
Other scripts in this folder import the helpers below.
"""
import argparse
import json
import math
import re
import sys
from pathlib import Path

import bpy
from mathutils import Matrix, Quaternion, Vector

sys.path.insert(0, str(Path(__file__).resolve().parent))
from invariants import ELBOW_MIN_DEGREES, WRIST_MAX_DEGREES, facial_bone, rigid_violations
from make_profile import LIMB_SEGMENTS, PALM_LANDMARKS

BONE_CHANNEL = re.compile(r'^pose\.bones\["((?:[^"\\]|\\.)+)"\]\.')


def load_asset(path):
    filepath = str(path.resolve())
    match path.suffix.lower():
        case ".blend":
            bpy.ops.wm.open_mainfile(filepath=filepath, load_ui=False, use_scripts=False)
        case ".glb" | ".gltf":
            bpy.ops.import_scene.gltf(filepath=filepath)
        case ".fbx":
            bpy.ops.import_scene.fbx(filepath=filepath)
        case ".bvh":
            bpy.ops.import_anim.bvh(filepath=filepath, use_fps_scale=True)
        case _:
            raise ValueError(f"Unsupported input format: {path.suffix}")
    bpy.context.view_layer.update()


def action_curves(action, slot):
    if slot is None:
        return []
    return [curve for layer in action.layers for strip in layer.strips
            if (bag := strip.channelbag(slot)) for curve in bag.fcurves]


def curve_bone(curve):
    match = BONE_CHANNEL.match(curve.data_path)
    return bpy.utils.unescape_identifier(match[1]) if match else None


def rest_local(bone):
    return bone.parent.matrix_local.inverted() @ bone.matrix_local if bone.parent else bone.matrix_local


def check_rigid_pose(rig, bind_translations, pelvis, failures, frame):
    for name, bind in bind_translations.items():
        bone = rig.pose.bones[name]
        parent_world = rig.matrix_world @ bone.parent.matrix if bone.parent else rig.matrix_world
        local = bone.parent.matrix.inverted() @ bone.matrix if bone.parent else bone.matrix
        offset = parent_world.to_3x3() @ (local.translation - bind)
        errors = rigid_violations(local.to_scale(), offset, name == pelvis)
        # Matrix.to_scale() loses the signs of reflected scale.
        errors.update({key: value for key, value in rigid_violations(bone.scale, (0, 0, 0)).items()
                       if key not in errors})
        if local.to_3x3().determinant() < 0 and "scale_error" not in errors:
            errors["scale_error"] = "reflection"
        if errors:
            failures.setdefault(name, {"frame": frame, **errors})



def world_rest(rig, name):
    return rig.matrix_world @ rig.data.bones[name].matrix_local


def scene_frame(scene, frame):
    scene.frame_set(math.floor(frame), subframe=frame % 1)


def write_pose(pose, quaternion):
    pose.rotation_mode = "QUATERNION"
    pose.rotation_quaternion = quaternion.normalized()


def soften_elbow(desired, upper, arm_axes, minimum, maximum):
    """Keep extended arms in the bind rig's flexion plane near full extension."""
    upper_axis, forearm_axis, flex_axis = arm_axes
    straight = upper @ upper_axis
    forearm = desired @ forearm_axis
    bend = straight.angle(forearm)
    bend_direction = upper @ flex_axis
    if bend > maximum:
        fallback = math.cos(maximum) * straight + math.sin(maximum) * bend_direction
        direction = straight.slerp(forearm, maximum / bend, fallback)
        return forearm.rotation_difference(direction) @ desired
    if bend >= 2 * minimum:
        return desired

    if bend > minimum:
        source_direction = (forearm - straight * forearm.dot(straight)).normalized()
        fraction = (bend - minimum) / minimum
        bend_direction = bend_direction.slerp(source_direction, fraction * fraction * (3 - 2 * fraction),
                                              bend_direction)
    softened = minimum + bend * bend / (4 * minimum)
    direction = math.cos(softened) * straight + math.sin(softened) * bend_direction
    return forearm.rotation_difference(direction) @ desired


def limb_axes(rest, names, side):
    upper, lower, end = (rest[f"{name}_{side}"] for name in names)
    straight = (lower.translation - upper.translation).normalized()
    distal = (end.translation - lower.translation).normalized()
    flex = (distal - straight * distal.dot(straight)).normalized()
    upper_inverse = upper.to_quaternion().inverted()
    return upper_inverse @ straight, lower.to_quaternion().inverted() @ distal, upper_inverse @ flex


def prevent_knee_hyperextension(desired, upper, axes, minimum):
    upper_axis, calf_axis, flex_axis = axes
    straight = upper @ upper_axis
    flex = upper @ flex_axis
    calf = desired @ calf_axis
    bend = math.atan2(calf.dot(flex), calf.dot(straight))
    if bend < minimum:
        return Quaternion(straight.cross(flex), minimum - bend) @ desired
    return desired


def standing_legs(rest):
    # Narrow, even weight through the hips, with a small bend in both knees.
    stance = {}
    down = Vector((0, 0, -1))
    along = Vector((0, 1, 0))
    for side in "lr":
        for segment, degrees in (("thigh", -4), ("calf", 4)):
            name = f"{segment}_{side}"
            rotation = rest[name].to_quaternion()
            direction = Quaternion((1, 0, 0), math.radians(degrees)) @ down
            stance[name] = (rotation @ along).rotation_difference(direction) @ rotation
        for segment in ("foot", "ball"):
            name = f"{segment}_{side}"
            stance[name] = rest[name].to_quaternion()
    return stance


def palm_frame(rig, bone, landmarks):
    origin = world_rest(rig, bone).translation
    mid, index, pinky = (world_rest(rig, name).translation for name in landmarks)
    along = (mid - origin).normalized()
    normal = along.cross(index - pinky).normalized()
    across = normal.cross(along).normalized()
    return Matrix((across, along, normal)).transposed().to_quaternion()


def sole_minima(scene, mesh_name):
    depsgraph = bpy.context.evaluated_depsgraph_get()
    source = scene.objects[mesh_name]
    mesh = source.evaluated_get(depsgraph)
    min_left = min_right = math.inf
    # A sole belongs to its bind-side even when the character turns or steps across.
    for bind, vertex in zip(source.data.vertices, mesh.data.vertices):
        point = mesh.matrix_world @ vertex.co
        if (source.matrix_world @ bind.co).x >= 0:
            min_left = min(min_left, point.z)
        else:
            min_right = min(min_right, point.z)
    return min_left, min_right


def motion_action(rig, action_name=None):
    anim = rig.animation_data
    if anim is None:
        raise ValueError(f"No animation on {rig.name}")
    entries = [(anim.action, anim.action_slot)] if anim.action else []
    entries += [(strip.action, strip.action_slot) for track in anim.nla_tracks for strip in track.strips
                if strip.action]
    choices = [(a, s) for a, s in dict.fromkeys(entries) if action_name is None or a.name == action_name]
    if len(choices) != 1:
        raise ValueError(f"Expected one skeletal action; available: {[a.name for a, _ in entries]}")
    action, slot = choices[0]
    anim.use_nla = False
    anim.action = action
    anim.action_slot = slot
    return action, slot


def sample_source(path, profile, action_name):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.fps = profile["fps"]
    load_asset(path)
    scene = bpy.context.scene
    mapping = profile["mapping_source_to_target"]
    source = next(o for o in scene.objects if o.type == "ARMATURE" and set(mapping) <= set(o.data.bones.keys()))
    action, _ = motion_action(source, action_name)
    start, end = action.frame_range
    source_fps = scene.render.fps / scene.render.fps_base
    frame_count = max(1, round((end - start) / source_fps * profile["fps"]))
    if end <= start:
        raise ValueError("Source action has no duration")
    alignment = profile["alignment"]
    axis = euler_degrees(alignment["source_to_target_world_euler_degrees"])
    rest = {name: world_rest(source, name) for name in mapping}
    reverse = {target: name for name, target in mapping.items()}
    palm = {reverse[name]: palm_frame(source, reverse[name], [reverse.get(marker, marker) for marker in landmarks])
            for name, landmarks in palm_landmarks(alignment, reverse).items()}
    samples = []
    for index in range(frame_count + 1):
        scene_frame(scene, start + (end - start) * index / frame_count)
        samples.append({name: source.matrix_world @ source.pose.bones[name].matrix for name in mapping})
    return rest, palm, samples, axis


def euler_degrees(degrees):
    from mathutils import Euler
    return Euler(tuple(map(math.radians, degrees)), "XYZ").to_quaternion()


def rig_meshes(scene, rig):
    return [obj for obj in scene.objects if obj.type == "MESH"
            and (obj in rig.children_recursive or
                 any(mod.type == "ARMATURE" and mod.object == rig for mod in obj.modifiers))]


def palm_landmarks(alignment, target_bones):
    landmarks = {**PALM_LANDMARKS, **alignment.get("palm_landmarks", {})}
    return {name: markers for name, markers in landmarks.items() if name in target_bones}


def retarget(args, profile):
    from statistics import median

    source_rest, source_palms, samples, axis = sample_source(args.clip, profile, args.action)
    bpy.ops.wm.read_factory_settings(use_empty=True)
    load_asset(args.target)
    scene = bpy.context.scene
    scene.render.fps, scene.render.fps_base = profile["fps"], 1.0
    mapping = profile["mapping_source_to_target"]
    reverse = {target: source for source, target in mapping.items()}
    face = set(profile["face_bone_blocklist"])
    twists = profile["twist_rules"]
    face |= {name for name in set(reverse) | set(twists) if facial_bone(name)}
    if len(mapping) != len(reverse) or (set(reverse) & set(twists)) or face & (set(reverse) | set(twists)):
        raise ValueError("Mapping must be one-to-one, disjoint from twist rules and facial bones")
    required = set(reverse) | set(twists) | face
    rig = next(o for o in scene.objects if o.type == "ARMATURE" and required <= set(o.data.bones.keys()))
    meshes = rig_meshes(scene, rig)
    rig.animation_data_clear()
    previous = bpy.data.actions.get(profile["clip_name"])
    if previous:
        bpy.data.actions.remove(previous)
    active = set(reverse) | set(twists)
    for pose in rig.pose.bones:
        if pose.name in active:
            for constraint in list(pose.constraints):
                pose.constraints.remove(constraint)
        if pose.name in active or pose.name in face:
            pose.matrix_basis = Matrix.Identity(4)

    rest = {name: world_rest(rig, name) for name in reverse}
    source_pelvis = profile["source_pelvis"]
    pelvis_name = profile["target_pelvis"]
    target_root = mapping[profile["source_root"]]
    source_height = (source_rest[source_pelvis].translation - source_rest[profile["source_root"]].translation).length
    target_height = (rest[pelvis_name].translation - rest[target_root].translation).length
    scale = target_height / source_height
    rotation_reference = {name: matrix.to_quaternion() for name, matrix in rest.items()}
    align = profile["alignment"]
    for name in align.get("segment_alignment", LIMB_SEGMENTS):
        source = source_rest[reverse[name]].to_quaternion()
        target = rotation_reference[name]
        along = Vector((0, 1, 0))
        rotation_reference[name] = (target @ along).rotation_difference(axis @ source @ along) @ target
    target_palms = {}
    for name, landmarks in palm_landmarks(align, reverse).items():
        target_palm = palm_frame(rig, name, landmarks)
        target_palms[name] = target_palm
        rotation_reference[name] = axis @ source_palms[reverse[name]] @ target_palm.inverted() @ rotation_reference[name]

    finger_bones = set(align["finger_bones"])
    wrist_degrees = align.get("wrist_max_local_degrees", WRIST_MAX_DEGREES)
    if not 0 < wrist_degrees <= 180:
        raise ValueError("wrist_max_local_degrees must be in (0, 180]")
    wrist_limit = math.radians(wrist_degrees)
    elbow_minimum = math.radians(max(ELBOW_MIN_DEGREES, align.get("elbow_min_flexion_degrees", 0)))
    elbow_maximum = math.radians(align.get("elbow_max_flexion_degrees", 180))
    elbows = {f"lowerarm_{s}": limb_axes(rest, ("upperarm", "lowerarm", "hand"), s)
              for s in "lr" if all(f"{name}_{s}" in rest for name in ("upperarm", "lowerarm", "hand"))}
    elbows = {name: axes for name, axes in elbows.items() if axes[2].length_squared > 0}
    knee_minimum = (math.radians(align["knee_min_flexion_degrees"])
                    if "knee_min_flexion_degrees" in align else None)
    knees = {f"calf_{s}": limb_axes(rest, ("thigh", "calf", "foot"), s)
             for s in "lr"} if knee_minimum is not None else {}
    stance_weight = align.get("standing_leg_motion_fraction")
    stance = standing_legs(rest) if stance_weight is not None else {}
    poses = [pose for pose in rig.pose.bones if pose.name in reverse]
    # The armature's bone collection is parent first. Keep an FK world rotation
    # for every mapped parent instead of forcing dependency evaluation per bone.
    if any(p.parent and p.parent.name not in reverse for p in poses):
        raise ValueError("All parents of mapped body bones must also be mapped")
    prior = {}
    pelvis_local = {}
    ground_samples = []
    for frame, sample in enumerate(samples):
        world_rotations = {}
        for pose in poses:
            name = pose.name
            source = reverse[name]
            rest_rotation = rest[name].to_quaternion()
            if pose.parent:
                parent = pose.parent.name
                neutral = world_rotations[parent] @ rest[parent].to_quaternion().inverted() @ rest_rotation
            else:
                neutral = rest_rotation
            delta = axis @ sample[source].to_quaternion() @ source_rest[source].to_quaternion().inverted() @ axis.inverted()
            desired = delta @ rotation_reference[name]
            if name == target_root:
                desired = rest_rotation
            elif name == pelvis_name and stance_weight is not None:
                _, yaw = delta.to_swing_twist("Z")
                level = Quaternion((0, 0, 1), yaw) @ rest_rotation
                desired = level.slerp(desired, stance_weight)
            elif name.startswith("clavicle_"):
                desired = neutral.slerp(desired, align["clavicle_local_delta_fraction"])
            elif name in elbows:
                desired = soften_elbow(desired, world_rotations[pose.parent.name], elbows[name],
                                      elbow_minimum, elbow_maximum)
            if name in stance:
                desired = stance[name].slerp(desired, stance_weight)
            if name in knees:
                desired = prevent_knee_hyperextension(desired, world_rotations[pose.parent.name], knees[name],
                                                      knee_minimum)
            local = neutral.inverted() @ desired
            if name in finger_bones or name in target_palms:
                source_parent = reverse[pose.parent.name]
                parent_delta = sample[source_parent].to_quaternion() @ source_rest[source_parent].to_quaternion().inverted()
                source_reference = source_rest[source].to_quaternion()
                source_local = (parent_delta @ source_reference).inverted() @ sample[source].to_quaternion()
                basis = rest_rotation.inverted() @ axis @ source_reference
                if name in target_palms:
                    basis = rest_rotation.inverted() @ target_palms[name] @ source_palms[source].inverted() @ source_reference
                    local = basis @ source_local @ basis.inverted()
                    if local.w < 0:
                        local.negate()
                    angle = local.angle
                    if angle > wrist_limit:
                        local = Quaternion().slerp(local, wrist_limit / angle)
                else:
                    # Keep the palm alignment out of the knuckles and soften grip.
                    local = Quaternion().slerp(basis @ source_local @ basis.inverted(),
                                               align["finger_local_delta_fraction"])
                desired = neutral @ local
            if name in prior:
                local.make_compatible(prior[name])
            prior[name] = local
            write_pose(pose, local)
            world_rotations[name] = desired
            pose.keyframe_insert("rotation_quaternion", frame=frame, group=name)
        for name, rule in twists.items():
            twist = rig.pose.bones[name]
            driver = rig.pose.bones[rule["driver"]]
            roll_axis = rest[driver.name].to_quaternion().inverted() @ world_rest(rig, name).to_quaternion() @ Vector(rule["target_axis"])
            q = driver.rotation_quaternion.normalized()
            roll = 2 * math.atan2(Vector(q[1:]).dot(roll_axis), q.w)
            roll = (roll + math.pi) % (2 * math.pi) - math.pi
            write_pose(twist, Quaternion(Vector(rule["target_axis"]), roll * rule["fraction"]))
            twist.keyframe_insert("rotation_quaternion", frame=frame, group=name)
        pelvis = rig.pose.bones[pelvis_name]
        world_vertical = rest[pelvis_name].to_3x3().inverted() @ Vector((0, 0, 1))
        travel = axis @ (sample[source_pelvis].translation - samples[0][source_pelvis].translation) * scale
        if not profile.get("keep_pelvis_horizontal"):
            # Horizontal pelvis travel is root motion; a planted-foot squat keeps it so the hips sit back.
            travel = Vector((0, 0, travel.z))
        pelvis.location = rest[pelvis_name].to_3x3().inverted() @ travel
        pelvis_local[frame] = pelvis.location.copy()
        pelvis.keyframe_insert("location", frame=frame, group=pelvis_name)
        bpy.context.view_layer.update()
        ground_samples.append(min(sole_minima(scene, profile["sole_mesh"])))

    action, slot = motion_action(rig)
    action.name = profile["clip_name"]
    for curve in action_curves(action, slot):
        for point in curve.keyframe_points:
            point.interpolation = "LINEAR"

    # Preserve the vertical motion unless the profile asks to keep a planted sole down.
    ground = profile["ground_z_m"]
    lift = ground - median(ground_samples)
    follows_ground = profile.get("follow_ground_contact")
    if profile.get("calibrate_sole_range") and not follows_ground:
        limits = profile["thresholds"]
        all_soles = []
        for step in range(len(samples) * 2 - 1):
            scene_frame(scene, step / 2)
            all_soles.extend(sole_minima(scene, profile["sole_mesh"]))
        lower = ground + limits["sole_min_z_m"] - min(all_soles)
        upper = ground + limits["sole_max_z_m"] - max(all_soles)
        if lower > upper:
            raise ValueError("No single pelvis offset fits the clip's sole height limits")
        # Leave room for the small pose change from the GLB round trip.
        margin = min(.001, (upper - lower) / 2)
        lift = max(lower + margin, min(lift, upper - margin))
    for frame, location in pelvis_local.items():
        frame_lift = ground - ground_samples[frame] if follows_ground else lift
        pelvis.location = location + world_vertical * frame_lift
        pelvis.keyframe_insert("location", frame=frame, group=pelvis_name)
    scene.frame_start, scene.frame_end = 0, len(samples) - 1
    bind_translations = {name: rest_local(rig.data.bones[name]).translation for name in active}
    failures = {}
    for step in range(2 * scene.frame_end + 1):
        scene_frame(scene, step / 2)
        check_rigid_pose(rig, bind_translations, pelvis_name, failures, step / 2)
    if failures:
        raise ValueError(f"Rigid-bone validation failed: {failures}")
    scene.frame_set(0)

    editable = args.out if args.out.suffix.lower() == ".blend" else args.editable_out
    if editable:
        action.use_fake_user = True
        bpy.ops.wm.save_as_mainfile(filepath=str(editable.resolve()), copy=True)
    if args.out.suffix.lower() == ".blend":
        return

    # ACTIONS export also includes compatible, unassigned Actions from the target.
    for other_action in list(bpy.data.actions):
        if other_action != action:
            bpy.data.actions.remove(other_action)
    for obj in meshes:
        obj.animation_data_clear()
        if obj.data.shape_keys:
            obj.data.shape_keys.animation_data_clear()
    bpy.ops.object.select_all(action="DESELECT")
    for obj in [rig, *meshes]:
        obj.hide_set(False)
        obj.select_set(True)
    bpy.context.view_layer.objects.active = rig
    bpy.ops.export_scene.gltf(
        filepath=str(args.out.resolve()), export_format="GLB", use_selection=True, use_active_scene=True,
        export_animations=True, export_animation_mode="ACTIONS", export_force_sampling=False,
        export_optimize_animation_size=False, export_anim_slide_to_zero=True,
        export_morph=True, export_morph_animation=False, export_lights=False, export_cameras=False,
    )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("target", "clip", "profile", "out"):
        parser.add_argument(f"--{name}", type=Path, required=True)
    parser.add_argument("--editable-out", type=Path, help="Save the same Action to a .blend beside the GLB")
    parser.add_argument("--action", help="Select an exact action name for a multi-action clip")
    args = parser.parse_args(sys.argv[sys.argv.index("--") + 1:])
    if args.out.suffix.lower() not in {".blend", ".glb"}:
        parser.error("Output must be a .blend or .glb")
    paths = {getattr(args, item).resolve() for item in ("target", "clip", "profile")}
    if args.out.resolve() in paths:
        parser.error("Output must not overwrite an input")
    if args.editable_out and (args.out.suffix.lower() != ".glb" or
                              args.editable_out.suffix.lower() != ".blend" or
                              args.editable_out.resolve() in paths):
        parser.error("--editable-out requires a GLB output and a separate .blend path")
    retarget(args, json.loads(args.profile.read_text(encoding="utf-8-sig")))


if __name__ == "__main__":
    main()
