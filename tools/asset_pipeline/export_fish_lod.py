"""Offline LOD export; run with Blender --background --python this.py.

Original .blend files and detailed runtime models are read-only. Each modifier
is applied to an independent export copy before the obj.data-based exporter runs.
"""
import json
from pathlib import Path
import sys

import bpy

sys.path.insert(0, str(Path(__file__).resolve().parent))
from export_fish import export

ROOT = Path(__file__).resolve().parents[2]
# Skin, small detail and (only for flying fish) large pectoral triangle budgets.
BUDGETS = {
    "sardine": (300, 160, 0),
    "round-scad": (420, 200, 0),
    "mackerel": (450, 180, 0),
    "flying-fish": (240, 80, 180),
    "trevally": (420, 180, 0),
    "tuna": (520, 180, 0),
}


def triangles(obj):
    obj.data.calc_loop_triangles()
    return len(obj.data.loop_triangles)


def category(obj, slug):
    if slug == "flying-fish" and obj.name.startswith("Folded pectoral"):
        return 2
    if any(m.name.endswith("-skin") for m in obj.data.materials):
        return 0
    if triangles(obj) > 32 or not any(m.name.endswith("-fin") for m in obj.data.materials):
        return 1
    return None  # Keep small fins, sickles, finlets and tail lobes verbatim.


def reduce_copy(original, ratio):
    obj = original.copy()
    obj.data = original.data.copy()
    bpy.context.scene.collection.objects.link(obj)
    original.hide_render = True
    if ratio >= 1 or len(obj.data.polygons) <= 3:
        return obj
    # Protect each object's extrema, including the nose and deep body profile.
    points = [v.co.copy() for v in obj.data.vertices]
    uv_limits = [(min(loop.uv[axis] for loop in obj.data.uv_layers.active.data),
                  max(loop.uv[axis] for loop in obj.data.uv_layers.active.data)) for axis in range(2)]
    extremes = [{min(p[axis] for p in points), max(p[axis] for p in points)} for axis in range(3)]
    group = obj.vertex_groups.new(name="lod-reducible")
    group.add([v.index for v in obj.data.vertices], 1, "REPLACE")
    protected = {min(obj.data.vertices, key=lambda v: v.co[axis]).index for axis in range(3)}
    protected.update(max(obj.data.vertices, key=lambda v: v.co[axis]).index for axis in range(3))
    group.add(list(protected), 0, "REPLACE")
    modifier = obj.modifiers.new("Offline LOD", "DECIMATE")
    modifier.ratio = ratio
    modifier.vertex_group = group.name
    modifier.vertex_group_factor = 1000
    modifier.use_collapse_triangulate = True
    bpy.ops.object.select_all(action="DESELECT")
    obj.select_set(True)
    bpy.context.view_layer.objects.active = obj
    bpy.ops.object.modifier_apply(modifier=modifier.name)
    assert not obj.modifiers
    # Weighted decimation is not a hard pin: restore the six original extrema.
    anchors = {tuple(min(points, key=lambda p: p[axis])) for axis in range(3)}
    anchors.update(tuple(max(points, key=lambda p: p[axis])) for axis in range(3))
    used = {index for polygon in obj.data.polygons for index in polygon.vertices}
    available = [v for v in obj.data.vertices if v.index in used]
    for anchor in sorted(anchors):
        vertex = min(available, key=lambda v: sum((v.co[a] - anchor[a]) ** 2 for a in range(3)))
        vertex.co = anchor
        available.remove(vertex)
    for vertex in obj.data.vertices:
        for axis in range(3):
            vertex.co[axis] = min(max(vertex.co[axis], min(extremes[axis])), max(extremes[axis]))
    # Decimation can extrapolate UVs past an island and wrap the shared texture.
    for loop in obj.data.uv_layers.active.data:
        for axis, (minimum, maximum) in enumerate(uv_limits):
            loop.uv[axis] = min(max(loop.uv[axis], minimum), maximum)
    obj.data.update()
    for axis in range(3):
        values = [v.co[axis] for v in obj.data.vertices if v.index in used]
        assert abs(min(values) - min(extremes[axis])) < 1e-6, (original.name, axis, "min")
        assert abs(max(values) - max(extremes[axis])) < 1e-6, (original.name, axis, "max")
    return obj


def generate(slug):
    source = ROOT / f"assets/source/fish/{slug}/source/{slug}.blend"
    bpy.ops.wm.open_mainfile(filepath=str(source))
    originals = [o for o in bpy.context.scene.objects if o.type == "MESH" and not o.hide_render]
    totals = [sum(triangles(o) for o in originals if category(o, slug) == c) for c in range(3)]
    for original in originals:
        c = category(original, slug)
        reduce_copy(original, min(1, BUDGETS[slug][c] / totals[c]) if c is not None else 1)
    name = f"fish-{slug}-low"
    out = ROOT / f"src/main/resources/models/realistic/{name}.g3dj"
    result = export(out, name)
    print("LOD_EXPORTED " + json.dumps({"species": slug, **result}), flush=True)
    return result


if __name__ == "__main__":
    for slug in BUDGETS:
        generate(slug)
