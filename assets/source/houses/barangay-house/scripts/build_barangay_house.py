"""Build, verify, render, and export the First-Person Coastal Filipino Barangay House in Blender (bpy).

Run from repository root:
    & 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' --background --factory-startup --python-exit-code 1 \
      --python assets/source/houses/barangay-house/scripts/build_barangay_house.py

Exact Coordinate System (Blender metres, scale = 1.0):
    Origin (0, 0, 0): Front-left exterior corner of main house at ground level.
    +X = Right (0.0 .. 6.0m)
    +Y = Back/Interior (0.0 .. 5.0m); Porch overhang Y = -1.5 .. 0.0m
    +Z = Up; Floor slab Z = 0.00 .. 0.10m (interior floor = Z 0.10m)
"""
from __future__ import annotations

import json
import math
from pathlib import Path
import random
import shutil
import sys

import bpy
import bmesh
from mathutils import Euler, Matrix, Vector
from mathutils.bvhtree import BVHTree

SCRIPT_DIR = Path(__file__).resolve().parent
ASSET_DIR = SCRIPT_DIR.parent
REPO_ROOT = ASSET_DIR.parents[3]
TEXTURE_DIR = ASSET_DIR / "textures"
SOURCE_BLEND = ASSET_DIR / "source" / "barangay-house.blend"
RUNTIME_DIR = REPO_ROOT / "src" / "main" / "resources" / "models" / "houses" / "barangay-house"
RENDER_DIR = REPO_ROOT / "build" / "verification" / "barangay-house"

sys.path.insert(0, str(SCRIPT_DIR))
import make_textures  # noqa: E402
sys.path.insert(0, str(REPO_ROOT / "tools" / "asset_pipeline"))
from check_zfight import nearby, partition  # noqa: E402

# ---------------------------------------------------------------------------
# Architectural Constants (Exact Blueprint)
# ---------------------------------------------------------------------------
HOUSE_W = 6.00
HOUSE_D = 5.00
PORCH_Y = -1.50
SLAB_Z = 0.10
WALL_T = 0.15
PART_T = 0.08
SPLIT_Z = 1.20
PART_TOP_Z = 2.50

# Interior room division (Main Room left X: 0.15..3.56; Bedroom/CR right X: 3.64..5.85)
X_DIV = 3.60
Y_CR_DIV = 3.35

# Doorway clear openings (exact 1.0m wide x 2.1m high, Z = 0.10..2.20m)
DOOR_Z0 = SLAB_Z
DOOR_Z1 = SLAB_Z + 2.10  # 2.20m
JAMB_T = 0.04
FRONT_DOOR_X0, FRONT_DOOR_X1 = 1.50, 2.50
BED_DOOR_Y0, BED_DOOR_Y1 = 1.11, 2.11
CR_DOOR_Y0, CR_DOOR_Y1 = 3.64, 4.64
INTERIOR_DOORS = {"Door_Bedroom", "Door_CR"}
DOOR_LEAVES = INTERIOR_DOORS | {"Door_Front"}

# Window openings
BED_WIN_X0, BED_WIN_X1 = 4.45, 5.45
CR_VENT_X0, CR_VENT_X1 = 4.45, 5.05

# Symmetrical low-pitch gable roof: ridge along X at Y=1.75m,
# eaves at Z=2.50m (at Y=-1.50m porch and Y=5.00m back wall), peak at Z=3.20m.
Y_RIDGE = 1.75
Z_EAVE = 2.50
Z_PEAK = 3.20
ROOF_HALF_RUN = 3.25  # 5.00 - 1.75 == 1.75 - (-1.50) == 3.25
ROOF_SLOPE = (Z_PEAK - Z_EAVE) / ROOF_HALF_RUN  # 0.70 / 3.25 ~= 0.215385
ROOF_PITCH_RAD = math.atan(ROOF_SLOPE)

# Eave overhangs (total tip-to-tip footprint stays strictly within 6.0m x 6.5m +/- 0.4m)
EAVE_SIDE = 0.18
EAVE_FRONT_Y = -1.62
EAVE_BACK_Y = 5.15

# Material definitions: (Blender Name, texture slug, uv_tile_m, fallback_rgba, rough, metal)
# Preserves all 7 core material names + adds cohesive Trintsera-palette slab, stone, bed, and hardware maps.
MATERIAL_SPECS = [
    ("Mat_Ext_CHB_Weathered", "ext-chb-weathered", 1.60, (0.51, 0.50, 0.47, 1.0), 0.91, 0.00),
    ("Mat_Ext_Plywood_Weathered", "ext-plywood-weathered", 1.50, (0.56, 0.52, 0.46, 1.0), 0.87, 0.00),
    ("Mat_Ext_Yero_Rusty", "ext-yero-rusty", 3.20, (0.47, 0.43, 0.39, 1.0), 0.65, 0.38),
    ("Mat_Int_Cement_Bare", "int-cement-bare", 1.60, (0.56, 0.54, 0.50, 1.0), 0.83, 0.00),
    ("Mat_Int_Plywood_Raw", "int-plywood-raw", 1.55, (0.61, 0.49, 0.37, 1.0), 0.80, 0.00),
    ("Mat_Wood_Framing", "wood-framing", 1.15, (0.36, 0.32, 0.28, 1.0), 0.88, 0.00),
    ("Mat_Roof_Weights", "roof-weights", 0.85, (0.17, 0.17, 0.17, 1.0), 0.90, 0.00),
    ("Mat_Ext_Concrete_Slab", "ext-concrete-slab", 1.40, (0.42, 0.40, 0.37, 1.0), 0.92, 0.00),
    ("Mat_Roof_Stone", "roof-stone", 0.80, (0.40, 0.40, 0.37, 1.0), 0.92, 0.00),
    ("Mat_Bed_Mattress", "bed-mattress", 0.95, (0.64, 0.60, 0.49, 1.0), 0.92, 0.00),
    ("Mat_Bed_Blanket_Parents", "bed-blanket-parents", 0.90, (0.37, 0.48, 0.45, 1.0), 0.91, 0.00),
    ("Mat_Bed_Blanket_Boys", "bed-blanket-boys", 0.90, (0.36, 0.44, 0.49, 1.0), 0.91, 0.00),
    ("Mat_Bed_Pillow", "bed-pillow", 0.60, (0.79, 0.74, 0.64, 1.0), 0.92, 0.00),
    ("Mat_Metal_Hardware", "metal-hardware", 0.55, (0.29, 0.29, 0.30, 1.0), 0.58, 0.68),
    ("Mat_Ceramic_Enamel", "ceramic-enamel", 0.75, (0.83, 0.81, 0.75, 1.0), 0.38, 0.00),
    ("Mat_Plastic_Coastal_Blue", "plastic-coastal-blue", 0.75, (0.24, 0.42, 0.49, 1.0), 0.48, 0.00),
    ("Mat_Terracotta_Accent", "terracotta-accent", 0.65, (0.64, 0.39, 0.26, 1.0), 0.76, 0.00),
    ("Mat_Foliage_Coastal", "foliage-coastal", 0.60, (0.28, 0.36, 0.23, 1.0), 0.74, 0.00),
    ("Mat_Stainless_Pot", "stainless-pot", 0.60, (0.61, 0.61, 0.59, 1.0), 0.35, 0.80),
    ("Mat_Screen_Dark", "screen-dark", 0.60, (0.11, 0.14, 0.17, 1.0), 0.26, 0.10),
    ("Mat_Home_Decals", "home-decals", 1.00, (0.85, 0.82, 0.76, 1.0), 0.65, 0.00),
    ("Mat_Int_Terrazzo_Tile", "int-terrazzo-tile", 1.60, (0.59, 0.56, 0.48, 1.0), 0.76, 0.00),
    ("Mat_Banig_Weave", "banig-weave", 0.72, (0.76, 0.69, 0.55, 1.0), 0.85, 0.00),
    ("Mat_Wall_Prints", "wall-prints", 1.00, (0.90, 0.88, 0.82, 1.0), 0.78, 0.00),
]
MAT_TILE_M = {name: tile for name, _, tile, _, _, _ in MATERIAL_SPECS}
MAT_SLUGS = {name: slug for name, slug, _, _, _, _ in MATERIAL_SPECS}


def atlas_cell(
    col: int,
    row: int,
    sub_u: tuple[float, float] = (0.0, 1.0),
    sub_y: tuple[float, float] = (0.0, 1.0),
    pad: float = 0.0035,
) -> tuple[float, float, float, float]:
    """Return Blender UV rect (u0, v0, u1, v1) for cell (col, row) in 4x4 PNG atlas (row 0 = top)."""
    u_base = col * 0.25
    v_base = 1.0 - (row + 1) * 0.25
    u0 = u_base + sub_u[0] * 0.25 + pad
    u1 = u_base + sub_u[1] * 0.25 - pad
    v1 = v_base + (1.0 - sub_y[0]) * 0.25 - pad
    v0 = v_base + (1.0 - sub_y[1]) * 0.25 + pad
    return (u0, v0, u1, v1)


DECAL_ATLAS: dict[str, tuple[float, float, float, float]] = {
    "family_portrait": atlas_cell(0, 0),
    "coastal_seascape": atlas_cell(1, 0),
    "last_supper_altar": atlas_cell(2, 0),
    "calendar_nov": atlas_cell(3, 0),
    "wall_clock": atlas_cell(0, 1),
    "tv_news": atlas_cell(1, 1, sub_u=(.045, .955), sub_y=(.025, .435), pad=.001),
    "tv_weather": atlas_cell(1, 1, sub_u=(.045, .955), sub_y=(.50, .907), pad=.001),
    "radio_front": atlas_cell(2, 1),
    "stove_top": atlas_cell(3, 1, sub_u=(0.04, 0.96), sub_y=(0.05, 0.70), pad=0.002),
    "stove_panel": atlas_cell(3, 1, sub_u=(0.04, 0.96), sub_y=(0.72, 0.98), pad=0.002),
    "tide_chart_poster": atlas_cell(0, 2),
    "rice_sack_print": atlas_cell(1, 2),
    "diploma_cert": atlas_cell(2, 2),
    "pantry_toyo": atlas_cell(3, 2, sub_u=(0.02, 0.98), sub_y=(0.01, 0.24), pad=0.0015),
    "pantry_suka": atlas_cell(3, 2, sub_u=(0.02, 0.98), sub_y=(0.26, 0.49), pad=0.0015),
    "pantry_sardinas": atlas_cell(3, 2, sub_u=(0.02, 0.98), sub_y=(0.51, 0.74), pad=0.0015),
    "pantry_kape": atlas_cell(3, 2, sub_u=(0.02, 0.98), sub_y=(0.76, 0.99), pad=0.0015),
    "book_notebook": atlas_cell(0, 3),
    "welcome_plaque": atlas_cell(2, 3),
    "kids_sea_drawing": atlas_cell(3, 3),
}


def print_cell(col: int, row: int, pad: float = 0.002) -> tuple[float, float, float, float]:
    """Blender UV rect (u0, v0, u1, v1) for cell (col, row) of the 2x2 `wall-prints` atlas (row 0 = top)."""
    return (col * 0.5 + pad, 1.0 - (row + 1) * 0.5 + pad, (col + 1) * 0.5 - pad, 1.0 - row * 0.5 - pad)


# High-resolution framed prints (make_prints.py -> make_decals.gen_wall_prints).
PRINT_ATLAS: dict[str, tuple[float, float, float, float]] = {
    "calendar_nov": print_cell(0, 0),
    "diploma_cert": print_cell(1, 0),
    "tide_chart_poster": print_cell(0, 1),
}
# Fridge-door decals packed in tile (1,3): pixel rects (x0, y0, x1, y1) of the 512 px tile, as in make_decals.FRIDGE_DECALS
FRIDGE_DECAL_PX = {
    "fridge_badge": (16, 16, 496, 76),
    "fridge_list": (16, 96, 200, 336),
    "fridge_photo": (220, 96, 380, 216),
    "fridge_calendar": (220, 236, 360, 436),
    "fridge_sogod": (400, 96, 496, 192),
    "fridge_leyte": (400, 212, 496, 308),
    "fridge_drawing": (16, 356, 200, 496),
    "fridge_fish": (380, 336, 496, 452),
}
FRIDGE_DECAL_M_PER_PX = 0.00045  # printed size on the door, so each decal keeps its pixel proportions
for _name, (_x0, _y0, _x1, _y1) in FRIDGE_DECAL_PX.items():
    DECAL_ATLAS[_name] = atlas_cell(1, 3, sub_u=(_x0 / 512, _x1 / 512), sub_y=(_y0 / 512, _y1 / 512), pad=0.0015)


def roof_z(y: float) -> float:
    """Underside plane of rafters along Y."""
    return Z_PEAK - abs(y - Y_RIDGE) * ROOF_SLOPE


def clear_scene() -> None:
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.unit_settings.system = "METRIC"
    scene.unit_settings.scale_length = 1.0


def ensure_collections() -> dict[str, bpy.types.Collection]:
    names = [
        "Exterior_Shell",
        "Interior_Partitions",
        "Roof_Structure",
        "Doors_Windows",
        "BuiltIns",
        "Interior_Furniture",
    ]
    cols = {}
    for name in names:
        col = bpy.data.collections.new(name)
        bpy.context.scene.collection.children.link(col)
        cols[name] = col
    return cols


def load_image(path: Path, colorspace: str) -> bpy.types.Image:
    img = bpy.data.images.load(str(path), check_existing=True)
    img.colorspace_settings.name = colorspace
    return img


def build_materials() -> dict[str, bpy.types.Material]:
    """Create all 7 export-safe Principled BSDF materials wired to PNG PBR maps."""
    make_textures.generate_all(TEXTURE_DIR)
    mats = {}
    for name, slug, _tile, fallback, rough, metal in MATERIAL_SPECS:
        mat = bpy.data.materials.new(name=name)
        if mat.node_tree is None:
            mat.use_nodes = True
        nt = mat.node_tree
        nt.nodes.clear()

        out = nt.nodes.new("ShaderNodeOutputMaterial")
        out.location = (450, 0)
        bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
        bsdf.location = (150, 0)
        bsdf.inputs["Base Color"].default_value = fallback
        bsdf.inputs["Roughness"].default_value = rough
        bsdf.inputs["Metallic"].default_value = metal
        nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])

        # Base Color (sRGB PNG)
        col_tex = nt.nodes.new("ShaderNodeTexImage")
        col_tex.location = (-360, 260)
        col_tex.image = load_image(TEXTURE_DIR / f"{slug}-color.png", "sRGB")
        col_tex.projection = "FLAT"
        col_tex.extension = "REPEAT"
        nt.links.new(col_tex.outputs["Color"], bsdf.inputs["Base Color"])

        # Surface ORM (Linear PNG: R=Roughness, G=Metallic, B=AO)
        surf_tex = nt.nodes.new("ShaderNodeTexImage")
        surf_tex.location = (-460, -20)
        surf_tex.image = load_image(TEXTURE_DIR / f"{slug}-surface.png", "Non-Color")
        surf_tex.projection = "FLAT"
        surf_tex.extension = "REPEAT"
        sep = nt.nodes.new("ShaderNodeSeparateColor")
        sep.location = (-160, -20)
        nt.links.new(surf_tex.outputs["Color"], sep.inputs["Color"])
        nt.links.new(sep.outputs["Red"], bsdf.inputs["Roughness"])
        nt.links.new(sep.outputs["Green"], bsdf.inputs["Metallic"])

        # Tangent Normal Map (Linear OpenGL +Y PNG)
        norm_tex = nt.nodes.new("ShaderNodeTexImage")
        norm_tex.location = (-460, -320)
        norm_tex.image = load_image(TEXTURE_DIR / f"{slug}-normal.png", "Non-Color")
        norm_tex.projection = "FLAT"
        norm_tex.extension = "REPEAT"
        norm_map = nt.nodes.new("ShaderNodeNormalMap")
        norm_map.location = (-160, -320)
        norm_map.space = "TANGENT"
        norm_map.inputs["Strength"].default_value = 0.85
        nt.links.new(norm_tex.outputs["Color"], norm_map.inputs["Color"])
        nt.links.new(norm_map.outputs["Normal"], bsdf.inputs["Normal"])

        mats[name] = mat
    return mats


# ---------------------------------------------------------------------------
# Solid Manifold Geometry Helpers (with Clean Box-Projected UVs)
# ---------------------------------------------------------------------------
def box_project_uvs(bm: bmesh.types.BMesh, mat_names: list[str], extra_offset: Vector = Vector((0, 0, 0))) -> None:
    """Assign clean world-scale box-projected UVs to every non-custom face loop."""
    uv_layer = bm.loops.layers.uv.verify()
    u_shift_layer = bm.faces.layers.float.get("u_shift")
    custom_uv_layer = bm.faces.layers.int.get("custom_uv")
    for face in bm.faces:
        if custom_uv_layer is not None and face[custom_uv_layer] == 1:
            continue
        n = face.normal
        ax, ay, az = abs(n.x), abs(n.y), abs(n.z)
        mname = mat_names[face.material_index] if face.material_index < len(mat_names) else mat_names[0]
        tile = MAT_TILE_M.get(mname, 1.2)
        u_shift = face[u_shift_layer] if u_shift_layer is not None else 0.0
        for loop in face.loops:
            p = loop.vert.co + extra_offset
            if az >= ax and az >= ay:
                u, v = p.x / tile + u_shift, p.y / tile
            elif ax >= ay:
                u, v = p.y / tile + u_shift, p.z / tile
            else:
                u, v = p.x / tile + u_shift, p.z / tile
            if mname == "Mat_Int_Cement_Bare" and az < max(ax, ay):
                # Reserve the base of the plaster map for the wall's damp band.
                v = (p.z - SLAB_Z) / tile
            loop[uv_layer].uv = (u, v)


def add_box(
    bm: bmesh.types.BMesh,
    x0: float,
    x1: float,
    y0: float,
    y1: float,
    z0: float,
    z1: float,
    mat_idx: int = 0,
    face_mats: dict[str, int] | None = None,
) -> list[bmesh.types.BMFace]:
    """Create a closed manifold axis-aligned box with outward-facing normals.

    face_mats optional keys: 'xmin', 'xmax', 'ymin', 'ymax', 'zmin', 'zmax'.
    """
    if x1 <= x0 + 1e-6 or y1 <= y0 + 1e-6 or z1 <= z0 + 1e-6:
        return []
    v000 = bm.verts.new((x0, y0, z0))
    v100 = bm.verts.new((x1, y0, z0))
    v110 = bm.verts.new((x1, y1, z0))
    v010 = bm.verts.new((x0, y1, z0))
    v001 = bm.verts.new((x0, y0, z1))
    v101 = bm.verts.new((x1, y0, z1))
    v111 = bm.verts.new((x1, y1, z1))
    v011 = bm.verts.new((x0, y1, z1))

    fm = face_mats or {}
    specs = [
        ((v000, v010, v110, v100), fm.get("zmin", mat_idx)),
        ((v001, v101, v111, v011), fm.get("zmax", mat_idx)),
        ((v000, v100, v101, v001), fm.get("ymin", mat_idx)),
        ((v110, v010, v011, v111), fm.get("ymax", mat_idx)),
        ((v010, v000, v001, v011), fm.get("xmin", mat_idx)),
        ((v100, v110, v111, v101), fm.get("xmax", mat_idx)),
    ]
    faces = []
    for verts, midx in specs:
        f = bm.faces.new(verts)
        f.material_index = midx
        faces.append(f)
    return faces


def add_beveled_box(
    bm: bmesh.types.BMesh,
    x0: float,
    x1: float,
    y0: float,
    y1: float,
    z0: float,
    z1: float,
    bevel: float,
    mat_idx: int = 0,
    segments: int = 2,
) -> None:
    """Closed box with rounded edges (enamel appliance bodies and doors)."""
    faces = add_box(bm, x0, x1, y0, y1, z0, z1, mat_idx)
    edges = list({e for f in faces for e in f.edges})
    bmesh.ops.bevel(bm, geom=edges, offset=bevel, offset_type="OFFSET", segments=segments,
                    profile=0.5, affect="EDGES", clamp_overlap=True)


def add_sloped_hex(
    bm: bmesh.types.BMesh,
    x0: float,
    x1: float,
    y0: float,
    y1: float,
    z_bot_y0: float,
    z_bot_y1: float,
    z_top_y0: float,
    z_top_y1: float,
    face_mats: dict[str, int],
    default_mat: int = 0,
) -> list[bmesh.types.BMFace]:
    """Create a closed manifold hexahedron whose bottom/top heights vary linearly along Y."""
    if x1 <= x0 + 1e-6 or y1 <= y0 + 1e-6:
        return []
    if (z_top_y0 - z_bot_y0) <= 1e-5 and (z_top_y1 - z_bot_y1) <= 1e-5:
        return []
    # Clamp degenerate wedge end slightly if needed so every face is non-degenerate
    z_top_y0 = max(z_top_y0, z_bot_y0 + 1e-4)
    z_top_y1 = max(z_top_y1, z_bot_y1 + 1e-4)

    v000 = bm.verts.new((x0, y0, z_bot_y0))
    v100 = bm.verts.new((x1, y0, z_bot_y0))
    v110 = bm.verts.new((x1, y1, z_bot_y1))
    v010 = bm.verts.new((x0, y1, z_bot_y1))
    v001 = bm.verts.new((x0, y0, z_top_y0))
    v101 = bm.verts.new((x1, y0, z_top_y0))
    v111 = bm.verts.new((x1, y1, z_top_y1))
    v011 = bm.verts.new((x0, y1, z_top_y1))

    specs = [
        ((v000, v010, v110, v100), face_mats.get("zmin", default_mat)),
        ((v001, v101, v111, v011), face_mats.get("zmax", default_mat)),
        ((v000, v100, v101, v001), face_mats.get("ymin", default_mat)),
        ((v110, v010, v011, v111), face_mats.get("ymax", default_mat)),
        ((v010, v000, v001, v011), face_mats.get("xmin", default_mat)),
        ((v100, v110, v111, v101), face_mats.get("xmax", default_mat)),
    ]
    faces = []
    for verts, midx in specs:
        f = bm.faces.new(verts)
        f.material_index = midx
        faces.append(f)
    return faces


def add_beam(
    bm: bmesh.types.BMesh,
    p0: Vector,
    p1: Vector,
    width: float,
    depth: float,
    mat_idx: int = 0,
    up_hint: Vector = Vector((0, 0, 1)),
) -> None:
    """Create a closed manifold rectangular timber beam from p0 to p1."""
    axis = p1 - p0
    length = axis.length
    if length < 1e-5:
        return
    fwd = axis / length
    if abs(fwd.dot(up_hint)) > 0.98:
        up_hint = Vector((1, 0, 0))
    side = fwd.cross(up_hint).normalized()
    up = side.cross(fwd).normalized()

    hw, hd = width * 0.5, depth * 0.5
    ring0 = [
        bm.verts.new(p0 - side * hw - up * hd),
        bm.verts.new(p0 + side * hw - up * hd),
        bm.verts.new(p0 + side * hw + up * hd),
        bm.verts.new(p0 - side * hw + up * hd),
    ]
    ring1 = [
        bm.verts.new(p1 - side * hw - up * hd),
        bm.verts.new(p1 + side * hw - up * hd),
        bm.verts.new(p1 + side * hw + up * hd),
        bm.verts.new(p1 - side * hw + up * hd),
    ]
    # End caps + 4 sides
    f_start = bm.faces.new((ring0[0], ring0[3], ring0[2], ring0[1]))
    f_end = bm.faces.new((ring1[0], ring1[1], ring1[2], ring1[3]))
    f_start.material_index = mat_idx
    f_end.material_index = mat_idx
    for i in range(4):
        j = (i + 1) % 4
        f = bm.faces.new((ring0[i], ring0[j], ring1[j], ring1[i]))
        f.material_index = mat_idx


def add_tapered_footing(
    bm: bmesh.types.BMesh,
    cx: float,
    cy: float,
    z0: float,
    z1: float,
    w_bot: float,
    w_top: float,
    mat_idx: int = 0,
) -> None:
    """Create a closed manifold tapered concrete pier footing (Trintsera village style)."""
    hb, ht = w_bot * 0.5, w_top * 0.5
    b = [
        bm.verts.new((cx - hb, cy - hb, z0)),
        bm.verts.new((cx + hb, cy - hb, z0)),
        bm.verts.new((cx + hb, cy + hb, z0)),
        bm.verts.new((cx - hb, cy + hb, z0)),
    ]
    t = [
        bm.verts.new((cx - ht, cy - ht, z1)),
        bm.verts.new((cx + ht, cy - ht, z1)),
        bm.verts.new((cx + ht, cy + ht, z1)),
        bm.verts.new((cx - ht, cy + ht, z1)),
    ]
    bm.faces.new((b[0], b[3], b[2], b[1])).material_index = mat_idx
    bm.faces.new((t[0], t[1], t[2], t[3])).material_index = mat_idx
    for i in range(4):
        j = (i + 1) % 4
        bm.faces.new((b[i], b[j], t[j], t[i])).material_index = mat_idx


def add_rounded_cushion(
    bm: bmesh.types.BMesh,
    x0: float,
    x1: float,
    y0: float,
    y1: float,
    z0: float,
    z1: float,
    mat_idx: int = 0,
    bevel: float = 0.028,
    dome: float = 0.015,
) -> None:
    """Create a closed manifold softly beveled mattress or pillow cushion."""
    cx, cy = 0.5 * (x0 + x1), 0.5 * (y0 + y1)
    hx, hy = 0.5 * (x1 - x0), 0.5 * (y1 - y0)
    h = z1 - z0
    bx = min(bevel, hx * 0.42)
    by = min(bevel, hy * 0.42)
    bz = min(bevel, h * 0.40)

    def rect_ring(rx: float, ry: float, z: float) -> list[bmesh.types.BMVert]:
        return [
            bm.verts.new((cx - rx, cy - ry, z)),
            bm.verts.new((cx + rx, cy - ry, z)),
            bm.verts.new((cx + rx, cy + ry, z)),
            bm.verts.new((cx - rx, cy + ry, z)),
        ]

    r0 = rect_ring(hx - bx * 0.65, hy - by * 0.65, z0)
    r1 = rect_ring(hx, hy, z0 + bz)
    r2 = rect_ring(hx, hy, z1 - bz)
    r3 = rect_ring(hx - bx, hy - by, z1)

    bm.faces.new((r0[0], r0[3], r0[2], r0[1])).material_index = mat_idx
    for ra, rb in ((r0, r1), (r1, r2), (r2, r3)):
        for i in range(4):
            j = (i + 1) % 4
            bm.faces.new((ra[i], ra[j], rb[j], rb[i])).material_index = mat_idx

    if dome > 1e-4:
        top_c = bm.verts.new((cx, cy, z1 + dome))
        for i in range(4):
            j = (i + 1) % 4
            bm.faces.new((r3[i], r3[j], top_c)).material_index = mat_idx
    else:
        bm.faces.new((r3[0], r3[1], r3[2], r3[3])).material_index = mat_idx


def add_cylinder(
    bm: bmesh.types.BMesh,
    cx: float,
    cy: float,
    z0: float,
    z1: float,
    r_bot: float,
    r_top: float,
    segs: int = 16,
    mat_idx: int = 0,
    axis: str = "Z",
    rot_euler: tuple[float, float, float] | None = None,
) -> None:
    """Create a closed manifold cylinder/frustum (default vertical Z; optional X/Y axis or Euler rotation)."""
    if z1 <= z0 + 1e-5 or r_bot <= 1e-5 or r_top <= 1e-5:
        return
    hz = 0.5 * (z1 - z0)
    cz = 0.5 * (z0 + z1)
    center = Vector((cx, cy, cz))
    if rot_euler is not None:
        rmat = Euler(rot_euler, "XYZ").to_matrix()
    elif axis == "X":
        rmat = Euler((0.0, math.pi * 0.5, 0.0), "XYZ").to_matrix()
    elif axis == "Y":
        rmat = Euler((math.pi * 0.5, 0.0, 0.0), "XYZ").to_matrix()
    else:
        rmat = Matrix.Identity(3)

    bot = []
    top = []
    for i in range(segs):
        a = i * math.tau / segs
        ca, sa = math.cos(a), math.sin(a)
        bot.append(bm.verts.new(center + rmat @ Vector((ca * r_bot, sa * r_bot, -hz))))
        top.append(bm.verts.new(center + rmat @ Vector((ca * r_top, sa * r_top, +hz))))

    bm.faces.new(tuple(reversed(bot))).material_index = mat_idx
    bm.faces.new(tuple(top)).material_index = mat_idx
    for i in range(segs):
        j = (i + 1) % segs
        bm.faces.new((bot[i], bot[j], top[j], top[i])).material_index = mat_idx


def add_horizontal_cylinder(
    bm: bmesh.types.BMesh,
    cx: float,
    cy: float,
    cz: float,
    length: float,
    r_bot: float,
    r_top: float,
    axis: str = "X",
    segs: int = 16,
    mat_idx: int = 0,
) -> None:
    """Create a closed manifold cylinder centered at (cx, cy, cz) with axial `length` along X or Y."""
    add_cylinder(bm, cx, cy, cz - length * 0.5, cz + length * 0.5, r_bot, r_top, segs=segs, mat_idx=mat_idx, axis=axis)


def add_hollow_vessel(
    bm: bmesh.types.BMesh,
    cx: float,
    cy: float,
    z0: float,
    z1: float,
    r_bot: float,
    r_top: float,
    wall_t: float = 0.015,
    floor_t: float = 0.018,
    segs: int = 16,
    mat_idx: int = 0,
) -> None:
    """Create a closed manifold open-top hollow vessel (drum, bucket, basin, pot, bowl, mug)."""
    r_in_bot = max(0.006, r_bot - wall_t)
    r_in_top = max(0.006, r_top - wall_t)
    z_in_bot = min(z1 - 0.01, z0 + floor_t)

    ob, ot, it, ib = [], [], [], []
    for i in range(segs):
        a = i * math.tau / segs
        ca, sa = math.cos(a), math.sin(a)
        ob.append(bm.verts.new((cx + ca * r_bot, cy + sa * r_bot, z0)))
        ot.append(bm.verts.new((cx + ca * r_top, cy + sa * r_top, z1)))
        it.append(bm.verts.new((cx + ca * r_in_top, cy + sa * r_in_top, z1)))
        ib.append(bm.verts.new((cx + ca * r_in_bot, cy + sa * r_in_bot, z_in_bot)))

    bm.faces.new(tuple(reversed(ob))).material_index = mat_idx
    bm.faces.new(tuple(ib)).material_index = mat_idx
    for i in range(segs):
        j = (i + 1) % segs
        bm.faces.new((ob[i], ob[j], ot[j], ot[i])).material_index = mat_idx
        bm.faces.new((ot[i], ot[j], it[j], it[i])).material_index = mat_idx
        bm.faces.new((it[i], it[j], ib[j], ib[i])).material_index = mat_idx


def add_ring_band(
    bm: bmesh.types.BMesh,
    cx: float,
    cy: float,
    z0: float,
    z1: float,
    r_in: float,
    r_out: float,
    segs: int = 18,
    mat_idx: int = 0,
) -> None:
    """Create a closed manifold open-center annular band (barrel rib / collar) with no floor disk."""
    ob, ot, it, ib = [], [], [], []
    for i in range(segs):
        a = i * math.tau / segs
        ca, sa = math.cos(a), math.sin(a)
        ob.append(bm.verts.new((cx + ca * r_out, cy + sa * r_out, z0)))
        ot.append(bm.verts.new((cx + ca * r_out, cy + sa * r_out, z1)))
        it.append(bm.verts.new((cx + ca * r_in, cy + sa * r_in, z1)))
        ib.append(bm.verts.new((cx + ca * r_in, cy + sa * r_in, z0)))

    for i in range(segs):
        j = (i + 1) % segs
        bm.faces.new((ob[i], ob[j], ot[j], ot[i])).material_index = mat_idx
        bm.faces.new((ot[i], ot[j], it[j], it[i])).material_index = mat_idx
        bm.faces.new((it[i], it[j], ib[j], ib[i])).material_index = mat_idx
        bm.faces.new((ib[i], ib[j], ob[j], ob[i])).material_index = mat_idx


def add_ellipsoid(
    bm: bmesh.types.BMesh,
    cx: float,
    cy: float,
    cz: float,
    rx: float,
    ry: float,
    rz: float,
    seg_u: int = 14,
    seg_v: int = 8,
    mat_idx: int = 0,
) -> None:
    """Create a closed manifold ellipsoid (for ceramic toilet bowl, lamp globes, foliage, fruits)."""
    south = bm.verts.new((cx, cy, cz - rz))
    north = bm.verts.new((cx, cy, cz + rz))
    rings = []
    for iv in range(1, seg_v):
        phi = -math.pi * 0.5 + math.pi * iv / seg_v
        cphi, sphi = math.cos(phi), math.sin(phi)
        ring = []
        for iu in range(seg_u):
            theta = iu * math.tau / seg_u
            ring.append(bm.verts.new((
                cx + rx * cphi * math.cos(theta),
                cy + ry * cphi * math.sin(theta),
                cz + rz * sphi,
            )))
        rings.append(ring)

    for iu in range(seg_u):
        ju = (iu + 1) % seg_u
        bm.faces.new((south, rings[0][ju], rings[0][iu])).material_index = mat_idx
        bm.faces.new((north, rings[-1][iu], rings[-1][ju])).material_index = mat_idx
    for r in range(len(rings) - 1):
        ra, rb = rings[r], rings[r + 1]
        for iu in range(seg_u):
            ju = (iu + 1) % seg_u
            bm.faces.new((ra[iu], ra[ju], rb[ju], rb[iu])).material_index = mat_idx


def add_rotated_box(
    bm: bmesh.types.BMesh,
    center: tuple[float, float, float],
    size_xyz: tuple[float, float, float],
    rot_euler: tuple[float, float, float],
    mat_idx: int = 0,
) -> None:
    """Create a closed manifold oriented box centered at `center` with Euler XYZ rotation (radians)."""
    hx, hy, hz = size_xyz[0] * 0.5, size_xyz[1] * 0.5, size_xyz[2] * 0.5
    c = Vector(center)
    rmat = Euler(rot_euler, "XYZ").to_matrix()
    local_pts = [
        Vector((-hx, -hy, -hz)), Vector((+hx, -hy, -hz)), Vector((+hx, +hy, -hz)), Vector((-hx, +hy, -hz)),
        Vector((-hx, -hy, +hz)), Vector((+hx, -hy, +hz)), Vector((+hx, +hy, +hz)), Vector((-hx, +hy, +hz)),
    ]
    v = [bm.verts.new(c + rmat @ p) for p in local_pts]
    for idxs in (
        (0, 3, 2, 1), (4, 5, 6, 7),
        (0, 1, 5, 4), (2, 3, 7, 6),
        (3, 0, 4, 7), (1, 2, 6, 5),
    ):
        bm.faces.new([v[k] for k in idxs]).material_index = mat_idx


def add_potted_plant(
    bm: bmesh.types.BMesh,
    cx: float,
    cy: float,
    z0: float,
    pot_r_bot: float,
    pot_r_top: float,
    pot_h: float,
    leaf_h: float,
    pot_mat: int,
    soil_mat: int,
    leaf_mat: int,
    n_leaves: int = 9,
    seed: int = 1,
) -> None:
    """Create a coastal terracotta potted tropical plant with radiating arched leaf blades."""
    add_hollow_vessel(bm, cx, cy, z0, z0 + pot_h, pot_r_bot, pot_r_top, wall_t=0.016, floor_t=0.02, segs=14, mat_idx=pot_mat)
    # Pot rim collar
    add_hollow_vessel(
        bm, cx, cy, z0 + pot_h - 0.026, z0 + pot_h + 0.004,
        pot_r_top + 0.010, pot_r_top + 0.012, wall_t=0.014, floor_t=0.008, segs=14, mat_idx=pot_mat,
    )
    # Dark soil fill inside pot
    add_cylinder(bm, cx, cy, z0 + 0.025, z0 + pot_h - 0.024, pot_r_bot - 0.018, pot_r_top - 0.018, segs=12, mat_idx=soil_mat)

    rng = random.Random(seed)
    stem_z = z0 + pot_h - 0.02
    for i in range(n_leaves):
        ang = (i / n_leaves) * math.tau + rng.uniform(-0.18, 0.18)
        tier = i % 3
        tilt = math.radians(22.0 + tier * 16.0 + rng.uniform(-4.0, 5.0))
        lh = leaf_h * (0.72 + 0.16 * (2 - tier) + rng.uniform(-0.06, 0.06))
        lw = max(0.032, pot_r_top * (0.42 + 0.08 * (tier == 1)))
        rad_out = pot_r_top * (0.28 + 0.22 * tier)
        lx = cx + math.cos(ang) * (rad_out + math.sin(tilt) * lh * 0.42)
        ly = cy + math.sin(ang) * (rad_out + math.sin(tilt) * lh * 0.42)
        lz = stem_z + math.cos(tilt) * lh * 0.46
        # Rotate leaf around Z by ang and tilt outward around local Y
        add_rotated_box(
            bm,
            (lx, ly, lz),
            (0.012, lw, lh),
            (0.0, tilt, ang),
            mat_idx=leaf_mat,
        )


def ensure_decal_layers(bm: bmesh.types.BMesh) -> None:
    """Create UV + custom_uv layers up front: adding a layer later invalidates existing BMFace refs."""
    bm.loops.layers.uv.verify()
    if bm.faces.layers.int.get("custom_uv") is None:
        bm.faces.layers.int.new("custom_uv")


def map_face_to_rect(
    bm: bmesh.types.BMesh,
    face: bmesh.types.BMFace,
    rect: tuple[float, float, float, float],
    up_hint: Vector = Vector((0, 0, 1)),
    flip_u: bool = False,
) -> None:
    """Project a planar face's loops onto an exact atlas UV rect (u0, v0, u1, v1) right-side-up."""
    uv_layer = bm.loops.layers.uv.verify()
    custom_uv_layer = bm.faces.layers.int.get("custom_uv")
    if custom_uv_layer is None:
        custom_uv_layer = bm.faces.layers.int.new("custom_uv")
    face.normal_update()
    n = face.normal.normalized()
    look = -n
    uh = up_hint
    if abs(look.dot(uh)) > 0.95:
        uh = Vector((0, 1, 0))
    right = look.cross(uh).normalized()
    up = right.cross(look).normalized()

    coords = [(loop.vert.co.dot(right), loop.vert.co.dot(up)) for loop in face.loops]
    min_r = min(p[0] for p in coords)
    max_r = max(p[0] for p in coords)
    min_u = min(p[1] for p in coords)
    max_u = max(p[1] for p in coords)
    span_r = max(max_r - min_r, 1e-6)
    span_u = max(max_u - min_u, 1e-6)
    u0, v0, u1, v1 = rect

    for loop, (pr, pu) in zip(face.loops, coords):
        tr = (pr - min_r) / span_r
        if flip_u:
            tr = 1.0 - tr
        tu = (pu - min_u) / span_u
        loop[uv_layer].uv = (u0 + tr * (u1 - u0), v0 + tu * (v1 - v0))
    face[custom_uv_layer] = 1


def add_decal_box(
    bm: bmesh.types.BMesh,
    x0: float,
    x1: float,
    y0: float,
    y1: float,
    z0: float,
    z1: float,
    front_face: str,  # 'xmin', 'xmax', 'ymin', 'ymax', 'zmin', 'zmax'
    base_mat: int,
    decal_mat: int,
    atlas_rect: tuple[float, float, float, float],
    up_hint: Vector = Vector((0, 0, 1)),
) -> list[bmesh.types.BMFace]:
    """Create a closed manifold box with an atlas-mapped decal on one specified outward face."""
    ensure_decal_layers(bm)
    face_order = ("zmin", "zmax", "ymin", "ymax", "xmin", "xmax")
    faces = add_box(bm, x0, x1, y0, y1, z0, z1, base_mat, face_mats={front_face: decal_mat})
    if faces:
        f_idx = face_order.index(front_face)
        map_face_to_rect(bm, faces[f_idx], atlas_rect, up_hint=up_hint)
    return faces


def add_rotated_decal_box(
    bm: bmesh.types.BMesh,
    center: tuple[float, float, float],
    size: tuple[float, float, float],
    rot_euler: tuple[float, float, float],
    front_face: str,  # 'zmin', 'zmax', 'ymin', 'ymax', 'xmin', 'xmax'
    base_mat: int,
    decal_mat: int,
    atlas_rect: tuple[float, float, float, float],
) -> None:
    """Create a closed manifold rotated box with an atlas-mapped decal on one local face."""
    ensure_decal_layers(bm)
    hx, hy, hz = size[0] * 0.5, size[1] * 0.5, size[2] * 0.5
    c = Vector(center)
    rmat = Euler(rot_euler, "XYZ").to_matrix()
    local_pts = [
        Vector((-hx, -hy, -hz)), Vector((+hx, -hy, -hz)), Vector((+hx, +hy, -hz)), Vector((-hx, +hy, -hz)),
        Vector((-hx, -hy, +hz)), Vector((+hx, -hy, +hz)), Vector((+hx, +hy, +hz)), Vector((-hx, +hy, +hz)),
    ]
    v = [bm.verts.new(c + rmat @ p) for p in local_pts]
    face_defs = (
        ("zmin", (0, 3, 2, 1)),
        ("zmax", (4, 5, 6, 7)),
        ("ymin", (0, 1, 5, 4)),
        ("ymax", (2, 3, 7, 6)),
        ("xmin", (3, 0, 4, 7)),
        ("xmax", (1, 2, 6, 5)),
    )
    up_hint = (rmat @ Vector((0, 1, 0))) if front_face in ("zmin", "zmax") else (rmat @ Vector((0, 0, 1)))
    for fname, idxs in face_defs:
        f = bm.faces.new([v[k] for k in idxs])
        if fname == front_face:
            f.material_index = decal_mat
            map_face_to_rect(bm, f, atlas_rect, up_hint=up_hint)
        else:
            f.material_index = base_mat


def add_decal_disc(
    bm: bmesh.types.BMesh,
    cx: float,
    cy: float,
    cz: float,
    thickness: float,
    radius: float,
    axis: str,  # 'X' or 'Y'
    front_sign: int,  # +1 or -1 along axis
    rim_mat: int,
    decal_mat: int,
    atlas_rect: tuple[float, float, float, float],
    segs: int = 20,
) -> None:
    """Create a closed manifold horizontal disc/clock with an atlas-mapped circular face decal."""
    ensure_decal_layers(bm)
    half = thickness * 0.5
    r0, r1 = [], []
    for i in range(segs):
        a = i * math.tau / segs
        ca, sa = math.cos(a), math.sin(a)
        if axis == "X":
            r0.append(bm.verts.new((cx - half, cy + radius * ca, cz + radius * sa)))
            r1.append(bm.verts.new((cx + half, cy + radius * ca, cz + radius * sa)))
        else:
            r0.append(bm.verts.new((cx + radius * ca, cy - half, cz + radius * sa)))
            r1.append(bm.verts.new((cx + radius * ca, cy + half, cz + radius * sa)))

    # Winding so r0 faces -axis and r1 faces +axis
    if axis == "X":
        f_neg = bm.faces.new(list(reversed(r0)))
        f_pos = bm.faces.new(r1)
        for i in range(segs):
            j = (i + 1) % segs
            bm.faces.new((r0[i], r1[i], r1[j], r0[j])).material_index = rim_mat
    else:
        f_neg = bm.faces.new(r0)
        f_pos = bm.faces.new(list(reversed(r1)))
        for i in range(segs):
            j = (i + 1) % segs
            bm.faces.new((r0[i], r0[j], r1[j], r1[i])).material_index = rim_mat

    front_f = f_pos if front_sign > 0 else f_neg
    back_f = f_neg if front_sign > 0 else f_pos
    back_f.material_index = rim_mat
    front_f.material_index = decal_mat
    map_face_to_rect(bm, front_f, atlas_rect, up_hint=Vector((0, 0, 1)))


def add_labeled_cylinder(
    bm: bmesh.types.BMesh,
    cx: float,
    cy: float,
    z0: float,
    z1: float,
    r_bot: float,
    r_top: float,
    segs: int,
    body_mat: int,
    label_mat: int,
    label_z0: float,
    label_z1: float,
    atlas_rect: tuple[float, float, float, float],
    front_angle: float = -math.pi * 0.5,  # -pi/2 faces -Y (toward viewer in room)
) -> None:
    """Create a closed jar/bottle/can cylinder with a wrapped closed-manifold printed decal label band."""
    segs = max(8, segs + (segs % 2))  # enforce even segment count for clean 2x wrap
    add_cylinder(bm, cx, cy, z0, z1, r_bot, r_top, segs=segs, mat_idx=body_mat)

    t0 = (label_z0 - z0) / max(z1 - z0, 1e-5)
    t1 = (label_z1 - z0) / max(z1 - z0, 1e-5)
    # Label sleeve stands 5.5 mm proud so it never shares a depth with the jar wall.
    r_o0 = r_bot + (r_top - r_bot) * t0 + 0.0055
    r_o1 = r_bot + (r_top - r_bot) * t1 + 0.0055
    r_i0 = max(0.004, r_o0 - 0.0040)
    r_i1 = max(0.004, r_o1 - 0.0040)

    uv_layer = bm.loops.layers.uv.verify()
    custom_uv_layer = bm.faces.layers.int.get("custom_uv")
    if custom_uv_layer is None:
        custom_uv_layer = bm.faces.layers.int.new("custom_uv")

    u0, v0, u1, v1 = atlas_rect
    half_segs = segs // 2
    ob, ot, ib, it = [], [], [], []
    for i in range(segs):
        a = (front_angle - math.pi * 0.5) + i * math.tau / segs
        ca, sa = math.cos(a), math.sin(a)
        ob.append(bm.verts.new((cx + r_o0 * ca, cy + r_o0 * sa, label_z0)))
        ot.append(bm.verts.new((cx + r_o1 * ca, cy + r_o1 * sa, label_z1)))
        ib.append(bm.verts.new((cx + r_i0 * ca, cy + r_i0 * sa, label_z0)))
        it.append(bm.verts.new((cx + r_i1 * ca, cy + r_i1 * sa, label_z1)))

    for i in range(segs):
        j = (i + 1) % segs
        f_out = bm.faces.new((ob[i], ob[j], ot[j], ot[i]))
        f_out.material_index = label_mat
        s0 = (i % half_segs) / float(half_segs)
        s1 = ((i % half_segs) + 1) / float(half_segs)
        uu0 = u0 + s0 * (u1 - u0)
        uu1 = u0 + s1 * (u1 - u0)
        f_out.loops[0][uv_layer].uv = (uu0, v0)
        f_out.loops[1][uv_layer].uv = (uu1, v0)
        f_out.loops[2][uv_layer].uv = (uu1, v1)
        f_out.loops[3][uv_layer].uv = (uu0, v1)
        f_out[custom_uv_layer] = 1

        bm.faces.new((ib[j], ib[i], it[i], it[j])).material_index = body_mat
        bm.faces.new((ot[i], ot[j], it[j], it[i])).material_index = body_mat
        bm.faces.new((ib[i], ib[j], ob[j], ob[i])).material_index = body_mat


def add_framed_picture(
    bm: bmesh.types.BMesh,
    wall_axis: str,  # 'X-' faces -X, 'X+' faces +X, 'Y-' faces -Y, 'Y+' faces +Y
    wall_pos: float,
    u_center: float,
    z_center: float,
    width: float,
    height: float,
    frame_mat: int,
    decal_mat: int,
    atlas_rect: tuple[float, float, float, float],
    frame_w: float = 0.026,
    frame_d: float = 0.022,
) -> None:
    """Create a stepped 3D wooden frame mounted flush to a wall with UV-mapped decal artwork/mirror inside."""
    fd = frame_d
    fw = frame_w
    hw, hh = width * 0.5, height * 0.5
    sign = -1.0 if wall_axis.endswith("-") else 1.0
    is_x = wall_axis.startswith("X")
    front_face = {"X-": "xmin", "X+": "xmax", "Y-": "ymin", "Y+": "ymax"}[wall_axis]

    def place_box(d0: float, d1: float, u0: float, u1: float, z0: float, z1: float, midx: int) -> None:
        a, b = wall_pos + sign * d0, wall_pos + sign * d1
        lo, hi = min(a, b), max(a, b)
        if is_x:
            add_box(bm, lo, hi, u0, u1, z0, z1, midx)
        else:
            add_box(bm, u0, u1, lo, hi, z0, z1, midx)

    # Outer timber frame bars
    place_box(0.0, fd, u_center - hw, u_center + hw, z_center + hh - fw, z_center + hh, frame_mat)
    place_box(0.0, fd, u_center - hw, u_center + hw, z_center - hh, z_center - hh + fw, frame_mat)
    place_box(0.0, fd, u_center - hw, u_center - hw + fw, z_center - hh + fw, z_center + hh - fw, frame_mat)
    place_box(0.0, fd, u_center + hw - fw, u_center + hw, z_center - hh + fw, z_center + hh - fw, frame_mat)

    # Recessed artwork / print / mirror backing slab with exact atlas UV mapping on front face
    a, b = wall_pos + sign * 0.002, wall_pos + sign * (fd - 0.006)
    lo, hi = min(a, b), max(a, b)
    if is_x:
        add_decal_box(
            bm, lo, hi, u_center - hw + fw, u_center + hw - fw, z_center - hh + fw, z_center + hh - fw,
            front_face, frame_mat, decal_mat, atlas_rect,
        )
    else:
        add_decal_box(
            bm, u_center - hw + fw, u_center + hw - fw, lo, hi, z_center - hh + fw, z_center + hh - fw,
            front_face, frame_mat, decal_mat, atlas_rect,
        )


def finalize_mesh_object(
    name: str,
    bm: bmesh.types.BMesh,
    col: bpy.types.Collection,
    mats: dict[str, bpy.types.Material],
    mat_names: list[str],
    location: tuple[float, float, float] = (0.0, 0.0, 0.0),
    rotation_euler: tuple[float, float, float] = (0.0, 0.0, 0.0),
    uv_offset: Vector = Vector((0, 0, 0)),
) -> bpy.types.Object:
    """Finalize BMesh -> Mesh Object with box UVs and consistent outward normals."""
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    box_project_uvs(bm, mat_names, extra_offset=uv_offset)

    mesh = bpy.data.meshes.new(name)
    bm.to_mesh(mesh)
    bm.free()
    for mname in mat_names:
        mesh.materials.append(mats[mname])
    if mesh.uv_layers:
        mesh.uv_layers[0].name = "UVMap"
    mesh.update()

    obj = bpy.data.objects.new(name, mesh)
    obj.location = location
    obj.rotation_euler = Euler(rotation_euler, "XYZ")
    obj.scale = (1.0, 1.0, 1.0)
    col.objects.link(obj)
    return obj


# ---------------------------------------------------------------------------
# Exterior Wall Builder with Clean Grid-Segmented Openings (NO Booleans!)
# ---------------------------------------------------------------------------
def build_exterior_wall_along_x(
    name: str,
    y0: float,
    y1: float,
    x_min: float,
    x_max: float,
    ext_face: str,  # 'ymin' for front, 'ymax' for back
    int_face: str,
    openings: list[tuple[float, float, float, float]],  # (ox0, ox1, oz0, oz1)
    col: bpy.types.Collection,
    mats: dict[str, bpy.types.Material],
) -> bpy.types.Object:
    """Build a solid 0.15m thick exterior wall spanning X with clean rectangular cutouts and CHB/plywood split."""
    mat_names = [
        "Mat_Ext_CHB_Weathered",     # 0
        "Mat_Ext_Plywood_Weathered", # 1
        "Mat_Int_Cement_Bare",       # 2
        "Mat_Int_Plywood_Raw",       # 3
        "Mat_Wood_Framing",          # 4
    ]
    z_top_y0 = roof_z(y0)
    z_top_y1 = roof_z(y1)
    z_top_max = max(z_top_y0, z_top_y1)

    xs = sorted({x_min, x_max, *(v for o in openings for v in (o[0], o[1]))})
    zs = sorted({SLAB_Z, SPLIT_Z, z_top_max, *(v for o in openings for v in (o[2], o[3]))})

    bm = bmesh.new()
    for xi in range(len(xs) - 1):
        xa, xb = xs[xi], xs[xi + 1]
        xc = 0.5 * (xa + xb)
        for zi in range(len(zs) - 1):
            za, zb = zs[zi], zs[zi + 1]
            zc = 0.5 * (za + zb)
            if any(o[0] <= xc <= o[1] and o[2] <= zc <= o[3] for o in openings):
                continue
            is_lower = zc < SPLIT_Z
            ext_m = 0 if is_lower else 1
            int_m = 2 if is_lower else 3
            edge_m = 0 if is_lower else 4
            fmap = {
                ext_face: ext_m,
                int_face: int_m,
                "xmin": edge_m,
                "xmax": edge_m,
                "zmin": edge_m,
                "zmax": edge_m,
            }
            if abs(zb - z_top_max) < 1e-5:
                add_sloped_hex(bm, xa, xb, y0, y1, za, za, z_top_y0, z_top_y1, fmap, edge_m)
            else:
                add_box(bm, xa, xb, y0, y1, za, zb, edge_m, fmap)

    return finalize_mesh_object(name, bm, col, mats, mat_names)


def build_exterior_wall_along_y(
    name: str,
    x0: float,
    x1: float,
    y_min: float,
    y_max: float,
    ext_face: str,  # 'xmin' for left, 'xmax' for right
    int_face: str,
    openings: list[tuple[float, float, float, float]],  # (oy0, oy1, oz0, oz1)
    col: bpy.types.Collection,
    mats: dict[str, bpy.types.Material],
) -> bpy.types.Object:
    """Build a solid 0.15m thick gable exterior wall spanning Y following roof_z(y) cleanly."""
    mat_names = [
        "Mat_Ext_CHB_Weathered",     # 0
        "Mat_Ext_Plywood_Weathered", # 1
        "Mat_Int_Cement_Bare",       # 2
        "Mat_Int_Plywood_Raw",       # 3
        "Mat_Wood_Framing",          # 4
    ]
    ys = sorted({y_min, y_max, Y_RIDGE, *(v for o in openings for v in (o[0], o[1]))})
    base_zs = {SLAB_Z, SPLIT_Z, *(v for o in openings for v in (o[2], o[3]))}

    bm = bmesh.new()
    for yi in range(len(ys) - 1):
        ya, yb = ys[yi], ys[yi + 1]
        yc = 0.5 * (ya + yb)
        rz_a = roof_z(ya)
        rz_b = roof_z(yb)
        rz_min = min(rz_a, rz_b)

        # Horizontal slices strictly below rz_min, plus top gable trapezoid up to roof_z(y)
        local_zs = sorted(z for z in base_zs if z < rz_min - 1e-4)
        for zi in range(len(local_zs)):
            za = local_zs[zi]
            is_top_strip = zi == len(local_zs) - 1
            zb = rz_min if is_top_strip else local_zs[zi + 1]
            zc = 0.5 * (za + zb)
            if any(o[0] <= yc <= o[1] and o[2] <= zc <= o[3] for o in openings):
                continue
            is_lower = zc < SPLIT_Z
            ext_m = 0 if is_lower else 1
            int_m = 2 if is_lower else 3
            edge_m = 0 if is_lower else 4
            fmap = {
                ext_face: ext_m,
                int_face: int_m,
                "ymin": edge_m,
                "ymax": edge_m,
                "zmin": edge_m,
                "zmax": edge_m,
            }
            if is_top_strip:
                add_sloped_hex(bm, x0, x1, ya, yb, za, za, rz_a, rz_b, fmap, edge_m)
            else:
                add_box(bm, x0, x1, ya, yb, za, zb, edge_m, fmap)

    return finalize_mesh_object(name, bm, col, mats, mat_names)


# ---------------------------------------------------------------------------
# Section 1: Exterior Shell (Slab, Step, Walls, Exposed Wall Studs, Porch Posts)
# ---------------------------------------------------------------------------
def build_exterior_shell(col: bpy.types.Collection, mats: dict[str, bpy.types.Material]) -> None:
    # 1. Floor Slab with subtle 2cm Trintsera weathered concrete foundation plinth lip (Z: 0.00..0.10)
    bm_slab = bmesh.new()
    add_box(
        bm_slab,
        -0.02, HOUSE_W + 0.02, -0.02, HOUSE_D + 0.02, 0.0, SLAB_Z,
        mat_idx=1,
        face_mats={"zmax": 0, "zmin": 1, "xmin": 1, "xmax": 1, "ymin": 1, "ymax": 1},
    )
    finalize_mesh_object("Floor_Slab", bm_slab, col, mats, ["Mat_Int_Terrazzo_Tile", "Mat_Ext_Concrete_Slab"])

    # 2. Rough concrete entry step in front of main door (X: 1.38..2.62, Y: -0.52..-0.02, Z: 0.00..0.095)
    bm_step = bmesh.new()
    add_box(
        bm_step,
        1.38, 2.62, -0.52, -0.02, 0.0, 0.088,
        mat_idx=1,
        face_mats={"zmax": 0, "zmin": 1, "xmin": 1, "xmax": 1, "ymin": 1, "ymax": 1},
    )
    # Slight weathered top mortar skim cap (slightly inset for rough hand-poured step look)
    add_box(
        bm_step,
        1.40, 2.60, -0.50, -0.022, 0.088, 0.095,
        mat_idx=0,
    )
    finalize_mesh_object("Porch_Entry_Step", bm_step, col, mats, ["Mat_Int_Cement_Bare", "Mat_Ext_Concrete_Slab"])

    # 3. Four Exterior Walls (0.15m thick, distinct ext/int material slots, exact recessed cutouts)
    front_openings = [
        (FRONT_DOOR_X0 - JAMB_T, FRONT_DOOR_X1 + JAMB_T, DOOR_Z0, DOOR_Z1 + JAMB_T),  # Front door
        (BED_WIN_X0 - JAMB_T, BED_WIN_X1 + JAMB_T, 1.00 - JAMB_T, 2.00 + JAMB_T),      # Bedroom front window
    ]
    build_exterior_wall_along_x(
        "Wall_Ext_Front", 0.0, WALL_T, WALL_T, HOUSE_W - WALL_T,
        "ymin", "ymax", front_openings, col, mats,
    )

    back_openings = [
        (1.20 - JAMB_T, 2.40 + JAMB_T, 1.20 - JAMB_T, 2.00 + JAMB_T),              # Kitchen back window
        (CR_VENT_X0 - JAMB_T, CR_VENT_X1 + JAMB_T, 1.85 - JAMB_T, 2.25 + JAMB_T),  # CR vent
    ]
    build_exterior_wall_along_x(
        "Wall_Ext_Back", HOUSE_D - WALL_T, HOUSE_D, WALL_T, HOUSE_W - WALL_T,
        "ymax", "ymin", back_openings, col, mats,
    )

    left_openings = [
        (1.50 - JAMB_T, 2.80 + JAMB_T, 1.00 - JAMB_T, 2.00 + JAMB_T),  # Main room left window
    ]
    build_exterior_wall_along_y(
        "Wall_Ext_Left", 0.0, WALL_T, 0.0, HOUSE_D,
        "xmin", "xmax", left_openings, col, mats,
    )

    build_exterior_wall_along_y(
        "Wall_Ext_Right", HOUSE_W - WALL_T, HOUSE_W, 0.0, HOUSE_D,
        "xmax", "xmin", [], col, mats,
    )

    # 4. Visible Exterior & Interior Timber Wall Framing (Studs, Belt Rails, Mid-Rails, Corner Posts)
    bm_trim = bmesh.new()
    bt = 0.028  # exterior batten protrusion thickness
    bw = 0.055  # batten face width
    it = 0.036  # interior stud protrusion thickness
    div_x0, div_x1 = X_DIV - PART_T / 2, X_DIV + PART_T / 2
    cr_y0, cr_y1 = Y_CR_DIV - PART_T / 2, Y_CR_DIV + PART_T / 2

    def in_any(v: float, z0: float, z1: float, ops: list[tuple[float, float, float, float]]) -> list[tuple[float, float]]:
        """Split vertical interval [z0, z1] around any opening containing v."""
        segs = [(z0, z1)]
        for o0, o1, oz0, oz1 in ops:
            if o0 - 0.02 <= v <= o1 + 0.02:
                next_segs = []
                for a, b in segs:
                    if b <= oz0 or a >= oz1:
                        next_segs.append((a, b))
                    else:
                        if a < oz0:
                            next_segs.append((a, oz0))
                        if b > oz1:
                            next_segs.append((oz1, b))
                segs = next_segs
        return [(a, b) for a, b in segs if b - a > 0.06]

    def h_splits(a0: float, a1: float, zc: float, ops: list[tuple[float, float, float, float]]) -> list[tuple[float, float]]:
        """Split horizontal interval [a0, a1] around any opening spanning zc."""
        segs = [(a0, a1)]
        for o0, o1, oz0, oz1 in ops:
            if oz0 - 0.03 <= zc <= oz1 + 0.03:
                next_segs = []
                for s0, s1 in segs:
                    if s1 <= o0 or s0 >= o1:
                        next_segs.append((s0, s1))
                    else:
                        if s0 < o0:
                            next_segs.append((s0, o0))
                        if s1 > o1:
                            next_segs.append((o1, s1))
                segs = next_segs
        return [(s0, s1) for s0, s1 in segs if s1 - s0 > 0.06]

    # Front wall exterior battens (Y = -bt..0.0) & interior studs (Y = WALL_T..WALL_T+it)
    zf_top = roof_z(0.0)
    for x in [0.04, 0.75, 1.42, 2.58, 3.10, X_DIV, 4.35, 5.53, 5.96]:
        for za, zb in in_any(x, SPLIT_Z, zf_top, front_openings):
            add_box(bm_trim, x - bw / 2, x + bw / 2, -bt, 0.0, za, zb, 0)
            if WALL_T + 0.05 < x < HOUSE_W - WALL_T - 0.05 and abs(x - X_DIV) > 0.08:
                add_box(bm_trim, x - bw / 2, x + bw / 2, WALL_T, WALL_T + it, za, zb, 0)
    for rz in [SPLIT_Z, 1.88, zf_top - 0.06]:
        for xa, xb in h_splits(0.0, HOUSE_W, rz, front_openings):
            add_box(bm_trim, xa, xb, -bt, 0.0, rz - 0.025, rz + 0.025, 0)
        for xa, xb in h_splits(WALL_T, HOUSE_W - WALL_T, rz, front_openings):
            for pa, pb in [(xa, min(xb, div_x0)), (max(xa, div_x1), xb)]:
                if pb - pa > 0.06:
                    add_box(bm_trim, pa, pb, WALL_T, WALL_T + it, rz - 0.025, rz + 0.025, 0)

    # Back wall exterior battens (Y = HOUSE_D..HOUSE_D+bt) & interior studs (Y = HOUSE_D-WALL_T-it..HOUSE_D-WALL_T)
    zb_top = roof_z(HOUSE_D)
    for x in [0.04, 0.65, 1.12, 2.48, 3.05, X_DIV, 4.35, 5.15, 5.96]:
        for za, zb in in_any(x, SPLIT_Z, zb_top, back_openings):
            add_box(bm_trim, x - bw / 2, x + bw / 2, HOUSE_D, HOUSE_D + bt, za, zb, 0)
            if WALL_T + 0.05 < x < HOUSE_W - WALL_T - 0.05 and abs(x - X_DIV) > 0.08:
                add_box(bm_trim, x - bw / 2, x + bw / 2, HOUSE_D - WALL_T - it, HOUSE_D - WALL_T, za, zb, 0)
    for rz in [SPLIT_Z, 1.85, zb_top - 0.05]:
        for xa, xb in h_splits(0.0, HOUSE_W, rz, back_openings):
            add_box(bm_trim, xa, xb, HOUSE_D, HOUSE_D + bt, rz - 0.025, rz + 0.025, 0)
        for xa, xb in h_splits(WALL_T, HOUSE_W - WALL_T, rz, back_openings):
            for pa, pb in [(xa, min(xb, div_x0)), (max(xa, div_x1), xb)]:
                if pb - pa > 0.06:
                    add_box(bm_trim, pa, pb, HOUSE_D - WALL_T - it, HOUSE_D - WALL_T, rz - 0.025, rz + 0.025, 0)

    # Left wall exterior battens (X = -bt..0.0) & interior studs (X = WALL_T..WALL_T+it)
    for y in [0.04, 0.75, 1.42, 2.15, 2.88, 3.55, 4.25, 4.96]:
        zt = roof_z(y) - 0.02
        for za, zb in in_any(y, SPLIT_Z, zt, left_openings):
            add_box(bm_trim, -bt, 0.0, y - bw / 2, y + bw / 2, za, zb, 0)
            if WALL_T + 0.05 < y < HOUSE_D - WALL_T - 0.05:
                add_box(bm_trim, WALL_T, WALL_T + it, y - bw / 2, y + bw / 2, za, zb, 0)
    for rz in [SPLIT_Z, 1.88, 2.48]:
        for ya, yb in h_splits(0.0, HOUSE_D, rz, left_openings):
            if rz < min(roof_z(ya), roof_z(yb)) - 0.04:
                add_box(bm_trim, -bt, 0.0, ya, yb, rz - 0.025, rz + 0.025, 0)
        for ya, yb in h_splits(WALL_T, HOUSE_D - WALL_T, rz, left_openings):
            if rz < min(roof_z(ya), roof_z(yb)) - 0.04:
                add_box(bm_trim, WALL_T, WALL_T + it, ya, yb, rz - 0.025, rz + 0.025, 0)

    # Right wall exterior battens (X = HOUSE_W..HOUSE_W+bt) & interior studs (X = HOUSE_W-WALL_T-it..HOUSE_W-WALL_T)
    for y in [0.04, 0.85, 1.75, 2.55, Y_CR_DIV, 4.10, 4.96]:
        zt = roof_z(y) - 0.02
        add_box(bm_trim, HOUSE_W, HOUSE_W + bt, y - bw / 2, y + bw / 2, SPLIT_Z, zt, 0)
        if WALL_T + 0.05 < y < HOUSE_D - WALL_T - 0.05 and abs(y - Y_CR_DIV) > 0.08:
            add_box(bm_trim, HOUSE_W - WALL_T - it, HOUSE_W - WALL_T, y - bw / 2, y + bw / 2, SPLIT_Z, zt, 0)
    for rz in [SPLIT_Z, 1.88, 2.48]:
        add_box(bm_trim, HOUSE_W, HOUSE_W + bt, 0.0, HOUSE_D, rz - 0.025, rz + 0.025, 0)
        for ya, yb in [(WALL_T, cr_y0), (cr_y1, HOUSE_D - WALL_T)]:
            add_box(bm_trim, HOUSE_W - WALL_T - it, HOUSE_W - WALL_T, ya, yb, rz - 0.025, rz + 0.025, 0)

    finalize_mesh_object("Exterior_Wall_Framing", bm_trim, col, mats, ["Mat_Wood_Framing"])

    # 5. Porch Rough Timber Posts at Y = -1.4m (X = 0.15, 3.0, 5.85) seated in Trintsera concrete pier footings + knee braces
    bm_posts = bmesh.new()
    post_h = roof_z(-1.40) - 0.10  # stops cleanly right under porch header beam (Z ~= 2.422m)
    foot_h = 0.15
    for px in (0.15, 3.00, 5.85):
        # Tapered rough-poured concrete pier footing (Trintsera signature coastal post base)
        add_tapered_footing(bm_posts, px, -1.40, 0.0, foot_h, 0.23, 0.17, mat_idx=1)
        # Rough weathered coastal timber post rising from concrete footing to porch header beam
        add_box(bm_posts, px - 0.055, px + 0.055, -1.40 - 0.055, -1.40 + 0.055, foot_h - 0.01, post_h, 0)
        # Diagonal timber knee braces under porch header beam
        if px < 5.0:
            add_beam(bm_posts, Vector((px + 0.04, -1.40, post_h - 0.36)), Vector((px + 0.36, -1.40, post_h - 0.01)), 0.055, 0.055, 0)
        if px > 1.0:
            add_beam(bm_posts, Vector((px - 0.04, -1.40, post_h - 0.36)), Vector((px - 0.36, -1.40, post_h - 0.01)), 0.055, 0.055, 0)
    finalize_mesh_object("Porch_Posts", bm_posts, col, mats, ["Mat_Wood_Framing", "Mat_Ext_Concrete_Slab"])


# ---------------------------------------------------------------------------
# Section 2: Interior Partitions (X = X_DIV with CR + Bedroom Doorways; Solid Y = Y_CR_DIV)
# ---------------------------------------------------------------------------
def build_interior_partitions(col: bpy.types.Collection, mats: dict[str, bpy.types.Material]) -> None:
    # Main divider at X = X_DIV (X: 3.56..3.64, Y: 0.15..4.85, Z: 0.10..2.50)
    x0, x1 = X_DIV - PART_T / 2, X_DIV + PART_T / 2
    part_openings = [
        (BED_DOOR_Y0 - JAMB_T, BED_DOOR_Y1 + JAMB_T, DOOR_Z0, DOOR_Z1 + JAMB_T),  # Bedroom doorway (clear Y: 1.11..2.11)
        (CR_DOOR_Y0 - JAMB_T, CR_DOOR_Y1 + JAMB_T, DOOR_Z0, DOOR_Z1 + JAMB_T),    # CR doorway (clear Y: 3.64..4.64)
    ]
    ys = sorted({WALL_T, HOUSE_D - WALL_T, *(v for o in part_openings for v in (o[0], o[1]))})
    zs = sorted({SLAB_Z, PART_TOP_Z, *(v for o in part_openings for v in (o[2], o[3]))})

    bm_main = bmesh.new()
    for yi in range(len(ys) - 1):
        ya, yb = ys[yi], ys[yi + 1]
        yc = 0.5 * (ya + yb)
        for zi in range(len(zs) - 1):
            za, zb = zs[zi], zs[zi + 1]
            zc = 0.5 * (za + zb)
            if any(o[0] <= yc <= o[1] and o[2] <= zc <= o[3] for o in part_openings):
                continue
            add_box(bm_main, x0, x1, ya, yb, za, zb, 0)

    # Exposed vertical/horizontal timber partition framing rails (0.014m proud, completely clear of doorways)
    ft = 0.014
    fw = 0.055
    # Top cap plate & baseboard on both sides
    add_box(bm_main, x0 - ft, x1 + ft, WALL_T, HOUSE_D - WALL_T, PART_TOP_Z - 0.05, PART_TOP_Z, 1)
    for ya, yb in [
        (WALL_T, BED_DOOR_Y0 - JAMB_T),
        (BED_DOOR_Y1 + JAMB_T, CR_DOOR_Y0 - JAMB_T),
        (CR_DOOR_Y1 + JAMB_T, HOUSE_D - WALL_T),
    ]:
        add_box(bm_main, x0 - ft, x1 + ft, ya, yb, SLAB_Z, SLAB_Z + 0.06, 1)
        add_box(bm_main, x0 - ft, x1 + ft, ya, yb, 1.25, 1.30, 1)
    for py in [0.62, 2.75, Y_CR_DIV]:
        add_box(bm_main, x0 - ft, x1 + ft, py - fw / 2, py + fw / 2, SLAB_Z + 0.06, PART_TOP_Z - 0.05, 1)

    finalize_mesh_object("Partition_Main_X4", bm_main, col, mats, ["Mat_Int_Plywood_Raw", "Mat_Wood_Framing"])

    # CR / Bedroom Divider at Y = Y_CR_DIV (X: 3.64..5.85, Y: 3.31..3.39, Z: 0.10..2.50) — 100% SOLID, NO DOOR!
    bm_cr = bmesh.new()
    y0, y1 = Y_CR_DIV - PART_T / 2, Y_CR_DIV + PART_T / 2
    add_box(bm_cr, x1, HOUSE_W - WALL_T, y0, y1, SLAB_Z, PART_TOP_Z, 0)
    # Framing cap, baseboard, mid-rail, center stud
    add_box(bm_cr, x1, HOUSE_W - WALL_T, y0 - ft, y1 + ft, PART_TOP_Z - 0.05, PART_TOP_Z, 1)
    add_box(bm_cr, x1, HOUSE_W - WALL_T, y0 - ft, y1 + ft, SLAB_Z, SLAB_Z + 0.06, 1)
    add_box(bm_cr, x1, HOUSE_W - WALL_T, y0 - ft, y1 + ft, 1.25, 1.30, 1)
    mid_x = 0.5 * (x1 + HOUSE_W - WALL_T)
    add_box(bm_cr, mid_x - fw / 2, mid_x + fw / 2, y0 - ft, y1 + ft, SLAB_Z + 0.06, PART_TOP_Z - 0.05, 1)
    finalize_mesh_object("Partition_CR_Bed_Y3", bm_cr, col, mats, ["Mat_Int_Plywood_Raw", "Mat_Wood_Framing"])


# ---------------------------------------------------------------------------
# Section 3: Roof Structure (Exposed Trusses/Rafters/Purlins + Corrugated Yero + Roof Weights)
# ---------------------------------------------------------------------------
def build_corrugated_sheet(
    bm: bmesh.types.BMesh,
    x0: float,
    x1: float,
    y_start: float,
    y_end: float,
    z_offset: float,
    slope_sign: float,  # -1 for front slope (y <= Y_RIDGE), +1 for back slope (y >= Y_RIDGE)
    mat_idx: int = 0,
    pitch: float = 0.082,
    amp: float = 0.011,
    thickness: float = 0.008,
    phase: float = 0.0,
    u_shift: float = 0.0,
) -> None:
    """Create a real closed solid 3D corrugated GI yero sheet (non-zero thickness, outward normals)."""
    u_shift_layer = bm.faces.layers.float.verify()
    if u_shift_layer.name != "u_shift":
        u_shift_layer = bm.faces.layers.float.get("u_shift") or bm.faces.layers.float.new("u_shift")

    n_steps = max(12, int(round((x1 - x0) / (pitch / 4.0))))
    xs = [x0 + (x1 - x0) * i / n_steps for i in range(n_steps + 1)]
    n_vec = Vector((0.0, slope_sign * ROOF_SLOPE, 1.0)).normalized()

    def base_pt(x: float, y: float) -> Vector:
        z = roof_z(y)
        wave = math.sin((x / pitch) * math.tau + phase) * amp
        return Vector((x, y, z)) + n_vec * (z_offset + wave)

    bot_a, top_a, bot_b, top_b = [], [], [], []
    for x in xs:
        pa = base_pt(x, y_start)
        pb = base_pt(x, y_end)
        bot_a.append(bm.verts.new(pa))
        top_a.append(bm.verts.new(pa + n_vec * thickness))
        bot_b.append(bm.verts.new(pb))
        top_b.append(bm.verts.new(pb + n_vec * thickness))

    def make_face(verts) -> None:
        f = bm.faces.new(verts)
        f.material_index = mat_idx
        f[u_shift_layer] = u_shift

    for i in range(n_steps):
        make_face((top_a[i], top_a[i + 1], top_b[i + 1], top_b[i]))
        make_face((bot_a[i], bot_b[i], bot_b[i + 1], bot_a[i + 1]))
        make_face((bot_a[i], bot_a[i + 1], top_a[i + 1], top_a[i]))
        make_face((bot_b[i], top_b[i], top_b[i + 1], bot_b[i + 1]))

    make_face((bot_a[0], top_a[0], top_b[0], bot_b[0]))
    make_face((bot_a[-1], bot_b[-1], top_b[-1], top_a[-1]))


def add_tire_mesh(
    bm: bmesh.types.BMesh,
    center: Vector,
    tilt_x_rad: float,
    r_major: float = 0.28,
    r_tube_w: float = 0.062,
    r_tube_h: float = 0.066,
    seg_major: int = 24,
    seg_minor: int = 12,
    mat_idx: int = 0,
) -> None:
    """Create a closed weathered rubber tire mesh tilted to rest flat on the roof."""
    rot = Matrix.Rotation(tilt_x_rad, 4, "X")
    rings = []
    for i in range(seg_major):
        a = i * math.tau / seg_major
        ca, sa = math.cos(a), math.sin(a)
        ring = []
        for j in range(seg_minor):
            b = j * math.tau / seg_minor
            cb, sb = math.cos(b), math.sin(b)
            rr = r_major + math.copysign(abs(cb) ** 0.78, cb) * r_tube_w
            zz = math.copysign(abs(sb) ** 0.72, sb) * r_tube_h
            local = Vector((rr * ca, rr * sa, zz))
            world = center + (rot @ local)
            ring.append(bm.verts.new(world))
        rings.append(ring)

    for i in range(seg_major):
        ni = (i + 1) % seg_major
        for j in range(seg_minor):
            nj = (j + 1) % seg_minor
            f = bm.faces.new((rings[i][j], rings[ni][j], rings[ni][nj], rings[i][nj]))
            f.material_index = mat_idx


def add_coastal_rock(
    bm: bmesh.types.BMesh,
    base_center: Vector,
    tilt_x_rad: float,
    rx: float,
    ry: float,
    rz: float,
    seed: int,
    mat_idx: int = 0,
) -> None:
    """Create a closed faceted coastal ballast rock with a flattened base seated onto the roof."""
    rng = random.Random(seed)
    tmp = bmesh.new()
    bmesh.ops.create_icosphere(tmp, subdivisions=2, radius=1.0)
    rot = Matrix.Rotation(tilt_x_rad, 4, "X")
    yaw = Matrix.Rotation(rng.uniform(0, math.tau), 4, "Z")

    for v in tmp.verts:
        p = v.co
        n = 0.80 + 0.34 * (
            0.5
            + 0.25 * math.sin(p.x * 3.7 + seed)
            + 0.25 * math.cos(p.y * 4.3 + seed * 1.7)
            + 0.20 * math.sin((p.x + p.z) * 5.1)
        )
        x = p.x * rx * n
        y = p.y * ry * n
        z = p.z * rz * n
        if z < -rz * 0.28:
            z = -rz * 0.28 + (z + rz * 0.28) * 0.15
        local = yaw @ Vector((x, y, z + rz * 0.34))
        v.co = base_center + (rot @ local)

    vert_map = {}
    for v in tmp.verts:
        vert_map[v.index] = bm.verts.new(v.co)
    for f in tmp.faces:
        nf = bm.faces.new([vert_map[v.index] for v in f.verts])
        nf.material_index = mat_idx
    tmp.free()


def build_roof_structure(col: bpy.types.Collection, mats: dict[str, bpy.types.Material]) -> None:
    # 1. Exposed Roof Framing (Trusses, Rafters, Ridge Beam, Purlins, Porch Header Beam, Gable Bargeboards)
    bm_frame = bmesh.new()

    # Porch header beam resting directly atop the 3 porch posts at Y = -1.40
    beam_bot = roof_z(-1.40) - 0.10
    beam_top = roof_z(-1.40) + 0.005
    add_box(bm_frame, -0.10, HOUSE_W + 0.10, -1.46, -1.34, beam_bot, beam_top, 0)

    # Front & Back wall top plates
    add_box(bm_frame, 0.0, HOUSE_W, 0.02, 0.13, roof_z(0.0) - 0.07, roof_z(0.0) + 0.01, 0)
    add_box(bm_frame, 0.004, HOUSE_W - 0.004, HOUSE_D - 0.13, HOUSE_D - 0.02, roof_z(HOUSE_D) - 0.07, roof_z(HOUSE_D) + 0.01, 0)

    # Ridge beam along X at Y = Y_RIDGE
    add_box(bm_frame, -EAVE_SIDE + 0.02, HOUSE_W + EAVE_SIDE - 0.02, Y_RIDGE - 0.04, Y_RIDGE + 0.04, Z_PEAK - 0.06, Z_PEAK + 0.07, 0)

    # 4 Exposed Interior King-Post Trusses (at X = 0.22, 1.90, X_DIV=3.60, 5.78)
    tie_z = 2.51
    for tx in (0.22, 1.90, X_DIV, 5.78):
        add_box(bm_frame, tx - 0.035, tx + 0.035, WALL_T - 0.02, HOUSE_D - WALL_T + 0.02, tie_z - 0.045, tie_z + 0.045, 0)
        add_box(bm_frame, tx - 0.035, tx + 0.035, Y_RIDGE - 0.035, Y_RIDGE + 0.035, tie_z + 0.045, Z_PEAK - 0.05, 0)
        add_beam(bm_frame, Vector((tx, Y_RIDGE, tie_z + 0.05)), Vector((tx, 0.65, roof_z(0.65) + 0.02)), 0.055, 0.060, 0)
        add_beam(bm_frame, Vector((tx, Y_RIDGE, tie_z + 0.05)), Vector((tx, 3.15, roof_z(3.15) + 0.02)), 0.055, 0.060, 0)

    # Sloped Rafters running continuously over house and front porch (11 pairs along X)
    rafter_h = 0.075
    n_front = Vector((0.0, -ROOF_SLOPE, 1.0)).normalized()
    n_back = Vector((0.0, +ROOF_SLOPE, 1.0)).normalized()
    rafter_xs = [
        -0.12, 0.22, 0.90, 1.55, 1.90, 2.75, X_DIV, 4.35, 5.05, 5.78, 6.12
    ]
    for rx in rafter_xs:
        p_ridge_f = Vector((rx, Y_RIDGE, Z_PEAK)) + n_front * (rafter_h * 0.5)
        p_eave_f = Vector((rx, EAVE_FRONT_Y + 0.04, roof_z(EAVE_FRONT_Y + 0.04))) + n_front * (rafter_h * 0.5)
        add_beam(bm_frame, p_ridge_f, p_eave_f, 0.048, rafter_h, 0)
        p_ridge_b = Vector((rx, Y_RIDGE, Z_PEAK)) + n_back * (rafter_h * 0.5)
        p_eave_b = Vector((rx, EAVE_BACK_Y - 0.04, roof_z(EAVE_BACK_Y - 0.04))) + n_back * (rafter_h * 0.5)
        add_beam(bm_frame, p_ridge_b, p_eave_b, 0.048, rafter_h, 0)

    # Longitudinal Purlins resting directly on top of rafters
    purlin_h = 0.044
    purlin_off = rafter_h + purlin_h * 0.5
    front_purlin_ys = [-1.45, -0.75, 0.00, 0.78, 1.48]
    back_purlin_ys = [2.02, 2.75, 3.55, 4.35, 5.02]
    for py in front_purlin_ys:
        c0 = Vector((-EAVE_SIDE + 0.02, py, roof_z(py))) + n_front * purlin_off
        c1 = Vector((HOUSE_W + EAVE_SIDE - 0.02, py, roof_z(py))) + n_front * purlin_off
        add_beam(bm_frame, c0, c1, 0.048, purlin_h, 0, up_hint=n_front)
    for py in back_purlin_ys:
        c0 = Vector((-EAVE_SIDE + 0.02, py, roof_z(py))) + n_back * purlin_off
        c1 = Vector((HOUSE_W + EAVE_SIDE - 0.02, py, roof_z(py))) + n_back * purlin_off
        add_beam(bm_frame, c0, c1, 0.048, purlin_h, 0, up_hint=n_back)

    # Trintsera-style weathered dark-timber gable bargeboards along left & right roof edges
    barge_h = 0.115
    barge_w = 0.024
    barge_off = rafter_h + purlin_h - barge_h * 0.42
    for bx in (-EAVE_SIDE + barge_w * 0.5, HOUSE_W + EAVE_SIDE - barge_w * 0.5):
        p_rf = Vector((bx, Y_RIDGE, Z_PEAK)) + n_front * barge_off
        p_ef = Vector((bx, EAVE_FRONT_Y + 0.01, roof_z(EAVE_FRONT_Y + 0.01))) + n_front * barge_off
        add_beam(bm_frame, p_rf, p_ef, barge_w, barge_h, 0, up_hint=n_front)
        p_rb = Vector((bx, Y_RIDGE, Z_PEAK)) + n_back * barge_off
        p_eb = Vector((bx, EAVE_BACK_Y - 0.01, roof_z(EAVE_BACK_Y - 0.01))) + n_back * barge_off
        add_beam(bm_frame, p_rb, p_eb, barge_w, barge_h, 0, up_hint=n_back)

    finalize_mesh_object("Roof_Framing", bm_frame, col, mats, ["Mat_Wood_Framing"])

    # 2. Overlapping, Patched Trintsera-Style Corrugated Yero Sheets + Ridge Cap
    bm_yero = bmesh.new()
    u_shift_layer = bm_yero.faces.layers.float.new("u_shift")
    sheet_base_off = rafter_h + purlin_h + 0.011  # sits cleanly atop purlins
    rng = random.Random(4242)
    n_sheets = 8
    total_x0, total_x1 = -EAVE_SIDE, HOUSE_W + EAVE_SIDE
    span_x = total_x1 - total_x0
    overlap = 0.055
    step_x = (span_x - overlap) / n_sheets
    yero_tile = MAT_TILE_M["Mat_Ext_Yero_Rusty"]

    # Deterministic per-sheet aging bands (0=dark oxidized, 1=mid weathered, 2=newer dull zinc patch, 3=older rust-streaked)
    front_bands = [0, 1, 2, 3, 1, 0, 2, 3]
    back_bands = [3, 0, 1, 2, 0, 3, 1, 2]

    for idx in range(n_sheets):
        sx0 = total_x0 + idx * step_x
        sx1 = min(total_x1, sx0 + step_x + overlap)
        # Alternate sheets lap 16 mm higher so neighbouring corrugations never share a depth.
        lift_f = (idx % 2) * 0.016 + rng.uniform(0.0, 0.002)
        lift_b = (idx % 2) * 0.016 + rng.uniform(0.0, 0.002)
        yf_eave = EAVE_FRONT_Y + rng.uniform(0.0, 0.028)
        yb_eave = EAVE_BACK_Y - rng.uniform(0.0, 0.028)

        u_shift_f = front_bands[idx] * 0.25 - (sx0 / yero_tile)
        u_shift_b = back_bands[idx] * 0.25 - (sx0 / yero_tile)

        build_corrugated_sheet(
            bm_yero, sx0, sx1, yf_eave, Y_RIDGE + 0.02,
            z_offset=sheet_base_off + lift_f,
            slope_sign=-1.0,
            mat_idx=0,
            phase=(idx % 2) * 0.35,
            u_shift=u_shift_f,
        )
        build_corrugated_sheet(
            bm_yero, sx0, sx1, Y_RIDGE - 0.02, yb_eave,
            z_offset=sheet_base_off + lift_b,
            slope_sign=+1.0,
            mat_idx=0,
            phase=(idx % 2) * 0.35 + 0.2,
            u_shift=u_shift_b,
        )

    # Bent Galvanized Ridge Cap (closed solid inverted-V strip along ridge, mapped to dull zinc band 2)
    cap_off = sheet_base_off + 0.028
    cap_half_y = 0.18
    cap_t = 0.009
    p_l_f = Vector((total_x0, Y_RIDGE - cap_half_y, roof_z(Y_RIDGE - cap_half_y))) + n_front * cap_off
    p_l_c = Vector((total_x0, Y_RIDGE, Z_PEAK + cap_off / math.cos(ROOF_PITCH_RAD)))
    p_l_b = Vector((total_x0, Y_RIDGE + cap_half_y, roof_z(Y_RIDGE + cap_half_y))) + n_back * cap_off
    p_r_f = Vector((total_x1, p_l_f.y, p_l_f.z))
    p_r_c = Vector((total_x1, p_l_c.y, p_l_c.z))
    p_r_b = Vector((total_x1, p_l_b.y, p_l_b.z))
    up_z = Vector((0, 0, cap_t))
    for a0, a1, b0, b1 in [(p_l_f, p_l_c, p_r_f, p_r_c), (p_l_c, p_l_b, p_r_c, p_r_b)]:
        v0, v1, v2, v3 = bm_yero.verts.new(a0), bm_yero.verts.new(b0), bm_yero.verts.new(b1), bm_yero.verts.new(a1)
        u0, u1, u2, u3 = bm_yero.verts.new(a0 + up_z), bm_yero.verts.new(b0 + up_z), bm_yero.verts.new(b1 + up_z), bm_yero.verts.new(a1 + up_z)
        for verts in [
            (u0, u1, u2, u3), (v0, v3, v2, v1),
            (v0, v1, u1, u0), (v2, v3, u3, u2),
            (v3, v0, u0, u3), (v1, v2, u2, u1),
        ]:
            f = bm_yero.faces.new(verts)
            f.material_index = 0
            f[u_shift_layer] = 0.52

    finalize_mesh_object("Roof_Yero_Sheets", bm_yero, col, mats, ["Mat_Ext_Yero_Rusty"])

    # 3. Roof Weights: 2 weathered rubber tires (slot 0) + 5 mottled coastal rocks (slot 1) on front yero slope
    bm_weights = bmesh.new()
    yero_crest_off = sheet_base_off + 0.016

    def sheet_lift(x: float) -> float:
        """Extra lift of the yero sheet under x (odd sheets lap 16 mm higher)."""
        return (int((x - total_x0) / step_x) % 2) * 0.016

    tire_specs = [
        (3.15, -0.58, 0.28, 0.062, 0.066),
        (5.15, -0.82, 0.26, 0.058, 0.062),
    ]
    for tx, ty, rmaj, rtw, rth in tire_specs:
        surf = Vector((tx, ty, roof_z(ty))) + n_front * (yero_crest_off + sheet_lift(tx) + rth - 0.008)
        add_tire_mesh(bm_weights, surf, +ROOF_PITCH_RAD, rmaj, rtw, rth, mat_idx=0)

    rock_specs = [
        (0.85, -0.92, 0.16, 0.13, 0.10, 11),
        (2.05, -0.78, 0.15, 0.12, 0.095, 23),
        (2.60, -1.18, 0.14, 0.11, 0.085, 37),
        (4.15, -0.55, 0.17, 0.13, 0.10, 51),
        (4.55, -1.12, 0.14, 0.12, 0.090, 67),
    ]
    for rx, ry, sx, sy, sz, seed in rock_specs:
        surf = Vector((rx, ry, roof_z(ry))) + n_front * (yero_crest_off + sheet_lift(rx) - 0.010)
        add_coastal_rock(bm_weights, surf, +ROOF_PITCH_RAD, sx, sy, sz, seed, mat_idx=1)

    finalize_mesh_object("Roof_Weights", bm_weights, col, mats, ["Mat_Roof_Weights", "Mat_Roof_Stone"])


# ---------------------------------------------------------------------------
# Section 4: Doors & Windows (Hinged Plank Doors, Tukod Shutters, Jalousies)
# ---------------------------------------------------------------------------
def build_plank_door(
    name: str,
    width: float,
    height: float,
    thickness: float,
    axis: str,  # '-X' for front door (hinge on right), '-Y' for CR door (hinge on back)
    pivot_loc: tuple[float, float, float],
    rot_z_deg: float,
    col: bpy.types.Collection,
    mats: dict[str, bpy.types.Material],
    plank_mat: str,
) -> bpy.types.Object:
    """Build a solid weathered plank door with ledgers, Z-brace, handles & iron hinges, origin on hinge edge."""
    bm = bmesh.new()
    n_planks = 5
    gap = 0.005
    pw = (width - gap * (n_planks - 1)) / n_planks
    bt = 0.018  # ledger thickness; recess the diagonal braces by 2 mm

    if axis == "-X":
        for i in range(n_planks):
            xa = -width + i * (pw + gap)
            xb = xa + pw
            add_box(bm, xa, xb, -thickness, 0.0, 0.0, height, 0)
        for lz in (0.22, height * 0.50, height - 0.24):
            add_box(bm, -width + 0.04, -0.04, 0.0, bt, lz - 0.055, lz + 0.055, 1)
        add_beam(bm, Vector((-0.09, bt * 0.5, 0.27)), Vector((-width + 0.09, bt * 0.5, height * 0.50 - 0.05)), 0.065, bt - 0.004, 1, Vector((0, 1, 0)))
        add_beam(bm, Vector((-0.09, bt * 0.5, height * 0.50 + 0.05)), Vector((-width + 0.09, bt * 0.5, height - 0.29)), 0.065, bt - 0.004, 1, Vector((0, 1, 0)))
        add_box(bm, -width + 0.08, -width + 0.12, -thickness - 0.032, -thickness, 0.92, 1.08, 1)
        add_box(bm, -width + 0.08, -width + 0.12, bt, bt + 0.032, 0.92, 1.08, 1)
        for hz in (0.34, height - 0.34):
            add_box(bm, -0.105, 0.004, -thickness - 0.004, 0.004, hz - 0.014, hz + 0.014, 2)
    elif axis == "-Y":
        for i in range(n_planks):
            ya = -width + i * (pw + gap)
            yb = ya + pw
            add_box(bm, -thickness, 0.0, ya, yb, 0.0, height, 0)
        for lz in (0.22, height * 0.50, height - 0.24):
            add_box(bm, -thickness - bt, -thickness, -width + 0.04, -0.04, lz - 0.055, lz + 0.055, 1)
        add_beam(bm, Vector((-thickness - bt * 0.5, -0.09, 0.27)), Vector((-thickness - bt * 0.5, -width + 0.09, height * 0.50 - 0.05)), 0.065, bt - 0.004, 1, Vector((1, 0, 0)))
        add_beam(bm, Vector((-thickness - bt * 0.5, -0.09, height * 0.50 + 0.05)), Vector((-thickness - bt * 0.5, -width + 0.09, height - 0.29)), 0.065, bt - 0.004, 1, Vector((1, 0, 0)))
        add_box(bm, -thickness - bt - 0.03, -thickness - bt, -width + 0.08, -width + 0.12, 0.92, 1.08, 1)
        add_box(bm, 0.0, 0.03, -width + 0.08, -width + 0.12, 0.92, 1.08, 1)
        for hz in (0.34, height - 0.34):
            add_box(bm, -thickness - 0.004, 0.004, -0.105, 0.004, hz - 0.014, hz + 0.014, 2)

    return finalize_mesh_object(
        name, bm, col, mats, [plank_mat, "Mat_Wood_Framing", "Mat_Metal_Hardware"],
        location=pivot_loc,
        rotation_euler=(0.0, 0.0, math.radians(rot_z_deg)),
        uv_offset=Vector(pivot_loc),
    )


def build_doors_and_windows(col: bpy.types.Collection, mats: dict[str, bpy.types.Material]) -> None:
    # 1. Door Frames / Jambs (recessed outside the 1.0m x 2.1m clear doorway volumes!)
    bm_jambs = bmesh.new()
    # Front Door Jamb (clear X: 1.50..2.50, Z: 0.10..2.20)
    add_box(bm_jambs, FRONT_DOOR_X0 - JAMB_T, FRONT_DOOR_X0, -0.012, WALL_T + 0.012, DOOR_Z0, DOOR_Z1 + JAMB_T, 0)
    add_box(bm_jambs, FRONT_DOOR_X1, FRONT_DOOR_X1 + JAMB_T, -0.012, WALL_T + 0.012, DOOR_Z0, DOOR_Z1 + JAMB_T, 0)
    add_box(bm_jambs, FRONT_DOOR_X0, FRONT_DOOR_X1, -0.012, WALL_T + 0.012, DOOR_Z1, DOOR_Z1 + JAMB_T, 0)

    px0, px1 = X_DIV - PART_T / 2 - 0.012, X_DIV + PART_T / 2 + 0.012
    # CR Door Jamb (clear Y: 3.64..4.64, Z: 0.10..2.20)
    add_box(bm_jambs, px0, px1, CR_DOOR_Y0 - JAMB_T, CR_DOOR_Y0, DOOR_Z0, DOOR_Z1 + JAMB_T, 0)
    add_box(bm_jambs, px0, px1, CR_DOOR_Y1, CR_DOOR_Y1 + JAMB_T, DOOR_Z0, DOOR_Z1 + JAMB_T, 0)
    add_box(bm_jambs, px0, px1, CR_DOOR_Y0, CR_DOOR_Y1, DOOR_Z1, DOOR_Z1 + JAMB_T, 0)

    # Bedroom Doorway Jamb (clear Y: 1.11..2.11, Z: 0.10..2.20) — NO door leaf!
    add_box(bm_jambs, px0, px1, BED_DOOR_Y0 - JAMB_T, BED_DOOR_Y0, DOOR_Z0, DOOR_Z1 + JAMB_T, 0)
    add_box(bm_jambs, px0, px1, BED_DOOR_Y1, BED_DOOR_Y1 + JAMB_T, DOOR_Z0, DOOR_Z1 + JAMB_T, 0)
    add_box(bm_jambs, px0, px1, BED_DOOR_Y0, BED_DOOR_Y1, DOOR_Z1, DOOR_Z1 + JAMB_T, 0)

    finalize_mesh_object("Door_Frames", bm_jambs, col, mats, ["Mat_Wood_Framing"])

    # 2. Hinged Doors (separate objects, pivot on hinge edge, scale = 1,1,1)
    build_plank_door(
        "Door_Front", width=0.98, height=2.08, thickness=0.036,
        axis="-X", pivot_loc=(FRONT_DOOR_X1 - 0.005, 0.138, SLAB_Z + 0.006), rot_z_deg=0,
        col=col, mats=mats, plank_mat="Mat_Ext_Plywood_Weathered",
    )

    build_plank_door(
        "Door_CR", width=0.98, height=2.08, thickness=0.032,
        axis="-Y", pivot_loc=(X_DIV + PART_T / 2 - 0.004, CR_DOOR_Y1 - 0.005, SLAB_Z + 0.006), rot_z_deg=0,
        col=col, mats=mats, plank_mat="Mat_Int_Plywood_Raw",
    )

    build_plank_door(
        "Door_Bedroom", width=0.98, height=2.08, thickness=0.032,
        axis="-Y", pivot_loc=(X_DIV + PART_T / 2 - 0.004, BED_DOOR_Y1 - 0.005, SLAB_Z + 0.006), rot_z_deg=0,
        col=col, mats=mats, plank_mat="Mat_Int_Plywood_Raw",
    )

    # 3. Window 1: Main Room Left (X=0.0, Y: 1.50..2.80, Z: 1.00..2.00) — framed push-out shutter + visible tukod stick
    bm_wl = bmesh.new()
    add_box(bm_wl, -0.02, WALL_T + 0.015, 1.50 - JAMB_T, 1.50, 1.00 - JAMB_T, 2.00 + JAMB_T, 0)
    add_box(bm_wl, -0.02, WALL_T + 0.015, 2.80, 2.80 + JAMB_T, 1.00 - JAMB_T, 2.00 + JAMB_T, 0)
    add_box(bm_wl, -0.03, WALL_T + 0.02, 1.50 - JAMB_T, 2.80 + JAMB_T, 1.00 - JAMB_T, 1.00, 0)
    add_box(bm_wl, -0.02, WALL_T + 0.015, 1.50, 2.80, 2.00, 2.00 + JAMB_T, 0)

    ang = math.radians(38.0)
    shutter_h = 0.99
    shutter_w = 1.29
    d_down = Vector((-math.sin(ang), 0.0, -math.cos(ang)))
    d_out = Vector((-math.cos(ang), 0.0, math.sin(ang)))
    p_top_mid = Vector((-0.015, 2.15, 2.00))
    n_pl = 6
    gap = 0.005
    pw = (shutter_w - 0.08 - gap * (n_pl - 1)) / n_pl
    for i in range(n_pl):
        yc = 1.545 + i * (pw + gap) + pw * 0.5
        a = Vector((p_top_mid.x, yc, p_top_mid.z)) + d_down * 0.04 + d_out * 0.014
        b = a + d_down * (shutter_h - 0.08)
        add_beam(bm_wl, a, b, pw, 0.022, 1, up_hint=d_out)
    for sy in (1.525, 2.775):
        a = Vector((p_top_mid.x, sy, p_top_mid.z)) + d_out * 0.016
        add_beam(bm_wl, a, a + d_down * shutter_h, 0.048, 0.034, 0, up_hint=d_out)
    for frac in (0.022, 0.978):
        c0 = Vector((p_top_mid.x, 1.505, p_top_mid.z)) + d_down * (shutter_h * frac) + d_out * 0.016
        c1 = Vector((p_top_mid.x, 2.795, p_top_mid.z)) + d_down * (shutter_h * frac) + d_out * 0.016
        add_beam(bm_wl, c0, c1, 0.046, 0.034, 0, up_hint=d_out)
    c0 = Vector((p_top_mid.x, 1.54, p_top_mid.z)) + d_down * (shutter_h * 0.50) - d_out * 0.006
    c1 = Vector((p_top_mid.x, 2.76, p_top_mid.z)) + d_down * (shutter_h * 0.50) - d_out * 0.006
    add_beam(bm_wl, c0, c1, 0.050, 0.022, 0, up_hint=d_out)
    p_sill_l = Vector((-0.025, 1.56, 1.00))
    p_prop_tip_l = Vector((p_top_mid.x, 1.56, p_top_mid.z)) + d_down * (shutter_h - 0.06) - d_out * 0.016
    add_beam(bm_wl, p_sill_l, p_prop_tip_l, 0.030, 0.030, 0)
    finalize_mesh_object("Window_MainLeft", bm_wl, col, mats, ["Mat_Wood_Framing", "Mat_Ext_Plywood_Weathered"])

    # 4. Window 2: Bedroom Front (Y=0.0, X: BED_WIN_X0..BED_WIN_X1, Z: 1.00..2.00)
    bm_wb = bmesh.new()
    wx0, wx1 = BED_WIN_X0, BED_WIN_X1
    add_box(bm_wb, wx0 - JAMB_T, wx0, -0.02, WALL_T + 0.015, 1.00 - JAMB_T, 2.00 + JAMB_T, 0)
    add_box(bm_wb, wx1, wx1 + JAMB_T, -0.02, WALL_T + 0.015, 1.00 - JAMB_T, 2.00 + JAMB_T, 0)
    add_box(bm_wb, wx0 - JAMB_T, wx1 + JAMB_T, -0.03, WALL_T + 0.02, 1.00 - JAMB_T, 1.00, 0)
    add_box(bm_wb, wx0, wx1, -0.02, WALL_T + 0.015, 2.00, 2.00 + JAMB_T, 0)

    d_down_f = Vector((0.0, -math.sin(ang), -math.cos(ang)))
    d_out_f = Vector((0.0, -math.cos(ang), math.sin(ang)))
    shutter_wf = (wx1 - wx0) - 0.01
    n_plf = 5
    pwf = (shutter_wf - 0.08 - gap * (n_plf - 1)) / n_plf
    for i in range(n_plf):
        xc = wx0 + 0.045 + i * (pwf + gap) + pwf * 0.5
        a = Vector((xc, -0.015, 2.00)) + d_down_f * 0.04 + d_out_f * 0.014
        b = a + d_down_f * (shutter_h - 0.08)
        add_beam(bm_wb, a, b, pwf, 0.022, 1, up_hint=d_out_f)
    for sx in (wx0 + 0.025, wx1 - 0.025):
        a = Vector((sx, -0.015, 2.00)) + d_out_f * 0.016
        add_beam(bm_wb, a, a + d_down_f * shutter_h, 0.048, 0.034, 0, up_hint=d_out_f)
    for frac in (0.022, 0.978):
        c0 = Vector((wx0 + 0.005, -0.015, 2.00)) + d_down_f * (shutter_h * frac) + d_out_f * 0.016
        c1 = Vector((wx1 - 0.005, -0.015, 2.00)) + d_down_f * (shutter_h * frac) + d_out_f * 0.016
        add_beam(bm_wb, c0, c1, 0.046, 0.034, 0, up_hint=d_out_f)
    c0 = Vector((wx0 + 0.04, -0.015, 2.00)) + d_down_f * (shutter_h * 0.50) - d_out_f * 0.006
    c1 = Vector((wx1 - 0.04, -0.015, 2.00)) + d_down_f * (shutter_h * 0.50) - d_out_f * 0.006
    add_beam(bm_wb, c0, c1, 0.050, 0.022, 0, up_hint=d_out_f)
    p_sill_f = Vector((wx0 + 0.03, -0.026, 0.985))
    p_tip_f = Vector((wx0 + 0.09, -0.015, 2.00)) + d_down_f * (shutter_h - 0.04) - d_out_f * 0.002
    add_beam(bm_wb, p_sill_f, p_tip_f, 0.026, 0.026, 0)
    finalize_mesh_object("Window_BedFront", bm_wb, col, mats, ["Mat_Wood_Framing", "Mat_Ext_Plywood_Weathered"])

    # 5. Window 3: Kitchen Back (Y=5.0, X: 1.20..2.40, Z: 1.20..2.00) — open wooden-frame jalousie / louvers
    bm_wk = bmesh.new()
    y_in, y_out = HOUSE_D - WALL_T - 0.015, HOUSE_D + 0.02
    add_box(bm_wk, 1.20 - JAMB_T, 1.20, y_in, y_out, 1.20 - JAMB_T, 2.00 + JAMB_T, 0)
    add_box(bm_wk, 2.40, 2.40 + JAMB_T, y_in, y_out, 1.20 - JAMB_T, 2.00 + JAMB_T, 0)
    add_box(bm_wk, 1.20, 2.40, y_in - .004, y_out + 0.01, 1.20 - JAMB_T, 1.20, 0)
    add_box(bm_wk, 1.20, 2.40, y_in, y_out, 2.00, 2.00 + JAMB_T, 0)
    add_box(bm_wk, 1.78, 1.82, y_in + 0.02, y_out - 0.02, 1.20, 2.00, 0)
    louver_ang = math.radians(32.0)
    louver_up = Vector((0.0, math.sin(louver_ang), math.cos(louver_ang)))
    for i in range(6):
        lz = 1.28 + i * 0.125
        for xa, xb in [(1.205, 1.775), (1.825, 2.395)]:
            add_beam(bm_wk, Vector((xa, HOUSE_D - WALL_T * 0.5, lz)), Vector((xb, HOUSE_D - WALL_T * 0.5, lz)), 0.072, 0.011, 1, up_hint=louver_up)
    finalize_mesh_object("Window_KitchenBack", bm_wk, col, mats, ["Mat_Wood_Framing", "Mat_Int_Plywood_Raw"])

    # 6. Window 4: CR High Louvered Vent (Y=5.0, X: CR_VENT_X0..CR_VENT_X1, Z: 1.85..2.25)
    bm_wv = bmesh.new()
    vx0, vx1 = CR_VENT_X0, CR_VENT_X1
    add_box(bm_wv, vx0 - JAMB_T, vx0, y_in, y_out, 1.85 - JAMB_T, 2.25 + JAMB_T, 0)
    add_box(bm_wv, vx1, vx1 + JAMB_T, y_in, y_out, 1.85 - JAMB_T, 2.25 + JAMB_T, 0)
    add_box(bm_wv, vx0, vx1, y_in - .004, y_out + 0.01, 1.85 - JAMB_T, 1.85, 0)
    add_box(bm_wv, vx0, vx1, y_in, y_out, 2.25, 2.25 + JAMB_T, 0)
    vent_up = Vector((0.0, math.sin(math.radians(38.0)), math.cos(math.radians(38.0))))
    for i in range(4):
        vz = 1.91 + i * 0.095
        add_beam(bm_wv, Vector((vx0 + 0.005, HOUSE_D - WALL_T * 0.5, vz)), Vector((vx1 - 0.005, HOUSE_D - WALL_T * 0.5, vz)), 0.075, 0.012, 0, up_hint=vent_up)
    finalize_mesh_object("Window_CRVent", bm_wv, col, mats, ["Mat_Wood_Framing"])


# ---------------------------------------------------------------------------
# Section 5: Built-Ins & Bedroom Beds (Lababo, Porch Papag, Parents' Bed, Boys' Bed)
# ---------------------------------------------------------------------------
def build_wooden_bed(
    name: str,
    x0: float,
    x1: float,
    y0: float,
    y1: float,
    head_h: float,
    foot_h: float,
    deck_z: float,
    mattress_h: float,
    blanket_mat: str,
    col: bpy.types.Collection,
    mats: dict[str, bpy.types.Material],
) -> bpy.types.Object:
    """Build a coastal Filipino wooden bed with slatted headboard against +X wall, beveled mattress, blanket & 2 pillows."""
    # Slots: 0=Wood Framing, 1=Mattress, 2=Blanket, 3=Pillow
    bm = bmesh.new()
    post = 0.055
    rail_h = 0.095
    rail_z0 = deck_z - rail_h

    # 4 corner posts resting cleanly on floor slab Z = SLAB_Z
    for px, pz_top in ((x0, foot_h), (x1 - post, head_h)):
        for py in (y0, y1 - post):
            add_box(bm, px, px + post, py, py + post, SLAB_Z, pz_top, 0)

    # Side & end bed aprons
    add_box(bm, x0 + post, x1 - post, y0 + 0.01, y0 + 0.042, rail_z0, deck_z, 0)
    add_box(bm, x0 + post, x1 - post, y1 - 0.042, y1 - 0.01, rail_z0, deck_z, 0)
    add_box(bm, x0 + 0.01, x0 + 0.042, y0 + post, y1 - post, rail_z0, foot_h - 0.03, 0)
    add_box(bm, x1 - 0.042, x1 - 0.01, y0 + post, y1 - post, rail_z0, deck_z, 0)

    # Slatted wooden headboard against +X wall
    add_box(bm, x1 - 0.048, x1 - 0.008, y0 + post, y1 - post, head_h - 0.065, head_h - 0.01, 0)
    mid_head_z = 0.5 * (deck_z + mattress_h + head_h - 0.065)
    add_box(bm, x1 - 0.045, x1 - 0.012, y0 + post, y1 - post, mid_head_z - 0.032, mid_head_z + 0.032, 0)
    n_spindles = 5
    for i in range(n_spindles):
        sy = (y0 + post + 0.06) + ((y1 - post - 0.06) - (y0 + post + 0.06)) * i / (n_spindles - 1)
        add_box(bm, x1 - 0.040, x1 - 0.016, sy - 0.022, sy + 0.022, deck_z, head_h - 0.065, 0)

    # Support slats under mattress
    for sx in (x0 + 0.25, x0 + 0.65, x0 + 1.05, x0 + 1.45):
        if sx < x1 - 0.12:
            add_box(bm, sx - 0.04, sx + 0.04, y0 + 0.042, y1 - 0.042, deck_z - 0.035, deck_z, 0)

    # Softly beveled foam mattress (inset slightly inside frame)
    mx0, mx1 = x0 + post + 0.005, x1 - post - 0.005
    my0, my1 = y0 + 0.032, y1 - 0.032
    mz0, mz1 = deck_z, deck_z + mattress_h
    add_rounded_cushion(bm, mx0, mx1, my0, my1, mz0, mz1, mat_idx=1, bevel=0.026, dome=0.008)

    # Draped / folded coastal cotton blanket over the lower 62% of the bed (foot end)
    bl_x0 = mx0 - 0.012
    bl_x1 = mx0 + (mx1 - mx0) * 0.62
    bl_y0 = my0 - 0.012
    bl_y1 = my1 + 0.012
    # Top blanket drape
    add_rounded_cushion(bm, bl_x0, bl_x1, bl_y0, bl_y1, mz1 - 0.012, mz1 + 0.026, mat_idx=2, bevel=0.016, dome=0.006)
    # Folded cuff band near pillow side of blanket
    add_rounded_cushion(bm, bl_x1 - 0.16, bl_x1 + 0.01, bl_y0 + 0.004, bl_y1 - 0.004, mz1 + 0.016, mz1 + 0.040, mat_idx=2, bevel=0.012, dome=0.004)
    # Subtle side overhangs along mattress edges
    add_box(bm, bl_x0 + 0.01, bl_x1 - 0.01, bl_y0 + .003, my0 + 0.005, mz0 + 0.02, mz1 + 0.005, 2)
    add_box(bm, bl_x0 + 0.01, bl_x1 - 0.01, my1 - 0.005, bl_y1 - .003, mz0 + 0.02, mz1 + 0.005, 2)

    # Two sculpted pillows tucked neatly at the headboard end (+X)
    pw_x0, pw_x1 = mx1 - 0.34, mx1 - 0.02
    inner_w = (my1 - my0) - 0.10
    p_gap = 0.06
    p_w = (inner_w - p_gap) * 0.5
    p_z0 = mz1 + 0.002
    p_z1 = p_z0 + 0.088
    for idx in range(2):
        py0 = my0 + 0.05 + idx * (p_w + p_gap)
        py1 = py0 + p_w
        add_rounded_cushion(bm, pw_x0, pw_x1, py0, py1, p_z0, p_z1, mat_idx=3, bevel=0.038, dome=0.024)

    return finalize_mesh_object(
        name, bm, col, mats,
        ["Mat_Wood_Framing", "Mat_Bed_Mattress", blanket_mat, "Mat_Bed_Pillow"],
    )


def build_builtins(col: bpy.types.Collection, mats: dict[str, bpy.types.Material]) -> None:
    # 1. Concrete Lababo (Kitchen Counter/Sink): X: 0.20..2.20, Y: 4.25..4.85, top Z = 0.95m (under back window!)
    bm_lab = bmesh.new()
    for px0, px1 in [(0.20, 0.32), (1.14, 1.26), (2.08, 2.20)]:
        add_box(bm_lab, px0, px1, 4.27, 4.85, SLAB_Z, 0.85, 0)
    add_box(bm_lab, 0.32, 1.14, 4.30, 4.85, 0.20, 0.27, 0)
    add_box(bm_lab, 1.26, 2.08, 4.30, 4.85, 0.20, 0.27, 0)

    bx0, bx1, by0, by1 = 1.38, 2.00, 4.35, 4.75
    basin_floor_z = 0.72
    add_box(bm_lab, 0.20, bx0, 4.25, 4.85, 0.85, 0.95, 0)
    add_box(bm_lab, bx1, 2.20, 4.25, 4.85, 0.85, 0.95, 0)
    add_box(bm_lab, bx0, bx1, 4.25, by0, 0.85, 0.95, 0)
    add_box(bm_lab, bx0, bx1, by1, 4.85, 0.85, 0.95, 0)
    add_box(bm_lab, bx0 - 0.05, bx1 + 0.05, by0 - 0.05, by1 + 0.05, 0.66, basin_floor_z, 0)
    add_box(bm_lab, bx0 - 0.05, bx0, by0 - 0.05, by1 + 0.05, basin_floor_z, 0.85, 0)
    add_box(bm_lab, bx1, bx1 + 0.05, by0 - 0.05, by1 + 0.05, basin_floor_z, 0.85, 0)
    add_box(bm_lab, bx0, bx1, by0 - 0.05, by0, basin_floor_z, 0.85, 0)
    add_box(bm_lab, bx0, bx1, by1, by1 + 0.05, basin_floor_z, 0.85, 0)
    # Concrete backsplash curb along back wall (Z = 0.95..1.05)
    add_box(bm_lab, 0.20, 2.20, 4.80, 4.85, 0.95, 1.05, 0)

    # Galvanized iron wall faucet spigot + valve handle + recessed basin drain plate (slot 1 = Mat_Metal_Hardware)
    fx = 0.5 * (bx0 + bx1)  # 1.69m
    # Wall flange + horizontal pipe protruding cleanly below window sill (Z = 1.12m)
    add_box(bm_lab, fx - 0.026, fx + 0.026, 4.82, 4.85, 1.085, 1.137, 1)
    add_box(bm_lab, fx - 0.012, fx + 0.012, 4.66, 4.82, 1.100, 1.124, 1)
    # Downward spigot nozzle
    add_box(bm_lab, fx - 0.011, fx + 0.011, 4.66, 4.684, 1.060, 1.100, 1)
    # Small cross tap handle atop pipe
    add_box(bm_lab, fx - 0.008, fx + 0.008, 4.74, 4.76, 1.124, 1.152, 1)
    add_box(bm_lab, fx - 0.032, fx + 0.032, 4.742, 4.758, 1.146, 1.160, 1)
    # Recessed basin drain grate
    add_box(bm_lab, fx - 0.038, fx + 0.038, 4.51, 4.59, basin_floor_z, basin_floor_z + 0.009, 1)

    finalize_mesh_object("Builtin_Lababo", bm_lab, col, mats, ["Mat_Int_Cement_Bare", "Mat_Metal_Hardware"])

    # 2. Wooden Papag Bench: front porch right side (X: 4.05..5.75, Y: -1.36..-0.52, seat top Z = 0.45m)
    bm_pap = bmesh.new()
    px0, px1 = 4.05, 5.75
    py0, py1 = -1.36, -0.52
    seat_z = 0.45
    slat_t = 0.032
    frame_top = seat_z - slat_t

    leg_w = 0.062
    for lx in (px0 + 0.04, 0.5 * (px0 + px1), px1 - 0.04):
        top_front = 0.65 if lx in (px0 + 0.04, px1 - 0.04) else frame_top
        add_box(bm_pap, lx - leg_w / 2, lx + leg_w / 2, py0 + 0.02, py0 + 0.02 + leg_w, 0.0, top_front, 0)
        top_back = 0.88 if lx in (px0 + 0.04, px1 - 0.04) else 0.85
        add_box(bm_pap, lx - leg_w / 2, lx + leg_w / 2, py1 - 0.02 - leg_w, py1 - 0.02, 0.0, top_back, 0)
        add_box(bm_pap, lx - 0.025, lx + 0.025, py0 + 0.06, py1 - 0.06, frame_top - 0.065, frame_top, 0)
        add_box(bm_pap, lx - 0.022, lx + 0.022, py0 + 0.06, py1 - 0.06, 0.14, 0.19, 0)

    add_box(bm_pap, px0 + 0.04, px1 - 0.04, py0 + 0.03, py0 + 0.075, frame_top - 0.07, frame_top, 0)
    add_box(bm_pap, px0 + 0.04, px1 - 0.04, py1 - 0.075, py1 - 0.03, frame_top - 0.07, frame_top, 0)
    add_box(bm_pap, px0 + 0.04, px1 - 0.04, -0.96, -0.92, 0.14, 0.19, 0)

    for ax in (px0 + 0.04, px1 - 0.04):
        add_box(bm_pap, ax - 0.036, ax + 0.036, py0 + 0.01, py1 - 0.02, 0.63, 0.67, 0)

    n_slats = 10
    slat_gap = 0.015
    usable_d = (py1 - 0.05) - py0
    slat_d = (usable_d - slat_gap * (n_slats - 1)) / n_slats
    for i in range(n_slats):
        sy0 = py0 + i * (slat_d + slat_gap)
        sy1 = sy0 + slat_d
        add_box(bm_pap, px0, px1, sy0, sy1, frame_top, seat_z, 0)

    for i in range(5):
        bz0 = 0.51 + i * 0.074
        add_box(bm_pap, px0 + 0.01, px1 - 0.01, py1 - 0.045, py1 - 0.018, bz0, bz0 + 0.054, 0)

    finalize_mesh_object("Builtin_Papag", bm_pap, col, mats, ["Mat_Wood_Framing"])

    # 3. Bedroom (Kwarto) Beds — Parents' Double Bed & Boys' Bed cleanly against walls with 1.05m walking path!
    # Parents' Bed: back-right corner of Bedroom against solid CR wall (Y=3.31) and right wall (X=5.85)
    build_wooden_bed(
        name="Bed_Parents",
        x0=3.94, x1=5.83,
        y0=2.13, y1=3.28,
        head_h=0.96, foot_h=0.50, deck_z=0.38, mattress_h=0.14,
        blanket_mat="Mat_Bed_Blanket_Parents",
        col=col, mats=mats,
    )

    # Boys' Bed: front-right corner of Bedroom against front wall (Y=0.15, under front window) and right wall (X=5.85)
    build_wooden_bed(
        name="Bed_Boys",
        x0=3.96, x1=5.83,
        y0=0.17, y1=1.07,
        head_h=0.82, foot_h=0.44, deck_z=0.33, mattress_h=0.13,
        blanket_mat="Mat_Bed_Blanket_Boys",
        col=col, mats=mats,
    )


# ---------------------------------------------------------------------------
# Section 5B: Complete Interior Furniture & Household Props (Kitchen, Dining, Sala, Entry, Bedroom, CR, Porch)
# ---------------------------------------------------------------------------
def build_interior_furniture(col: bpy.types.Collection, mats: dict[str, bpy.types.Material]) -> None:
    # -----------------------------------------------------------------------
    # 1. Kitchen_Stove_Cookware — 2-Burner Gas Stove, Kaldero Pot, Kettle & Under-Counter LPG Tank
    # -----------------------------------------------------------------------
    bm_st = bmesh.new()
    # Slots: 0=Metal_Hardware, 1=Stainless_Pot, 2=Screen_Dark, 3=Plastic_Coastal_Blue, 4=Terracotta_Accent
    counter_z = 0.95
    sx0, sx1, sy0, sy1 = 0.30, 0.94, 4.35, 4.73
    # 4 rubber feet resting on concrete counter
    for fx in (sx0 + 0.04, sx1 - 0.04):
        for fy in (sy0 + 0.04, sy1 - 0.04):
            add_cylinder(bm_st, fx, fy, counter_z, counter_z + 0.014, 0.016, 0.016, segs=10, mat_idx=2)
    # Brushed steel stove chassis + dark front control panel
    add_box(bm_st, sx0, sx1, sy0 + 0.015, sy1, counter_z + 0.014, counter_z + 0.088, 1)
    add_box(bm_st, sx0 + 0.008, sx1 - 0.008, sy0, sy0 + 0.018, counter_z + 0.022, counter_z + 0.084, 0)
    # Two rotary burner knobs on front face
    for kx in (0.47, 0.77):
        add_cylinder(bm_st, kx, sy0 - 0.010, counter_z + 0.036, counter_z + 0.072, 0.017, 0.015, segs=12, mat_idx=2, axis="Y")
        # Raised cast-iron burner rings + cross grates
        add_hollow_vessel(bm_st, kx, 4.54, counter_z + 0.088, counter_z + 0.112, 0.095, 0.092, wall_t=0.014, floor_t=0.010, segs=16, mat_idx=2)
        add_box(bm_st, kx - 0.105, kx + 0.105, 4.532, 4.548, counter_z + 0.102, counter_z + 0.115, 2)
        add_box(bm_st, kx - 0.008, kx + 0.008, 4.435, 4.645, counter_z + 0.100, counter_z + 0.113, 2)
        add_cylinder(bm_st, kx, 4.54, counter_z + 0.088, counter_z + 0.104, 0.042, 0.040, segs=12, mat_idx=0)

    # Aluminum Kaldero (Rice/Stew Cooking Pot) with lid on left burner
    pot_z0 = counter_z + 0.114
    add_cylinder(bm_st, 0.47, 4.54, pot_z0, pot_z0 + 0.125, 0.092, 0.102, segs=18, mat_idx=1)
    # Side loop ears
    for side in (-1.0, 1.0):
        add_box(bm_st, 0.47 + side * 0.098, 0.47 + side * 0.128, 4.524, 4.556, pot_z0 + 0.082, pot_z0 + 0.100, 2)
    # Domed lid + knob
    add_cylinder(bm_st, 0.47, 4.54, pot_z0 + 0.125, pot_z0 + 0.144, 0.106, 0.068, segs=18, mat_idx=1)
    add_cylinder(bm_st, 0.47, 4.54, pot_z0 + 0.144, pot_z0 + 0.166, 0.018, 0.022, segs=12, mat_idx=2)

    # Coastal Aluminum Kettle (Takure) on right burner
    add_cylinder(bm_st, 0.77, 4.54, pot_z0, pot_z0 + 0.098, 0.088, 0.072, segs=16, mat_idx=1)
    add_cylinder(bm_st, 0.77, 4.54, pot_z0 + 0.098, pot_z0 + 0.112, 0.052, 0.042, segs=14, mat_idx=1)
    add_cylinder(bm_st, 0.77, 4.54, pot_z0 + 0.112, pot_z0 + 0.126, 0.012, 0.014, segs=10, mat_idx=2)
    # Spout & arched kettle handle
    add_beam(bm_st, Vector((0.83, 4.54, pot_z0 + 0.052)), Vector((0.91, 4.54, pot_z0 + 0.105)), 0.022, 0.022, 1)
    add_beam(bm_st, Vector((0.71, 4.54, pot_z0 + 0.095)), Vector((0.77, 4.54, pot_z0 + 0.158)), 0.014, 0.016, 2)
    add_beam(bm_st, Vector((0.83, 4.54, pot_z0 + 0.095)), Vector((0.77, 4.54, pot_z0 + 0.158)), 0.014, 0.016, 2)

    # LPG Gas Cylinder Tank on concrete lower bay under stove (Z = 0.27..0.79)
    lpg_x, lpg_y, lpg_z0 = 0.72, 4.56, 0.27
    add_hollow_vessel(bm_st, lpg_x, lpg_y, lpg_z0, lpg_z0 + 0.055, 0.132, 0.128, wall_t=0.014, floor_t=0.014, segs=16, mat_idx=3)
    add_cylinder(bm_st, lpg_x, lpg_y, lpg_z0 + 0.045, lpg_z0 + 0.375, 0.148, 0.148, segs=18, mat_idx=3)
    add_cylinder(bm_st, lpg_x, lpg_y, lpg_z0 + 0.375, lpg_z0 + 0.435, 0.148, 0.068, segs=18, mat_idx=3)
    add_hollow_vessel(bm_st, lpg_x, lpg_y, lpg_z0 + 0.425, lpg_z0 + 0.505, 0.095, 0.098, wall_t=0.014, floor_t=0.012, segs=14, mat_idx=3)
    # Regulator valve + orange safety collar
    add_cylinder(bm_st, lpg_x, lpg_y, lpg_z0 + 0.435, lpg_z0 + 0.495, 0.022, 0.022, segs=10, mat_idx=0)
    add_cylinder(bm_st, lpg_x, lpg_y, lpg_z0 + 0.485, lpg_z0 + 0.515, 0.036, 0.034, segs=12, mat_idx=4)

    finalize_mesh_object(
        "Kitchen_Stove_Cookware", bm_st, col, mats,
        ["Mat_Metal_Hardware", "Mat_Stainless_Pot", "Mat_Screen_Dark", "Mat_Plastic_Coastal_Blue", "Mat_Terracotta_Accent"],
    )

    # -----------------------------------------------------------------------
    # 2. Kitchen_Counter_Props — Dish Drying Rack, Plates, Cutting Board, Soap, Under-Sink Basin & Pots
    # -----------------------------------------------------------------------
    bm_kp = bmesh.new()
    # Slots: 0=Wood_Framing, 1=Int_Plywood_Raw, 2=Ceramic_Enamel, 3=Plastic_Coastal_Blue, 4=Stainless_Pot, 5=Terracotta_Accent, 6=Foliage_Coastal
    # Wooden dish drying rack (Paminggalan) left of sink: X: 0.99..1.33, Y: 4.38..4.75, Z: 0.95..1.18
    rx0, rx1, ry0, ry1 = 0.99, 1.33, 4.38, 4.75
    add_box(bm_kp, rx0, rx1, ry0, ry1, counter_z, counter_z + 0.018, 4)  # drip tray
    for px in (rx0 + 0.015, rx1 - 0.015):
        for py in (ry0 + 0.015, ry1 - 0.015):
            add_box(bm_kp, px - 0.012, px + 0.012, py - 0.012, py + 0.012, counter_z + 0.016, counter_z + 0.21, 0)
    for hz in (counter_z + 0.055, counter_z + 0.195):
        add_box(bm_kp, rx0 + 0.01, rx1 - 0.01, ry0 + 0.008, ry0 + 0.026, hz - 0.010, hz + 0.010, 0)
        add_box(bm_kp, rx0 + 0.01, rx1 - 0.01, ry1 - 0.026, ry1 - 0.008, hz - 0.010, hz + 0.010, 0)
        add_box(bm_kp, rx0 + 0.008, rx0 + 0.026, ry0 + 0.01, ry1 - 0.01, hz - 0.010, hz + 0.010, 0)
        add_box(bm_kp, rx1 - 0.026, rx1 - 0.008, ry0 + 0.01, ry1 - 0.01, hz - 0.010, hz + 0.010, 0)
    # 5 upright ceramic plates stacked neatly in dish rack
    for i in range(5):
        px = rx0 + 0.055 + i * 0.044
        add_horizontal_cylinder(bm_kp, px, 4.56, counter_z + 0.135, 0.015, 0.095, 0.095, axis="X", segs=16, mat_idx=2)
    # 2 upside-down ceramic mugs beside plates
    for my in (4.46, 4.64):
        add_cylinder(bm_kp, rx1 - 0.055, my, counter_z + 0.022, counter_z + 0.110, 0.036, 0.034, segs=12, mat_idx=2)

    # Wooden chopping board leaning at far left backsplash
    add_rotated_box(bm_kp, (0.242, 4.56, counter_z + 0.13), (0.022, 0.24, 0.27), (0.0, math.radians(-10.0), 0.0), mat_idx=1)

    # Dish soap bottle & yellow/terracotta sponge right of sink (X: 2.04..2.18)
    add_cylinder(bm_kp, 2.11, 4.62, counter_z, counter_z + 0.145, 0.032, 0.028, segs=12, mat_idx=6)
    add_cylinder(bm_kp, 2.11, 4.62, counter_z + 0.145, counter_z + 0.178, 0.014, 0.012, segs=10, mat_idx=2)
    add_box(bm_kp, 2.05, 2.14, 4.44, 4.52, counter_z, counter_z + 0.028, 5)

    # Under-sink concrete shelf storage (Z = 0.27..0.63): hollow coastal-blue planggana basin + spare pot + bucket
    add_hollow_vessel(bm_kp, 1.66, 4.56, 0.27, 0.41, 0.155, 0.198, wall_t=0.014, floor_t=0.016, segs=16, mat_idx=3)
    add_hollow_vessel(bm_kp, 1.38, 4.58, 0.27, 0.39, 0.088, 0.095, wall_t=0.012, floor_t=0.014, segs=14, mat_idx=4)
    add_cylinder(bm_kp, 1.94, 4.56, 0.27, 0.47, 0.082, 0.096, segs=14, mat_idx=5)

    finalize_mesh_object(
        "Kitchen_Counter_Props", bm_kp, col, mats,
        [
            "Mat_Wood_Framing", "Mat_Int_Plywood_Raw", "Mat_Ceramic_Enamel",
            "Mat_Plastic_Coastal_Blue", "Mat_Stainless_Pot", "Mat_Terracotta_Accent", "Mat_Foliage_Coastal",
        ],
    )

    # -----------------------------------------------------------------------
    # 3. Kitchen_Wall_Shelves — Back-wall & Left-wall Open Shelves with Jars, Bowls, Bottles & Tin
    # -----------------------------------------------------------------------
    bm_ks = bmesh.new()
    # Slots: 0=Wood_Framing, 1=Int_Plywood_Raw, 2=Ceramic_Enamel, 3=Plastic_Coastal_Blue, 4=Terracotta_Accent, 5=Stainless_Pot, 6=Foliage_Coastal
    # Two back-wall shelves left of Kitchen Window (X: 0.24..1.10, Y: 4.56..4.812, clear of studs & window)
    for sz in (1.42, 1.78):
        add_box(bm_ks, 0.24, 1.10, 4.56, 4.812, sz, sz + 0.028, 1)
        for bx in (0.36, 0.98):
            add_box(bm_ks, bx - 0.018, bx + 0.018, 4.62, 4.812, sz - 0.12, sz, 0)
            add_beam(bm_ks, Vector((bx, 4.79, sz - 0.11)), Vector((bx, 4.60, sz - 0.008)), 0.026, 0.026, 0)

    # Lower back shelf (Z=1.448): stacked ceramic bowls, blue & terracotta condiment jars, steel canister
    add_hollow_vessel(bm_ks, 0.36, 4.67, 1.448, 1.515, 0.056, 0.076, wall_t=0.010, floor_t=0.012, segs=14, mat_idx=2)
    add_hollow_vessel(bm_ks, 0.36, 4.67, 1.510, 1.572, 0.054, 0.074, wall_t=0.010, floor_t=0.012, segs=14, mat_idx=2)
    for jx, jm, jh, lbl in ((0.56, 4, 0.135, "pantry_toyo"), (0.72, 3, 0.150, "pantry_suka"),
                            (0.88, 5, 0.165, "pantry_sardinas"), (1.02, 2, 0.115, "pantry_kape")):
        add_labeled_cylinder(bm_ks, jx, 4.68, 1.448, 1.448 + jh, 0.044, 0.044, 14, jm, 7,
                             1.448 + 0.025, 1.448 + 0.085, DECAL_ATLAS[lbl])
        add_cylinder(bm_ks, jx, 4.68, 1.448 + jh, 1.448 + jh + 0.018, 0.038, 0.038, segs=12, mat_idx=0)

    # Upper back shelf (Z=1.808): tall oil/soy bottles, enamel mugs, woven storage box
    add_box(bm_ks, 0.28, 0.56, 4.59, 4.78, 1.808, 1.96, 4)
    for bx, bm_i, bh in ((0.68, 6, 0.22), (0.80, 0, 0.20), (0.94, 2, 0.12), (1.04, 3, 0.12)):
        add_cylinder(bm_ks, bx, 4.68, 1.808, 1.808 + bh * 0.72, 0.032, 0.030, segs=12, mat_idx=bm_i)
        add_cylinder(bm_ks, bx, 4.68, 1.808 + bh * 0.72, 1.808 + bh, 0.015, 0.014, segs=10, mat_idx=bm_i)

    # Left-wall spice shelf above kitchen counter (X: 0.188..0.38, Y: 3.98..4.66, Z = 1.42m)
    add_box(bm_ks, 0.188, 0.38, 3.98, 4.66, 1.42, 1.448, 1)
    for by in (4.08, 4.56):
        add_box(bm_ks, 0.188, 0.34, by - 0.018, by + 0.018, 1.32, 1.42, 0)
    for idx, sy in enumerate((4.08, 4.22, 4.36, 4.50)):
        add_cylinder(bm_ks, 0.28, sy, 1.448, 1.448 + 0.11 + (idx % 2) * 0.035, 0.034, 0.032, segs=12, mat_idx=(2, 4, 3, 5)[idx])
        add_cylinder(bm_ks, 0.28, sy, 1.448 + 0.11 + (idx % 2) * 0.035, 1.448 + 0.128 + (idx % 2) * 0.035, 0.026, 0.026, segs=10, mat_idx=0)

    finalize_mesh_object(
        "Kitchen_Wall_Shelves", bm_ks, col, mats,
        [
            "Mat_Wood_Framing", "Mat_Int_Plywood_Raw", "Mat_Ceramic_Enamel",
            "Mat_Plastic_Coastal_Blue", "Mat_Terracotta_Accent", "Mat_Stainless_Pot", "Mat_Foliage_Coastal",
            "Mat_Home_Decals",
        ],
    )

    # -----------------------------------------------------------------------
    # 4. Kitchen_Water_Dispenser_Stand — Wooden Utility Stand, 5-Gal Blue Water Jug & Rice Sack
    # -----------------------------------------------------------------------
    bm_wd = bmesh.new()
    # Slots: 0=Wood_Framing, 1=Int_Plywood_Raw, 2=Plastic_Coastal_Blue, 3=Ceramic_Enamel, 4=Bed_Mattress, 5=Metal_Hardware
    wx0, wx1, wy0, wy1 = 2.28, 2.74, 4.34, 4.80
    top_z = 0.84
    for lx in (wx0 + 0.025, wx1 - 0.025):
        for ly in (wy0 + 0.025, wy1 - 0.025):
            add_box(bm_wd, lx - 0.024, lx + 0.024, ly - 0.024, ly + 0.024, SLAB_Z, top_z - 0.025, 0)
    add_box(bm_wd, wx0, wx1, wy0, wy1, top_z - 0.028, top_z, 1)
    add_box(bm_wd, wx0 + 0.02, wx1 - 0.02, wy0 + 0.02, wy1 - 0.02, 0.22, 0.248, 1)

    # 5-gallon blue coastal drinking water container (Gallon) with white dispenser base & spigot
    cx, cy = 2.51, 4.57
    add_cylinder(bm_wd, cx, cy, top_z, top_z + 0.095, 0.145, 0.138, segs=16, mat_idx=3)
    add_box(bm_wd, cx - 0.016, cx + 0.016, cy - 0.178, cy - 0.130, top_z + 0.032, top_z + 0.056, 5)  # dispenser spigot
    add_cylinder(bm_wd, cx, cy, top_z + 0.095, top_z + 0.425, 0.140, 0.140, segs=18, mat_idx=2)
    add_cylinder(bm_wd, cx, cy, top_z + 0.425, top_z + 0.485, 0.140, 0.052, segs=18, mat_idx=2)
    add_cylinder(bm_wd, cx, cy, top_z + 0.485, top_z + 0.520, 0.048, 0.048, segs=12, mat_idx=3)
    # Ceramic drinking cup on stand corner
    add_hollow_vessel(bm_wd, wx0 + 0.068, wy0 + 0.072, top_z, top_z + 0.088, 0.032, 0.036, wall_t=0.008, floor_t=0.010, segs=12, mat_idx=3)

    # Plump woven rice sack seated on lower shelf (Z = 0.248..0.60)
    add_rounded_cushion(bm_wd, wx0 + 0.055, wx1 - 0.055, wy0 + 0.06, wy1 - 0.06, 0.248, 0.57, mat_idx=4, bevel=0.045, dome=0.028)
    add_box(bm_wd, wx0 + 0.08, wx1 - 0.08, wy0 + 0.20, wy1 - 0.20, 0.57, 0.61, 4)  # tied sack cuff
    # Printed sack label just proud of the room-facing (-Y) side
    add_decal_box(bm_wd, wx0 + 0.10, wx1 - 0.10, wy0 + 0.054, wy0 + 0.062, 0.30, 0.53, "ymin", 4, 6,
                  DECAL_ATLAS["rice_sack_print"])

    finalize_mesh_object(
        "Kitchen_Water_Dispenser_Stand", bm_wd, col, mats,
        [
            "Mat_Wood_Framing", "Mat_Int_Plywood_Raw", "Mat_Plastic_Coastal_Blue",
            "Mat_Ceramic_Enamel", "Mat_Bed_Mattress", "Mat_Metal_Hardware", "Mat_Home_Decals",
        ],
    )

    # -----------------------------------------------------------------------
    # 5. Furniture_Dining_Set — Wooden Dining Table, 4 Slatted Coastal Chairs & Tableware
    # -----------------------------------------------------------------------
    bm_dn = bmesh.new()
    # Slots: 0=Wood_Framing, 1=Int_Plywood_Raw, 2=Bed_Blanket_Parents, 3=Ceramic_Enamel, 4=Stainless_Pot, 5=Terracotta_Accent, 6=Bed_Mattress
    tx0, tx1, ty0, ty1 = 0.56, 1.60, 2.86, 3.52
    t_top = SLAB_Z + 0.75  # 0.85m
    # 4 legs + recessed apron frame
    for lx in (tx0 + 0.05, tx1 - 0.05):
        for ly in (ty0 + 0.05, ty1 - 0.05):
            add_box(bm_dn, lx - 0.028, lx + 0.028, ly - 0.028, ly + 0.028, SLAB_Z, t_top - 0.036, 0)
    add_box(bm_dn, tx0 + 0.06, tx1 - 0.06, ty0 + 0.04, ty0 + 0.072, t_top - 0.11, t_top - 0.036, 0)
    add_box(bm_dn, tx0 + 0.06, tx1 - 0.06, ty1 - 0.072, ty1 - 0.04, t_top - 0.11, t_top - 0.036, 0)
    add_box(bm_dn, tx0 + 0.04, tx0 + 0.072, ty0 + 0.06, ty1 - 0.06, t_top - 0.11, t_top - 0.036, 0)
    add_box(bm_dn, tx1 - 0.072, tx1 - 0.04, ty0 + 0.06, ty1 - 0.06, t_top - 0.11, t_top - 0.036, 0)
    # Thick planked tabletop (4 boards with subtle joinery bevel)
    n_tb = 4
    tb_gap = 0.004
    tb_d = ((ty1 - ty0) - tb_gap * (n_tb - 1)) / n_tb
    for i in range(n_tb):
        by0 = ty0 + i * (tb_d + tb_gap)
        add_box(bm_dn, tx0, tx1, by0, by0 + tb_d, t_top - 0.036, t_top, 1)
    # Coastal woven seafoam table runner down the middle
    add_box(bm_dn, tx0 + 0.06, tx1 - 0.06, 3.07, 3.31, t_top, t_top + 0.008, 2)

    # Story props and place settings are staged by the game; keep the working surface clear.
    def add_dining_chair(cx: float, cy: float, back_dir: tuple[int, int]) -> None:
        cw, cd = 0.38, 0.38
        seat_z = SLAB_Z + 0.43  # 0.53m
        back_top = SLAB_Z + 0.85  # 0.95m
        hx, hy = cw * 0.5, cd * 0.5
        bx, by = back_dir
        for sx in (-1, 1):
            for sy in (-1, 1):
                is_back = (bx != 0 and sx == bx) or (by != 0 and sy == by)
                lz1 = back_top if is_back else seat_z - 0.025
                lx = cx + sx * (hx - 0.024)
                ly = cy + sy * (hy - 0.024)
                add_box(bm_dn, lx - 0.019, lx + 0.019, ly - 0.019, ly + 0.019, SLAB_Z, lz1, 0)
        # Stretchers & wooden seat plank
        add_box(bm_dn, cx - hx + 0.03, cx + hx - 0.03, cy - hy + 0.02, cy - hy + 0.044, SLAB_Z + 0.14, SLAB_Z + 0.168, 0)
        add_box(bm_dn, cx - hx + 0.03, cx + hx - 0.03, cy + hy - 0.044, cy + hy - 0.02, SLAB_Z + 0.14, SLAB_Z + 0.168, 0)
        add_box(bm_dn, cx - hx, cx + hx, cy - hy, cy + hy, seat_z - 0.028, seat_z, 1)
        # Backrest horizontal slats
        for rz in (seat_z + 0.16, seat_z + 0.28, back_top - 0.038):
            if bx != 0:
                rx = cx + bx * (hx - 0.024)
                add_box(bm_dn, rx - 0.014, rx + 0.014, cy - hy + 0.03, cy + hy - 0.03, rz - 0.024, rz + 0.024, 1)
            else:
                ry = cy + by * (hy - 0.024)
                add_box(bm_dn, cx - hx + 0.03, cx + hx - 0.03, ry - 0.014, ry + 0.014, rz - 0.024, rz + 0.024, 1)

    add_dining_chair(0.39, 3.19, (-1, 0))  # Left chair
    add_dining_chair(1.90, 3.19, (+1, 0))  # Right chair
    add_dining_chair(1.08, 3.66, (0, +1))  # Back chair
    add_dining_chair(1.08, 2.72, (0, -1))  # Front chair

    finalize_mesh_object(
        "Furniture_Dining_Set", bm_dn, col, mats,
        [
            "Mat_Wood_Framing", "Mat_Int_Plywood_Raw", "Mat_Bed_Blanket_Parents",
            "Mat_Ceramic_Enamel", "Mat_Stainless_Pot", "Mat_Terracotta_Accent", "Mat_Bed_Mattress",
        ],
    )

    # -----------------------------------------------------------------------
    # 6. Furniture_Sala_Bench — Living Settee under Left Window, Side Stool & Woven Area Rug
    # -----------------------------------------------------------------------
    bm_sb = bmesh.new()
    # Slots: 0=Wood_Framing, 1=Int_Plywood_Raw, 2=Bed_Mattress, 3=Bed_Blanket_Parents, 4=Bed_Blanket_Boys, 5=Ceramic_Enamel, 6=Terracotta_Accent
    bx0, bx1, by0, by1 = 0.19, 0.75, 0.94, 2.26
    seat_z = SLAB_Z + 0.37  # 0.47m wood deck; cushion rises to 0.54m
    back_z = 0.94  # strictly below left window sill Z = 1.00m!
    # 6 sturdy legs (front/back, 3 along Y)
    for ly in (by0 + 0.032, 0.5 * (by0 + by1), by1 - 0.032):
        arm_z = 0.68 if ly != 0.5 * (by0 + by1) else seat_z
        add_box(bm_sb, bx1 - 0.06, bx1 - 0.008, ly - 0.028, ly + 0.028, SLAB_Z, arm_z, 0)
        add_box(bm_sb, bx0 + 0.008, bx0 + 0.06, ly - 0.028, ly + 0.028, SLAB_Z, back_z, 0)
        add_box(bm_sb, bx0 + 0.05, bx1 - 0.05, ly - 0.022, ly + 0.022, seat_z - 0.06, seat_z - .004, 0)
    # Seat apron & slatted seat deck
    add_box(bm_sb, bx0 + 0.04, bx1 - 0.01, by0 + 0.04, by1 - 0.04, seat_z - 0.036, seat_z, 1)
    # Armrests at both Y ends
    for ay in (by0 + 0.032, by1 - 0.032):
        add_box(bm_sb, bx0 + 0.01, bx1, ay - 0.032, ay + 0.032, 0.66, 0.70, 0)
    # Slatted backrest against left wall
    for rz in (0.56, 0.67, 0.78, 0.89):
        add_box(bm_sb, bx0 + 0.018, bx0 + 0.046, by0 + 0.04, by1 - 0.04, rz - 0.026, rz + 0.026, 0)
    # Thick woven sand seat cushion + 2 cozy softly leaning throw pillows
    add_rounded_cushion(bm_sb, bx0 + 0.06, bx1 - 0.02, by0 + 0.065, by1 - 0.065, seat_z, seat_z + 0.075, mat_idx=2, bevel=0.022, dome=0.010)
    add_rotated_box(bm_sb, (bx0 + 0.135, by0 + 0.25, seat_z + 0.19), (0.095, 0.28, 0.24), (0.0, math.radians(-16.0), math.radians(10.0)), mat_idx=3)
    add_rotated_box(bm_sb, (bx0 + 0.135, by1 - 0.25, seat_z + 0.19), (0.095, 0.28, 0.24), (0.0, math.radians(-16.0), math.radians(-10.0)), mat_idx=4)

    # Small wooden side table beside the sala bench (X: 0.22..0.64, Y: 2.34..2.68, Z: 0.10..0.52)
    st_x0, st_x1, st_y0, st_y1, st_top = 0.22, 0.64, 2.34, 2.68, 0.52
    for lx in (st_x0 + 0.03, st_x1 - 0.03):
        for ly in (st_y0 + 0.03, st_y1 - 0.03):
            add_box(bm_sb, lx - 0.020, lx + 0.020, ly - 0.020, ly + 0.020, SLAB_Z, st_top - 0.026, 0)
    add_box(bm_sb, st_x0, st_x1, st_y0, st_y1, st_top - 0.026, st_top, 1)
    add_box(bm_sb, st_x0 + 0.03, st_x1 - 0.03, st_y0 + 0.03, st_y1 - 0.03, 0.22, 0.244, 1)
    # Ceramic mug & stacked notebook on side table
    add_hollow_vessel(bm_sb, 0.48, 2.48, st_top, st_top + 0.085, 0.034, 0.038, wall_t=0.008, floor_t=0.010, segs=12, mat_idx=5)
    add_rotated_box(bm_sb, (0.36, 2.55, st_top + 0.014), (0.16, 0.21, 0.024), (0.0, 0.0, math.radians(14.0)), mat_idx=6)

    # Woven coastal Banig / area rug in front of sala bench (Z: 0.10..0.112 — safely below Z=0.15 raycast!)
    add_box(bm_sb, 0.88, 1.84, 1.14, 2.22, SLAB_Z, SLAB_Z + 0.012, 2)
    add_box(bm_sb, 0.92, 1.80, 1.18, 2.18, SLAB_Z + 0.008, SLAB_Z + 0.014, 7)  # banig weave

    finalize_mesh_object(
        "Furniture_Sala_Bench", bm_sb, col, mats,
        [
            "Mat_Wood_Framing", "Mat_Int_Plywood_Raw", "Mat_Bed_Mattress",
            "Mat_Bed_Blanket_Parents", "Mat_Bed_Blanket_Boys", "Mat_Ceramic_Enamel", "Mat_Terracotta_Accent",
            "Mat_Banig_Weave",
        ],
    )

    # -----------------------------------------------------------------------
    # 7. Furniture_TV_Console — Divider-Wall Wooden Cabinet, Flat/Retro TV, Radio Box & Tabletop Plant
    # -----------------------------------------------------------------------
    bm_tv = bmesh.new()
    # Slots: 0=Wood_Framing, 1=Int_Plywood_Raw, 2=Metal_Hardware, 3=Screen_Dark, 4=Bed_Mattress, 5=Terracotta_Accent, 6=Foliage_Coastal, 7=Stainless_Pot
    cx0, cx1, cy0, cy1 = 3.12, 3.53, 2.34, 3.36
    cab_top = SLAB_Z + 0.62  # 0.72m
    # Plinth base + cabinet carcass
    add_box(bm_tv, cx0 + 0.02, cx1 - 0.01, cy0 + 0.02, cy1 - 0.02, SLAB_Z, SLAB_Z + 0.06, 0)
    add_box(bm_tv, cx0 + 0.01, cx1, cy0, cy1, SLAB_Z + 0.06, cab_top - 0.03, 1)
    add_box(bm_tv, cx0 - 0.01, cx1, cy0 - 0.015, cy1 + 0.015, cab_top - 0.03, cab_top, 0)
    # Recessed door panels & center cubby trim on -X face
    for dy0, dy1 in ((cy0 + 0.03, cy0 + 0.34), (cy1 - 0.34, cy1 - 0.03)):
        add_box(bm_tv, cx0 - 0.008, cx0 + 0.012, dy0, dy1, SLAB_Z + 0.10, cab_top - 0.06, 0)
        hy = dy1 - 0.05 if dy0 < 2.8 else dy0 + 0.05
        add_box(bm_tv, cx0 - 0.026, cx0 - 0.008, hy - 0.010, hy + 0.010, SLAB_Z + 0.32, SLAB_Z + 0.42, 2)
    # Center open shelf look (dark inset + woven basket + set-top box)
    add_box(bm_tv, cx0 - 0.002, cx0 + 0.014, cy0 + 0.36, cy1 - 0.36, SLAB_Z + 0.10, cab_top - 0.06, 3)
    add_box(bm_tv, cx0 - 0.006, cx0 + 0.016, cy0 + 0.36, cy1 - 0.36, SLAB_Z + 0.33, SLAB_Z + 0.36, 1)
    add_box(bm_tv, cx0 - 0.012, cx0 + 0.010, cy0 + 0.40, cy1 - 0.40, SLAB_Z + 0.12, SLAB_Z + 0.29, 4)  # woven storage basket
    add_box(bm_tv, cx0 - 0.014, cx0 + 0.010, cy0 + 0.42, cy1 - 0.42, SLAB_Z + 0.37, SLAB_Z + 0.43, 3)  # media receiver box

    # Television set resting atop console (facing -X toward sala & dining; clean dark satin charcoal casing)
    tv_y = 2.88
    add_box(bm_tv, 3.22, 3.44, tv_y - 0.18, tv_y + 0.18, cab_top, cab_top + 0.028, 3)  # base foot
    add_box(bm_tv, 3.30, 3.38, tv_y - 0.055, tv_y + 0.055, cab_top + 0.028, cab_top + 0.115, 3)  # neck
    # Main TV casing (charcoal) + stepped screen bezel & brushed bottom speaker strip
    add_box(bm_tv, 3.285, 3.41, tv_y - 0.36, tv_y + 0.36, cab_top + 0.10, cab_top + 0.56, 3)
    add_box(bm_tv, 3.274, 3.288, tv_y - 0.355, tv_y + 0.355, cab_top + 0.105, cab_top + 0.125, 7)  # subtle brushed trim strip
    # Screen glass 5 mm proud of the casing; each feed quad 6 mm proud of the glass and 2 mm inside its edges.
    add_box(bm_tv, 3.280, 3.292, tv_y - 0.335, tv_y + 0.335, cab_top + 0.132, cab_top + 0.538, 3)
    for name, feed in (("TV_News", "tv_news"), ("TV_Weather", "tv_weather")):
        bm_broadcast = bmesh.new()
        add_decal_box(bm_broadcast, 3.274, 3.279, tv_y - 0.333, tv_y + 0.333,
                      cab_top + 0.134, cab_top + 0.536, "xmin", 0, 1, DECAL_ATLAS[feed])
        finalize_mesh_object(name, bm_broadcast, col, mats, ["Mat_Screen_Dark", "Mat_Home_Decals"])
    # Classic coastal indoor rabbit-ear antenna atop TV (clean stainless rods)
    add_cylinder(bm_tv, 3.35, tv_y, cab_top + 0.56, cab_top + 0.585, 0.032, 0.026, segs=10, mat_idx=3)
    add_beam(bm_tv, Vector((3.35, tv_y, cab_top + 0.58)), Vector((3.34, tv_y - 0.18, cab_top + 0.78)), 0.008, 0.008, 7)
    add_beam(bm_tv, Vector((3.35, tv_y, cab_top + 0.58)), Vector((3.34, tv_y + 0.16, cab_top + 0.76)), 0.008, 0.008, 7)

    # Small potted coastal tabletop plant at south end of TV cabinet
    add_potted_plant(bm_tv, 3.32, 2.43, cab_top, 0.048, 0.064, 0.095, 0.14, pot_mat=5, soil_mat=0, leaf_mat=6, n_leaves=7, seed=7)

    finalize_mesh_object(
        "Furniture_TV_Console", bm_tv, col, mats,
        [
            "Mat_Wood_Framing", "Mat_Int_Plywood_Raw", "Mat_Metal_Hardware",
            "Mat_Screen_Dark", "Mat_Bed_Mattress", "Mat_Terracotta_Accent", "Mat_Foliage_Coastal", "Mat_Stainless_Pot",
            "Mat_Home_Decals",
        ],
    )

    # -----------------------------------------------------------------------
    # 8. Furniture_Entry_Console_Altar — Front-Right Alcove Sideboard, Home Altar, Candles & Radio
    # -----------------------------------------------------------------------
    bm_ea = bmesh.new()
    # Slots: 0=Wood_Framing, 1=Int_Plywood_Raw, 2=Bed_Pillow, 3=Terracotta_Accent, 4=Metal_Hardware, 5=Screen_Dark, 6=Bed_Blanket_Parents
    ax0, ax1, ay0, ay1 = 2.74, 3.48, 0.19, 0.55
    a_top = SLAB_Z + 0.72  # 0.82m
    for lx in (ax0 + 0.025, ax1 - 0.025):
        for ly in (ay0 + 0.025, ay1 - 0.025):
            add_box(bm_ea, lx - 0.022, lx + 0.022, ly - 0.022, ly + 0.022, SLAB_Z, a_top - 0.028, 0)
    add_box(bm_ea, ax0, ax1, ay0, ay1, a_top - 0.028, a_top, 0)
    # Upper drawer box + 2 drawer fronts with pulls
    add_box(bm_ea, ax0 + 0.02, ax1 - 0.02, ay0 + 0.02, ay1 - 0.02, a_top - 0.22, a_top - 0.028, 1)
    for dx0, dx1 in ((ax0 + 0.035, 3.09), (3.13, ax1 - 0.035)):
        add_box(bm_ea, dx0, dx1, ay1 - 0.022, ay1 - 0.004, a_top - 0.20, a_top - 0.05, 0)
        mx = 0.5 * (dx0 + dx1)
        add_box(bm_ea, mx - 0.038, mx + 0.038, ay1 - 0.004, ay1 + 0.014, a_top - 0.135, a_top - 0.115, 4)
    # Lower slatted shelf with folded seafoam cloth/blanket & woven tray
    add_box(bm_ea, ax0 + 0.03, ax1 - 0.03, ay0 + 0.03, ay1 - 0.03, 0.26, 0.285, 1)
    add_rounded_cushion(bm_ea, ax0 + 0.08, ax0 + 0.36, ay0 + 0.06, ay1 - 0.06, 0.285, 0.39, mat_idx=6, bevel=0.020, dome=0.006)
    add_box(bm_ea, ax1 - 0.30, ax1 - 0.06, ay0 + 0.07, ay1 - 0.07, 0.285, 0.42, 3)

    # Small humble Filipino coastal home altar centerpiece (wooden crucifix + 2 cream candles + portable radio)
    add_box(bm_ea, 2.96, 3.26, ay0 + 0.04, ay1 - 0.04, a_top, a_top + 0.008, 2)  # altar cloth runner
    # Wooden cross on stepped pedestal
    add_box(bm_ea, 3.06, 3.16, 0.26, 0.35, a_top + 0.008, a_top + 0.038, 0)
    add_box(bm_ea, 3.095, 3.125, 0.292, 0.320, a_top + 0.038, a_top + 0.34, 0)
    add_box(bm_ea, 3.025, 3.195, 0.292, 0.320, a_top + 0.225, a_top + 0.255, 0)
    # Two cream candles in terracotta holders
    for cx in (2.97, 3.25):
        add_cylinder(bm_ea, cx, 0.35, a_top + 0.008, a_top + 0.032, 0.028, 0.032, segs=12, mat_idx=3)
        add_cylinder(bm_ea, cx, 0.35, a_top + 0.032, a_top + 0.135, 0.017, 0.016, segs=12, mat_idx=2)
    # Vintage portable transistor radio at right end of sideboard
    add_decal_box(bm_ea, 3.31, 3.45, 0.28, 0.46, a_top, a_top + 0.135, "ymax", 5, 7, DECAL_ATLAS["radio_front"])
    # Sacred Heart print hung on the front-wall stud face above the altar cross
    add_framed_picture(bm_ea, "Y+", WALL_T + 0.036, 3.10, 1.52, 0.30, 0.36, 0, 7, DECAL_ATLAS["last_supper_altar"])
    add_beam(bm_ea, Vector((3.38, 0.32, a_top + 0.135)), Vector((3.45, 0.26, a_top + 0.34)), 0.007, 0.007, 4)
    # Standing family snapshot left of the altar, leaning back 12 degrees with a strut behind it
    tilt = (math.radians(12.0), 0.0, 0.0)  # top leans back toward the wall (-Y)
    frame_c = Vector((2.85, 0.33, a_top + 0.062))
    lean = Euler(tilt, "XYZ").to_matrix()
    add_rotated_box(bm_ea, tuple(frame_c), (0.172, 0.014, 0.124), tilt, mat_idx=0)
    add_rotated_decal_box(bm_ea, tuple(frame_c + lean @ Vector((0.0, 0.009, 0.0))), (0.148, 0.006, 0.100), tilt,
                          "ymax", 0, 7, DECAL_ATLAS["family_portrait"])
    add_beam(bm_ea, frame_c + lean @ Vector((0.0, -0.007, 0.03)), Vector((2.85, 0.27, a_top + 0.001)), 0.012, 0.006, 0)

    finalize_mesh_object(
        "Furniture_Entry_Console_Altar", bm_ea, col, mats,
        [
            "Mat_Wood_Framing", "Mat_Int_Plywood_Raw", "Mat_Bed_Pillow",
            "Mat_Terracotta_Accent", "Mat_Metal_Hardware", "Mat_Screen_Dark", "Mat_Bed_Blanket_Parents",
            "Mat_Home_Decals",
        ],
    )

    # -----------------------------------------------------------------------
    # 9. Props_Entry_Fisherman_Corner — Shoe Rack + Slippers, Fishing Rods, Tackle Basket & Electric Fan
    # -----------------------------------------------------------------------
    bm_ef = bmesh.new()
    # Slots: 0=Wood_Framing, 1=Int_Plywood_Raw, 2=Bed_Mattress, 3=Plastic_Coastal_Blue, 4=Terracotta_Accent, 5=Metal_Hardware, 6=Stainless_Pot
    # Wooden entry shoe rack / bench along front-left wall (X: 0.66..1.34, Y: 0.19..0.52, Z: 0.10..0.52)
    rx0, rx1, ry0, ry1 = 0.66, 1.34, 0.19, 0.52
    for lx in (rx0 + 0.025, rx1 - 0.025):
        for ly in (ry0 + 0.025, ry1 - 0.025):
            add_box(bm_ef, lx - 0.020, lx + 0.020, ly - 0.020, ly + 0.020, SLAB_Z, 0.50, 0)
    add_box(bm_ef, rx0, rx1, ry0, ry1, 0.495, 0.52, 1)
    add_box(bm_ef, rx0 + 0.02, rx1 - 0.02, ry0 + 0.02, ry1 - 0.02, 0.22, 0.242, 1)

    # 2 pairs of coastal rubber slippers (tsinelas) on lower shoe shelf (Z = 0.242)
    for sx, sm, yaw in ((0.80, 3, 6.0), (0.91, 3, -4.0), (1.10, 4, 8.0), (1.21, 4, -5.0)):
        add_rotated_box(bm_ef, (sx, 0.36, 0.254), (0.085, 0.22, 0.020), (0.0, 0.0, math.radians(yaw)), mat_idx=sm)
        add_rotated_box(bm_ef, (sx, 0.39, 0.270), (0.070, 0.045, 0.016), (0.0, 0.0, math.radians(yaw)), mat_idx=5)

    # Woven fishing tackle basket + coiled coastal rope resting atop entry bench (Z = 0.52)
    add_hollow_vessel(bm_ef, 0.88, 0.35, 0.52, 0.69, 0.115, 0.140, wall_t=0.016, floor_t=0.016, segs=14, mat_idx=2)
    add_hollow_vessel(bm_ef, 1.18, 0.35, 0.52, 0.59, 0.095, 0.095, wall_t=0.028, floor_t=0.016, segs=14, mat_idx=2)

    # Two coastal bamboo fishing rods leaning neatly in front-left corner (X: 0.21..0.34, Y: 0.20..0.34)
    add_beam(bm_ef, Vector((0.32, 0.26, SLAB_Z)), Vector((0.20, 0.21, 1.86)), 0.020, 0.020, 0)
    add_cylinder(bm_ef, 0.28, 0.24, 0.41, 0.49, 0.026, 0.026, segs=10, mat_idx=5, axis="X")  # reel
    add_beam(bm_ef, Vector((0.26, 0.34, SLAB_Z)), Vector((0.20, 0.22, 1.72)), 0.018, 0.018, 1)
    add_cylinder(bm_ef, 0.24, 0.30, 0.37, 0.45, 0.024, 0.024, segs=10, mat_idx=5, axis="Y")  # reel

    # Standing Pedestal Electric Fan beside the sala bench (cx=0.42, cy=0.68, Z: 0.10..1.26, angled toward sala/dining)
    fx, fy = 0.42, 0.68
    add_cylinder(bm_ef, fx, fy, SLAB_Z, SLAB_Z + 0.042, 0.175, 0.145, segs=18, mat_idx=5)  # weighted base
    add_cylinder(bm_ef, fx, fy, SLAB_Z + 0.042, SLAB_Z + 0.88, 0.018, 0.016, segs=12, mat_idx=6)  # vertical pole
    add_box(bm_ef, fx - 0.025, fx + 0.025, fy - 0.025, fy + 0.025, SLAB_Z + 0.46, SLAB_Z + 0.56, 3)  # speed buttons collar
    # Motor housing + tilted fan cage aimed toward living/dining room
    fan_z = SLAB_Z + 0.96
    fan_yaw = math.radians(38.0)
    add_cylinder(bm_ef, fx - 0.03, fy - 0.02, fan_z - 0.055, fan_z + 0.055, 0.052, 0.046, segs=14, mat_idx=3, rot_euler=(0.0, math.radians(90.0), fan_yaw))
    # Outer protective grille ring & hub
    fan_c = Vector((fx + 0.045, fy + 0.035, fan_z))
    fan_rot = Euler((0.0, math.radians(90.0), fan_yaw), "XYZ").to_matrix()
    for i in range(12):
        a0 = i * math.tau / 12
        a1 = (i + 1) * math.tau / 12
        p0 = fan_c + fan_rot @ Vector((math.cos(a0) * 0.185, math.sin(a0) * 0.185, 0.0))
        p1 = fan_c + fan_rot @ Vector((math.cos(a1) * 0.185, math.sin(a1) * 0.185, 0.0))
        add_beam(bm_ef, p0, p1, 0.011, 0.034, 6)
        # Radial grille spokes
        if i % 2 == 0:
            pc = fan_c + fan_rot @ Vector((0.0, 0.0, 0.018))
            add_beam(bm_ef, pc, p0 + fan_rot @ Vector((0.0, 0.0, 0.014)), 0.007, 0.007, 6)
    # 3 coastal-blue fan blades + center spinner
    add_cylinder(bm_ef, fan_c.x, fan_c.y, fan_z - 0.026, fan_z + 0.026, 0.038, 0.038, segs=12, mat_idx=3, rot_euler=(0.0, math.radians(90.0), fan_yaw))
    for bi in range(3):
        ba = bi * math.tau / 3 + 0.4
        bp = fan_c + fan_rot @ Vector((math.cos(ba) * 0.115, math.sin(ba) * 0.115, 0.0))
        add_beam(bm_ef, fan_c, bp, 0.072, 0.010, 3)

    finalize_mesh_object(
        "Props_Entry_Fisherman_Corner", bm_ef, col, mats,
        [
            "Mat_Wood_Framing", "Mat_Int_Plywood_Raw", "Mat_Bed_Mattress",
            "Mat_Plastic_Coastal_Blue", "Mat_Terracotta_Accent", "Mat_Metal_Hardware", "Mat_Stainless_Pot",
        ],
    )

    # -----------------------------------------------------------------------
    # 10. Props_MainRoom_Walls_Ceiling — Hanging Bulb, Family Photos, Wall Calendar, Clock & Hat Peg Rail
    # -----------------------------------------------------------------------
    bm_mw = bmesh.new()
    # Slots: 0=Wood_Framing, 1=Bed_Pillow, 2=Plastic_Coastal_Blue, 3=Terracotta_Accent, 4=Bed_Blanket_Parents, 5=Metal_Hardware, 6=Ceramic_Enamel, 7=Bed_Mattress
    # Hanging ceiling light bulb suspended from center king-post truss tie beam (X=1.90, Y=2.45, Z=2.14..2.48)
    add_cylinder(bm_mw, 1.90, 2.45, 2.26, 2.48, 0.009, 0.009, segs=8, mat_idx=5)  # cord
    add_cylinder(bm_mw, 1.90, 2.45, 2.21, 2.27, 0.028, 0.022, segs=12, mat_idx=5)  # socket collar
    add_ellipsoid(bm_mw, 1.90, 2.45, 2.175, 0.044, 0.044, 0.052, seg_u=14, seg_v=8, mat_idx=6)  # warm globe bulb

    # Two framed family portraits on divider wall above TV (clear of stud at Y=2.75!)
    add_framed_picture(bm_mw, "X-", 3.558, 2.48, 1.66, 0.42, 0.30, 0, 8, DECAL_ATLAS["family_portrait"])
    add_framed_picture(bm_mw, "X-", 3.558, 2.94, 1.66, 0.32, 0.25, 0, 9, PRINT_ATLAS["diploma_cert"])

    # Classic Filipino wall calendar on divider wall cleanly between diploma and the Y=3.35 stud
    add_decal_box(bm_mw, 3.538, 3.556, 3.13, 3.31, 1.50, 1.80, "xmin", 1, 9, PRINT_ATLAS["calendar_nov"])

    # Left wall coastal framed picture & round wall clock between Left Window & Kitchen (Y: 3.05..3.76)
    add_framed_picture(bm_mw, "X+", WALL_T, 3.22, 1.66, 0.40, 0.30, 0, 8, DECAL_ATLAS["coastal_seascape"])
    # Tide & lunar poster on the kitchen back wall between the studs at X=2.48 and X=3.05, above the water stand
    add_framed_picture(bm_mw, "Y-", HOUSE_D - WALL_T - 0.036, 2.765, 1.79, 0.40, 0.40, 0, 9, PRINT_ATLAS["tide_chart_poster"])
    # Hand-painted "Maligayang Pagdating" plaque over the front door, clear of door trim (Z<=2.24) and truss tie beam (Z>=2.465)
    add_framed_picture(bm_mw, "Y+", WALL_T, 2.00, 2.352, 0.21, 0.21, 0, 8, DECAL_ATLAS["welcome_plaque"], frame_w=0.018, frame_d=0.018)
    # Round wooden wall clock at Y=3.68, Z=1.74
    add_horizontal_cylinder(bm_mw, 0.205, 3.68, 1.74, 0.032, 0.135, 0.135, axis="X", segs=18, mat_idx=0)
    add_decal_disc(bm_mw, 0.218, 3.68, 1.74, 0.012, 0.112, "X", +1, 6, 8, DECAL_ATLAS["wall_clock"], segs=18)

    # Front-left entry peg rail + hanging woven coastal buri hat (X: 0.72..1.28, Y: 0.186..0.24, Z: 1.46)
    add_box(bm_mw, 0.72, 1.28, 0.186, 0.212, 1.44, 1.51, 0)
    for px in (0.80, 0.96, 1.12, 1.22):
        add_horizontal_cylinder(bm_mw, px, 0.226, 1.475, 0.030, 0.011, 0.010, axis="Y", segs=8, mat_idx=0)
    # Hanging woven hat on peg X=0.96
    add_horizontal_cylinder(bm_mw, 0.96, 0.252, 1.475, 0.020, 0.165, 0.165, axis="Y", segs=16, mat_idx=7)
    add_ellipsoid(bm_mw, 0.96, 0.285, 1.475, 0.095, 0.052, 0.095, seg_u=12, seg_v=6, mat_idx=7)

    finalize_mesh_object(
        "Props_MainRoom_Walls_Ceiling", bm_mw, col, mats,
        [
            "Mat_Wood_Framing", "Mat_Bed_Pillow", "Mat_Plastic_Coastal_Blue", "Mat_Terracotta_Accent",
            "Mat_Bed_Blanket_Parents", "Mat_Metal_Hardware", "Mat_Ceramic_Enamel", "Mat_Bed_Mattress",
            "Mat_Home_Decals", "Mat_Wall_Prints",
        ],
    )

    # -----------------------------------------------------------------------
    # 11. Furniture_Bedroom_Details — Nightstand, Lamp, Wall Shelf, Doorway Curtain, Aisle Rug & Storage Chest
    #     (Strictly preserves central walk-in raycast X: 3.15..5.05, Y: 1.15..2.05, Z: 0.15..2.10!)
    # -----------------------------------------------------------------------
    bm_bd = bmesh.new()
    # Slots: 0=Wood_Framing, 1=Int_Plywood_Raw, 2=Bed_Mattress, 3=Bed_Blanket_Parents, 4=Bed_Blanket_Boys, 5=Bed_Pillow, 6=Ceramic_Enamel, 7=Metal_Hardware, 8=Terracotta_Accent
    # Wooden bedside nightstand (Mesita) centered between the two beds against right wall (X: 5.36..5.81, Y: 1.32..1.88)
    nx0, nx1, ny0, ny1, n_top = 5.36, 5.81, 1.32, 1.88, SLAB_Z + 0.54  # 0.64m
    for lx in (nx0 + 0.025, nx1 - 0.025):
        for ly in (ny0 + 0.025, ny1 - 0.025):
            add_box(bm_bd, lx - 0.022, lx + 0.022, ly - 0.022, ly + 0.022, SLAB_Z, n_top - 0.026, 0)
    add_box(bm_bd, nx0, nx1, ny0, ny1, n_top - 0.026, n_top, 0)
    add_box(bm_bd, nx0 + 0.02, nx1 - 0.02, ny0 + 0.02, ny1 - 0.02, n_top - 0.21, n_top - 0.026, 1)
    # Drawer face & pull facing -X
    add_box(bm_bd, nx0 - 0.008, nx0 + 0.020, ny0 + 0.04, ny1 - 0.04, n_top - 0.19, n_top - 0.045, 0)
    add_box(bm_bd, nx0 - 0.024, nx0 - 0.008, 1.56, 1.64, n_top - 0.128, n_top - 0.106, 7)
    # Lower open shelf with folded slate-blue towel & stacked books
    add_box(bm_bd, nx0 + 0.025, nx1 - 0.025, ny0 + 0.025, ny1 - 0.025, 0.22, 0.244, 1)
    add_rounded_cushion(bm_bd, nx0 + 0.06, nx1 - 0.06, ny0 + 0.05, ny0 + 0.29, 0.244, 0.34, mat_idx=4, bevel=0.018, dome=0.006)
    add_box(bm_bd, nx0 + 0.08, nx1 - 0.08, ny1 - 0.23, ny1 - 0.06, 0.244, 0.278, 8)
    add_box(bm_bd, nx0 + 0.09, nx1 - 0.09, ny1 - 0.22, ny1 - 0.07, 0.278, 0.308, 5)

    # Bedside table lamp / coastal lantern + alarm clock + small framed photo atop nightstand
    add_cylinder(bm_bd, 5.62, 1.72, n_top, n_top + 0.045, 0.068, 0.056, segs=14, mat_idx=8)  # ceramic/terracotta lamp base
    add_cylinder(bm_bd, 5.62, 1.72, n_top + 0.045, n_top + 0.17, 0.018, 0.016, segs=10, mat_idx=7)  # stem
    add_hollow_vessel(bm_bd, 5.62, 1.72, n_top + 0.15, n_top + 0.32, 0.105, 0.072, wall_t=0.012, floor_t=0.012, segs=16, mat_idx=5)  # shade
    add_ellipsoid(bm_bd, 5.62, 1.72, n_top + 0.20, 0.026, 0.026, 0.032, seg_u=10, seg_v=6, mat_idx=6)
    # Alarm clock
    add_horizontal_cylinder(bm_bd, 5.50, 1.46, n_top + 0.050, 0.042, 0.046, 0.046, axis="X", segs=14, mat_idx=7)
    add_horizontal_cylinder(bm_bd, 5.477, 1.46, n_top + 0.050, 0.010, 0.036, 0.036, axis="X", segs=14, mat_idx=6)
    # Small angled tabletop photo frame
    add_rotated_box(bm_bd, (5.68, 1.48, n_top + 0.085), (0.022, 0.14, 0.17), (0.0, math.radians(-12.0), math.radians(-14.0)), mat_idx=0)
    add_rotated_box(bm_bd, (5.668, 1.48, n_top + 0.085), (0.010, 0.10, 0.13), (0.0, math.radians(-12.0), math.radians(-14.0)), mat_idx=5)

    # Wooden Bedroom wall shelf above nightstand (X: 5.54..5.812, Y: 1.20..2.00, Z = 1.42m)
    add_box(bm_bd, 5.54, 5.812, 1.20, 2.00, 1.42, 1.448, 1)
    for by in (1.32, 1.88):
        add_box(bm_bd, 5.62, 5.812, by - 0.018, by + 0.018, 1.31, 1.42, 0)
    # Woven storage basket + folded laundry stack + small keepsake jar on bedroom wall shelf
    add_hollow_vessel(bm_bd, 5.68, 1.38, 1.448, 1.61, 0.095, 0.112, wall_t=0.014, floor_t=0.014, segs=14, mat_idx=2)
    add_rounded_cushion(bm_bd, 5.58, 5.79, 1.56, 1.80, 1.448, 1.525, mat_idx=3, bevel=0.016, dome=0.005)
    add_rounded_cushion(bm_bd, 5.59, 5.78, 1.58, 1.78, 1.522, 1.592, mat_idx=5, bevel=0.016, dome=0.005)
    add_cylinder(bm_bd, 5.68, 1.91, 1.448, 1.565, 0.036, 0.034, segs=12, mat_idx=8)

    # Bedroom doorway curtain rod (Z = 2.255 > DOOR_Z1=2.20) & gathered curtains strictly OUTSIDE Y: 1.11..2.11!
    add_horizontal_cylinder(bm_bd, 3.685, 1.61, 2.255, 1.50, 0.015, 0.015, axis="Y", segs=12, mat_idx=0)
    for by in (0.90, 2.32):
        add_box(bm_bd, 3.64, 3.71, by - 0.016, by + 0.016, 2.235, 2.275, 0)
    # Gathered pleated seafoam curtain panels flanking the open doorway (Y: 0.88..1.06 and Y: 2.16..2.34, X: 3.66..3.74)
    for y_start in (0.88, 2.16):
        for fi in range(3):
            fy0 = y_start + fi * 0.056
            fx_wave = 3.672 + (fi % 2) * 0.022
            add_box(bm_bd, fx_wave, fx_wave + 0.034, fy0, fy0 + 0.050, 0.28, 2.24, 3)

    # Woven Banig aisle floor rug between the beds (Z = 0.10..0.112 — safely below Z=0.15 walk-in raycast!)
    add_box(bm_bd, 4.02, 5.14, 1.24, 1.96, SLAB_Z, SLAB_Z + 0.012, 2)
    add_box(bm_bd, 4.06, 5.10, 1.28, 1.92, SLAB_Z + 0.008, SLAB_Z + 0.014, 10)  # banig weave

    # Under-bed wooden storage chest neatly tucked beneath Bed_Parents (rail_z0 = 0.285m)
    add_box(bm_bd, 4.18, 4.82, 2.40, 2.98, SLAB_Z, 0.265, 1)
    add_box(bm_bd, 4.16, 4.84, 2.38, 3.00, 0.245, 0.268, 0)

    # Bedroom wall clothes hook rail + hanging towels on left divider wall beside Bed_Parents (X: 3.655..3.72, Y: 2.42..3.14)
    add_box(bm_bd, 3.655, 3.682, 2.42, 3.14, 1.78, 1.85, 0)
    for hy, h_mat in ((2.56, 4), (2.82, 5), (3.04, 3)):
        add_horizontal_cylinder(bm_bd, 3.692, hy, 1.815, 0.032, 0.011, 0.010, axis="X", segs=8, mat_idx=7)
        add_box(bm_bd, 3.672, 3.715, hy - 0.075, hy + 0.075, 1.36, 1.81, h_mat)

    # Framed wall picture on solid CR/Bedroom partition wall above Bed_Parents (bay left of center stud X=4.745)
    add_framed_picture(bm_bd, "Y-", 3.308, 4.24, 1.66, 0.44, 0.32, 0, 9, DECAL_ATLAS["kids_sea_drawing"])

    # Small hanging bedroom ceiling bulb suspended from rafter X=5.05, Y=1.61 (Z >= 2.22 > 2.10 raycast!)
    add_cylinder(bm_bd, 5.05, 1.61, 2.30, roof_z(1.61) + 0.02, 0.009, 0.009, segs=8, mat_idx=7)
    add_cylinder(bm_bd, 5.05, 1.61, 2.25, 2.31, 0.026, 0.020, segs=12, mat_idx=7)
    add_ellipsoid(bm_bd, 5.05, 1.61, 2.22, 0.040, 0.040, 0.046, seg_u=12, seg_v=6, mat_idx=6)

    finalize_mesh_object(
        "Furniture_Bedroom_Details", bm_bd, col, mats,
        [
            "Mat_Wood_Framing", "Mat_Int_Plywood_Raw", "Mat_Bed_Mattress", "Mat_Bed_Blanket_Parents",
            "Mat_Bed_Blanket_Boys", "Mat_Bed_Pillow", "Mat_Ceramic_Enamel", "Mat_Metal_Hardware", "Mat_Terracotta_Accent",
            "Mat_Home_Decals", "Mat_Banig_Weave",
        ],
    )

    # -----------------------------------------------------------------------
    # 12. Furniture_CR_Fixtures — Ceramic Toilet, Coastal Blue Water Drum + Tabo, Faucet, Shelf, Towel & Basin
    #     (Strictly preserves CR doorway X: 3.25..3.95, Y: 3.64..4.64 and Door_CR swing X: 3.64..4.42, Y: 4.02..4.64!)
    # -----------------------------------------------------------------------
    bm_cr = bmesh.new()
    # Slots: 0=Ceramic_Enamel, 1=Plastic_Coastal_Blue, 2=Terracotta_Accent, 3=Screen_Dark, 4=Stainless_Pot, 5=Metal_Hardware, 6=Wood_Framing, 7=Bed_Blanket_Boys, 8=Foliage_Coastal
    # Ceramic Toilet (Inidoro) against back wall: X: 4.78..5.26, Y: 4.18..4.81, facing -Y
    tcx = 5.02
    # Rear ceramic cistern tank + beveled lid + chrome flush handle
    add_box(bm_cr, tcx - 0.19, tcx + 0.19, 4.62, 4.81, SLAB_Z + 0.42, SLAB_Z + 0.80, 0)
    add_rounded_cushion(bm_cr, tcx - 0.205, tcx + 0.205, 4.605, 4.82, SLAB_Z + 0.79, SLAB_Z + 0.84, mat_idx=0, bevel=0.018, dome=0.006)
    add_box(bm_cr, tcx - 0.10, tcx + 0.10, 4.64, 4.79, SLAB_Z, SLAB_Z + 0.43, 0)  # rear shroud column
    add_box(bm_cr, tcx + 0.19, tcx + 0.245, 4.67, 4.70, SLAB_Z + 0.72, SLAB_Z + 0.742, 4)  # flush lever
    # Pedestal foot, sculpted oval ceramic bowl, seat rim & closed lid
    add_cylinder(bm_cr, tcx, 4.44, SLAB_Z, SLAB_Z + 0.22, 0.145, 0.115, segs=16, mat_idx=0)
    add_ellipsoid(bm_cr, tcx, 4.42, SLAB_Z + 0.30, 0.195, 0.245, 0.140, seg_u=16, seg_v=8, mat_idx=0)
    add_cylinder(bm_cr, tcx, 4.42, SLAB_Z + 0.36, SLAB_Z + 0.42, 0.185, 0.195, segs=16, mat_idx=0)
    add_ellipsoid(bm_cr, tcx, 4.42, SLAB_Z + 0.43, 0.185, 0.228, 0.028, seg_u=16, seg_v=6, mat_idx=0)

    # Classic Filipino Coastal Blue Water Drum (Drum / Balde) + Floating/Perched Tabo Dipper in front-right CR corner
    dx, dy = 5.50, 3.72
    add_hollow_vessel(bm_cr, dx, dy, SLAB_Z, SLAB_Z + 0.66, 0.225, 0.240, wall_t=0.022, floor_t=0.024, segs=18, mat_idx=1)
    # Molded structural barrel ribs (open-center ring bands so interior water stays visible)
    for rz in (SLAB_Z + 0.20, SLAB_Z + 0.44, SLAB_Z + 0.635):
        # Inner face buried 6 mm inside the drum wall; outer face stands 12+ mm proud of it.
        wall_r = 0.225 + 0.015 * (rz - SLAB_Z) / 0.66
        add_ring_band(bm_cr, dx, dy, rz, rz + 0.022, wall_r - 0.006, 0.252, segs=18, mat_idx=1)
    # Dark shaded water surface inside drum
    add_cylinder(bm_cr, dx, dy, SLAB_Z + 0.04, SLAB_Z + 0.56, 0.186, 0.196, segs=16, mat_idx=3)
    # Terracotta plastic Tabo (water dipper) with handle resting on rim of drum
    add_hollow_vessel(bm_cr, dx - 0.10, dy + 0.10, SLAB_Z + 0.64, SLAB_Z + 0.76, 0.062, 0.072, wall_t=0.010, floor_t=0.010, segs=14, mat_idx=2)
    add_rotated_box(bm_cr, (dx - 0.21, dy + 0.17, SLAB_Z + 0.745), (0.135, 0.026, 0.018), (0.0, 0.0, math.radians(-30.0)), mat_idx=2)

    # CR Wall Faucet & Vertical Shower Pipe on right wall above water drum (X: 5.66..5.84, Y: 3.72)
    add_box(bm_cr, 5.81, 5.848, 3.69, 3.75, 0.94, 1.00, 5)
    add_box(bm_cr, 5.66, 5.81, 3.708, 3.732, 0.96, 0.984, 4)
    add_box(bm_cr, 5.66, 5.684, 3.708, 3.732, 0.92, 0.96, 4)  # downward spout into drum
    # Vertical shower riser pipe + angled showerhead
    add_cylinder(bm_cr, 5.79, 3.72, 0.98, 1.88, 0.012, 0.012, segs=10, mat_idx=4)
    add_beam(bm_cr, Vector((5.79, 3.72, 1.88)), Vector((5.62, 3.72, 1.83)), 0.020, 0.020, 4)
    add_cylinder(bm_cr, 5.60, 3.72, 1.77, 1.83, 0.044, 0.022, segs=12, mat_idx=4)

    # Bath stool (Bangkito) + coastal laundry basin (Planggana) in back-right CR corner (X: 5.42..5.80, Y: 4.34..4.76)
    add_box(bm_cr, 5.45, 5.75, 4.40, 4.70, SLAB_Z + 0.20, SLAB_Z + 0.23, 6)
    for lx in (5.48, 5.72):
        for ly in (4.43, 4.67):
            add_box(bm_cr, lx - 0.018, lx + 0.018, ly - 0.018, ly + 0.018, SLAB_Z, SLAB_Z + 0.20, 6)
    add_hollow_vessel(bm_cr, 5.60, 4.55, SLAB_Z + 0.23, SLAB_Z + 0.37, 0.145, 0.185, wall_t=0.014, floor_t=0.014, segs=16, mat_idx=1)

    # CR Wooden Toiletry Shelf + Soap/Shampoo + Towel Rail on solid CR/Bedroom partition wall (X: 4.18..4.98, Y: 3.405..3.60)
    add_box(bm_cr, 4.18, 4.98, 3.405, 3.59, 1.18, 1.208, 6)
    for bx in (4.28, 4.88):
        add_box(bm_cr, bx - 0.016, bx + 0.016, 3.405, 3.55, 1.09, 1.18, 6)
    # Soap bar in dish + 3 toiletries bottles
    add_box(bm_cr, 4.26, 4.38, 3.44, 3.54, 1.208, 1.224, 0)
    add_rounded_cushion(bm_cr, 4.28, 4.36, 3.46, 3.52, 1.222, 1.248, mat_idx=2, bevel=0.008, dome=0.003)
    for bx, bm_i, bh in ((4.50, 1, 0.155), (4.64, 8, 0.175), (4.78, 0, 0.135)):
        add_cylinder(bm_cr, bx, 3.49, 1.208, 1.208 + bh, 0.028, 0.026, segs=12, mat_idx=bm_i)
        add_cylinder(bm_cr, bx, 3.49, 1.208 + bh, 1.208 + bh + 0.024, 0.014, 0.014, segs=10, mat_idx=5)
    # Wall towel bar & draped coastal bath towel below shelf (Z = 0.98m)
    add_horizontal_cylinder(bm_cr, 4.58, 3.475, 0.98, 0.64, 0.012, 0.012, axis="X", segs=10, mat_idx=4)
    for tx in (4.28, 4.88):
        add_box(bm_cr, tx - 0.016, tx + 0.016, 3.405, 3.485, 0.965, 0.995, 5)
    add_rounded_cushion(bm_cr, 4.38, 4.78, 3.445, 3.505, 0.62, 0.995, mat_idx=7, bevel=0.016, dome=0.005)

    # CR Floor drain grate
    add_box(bm_cr, 4.80, 4.92, 3.78, 3.90, SLAB_Z, SLAB_Z + 0.009, 5)

    finalize_mesh_object(
        "Furniture_CR_Fixtures", bm_cr, col, mats,
        [
            "Mat_Ceramic_Enamel", "Mat_Plastic_Coastal_Blue", "Mat_Terracotta_Accent", "Mat_Screen_Dark",
            "Mat_Stainless_Pot", "Mat_Metal_Hardware", "Mat_Wood_Framing", "Mat_Bed_Blanket_Boys", "Mat_Foliage_Coastal",
        ],
    )

    # -----------------------------------------------------------------------
    # 13. Props_Porch_LivedIn — Terracotta Potted Plants, Entry Slippers, Porch Side Stool & Papag Cushions
    # -----------------------------------------------------------------------
    bm_pr = bmesh.new()
    # Slots: 0=Terracotta_Accent, 1=Wood_Framing, 2=Foliage_Coastal, 3=Int_Plywood_Raw, 4=Ceramic_Enamel, 5=Plastic_Coastal_Blue, 6=Bed_Mattress, 7=Bed_Blanket_Parents
    # Two coastal terracotta potted plants on left porch (Z = 0.0 ground)
    add_potted_plant(bm_pr, 0.44, -0.34, 0.0, 0.115, 0.155, 0.26, 0.36, pot_mat=0, soil_mat=1, leaf_mat=2, n_leaves=10, seed=19)
    add_potted_plant(bm_pr, 0.84, -0.26, 0.0, 0.088, 0.120, 0.20, 0.28, pot_mat=0, soil_mat=1, leaf_mat=2, n_leaves=8, seed=31)

    # Pair of coastal slippers (tsinelas) neatly parked beside the porch entry step
    add_rotated_box(bm_pr, (1.14, -0.30, 0.010), (0.092, 0.24, 0.020), (0.0, 0.0, math.radians(-10.0)), mat_idx=5)
    add_rotated_box(bm_pr, (1.13, -0.27, 0.026), (0.072, 0.045, 0.016), (0.0, 0.0, math.radians(-10.0)), mat_idx=1)
    add_rotated_box(bm_pr, (1.26, -0.28, 0.010), (0.092, 0.24, 0.020), (0.0, 0.0, math.radians(6.0)), mat_idx=5)
    add_rotated_box(bm_pr, (1.26, -0.25, 0.026), (0.072, 0.045, 0.016), (0.0, 0.0, math.radians(6.0)), mat_idx=1)

    # Small wooden porch side stool beside the Papag bench (X: 3.52..3.90, Y: -1.14..-0.76, Z: 0.0..0.40) + ceramic mug
    for lx in (3.55, 3.87):
        for ly in (-1.11, -0.79):
            add_box(bm_pr, lx - 0.020, lx + 0.020, ly - 0.020, ly + 0.020, 0.0, 0.375, 1)
    add_box(bm_pr, 3.52, 3.90, -1.14, -0.76, 0.372, 0.40, 3)
    add_hollow_vessel(bm_pr, 3.70, -0.94, 0.40, 0.49, 0.036, 0.040, wall_t=0.009, floor_t=0.010, segs=12, mat_idx=4)

    # Two casual woven cushions on the porch Papag bench (Z = 0.45 seat top)
    add_rounded_cushion(bm_pr, 4.14, 4.50, -0.84, -0.58, 0.45, 0.56, mat_idx=6, bevel=0.028, dome=0.016)
    add_rounded_cushion(bm_pr, 5.26, 5.62, -0.84, -0.58, 0.45, 0.56, mat_idx=7, bevel=0.028, dome=0.016)

    finalize_mesh_object(
        "Props_Porch_LivedIn", bm_pr, col, mats,
        [
            "Mat_Terracotta_Accent", "Mat_Wood_Framing", "Mat_Foliage_Coastal", "Mat_Int_Plywood_Raw",
            "Mat_Ceramic_Enamel", "Mat_Plastic_Coastal_Blue", "Mat_Bed_Mattress", "Mat_Bed_Blanket_Parents",
        ],
    )

    # -----------------------------------------------------------------------
    # 14. Furniture_Fridge ? next to the water dispenser, facing the dining area.
    #     Keep its right edge left of the full CR doorway clearance at X=3.25.
    # -----------------------------------------------------------------------
    bm_fr = bmesh.new()
    ensure_decal_layers(bm_fr)
    # Slots: 0=Ceramic_Enamel, 1=Metal_Hardware, 2=Screen_Dark, 3=Stainless_Pot, 4=Terracotta_Accent,
    #        5=Foliage_Coastal, 6=Bed_Pillow, 7=Wood_Framing, 8=Home_Decals
    fr_x0, fr_x1, fr_y0, fr_y1 = 3.050, 3.500, 0.590, 1.040  # cabinet (door fronts at X = 3.000)
    fr_z0, fr_top = SLAB_Z + 0.03, 1.36
    # Adjustable levelling feet and dark ventilated kick plate
    for fx in (fr_x0 + 0.03, fr_x1 - 0.03):
        for fy in (fr_y0 + 0.03, fr_y1 - 0.03):
            add_cylinder(bm_fr, fx, fy, SLAB_Z, fr_z0 + 0.004, 0.018, 0.016, segs=10, mat_idx=1)
    add_box(bm_fr, fr_x0 - 0.008, fr_x0 + 0.010, fr_y0 + 0.02, fr_y1 - 0.02, fr_z0 + 0.012, SLAB_Z + 0.105, 2)
    for gz in (SLAB_Z + 0.055, SLAB_Z + 0.075):
        add_box(bm_fr, fr_x0 - 0.013, fr_x0 - 0.007, fr_y0 + 0.05, fr_y1 - 0.05, gz, gz + 0.008, 1)
    # Cream enamel cabinet with rounded edges
    add_beveled_box(bm_fr, fr_x0, fr_x1, fr_y0, fr_y1, fr_z0, fr_top, 0.016, mat_idx=0)
    # Freezer (top) and fresh-food (bottom) doors with a 12 mm seam, rubber gaskets behind each
    doors = ((1.004, fr_top - 0.008), (SLAB_Z + 0.115, 0.992))
    for dz0, dz1 in doors:
        add_beveled_box(bm_fr, 3.000, 3.046, fr_y0 + 0.002, fr_y1 - 0.002, dz0, dz1, 0.011, mat_idx=0)
        add_box(bm_fr, 3.044, 3.054, fr_y0 + 0.008, fr_y1 - 0.008, dz0 + 0.006, dz1 - 0.006, 2)
    # Chrome bar handles on the free (-Y) side, hinge covers on the +Y side
    for hz0, hz1 in ((1.05, 1.25), (0.60, 0.94)):
        add_cylinder(bm_fr, 2.969, fr_y0 + 0.037, hz0, hz1, 0.0085, 0.0085, segs=10, mat_idx=3)
        for sz in (hz0 + 0.02, hz1 - 0.02):
            add_horizontal_cylinder(bm_fr, 2.986, fr_y0 + 0.037, sz, 0.034, 0.006, 0.006, axis="X", segs=8, mat_idx=3)
    add_box(bm_fr, 3.004, 3.044, fr_y1 - 0.052, fr_y1 - 0.012, fr_top - 0.008, fr_top + 0.012, 1)
    add_box(bm_fr, 3.010, 3.040, fr_y1 - 0.048, fr_y1 - 0.016, 0.993, 1.003, 1)
    # Rear condenser grille (serpentine tubes on wire rods) in the gap to the partition
    for gy in (0.63, 0.71, 0.79, 0.87, 0.95, 1.00):
        add_box(bm_fr, 3.501, 3.507, gy - 0.003, gy + 0.003, 0.22, 1.30, 2)
    for gz in [0.26 + k * 0.09 for k in range(12)]:
        add_horizontal_cylinder(bm_fr, 3.512, 0.815, gz, 0.40, 0.005, 0.005, axis="Y", segs=8, mat_idx=2)
    # Fridge-door magnets and notes (each 5 mm thick, back face on the door, sized to its atlas pixels)
    def fridge_decal(name: str, yc: float, zc: float) -> None:
        x0, y0, x1, y1 = FRIDGE_DECAL_PX[name]
        hw = 0.5 * (x1 - x0) * FRIDGE_DECAL_M_PER_PX
        hh = 0.5 * (y1 - y0) * FRIDGE_DECAL_M_PER_PX
        add_decal_box(bm_fr, 2.995, 3.000, yc - hw, yc + hw, zc - hh, zc + hh, "xmin", 0, 8, DECAL_ATLAS[name])
    fridge_decal("fridge_badge", 0.815, 1.305)
    fridge_decal("fridge_photo", 0.905, 1.150)
    fridge_decal("fridge_sogod", 0.750, 1.120)
    fridge_decal("fridge_list", 0.930, 0.800)
    fridge_decal("fridge_calendar", 0.800, 0.830)
    fridge_decal("fridge_drawing", 0.900, 0.620)
    fridge_decal("fridge_leyte", 0.720, 0.680)
    fridge_decal("fridge_fish", 0.780, 0.550)
    # On top: crocheted cloth, a wooden bread box and a bowl of mangoes
    add_box(bm_fr, 3.09, 3.45, 0.635, 0.995, fr_top, fr_top + 0.006, 6)
    add_box(bm_fr, 3.18, 3.44, 0.625, 0.805, fr_top + 0.006, fr_top + 0.100, 7)
    add_box(bm_fr, 3.175, 3.445, 0.620, 0.810, fr_top + 0.094, fr_top + 0.116, 7)
    add_hollow_vessel(bm_fr, 3.25, 0.915, fr_top + 0.006, fr_top + 0.066, 0.060, 0.098, wall_t=0.010, floor_t=0.012, segs=16, mat_idx=4)
    for mx, my, mz, mat in ((3.22, 0.90, 0.048, 4), (3.28, 0.94, 0.050, 5), (3.25, 0.88, 0.082, 4)):
        add_ellipsoid(bm_fr, mx, my, fr_top + mz, 0.045, 0.032, 0.030, seg_u=12, seg_v=6, mat_idx=mat)

    # Rotate the whole appliance and its custom decal UVs from -X to -Y.
    for vert in bm_fr.verts:
        x, y = vert.co.x, vert.co.y
        vert.co.x = 3.83 - y
        vert.co.y = x + 1.31
    finalize_mesh_object(
        "Furniture_Fridge", bm_fr, col, mats,
        [
            "Mat_Ceramic_Enamel", "Mat_Metal_Hardware", "Mat_Screen_Dark", "Mat_Stainless_Pot",
            "Mat_Terracotta_Accent", "Mat_Foliage_Coastal", "Mat_Bed_Pillow", "Mat_Wood_Framing", "Mat_Home_Decals",
        ],
    )


# ---------------------------------------------------------------------------
# Geometry Hygiene: Recalculate Normals Outward + Verify All Transforms
# ---------------------------------------------------------------------------
def run_geometry_hygiene() -> None:
    bpy.context.view_layer.update()
    for obj in list(bpy.context.scene.objects):
        if obj.type != "MESH":
            continue
        bpy.ops.object.select_all(action="DESELECT")
        obj.select_set(True)
        bpy.context.view_layer.objects.active = obj

        # Apply transforms on all objects EXCEPT hinged doors (preserve door pivot & rotation, apply scale only)
        if obj.name in DOOR_LEAVES:
            bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
        else:
            bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)

        # Recalculate all normals outward via Blender operator as required
        bpy.ops.object.mode_set(mode="EDIT")
        bpy.ops.mesh.select_all(action="SELECT")
        bpy.ops.mesh.normals_make_consistent(inside=False)
        bpy.ops.object.mode_set(mode="OBJECT")


# ---------------------------------------------------------------------------
# Coplanar Overlap (Z-Fighting) Resolution
# ---------------------------------------------------------------------------
ZF_NORMAL_DOT = 0.98    # source cleanup uses a wider margin than the exported-mesh gate
ZF_PLANE_DIST = 0.0045  # faces closer than this along their normal count as coplanar
ZF_SEPARATION = 0.005   # resolved faces end up this far apart
ZF_MIN_AREA = 1e-6
# Alternate channels drawn one at a time (FamilyHome enables only one feed node).
ZF_EXCLUSIVE = {frozenset(("TV_News", "TV_Weather"))}


def _convex_overlap_area(a: list[tuple[float, float]], b: list[tuple[float, float]]) -> float:
    """Area of the intersection of two convex 2D polygons (Sutherland-Hodgman)."""
    def signed(poly):
        return 0.5 * sum(poly[i][0] * poly[i - 1][1] * -1 + poly[i - 1][0] * poly[i][1] for i in range(len(poly)))
    if signed(a) < 0:
        a = a[::-1]
    if signed(b) < 0:
        b = b[::-1]
    out = a
    for i in range(len(b)):
        p, q = b[i], b[(i + 1) % len(b)]
        ex, ey = q[0] - p[0], q[1] - p[1]
        src, out = out, []
        for k in range(len(src)):
            s, e = src[k], src[(k + 1) % len(src)]
            s_in = ex * (s[1] - p[1]) - ey * (s[0] - p[0]) >= 0
            e_in = ex * (e[1] - p[1]) - ey * (e[0] - p[0]) >= 0
            if s_in:
                out.append(s)
            if s_in != e_in:
                den = ex * (s[1] - e[1]) - ey * (s[0] - e[0])
                if abs(den) > 1e-18:
                    t = (ex * (s[1] - p[1]) - ey * (s[0] - p[0])) / den
                    out.append((s[0] + t * (e[0] - s[0]), s[1] + t * (e[1] - s[1])))
        if len(out) < 3:
            return 0.0
    return abs(signed(out))


def _collect_faces(objs: list[bpy.types.Object]) -> dict:
    """World-space face table: verts, normal, centroid, area, owning object/island, decal flag."""
    import numpy as np
    from types import SimpleNamespace

    faces = []
    for oi, obj in enumerate(objs):
        mw = obj.matrix_world
        rot = mw.to_3x3()
        bm = bmesh.new()
        bm.from_mesh(obj.data)
        bm.verts.ensure_lookup_table()
        island = [-1] * len(bm.verts)
        nxt = 0
        for v in bm.verts:
            if island[v.index] >= 0:
                continue
            stack = [v]
            island[v.index] = nxt
            while stack:
                cur = stack.pop()
                for e in cur.link_edges:
                    o = e.other_vert(cur)
                    if island[o.index] < 0:
                        island[o.index] = nxt
                        stack.append(o)
            nxt += 1
        sizes = [0] * nxt
        for i in island:
            sizes[i] += 1
        mat_names = [m.name if m else "" for m in obj.data.materials]
        for f in bm.faces:
            if f.calc_area() < 1e-9:
                continue
            pts = [mw @ v.co for v in f.verts]
            n = (rot @ f.normal).normalized()
            mname = mat_names[f.material_index] if f.material_index < len(mat_names) else ""
            isl = island[f.verts[0].index]
            faces.append({
                "obj": oi, "island": (oi, isl), "simple": sizes[isl] <= 8, "face": f.index,
                "verts": [v.index for v in f.verts], "pts": pts, "n": n,
                "c": sum(pts, Vector()) / len(pts), "area": f.calc_area(),
                "decal": mname in ("Mat_Home_Decals", "Mat_Wall_Prints") or obj.name in ("TV_News", "TV_Weather"),
            })
        bm.free()
    nrm = np.array([f["n"][:] for f in faces])
    cen = np.array([f["c"][:] for f in faces])
    lo = np.array([[min(p[k] for p in f["pts"]) for k in range(3)] for f in faces])
    hi = np.array([[max(p[k] for p in f["pts"]) for k in range(3)] for f in faces])
    boxes = [SimpleNamespace(low=tuple(a), high=tuple(b)) for a, b in zip(lo.tolist(), hi.tolist())]
    return {"faces": faces, "n": nrm, "c": cen, "lo": lo, "hi": hi, "boxes": boxes,
            "tree": partition(boxes, list(range(len(boxes))))}


def _coplanar_pairs(table: dict, objs: list[bpy.types.Object], sign: float,
                    rows: list[int] | None = None) -> list[tuple[int, int, float]]:
    """(i, j, overlap area) of face pairs whose normals agree (sign=+1, i < j) or oppose (sign=-1, i in rows)."""
    import numpy as np

    faces, nrm, cen, lo, hi = table["faces"], table["n"], table["c"], table["lo"], table["hi"]
    count = len(faces)
    dom = np.argmax(np.abs(nrm), axis=1)
    isl = np.array([hash(f["island"]) for f in faces])
    row_ids = np.arange(count) if rows is None else np.array(sorted(rows), dtype=np.int64)
    pairs = []
    for row in row_ids:
        i = int(row)
        candidates = np.fromiter(nearby(table["tree"], table["boxes"][i], .015, i + 1 if sign > 0 else 0),
                                 dtype=np.intp)
        if not len(candidates):
            continue
        axes = [k for k in range(3) if k != dom[i]]
        aligned = sign * (nrm[candidates] @ nrm[i]) > ZF_NORMAL_DOT
        dist = np.abs((cen[candidates] - cen[i]) @ nrm[i])
        ovl = np.minimum(hi[i], hi[candidates]) - np.maximum(lo[i], lo[candidates])
        match = aligned & (dist < ZF_PLANE_DIST) & np.all(ovl[:, axes] > .002, axis=1)
        for j in sorted(candidates[match & (isl[i] != isl[candidates])]):
            names = frozenset((objs[faces[i]["obj"]].name, objs[faces[j]["obj"]].name))
            if names in ZF_EXCLUSIVE:
                continue
            pa = [(p[axes[0]], p[axes[1]]) for p in faces[i]["pts"]]
            pb = [(p[axes[0]], p[axes[1]]) for p in faces[j]["pts"]]
            area = _convex_overlap_area(pa, pb)
            if area > ZF_MIN_AREA:
                pairs.append((i, int(j), area))
    return pairs


def resolve_coplanar_overlaps(max_passes: int = 16) -> int:
    """Separate same-facing coplanar faces that overlap so no surface z-fights.

    Faces pressed against an opposite-facing surface (a leg on the floor, a cabinet back on a wall) are
    hidden contacts and are left alone. Of each visible pair, a decal is pushed proud of its backing;
    otherwise the smaller face is pushed back into its own part. Simple box parts move just that face;
    larger connected parts (sheets, cushions, vessels) are shifted whole so they keep their shape.
    """
    bpy.context.view_layer.update()
    objs = [o for o in bpy.context.scene.objects if o.type == "MESH"]
    remaining = 0
    history: dict[tuple, Vector] = {}  # part key -> unit direction it was already pushed, so passes never undo each other
    for pass_no in range(max_passes):
        table = _collect_faces(objs)
        faces = table["faces"]
        same = _coplanar_pairs(table, objs, 1.0)
        backed: dict[int, float] = {}
        for i, j, area in _coplanar_pairs(table, objs, -1.0, rows={k for p in same for k in p[:2]}):
            backed[i] = backed.get(i, 0.0) + area
        hidden = {i for i, a in backed.items() if a >= 0.9 * faces[i]["area"]}
        pairs = [(i, j) for i, j, _ in same if i not in hidden and j not in hidden]
        remaining = len(pairs)
        print(f"[ZFIGHT] pass {pass_no + 1}: {remaining} visible coplanar face pairs")
        if not pairs:
            break
        moves: dict[tuple, Vector] = {}  # (obj, 'face'|'island', index) -> world offset
        touched = set()
        def part_key(f: dict) -> tuple:
            return (f["obj"], "face", f["face"]) if f["simple"] else (f["obj"], "island", f["island"][1])

        for i, j in pairs:
            fi, fj = faces[i], faces[j]
            if fi["island"] in touched or fj["island"] in touched:
                continue
            if part_key(fj) in history and part_key(fi) not in history:
                fi, fj = fj, fi
            if fi["decal"] != fj["decal"]:
                mover, other, outward = (fi, fj, True) if fi["decal"] else (fj, fi, True)
            elif part_key(fi) in history:
                mover, other = fi, fj
                outward = history[part_key(fi)].dot(fi["n"]) > 0
            elif fi["simple"] != fj["simple"]:
                mover, other = (fi, fj) if fi["simple"] else (fj, fi)  # reshape the box, not the curved part
                outward = False
            else:
                mover, other = (fi, fj) if fi["area"] <= fj["area"] else (fj, fi)
                outward = False
            n = mover["n"]
            ahead = n.dot(mover["c"] - other["c"])
            key = part_key(mover)
            if mover["simple"]:
                if not outward and key not in history:
                    obj = objs[mover["obj"]]
                    mw = obj.matrix_world
                    depth = max(n.dot(mover["c"] - mw @ obj.data.vertices[v].co) for v in _island_verts(obj, mover["verts"][0]))
                    outward = depth < 3.0 * (ahead + ZF_SEPARATION)
                axis = n
            else:
                # Shift a whole part along its mean facing so a curved part (jar, drum) is never slid sideways.
                axis = _island_axis(faces, mover["island"], n)
                if axis is None:
                    continue
            gap = (ZF_SEPARATION - ahead) if outward else (ahead + ZF_SEPARATION)
            shift = axis * ((1.0 if outward else -1.0) * gap / max(axis.dot(n), 0.5))
            moves[key] = shift
            history[key] = shift.normalized()
            touched.add(mover["island"])
            touched.add(other["island"])
        for (oi, kind, idx), shift in moves.items():
            obj = objs[oi]
            local = obj.matrix_world.to_3x3().inverted() @ shift
            mesh = obj.data
            if kind == "face":
                vids = mesh.polygons[idx].vertices
            else:
                vids = _island_verts(obj, None, island_index=idx)
            for vid in vids:
                mesh.vertices[vid].co += local
            mesh.update()
        bpy.context.view_layer.update()
    print(f"[ZFIGHT] {remaining} visible coplanar face pairs left after resolution")
    return remaining


def _island_axis(faces: list[dict], island: tuple, n: Vector) -> Vector | None:
    """Area-weighted mean normal of a part's faces on n's side, or None if the part curves around n."""
    total = Vector()
    for f in faces:
        if f["island"] == island and f["n"].dot(n) > 0.0:
            total += f["n"] * f["area"]
    if total.length < 1e-9:
        return None
    axis = total.normalized()
    return axis if axis.dot(n) >= 0.85 else None


def _island_verts(obj: bpy.types.Object, seed_vert: int | None, island_index: int | None = None) -> list[int]:
    """Vertex indices of one connected part, by a seed vertex or by island order (as in _collect_faces)."""
    mesh = obj.data
    adj: list[list[int]] = [[] for _ in mesh.vertices]
    for e in mesh.edges:
        a, b = e.vertices
        adj[a].append(b)
        adj[b].append(a)
    seen = [False] * len(mesh.vertices)
    order = 0
    for start in range(len(mesh.vertices)):
        if seen[start]:
            continue
        comp, stack = [], [start]
        seen[start] = True
        while stack:
            cur = stack.pop()
            comp.append(cur)
            for o in adj[cur]:
                if not seen[o]:
                    seen[o] = True
                    stack.append(o)
        if (seed_vert is not None and seed_vert in comp) or (island_index is not None and order == island_index):
            return comp
        order += 1
    return []


# ---------------------------------------------------------------------------
# Section 6A: Mandatory Python Geometry Assertions
# ---------------------------------------------------------------------------
def build_bvh_for_objects(objs: list[bpy.types.Object]) -> BVHTree:
    """Combine world-space triangles of selected mesh objects into a single BVHTree."""
    depsgraph = bpy.context.evaluated_depsgraph_get()
    verts: list[Vector] = []
    polys: list[tuple[int, int, int]] = []
    for obj in objs:
        ev = obj.evaluated_get(depsgraph)
        mesh = ev.to_mesh()
        mesh.calc_loop_triangles()
        offset = len(verts)
        mw = obj.matrix_world
        verts.extend(mw @ v.co for v in mesh.vertices)
        for tri in mesh.loop_triangles:
            polys.append((offset + tri.vertices[0], offset + tri.vertices[1], offset + tri.vertices[2]))
        ev.to_mesh_clear()
    return BVHTree.FromPolygons(verts, polys)


def run_geometry_assertions() -> dict:
    bpy.context.view_layer.update()
    mesh_objs = [o for o in bpy.context.scene.objects if o.type == "MESH"]
    assert mesh_objs, "Scene contains no mesh objects!"

    # Check required collections & materials
    req_cols = {
        "Exterior_Shell",
        "Interior_Partitions",
        "Roof_Structure",
        "Doors_Windows",
        "BuiltIns",
        "Interior_Furniture",
    }
    actual_cols = {c.name for c in bpy.context.scene.collection.children}
    assert req_cols.issubset(actual_cols), f"Missing collections: {req_cols - actual_cols}"
    for cname in req_cols:
        assert len(bpy.data.collections[cname].objects) > 0, f"Empty collection: {cname}"

    req_mats = {spec[0] for spec in MATERIAL_SPECS}
    used_mats = {slot.material.name for o in mesh_objs for slot in o.material_slots if slot.material}
    assert req_mats == used_mats, f"Material mismatch: expected {req_mats}, got {used_mats}"

    # Assertion 1: Main footprint bounding box matches 6.0m x 6.5m (including porch) within +/-0.4m for eaves overhang
    footprint_objs = [o for o in mesh_objs if o.name not in {"Window_MainLeft", "Window_BedFront"}]
    fp_pts = [o.matrix_world @ Vector(corner) for o in footprint_objs for corner in o.bound_box]
    min_x = min(p.x for p in fp_pts)
    max_x = max(p.x for p in fp_pts)
    min_y = min(p.y for p in fp_pts)
    max_y = max(p.y for p in fp_pts)
    min_z = min(p.z for p in fp_pts)
    max_z = max(p.z for p in fp_pts)
    size_x = max_x - min_x
    size_y = max_y - min_y
    assert abs(size_x - 6.0) <= 0.40, f"Footprint X size {size_x:.3f}m outside 6.0 +/-0.4m (range {min_x:.3f}..{max_x:.3f})"
    assert abs(size_y - 6.5) <= 0.40, f"Footprint Y size {size_y:.3f}m outside 6.5 +/-0.4m (range {min_y:.3f}..{max_y:.3f})"

    # Also verify core structural footprint without roof overhang matches 6.0m x 6.5m closely
    roof_names = {ro.name for ro in bpy.data.collections["Roof_Structure"].objects}
    non_roof = [o for o in footprint_objs if o.name not in roof_names]
    nr_pts = [o.matrix_world @ Vector(corner) for o in non_roof for corner in o.bound_box]
    nr_sx = max(p.x for p in nr_pts) - min(p.x for p in nr_pts)
    nr_sy = max(p.y for p in nr_pts) - min(p.y for p in nr_pts)
    assert abs(nr_sx - 6.0) <= 0.10, f"Core shell X size {nr_sx:.3f}m != 6.0m"
    assert abs(nr_sy - 6.5) <= 0.15, f"Core shell Y size {nr_sy:.3f}m != 6.5m"
    print(
        f"[ASSERT 1 PASS] Main footprint (w/ eaves) X:{min_x:.3f}..{max_x:.3f} ({size_x:.3f}m), "
        f"Y:{min_y:.3f}..{max_y:.3f} ({size_y:.3f}m), Z:{min_z:.3f}..{max_z:.3f}m | "
        f"Core shell: {nr_sx:.3f}m x {nr_sy:.3f}m"
    )

    # Assertion 2: All 3 doorways (Front, CR, Bedroom) have unobstructed 1.0m x 2.1m openings
    # Check against ALL structural walls, frames, partitions, roof framing, builtins (exclude ajar door leaves which swing open)
    structural_objs = [o for o in mesh_objs if o.name not in DOOR_LEAVES]
    bvh_struct = build_bvh_for_objects(structural_objs)

    def assert_doorway_clear(label: str, axis: str, pos: float, u0: float, u1: float, z0: float, z1: float) -> None:
        eps = 0.008  # 8mm inset from exact frame face to avoid grazing hits on frame surface
        ray_half = 0.35
        nu, nz = 12, 20
        for iu in range(nu):
            u = (u0 + eps) + ((u1 - eps) - (u0 + eps)) * iu / (nu - 1)
            for iz in range(nz):
                z = (z0 + eps) + ((z1 - eps) - (z0 + eps)) * iz / (nz - 1)
                if axis == "Y":
                    origin = Vector((u, pos - ray_half, z))
                    direction = Vector((0.0, 1.0, 0.0))
                else:
                    origin = Vector((pos - ray_half, u, z))
                    direction = Vector((1.0, 0.0, 0.0))
                hit, _n, _idx, dist = bvh_struct.ray_cast(origin, direction, ray_half * 2.0)
                assert hit is None, f"{label} doorway blocked at u={u:.3f}, z={z:.3f} (hit={hit}, dist={dist:.3f})"

    assert_doorway_clear("Front", "Y", 0.075, FRONT_DOOR_X0, FRONT_DOOR_X1, DOOR_Z0, DOOR_Z1)
    assert_doorway_clear("CR", "X", X_DIV, CR_DOOR_Y0, CR_DOOR_Y1, DOOR_Z0, DOOR_Z1)
    assert_doorway_clear("Bedroom", "X", X_DIV, BED_DOOR_Y0, BED_DOOR_Y1, DOOR_Z0, DOOR_Z1)

    for name in DOOR_LEAVES:
        leaf = bpy.data.objects[name]
        assert abs(leaf.rotation_euler.z) < 0.001, f"{name} must export closed"
        assert abs(leaf.location.z - (SLAB_Z + 0.006)) < 0.001, f"{name} has invalid pivot"
    bvh_all = bvh_struct
    print("[ASSERT 2 PASS] Three clear framed openings and three closed door leaves.")

    # Assertion 3: Zero non-applied scales and zero single-plane walls
    for obj in mesh_objs:
        sx, sy, sz = obj.scale
        assert abs(sx - 1.0) < 1e-5 and abs(sy - 1.0) < 1e-5 and abs(sz - 1.0) < 1e-5, (
            f"Non-applied scale on {obj.name}: {tuple(obj.scale)}"
        )
        bm_chk = bmesh.new()
        bm_chk.from_mesh(obj.data)
        boundary_edges = [e for e in bm_chk.edges if e.is_boundary]
        assert len(boundary_edges) == 0, f"Single-plane / open mesh detected on {obj.name}: {len(boundary_edges)} boundary edges"
        bb = [Vector(c) for c in obj.bound_box]
        dims = [max(v[i] for v in bb) - min(v[i] for v in bb) for i in range(3)]
        assert min(dims) > 0.005, f"Zero-thickness / single-plane mesh on {obj.name}: dims={dims}"
        bm_chk.free()
    print(f"[ASSERT 3 PASS] All {len(mesh_objs)} mesh objects have scale=(1,1,1), 0 boundary edges, and solid 3D thickness.")

    # Assertion 4: CR divider wall at Y = Y_CR_DIV is 100% solid with zero doorway into Bedroom
    bvh_cr = build_bvh_for_objects([bpy.data.objects["Partition_CR_Bed_Y3"]])
    hits = 0
    total = 0
    x_start = X_DIV + PART_T * 0.5 + 0.04
    x_end = HOUSE_W - WALL_T - 0.04
    for ix in range(18):
        x = x_start + (x_end - x_start) * ix / 17.0
        for iz in range(18):
            z = 0.14 + (2.46 - 0.14) * iz / 17.0
            total += 1
            hit, _n, _idx, _d = bvh_cr.ray_cast(Vector((x, Y_CR_DIV - 0.50, z)), Vector((0.0, 1.0, 0.0)), 1.0)
            assert hit is not None and (Y_CR_DIV - 0.06) <= hit.y <= (Y_CR_DIV + 0.06), (
                f"Gap in CR/Bedroom solid wall at X={x:.3f}, Z={z:.3f}!"
            )
            hits += 1
    print(f"[ASSERT 4 PASS] CR/Bedroom partition at Y={Y_CR_DIV:.2f}m verified 100% solid ({hits}/{total} ray hits, zero doorway).")

    # Assertion 5: Bedroom contains both beds (Bed_Parents & Bed_Boys) fitting cleanly with clear walking path
    bed_parents = bpy.data.objects["Bed_Parents"]
    bed_boys = bpy.data.objects["Bed_Boys"]
    bed_room_x0 = X_DIV + PART_T * 0.5
    bed_room_x1 = HOUSE_W - WALL_T
    bed_room_y0 = WALL_T
    bed_room_y1 = Y_CR_DIV - PART_T * 0.5

    def world_bbox(obj: bpy.types.Object) -> tuple[float, float, float, float, float, float]:
        pts = [obj.matrix_world @ Vector(c) for c in obj.bound_box]
        return (
            min(p.x for p in pts), max(p.x for p in pts),
            min(p.y for p in pts), max(p.y for p in pts),
            min(p.z for p in pts), max(p.z for p in pts),
        )

    bp = world_bbox(bed_parents)
    bb = world_bbox(bed_boys)
    for label, b in (("Bed_Parents", bp), ("Bed_Boys", bb)):
        assert b[0] >= bed_room_x0 - 0.002 and b[1] <= bed_room_x1 + 0.002, (
            f"{label} X {b[0]:.3f}..{b[1]:.3f} outside Bedroom {bed_room_x0:.3f}..{bed_room_x1:.3f}"
        )
        assert b[2] >= bed_room_y0 - 0.002 and b[3] <= bed_room_y1 + 0.002, (
            f"{label} Y {b[2]:.3f}..{b[3]:.3f} outside Bedroom {bed_room_y0:.3f}..{bed_room_y1:.3f}"
        )
        assert abs(b[4] - SLAB_Z) < 0.005, f"{label} base Z={b[4]:.4f}m does not rest cleanly on slab Z={SLAB_Z:.2f}m"

    aisle_y0, aisle_y1 = bb[3], bp[2]
    aisle_w = aisle_y1 - aisle_y0
    assert aisle_w >= 0.90, f"Bedroom walking aisle between beds too narrow: {aisle_w:.3f}m"
    # Verify unobstructed walk-in from Main Room through Bedroom doorway down the central aisle
    for iy in range(8):
        y = (aisle_y0 + 0.08) + (aisle_w - 0.16) * iy / 7.0
        for iz in range(8):
            z = (SLAB_Z + 0.05) + 1.95 * iz / 7.0
            hit, _n, _idx, dist = bvh_all.ray_cast(Vector((X_DIV - 0.45, y, z)), Vector((1.0, 0.0, 0.0)), 1.90)
            assert hit is None, f"Bedroom walking path blocked at y={y:.3f}, z={z:.3f} (hit={hit}, dist={dist:.3f})"
    print(
        f"[ASSERT 5 PASS] Bed_Parents (X:{bp[0]:.2f}..{bp[1]:.2f}, Y:{bp[2]:.2f}..{bp[3]:.2f}) & "
        f"Bed_Boys (X:{bb[0]:.2f}..{bb[1]:.2f}, Y:{bb[2]:.2f}..{bb[3]:.2f}) verified inside Bedroom "
        f"with {aisle_w:.2f}m clear central walking path."
    )

    # Assertion 6: Main Room central walkway (front->kitchen/CR) & CR interior step-in remain clear around furniture
    for ix in range(8):
        x = 2.13 + (0.89) * ix / 7.0  # Between the dining chairs and TV console
        for iz in range(8):
            z = (SLAB_Z + 0.05) + 1.95 * iz / 7.0
            hit, _n, _idx, dist = bvh_all.ray_cast(Vector((x, 1.45, z)), Vector((0.0, 1.0, 0.0)), 2.55)
            assert hit is None, f"Main Room central walkway blocked at x={x:.3f}, z={z:.3f} (hit={hit}, dist={dist:.3f})"
    for iy in range(6):
        y = 3.68 + (0.30) * iy / 5.0  # Clear CR step-in past ajar Door_CR leaf (leaf tip at Y~4.00)
        for iz in range(6):
            z = (SLAB_Z + 0.05) + 1.90 * iz / 5.0
            hit, _n, _idx, dist = bvh_all.ray_cast(Vector((3.25, y, z)), Vector((1.0, 0.0, 0.0)), 1.40)
            assert hit is None, f"CR walk-in corridor blocked at y={y:.3f}, z={z:.3f} (hit={hit}, dist={dist:.3f})"
    for iy in range(6):
        y = 3.68 + (0.86) * iy / 5.0  # Full CR entry floor clearance against all fixtures (excluding ajar Door_CR)
        for iz in range(6):
            z = (SLAB_Z + 0.05) + 1.90 * iz / 5.0
            hit, _n, _idx, dist = bvh_struct.ray_cast(Vector((3.25, y, z)), Vector((1.0, 0.0, 0.0)), 1.40)
            assert hit is None, f"CR interior floor blocked by fixture at y={y:.3f}, z={z:.3f} (hit={hit}, dist={dist:.3f})"
    print(
        "[ASSERT 6 PASS] Furnished Main Room central walkway (0.89m wide) and CR step-in floor verified 100% unobstructed."
    )

    # Bonus Assertion 7: Triangles count & UV map check
    total_tris = 0
    for obj in mesh_objs:
        assert obj.data.uv_layers.active is not None, f"Missing UV map on {obj.name}"
        obj.data.calc_loop_triangles()
        total_tris += len(obj.data.loop_triangles)
    print(f"[INFO] Total mesh objects: {len(mesh_objs)}, Total triangles: {total_tris:,}")

    return {
        "objects": len(mesh_objs),
        "triangles": total_tris,
        "bbox_min": [round(min_x, 4), round(min_y, 4), round(min_z, 4)],
        "bbox_max": [round(max_x, 4), round(max_y, 4), round(max_z, 4)],
        "bbox_size": [round(size_x, 4), round(size_y, 4), round(max_z - min_z, 4)],
    }


# ---------------------------------------------------------------------------
# Export to LibGDX G3DJ (Runtime Axes: X right, Y up, -Z forward => (x, z, -y))
# ---------------------------------------------------------------------------
def export_textures(out_dir: Path) -> None:
    out_dir.mkdir(parents=True, exist_ok=True)
    for _mname, slug, _, _, _, _ in MATERIAL_SPECS:
        for suffix in ("color", "surface", "normal"):
            src = TEXTURE_DIR / f"{slug}-{suffix}.png"
            dst = out_dir / f"{slug}-{suffix}.png"
            shutil.copyfile(src, dst)


def export_libgdx_g3dj(out_dir: Path, asset_id: str = "barangay-house") -> Path:
    """Export the house to Mariana's PBR LibGDX G3DJ format with textures alongside."""
    export_textures(out_dir)

    def to_runtime(v: Vector) -> tuple[float, float, float]:
        return (float(v.x), float(v.z), float(-v.y))

    depsgraph = bpy.context.evaluated_depsgraph_get()
    model = {"version": [0, 1], "id": asset_id, "meshes": [], "materials": [], "nodes": []}

    # Build material entries preserving exact required material names
    for mname, slug, _, _, _, _ in MATERIAL_SPECS:
        model["materials"].append({
            "id": f"real-house-{mname}",
            "diffuse": [1, 1, 1],
            "specular": [1, 1, 1],
            "shininess": 32,
            "textures": [
                {"id": f"{slug}-color", "filename": f"{slug}-color.png", "type": "DIFFUSE"},
                {"id": f"{slug}-surface", "filename": f"{slug}-surface.png", "type": "SPECULAR"},
                {"id": f"{slug}-normal", "filename": f"{slug}-normal.png", "type": "NORMAL"},
            ],
        })

    # Export each mesh object as its own node (grouped by material parts) so roof/doors remain addressable!
    mesh_objs = sorted((o for o in bpy.context.scene.objects if o.type == "MESH"), key=lambda o: o.name)
    for obj in mesh_objs:
        ev = obj.evaluated_get(depsgraph)
        mesh = ev.to_mesh(preserve_all_data_layers=True, depsgraph=depsgraph)
        try:
            mesh.calc_loop_triangles()
            uv_layer = mesh.uv_layers.active
            mw = obj.matrix_world.copy()
            pivot = to_runtime(mw.translation) if obj.name in INTERIOR_DOORS else None
            if pivot is not None:
                mw.translation = Vector((0, 0, 0))
            n_mat = mw.to_3x3().inverted().transposed()
            flip = mw.to_3x3().determinant() < 0

            # Group triangles by material name
            mat_tris: dict[str, list[tuple[float, ...]]] = {}
            for tri in mesh.loop_triangles:
                mname = mesh.materials[tri.material_index].name
                loops = list(tri.loops)
                if flip:
                    loops[1], loops[2] = loops[2], loops[1]
                bucket = mat_tris.setdefault(mname, [])
                for lidx in loops:
                    loop = mesh.loops[lidx]
                    co = to_runtime(mw @ mesh.vertices[loop.vertex_index].co)
                    no = to_runtime((n_mat @ mesh.corner_normals[lidx].vector).normalized())
                    uv = uv_layer.data[lidx].uv
                    vtx = tuple(round(float(x), 6) for x in (*co, *no, uv.x, 1.0 - uv.y))
                    bucket.append(vtx)

            # Pack into one or more 16-bit vertex chunks
            unique: dict[tuple[float, ...], int] = {}
            vertices: list[float] = []
            parts_by_mat: dict[str, list[int]] = {}
            chunk_idx = 0

            def flush_chunk() -> None:
                nonlocal unique, vertices, parts_by_mat, chunk_idx
                if not vertices:
                    return
                cid = f"{obj.name}" if chunk_idx == 0 else f"{obj.name}_{chunk_idx}"
                mesh_parts = []
                node_parts = []
                for mname, idxs in sorted(parts_by_mat.items()):
                    pid = f"{cid}_{mname}"
                    mesh_parts.append({"id": pid, "type": "TRIANGLES", "indices": idxs})
                    node_parts.append({"meshpartid": pid, "materialid": f"real-house-{mname}"})
                model["meshes"].append({
                    "id": f"{cid}_mesh",
                    "attributes": ["POSITION", "NORMAL", "TEXCOORD0"],
                    "vertices": vertices,
                    "parts": mesh_parts,
                })
                model["nodes"].append({
                    "id": cid,
                    "mesh": f"{cid}_mesh",
                    "parts": node_parts,
                    **({"translation": list(pivot)} if pivot is not None else {}),
                })
                unique = {}
                vertices = []
                parts_by_mat = {}
                chunk_idx += 1

            for mname, tris in sorted(mat_tris.items()):
                for i in range(0, len(tris), 3):
                    tri_verts = tris[i:i + 3]
                    if len(unique) + 3 > 65000:
                        flush_chunk()
                    idxs = parts_by_mat.setdefault(mname, [])
                    for vtx in tri_verts:
                        vid = unique.get(vtx)
                        if vid is None:
                            vid = len(unique)
                            unique[vtx] = vid
                            vertices.extend(vtx)
                        idxs.append(vid)
            flush_chunk()
        finally:
            ev.to_mesh_clear()

    out_path = out_dir / f"{asset_id}.g3dj"
    out_path.write_text(json.dumps(model, separators=(",", ":"), allow_nan=False) + "\n", encoding="utf-8")
    print(f"[EXPORT] Wrote LibGDX G3DJ: {out_path} ({out_path.stat().st_size:,} bytes)")
    return out_path


# ---------------------------------------------------------------------------
# Save Clean Editable .blend (Before Adding Temporary Render Lights/Cameras)
# ---------------------------------------------------------------------------
def save_source_blend(blend_path: Path) -> None:
    blend_path.parent.mkdir(parents=True, exist_ok=True)
    # Ensure relative paths to ../textures/ so the .blend stays portable
    bpy.ops.wm.save_as_mainfile(filepath=str(blend_path))
    bpy.ops.file.make_paths_relative()
    bpy.ops.wm.save_mainfile(filepath=str(blend_path))
    print(f"[SAVE] Saved editable Blender source: {blend_path}")


# ---------------------------------------------------------------------------
# Section 6B: 6-Camera Render & Visual Inspection
# ---------------------------------------------------------------------------
def point_camera_at(cam_obj: bpy.types.Object, target: tuple[float, float, float]) -> None:
    direction = Vector(target) - cam_obj.location
    cam_obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()


def render_verification_views(out_dir: Path, *, house_v2: bool = False) -> None:
    out_dir.mkdir(parents=True, exist_ok=True)
    scene = bpy.context.scene
    scene.render.engine = "BLENDER_EEVEE"
    scene.render.image_settings.file_format = "PNG"
    scene.render.resolution_x = 1280
    scene.render.resolution_y = 720
    scene.render.resolution_percentage = 100
    scene.view_settings.view_transform = "AgX" if "AgX" in [i.identifier for i in scene.view_settings.bl_rna.properties["view_transform"].enum_items] else "Standard"
    scene.view_settings.exposure = 0.0

    # World sky (bright tropical coastal overcast-sun daylight matching Trintsera QA)
    world = bpy.data.worlds.new("Coastal_Daylight")
    scene.world = world
    if world.node_tree is None:
        world.use_nodes = True
    nt = world.node_tree
    bg = nt.nodes.get("Background")
    if bg:
        bg.inputs["Color"].default_value = (0.64, 0.75, 0.86, 1.0)
        bg.inputs["Strength"].default_value = 0.78

    # Temporary render-only collection (sand ground + lights + camera)
    rcol = bpy.data.collections.new("_RenderSetup")
    scene.collection.children.link(rcol)

    # Sandy coastal ground plane at Z = -0.002 so porch/slab never z-fights
    bm_g = bmesh.new()
    v0 = bm_g.verts.new((-18, -18, -0.002))
    v1 = bm_g.verts.new((24, -18, -0.002))
    v2 = bm_g.verts.new((24, 24, -0.002))
    v3 = bm_g.verts.new((-18, 24, -0.002))
    bm_g.faces.new((v0, v1, v2, v3))
    m_g = bpy.data.meshes.new("_RenderGround")
    bm_g.to_mesh(m_g)
    bm_g.free()
    mat_g = bpy.data.materials.new("_SandGround")
    if mat_g.node_tree is None:
        mat_g.use_nodes = True
    bsdf_g = mat_g.node_tree.nodes["Principled BSDF"]
    bsdf_g.inputs["Base Color"].default_value = (0.43, 0.37, 0.28, 1.0)
    bsdf_g.inputs["Roughness"].default_value = 0.95
    m_g.materials.append(mat_g)
    obj_g = bpy.data.objects.new("_RenderGround", m_g)
    rcol.objects.link(obj_g)

    # Coastal Sun light (front-left high angle so exterior 3/4 and porch look great)
    sun_data = bpy.data.lights.new("Sun", type="SUN")
    sun_data.energy = 3.8
    sun_data.color = (1.0, 0.96, 0.89)
    sun_data.angle = math.radians(2.0)
    sun_obj = bpy.data.objects.new("Sun", sun_data)
    sun_obj.rotation_euler = Euler((math.radians(48), math.radians(-18), math.radians(-38)), "XYZ")
    rcol.objects.link(sun_obj)

    # Soft interior fill lights so Main Room, Bedroom, and CR interiors are clearly readable
    fill_specs = [
        ("Fill_Main", (1.85, 2.45, 2.30), 105.0, (1.0, 0.94, 0.84), 0.8),
        ("Fill_Kitchen", (1.35, 4.10, 2.18), 60.0, (1.0, 0.96, 0.90), 0.6),
        ("Fill_Bedroom", (4.70, 1.65, 2.22), 80.0, (1.0, 0.94, 0.85), 0.55),
        ("Fill_CR", (4.75, 4.10, 2.15), 70.0, (0.96, 0.98, 1.0), 0.5),
        ("Fill_Porch", (3.00, -1.00, 2.20), 42.0, (0.96, 0.98, 1.0), 0.8),
    ]
    for lname, loc, energy, color, radius in fill_specs:
        ld = bpy.data.lights.new(lname, type="POINT")
        ld.energy = energy
        ld.color = color
        ld.shadow_soft_size = radius
        lo = bpy.data.objects.new(lname, ld)
        lo.location = loc
        rcol.objects.link(lo)

    cam_data = bpy.data.cameras.new("VerifyCam")
    cam_obj = bpy.data.objects.new("VerifyCam", cam_data)
    rcol.objects.link(cam_obj)
    scene.camera = cam_obj

    roof_col = bpy.data.collections["Roof_Structure"]

    def set_roof_visible(visible: bool) -> None:
        roof_col.hide_render = not visible
        for o in roof_col.objects:
            o.hide_render = not visible

    if house_v2:
        set_roof_visible(True)
        views = (
            ("01_kitchen_fridge", (2.82, 2.77, 1.60), (2.70, 4.55, 1.02), 20),
            ("02_entry_altar", (2.00, 1.77, 1.60), (3.03, .37, 1.08), 21),
            ("03_floor_and_walls", (2.48, 1.50, 1.60), (.97, 3.48, .62), 20),
            ("04_family_picture", (2.45, 2.39, 1.60), (3.55, 2.48, 1.64), 37),
        )
        for name, eye, target, lens in views:
            cam_data.lens = lens
            cam_obj.location = eye
            point_camera_at(cam_obj, target)
            scene.render.filepath = str(out_dir / f"{name}.png")
            bpy.ops.render.render(write_still=True)
        return

    # 1. 01_exterior_34.png — Front-left 3/4 exterior view
    set_roof_visible(True)
    cam_data.type = "PERSP"
    cam_data.lens = 34.0
    cam_obj.location = Vector((-4.1, -5.6, 2.55))
    point_camera_at(cam_obj, (2.85, 1.35, 1.35))
    scene.render.resolution_x = 1280
    scene.render.resolution_y = 720
    scene.render.filepath = str(out_dir / "01_exterior_34.png")
    bpy.ops.render.render(write_still=True)

    # 2. 02_topdown_floorplan.png — Orthographic top-down with Roof_Structure hidden
    set_roof_visible(False)
    cam_data.type = "ORTHO"
    cam_data.ortho_scale = 8.4
    cam_obj.location = Vector((3.0, 1.75, 10.0))
    cam_obj.rotation_euler = Euler((0.0, 0.0, 0.0), "XYZ")
    scene.render.resolution_x = 1080
    scene.render.resolution_y = 1080
    scene.render.filepath = str(out_dir / "02_topdown_floorplan.png")
    bpy.ops.render.render(write_still=True)

    # 3. 03_interior_mainroom.png — First-person eye-level inside Main Room looking toward divider wall, rafters, CR door & Bedroom doorway
    set_roof_visible(True)
    cam_data.type = "PERSP"
    cam_data.lens = 18.0
    cam_obj.location = Vector((1.15, 2.20, 1.65))
    point_camera_at(cam_obj, (4.60, 2.65, 1.55))
    scene.render.resolution_x = 1280
    scene.render.resolution_y = 720
    scene.render.filepath = str(out_dir / "03_interior_mainroom.png")
    bpy.ops.render.render(write_still=True)

    # 4. 04_porch_doorway.png — First-person eye-level on porch looking straight through ajar front door
    set_roof_visible(True)
    cam_data.type = "PERSP"
    cam_data.lens = 20.0
    cam_obj.location = Vector((1.85, -1.35, 1.65))
    point_camera_at(cam_obj, (2.05, 3.20, 1.25))
    scene.render.resolution_x = 1280
    scene.render.resolution_y = 720
    scene.render.filepath = str(out_dir / "04_porch_doorway.png")
    bpy.ops.render.render(write_still=True)

    # 5. 05_bedroom_closeup.png — First-person eye-level standing at Bedroom doorway looking in at both beds & aisle
    set_roof_visible(True)
    cam_data.type = "PERSP"
    cam_data.lens = 20.0
    cam_obj.location = Vector((3.15, 1.61, 1.65))
    point_camera_at(cam_obj, (5.55, 1.68, 0.72))
    scene.render.resolution_x = 1280
    scene.render.resolution_y = 720
    scene.render.filepath = str(out_dir / "05_bedroom_closeup.png")
    bpy.ops.render.render(write_still=True)

    # 6. 06_exterior_front_right.png — Front-right 3/4 exterior view showing porch papag, bedroom shutter, and patched yero roof
    set_roof_visible(True)
    cam_data.type = "PERSP"
    cam_data.lens = 32.0
    cam_obj.location = Vector((10.5, -5.8, 2.70))
    point_camera_at(cam_obj, (3.2, 1.10, 1.25))
    scene.render.resolution_x = 1280
    scene.render.resolution_y = 720
    scene.render.filepath = str(out_dir / "06_exterior_front_right.png")
    bpy.ops.render.render(write_still=True)

    # 7. 07_kitchen_dining.png — First-person interior view across dining set, kitchen lababo, stove, shelves & water dispenser
    set_roof_visible(True)
    cam_data.type = "PERSP"
    cam_data.lens = 19.0
    cam_obj.location = Vector((2.85, 1.35, 1.58))
    point_camera_at(cam_obj, (1.05, 3.95, 1.05))
    scene.render.resolution_x = 1280
    scene.render.resolution_y = 720
    scene.render.filepath = str(out_dir / "07_kitchen_dining.png")
    bpy.ops.render.render(write_still=True)

    # 8. 08_cr_closeup.png — First-person view just inside CR doorway looking at toilet, water drum + tabo, faucet, shelf & basin
    set_roof_visible(True)
    cam_data.type = "PERSP"
    cam_data.lens = 18.0
    cam_obj.location = Vector((4.02, 3.84, 1.56))
    point_camera_at(cam_obj, (5.22, 4.24, 0.85))
    scene.render.resolution_x = 1280
    scene.render.resolution_y = 720
    scene.render.filepath = str(out_dir / "08_cr_closeup.png")
    bpy.ops.render.render(write_still=True)

    # 9. 09_sala_entry.png — First-person view from back of Main Room toward sala bench, fan, fishing corner, entry altar & front door
    set_roof_visible(True)
    cam_data.type = "PERSP"
    cam_data.lens = 19.0
    cam_obj.location = Vector((2.30, 3.80, 1.58))
    point_camera_at(cam_obj, (1.30, 0.55, 0.98))
    scene.render.resolution_x = 1280
    scene.render.resolution_y = 720
    scene.render.filepath = str(out_dir / "09_sala_entry.png")
    bpy.ops.render.render(write_still=True)

    print(f"[RENDER] Rendered 9 verification views into {out_dir}")


def main() -> None:
    clear_scene()
    cols = ensure_collections()
    mats = build_materials()

    build_exterior_shell(cols["Exterior_Shell"], mats)
    build_interior_partitions(cols["Interior_Partitions"], mats)
    build_roof_structure(cols["Roof_Structure"], mats)
    build_doors_and_windows(cols["Doors_Windows"], mats)
    build_builtins(cols["BuiltIns"], mats)
    build_interior_furniture(cols["Interior_Furniture"], mats)

    run_geometry_hygiene()
    resolve_coplanar_overlaps()
    stats = run_geometry_assertions()
    for name in ("TV_News", "TV_Weather"):
        bpy.data.objects[name].hide_set(True)
        bpy.data.objects[name].hide_render = True
    save_source_blend(SOURCE_BLEND)
    export_libgdx_g3dj(RUNTIME_DIR, asset_id="barangay-house")
    options = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    if "--house-v2-shots" in options:
        render_verification_views(REPO_ROOT / "build" / "house-v2-verify", house_v2=True)
    elif "--skip-renders" not in options:
        render_verification_views(RENDER_DIR)

    print("[DONE] Barangay house build + assertions + export complete:", json.dumps(stats))


if __name__ == "__main__":
    main()
