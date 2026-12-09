"""Generate tileable 1024x1024 PBR PNG texture sets for the coastal Filipino barangay house.

Tuned to match the Trintsera village creator aesthetic (sun-faded, salt- and rain-worn coastal
neutral grays, warm driftwood-taupe plywood, dark weathered timber, muted patched galvanized
yero with oxidized iron-oxide streaks, and warm dusty troweled interior cement).

Outputs per material slug under `assets/source/houses/barangay-house/textures/`:
  - `<slug>-color.png`   (sRGB 8-bit RGB diffuse/albedo)
  - `<slug>-surface.png` (linear 8-bit RGB: R=roughness, G=metallic, B=ambient occlusion)
  - `<slug>-normal.png`  (linear 8-bit RGB OpenGL tangent-space normal, +Y green)

Uses NumPy + Python stdlib only (runs under Blender's bundled Python or standalone Python with NumPy).
"""
from pathlib import Path
import math
import struct
import zlib
import numpy as np

SIZE = 1024


def write_png_rgb(path: Path, arr: np.ndarray) -> None:
    """Write HxWx3 uint8 array as a valid RGB PNG."""
    arr = np.ascontiguousarray(arr, dtype=np.uint8)
    h, w, c = arr.shape
    assert c == 3
    raw = b"".join(b"\x00" + arr[y].tobytes() for y in range(h))

    def chunk(kind: bytes, body: bytes) -> bytes:
        return (
            struct.pack(">I", len(body))
            + kind
            + body
            + struct.pack(">I", zlib.crc32(kind + body) & 0xFFFFFFFF)
        )

    data = b"\x89PNG\r\n\x1a\n"
    data += chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(raw, level=6))
    data += chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)


def tileable_value_noise(rng: np.random.Generator, nx: int, ny: int, size: int = SIZE) -> np.ndarray:
    """Smooth tileable 2D value noise in [0, 1]."""
    grid = rng.random((ny, nx), dtype=np.float32)
    y = np.arange(size, dtype=np.float32) * (ny / size)
    x = np.arange(size, dtype=np.float32) * (nx / size)
    iy0 = np.floor(y).astype(np.int32) % ny
    ix0 = np.floor(x).astype(np.int32) % nx
    iy1 = (iy0 + 1) % ny
    ix1 = (ix0 + 1) % nx
    fy = y - np.floor(y)
    fx = x - np.floor(x)
    fy = fy * fy * (3.0 - 2.0 * fy)
    fx = fx * fx * (3.0 - 2.0 * fx)

    v00 = grid[np.ix_(iy0, ix0)]
    v01 = grid[np.ix_(iy0, ix1)]
    v10 = grid[np.ix_(iy1, ix0)]
    v11 = grid[np.ix_(iy1, ix1)]
    top = v00 + (v01 - v00) * fx[None, :]
    bot = v10 + (v11 - v10) * fx[None, :]
    return top + (bot - top) * fy[:, None]


def fbm(rng: np.random.Generator, octaves: list[tuple[int, int, float]], size: int = SIZE) -> np.ndarray:
    acc = np.zeros((size, size), dtype=np.float32)
    total = 0.0
    for nx, ny, weight in octaves:
        acc += tileable_value_noise(rng, nx, ny, size) * weight
        total += weight
    return acc / max(total, 1e-6)


def height_to_normal(height: np.ndarray, strength: float = 2.0) -> np.ndarray:
    """Convert tileable heightfield in [0, 1] to OpenGL tangent-space normal RGB uint8 (+X right, +Y up)."""
    dx = (np.roll(height, -1, axis=1) - np.roll(height, 1, axis=1)) * 0.5 * strength
    dy = (np.roll(height, -1, axis=0) - np.roll(height, 1, axis=0)) * 0.5 * strength
    # Image row 0 is top (V=1 in OpenGL/Blender), so +Y in tangent space points toward -row.
    nx = -dx
    ny = dy
    nz = np.ones_like(height, dtype=np.float32)
    inv = 1.0 / np.sqrt(nx * nx + ny * ny + nz * nz)
    rgb = np.stack([(nx * inv) * 0.5 + 0.5, (ny * inv) * 0.5 + 0.5, (nz * inv) * 0.5 + 0.5], axis=-1)
    return np.clip(np.round(rgb * 255.0), 0, 255).astype(np.uint8)


def pack_surface(rough: np.ndarray, metal: np.ndarray, ao: np.ndarray) -> np.ndarray:
    rgb = np.stack([np.clip(rough, 0.0, 1.0), np.clip(metal, 0.0, 1.0), np.clip(ao, 0.0, 1.0)], axis=-1)
    return np.clip(np.round(rgb * 255.0), 0, 255).astype(np.uint8)


def to_u8_color(rgb: np.ndarray) -> np.ndarray:
    return np.clip(np.round(rgb * 255.0), 0, 255).astype(np.uint8)


def gen_ext_chb(rng: np.random.Generator):
    """Trintsera-style weathered concrete hollow blocks (CHB): soft, fine mortar joints, porous aggregate, subtle dampness."""
    yy, xx = np.mgrid[0:SIZE, 0:SIZE]
    # 4 blocks wide x 8 courses high => 256x128 px per block (40cm x 20cm at 1.6m tile)
    bw, bh = SIZE // 4, SIZE // 8
    course = yy // bh
    by = yy % bh
    shifted_x = (xx + (course % 2) * (bw // 2)) % SIZE
    bx = shifted_x % bw
    col = (shifted_x // bw) % 4

    # Subtle per-block tone variation (matches Trintsera store_sari & house_masonry subtlety)
    block_tone = rng.uniform(-0.042, 0.042, size=(8, 4)).astype(np.float32)
    bshade = block_tone[course % 8, col]

    # Fine, softly hand-troweled recessed mortar joints (NOT thick stark cartoon grid lines)
    wobble = (fbm(rng, [(16, 16, 0.55), (48, 48, 0.45)]) - 0.5) * 4.5
    dist_y = np.minimum(by, bh - by).astype(np.float32) + wobble * 0.5
    dist_x = np.minimum(bx, bw - bx).astype(np.float32) + wobble * 0.5
    edge = np.minimum(dist_x, dist_y)
    mortar_mask = np.clip((4.6 - edge) / 3.4, 0.0, 1.0)
    # Soft slight mortar squeeze highlight lip next to joint
    lip_mask = np.clip((7.5 - np.abs(edge - 6.0)) / 5.0, 0.0, 1.0) * (1.0 - mortar_mask)

    macro = fbm(rng, [(3, 3, 0.50), (8, 8, 0.30), (20, 20, 0.20)])
    pores = fbm(rng, [(40, 40, 0.35), (110, 110, 0.35), (260, 260, 0.30)])
    fine_grit = fbm(rng, [(180, 180, 0.50), (380, 380, 0.50)])
    damp_clouds = fbm(rng, [(4, 3, 0.55), (12, 8, 0.30), (30, 18, 0.15)])
    damp = np.clip((damp_clouds - 0.48) * 1.9, 0.0, 0.50)

    # Warm-neutral Trintsera CHB gray (#828078 anchor)
    base_gray = 0.515 + bshade + (macro - 0.5) * 0.11 + (pores - 0.5) * 0.095 + (fine_grit - 0.5) * 0.055 + lip_mask * 0.015
    r = base_gray * 1.015
    g = base_gray * 1.000
    b = base_gray * 0.945

    # Subdued warm-brownish coastal humidity/silt staining (never bright green)
    r = r * (1.0 - damp * 0.34) + 0.29 * (damp * 0.34)
    g = g * (1.0 - damp * 0.34) + 0.28 * (damp * 0.34)
    b = b * (1.0 - damp * 0.38) + 0.24 * (damp * 0.38)

    # Soft medium-dark mortar (#616059) so blocks read realistically, not outlined in black
    mr = 0.385 + (pores - 0.5) * 0.065
    mg = 0.378 + (pores - 0.5) * 0.065
    mb = 0.352 + (pores - 0.5) * 0.058
    r = r * (1.0 - mortar_mask * 0.85) + mr * (mortar_mask * 0.85)
    g = g * (1.0 - mortar_mask * 0.85) + mg * (mortar_mask * 0.85)
    b = b * (1.0 - mortar_mask * 0.85) + mb * (mortar_mask * 0.85)

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.72 - mortar_mask * 0.34 + (pores - 0.5) * 0.22 + (fine_grit - 0.5) * 0.12, 0.0, 1.0)
    normal = height_to_normal(height, strength=3.4)
    rough = 0.90 + (pores - 0.5) * 0.07 + mortar_mask * 0.04
    metal = np.zeros_like(rough)
    ao = np.clip(0.97 - mortar_mask * 0.26 - (0.5 - pores) * 0.12 - damp * 0.08, 0.58, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_ext_plywood_weathered(rng: np.random.Generator):
    """Trintsera-style sun-bleached, rain-mottled weathered coastal plywood siding (matches store_sari upper wall)."""
    yy, xx = np.mgrid[0:SIZE, 0:SIZE]
    # 4 vertical sheet/board panels per tile with delicate seams
    pw = SIZE // 4
    px = xx % pw
    board_id = (xx // pw) % 4
    board_shift = rng.uniform(-0.028, 0.028, size=4).astype(np.float32)[board_id]
    seam_dist = np.minimum(px, pw - px).astype(np.float32)
    seam = np.clip((3.2 - seam_dist) / 3.2, 0.0, 1.0)

    # Subtle weathered wood fiber grain + organic broad rain/damp cloud mottling (signature Trintsera wall patina)
    grain_long = fbm(rng, [(48, 3, 0.42), (128, 6, 0.33), (280, 16, 0.25)])
    grain_fine = fbm(rng, [(200, 14, 0.55), (384, 32, 0.45)])
    clouds = fbm(rng, [(3, 3, 0.50), (7, 6, 0.30), (18, 14, 0.20)])
    rain_streaks = fbm(rng, [(14, 2, 0.55), (36, 4, 0.30), (84, 8, 0.15)])
    bleach = fbm(rng, [(4, 4, 0.60), (12, 10, 0.40)])

    grain = (grain_long - 0.5) * 0.105 + (grain_fine - 0.5) * 0.045

    # Warm dusty coastal driftwood-taupe base (#958C7C)
    r = 0.585 + board_shift + grain
    g = 0.548 + board_shift * 0.94 + grain * 0.92
    b = 0.484 + board_shift * 0.85 + grain * 0.84

    # Soft organic rain/humidity cloud darkening (matching store_sari's weathered upper wall)
    cloud_dark = np.clip((clouds - 0.44) * 1.65, 0.0, 0.52)
    streak_dark = np.clip((rain_streaks - 0.50) * 1.4, 0.0, 0.35)
    weather = np.clip(cloud_dark * 0.68 + streak_dark * 0.32, 0.0, 0.55)
    r = r * (1.0 - weather * 0.32) + 0.38 * (weather * 0.32)
    g = g * (1.0 - weather * 0.32) + 0.36 * (weather * 0.32)
    b = b * (1.0 - weather * 0.34) + 0.32 * (weather * 0.34)

    # Subtle salt-bleach pale highlights
    silver = np.clip((bleach - 0.55) * 1.6, 0.0, 0.28)
    r = r * (1.0 - silver) + 0.64 * silver
    g = g * (1.0 - silver) + 0.61 * silver
    b = b * (1.0 - silver) + 0.55 * silver

    # Delicate panel joint darkening
    r *= (1.0 - seam * 0.22)
    g *= (1.0 - seam * 0.22)
    b *= (1.0 - seam * 0.22)

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.58 + grain * 0.70 - seam * 0.26, 0.0, 1.0)
    normal = height_to_normal(height, strength=2.4)
    rough = 0.86 + (clouds - 0.5) * 0.08 + seam * 0.04
    metal = np.zeros_like(rough)
    ao = np.clip(0.96 - seam * 0.24 - weather * 0.14 - (0.5 - grain_fine) * 0.06, 0.58, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_ext_yero_rusty(rng: np.random.Generator):
    """Trintsera-style patched/mismatched weathered galvanized yero with oxidized zinc, umber-rust streaks & fasteners.

    4 distinct sheet-width bands across U so staggered roof panels naturally mix oxidized
    rust-streaked sheets with duller replacement galvanized zinc sheets (just like store_sari & house_raised_a).
    """
    yy, xx = np.mgrid[0:SIZE, 0:SIZE]
    # 4 vertical sheet bands across X (256 px each)
    band_w = SIZE // 4
    band_id = (xx // band_w) % 4
    bx = xx % band_w
    lap_dist = np.minimum(bx, band_w - bx).astype(np.float32)
    lap_seam = np.clip((3.5 - lap_dist) / 3.5, 0.0, 1.0)

    # Corrugation micro-shading (48 ribs across 1024px => 12 ribs per sheet band)
    rib = np.sin(xx * (2.0 * np.pi * 48.0 / SIZE)) * 0.5 + 0.5

    macro = fbm(rng, [(4, 3, 0.45), (10, 8, 0.35), (24, 18, 0.20)])
    streaks = fbm(rng, [(28, 3, 0.52), (68, 6, 0.32), (140, 14, 0.16)])
    speck = fbm(rng, [(64, 64, 0.50), (192, 192, 0.50)])
    grime = fbm(rng, [(6, 6, 0.55), (18, 16, 0.45)])

    # Per-band aging & rustiness profile:
    # Band 0: oxidized dark zinc + moderate umber rust
    # Band 1: weathered mid-gray zinc + organic rust streaks
    # Band 2: newer dull galvanized replacement sheet (cool gray-zinc, light aging)
    # Band 3: older heavily weathered brownish-gray sheet + stronger rust blooms
    zinc_luma = np.select(
        [band_id == 0, band_id == 1, band_id == 2, band_id == 3],
        [0.40, 0.45, 0.49, 0.41],
    ).astype(np.float32)
    rust_bias = np.select(
        [band_id == 0, band_id == 1, band_id == 2, band_id == 3],
        [0.10, 0.02, -0.15, 0.15],
    ).astype(np.float32)
    brown_tint = np.select(
        [band_id == 0, band_id == 1, band_id == 2, band_id == 3],
        [0.35, 0.15, 0.05, 0.45],
    ).astype(np.float32)

    # Fastener rows along purlin intervals (4 horizontal rows per tile) + short downward rust runoff trails
    row_y = (yy + 64) % (SIZE // 4)
    fast_x = (xx + 16) % (SIZE // 16)
    d_fast = np.sqrt((row_y.astype(np.float32) - 18.0) ** 2 + (fast_x.astype(np.float32) - 16.0) ** 2)
    fastener_dot = np.clip((3.8 - d_fast) / 2.2, 0.0, 1.0)
    # Faint vertical runoff below each fastener
    runoff_y = np.clip((row_y.astype(np.float32) - 18.0) / 95.0, 0.0, 1.0)
    runoff_active = ((row_y >= 18) & (row_y <= 115)).astype(np.float32) * (1.0 - runoff_y) ** 1.7
    runoff_x = np.exp(-((fast_x.astype(np.float32) - 16.0) / 7.0) ** 2)
    fastener_runoff = runoff_active * runoff_x * (0.45 + 0.55 * streaks)

    # Muted, grounded coastal rust mask (earthy umber / iron-oxide, NEVER neon orange)
    rust_field = macro * 0.50 + streaks * 0.36 + speck * 0.14 + rust_bias + lap_seam * 0.12 + fastener_runoff * 0.35
    rust_mask = np.clip((rust_field - 0.50) * 3.1, 0.0, 0.88)
    deep_rust = np.clip((rust_field - 0.64) * 4.2, 0.0, 1.0)

    # Dull weathered galvanized zinc (#747776 to #5D5751)
    zv = zinc_luma + (speck - 0.5) * 0.09 + (rib - 0.5) * 0.055 - (grime - 0.5) * 0.08
    zr = zv * (0.98 + 0.08 * brown_tint)
    zg = zv * (1.00 - 0.01 * brown_tint)
    zb = zv * (1.01 - 0.11 * brown_tint)

    # Earthy coastal iron-oxide rust (#76432B mid rust -> #4D281A dark runoff rust)
    rr = 0.455 * (1.0 - deep_rust) + 0.295 * deep_rust + (speck - 0.5) * 0.07
    rg = 0.265 * (1.0 - deep_rust) + 0.165 * deep_rust + (speck - 0.5) * 0.045
    rb = 0.175 * (1.0 - deep_rust) + 0.115 * deep_rust + (speck - 0.5) * 0.032

    r = zr * (1.0 - rust_mask) + rr * rust_mask
    g = zg * (1.0 - rust_mask) + rg * rust_mask
    b = zb * (1.0 - rust_mask) + rb * rust_mask

    # Dark lap-seam shadow & dark steel fastener heads (#32302E)
    r = r * (1.0 - lap_seam * 0.32) * (1.0 - fastener_dot * 0.60) + 0.195 * (fastener_dot * 0.60)
    g = g * (1.0 - lap_seam * 0.32) * (1.0 - fastener_dot * 0.60) + 0.188 * (fastener_dot * 0.60)
    b = b * (1.0 - lap_seam * 0.32) * (1.0 - fastener_dot * 0.60) + 0.180 * (fastener_dot * 0.60)

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(
        0.55 + (rib - 0.5) * 0.12 + (speck - 0.5) * 0.18 * (0.35 + rust_mask) - lap_seam * 0.25 + fastener_dot * 0.22,
        0.0,
        1.0,
    )
    normal = height_to_normal(height, strength=2.6)
    rough = 0.66 * (1.0 - rust_mask) + 0.92 * rust_mask + (speck - 0.5) * 0.06
    metal = 0.36 * (1.0 - rust_mask) + 0.04 * rust_mask
    ao = np.clip(0.96 - deep_rust * 0.22 - lap_seam * 0.28 - (0.5 - rib) * 0.09, 0.55, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_int_cement_bare(rng: np.random.Generator):
    """Limewash over troweled coastal plaster with a worn, darker skirting band."""
    broad = fbm(rng, [(5, 5, .55), (13, 14, .30), (29, 25, .15)])
    trowel = fbm(rng, [(10, 27, .54), (25, 53, .30), (59, 111, .16)])
    grit = fbm(rng, [(82, 91, .43), (191, 217, .34), (385, 396, .23)])
    y, x = np.mgrid[0:SIZE, 0:SIZE] / SIZE
    above_floor = (1 - y) % 1
    damp = np.clip(1 - above_floor / (.22 + .15 * broad), 0, 1) * (.22 + .78 * broad)
    skirting = np.clip((.063 - above_floor) * SIZE / 3 + .5, 0, 1)
    crack = np.zeros_like(broad)
    for cx, cy, length, slant in ((.16, .36, .22, .24), (.54, .68, .19, -.38), (.88, .82, .28, .35)):
        dy = y - cy
        trace = cx + slant * dy + .006 * np.sin(53 * dy) + .003 * np.sin(155 * dy)
        taper = np.clip(1 - np.abs(dy) / (length / 2), 0, 1)
        crack = np.maximum(crack, np.clip(1 - 440 * np.abs(x - trace), 0, 1) * taper)

    base = .69 + .14 * (broad - .5) + .095 * (trowel - .5) + .08 * (grit - .5)
    base -= .125 * damp + .081 * skirting + .13 * crack
    color = to_u8_color(np.stack([base * 1.035, base, base * .902], axis=-1))
    height = .29 * trowel + .13 * broad + .19 * grit - .12 * crack + .04 * skirting
    rough = .77 + .15 * (grit - .5) + .15 * damp + .08 * crack
    ao = .98 - .20 * crack - .095 * (1 - grit) - .08 * damp
    return color, pack_surface(rough, np.zeros_like(rough), ao), height_to_normal(height, 2.4)


def gen_int_terrazzo_tile(rng: np.random.Generator):
    """Four 40 cm tiles per 1.6 m repeat, cast with contrasting stone chips."""
    tile_px = SIZE // 4
    y, x = np.mgrid[0:SIZE, 0:SIZE]
    large = fbm(rng, [(5, 5, .56), (17, 12, .29), (46, 49, .15)])
    grit = fbm(rng, [(110, 104, .45), (265, 259, .35), (451, 439, .20)])
    edge = np.minimum.reduce([x % tile_px, (-x) % tile_px, y % tile_px, (-y) % tile_px])
    grout = np.clip((2.7 + large - edge) / 3.2, 0, 1)
    tones = rng.uniform(-.065, .065, (4, 4))[y // tile_px, x // tile_px]

    # Exposed mineral chips, in three size bands. The same chips drive color and relief.
    chips = np.zeros((SIZE, SIZE), dtype=np.float32)
    for radius, density in ((1, .029), (2, .007), (3, .002)):
        seeds = rng.random((SIZE, SIZE))
        seeds = np.where(seeds < density, rng.uniform(.35, 1, seeds.shape), 0)
        for dy in range(-radius, radius + 1):
            for dx in range(-radius, radius + 1):
                if abs(dx) + abs(dy) <= radius:
                    np.maximum(chips, np.roll(seeds, (dy, dx), axis=(0, 1)), out=chips)
    wear = np.clip((large - .43) * 2.5, 0, 1) * (1 - grout)
    scuff = np.clip((fbm(rng, [(31, 4, .66), (89, 9, .34)]) - .69) * 2.8, 0, 1) * wear
    base = .57 + tones + .105 * (large - .5) + .095 * (grit - .5)
    base += .10 * wear - .13 * scuff - .21 * grout
    base += chips * np.where(grit > .48, .105, -.175) * (1 - grout)
    color = to_u8_color(np.stack([base * 1.045, base, base * .879], axis=-1))
    height = .20 * grit + .08 * large + .04 * chips - .22 * grout - .045 * scuff
    rough = .77 - .19 * wear + .18 * grout + .10 * (grit - .5) + .08 * scuff
    ao = .99 - .23 * grout - .07 * (1 - grit) - .025 * scuff
    return color, pack_surface(rough, np.zeros_like(rough), ao), height_to_normal(height, 2.7)


def gen_ext_concrete_slab(rng: np.random.Generator):
    """Darker earthy weathered exterior concrete for slab edge, porch step, and porch post footings (matches store_sari)."""
    broad = fbm(rng, [(4, 4, 0.52), (12, 12, 0.30), (30, 30, 0.18)])
    grit = fbm(rng, [(64, 64, 0.45), (180, 180, 0.35), (380, 380, 0.20)])
    silt = fbm(rng, [(5, 4, 0.60), (16, 12, 0.40)])

    # Earthy weathered gray-brown (#625D54)
    base = 0.382 + (broad - 0.5) * 0.125 + (grit - 0.5) * 0.07 - (silt - 0.5) * 0.075
    r = base * 1.038
    g = base * 1.000
    b = base * 0.908

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.50 + (broad - 0.5) * 0.24 + (grit - 0.5) * 0.26, 0.0, 1.0)
    normal = height_to_normal(height, strength=2.8)
    rough = 0.92 + (grit - 0.5) * 0.06
    metal = np.zeros_like(rough)
    ao = np.clip(0.92 - (0.5 - grit) * 0.12 - (0.5 - broad) * 0.10, 0.68, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_int_plywood_raw(rng: np.random.Generator):
    """Lauan plywood with vertical veneer grain, staggered seam wear and small knots."""
    yy, xx = np.mgrid[0:SIZE, 0:SIZE] / SIZE
    px = (xx * 2) % 1
    seam = np.clip((.006 - np.minimum(px, 1 - px)) / .006, 0, 1)
    sheet_shift = np.where(xx < .5, -.027, .025)
    stain = fbm(rng, [(4, 4, .53), (9, 13, .27), (24, 37, .20)])

    drift = .013 * np.sin(yy * math.tau) + .004 * np.sin(yy * 3 * math.tau)
    knot_core = np.zeros_like(xx)
    for cx, cy, width in ((.18, .27, .023), (.35, .65, .018), (.68, .56, .025), (.88, .21, .015)):
        dx, dy = xx - cx, yy - cy
        radius = (dx / width) ** 2 + (dy / (3 * width)) ** 2
        drift += .022 * np.tanh(dx * 52) * np.exp(-radius / 2)
        knot_core += np.exp(-1.8 * radius) * (.78 + .22 * np.cos(radius * 17))
    sample_x = np.round((xx + drift) * SIZE).astype(int) % SIZE
    grain = fbm(rng, [(43, 4, .44), (123, 11, .35), (261, 21, .21)])
    grain = grain[(yy * SIZE).astype(int), sample_x]
    fiber = fbm(rng, [(145, 27, .61), (389, 58, .39)])
    tone = .16 * (grain - .5) + .07 * (fiber - .5) + .115 * (stain - .5)
    tone += sheet_shift - .14 * knot_core - .13 * seam
    color = to_u8_color(np.stack([.615 + tone, .495 + .91 * tone, .363 + .79 * tone], axis=-1))
    height = .24 * grain + .09 * fiber - .13 * seam - .07 * knot_core
    rough = .74 + .17 * (grain - .5) + .08 * (fiber - .5) + .18 * seam + .10 * knot_core
    ao = .98 - .25 * seam - .16 * knot_core - .055 * (1 - grain)
    return color, pack_surface(rough, np.zeros_like(rough), ao), height_to_normal(height, 2.2)


def gen_wood_framing(rng: np.random.Generator):
    """Trintsera-signature rain-aged dark coastal timber for posts, framing, rafters, fascia & furniture."""
    grain = fbm(rng, [(64, 4, 0.46), (160, 8, 0.34), (320, 18, 0.20)])
    broad = fbm(rng, [(6, 3, 0.58), (18, 6, 0.42)])
    grit = fbm(rng, [(110, 24, 0.55), (260, 56, 0.45)])
    salt_age = fbm(rng, [(8, 4, 0.60), (22, 10, 0.40)])

    v = (grain - 0.5) * 0.145 + (broad - 0.5) * 0.085 + (grit - 0.5) * 0.045
    # Grounded warm-dark weathered coastal timber (#614E3B — matches Trintsera store_sari & house_raised_a framing)
    r = 0.382 + v
    g = 0.308 + v * 0.86
    b = 0.236 + v * 0.72

    # Subtle salt-silvered dry fibers
    silver = np.clip((salt_age - 0.58) * 1.25, 0.0, 0.16)
    r = r * (1.0 - silver) + 0.44 * silver
    g = g * (1.0 - silver) + 0.41 * silver
    b = b * (1.0 - silver) + 0.37 * silver

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.54 + (grain - 0.5) * 0.42 + (grit - 0.5) * 0.16, 0.0, 1.0)
    normal = height_to_normal(height, strength=3.0)
    rough = 0.88 + (grain - 0.5) * 0.07
    metal = np.zeros_like(rough)
    ao = np.clip(0.92 + (grain - 0.5) * 0.16, 0.68, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_roof_weights(rng: np.random.Generator):
    """Weathered dark charcoal rubber tire with dusty coastal grit and subtle tread relief."""
    yy, xx = np.mgrid[0:SIZE, 0:SIZE]
    macro = fbm(rng, [(6, 6, 0.5), (16, 16, 0.3), (40, 40, 0.2)])
    grit = fbm(rng, [(72, 72, 0.5), (200, 200, 0.35), (360, 360, 0.15)])
    tread = np.sin(yy * (2.0 * np.pi * 24.0 / SIZE) + np.sin(xx * (2.0 * np.pi * 6.0 / SIZE)) * 1.4) * 0.5 + 0.5

    base = 0.165 + (macro - 0.5) * 0.065 + (grit - 0.5) * 0.045 + (tread - 0.5) * 0.025
    # Subtle dusty gray-brown salt film on tire surface
    dust = np.clip((macro - 0.55) * 1.6, 0.0, 0.22)
    r = base * 1.01 + dust * 0.12
    g = base * 1.00 + dust * 0.115
    b = base * 0.99 + dust * 0.10

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.50 + (tread - 0.5) * 0.24 + (grit - 0.5) * 0.26, 0.0, 1.0)
    normal = height_to_normal(height, strength=3.2)
    rough = 0.89 + (grit - 0.5) * 0.07
    metal = np.zeros_like(rough)
    ao = np.clip(0.88 + (tread - 0.5) * 0.14 + (macro - 0.5) * 0.12, 0.62, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_roof_stone(rng: np.random.Generator):
    """Trintsera-matched mottled coastal ballast rock (#63675F anchor with pale limestone speckles)."""
    macro = fbm(rng, [(4, 4, 0.45), (12, 12, 0.35), (32, 32, 0.20)])
    crags = fbm(rng, [(24, 24, 0.45), (72, 72, 0.35), (180, 180, 0.20)])
    grit = fbm(rng, [(140, 140, 0.50), (340, 340, 0.50)])

    v = (macro - 0.5) * 0.18 + (crags - 0.5) * 0.11 + (grit - 0.5) * 0.06
    r = 0.395 + v
    g = 0.402 + v * 0.98
    b = 0.372 + v * 0.92

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.50 + (macro - 0.5) * 0.35 + (crags - 0.5) * 0.32 + (grit - 0.5) * 0.18, 0.0, 1.0)
    normal = height_to_normal(height, strength=4.0)
    rough = 0.92 + (grit - 0.5) * 0.06
    metal = np.zeros_like(rough)
    ao = np.clip(0.90 + (crags - 0.5) * 0.20, 0.60, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_woven_fabric(
    rng: np.random.Generator,
    base_rgb: tuple[float, float, float],
    weave_freq: int = 128,
    stripe_color: tuple[float, float, float] | None = None,
):
    """Generate muted coastal cotton/linen fabric texture for beds, blankets, and pillows."""
    yy, xx = np.mgrid[0:SIZE, 0:SIZE]
    warp = np.sin(xx * (2.0 * np.pi * weave_freq / SIZE)) * 0.5 + 0.5
    weft = np.sin(yy * (2.0 * np.pi * weave_freq / SIZE)) * 0.5 + 0.5
    weave = (warp * 0.5 + weft * 0.5) - 0.5

    fold = fbm(rng, [(3, 4, 0.55), (8, 10, 0.30), (20, 24, 0.15)])
    fine = fbm(rng, [(96, 96, 0.55), (256, 256, 0.45)])

    v = (fold - 0.5) * 0.115 + weave * 0.030 + (fine - 0.5) * 0.035
    r = np.full((SIZE, SIZE), base_rgb[0], dtype=np.float32) + v
    g = np.full((SIZE, SIZE), base_rgb[1], dtype=np.float32) + v * 0.96
    b = np.full((SIZE, SIZE), base_rgb[2], dtype=np.float32) + v * 0.92

    if stripe_color is not None:
        # Soft washed coastal stripe/plaid accent (organic, never loud)
        sx = np.clip(np.sin(xx * (2.0 * np.pi * 6.0 / SIZE)) * 2.8 - 2.1, 0.0, 1.0)
        sy = np.clip(np.sin(yy * (2.0 * np.pi * 6.0 / SIZE)) * 2.8 - 2.3, 0.0, 1.0)
        pat = np.clip(sx * 0.22 + sy * 0.15, 0.0, 0.28)
        r = r * (1.0 - pat) + stripe_color[0] * pat
        g = g * (1.0 - pat) + stripe_color[1] * pat
        b = b * (1.0 - pat) + stripe_color[2] * pat

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.50 + (fold - 0.5) * 0.28 + weave * 0.18, 0.0, 1.0)
    normal = height_to_normal(height, strength=1.5)
    rough = 0.91 + (fine - 0.5) * 0.06
    metal = np.zeros_like(rough)
    ao = np.clip(0.95 + (fold - 0.5) * 0.12 - np.abs(weave) * 0.04, 0.78, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_bed_mattress(rng: np.random.Generator):
    """Muted warm sand-tan woven mattress ticking / banig foam (matches FamilyHome foam palette)."""
    return gen_woven_fabric(rng, (0.64, 0.60, 0.49), weave_freq=144, stripe_color=(0.54, 0.50, 0.40))


def gen_bed_blanket_parents(rng: np.random.Generator):
    """Faded coastal seafoam-teal cotton blanket (matches FamilyHome sheet & Trintsera coastal green)."""
    return gen_woven_fabric(rng, (0.37, 0.48, 0.45), weave_freq=112, stripe_color=(0.52, 0.59, 0.55))


def gen_bed_blanket_boys(rng: np.random.Generator):
    """Sun-washed muted slate-blue coastal blanket for the boys' bed."""
    return gen_woven_fabric(rng, (0.36, 0.44, 0.49), weave_freq=112, stripe_color=(0.56, 0.54, 0.47))


def gen_bed_pillow(rng: np.random.Generator):
    """Soft warm faded cream cotton pillowcase (matches FamilyHome pillow palette)."""
    return gen_woven_fabric(rng, (0.79, 0.74, 0.64), weave_freq=160, stripe_color=None)


def gen_metal_hardware(rng: np.random.Generator):
    """Dark weathered galvanized iron for door hinges, lababo faucet spigot, and drain grate."""
    macro = fbm(rng, [(6, 6, 0.5), (18, 18, 0.3), (48, 48, 0.2)])
    grit = fbm(rng, [(80, 80, 0.5), (220, 220, 0.5)])
    rust = np.clip((macro - 0.58) * 3.0, 0.0, 0.45)

    v = 0.29 + (macro - 0.5) * 0.08 + (grit - 0.5) * 0.05
    r = v * (1.0 - rust) + 0.36 * rust
    g = v * (1.0 - rust) + 0.21 * rust
    b = v * 1.03 * (1.0 - rust) + 0.14 * rust

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.50 + (grit - 0.5) * 0.24 + rust * 0.15, 0.0, 1.0)
    normal = height_to_normal(height, strength=2.2)
    rough = 0.52 * (1.0 - rust) + 0.88 * rust + (grit - 0.5) * 0.06
    metal = 0.74 * (1.0 - rust) + 0.10 * rust
    ao = np.clip(0.92 + (macro - 0.5) * 0.12, 0.72, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_ceramic_enamel(rng: np.random.Generator):
    """Warm off-white coastal ceramic & enamelware for CR toilet, plates, bowls, mugs, and bulb globe."""
    broad = fbm(rng, [(4, 4, 0.55), (12, 12, 0.30), (30, 30, 0.15)])
    fine = fbm(rng, [(80, 80, 0.55), (220, 220, 0.45)])
    speck = fbm(rng, [(160, 160, 0.50), (360, 360, 0.50)])

    v = (broad - 0.5) * 0.055 + (fine - 0.5) * 0.025 + (speck - 0.5) * 0.015
    # Warm aged enamel cream (#D4CEBF — grounded, never sterile blinding white)
    r = 0.832 + v
    g = 0.808 + v * 0.98
    b = 0.748 + v * 0.94

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.50 + (broad - 0.5) * 0.10 + (fine - 0.5) * 0.08, 0.0, 1.0)
    normal = height_to_normal(height, strength=0.8)
    rough = 0.36 + (broad - 0.5) * 0.09 + (fine - 0.5) * 0.05
    metal = np.zeros_like(rough)
    ao = np.clip(0.97 + (broad - 0.5) * 0.05, 0.86, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_plastic_coastal_blue(rng: np.random.Generator):
    """Sun-faded coastal utility blue plastic for CR water drum, 5-gal water jug, basin, and LPG tank."""
    broad = fbm(rng, [(4, 4, 0.52), (14, 14, 0.32), (36, 36, 0.16)])
    scuff = fbm(rng, [(48, 12, 0.50), (140, 32, 0.30), (260, 120, 0.20)])
    fine = fbm(rng, [(140, 140, 0.55), (320, 320, 0.45)])

    fade = np.clip((broad - 0.48) * 1.4, 0.0, 0.25)
    v = (broad - 0.5) * 0.075 + (scuff - 0.5) * 0.045 + (fine - 0.5) * 0.022
    # Muted salt-faded marine utility blue (#3E6C7E)
    r = 0.242 + v * 0.85 + fade * 0.14
    g = 0.422 + v * 0.95 + fade * 0.12
    b = 0.494 + v * 1.00 + fade * 0.10

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.50 + (scuff - 0.5) * 0.18 + (fine - 0.5) * 0.10, 0.0, 1.0)
    normal = height_to_normal(height, strength=1.2)
    rough = 0.46 + (scuff - 0.5) * 0.12 + fade * 0.16
    metal = np.zeros_like(rough)
    ao = np.clip(0.94 + (broad - 0.5) * 0.08, 0.80, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_terracotta_accent(rng: np.random.Generator):
    """Warm coastal terracotta / ochre clay & weathered utility accent (pots, tabo dipper, calendar header)."""
    broad = fbm(rng, [(4, 4, 0.50), (14, 14, 0.32), (38, 38, 0.18)])
    grit = fbm(rng, [(72, 72, 0.48), (190, 190, 0.34), (360, 360, 0.18)])
    salt = np.clip((fbm(rng, [(6, 6, 0.60), (18, 18, 0.40)]) - 0.58) * 1.8, 0.0, 0.22)

    v = (broad - 0.5) * 0.10 + (grit - 0.5) * 0.065
    # Grounded warm clay terracotta (#A46243)
    r = (0.642 + v) * (1.0 - salt) + 0.72 * salt
    g = (0.386 + v * 0.82) * (1.0 - salt) + 0.64 * salt
    b = (0.264 + v * 0.70) * (1.0 - salt) + 0.54 * salt

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.50 + (broad - 0.5) * 0.22 + (grit - 0.5) * 0.26, 0.0, 1.0)
    normal = height_to_normal(height, strength=2.4)
    rough = 0.76 + (grit - 0.5) * 0.09 + salt * 0.10
    metal = np.zeros_like(rough)
    ao = np.clip(0.93 + (broad - 0.5) * 0.10 - (0.5 - grit) * 0.08, 0.72, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_foliage_coastal(rng: np.random.Generator):
    """Muted tropical coastal leaf green for potted porch & tabletop plants."""
    yy, xx = np.mgrid[0:SIZE, 0:SIZE]
    vein = np.sin(xx * (2.0 * np.pi * 18.0 / SIZE) + np.sin(yy * (2.0 * np.pi * 4.0 / SIZE)) * 1.2) * 0.5 + 0.5
    broad = fbm(rng, [(4, 4, 0.55), (14, 14, 0.30), (36, 36, 0.15)])
    fine = fbm(rng, [(96, 96, 0.55), (240, 240, 0.45)])

    v = (broad - 0.5) * 0.11 + (vein - 0.5) * 0.04 + (fine - 0.5) * 0.035
    # Grounded tropical olive-leaf green (#465C3A — organic, never neon)
    r = 0.275 + v * 0.88
    g = 0.362 + v * 1.02
    b = 0.228 + v * 0.75

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.50 + (vein - 0.5) * 0.28 + (fine - 0.5) * 0.14, 0.0, 1.0)
    normal = height_to_normal(height, strength=2.0)
    rough = 0.74 + (broad - 0.5) * 0.10
    metal = np.zeros_like(rough)
    ao = np.clip(0.92 + (broad - 0.5) * 0.12, 0.72, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_stainless_pot(rng: np.random.Generator):
    """Brushed weathered aluminum & stainless steel for kaldero pots, kettle, thermos, and fixtures."""
    brush = fbm(rng, [(12, 180, 0.50), (36, 360, 0.35), (96, 96, 0.15)])
    broad = fbm(rng, [(4, 4, 0.55), (14, 14, 0.45)])
    scuff = fbm(rng, [(48, 48, 0.50), (140, 140, 0.50)])

    v = (broad - 0.5) * 0.08 + (brush - 0.5) * 0.055 + (scuff - 0.5) * 0.04
    # Brushed dull aluminum (#9A9C97)
    r = 0.605 + v
    g = 0.612 + v
    b = 0.594 + v * 0.96

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.50 + (brush - 0.5) * 0.22 + (scuff - 0.5) * 0.12, 0.0, 1.0)
    normal = height_to_normal(height, strength=1.5)
    rough = 0.34 + (broad - 0.5) * 0.12 + (scuff - 0.5) * 0.08
    metal = np.full_like(rough, 0.80) - np.clip((scuff - 0.60) * 0.4, 0.0, 0.18)
    ao = np.clip(0.95 + (broad - 0.5) * 0.08, 0.80, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_screen_dark(rng: np.random.Generator):
    """Dark satin charcoal bakelite / TV screen / cast-iron stove grate / shaded water surface."""
    broad = fbm(rng, [(4, 4, 0.55), (14, 14, 0.30), (36, 36, 0.15)])
    fine = fbm(rng, [(96, 96, 0.55), (240, 240, 0.45)])

    v = (broad - 0.5) * 0.045 + (fine - 0.5) * 0.022
    # Deep cool charcoal-slate (#1D242C)
    r = 0.114 + v * 0.90
    g = 0.142 + v * 0.95
    b = 0.172 + v * 1.02

    color = to_u8_color(np.stack([r, g, b], axis=-1))
    height = np.clip(0.50 + (fine - 0.5) * 0.10, 0.0, 1.0)
    normal = height_to_normal(height, strength=0.7)
    rough = 0.26 + (broad - 0.5) * 0.08
    metal = np.full_like(rough, 0.10)
    ao = np.clip(0.95 + (broad - 0.5) * 0.06, 0.84, 1.0)
    return color, pack_surface(rough, metal, ao), normal


def gen_home_decals(rng: np.random.Generator):
    import make_decals
    return make_decals.gen_home_decals(rng, height_to_normal, pack_surface, to_u8_color)


def gen_wall_prints(rng: np.random.Generator):
    import make_decals
    return make_decals.gen_wall_prints(rng, height_to_normal, pack_surface, to_u8_color)


def gen_banig_weave(rng: np.random.Generator):
    import make_decals
    return make_decals.gen_banig_weave(rng, SIZE, fbm, height_to_normal, pack_surface, to_u8_color)


GENERATORS = {
    "ext-chb-weathered": (101, gen_ext_chb),
    "ext-plywood-weathered": (202, gen_ext_plywood_weathered),
    "ext-yero-rusty": (303, gen_ext_yero_rusty),
    "int-cement-bare": (404, gen_int_cement_bare),
    "int-terrazzo-tile": (2303, gen_int_terrazzo_tile),
    "int-plywood-raw": (505, gen_int_plywood_raw),
    "wood-framing": (606, gen_wood_framing),
    "roof-weights": (707, gen_roof_weights),
    "ext-concrete-slab": (808, gen_ext_concrete_slab),
    "roof-stone": (909, gen_roof_stone),
    "bed-mattress": (1010, gen_bed_mattress),
    "bed-blanket-parents": (1111, gen_bed_blanket_parents),
    "bed-blanket-boys": (1212, gen_bed_blanket_boys),
    "bed-pillow": (1313, gen_bed_pillow),
    "metal-hardware": (1414, gen_metal_hardware),
    "ceramic-enamel": (1515, gen_ceramic_enamel),
    "plastic-coastal-blue": (1616, gen_plastic_coastal_blue),
    "terracotta-accent": (1717, gen_terracotta_accent),
    "foliage-coastal": (1818, gen_foliage_coastal),
    "stainless-pot": (1919, gen_stainless_pot),
    "screen-dark": (2020, gen_screen_dark),
    "home-decals": (2121, gen_home_decals),
    "banig-weave": (2222, gen_banig_weave),
    "wall-prints": (2424, gen_wall_prints),
}


def generate_all(output_dir: Path) -> None:
    output_dir.mkdir(parents=True, exist_ok=True)
    for slug, (seed, fn) in GENERATORS.items():
        rng = np.random.default_rng(seed)
        color, surface, normal = fn(rng)
        write_png_rgb(output_dir / f"{slug}-color.png", color)
        write_png_rgb(output_dir / f"{slug}-surface.png", surface)
        write_png_rgb(output_dir / f"{slug}-normal.png", normal)
    print(f"Generated {len(GENERATORS)} PBR texture sets in {output_dir}")


if __name__ == "__main__":
    default_dir = Path(__file__).resolve().parents[1] / "textures"
    generate_all(default_dir)
