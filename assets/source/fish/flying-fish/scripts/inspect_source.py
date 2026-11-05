"""Blender check for source editability and packed maps."""
from pathlib import Path

import bpy

root = Path(__file__).resolve().parents[1]
bpy.ops.wm.open_mainfile(filepath=str(root / "source/flying-fish.blend"))
meshes = [o for o in bpy.data.objects if o.type == "MESH" and not o.hide_render]
assert meshes and all(o.data.uv_layers.active for o in meshes)
assert all(m.name.startswith("real-") for o in meshes for m in o.data.materials)
images = [im for im in bpy.data.images if im.source == "FILE"]
assert len(images) == 9 and all(im.packed_file for im in images)
print(f"SOURCE_PASS meshes={len(meshes)} packed_images={len(images)} uv_meshes={len(meshes)}")
