"""Small bpy helpers shared by the Artifact prop recipes (`assets/source/prop/<slug>/model.py`).

Blender +X is a prop's front (runtime +Z), +Y is runtime +X and +Z is up. Every mesh gets a UV map, because the
static exporter requires one, and only the Base Color of a Principled BSDF may be textured.
"""
from __future__ import annotations

import math
from pathlib import Path
from typing import Callable, Iterable, Sequence

import bpy


def reset() -> None:
    bpy.ops.wm.read_factory_settings(use_empty=True)


def collection(name: str):
    group = bpy.data.collections.new(name)
    bpy.context.scene.collection.children.link(group)
    return group


def material(name: str, color, roughness: float = .8, metal: float = 0, texture: Path | None = None):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    shader = mat.node_tree.nodes["Principled BSDF"]
    shader.inputs["Base Color"].default_value = (*color, 1)
    shader.inputs["Roughness"].default_value = roughness
    shader.inputs["Metallic"].default_value = metal
    if texture:
        node = mat.node_tree.nodes.new("ShaderNodeTexImage")
        node.image = bpy.data.images.load(str(texture), check_existing=True)
        mat.node_tree.links.new(node.outputs["Color"], shader.inputs["Base Color"])
    return mat


def _object(group, name: str, mesh, mats: Sequence, smooth: bool):
    for mat in mats:
        mesh.materials.append(mat)
    if smooth:
        mesh.shade_smooth()
    obj = bpy.data.objects.new(name, mesh)
    group.objects.link(obj)
    return obj


def faces(group, name: str, mats, verts, polys, uvs=None, material_index=None, smooth=False):
    """A mesh from explicit polygons; `uvs` holds one (u, v) per polygon corner, in order."""
    mats = mats if isinstance(mats, (list, tuple)) else [mats]
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata([tuple(v) for v in verts], [], [tuple(p) for p in polys])
    layer = mesh.uv_layers.new(name="UVMap")
    flat = list(uvs) if uvs is not None else [(0.0, 0.0)] * sum(len(p) for p in polys)
    for loop, uv in zip(range(len(mesh.loops)), flat):
        layer.uv[loop].vector = uv
    if material_index:
        for poly, index in zip(mesh.polygons, material_index):
            poly.material_index = index
    mesh.validate()
    return _object(group, name, mesh, mats, smooth)


def surface(group, name: str, mat, nu: int, nv: int, point: Callable[[float, float], Sequence[float]],
            uv_rect=(0, 0, 1, 1), smooth=True, close_u=False):
    """A parametric sheet: point(u, v) for u, v in [0, 1]; UVs map the sheet onto `uv_rect` (u0, v0, u1, v1)."""
    u0, v0, u1, v1 = uv_rect
    cols = nu if close_u else nu + 1
    verts = [point(i / nu, j / nv) for j in range(nv + 1) for i in range(cols)]
    polys, uvs = [], []
    for j in range(nv):
        for i in range(nu):
            a = j * cols + i
            b = j * cols + (i + 1) % cols if close_u else a + 1
            c, d = b + cols, a + cols
            polys.append((a, b, c, d))
            for (ii, jj) in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1)):
                uvs.append((u0 + (u1 - u0) * ii / nu, v0 + (v1 - v0) * jj / nv))
    return faces(group, name, mat, verts, polys, uvs, smooth=smooth)


def box(group, name: str, mat, center, size, bevel: float = 0, segments: int = 2):
    bpy.ops.mesh.primitive_cube_add(size=1, location=center)
    obj = bpy.context.object
    for old in list(obj.users_collection):
        old.objects.unlink(obj)
    group.objects.link(obj)
    obj.name = name
    obj.scale = size
    obj.data.materials.append(mat)
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    if bevel:
        mod = obj.modifiers.new("Bevel", "BEVEL")
        mod.width = bevel
        mod.segments = segments
        mod.limit_method = "ANGLE"
    return obj


def lathe(group, name: str, mat, profile: Sequence[tuple[float, float]], segments: int = 48,
          axis: str = "Z", uv_rect=(0, 0, 1, 1), smooth=True, start: float = 0):
    """Revolve (radius, height) points around `axis` ("X" or "Z"); u runs around from angle `start` (radians,
    counter-clockwise from +X seen from above, or from +Y around X), and v runs along the profile."""
    def point(u, v):
        k = v * (len(profile) - 1)
        i = min(int(k), len(profile) - 2)
        t = k - i
        r = profile[i][0] + (profile[i + 1][0] - profile[i][0]) * t
        h = profile[i][1] + (profile[i + 1][1] - profile[i][1]) * t
        a = 2 * math.pi * u + start
        if axis == "X":
            return (h, r * math.cos(a), r * math.sin(a))
        return (r * math.cos(a), r * math.sin(a), h)
    return surface(group, name, mat, segments, len(profile) - 1, point, uv_rect, smooth)


def disc(group, name: str, mat, center, radius: float, segments: int = 48, uv_rect=(0, 0, 1, 1), normal="Z"):
    """A flat round cap whose UVs map the circle onto the inscribed disc of `uv_rect`."""
    u0, v0, u1, v1 = uv_rect
    cx, cy, cz = center
    verts, uvs = [], []
    for i in range(segments):
        a = 2 * math.pi * i / segments
        c, s = math.cos(a), math.sin(a)
        verts.append((cx + radius * c, cy + radius * s, cz) if normal == "Z" else (cx, cy + radius * c, cz + radius * s))
        uvs.append((u0 + (u1 - u0) * (.5 + .5 * c), v0 + (v1 - v0) * (.5 + .5 * s)))
    return faces(group, name, mat, verts, [tuple(range(segments))], uvs)


def tube(group, name: str, mat, path: Sequence[Sequence[float]], radius: float, sides: int = 8):
    """A thin round tube along a polyline (cords, wire, nails)."""
    from mathutils import Vector
    pts = [Vector(p) for p in path]
    verts, polys = [], []
    up = Vector((0, 0, 1))
    for k, p in enumerate(pts):
        d = (pts[min(k + 1, len(pts) - 1)] - pts[max(k - 1, 0)]).normalized()
        side = d.cross(up if abs(d.dot(up)) < .9 else Vector((1, 0, 0))).normalized()
        other = d.cross(side).normalized()
        for s in range(sides):
            a = 2 * math.pi * s / sides
            verts.append(p + (side * math.cos(a) + other * math.sin(a)) * radius)
    for k in range(len(pts) - 1):
        for s in range(sides):
            a, b = k * sides + s, k * sides + (s + 1) % sides
            polys.append((a, b, b + sides, a + sides))
    polys.append(tuple(reversed(range(sides))))
    last = (len(pts) - 1) * sides
    polys.append(tuple(range(last, last + sides)))
    return faces(group, name, mat, verts, polys, smooth=True)


def uv_box(box, size: int | tuple[int, int]):
    """Pillow pixel box (left, top, right, bottom) to a UV rect (u0, v0, u1, v1)."""
    w, h = (size, size) if isinstance(size, int) else size
    left, top, right, bottom = box
    return left / w, 1 - bottom / h, right / w, 1 - top / h


def place(objects, location=(0, 0, 0), rotation=(0, 0, 0)):
    """Move several objects together as if they were one rigid part (rotation in degrees, XYZ Euler)."""
    from mathutils import Euler, Matrix
    bpy.context.view_layer.update()
    m = Matrix.Translation(location) @ Euler(tuple(math.radians(a) for a in rotation), "XYZ").to_matrix().to_4x4()
    for obj in objects:
        obj.matrix_world = m @ obj.matrix_world
    return objects


def save(here: Path, filename: str) -> None:
    bpy.context.preferences.filepaths.save_version = 0
    bpy.ops.wm.save_as_mainfile(filepath=str(here / filename), compress=True)


def fan(items: Iterable, start: float, stop: float):
    """Evenly spread values from `start` to `stop` over `items`, yielding (item, value)."""
    items = list(items)
    for i, item in enumerate(items):
        yield item, start + (stop - start) * (i / max(1, len(items) - 1))
