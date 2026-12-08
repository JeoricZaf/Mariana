"""Stage and render the Barangay Trintsera family photograph (1024x768).

Run headless from the repository root:
  "<blender>" --factory-startup -b assets/source/villages/trintsera/village_game.blend \
      --python assets/source/houses/barangay-house/scripts/render_family_photo.py -- \
      --out assets/source/houses/barangay-house/originals/family-photo-staged.png [--preview build/helper/family/preview.png]

The village file is opened read-only in spirit: it is never saved. Character rigs are
appended (not linked) from their own source .blend files; their idle action is evaluated
once, then the action is unassigned so the posed rig is stable at render time.
Mouths and jaw bones are forced to rest so no face animation is baked in.
"""
import bpy, sys, math, os, argparse
from mathutils import Vector, Quaternion

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..", "..", ".."))
def src(p): return os.path.join(ROOT, p)
CHARS = [
    # Name, source and armature, pose Action, placement (x, y), facing yaw in degrees.
    ("augustin", "fisherman-ashore", "fisherman", "idle-subtle", (-0.42, 0.10), 0.0),
    ("maria", "maria-day1", "maria-day1", "idle-subtle", (0.44, 0.16), 0.0),
    ("carlo", "carlo-child", "carlo-child", "family-portrait", (-0.24, -0.45), 4.0),
    ("vincent", "vincent-child", "vincent-child", "idle-subtle", (0.23, -0.52), -4.0),
]
REST_BONES = ("jaw", "lip_", "mouth_corner", "cheek_", "eyelid", "brow_")

def argv_after_dd():
    return sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []

def parse():
    p = argparse.ArgumentParser()
    p.add_argument("--out", default=src("assets/source/houses/barangay-house/originals/family-photo-staged.png"))
    p.add_argument("--preview", default=None, help="low-sample preview path (skips --out)")
    p.add_argument("--cam", default="0.0,-4.05,1.3", help="camera offset x,y,z from the family centre (z above ground)")
    p.add_argument("--target", default="0.0,0.0,0.76", help="look-at offset x,y,z from the family centre (z above ground)")
    p.add_argument("--focal", type=float, default=50.0)
    p.add_argument("--samples", type=int, default=128)
    p.add_argument("--center", default="-17.0,0.0", help="family centre x,y on the village ground")
    return p.parse_args(argv_after_dd())

def vec(s): return Vector(tuple(float(v) for v in s.split(",")))

def append_character(name, path, arm_name, action_name):
    with bpy.data.libraries.load(path, link=False) as (data_from, data_to):
        if arm_name not in data_from.objects or action_name not in data_from.actions:
            raise ValueError(f"{name}: missing {arm_name} or {action_name} in {path}")
        data_to.objects = list(data_from.objects)
        arm_index = data_to.objects.index(arm_name)
        data_to.actions = [action_name]
    for obj in data_to.objects:
        bpy.context.scene.collection.objects.link(obj)
    arm = data_to.objects[arm_index]
    act, = data_to.actions
    print(f"[append] {name}: armature={arm.name} action={act.name}")
    return arm, data_to.objects, act

def ground_z(depsgraph, x, y):
    hit, loc, _n, _i, _o, _m = bpy.context.scene.ray_cast(depsgraph, Vector((x, y, 60.0)), Vector((0, 0, -1)))
    return loc.z if hit else 0.0

def pose_character(arm, act, frame):
    """Evaluate the hold action at `frame`, keep the resulting pose, unassign action, force face at rest."""
    arm.animation_data_create()
    arm.animation_data.action = act
    bpy.context.scene.frame_set(frame)
    bpy.context.view_layer.update()
    print(f"[pose] {arm.name}: hand_l z={world_bone(arm,'hand_l').z:.3f} upperarm_l z={world_bone(arm,'upperarm_l').z:.3f} fcurves={sum(len(cb.fcurves) for L in act.layers for st in L.strips for cb in st.channelbags)}")
    saved = {}
    for pb in arm.pose.bones:
        saved[pb.name] = (tuple(pb.rotation_quaternion), tuple(pb.rotation_euler), tuple(pb.location), tuple(pb.scale))
    arm.animation_data.action = None
    for pb in arm.pose.bones:
        rq, re_, loc, sc = saved[pb.name]
        pb.rotation_quaternion = rq; pb.rotation_euler = re_; pb.location = loc; pb.scale = sc
        if pb.name.startswith(REST_BONES):
            pb.rotation_quaternion = (1, 0, 0, 0); pb.rotation_euler = (0, 0, 0)
            pb.location = (0, 0, 0); pb.scale = (1, 1, 1)
    bpy.context.view_layer.update()

HEAD_ROLL_DEG = {"augustin": 4.0, "maria": -3.0, "carlo": -2.0, "vincent": 6.0}

def add_head_roll(arm, label):
    pb = arm.pose.bones["head"]
    roll = math.radians(HEAD_ROLL_DEG.get(label, 0.0))
    pb.rotation_quaternion = Quaternion((0.0, 1.0, 0.0), roll) @ pb.rotation_quaternion
    bpy.context.view_layer.update()

def world_bone(arm, bone):
    return arm.matrix_world @ arm.pose.bones[bone].head

def check_not_tpose(arm, label):
    """Hands must hang well below the shoulders; a T-pose keeps them level."""
    lh, rh = world_bone(arm, "hand_l"), world_bone(arm, "hand_r")
    ls, rs = world_bone(arm, "upperarm_l"), world_bone(arm, "upperarm_r")
    drop_l, drop_r = ls.z - lh.z, rs.z - rh.z
    print(f"[check] {label}: hand drop below shoulder L={drop_l:.3f} R={drop_r:.3f} m")
    assert drop_l > 0.2 and drop_r > 0.2, f"{label} still T-posed"

def main():
    a = parse()
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.cycles.device = "CPU"
    scene.cycles.samples = 16 if a.preview else a.samples
    scene.cycles.use_denoising = True
    try:
        scene.cycles.denoiser = "OPENIMAGEDENOISE"
    except TypeError:
        pass
    scene.render.resolution_x, scene.render.resolution_y = 1024, 768
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGB"
    scene.view_settings.view_transform = "AgX"
    scene.view_settings.look = "None"

    # Keep the render budget sane: hide far/secondary LOD meshes (the village stays intact on disk).
    cx, cy = [float(v) for v in a.center.split(",")]
    hidden = 0
    for o in bpy.data.objects:
        if o.type != "MESH": continue
        if "/LOD1" in o.name or "/LOD2" in o.name:
            o.hide_render = True; hidden += 1
            continue
        c = o.matrix_world.translation
        if (c.x - cx) ** 2 + (c.y - cy) ** 2 > 90.0 ** 2:
            o.hide_render = True; hidden += 1
    print(f"[scene] hid {hidden} far/secondary-LOD meshes")

    # Warm late-afternoon sky and a low sun from the camera side.
    world = scene.world or bpy.data.worlds.new("FamilyWorld")
    scene.world = world
    nt = world.node_tree
    nt.nodes.clear()
    sky = nt.nodes.new("ShaderNodeTexSky")
    sky.sky_type = "SINGLE_SCATTERING"
    sky.sun_elevation = math.radians(17.0)
    sky.sun_rotation = math.radians(-10.0)
    sky.air_density = 1.0
    bg = nt.nodes.new("ShaderNodeBackground"); bg.inputs["Strength"].default_value = 1.1
    out = nt.nodes.new("ShaderNodeOutputWorld")
    nt.links.new(sky.outputs["Color"], bg.inputs["Color"]); nt.links.new(bg.outputs["Background"], out.inputs["Surface"])

    sun_data = bpy.data.lights.new("FamilySun", type="SUN")
    sun_data.energy = 3.2
    sun_data.color = (1.0, 0.76, 0.52)
    sun = bpy.data.objects.new("FamilySun", sun_data)
    scene.collection.objects.link(sun)
    travel = Vector((0.55, 0.75, -0.42)).normalized()   # light travels toward the family from the camera side, low
    sun.rotation_euler = Vector((0, 0, -1)).rotation_difference(travel).to_euler()

    posed = {}
    depsgraph = bpy.context.evaluated_depsgraph_get()
    cgz = ground_z(depsgraph, cx, cy)
    placements = [(cx + x, cy + y, ground_z(depsgraph, cx + x, cy + y))
                  for _, _, _, _, (x, y), _ in CHARS]
    for (label, folder, arm_name, action_name, _, yaw), (x, y, gz) in zip(CHARS, placements):
        path = src(f"assets/source/characters/{folder}/{folder}.blend")
        arm, _, act = append_character(label, path, arm_name, action_name)
        arm.location = (x, y, gz)
        arm.rotation_euler = (0, 0, math.radians(yaw))
        bpy.context.view_layer.update()
        pose_character(arm, act, 0)
        add_head_roll(arm, label)
        check_not_tpose(arm, label)
        posed[label] = arm
        print(f"[char] {label}: ground z={gz:.3f} at ({x},{y})")

    # Camera: the photographer's eye level, looking at the family's waist-to-head line.
    cam_data = bpy.data.cameras.new("FamilyCam")
    cam_data.lens = a.focal; cam_data.sensor_width = 36.0; cam_data.sensor_fit = "HORIZONTAL"
    cam = bpy.data.objects.new("FamilyCam", cam_data)
    scene.collection.objects.link(cam)
    cam.location = Vector((cx, cy, cgz)) + vec(a.cam)
    look = Vector((cx, cy, cgz)) + vec(a.target)
    direction = look - cam.location
    cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    scene.camera = cam
    bpy.context.view_layer.update()
    fwd = cam.matrix_world.to_3x3() @ Vector((0, 0, -1)); up = cam.matrix_world.to_3x3() @ Vector((0, 1, 0))
    print(f"[cam] loc={tuple(round(v,2) for v in cam.location)} fwd={tuple(round(v,2) for v in fwd)} up={tuple(round(v,2) for v in up)} lens={a.focal}")

    # Frame checks: heads and calf-top points of each person must project inside the image.
    from bpy_extras.object_utils import world_to_camera_view
    for label, arm in posed.items():
        head = world_bone(arm, "head")
        knee = world_bone(arm, "calf_l")
        for tag, p in (("head", head), ("calf", knee)):
            u, v, _d = world_to_camera_view(scene, cam, p)
            ok = 0.02 < u < 0.98 and 0.02 < v < 0.98
            print(f"[frame] {label} {tag} uv=({u:.2f},{v:.2f}) inside={ok}")
            assert ok, f"{label} {tag} falls outside the frame"

    if a.preview:
        scene.render.filepath = os.path.abspath(a.preview)
        os.makedirs(os.path.dirname(scene.render.filepath), exist_ok=True)
    else:
        scene.render.filepath = os.path.abspath(a.out)
        os.makedirs(os.path.dirname(scene.render.filepath), exist_ok=True)
    bpy.ops.render.render(write_still=True)
    print("[done]", scene.render.filepath)

if __name__ == "__main__":
    main()
