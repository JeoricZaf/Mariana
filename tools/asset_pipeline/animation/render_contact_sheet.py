"""Render two EEVEE angles in Blender, then use --image-python with Pillow to assemble a labeled PNG.

Run: blender --background --python render_contact_sheet.py -- --input result.glb --qa qa_report.json --out sheet.png --title "Augustin  /  Dock idle"
"""
import argparse
import json
import os
import subprocess
import sys
from pathlib import Path


def assemble(manifest, output, title_text):
    from PIL import Image, ImageDraw, ImageFont

    tiles = json.loads(manifest.read_text(encoding="utf8"))
    with Image.open(tiles[0]["files"][0]) as first:
        width, height = first.size
    gap, margin, header, label_height = 8, 24, 76, 30
    canvas = Image.new("RGB", (2 * margin + len(tiles) * width + (len(tiles) - 1) * gap,
                               2 * margin + header + 2 * (height + label_height) + gap), "#141f26")
    draw = ImageDraw.Draw(canvas)
    title = ImageFont.truetype("DejaVuSans.ttf", 23)
    label = ImageFont.truetype("DejaVuSans.ttf", 14)
    draw.text((margin, margin), title_text, font=title, fill="#f3f2eb")
    draw.text((margin, margin + 33), "FRONT ABOVE   •   THREE-QUARTER BELOW   •   SAME GROUND PLANE IN EVERY FRAME",
              font=label, fill="#afc5cc")
    for column, tile in enumerate(tiles):
        x = margin + column * (width + gap)
        for row, path in enumerate(tile["files"]):
            y = margin + header + row * (height + label_height + gap)
            with Image.open(path) as panel:
                canvas.paste(panel.convert("RGB"), (x, y))
            draw.text((x + 6, y + height + 7), f"{tile['label']}   /   {tile['seconds']:.2f} s",
                      font=label, fill="#dbe7e8")
    canvas.save(output)


def render(args):
    import bpy
    from mathutils import Vector

    sys.path.insert(0, str(Path(__file__).resolve().parent))
    from retarget import load_asset, motion_action, scene_frame

    report = json.loads(args.qa.read_text(encoding="utf8"))
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.fps = report["fps"]
    load_asset(args.input)
    rig = next(obj for obj in scene.objects if obj.type == "ARMATURE" and obj.name == report["armature"])
    motion_action(rig)
    height = (rig.matrix_world @ rig.data.bones["head"].head_local).z + 0.2
    ground = 0.0
    scene.render.engine = "BLENDER_EEVEE"
    scene.eevee.taa_render_samples = 24
    scene.render.resolution_x = 285
    scene.render.resolution_y = 340
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "PNG"
    scene.world = bpy.data.worlds.new("QA studio")
    scene.world.color = (0.24, 0.24, 0.24)
    scene.view_settings.view_transform = "AgX"

    bpy.ops.mesh.primitive_plane_add(size=200, location=(0, 0, ground))
    plane = bpy.context.object
    material = bpy.data.materials.new("Matte dock QA floor")
    material.diffuse_color = (0.21, 0.27, 0.29, 1)
    material.use_nodes = True
    shader = material.node_tree.nodes.get("Principled BSDF")
    shader.inputs["Base Color"].default_value = material.diffuse_color
    shader.inputs["Roughness"].default_value = .86
    plane.data.materials.append(material)

    def aim(obj, position, focus):
        obj.location = position
        obj.rotation_euler = (Vector(focus) - obj.location).to_track_quat("-Z", "Y").to_euler()

    def light(name, at, energy, size, color):
        data = bpy.data.lights.new(name, "AREA")
        data.energy, data.shape, data.size, data.color = energy, "DISK", size, color
        obj = bpy.data.objects.new(name, data)
        scene.collection.objects.link(obj)
        aim(obj, at, (0, 0, height * .55))

    light("Warm key", (-3, -4, 5), 450, 3.5, (1.0, .91, .80))
    light("Soft fill", (3, -2, 3), 260, 3.5, (.79, .89, 1.0))
    light("Rim", (1, 2, 4), 420, 2.0, (1.0, .92, .81))

    camera_data = bpy.data.cameras.new("Contact sheet")
    camera_data.type = "ORTHO"
    camera_data.ortho_scale = height * 1.17
    camera = bpy.data.objects.new("Contact sheet", camera_data)
    scene.collection.objects.link(camera)
    scene.camera = camera

    panels = args.out.resolve().parent / f"{args.out.stem}_panels"
    panels.mkdir(exist_ok=True)
    start, end = report["frame_range"]
    frames = [("Start", start), ("25%", start + .25 * (end - start)),
              ("50%", start + .50 * (end - start)), ("75%", start + .75 * (end - start)),
              ("Peak motion", report["peak_limb_movement_frame"])]
    taken = {frame for _, frame in frames[:4]}
    if frames[-1][1] in taken:
        frames.append(("End", end))
    tiles = []
    for column, (label, frame) in enumerate(frames):
        scene_frame(scene, frame)
        tile = {"label": label, "seconds": (frame - start) / report["fps"], "files": []}
        for row, camera_position in enumerate(((0, -4.3, 1.36), (3.2, -3.4, 1.43))):
            aim(camera, camera_position, (0, 0, height * .49))
            path = panels / f"{column:02d}-{row}.png"
            scene.render.filepath = str(path)
            bpy.ops.render.render(write_still=True)
            tile["files"].append(str(path))
        tiles.append(tile)
    manifest = panels / "tiles.json"
    manifest.write_text(json.dumps(tiles, indent=2), encoding="utf8")
    subprocess.run([args.image_python, str(Path(__file__).resolve()), "--assemble",
                    str(manifest), str(args.out.resolve()), args.title], check=True)


if __name__ == "__main__":
    if sys.argv[1:2] == ["--assemble"]:
        assemble(Path(sys.argv[2]), Path(sys.argv[3]), sys.argv[4])
    else:
        parser = argparse.ArgumentParser(description=__doc__)
        for name in ("input", "qa", "out"):
            parser.add_argument(f"--{name}", type=Path, required=True)
        parser.add_argument("--title", default="Animation QA")
        parser.add_argument("--image-python", default="python", help="Python with Pillow installed")
        render(parser.parse_args(sys.argv[sys.argv.index("--") + 1:]))
