"""Lay the two page meshes onto the halves of textures/pages-color.png (from paint.py) and point the paper at it.

  blender -b assets/source/prop/notebook-open/notebook-open.blend --python assets/source/prop/notebook-open/uv_pages.py

Top-down planar UVs: Blender +Y is the head of each page, the page with the smaller X is the left page.
"""
from pathlib import Path

import bpy

HERE = Path(bpy.data.filepath).resolve().parent
pages = sorted((o for o in bpy.data.objects if o.name.startswith("Gently curved blank notebook pages")),
               key=lambda o: (o.matrix_world @ o.data.vertices[0].co).x)
assert len(pages) == 2, [o.name for o in pages]
for half, obj in enumerate(pages):
    pts = [obj.matrix_world @ v.co for v in obj.data.vertices]
    x0, x1 = min(p.x for p in pts), max(p.x for p in pts)
    y0, y1 = min(p.y for p in pts), max(p.y for p in pts)
    print(obj.name, "page", round(x1 - x0, 4), "x", round(y1 - y0, 4))
    uv = obj.data.uv_layers.active.data
    for loop in obj.data.loops:
        p = pts[loop.vertex_index]
        uv[loop.index].uv = (half * .5 + .5 * (p.x - x0) / (x1 - x0), (p.y - y0) / (y1 - y0))
mat = pages[0].data.materials[0]
node = next(n for n in mat.node_tree.nodes if n.type == "TEX_IMAGE")
image = bpy.data.images.load(str(HERE / "textures/pages-color.png"), check_existing=True)
image.filepath = "//textures/pages-color.png"
node.image = image
bpy.ops.wm.save_mainfile(compress=True)
