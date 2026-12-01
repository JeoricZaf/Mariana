"""Generate high-resolution illustrated Decal & Print Atlas (2048x2048) and woven Banig PBR set (1024x1024).

Uses NumPy + Python stdlib only (no Pillow required), matching make_textures.py so it runs cleanly
inside Blender's bundled Python or standalone Python.

Atlas Layout for `home-decals` (4x4 grid of 512x512 tiles, row 0 = top of PNG / Blender V 0.75..1.00):
  Row 0: (0,0) family_portrait   (1,0) coastal_seascape  (2,0) last_supper_altar  (3,0) calendar_nov
  Row 1: (0,1) wall_clock        (1,1) tv_screen         (2,1) radio_front        (3,1) stove_top_panel
  Row 2: (0,2) tide_chart_poster (1,2) rice_sack_print   (2,2) diploma_cert       (3,2) pantry_labels (4 bands)
  Row 3: (0,3) book_notebook     (1,3) mirror_glass      (2,3) welcome_plaque     (3,3) kids_sea_drawing
"""
from __future__ import annotations

import math
import numpy as np

ATLAS_SIZE = 2048
CELL = 512

# Compact 5x7 uppercase + digit + punctuation bitmap font (each char = 7 rows of 5 bits)
FONT_5X7: dict[str, tuple[str, ...]] = {
    "A": ("01110", "10001", "10001", "11111", "10001", "10001", "10001"),
    "B": ("11110", "10001", "10001", "11110", "10001", "10001", "11110"),
    "C": ("01110", "10001", "10000", "10000", "10000", "10001", "01110"),
    "D": ("11100", "10010", "10001", "10001", "10001", "10010", "11100"),
    "E": ("11111", "10000", "10000", "11110", "10000", "10000", "11111"),
    "F": ("11111", "10000", "10000", "11110", "10000", "10000", "10000"),
    "G": ("01110", "10001", "10000", "10111", "10001", "10001", "01110"),
    "H": ("10001", "10001", "10001", "11111", "10001", "10001", "10001"),
    "I": ("01110", "00100", "00100", "00100", "00100", "00100", "01110"),
    "J": ("00111", "00010", "00010", "00010", "10010", "10010", "01100"),
    "K": ("10001", "10010", "10100", "11000", "10100", "10010", "10001"),
    "L": ("10000", "10000", "10000", "10000", "10000", "10000", "11111"),
    "M": ("10001", "11011", "10101", "10101", "10001", "10001", "10001"),
    "N": ("10001", "11001", "10101", "10011", "10001", "10001", "10001"),
    "O": ("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
    "P": ("11110", "10001", "10001", "11110", "10000", "10000", "10000"),
    "Q": ("01110", "10001", "10001", "10001", "10101", "10010", "01101"),
    "R": ("11110", "10001", "10001", "11110", "10100", "10010", "10001"),
    "S": ("01111", "10000", "10000", "01110", "00001", "00001", "11110"),
    "T": ("11111", "00100", "00100", "00100", "00100", "00100", "00100"),
    "U": ("10001", "10001", "10001", "10001", "10001", "10001", "01110"),
    "V": ("10001", "10001", "10001", "10001", "10001", "01010", "00100"),
    "W": ("10001", "10001", "10001", "10101", "10101", "11011", "10001"),
    "X": ("10001", "10001", "01010", "00100", "01010", "10001", "10001"),
    "Y": ("10001", "10001", "01010", "00100", "00100", "00100", "00100"),
    "Z": ("11111", "00001", "00010", "00100", "01000", "10000", "11111"),
    "0": ("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    "1": ("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    "2": ("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
    "3": ("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    "4": ("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    "5": ("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    "6": ("01110", "10000", "11110", "10001", "10001", "10001", "01110"),
    "7": ("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    "8": ("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    "9": ("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
    "-": ("00000", "00000", "00000", "11111", "00000", "00000", "00000"),
    "+": ("00000", "00100", "00100", "11111", "00100", "00100", "00000"),
    ".": ("00000", "00000", "00000", "00000", "00000", "01100", "01100"),
    ":": ("00000", "01100", "01100", "00000", "01100", "01100", "00000"),
    "/": ("00001", "00010", "00010", "00100", "01000", "01000", "10000"),
    "&": ("01100", "10010", "10100", "01000", "10101", "10010", "01101"),
    "!": ("00100", "00100", "00100", "00100", "00100", "00000", "00100"),
    " ": ("00000", "00000", "00000", "00000", "00000", "00000", "00000"),
}


def _make_canvas(size: int = CELL, bg=(0.90, 0.87, 0.80), rough=0.72, metal=0.0, height=0.50):
    c = np.empty((size, size, 3), dtype=np.float32)
    c[..., 0], c[..., 1], c[..., 2] = bg
    r = np.full((size, size), rough, dtype=np.float32)
    m = np.full((size, size), metal, dtype=np.float32)
    h = np.full((size, size), height, dtype=np.float32)
    ao = np.ones((size, size), dtype=np.float32)
    return c, r, m, h, ao


def _blend(dst: np.ndarray, val, mask: np.ndarray):
    a = np.clip(mask, 0.0, 1.0)
    if dst.ndim == 3:
        col = np.asarray(val, dtype=np.float32)
        dst[:] = dst * (1.0 - a[..., None]) + col * a[..., None]
    else:
        dst[:] = dst * (1.0 - a) + float(val) * a


def _rect(c, x0, y0, x1, y1, col, alpha=1.0, h=None, hv=None, r=None, rv=None, m=None, mv=None):
    H, W = c.shape[:2]
    ix0, ix1 = max(0, int(round(x0))), min(W, int(round(x1)))
    iy0, iy1 = max(0, int(round(y0))), min(H, int(round(y1)))
    if ix1 <= ix0 or iy1 <= iy0:
        return
    if alpha >= 0.999:
        c[iy0:iy1, ix0:ix1] = col
        if h is not None and hv is not None:
            h[iy0:iy1, ix0:ix1] = hv
        if r is not None and rv is not None:
            r[iy0:iy1, ix0:ix1] = rv
        if m is not None and mv is not None:
            m[iy0:iy1, ix0:ix1] = mv
    else:
        c[iy0:iy1, ix0:ix1] = c[iy0:iy1, ix0:ix1] * (1.0 - alpha) + np.asarray(col, dtype=np.float32) * alpha
        if h is not None and hv is not None:
            h[iy0:iy1, ix0:ix1] = h[iy0:iy1, ix0:ix1] * (1.0 - alpha) + hv * alpha
        if r is not None and rv is not None:
            r[iy0:iy1, ix0:ix1] = r[iy0:iy1, ix0:ix1] * (1.0 - alpha) + rv * alpha
        if m is not None and mv is not None:
            m[iy0:iy1, ix0:ix1] = m[iy0:iy1, ix0:ix1] * (1.0 - alpha) + mv * alpha


def _border(c, x0, y0, x1, y1, t, col, h=None, hv=None):
    _rect(c, x0, y0, x1, y0 + t, col, h=h, hv=hv)
    _rect(c, x0, y1 - t, x1, y1, col, h=h, hv=hv)
    _rect(c, x0, y0, x0 + t, y1, col, h=h, hv=hv)
    _rect(c, x1 - t, y0, x1, y1, col, h=h, hv=hv)


def _ellipse(c, yy, xx, cx, cy, rx, ry, col, alpha=1.0, aa=1.5, h=None, hv=None, r=None, rv=None, m=None, mv=None):
    d = np.sqrt(((xx - cx) / max(rx, 1e-4)) ** 2 + ((yy - cy) / max(ry, 1e-4)) ** 2)
    mask = np.clip((1.0 - d) * (min(rx, ry) / aa) + 0.5, 0.0, 1.0) * alpha
    _blend(c, col, mask)
    if h is not None and hv is not None:
        _blend(h, hv, mask)
    if r is not None and rv is not None:
        _blend(r, rv, mask)
    if m is not None and mv is not None:
        _blend(m, mv, mask)


def _ring(c, yy, xx, cx, cy, r_in, r_out, col, alpha=1.0, aa=1.5, h=None, hv=None, r=None, rv=None, m=None, mv=None):
    d = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2)
    m_out = np.clip((r_out - d) / aa + 0.5, 0.0, 1.0)
    m_in = np.clip((d - r_in) / aa + 0.5, 0.0, 1.0)
    mask = m_out * m_in * alpha
    _blend(c, col, mask)
    if h is not None and hv is not None:
        _blend(h, hv, mask)
    if r is not None and rv is not None:
        _blend(r, rv, mask)
    if m is not None and mv is not None:
        _blend(m, mv, mask)


def _line(c, yy, xx, x0, y0, x1, y1, width, col, alpha=1.0, h=None, hv=None):
    dx, dy = x1 - x0, y1 - y0
    l2 = dx * dx + dy * dy + 1e-6
    t = np.clip(((xx - x0) * dx + (yy - y0) * dy) / l2, 0.0, 1.0)
    px = x0 + t * dx
    py = y0 + t * dy
    dist = np.sqrt((xx - px) ** 2 + (yy - py) ** 2)
    mask = np.clip((width * 0.5 - dist) / 1.2 + 0.5, 0.0, 1.0) * alpha
    _blend(c, col, mask)
    if h is not None and hv is not None:
        _blend(h, hv, mask)


def _poly(c, yy, xx, pts, col, alpha=1.0, h=None, hv=None):
    """Fill convex or simple polygon via vectorized ray-casting."""
    n = len(pts)
    inside = np.zeros(yy.shape, dtype=bool)
    x_arr = [p[0] for p in pts]
    y_arr = [p[1] for p in pts]
    j = n - 1
    for i in range(n):
        yi, yj = y_arr[i], y_arr[j]
        xi, xj = x_arr[i], x_arr[j]
        cond = ((yi > yy) != (yj > yy)) & (xx < (xj - xi) * (yy - yi) / ((yj - yi) + 1e-9) + xi)
        inside ^= cond
        j = i
    mask = inside.astype(np.float32) * alpha
    _blend(c, col, mask)
    if h is not None and hv is not None:
        _blend(h, hv, mask)


def _draw_text(
    c: np.ndarray,
    text: str,
    x: float,
    y: float,
    scale: int,
    col: tuple[float, float, float],
    center: bool = False,
    spacing: int = 1,
    alpha: float = 1.0,
    h: np.ndarray | None = None,
    hv: float | None = None,
) -> None:
    text = text.upper()
    step = (5 + spacing) * scale
    total_w = max(0, len(text) * step - spacing * scale)
    sx = int(round(x - total_w * 0.5)) if center else int(round(x))
    sy = int(round(y))
    for ch in text:
        glyph = FONT_5X7.get(ch, FONT_5X7[" "])
        for ry, row in enumerate(glyph):
            for rx, bit in enumerate(row):
                if bit == "1":
                    _rect(
                        c,
                        sx + rx * scale,
                        sy + ry * scale,
                        sx + (rx + 1) * scale,
                        sy + (ry + 1) * scale,
                        col,
                        alpha=alpha,
                        h=h,
                        hv=hv,
                    )
        sx += step


def _add_paper_grain(rng: np.random.Generator, c, h, strength=0.025):
    H, W = c.shape[:2]
    g = rng.normal(0.0, strength, size=(H, W)).astype(np.float32)
    c[:] = np.clip(c + g[..., None], 0.0, 1.0)
    h[:] = np.clip(h + g * 1.4, 0.0, 1.0)


# ---------------------------------------------------------------------------
# 16 Individual 512x512 Decal Tiles
# ---------------------------------------------------------------------------
def _tile_family_portrait(rng, yy, xx):
    """(0,0) Warm vintage coastal Filipino family portrait by a bangka and Trintsera bay."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.90, 0.87, 0.79), rough=0.45)
    # Archival cream mat border -> inner photo area (32..480)
    px0, py0, px1, py1 = 36, 36, 476, 476
    # Warm sunlit coastal sky gradient
    t_sky = np.clip((yy - py0) / 220.0, 0.0, 1.0)
    sky_r = 0.78 + 0.14 * t_sky
    sky_g = 0.74 + 0.08 * t_sky
    sky_b = 0.65 - 0.06 * t_sky
    in_photo = (xx >= px0) & (xx < px1) & (yy >= py0) & (yy < py1)
    c[in_photo, 0] = sky_r[in_photo]
    c[in_photo, 1] = sky_g[in_photo]
    c[in_photo, 2] = sky_b[in_photo]
    # Distant Leyte hills
    hill_y = 218.0 - 24.0 * np.exp(-((xx - 165.0) / 90.0) ** 2) - 18.0 * np.exp(-((xx - 355.0) / 110.0) ** 2)
    _blend(c, (0.43, 0.47, 0.46), (in_photo & (yy >= hill_y) & (yy < 240)).astype(np.float32))
    # Shimmering coastal sea
    sea = in_photo & (yy >= 232) & (yy < 330)
    wave = 0.03 * np.sin(xx * 0.08 + yy * 0.25)
    c[sea, 0] = np.clip(0.32 + wave[sea], 0, 1)
    c[sea, 1] = np.clip(0.46 + wave[sea], 0, 1)
    c[sea, 2] = np.clip(0.49 + wave[sea], 0, 1)
    # Sandy shore foreground
    shore = in_photo & (yy >= 325)
    c[shore] = (0.68, 0.62, 0.51)
    # Wooden bangka silhouette behind family on left
    _poly(c, yy, xx, [(56, 310), (220, 314), (206, 336), (76, 334)], (0.34, 0.28, 0.22))
    _line(c, yy, xx, 52, 306, 130, 326, 4.0, (0.45, 0.37, 0.29))
    # Overhanging palm fronds top-right
    for ang, ln in ((2.4, 150), (2.7, 135), (2.95, 115), (2.15, 125)):
        _line(c, yy, xx, 474, 48, 474 + math.cos(ang) * ln, 48 + math.sin(ang) * ln, 8.0, (0.25, 0.34, 0.22))
    # Family of 4 standing together (warm vintage sepia-tinted tones):
    # Father (tall, left-center, striped coastal shirt)
    _ellipse(c, yy, xx, 178, 395, 44, 92, (0.30, 0.41, 0.48))
    for sy in range(320, 465, 16):
        _rect(c, 138, sy, 218, sy + 5, (0.82, 0.78, 0.70), alpha=0.55)
    _ellipse(c, yy, xx, 178, 266, 26, 32, (0.64, 0.46, 0.35))  # face
    _ellipse(c, yy, xx, 178, 245, 27, 15, (0.17, 0.14, 0.12))  # hair
    # Mother (right-center, warm terracotta-ochre floral dress)
    _ellipse(c, yy, xx, 302, 405, 42, 86, (0.64, 0.36, 0.28))
    _ellipse(c, yy, xx, 302, 282, 23, 29, (0.68, 0.50, 0.39))  # face
    _ellipse(c, yy, xx, 302, 268, 29, 26, (0.16, 0.13, 0.12), alpha=0.85)
    _ellipse(c, yy, xx, 302, 286, 21, 25, (0.68, 0.50, 0.39))  # face over hair
    # Older boy (center-left front, blue tee)
    _ellipse(c, yy, xx, 236, 432, 30, 62, (0.31, 0.48, 0.58))
    _ellipse(c, yy, xx, 236, 344, 20, 24, (0.67, 0.49, 0.38))
    _ellipse(c, yy, xx, 236, 328, 21, 11, (0.16, 0.13, 0.12))
    # Younger boy (center-right front, sage shirt)
    _ellipse(c, yy, xx, 368, 444, 26, 52, (0.44, 0.55, 0.44))
    _ellipse(c, yy, xx, 368, 368, 18, 21, (0.68, 0.51, 0.40))
    _ellipse(c, yy, xx, 368, 354, 19, 10, (0.17, 0.14, 0.12))
    # Warm vintage sepia photo wash + subtle corner vignette
    dist_c = np.sqrt(((xx - 256) / 235.0) ** 2 + ((yy - 256) / 235.0) ** 2)
    vig = np.clip(1.0 - 0.22 * (dist_c ** 2), 0.72, 1.0)
    c[in_photo] = np.clip(c[in_photo] * vig[in_photo, None] * np.array([1.03, 0.99, 0.91]), 0, 1)
    # Re-stamp clean crisp archival cream mat border + inner bevel line
    _border(c, 0, 0, CELL, CELL, 36, (0.91, 0.88, 0.81), h=h, hv=0.58)
    _border(c, 34, 34, 478, 478, 3, (0.62, 0.56, 0.47), h=h, hv=0.42)
    r[in_photo] = 0.26  # satin photo glass sheen
    _add_paper_grain(rng, c, h, 0.018)
    return c, r, m, h, ao


def _tile_coastal_seascape(rng, yy, xx):
    """(1,0) Painted Trintsera golden-dusk seascape with bangka & coconut palms."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.88, 0.85, 0.78), rough=0.62)
    px0, py0, px1, py1 = 28, 28, 484, 484
    in_p = (xx >= px0) & (xx < px1) & (yy >= py0) & (yy < py1)
    # Layered dusk sunset sky (slate-blue top -> dusty coral -> golden horizon)
    ty = np.clip((yy - py0) / 255.0, 0.0, 1.0)
    sr = 0.24 + 0.58 * (ty ** 1.1) + 0.10 * np.sin(ty * math.pi)
    sg = 0.34 + 0.34 * (ty ** 1.2) + 0.08 * np.sin(ty * math.pi)
    sb = 0.48 + 0.04 * (1.0 - ty) - 0.14 * (ty ** 2)
    c[in_p, 0] = np.clip(sr[in_p], 0, 1)
    c[in_p, 1] = np.clip(sg[in_p], 0, 1)
    c[in_p, 2] = np.clip(sb[in_p], 0, 1)
    # Glowing low sun + soft halo
    _ellipse(c, yy, xx, 285, 250, 74, 74, (0.95, 0.76, 0.46), alpha=0.35)
    _ellipse(c, yy, xx, 285, 250, 32, 32, (0.98, 0.88, 0.64), alpha=0.95)
    # Soft painted dusk cloud streaks
    for cx, cy, rx, ry, col in (
        (145, 118, 92, 16, (0.85, 0.60, 0.46)),
        (365, 140, 82, 14, (0.88, 0.65, 0.48)),
        (230, 175, 110, 12, (0.92, 0.72, 0.50)),
    ):
        _ellipse(c, yy, xx, cx, cy, rx, ry, col, alpha=0.55)
    # Distant Leyte island headland silhouettes
    h1 = 278.0 - 48.0 * np.exp(-((xx - 120.0) / 88.0) ** 2) - 26.0 * np.exp(-((xx - 210.0) / 60.0) ** 2)
    h2 = 282.0 - 34.0 * np.exp(-((xx - 418.0) / 80.0) ** 2)
    _blend(c, (0.22, 0.25, 0.32), (in_p & (yy >= h1) & (yy < 285)).astype(np.float32))
    _blend(c, (0.28, 0.29, 0.34), (in_p & (yy >= h2) & (yy < 285)).astype(np.float32))
    # Deep teal-indigo bay water with golden sun reflection ripples
    water = in_p & (yy >= 280)
    wt = np.clip((yy - 280.0) / 204.0, 0.0, 1.0)
    rip = np.sin(yy * 0.55 + np.sin(xx * 0.04) * 3.0) * 0.5 + 0.5
    sun_col = np.exp(-((xx - 285.0) / (28.0 + 48.0 * wt)) ** 2) * (0.45 + 0.55 * rip)
    c[water, 0] = np.clip(0.14 + 0.08 * (1 - wt[water]) + 0.76 * sun_col[water], 0, 1)
    c[water, 1] = np.clip(0.29 + 0.10 * (1 - wt[water]) + 0.52 * sun_col[water], 0, 1)
    c[water, 2] = np.clip(0.36 + 0.08 * (1 - wt[water]) + 0.14 * sun_col[water], 0, 1)
    # Outrigger bangka silhouette in mid-ground
    _poly(c, yy, xx, [(165, 355), (332, 358), (310, 380), (190, 378)], (0.11, 0.11, 0.13))
    _line(c, yy, xx, 130, 372, 365, 376, 4.0, (0.14, 0.13, 0.14))  # bamboo katig outrigger
    _ellipse(c, yy, xx, 245, 340, 12, 18, (0.12, 0.11, 0.13))  # fisherman torso
    _ellipse(c, yy, xx, 245, 319, 8, 8, (0.12, 0.11, 0.13))    # head
    _poly(c, yy, xx, [(230, 316), (260, 316), (245, 306)], (0.16, 0.14, 0.12))  # salakot hat
    # Framing foreground coconut palm trunk & fronds on left
    _line(c, yy, xx, 48, 482, 86, 175, 16.0, (0.13, 0.11, 0.10))
    for ang, ln in ((-0.45, 130), (-0.05, 145), (0.35, 125), (-0.95, 110), (2.75, 95), (2.35, 90)):
        _line(c, yy, xx, 86, 175, 86 + math.cos(ang) * ln, 175 + math.sin(ang) * ln, 9.0, (0.13, 0.18, 0.13))
    # Subtle canvas weave normal + cream painted border
    weave = (np.sin(xx * 1.1) * np.sin(yy * 1.1)) * 0.03
    h[in_p] = np.clip(0.50 + weave[in_p], 0, 1)
    _border(c, 0, 0, CELL, CELL, 28, (0.90, 0.86, 0.78), h=h, hv=0.58)
    _border(c, 26, 26, 486, 486, 3, (0.52, 0.44, 0.34), h=h, hv=0.40)
    _add_paper_grain(rng, c, h, 0.022)
    return c, r, m, h, ao


def _tile_last_supper_altar(rng, yy, xx):
    """(2,0) Traditional gilded Filipino Catholic home devotion print (Sacred Heart / Holy Cross)."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.24, 0.16, 0.11), rough=0.42)
    # Ornate gilded inner arch background (warm candlelit ochre-gold)
    _rect(c, 26, 26, 486, 486, (0.76, 0.62, 0.34), r=r, rv=0.35, m=m, mv=0.35, h=h, hv=0.60)
    _rect(c, 42, 42, 470, 470, (0.28, 0.20, 0.14), r=r, rv=0.55, m=m, mv=0.05, h=h, hv=0.46)
    # Radiant sunburst rays behind central figure
    ang = np.arctan2(yy - 210.0, xx - 256.0)
    dist = np.sqrt((xx - 256.0) ** 2 + (yy - 210.0) ** 2)
    rays = (np.sin(ang * 24.0) * 0.5 + 0.5) * np.exp(-dist / 175.0)
    in_art = (xx >= 48) & (xx < 464) & (yy >= 48) & (yy < 464)
    c[in_art, 0] = np.clip(0.32 + 0.58 * rays[in_art], 0, 1)
    c[in_art, 1] = np.clip(0.24 + 0.48 * rays[in_art], 0, 1)
    c[in_art, 2] = np.clip(0.16 + 0.22 * rays[in_art], 0, 1)
    # Golden halo ring
    _ellipse(c, yy, xx, 256, 178, 72, 72, (0.92, 0.78, 0.42), alpha=0.88, m=m, mv=0.45, h=h, hv=0.58)
    _ring(c, yy, xx, 256, 178, 56, 68, (0.78, 0.58, 0.24), alpha=0.95)
    # Reverent robed figure (ivory inner robe + deep crimson & cobalt-navy mantle)
    _poly(c, yy, xx, [(140, 464), (372, 464), (336, 275), (176, 275)], (0.86, 0.81, 0.71))
    _poly(c, yy, xx, [(136, 464), (242, 464), (222, 278), (174, 286)], (0.62, 0.19, 0.17))
    _poly(c, yy, xx, [(270, 464), (376, 464), (338, 286), (290, 278)], (0.18, 0.28, 0.44))
    # Head & hair silhouette
    _ellipse(c, yy, xx, 256, 198, 44, 52, (0.28, 0.18, 0.12))
    _ellipse(c, yy, xx, 256, 192, 30, 38, (0.78, 0.62, 0.49))
    _ellipse(c, yy, xx, 256, 218, 22, 16, (0.30, 0.20, 0.14), alpha=0.75)
    # Sacred Heart emblem in center chest with tiny golden cross above
    _ellipse(c, yy, xx, 256, 336, 24, 28, (0.76, 0.18, 0.16), h=h, hv=0.60)
    _rect(c, 251, 286, 261, 316, (0.94, 0.80, 0.36), m=m, mv=0.55)
    _rect(c, 241, 294, 271, 303, (0.94, 0.80, 0.36), m=m, mv=0.55)
    # Ornate gold corner flourishes & border
    _border(c, 26, 26, 486, 486, 10, (0.82, 0.68, 0.36), h=h, hv=0.64)
    _border(c, 42, 42, 470, 470, 4, (0.86, 0.72, 0.40), h=h, hv=0.60)
    for cx, cy in ((56, 56), (456, 56), (56, 456), (456, 456)):
        _ellipse(c, yy, xx, cx, cy, 12, 12, (0.86, 0.72, 0.40), m=m, mv=0.45)
    _add_paper_grain(rng, c, h, 0.018)
    return c, r, m, h, ao


def _tile_calendar_nov(rng, yy, xx):
    """(3,0) Authentic Filipino wall calendar: TRINTSERA HARBOR SUPPLY - NOV 2026."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.94, 0.91, 0.84), rough=0.78)
    # Top terracotta-red header banner
    _rect(c, 16, 16, 496, 146, (0.66, 0.23, 0.17), h=h, hv=0.53)
    _rect(c, 16, 142, 496, 152, (0.19, 0.31, 0.42))
    # Tiny cream hanging hole at top center
    _ellipse(c, yy, xx, 256, 30, 8, 8, (0.28, 0.24, 0.20), h=h, hv=0.30)
    _draw_text(c, "TRINTSERA HARBOR", 256, 52, 4, (0.96, 0.93, 0.85), center=True)
    _draw_text(c, "BOAT & FISHING SUPPLY", 256, 94, 2, (0.94, 0.84, 0.66), center=True)
    # Month title bar
    _draw_text(c, "NOVEMBER 2026", 256, 166, 4, (0.16, 0.22, 0.28), center=True)
    # Weekday strip
    _rect(c, 28, 206, 484, 238, (0.22, 0.33, 0.43))
    days = ["S", "M", "T", "W", "T", "F", "S"]
    col_w = (484 - 28) / 7.0
    for i, d in enumerate(days):
        col = (0.96, 0.56, 0.48) if i == 0 else (0.95, 0.93, 0.88)
        _draw_text(c, d, 28 + (i + 0.5) * col_w, 212, 3, col, center=True)
    # Calendar grid (Nov 2026 starts on Sunday!)
    row_h = 44.0
    for row in range(5):
        y_top = 242 + row * row_h
        _rect(c, 28, y_top, 484, y_top + 2, (0.76, 0.72, 0.65))
        for col in range(7):
            day_num = row * 7 + col + 1
            if day_num > 30:
                continue
            cx = 28 + (col + 0.5) * col_w
            cy = y_top + 11
            tcol = (0.70, 0.20, 0.16) if col == 0 else (0.18, 0.20, 0.22)
            _draw_text(c, str(day_num), cx, cy, 3, tcol, center=True)
            # Hand-circled fiesta / spring tide date (Nov 15)
            if day_num == 15:
                _ring(c, yy, xx, cx, cy + 10, 17, 21, (0.76, 0.18, 0.14), alpha=0.92)
    for col in range(8):
        gx = 28 + col * col_w
        _rect(c, gx, 238, gx + 2, 462, (0.76, 0.72, 0.65))
    _rect(c, 28, 462, 484, 464, (0.76, 0.72, 0.65))
    _draw_text(c, "SOUTHERN LEYTE", 256, 476, 2, (0.45, 0.42, 0.37), center=True)
    _border(c, 8, 8, 504, 504, 4, (0.80, 0.76, 0.68))
    _add_paper_grain(rng, c, h, 0.020)
    return c, r, m, h, ao


def _tile_wall_clock(rng, yy, xx):
    """(0,1) Crisp vintage cream round wall clock dial with numerals, ticks & hands."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.94, 0.91, 0.83), rough=0.38)
    cx, cy = 256.0, 256.0
    # Subtle radial warm paper tone
    dist = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2)
    tint = np.clip(dist / 256.0, 0.0, 1.0)
    c[..., 0] = 0.95 - 0.06 * tint
    c[..., 1] = 0.92 - 0.07 * tint
    c[..., 2] = 0.84 - 0.08 * tint
    # Outer dark bezel ring & inner delicate chapter ring
    _ring(c, yy, xx, cx, cy, 224, 248, (0.28, 0.22, 0.17), h=h, hv=0.64)
    _ring(c, yy, xx, cx, cy, 206, 211, (0.32, 0.28, 0.24))
    # 60 minute ticks + 12 bold hour ticks
    for i in range(60):
        ang = math.radians(i * 6.0 - 90.0)
        r0 = 186.0 if i % 5 == 0 else 196.0
        w = 5.5 if i % 5 == 0 else 2.2
        _line(c, yy, xx, cx + math.cos(ang) * r0, cy + math.sin(ang) * r0,
              cx + math.cos(ang) * 207.0, cy + math.sin(ang) * 207.0, w, (0.16, 0.15, 0.14))
    # Numerals 1..12 around face
    for hr in range(1, 13):
        ang = math.radians(hr * 30.0 - 90.0)
        nr = 152.0
        nx = cx + math.cos(ang) * nr
        ny = cy + math.sin(ang) * nr - 14
        sc = 5 if hr in (12, 3, 6, 9) else 4
        _draw_text(c, str(hr), nx, ny, sc, (0.14, 0.14, 0.14), center=True)
    _draw_text(c, "TRINTSERA", cx, 168, 2, (0.42, 0.38, 0.33), center=True)
    # Clock hands set to 4:10 (warm late-afternoon homecoming!)
    _line(c, yy, xx, cx, cy, cx + 82, cy + 54, 11.0, (0.14, 0.13, 0.13), h=h, hv=0.62)   # hour hand
    _line(c, yy, xx, cx, cy, cx + 124, cy - 72, 7.5, (0.16, 0.15, 0.15), h=h, hv=0.64)   # minute hand
    _line(c, yy, xx, cx - 28, cy + 20, cx + 108, cy - 122, 3.0, (0.72, 0.20, 0.16), h=h, hv=0.66)  # red second hand
    _ellipse(c, yy, xx, cx, cy, 13, 13, (0.74, 0.60, 0.30), m=m, mv=0.65, h=h, hv=0.70)
    # Subtle glass sheen across clock dial
    sheen = np.exp(-(((xx - yy + 90.0) / 70.0) ** 2)) * (dist < 224) * 0.10
    c[:] = np.clip(c + sheen[..., None], 0.0, 1.0)
    r[dist < 224] = 0.22
    return c, r, m, h, ao


def _tile_tv_screen(rng, yy, xx):
    """(1,1) Glossy dark TV screen showing muted evening coastal sea/weather broadcast."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.09, 0.12, 0.16), rough=0.14, metal=0.08)
    # Subtle studio dark-blue screen background
    _rect(c, 22, 24, 490, 444, (0.12, 0.19, 0.28), r=r, rv=0.14)
    # Stylized coastal weather map (Visayas / Leyte sea contour)
    _ellipse(c, yy, xx, 240, 215, 175, 120, (0.15, 0.28, 0.40))
    # Landmass blobs (Leyte, Bohol, Cebu silhouettes)
    _poly(c, yy, xx, [(270, 115), (332, 130), (350, 245), (318, 305), (272, 265)], (0.36, 0.50, 0.34))
    _poly(c, yy, xx, [(145, 245), (235, 232), (242, 298), (160, 308)], (0.38, 0.51, 0.36))
    _poly(c, yy, xx, [(102, 122), (162, 110), (138, 222), (96, 205)], (0.35, 0.48, 0.34))
    # Weather swirl / wind arrow & bright golden sun icon top-right
    _ring(c, yy, xx, 305, 240, 12, 17, (0.94, 0.74, 0.30))
    _ellipse(c, yy, xx, 420, 110, 24, 24, (0.95, 0.78, 0.36))
    _ellipse(c, yy, xx, 404, 128, 30, 16, (0.86, 0.89, 0.92))
    # Lower-third broadcast news banner
    _rect(c, 22, 368, 490, 444, (0.10, 0.20, 0.34))
    _rect(c, 22, 368, 490, 376, (0.84, 0.56, 0.20))
    _rect(c, 36, 386, 134, 426, (0.74, 0.18, 0.16))
    _draw_text(c, "LIVE", 85, 396, 3, (0.96, 0.96, 0.94), center=True)
    _draw_text(c, "VISAYAS WEATHER", 152, 390, 3, (0.94, 0.94, 0.90))
    _draw_text(c, "TRINTSERA BAY 29C", 152, 420, 2, (0.82, 0.88, 0.92))
    # Gentle CRT/LCD scanlines
    scan = 0.93 + 0.07 * np.sin(yy * 1.6)
    c[24:444, 22:490] *= scan[24:444, 22:490, None]
    # Diagonal glass reflection glare
    glare = np.exp(-(((xx + yy * 0.65 - 320.0) / 55.0) ** 2)) * 0.14
    c[24:444, 22:490] = np.clip(c[24:444, 22:490] + glare[24:444, 22:490, None], 0.0, 1.0)
    # Dark TV bezel & lower indicator LED + tiny channel button dots
    _border(c, 0, 0, CELL, CELL, 22, (0.11, 0.12, 0.14), h=h, hv=0.58)
    _rect(c, 0, 444, CELL, CELL, (0.12, 0.13, 0.15), r=r, rv=0.40)
    _ellipse(c, yy, xx, 462, 476, 7, 7, (0.28, 0.84, 0.36))  # green power LED
    for bx in (210, 236, 262, 288):
        _rect(c, bx - 7, 470, bx + 7, 482, (0.34, 0.36, 0.38))
    # Stack two 16:9 feeds in the atlas tile. Each uses the full screen at runtime.
    news, nr, nm, nh, nao = _make_canvas(CELL, bg=(0.09, 0.15, 0.27), rough=0.18, metal=0.08)
    _rect(news, 22, 24, 490, 444, (0.12, 0.26, 0.43))
    _ellipse(news, yy, xx, 317, 201, 143, 139, (0.17, 0.35, 0.55))
    _ring(news, yy, xx, 317, 201, 130, 136, (0.24, 0.43, 0.64))
    _ellipse(news, yy, xx, 146, 294, 96, 98, (0.18, 0.20, 0.27))
    _ellipse(news, yy, xx, 147, 181, 46, 58, (0.72, 0.47, 0.34))
    _ellipse(news, yy, xx, 148, 143, 47, 28, (0.16, 0.13, 0.15))
    _poly(news, yy, xx, [(120, 235), (152, 276), (178, 234), (194, 285), (104, 285)], (0.83, 0.85, 0.90))
    _rect(news, 26, 345, 486, 431, (0.08, 0.16, 0.32))
    _rect(news, 26, 345, 486, 353, (0.76, 0.22, 0.18))
    _draw_text(news, "EVENING NEWS", 256, 367, 5, (0.98, 0.96, 0.88), center=True)
    _draw_text(news, "SOUTHERN LEYTE", 256, 409, 3, (0.80, 0.88, 0.99), center=True)
    for atlas, studio in zip((c, r, m, h, ao), (news, nr, nm, nh, nao)):
        weather = atlas[24:444:2].copy()
        atlas[:256] = studio[0:CELL:2]
        atlas[256:466] = weather
        atlas[466:] = weather[-1]
    return c, r, m, h, ao


def _tile_radio_front(rng, yy, xx):
    """(2,1) Vintage portable AM/FM transistor radio front faceplate."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.15, 0.17, 0.20), rough=0.45, metal=0.15)
    # Brushed aluminum surround frame
    _border(c, 10, 10, 502, 502, 16, (0.64, 0.65, 0.63), h=h, hv=0.62)
    _rect(c, 26, 26, 486, 486, (0.17, 0.19, 0.22), h=h, hv=0.48)
    # Left perforated speaker grille (X: 44..268, Y: 52..458)
    _rect(c, 44, 52, 268, 458, (0.23, 0.25, 0.27), r=r, rv=0.42, m=m, mv=0.55)
    for gx in range(58, 260, 16):
        for gy in range(66, 450, 16):
            _ellipse(c, yy, xx, gx, gy, 4.2, 4.2, (0.07, 0.08, 0.09), h=h, hv=0.25)
    _border(c, 42, 50, 270, 460, 6, (0.68, 0.69, 0.67), h=h, hv=0.60)
    # Chrome brand badge on top-right
    _rect(c, 294, 54, 468, 104, (0.66, 0.67, 0.64), r=r, rv=0.30, m=m, mv=0.72, h=h, hv=0.60)
    _draw_text(c, "SUPER-8", 381, 68, 3, (0.14, 0.16, 0.18), center=True)
    # Warm-amber backlit AM/FM tuning dial window (X: 294..468, Y: 124..294)
    _rect(c, 294, 124, 468, 294, (0.86, 0.76, 0.54), r=r, rv=0.20, h=h, hv=0.42)
    _border(c, 290, 120, 472, 298, 5, (0.62, 0.63, 0.61), h=h, hv=0.58)
    _draw_text(c, "FM 88 98 108", 381, 142, 2, (0.16, 0.18, 0.20), center=True)
    _rect(c, 306, 174, 456, 178, (0.18, 0.18, 0.18))
    for tx in range(310, 456, 12):
        th = 14 if (tx - 310) % 36 == 0 else 8
        _rect(c, tx, 176, tx + 2, 176 + th, (0.20, 0.20, 0.20))
    _draw_text(c, "AM 53 10 160", 381, 212, 2, (0.58, 0.20, 0.16), center=True)
    _rect(c, 306, 242, 456, 246, (0.58, 0.20, 0.16))
    for tx in range(310, 456, 12):
        th = 14 if (tx - 310) % 36 == 0 else 8
        _rect(c, tx, 244, tx + 2, 244 + th, (0.58, 0.20, 0.16))
    # Bright red tuning needle
    _rect(c, 396, 130, 402, 288, (0.82, 0.16, 0.14))
    # Two rotary control dial graphics below (Volume & Tuning)
    for kx, lbl in ((336, "VOL"), (428, "TUNE")):
        _ring(c, yy, xx, kx, 382, 34, 42, (0.64, 0.65, 0.63), m=m, mv=0.65)
        _ellipse(c, yy, xx, kx, 382, 32, 32, (0.12, 0.13, 0.15), h=h, hv=0.68)
        _line(c, yy, xx, kx, 382, kx + 16, 362, 5.0, (0.84, 0.84, 0.80))
        _draw_text(c, lbl, kx, 434, 2, (0.84, 0.84, 0.80), center=True)
    return c, r, m, h, ao


def _tile_stove_top_panel(rng, yy, xx):
    """(3,1) Stainless 2-burner gas stove top deck + dark cast-iron burners & dial markings."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.64, 0.65, 0.63), rough=0.34, metal=0.78)
    # Brushed stainless horizontal grain
    grain = rng.normal(0.0, 0.015, size=(CELL, 1)).astype(np.float32) + rng.normal(0.0, 0.008, size=(CELL, CELL)).astype(np.float32)
    c[:] = np.clip(c + grain[..., None], 0.0, 1.0)
    # Recessed drip trays + twin cast-iron burners (left & right)
    for bx in (148.0, 364.0):
        by = 216.0
        _ellipse(c, yy, xx, bx, by, 92, 92, (0.48, 0.49, 0.48), r=r, rv=0.45, h=h, hv=0.38)
        _ring(c, yy, xx, bx, by, 72, 90, (0.14, 0.15, 0.16), r=r, rv=0.58, m=m, mv=0.45, h=h, hv=0.68)
        _ellipse(c, yy, xx, bx, by, 54, 54, (0.12, 0.13, 0.14), r=r, rv=0.62, m=m, mv=0.40, h=h, hv=0.62)
        _ring(c, yy, xx, bx, by, 26, 40, (0.28, 0.29, 0.30), h=h, hv=0.66)
        # 6 radial grate arms
        for k in range(6):
            ang = math.radians(k * 60.0 + 30.0)
            _line(c, yy, xx, bx + math.cos(ang) * 32, by + math.sin(ang) * 32,
                  bx + math.cos(ang) * 94, by + math.sin(ang) * 94, 8.0, (0.13, 0.14, 0.15), h=h, hv=0.72)
    # Front control strip at bottom (Y: 368..500)
    _rect(c, 14, 368, 498, 498, (0.56, 0.57, 0.56), r=r, rv=0.36, m=m, mv=0.72)
    _border(c, 14, 368, 498, 498, 4, (0.34, 0.35, 0.35))
    _draw_text(c, "KALAN 2-BURNER", 256, 378, 3, (0.14, 0.18, 0.24), center=True)
    for kx in (148, 364):
        _ring(c, yy, xx, kx, 456, 22, 27, (0.18, 0.20, 0.22))
        _draw_text(c, "OFF", kx, 410, 2, (0.68, 0.18, 0.15), center=True)
        _draw_text(c, "HI", kx - 48, 450, 2, (0.16, 0.18, 0.20), center=True)
        _draw_text(c, "LO", kx + 48, 450, 2, (0.16, 0.18, 0.20), center=True)
    return c, r, m, h, ao


def _tile_tide_chart_poster(rng, yy, xx):
    """(0,2) Weathered coastal Filipino tide chart & lunar phase poster."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.91, 0.87, 0.77), rough=0.80)
    _border(c, 16, 16, 496, 496, 6, (0.18, 0.29, 0.39))
    _rect(c, 22, 22, 490, 96, (0.18, 0.29, 0.39))
    _draw_text(c, "TRINTSERA TIDES", 232, 38, 3, (0.94, 0.90, 0.80), center=True)
    _draw_text(c, "HIGH / LOW SEA LEVEL", 232, 70, 2, (0.76, 0.84, 0.86), center=True)
    # Tiny compass rose top-right
    _ring(c, yy, xx, 448, 59, 20, 24, (0.86, 0.74, 0.46))
    _line(c, yy, xx, 448, 34, 448, 84, 3.0, (0.86, 0.74, 0.46))
    _line(c, yy, xx, 423, 59, 473, 59, 3.0, (0.86, 0.74, 0.46))
    # Tide chart grid (X: 52..468, Y: 128..336)
    for gy in range(132, 336, 34):
        _rect(c, 52, gy, 468, gy + 2, (0.76, 0.72, 0.64))
    for gx in range(52, 470, 52):
        _rect(c, gx, 132, gx + 2, 336, (0.76, 0.72, 0.64))
    # Sinusoidal tide wave curve + blue water fill below
    wave_y = 234.0 - 68.0 * np.sin((xx - 52.0) * (2.6 * math.pi / 416.0))
    in_g = (xx >= 52) & (xx <= 468) & (yy >= 132) & (yy <= 336)
    _blend(c, (0.34, 0.56, 0.64), (in_g & (yy > wave_y)).astype(np.float32) * 0.42)
    curve = in_g & (np.abs(yy - wave_y) < 4.5)
    c[curve] = (0.14, 0.30, 0.44)
    _draw_text(c, "+1.4M", 62, 142, 2, (0.64, 0.22, 0.17))
    _draw_text(c, "-0.2M", 62, 310, 2, (0.18, 0.30, 0.42))
    # 4 Lunar phases row at bottom
    _draw_text(c, "LUNAR PHASES", 256, 356, 2, (0.24, 0.26, 0.28), center=True)
    for i, (mx, lbl) in enumerate(((100, "NEW"), (204, "1ST"), (308, "FULL"), (412, "LAST"))):
        _ellipse(c, yy, xx, mx, 418, 26, 26, (0.18, 0.24, 0.32))
        if i == 1:
            _blend(c, (0.93, 0.86, 0.62), ((xx >= mx) & ((xx - mx) ** 2 + (yy - 418) ** 2 < 24 ** 2)).astype(np.float32))
        elif i == 2:
            _ellipse(c, yy, xx, mx, 418, 24, 24, (0.93, 0.86, 0.62))
        elif i == 3:
            _blend(c, (0.93, 0.86, 0.62), ((xx <= mx) & ((xx - mx) ** 2 + (yy - 418) ** 2 < 24 ** 2)).astype(np.float32))
        _draw_text(c, lbl, mx, 456, 2, (0.24, 0.24, 0.24), center=True)
    # Corner tack pins
    for px, py in ((32, 32), (480, 32), (32, 480), (480, 480)):
        _ellipse(c, yy, xx, px, py, 7, 7, (0.66, 0.24, 0.18), h=h, hv=0.68)
    _add_paper_grain(rng, c, h, 0.025)
    return c, r, m, h, ao


def _tile_rice_sack_print(rng, yy, xx):
    """(1,2) Woven cream polypropylene rice sack with traditional Filipino brand print."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.86, 0.82, 0.72), rough=0.82)
    # Woven sack cross-hatch normal & texture
    weave = (np.sin(xx * 0.95) * 0.5 + np.sin(yy * 0.95) * 0.5) * 0.025
    c[:] = np.clip(c + weave[..., None], 0, 1)
    h[:] = np.clip(0.50 + weave * 2.2, 0, 1)
    # Stitched red top seam
    for sx in range(18, 496, 22):
        _rect(c, sx, 22, sx + 14, 30, (0.72, 0.18, 0.15))
    # Coastal navy & terracotta border frame
    _border(c, 28, 48, 484, 476, 8, (0.16, 0.30, 0.48))
    _border(c, 42, 62, 470, 462, 4, (0.70, 0.24, 0.18))
    # Bold header banner
    _rect(c, 52, 78, 460, 152, (0.16, 0.32, 0.50))
    _draw_text(c, "TRINTSERA", 256, 98, 5, (0.95, 0.92, 0.84), center=True)
    _draw_text(c, "DINORADO", 256, 174, 5, (0.72, 0.20, 0.16), center=True)
    # Central golden rice-stalk sheaf emblem
    _ellipse(c, yy, xx, 256, 294, 86, 62, (0.86, 0.72, 0.34), alpha=0.30)
    for dx, ang in ((-24, -0.35), (-10, -0.15), (10, 0.15), (24, 0.35)):
        _line(c, yy, xx, 256 + dx * 0.4, 344, 256 + dx * 2.2, 240, 5.0, (0.76, 0.58, 0.18))
        for k in range(4):
            gy = 250 + k * 18
            gx = 256 + dx * (2.0 - k * 0.32)
            _ellipse(c, yy, xx, gx, gy, 7, 11, (0.84, 0.66, 0.22))
    _rect(c, 222, 316, 290, 326, (0.72, 0.20, 0.16))  # red tie ribbon
    # Weight & grade footer
    _draw_text(c, "SPECIAL RICE", 256, 376, 3, (0.16, 0.28, 0.44), center=True)
    _draw_text(c, "NET WT 25 KG", 256, 418, 3, (0.72, 0.20, 0.16), center=True)
    _add_paper_grain(rng, c, h, 0.020)
    return c, r, m, h, ao


def _tile_diploma_cert(rng, yy, xx):
    """(2,2) Framed Filipino school / barangay certificate of honor with gold seal."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.93, 0.89, 0.79), rough=0.50)
    _border(c, 18, 18, 494, 494, 12, (0.16, 0.25, 0.38))
    _border(c, 36, 36, 476, 476, 4, (0.74, 0.58, 0.24))
    # Top emblem medallion
    _ellipse(c, yy, xx, 256, 92, 30, 30, (0.78, 0.62, 0.26), m=m, mv=0.45)
    _ellipse(c, yy, xx, 256, 92, 20, 20, (0.18, 0.28, 0.42))
    _draw_text(c, "KATIBAYAN", 256, 140, 4, (0.16, 0.24, 0.36), center=True)
    _draw_text(c, "NG KARANGALAN", 256, 184, 3, (0.58, 0.22, 0.17), center=True)
    # Decorative calligraphy body lines
    for ly, lw in ((236, 300), (264, 340), (292, 280), (320, 220)):
        _rect(c, 256 - lw // 2, ly, 256 + lw // 2, ly + 6, (0.34, 0.32, 0.29))
    # Signature lines bottom-left & center
    _rect(c, 74, 412, 210, 416, (0.24, 0.24, 0.24))
    _draw_text(c, "PUNONG GURO", 142, 424, 2, (0.32, 0.30, 0.28), center=True)
    # Gold & crimson embossed ribbon seal bottom-right
    _poly(c, yy, xx, [(376, 390), (402, 390), (414, 456), (390, 444), (366, 456)], (0.70, 0.18, 0.16))
    _ellipse(c, yy, xx, 390, 384, 32, 32, (0.82, 0.66, 0.26), m=m, mv=0.55, h=h, hv=0.64)
    _ring(c, yy, xx, 390, 384, 22, 26, (0.64, 0.48, 0.16))
    _add_paper_grain(rng, c, h, 0.018)
    return c, r, m, h, ao


def _tile_pantry_labels(rng, yy, xx):
    """(3,2) Four distinct horizontal Filipino pantry & bath product label bands (each 512x128)."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.92, 0.89, 0.82), rough=0.48)
    # Band 0 (Y: 0..128): TOYO (Soy Sauce - burgundy, cream & gold)
    _rect(c, 0, 0, 512, 128, (0.48, 0.14, 0.13))
    _rect(c, 0, 8, 512, 16, (0.82, 0.66, 0.28))
    _rect(c, 0, 112, 512, 120, (0.82, 0.66, 0.28))
    _ellipse(c, yy, xx, 256, 64, 150, 42, (0.94, 0.90, 0.80))
    _draw_text(c, "TOYO", 256, 42, 6, (0.42, 0.12, 0.11), center=True)
    # Band 1 (Y: 128..256): SUKA (Cane Vinegar - coastal green & ivory)
    _rect(c, 0, 128, 512, 256, (0.24, 0.45, 0.34))
    _rect(c, 0, 138, 512, 146, (0.92, 0.88, 0.78))
    _rect(c, 0, 238, 512, 246, (0.92, 0.88, 0.78))
    _rect(c, 116, 154, 396, 230, (0.94, 0.91, 0.82))
    _draw_text(c, "SUKA", 256, 170, 6, (0.18, 0.38, 0.26), center=True)
    # Band 2 (Y: 256..384): SARDINAS (Tomato-red Filipino sardines tin with silver fish!)
    _rect(c, 0, 256, 512, 384, (0.74, 0.20, 0.15))
    _rect(c, 0, 266, 512, 276, (0.92, 0.76, 0.26))
    _rect(c, 0, 364, 512, 374, (0.16, 0.36, 0.52))
    _ellipse(c, yy, xx, 108, 320, 42, 18, (0.78, 0.82, 0.84), m=m, mv=0.45)
    _poly(c, yy, xx, [(52, 304), (72, 320), (52, 336)], (0.78, 0.82, 0.84))
    _draw_text(c, "SARDINAS", 316, 298, 5, (0.96, 0.92, 0.76), center=True)
    # Band 3 (Y: 384..512): KAPE BARAKO (Roasted brown & cream coffee / spice label)
    _rect(c, 0, 384, 512, 512, (0.34, 0.22, 0.15))
    _rect(c, 0, 396, 512, 404, (0.86, 0.76, 0.58))
    _rect(c, 0, 492, 512, 500, (0.86, 0.76, 0.58))
    _rect(c, 92, 412, 420, 484, (0.92, 0.86, 0.74))
    _draw_text(c, "KAPE", 256, 426, 6, (0.28, 0.17, 0.11), center=True)
    _add_paper_grain(rng, c, h, 0.015)
    return c, r, m, h, ao


def _tile_book_notebook(rng, yy, xx):
    """(0,3) Marbled coastal composition notebook / fishing logbook cover."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.22, 0.38, 0.42), rough=0.72)
    # Marbled speckle pattern
    n1 = np.sin(xx * 0.06 + np.cos(yy * 0.05) * 4.0) * np.cos(yy * 0.07 + np.sin(xx * 0.04) * 3.0)
    speck = (n1 > 0.35).astype(np.float32) * 0.45
    _blend(c, (0.84, 0.81, 0.72), speck)
    # Cloth binding spine strip on left
    _rect(c, 0, 0, 74, 512, (0.14, 0.16, 0.18), h=h, hv=0.56)
    _rect(c, 70, 0, 78, 512, (0.68, 0.24, 0.18))
    # Centered cream front title label plate
    _rect(c, 134, 118, 444, 294, (0.94, 0.91, 0.84), h=h, hv=0.55)
    _border(c, 144, 128, 434, 284, 4, (0.18, 0.28, 0.34))
    _draw_text(c, "TALAAN", 289, 148, 4, (0.16, 0.24, 0.30), center=True)
    _draw_text(c, "NG DAGAT", 289, 190, 3, (0.64, 0.22, 0.18), center=True)
    for ly in (234, 256):
        _rect(c, 174, ly, 404, ly + 3, (0.45, 0.52, 0.56))
    _add_paper_grain(rng, c, h, 0.020)
    return c, r, m, h, ao


def _tile_mirror_glass(rng, yy, xx):
    """(1,3) Realistic silvered bathroom/bedroom wall mirror with sky-mist sheen & edge patina."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.74, 0.79, 0.81), rough=0.08, metal=0.88)
    # Soft vertical cool sky/room reflection gradient
    ty = yy / float(CELL)
    c[..., 0] = 0.78 - 0.16 * ty
    c[..., 1] = 0.83 - 0.15 * ty
    c[..., 2] = 0.86 - 0.14 * ty
    # Crisp diagonal light reflection streaks
    s1 = np.exp(-(((xx + yy * 0.85 - 350.0) / 42.0) ** 2)) * 0.16
    s2 = np.exp(-(((xx + yy * 0.85 - 455.0) / 18.0) ** 2)) * 0.11
    c[:] = np.clip(c + (s1 + s2)[..., None], 0.0, 1.0)
    # Subtle salt-air coastal foxing patina right along outer border
    edge = np.minimum(np.minimum(xx, CELL - 1 - xx), np.minimum(yy, CELL - 1 - yy))
    patina = np.clip((22.0 - edge) / 22.0, 0.0, 1.0)
    _blend(c, (0.48, 0.49, 0.46), patina * 0.45)
    r[:] = np.clip(0.08 + patina * 0.42, 0.06, 0.60)
    m[:] = np.clip(0.88 - patina * 0.35, 0.40, 0.90)
    _border(c, 0, 0, CELL, CELL, 8, (0.56, 0.58, 0.56))
    return c, r, m, h, ao


def _tile_welcome_plaque(rng, yy, xx):
    """(2,3) Hand-painted weathered driftwood Filipino coastal welcome plaque."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.38, 0.31, 0.24), rough=0.78)
    # Horizontal driftwood plank grain
    grain = np.sin(yy * 0.22 + np.sin(xx * 0.03) * 2.5) * 0.035
    c[:] = np.clip(c + grain[..., None], 0, 1)
    h[:] = np.clip(0.50 + grain * 2.5, 0, 1)
    # Painted coastal teal & ivory double frame
    _border(c, 18, 22, 494, 490, 12, (0.28, 0.52, 0.54), h=h, hv=0.58)
    _border(c, 36, 40, 476, 472, 4, (0.90, 0.86, 0.76))
    # Painted wave flourishes top & bottom
    wx = np.arange(80, 432)
    for wy_base in (92, 424):
        for x_i in wx:
            wy = int(wy_base + 8.0 * math.sin(x_i * 0.06))
            _rect(c, x_i, wy, x_i + 3, wy + 5, (0.52, 0.74, 0.74))
    # Crisp hand-painted coastal welcome text
    _draw_text(c, "MALIGAYANG", 256, 146, 5, (0.95, 0.92, 0.83), center=True)
    _draw_text(c, "PAGDATING", 256, 210, 5, (0.95, 0.92, 0.83), center=True)
    _rect(c, 124, 278, 388, 284, (0.84, 0.56, 0.34))
    _draw_text(c, "GOD BLESS", 256, 308, 4, (0.92, 0.82, 0.62), center=True)
    _draw_text(c, "OUR HOME", 256, 356, 4, (0.92, 0.82, 0.62), center=True)
    # Corner rope-hanger nail holes
    for hx, hy in ((54, 58), (458, 58)):
        _ellipse(c, yy, xx, hx, hy, 8, 8, (0.14, 0.12, 0.10), h=h, hv=0.25)
    _add_paper_grain(rng, c, h, 0.024)
    return c, r, m, h, ao


def _tile_kids_sea_drawing(rng, yy, xx):
    """(3,3) Charming children's crayon sea-life drawing taped onto the boys' bedroom wall."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.94, 0.92, 0.86), rough=0.84)
    # Crayon sky & sea
    _rect(c, 22, 22, 490, 232, (0.82, 0.89, 0.94))
    _rect(c, 22, 232, 490, 490, (0.38, 0.64, 0.76))
    # Happy yellow crayon sun top-left
    _ellipse(c, yy, xx, 92, 92, 34, 34, (0.95, 0.80, 0.24))
    for k in range(8):
        ang = k * math.pi / 4.0
        _line(c, yy, xx, 92 + math.cos(ang) * 40, 92 + math.sin(ang) * 40,
              92 + math.cos(ang) * 56, 92 + math.sin(ang) * 56, 5.0, (0.94, 0.76, 0.22))
    _draw_text(c, "ANG DAGAT", 300, 62, 4, (0.18, 0.34, 0.56), center=True)
    # Little wooden boat on top of waves
    _poly(c, yy, xx, [(210, 206), (344, 206), (324, 236), (230, 236)], (0.64, 0.32, 0.20))
    _poly(c, yy, xx, [(276, 134), (276, 204), (328, 198)], (0.95, 0.93, 0.88))
    # Colorful crayon reef fish underwater
    for fx, fy, frx, fry, fcol in (
        (146, 332, 44, 24, (0.90, 0.44, 0.24)),
        (338, 304, 52, 26, (0.94, 0.76, 0.24)),
        (246, 412, 58, 28, (0.20, 0.36, 0.60)),
    ):
        _ellipse(c, yy, xx, fx, fy, frx, fry, fcol)
        _poly(c, yy, xx, [(fx - frx + 4, fy), (fx - frx - 24, fy - 20), (fx - frx - 24, fy + 20)], fcol)
        _ellipse(c, yy, xx, fx + frx * 0.45, fy - 5, 5, 5, (0.10, 0.10, 0.12))
    # Tiny crayon seaweed bottom
    for sx in (68, 92, 416, 442):
        _line(c, yy, xx, sx, 486, sx + 8, 412, 9.0, (0.26, 0.54, 0.32))
    # Masking tape strips holding corners
    _border(c, 0, 0, CELL, CELL, 18, (0.94, 0.92, 0.86))
    for tx, ty in ((24, 24), (446, 24), (24, 466), (446, 466)):
        _rect(c, tx, ty, tx + 44, ty + 20, (0.86, 0.80, 0.62), alpha=0.88, h=h, hv=0.58)
    _add_paper_grain(rng, c, h, 0.026)
    return c, r, m, h, ao


# ---------------------------------------------------------------------------
# Public Generators
# ---------------------------------------------------------------------------
def gen_home_decals(rng: np.random.Generator, height_to_normal, pack_surface, to_u8_color):
    """Build 2048x2048 4x4 illustrated home decal & print atlas (color, surface ORM, normal)."""
    color = np.zeros((ATLAS_SIZE, ATLAS_SIZE, 3), dtype=np.float32)
    rough = np.full((ATLAS_SIZE, ATLAS_SIZE), 0.70, dtype=np.float32)
    metal = np.zeros((ATLAS_SIZE, ATLAS_SIZE), dtype=np.float32)
    height = np.full((ATLAS_SIZE, ATLAS_SIZE), 0.50, dtype=np.float32)
    ao = np.ones((ATLAS_SIZE, ATLAS_SIZE), dtype=np.float32)

    yy, xx = np.mgrid[0:CELL, 0:CELL].astype(np.float32)

    grid_fns = [
        [_tile_family_portrait, _tile_coastal_seascape, _tile_last_supper_altar, _tile_calendar_nov],
        [_tile_wall_clock, _tile_tv_screen, _tile_radio_front, _tile_stove_top_panel],
        [_tile_tide_chart_poster, _tile_rice_sack_print, _tile_diploma_cert, _tile_pantry_labels],
        [_tile_book_notebook, _tile_mirror_glass, _tile_welcome_plaque, _tile_kids_sea_drawing],
    ]

    for row in range(4):
        for col in range(4):
            tc, tr, tm, th, tao = grid_fns[row][col](rng, yy, xx)
            y0, y1 = row * CELL, (row + 1) * CELL
            x0, x1 = col * CELL, (col + 1) * CELL
            color[y0:y1, x0:x1] = tc
            rough[y0:y1, x0:x1] = tr
            metal[y0:y1, x0:x1] = tm
            height[y0:y1, x0:x1] = th
            ao[y0:y1, x0:x1] = tao

    return (
        to_u8_color(color),
        pack_surface(rough, metal, ao),
        height_to_normal(height, strength=1.8),
    )


def gen_banig_weave(rng: np.random.Generator, size: int, fbm, height_to_normal, pack_surface, to_u8_color):
    """1024x1024 traditional Visayan woven pandan banig mat with geometric coastal diamond pattern."""
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    # 45-degree diagonal reed coordinates (strictly tileable on size x size)
    u = (xx + yy) / 16.0
    v = (xx - yy + size) / 16.0
    iu = np.floor(u).astype(np.int32)
    iv = np.floor(v).astype(np.int32)
    fu = u - np.floor(u)
    fv = v - np.floor(v)

    # Classic twill over-under weave pattern
    over_u = ((iu + iv) % 2) == 0
    # Rounded reed cross-section profile + tiny gap between strips
    prof_u = np.sin(fu * math.pi)
    prof_v = np.sin(fv * math.pi)
    reed_h = np.where(over_u, 0.56 + 0.34 * prof_u, 0.42 + 0.34 * prof_v)
    gap = np.where(over_u, np.clip((0.12 - np.minimum(fu, 1.0 - fu)) * 6.0, 0.0, 1.0),
                   np.clip((0.12 - np.minimum(fv, 1.0 - fv)) * 6.0, 0.0, 1.0))

    # Geometric woven Visayan diamond & chevron stripes (strictly tileable, 4x4 diamonds per tile)
    gx = (xx % (size // 4)) / (size // 4) - 0.5
    gy = (yy % (size // 4)) / (size // 4) - 0.5
    manh = np.abs(gx) + np.abs(gy)
    outer_band = (manh > 0.34) & (manh < 0.43)
    mid_band = (manh > 0.18) & (manh < 0.26)
    center_dot = manh < 0.10

    broad = fbm(rng, [(4, 4, 0.55), (12, 12, 0.45)], size=size)
    fine = fbm(rng, [(64, 64, 0.55), (180, 180, 0.45)], size=size)
    var = (broad - 0.5) * 0.07 + (fine - 0.5) * 0.04

    # Natural sun-dried pandan straw base (#C8B48B)
    r = 0.785 + var
    g = 0.706 + var * 0.96
    b = 0.545 + var * 0.88

    # Seafoam coastal teal dyed pandan strips on outer diamond band
    teal = outer_band & over_u
    r = np.where(teal, 0.27 + var * 0.8, r)
    g = np.where(teal, 0.49 + var * 0.9, g)
    b = np.where(teal, 0.48 + var * 0.9, b)

    # Terracotta-ochre dyed strips on inner diamond band
    terra = mid_band & (~over_u)
    r = np.where(terra, 0.66 + var * 0.9, r)
    g = np.where(terra, 0.36 + var * 0.8, g)
    b = np.where(terra, 0.26 + var * 0.7, b)

    # Indigo-slate accent at diamond centers
    r = np.where(center_dot, 0.24 + var * 0.7, r)
    g = np.where(center_dot, 0.36 + var * 0.8, g)
    b = np.where(center_dot, 0.46 + var * 0.8, b)

    # Interlace crevice shading
    shade = 1.0 - gap * 0.22 - (1.0 - reed_h) * 0.14
    color = to_u8_color(np.stack([r * shade, g * shade, b * shade], axis=-1))
    height = np.clip(reed_h - gap * 0.18 + (fine - 0.5) * 0.06, 0.0, 1.0)
    normal = height_to_normal(height, strength=2.6)
    rough = 0.84 + (broad - 0.5) * 0.08 + gap * 0.06
    metal = np.zeros_like(rough)
    ao = np.clip(0.95 - gap * 0.25 - (1.0 - reed_h) * 0.10, 0.58, 1.0)
    return color, pack_surface(rough, metal, ao), normal
