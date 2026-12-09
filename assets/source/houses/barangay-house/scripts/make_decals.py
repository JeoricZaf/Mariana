"""Generate high-resolution illustrated Decal & Print Atlas (2048x2048) and woven Banig PBR set (1024x1024).

Uses NumPy + Python stdlib for drawing, matching make_textures.py. The photographic tiles read the
originals in `../originals/` (see PROVENANCE.md) through Pillow, or through `bpy` inside Blender.

Atlas Layout for `home-decals` (4x4 grid of 512x512 tiles, row 0 = top of PNG / Blender V 0.75..1.00):
  Row 0: (0,0) family_portrait   (1,0) coastal_seascape  (2,0) last_supper_altar  (3,0) calendar_nov
         (photo)                 (photo)                 (Batoni print)
  Row 1: (0,1) wall_clock        (1,1) tv_screen         (2,1) radio_front        (3,1) stove_top_panel
  Row 2: (0,2) tide_chart_poster (1,2) rice_sack_print   (2,2) diploma_cert       (3,2) pantry_labels (4 bands)
  Row 3: (0,3) book_notebook     (1,3) fridge_magnets    (2,3) welcome_plaque     (3,3) kids_sea_drawing
The (1,1) TV tile holds the news and weather feeds; (1,3) packs the fridge-door decals (FRIDGE_DECALS).
"""
from __future__ import annotations

import math
from pathlib import Path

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
# ---------------------------------------------------------------------------
# Photographic originals (assets/source/houses/barangay-house/originals/, see PROVENANCE.md)
# ---------------------------------------------------------------------------
ORIGINALS_DIR = Path(__file__).resolve().parent.parent / "originals"


def _load_original(name: str) -> np.ndarray:
    """Load an 8-bit sRGB original as float RGB (row 0 = top). Pillow outside Blender, bpy inside it."""
    path = ORIGINALS_DIR / name
    try:
        from PIL import Image  # type: ignore
    except ImportError:
        import bpy  # type: ignore

        img = bpy.data.images.load(str(path), check_existing=False)
        try:
            w, h = img.size
            px = np.empty(w * h * img.channels, dtype=np.float32)
            img.pixels.foreach_get(px)
            arr = px.reshape(h, w, img.channels)[::-1, :, :3].copy()
        finally:
            bpy.data.images.remove(img)
        return arr
    with Image.open(path) as im:
        return np.asarray(im.convert("RGB"), dtype=np.float32) / 255.0


def _area_weights(n_out: int, n_in: int) -> np.ndarray:
    """Row-stochastic resampling matrix: box-area average when shrinking, linear when enlarging."""
    wts = np.zeros((n_out, n_in), dtype=np.float32)
    edges = np.linspace(0.0, float(n_in), n_out + 1)
    for i in range(n_out):
        a, b = edges[i], edges[i + 1]
        if b - a <= 1.0:
            c = 0.5 * (a + b) - 0.5
            j0 = int(math.floor(c))
            t = c - j0
            wts[i, min(max(j0, 0), n_in - 1)] += 1.0 - t
            wts[i, min(max(j0 + 1, 0), n_in - 1)] += t
        else:
            for j in range(int(math.floor(a)), min(int(math.ceil(b)), n_in)):
                wts[i, j] = min(b, j + 1.0) - max(a, float(j))
            wts[i] /= wts[i].sum()
    return wts


def _resize(img: np.ndarray, w: int, h: int) -> np.ndarray:
    wy = _area_weights(h, img.shape[0])
    wx = _area_weights(w, img.shape[1])
    if img.ndim == 2:
        return (wy @ img @ wx.T).astype(np.float32)
    return np.stack([wy @ img[..., k] @ wx.T for k in range(img.shape[2])], axis=-1).astype(np.float32)


def _crop_aspect(img: np.ndarray, aspect: float, bias_x: float = 0.5, bias_y: float = 0.5) -> np.ndarray:
    """Crop to width/height `aspect`; bias 0..1 picks which part of the trimmed axis survives."""
    h, w = img.shape[:2]
    if w / h > aspect:
        cw = int(round(h * aspect))
        x0 = int(round((w - cw) * bias_x))
        return img[:, x0:x0 + cw]
    ch = int(round(w / aspect))
    y0 = int(round((h - ch) * bias_y))
    return img[y0:y0 + ch]


def _face_canvas(aspect: float, base: int = CELL) -> tuple[int, int]:
    """Canvas size whose proportions match the physical face the tile is UV-stretched onto."""
    return (int(round(base * aspect)), base) if aspect >= 1.0 else (base, int(round(base / aspect)))


def _grid(w: int, h: int) -> tuple[np.ndarray, np.ndarray]:
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    return yy, xx


def _print_tone(img: np.ndarray, warm=(1.04, 0.99, 0.88), fade: float = 0.05, sat: float = 0.86) -> np.ndarray:
    """Natural photo-print toning: softened saturation, lifted blacks and a warm aged-paper cast."""
    lum = img @ np.array([0.2126, 0.7152, 0.0722], dtype=np.float32)
    out = lum[..., None] + (img - lum[..., None]) * sat
    out = out * np.asarray(warm, dtype=np.float32)
    return np.clip(fade + out * (1.0 - fade), 0.0, 1.0)


def _vignette(img: np.ndarray, strength: float) -> np.ndarray:
    h, w = img.shape[:2]
    yy, xx = _grid(w, h)
    d = ((xx - w * 0.5) / (w * 0.5)) ** 2 + ((yy - h * 0.5) / (h * 0.5)) ** 2
    return img * np.clip(1.0 - strength * d, 0.0, 1.0)[..., None]


def _tile_from_canvas(rng, c, r, h, grain: float = 0.012):
    """Squeeze a face-proportioned canvas into a 512x512 atlas tile (the face UVs undo the squeeze)."""
    c = _resize(c, CELL, CELL)
    r = _resize(r, CELL, CELL)
    h = _resize(h, CELL, CELL)
    m = np.zeros((CELL, CELL), dtype=np.float32)
    ao = np.ones((CELL, CELL), dtype=np.float32)
    _add_paper_grain(rng, c, h, grain)
    return c, r, m, h, ao


# Inner (art) proportions of the framed pictures in build_barangay_house.py: (width - 2 * frame) / (height - 2 * frame)
FAMILY_PHOTO_ASPECT = (0.42 - 0.052) / (0.30 - 0.052)
SEASCAPE_ASPECT = (0.40 - 0.052) / (0.30 - 0.052)
ALTAR_PRINT_ASPECT = (0.30 - 0.052) / (0.36 - 0.052)
# TV feed quad (Y 0.666 m x Z 0.402 m) and its atlas sub-rectangles in tile (1,1), in tile pixels
TV_FEED_ASPECT = 0.666 / 0.402
TV_FEED_X = (0.045 * CELL, 0.955 * CELL)
TV_NEWS_Y = (0.025 * CELL, 0.435 * CELL)
TV_WEATHER_Y = (0.50 * CELL, 0.907 * CELL)


def _tile_family_portrait(rng, yy, xx):
    """(0,0) Staged family photo (Augustin, Maria, Vincent) on warm photo paper, aspect preserved."""
    fw, fh = _face_canvas(FAMILY_PHOTO_ASPECT)
    paper = np.array([0.93, 0.905, 0.835], dtype=np.float32)
    c = np.empty((fh, fw, 3), dtype=np.float32)
    c[:] = paper
    r = np.full((fh, fw), 0.55, dtype=np.float32)
    h = np.full((fh, fw), 0.52, dtype=np.float32)
    photo = _load_original("family-photo-staged.png")
    border = int(round(fh * 0.055))
    ph = fh - 2 * border
    pw = int(round(ph * photo.shape[1] / photo.shape[0]))  # keep 4:3, never squash faces
    if pw > fw - 2 * border:
        pw = fw - 2 * border
        ph = int(round(pw * photo.shape[0] / photo.shape[1]))
    x0, y0 = (fw - pw) // 2, (fh - ph) // 2
    img = _vignette(_print_tone(_resize(photo, pw, ph), warm=(1.05, 0.99, 0.87), fade=0.045, sat=0.84), 0.16)
    c[y0:y0 + ph, x0:x0 + pw] = img
    r[y0:y0 + ph, x0:x0 + pw] = 0.30  # satin print
    h[y0:y0 + ph, x0:x0 + pw] = 0.50
    # Faint yellowing towards the paper edge
    gy, gx = _grid(fw, fh)
    edge = np.minimum(np.minimum(gx, fw - 1 - gx), np.minimum(gy, fh - 1 - gy)) / (fh * 0.08)
    c *= (1.0 - 0.05 * np.clip(1.0 - edge, 0.0, 1.0))[..., None] * np.array([1.0, 0.99, 0.95], dtype=np.float32)
    return _tile_from_canvas(rng, c, r, h, 0.010)


def _tile_coastal_seascape(rng, yy, xx):
    """(1,0) Framed sunset seascape print (CC0 photograph) with a cream print border."""
    fw, fh = _face_canvas(SEASCAPE_ASPECT)
    c = np.empty((fh, fw, 3), dtype=np.float32)
    c[:] = (0.90, 0.87, 0.80)
    r = np.full((fh, fw), 0.60, dtype=np.float32)
    h = np.full((fh, fw), 0.55, dtype=np.float32)
    border = int(round(fh * 0.035))
    pw, ph = fw - 2 * border, fh - 2 * border
    photo = _crop_aspect(_load_original("coastal-seascape.jpg"), pw / ph, bias_x=0.5)
    img = _vignette(_print_tone(_resize(photo, pw, ph), warm=(1.03, 0.99, 0.92), fade=0.035, sat=0.92), 0.12)
    c[border:border + ph, border:border + pw] = img
    r[border:border + ph, border:border + pw] = 0.34
    h[border:border + ph, border:border + pw] = 0.50
    _border(c, border - 2, border - 2, fw - border + 2, fh - border + 2, 2, (0.52, 0.45, 0.36))
    return _tile_from_canvas(rng, c, r, h, 0.012)


def _tile_last_supper_altar(rng, yy, xx):
    """(2,0) Batoni's Sacred Heart of Jesus (public domain) as a varnished print in a gilt slip."""
    fw, fh = _face_canvas(ALTAR_PRINT_ASPECT)
    c = np.empty((fh, fw, 3), dtype=np.float32)
    c[:] = (0.66, 0.52, 0.26)
    r = np.full((fh, fw), 0.34, dtype=np.float32)
    h = np.full((fh, fw), 0.62, dtype=np.float32)
    gilt = int(round(fw * 0.030))
    pw, ph = fw - 2 * gilt, fh - 2 * gilt
    art = _crop_aspect(_load_original("jesus-christ-altar.jpg"), pw / ph, bias_y=0.35)
    img = _resize(art, pw, ph)
    # Aged varnish: warm amber cast, softened highlights, darker edges
    img = np.clip(img * np.array([1.02, 0.96, 0.82], dtype=np.float32) + np.array([0.025, 0.018, 0.0], dtype=np.float32), 0.0, 1.0)
    img = _vignette(img ** 1.04, 0.22)
    c[gilt:gilt + ph, gilt:gilt + pw] = img
    r[gilt:gilt + ph, gilt:gilt + pw] = 0.28  # glossy varnish
    h[gilt:gilt + ph, gilt:gilt + pw] = 0.50
    _border(c, 0, 0, fw, fh, max(2, gilt // 3), (0.80, 0.66, 0.34), h=h, hv=0.68)
    _border(c, gilt - 3, gilt - 3, fw - gilt + 3, fh - gilt + 3, 3, (0.44, 0.33, 0.15), h=h, hv=0.44)
    out = _tile_from_canvas(rng, c, r, h, 0.010)
    in_art = np.zeros((fh, fw), dtype=np.float32)
    in_art[gilt:gilt + ph, gilt:gilt + pw] = 1.0
    out[2][:] = _resize(0.42 * (1.0 - in_art), CELL, CELL)  # gilt slip reads as metal leaf
    return out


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


def _crt(c: np.ndarray, yy: np.ndarray, xx: np.ndarray) -> None:
    """Subtle CRT scanlines, phosphor bloom on bright areas, corner falloff and glass glare."""
    h, w = c.shape[:2]
    c *= (0.90 + 0.10 * (0.5 + 0.5 * np.cos(yy * math.pi * 0.5)))[..., None]
    c[:] = np.clip(c * 1.06 + 0.02, 0.0, 1.0)
    d = ((xx - w * 0.5) / (w * 0.5)) ** 2 + ((yy - h * 0.5) / (h * 0.5)) ** 2
    c *= np.clip(1.0 - 0.18 * d ** 1.5, 0.0, 1.0)[..., None]
    glare = np.exp(-(((xx + yy * 0.7 - w * 0.62) / (w * 0.09)) ** 2)) * 0.06
    c[:] = np.clip(c + glare[..., None], 0.0, 1.0)


def _feed_weather(w: int, h: int) -> np.ndarray:
    """PAGASA-style Visayas satellite advisory with a storm track, live clock and ticker."""
    yy, xx = _grid(w, h)
    sat = _crop_aspect(_load_original("weather-satellite.jpg"), w / h, bias_x=0.5, bias_y=0.45)
    c = _resize(sat, w, h)
    c = np.clip((c - 0.04) * 1.10, 0.0, 1.0)
    # Faint lat/long graticule
    for gx in range(int(w * 0.08), w, int(w * 0.16)):
        _rect(c, gx, 0, gx + 1, h, (0.75, 0.82, 0.90), alpha=0.22)
    for gy in range(int(h * 0.10), h, int(h * 0.18)):
        _rect(c, 0, gy, w, gy + 1, (0.75, 0.82, 0.90), alpha=0.22)
    # Forecast cone and storm track approaching from the Pacific (east = right)
    track = [(w * 0.97, h * 0.30), (w * 0.84, h * 0.36), (w * 0.72, h * 0.41), (w * 0.61, h * 0.45)]
    cone = [(w * 0.97, h * 0.26), (w * 0.60, h * 0.36), (w * 0.56, h * 0.47), (w * 0.60, h * 0.55), (w * 0.97, h * 0.34)]
    _poly(c, yy, xx, cone, (0.98, 0.80, 0.30), alpha=0.16)
    for (x0, y0), (x1, y1) in zip(track[:-1], track[1:]):
        for k in range(6):
            t0, t1 = k / 6.0, (k + 0.55) / 6.0
            _line(c, yy, xx, x0 + (x1 - x0) * t0, y0 + (y1 - y0) * t0, x0 + (x1 - x0) * t1, y0 + (y1 - y0) * t1,
                  3.0, (0.98, 0.94, 0.86))
    for px, py in track[1:]:
        _ring(c, yy, xx, px, py, 5, 8, (0.96, 0.30, 0.20))
    tx, ty = track[0]
    tx -= w * 0.02
    _ring(c, yy, xx, tx, ty, 9, 15, (0.96, 0.24, 0.16))
    for k in range(2):
        a0 = k * math.pi
        _line(c, yy, xx, tx + math.cos(a0) * 12, ty + math.sin(a0) * 12,
              tx + math.cos(a0 + 0.9) * 26, ty + math.sin(a0 + 0.9) * 26, 5.0, (0.96, 0.24, 0.16))
    # Station bug + live clock
    s = max(2, int(round(h / 140)))
    _rect(c, w * 0.03, h * 0.05, w * 0.03 + 6 * s * 7 + 4 * s, h * 0.05 + 11 * s, (0.78, 0.13, 0.12), alpha=0.95)
    _draw_text(c, "PAGASA", w * 0.03 + 2 * s, h * 0.05 + 2 * s, s, (0.98, 0.97, 0.95))
    _rect(c, w * 0.80, h * 0.05, w * 0.97, h * 0.05 + 11 * s, (0.05, 0.10, 0.20), alpha=0.85)
    _draw_text(c, "6:42 PM", w * 0.885, h * 0.05 + 2 * s, s, (0.98, 0.96, 0.88), center=True)
    # Lower-third chyron
    y_band = h * 0.70
    _rect(c, 0, y_band, w, h * 0.905, (0.04, 0.12, 0.27), alpha=0.92)
    _rect(c, 0, y_band, w, y_band + s, (0.96, 0.70, 0.22))
    tab = 6 * 6 * (s + 1) + 3 * s
    _rect(c, w * 0.025, y_band + 4 * s, w * 0.025 + tab, y_band + 16 * s, (0.78, 0.13, 0.12))
    _draw_text(c, "BABALA", w * 0.025 + 2 * s, y_band + 6 * s, s + 1, (0.98, 0.97, 0.95))
    _draw_text(c, "PAGASA WEATHER ADVISORY", w * 0.045 + tab, y_band + 5 * s, s + 1, (0.98, 0.98, 0.96))
    _draw_text(c, "VISAYAS / SOGOD BAY", w * 0.045 + tab, y_band + 17 * s, s, (0.96, 0.78, 0.36))
    # Ticker
    _rect(c, 0, h * 0.905, w, h, (0.92, 0.91, 0.88))
    _draw_text(c, "SIGNAL NO. 1 - SOUTHERN LEYTE - SMALL BOATS STAY ASHORE", w * 0.02, h * 0.905 + 3 * s, s, (0.08, 0.12, 0.22))
    _crt(c, yy, xx)
    return c


def _feed_news(w: int, h: int) -> np.ndarray:
    """Local evening news: live coastal shot behind a studio frame, map inset and lower-third chyron."""
    yy, xx = _grid(w, h)
    sea = _crop_aspect(_load_original("coastal-seascape.jpg"), w / h, bias_x=0.42)
    c = np.clip(_resize(sea, w, h) * 0.88 + 0.01, 0.0, 1.0)
    # Studio window frame: dark set pieces at both edges with a lit strip
    _rect(c, 0, 0, w * 0.035, h, (0.06, 0.08, 0.13))
    _rect(c, w * 0.965, 0, w, h, (0.06, 0.08, 0.13))
    _rect(c, w * 0.035, 0, w * 0.040, h, (0.40, 0.58, 0.80), alpha=0.8)
    _rect(c, w * 0.960, 0, w * 0.965, h, (0.40, 0.58, 0.80), alpha=0.8)
    # Map inset (real satellite) upper right
    ix0, iy0, ix1, iy1 = int(w * 0.60), int(h * 0.12), int(w * 0.93), int(h * 0.56)
    sat = _crop_aspect(_load_original("weather-satellite.jpg"), (ix1 - ix0) / (iy1 - iy0), bias_x=0.55, bias_y=0.55)
    _rect(c, ix0 - 4, iy0 - 4, ix1 + 4, iy1 + 4, (0.94, 0.95, 0.97))
    c[iy0:iy1, ix0:ix1] = _resize(sat, ix1 - ix0, iy1 - iy0)
    s = max(2, int(round(h / 140)))
    _rect(c, ix0, iy1 - 12 * s, ix1, iy1, (0.04, 0.12, 0.27), alpha=0.88)
    _draw_text(c, "SOGOD BAY", (ix0 + ix1) * 0.5, iy1 - 10 * s, s, (0.98, 0.96, 0.90), center=True)
    # Channel bug
    _rect(c, w * 0.06, h * 0.06, w * 0.06 + 13 * 6 * s, h * 0.06 + 11 * s, (0.04, 0.12, 0.27), alpha=0.9)
    _draw_text(c, "BAYBAYON TV", w * 0.06 + 2 * s, h * 0.06 + 2 * s, s, (0.98, 0.96, 0.90))
    # Lower third
    y0 = h * 0.68
    _rect(c, w * 0.035, y0, w * 0.965, y0 + 20 * s, (0.96, 0.96, 0.95))
    _rect(c, w * 0.035, y0, w * 0.17, y0 + 20 * s, (0.80, 0.12, 0.11))
    _draw_text(c, "LIVE", w * 0.1025, y0 + 4 * s, s + 1, (0.99, 0.98, 0.96), center=True)
    _draw_text(c, "BALITA SA BAYBAYON - LIVE", w * 0.19, y0 + 4 * s, s + 1, (0.05, 0.12, 0.26))
    _rect(c, w * 0.035, y0 + 20 * s, w * 0.965, y0 + 33 * s, (0.04, 0.12, 0.27))
    _draw_text(c, "SOUTHERN LEYTE - 6:42 PM", w * 0.19, y0 + 23 * s, s, (0.96, 0.78, 0.36))
    _crt(c, yy, xx)
    return c


def _tile_tv_screen(rng, yy, xx):
    """(1,1) Two broadcast feeds stacked in the tile; the feed quads map each to the whole screen."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.05, 0.06, 0.08), rough=0.14, metal=0.08)
    fw, fh = _face_canvas(TV_FEED_ASPECT, base=CELL * 2)
    rx0, rx1 = int(math.floor(TV_FEED_X[0])) - 3, int(math.ceil(TV_FEED_X[1])) + 3
    for feed, (ry0, ry1) in ((_feed_news(fw, fh), TV_NEWS_Y), (_feed_weather(fw, fh), TV_WEATHER_Y)):
        y0, y1 = int(math.floor(ry0)) - 3, int(math.ceil(ry1)) + 3
        c[y0:y1, rx0:rx1] = _resize(feed, rx1 - rx0, y1 - y0)
        r[y0:y1, rx0:rx1] = 0.12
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


# Fridge-door decals packed in tile (1,3), in tile pixels (x0, y0, x1, y1). build_barangay_house.py sizes each
# decal box to the same proportions so nothing is stretched.
FRIDGE_DECALS: dict[str, tuple[int, int, int, int]] = {
    "fridge_badge": (16, 16, 496, 76),
    "fridge_list": (16, 96, 200, 336),
    "fridge_photo": (220, 96, 380, 216),
    "fridge_calendar": (220, 236, 360, 436),
    "fridge_sogod": (400, 96, 496, 192),
    "fridge_leyte": (400, 212, 496, 308),
    "fridge_drawing": (16, 356, 200, 496),
    "fridge_fish": (380, 336, 496, 452),
}


def _tile_fridge_magnets(rng, yy, xx):
    """(1,3) Fridge door details: brand badge, grocery list, photo, calendar and souvenir magnets."""
    c, r, m, h, ao = _make_canvas(CELL, bg=(0.90, 0.88, 0.82), rough=0.45)
    # Brand badge: brushed chrome plate with recessed lettering
    x0, y0, x1, y1 = FRIDGE_DECALS["fridge_badge"]
    _rect(c, x0, y0, x1, y1, (0.70, 0.71, 0.70), r=r, rv=0.24, m=m, mv=0.85, h=h, hv=0.62)
    brush = rng.normal(0.0, 0.02, size=(y1 - y0, 1)).astype(np.float32)
    c[y0:y1, x0:x1] = np.clip(c[y0:y1, x0:x1] + brush[..., None], 0.0, 1.0)
    _border(c, x0, y0, x1, y1, 4, (0.46, 0.47, 0.47), h=h, hv=0.70)
    _draw_text(c, "ARCTICO 2-DOOR", (x0 + x1) * 0.5, y0 + 16, 4, (0.16, 0.18, 0.21), center=True, h=h, hv=0.40)
    # Lined grocery list held by a red round magnet
    x0, y0, x1, y1 = FRIDGE_DECALS["fridge_list"]
    _rect(c, x0, y0, x1, y1, (0.96, 0.95, 0.89), r=r, rv=0.80)
    for ly in range(y0 + 42, y1 - 8, 22):
        _rect(c, x0 + 8, ly, x1 - 8, ly + 2, (0.62, 0.74, 0.86))
    _rect(c, x0 + 22, y0, x0 + 24, y1, (0.86, 0.46, 0.44))
    for i, word in enumerate(("BIGAS", "ITLOG", "SARDINAS", "KAPE", "ASUKAL", "SABON", "TOYO")):
        _draw_text(c, word, x0 + 32, y0 + 26 + i * 22, 2, (0.14, 0.22, 0.46))
    _ellipse(c, yy, xx, (x0 + x1) * 0.5, y0 + 14, 13, 13, (0.80, 0.16, 0.14), h=h, hv=0.80, r=r, rv=0.30)
    # Family snapshot magnet (staged family photo) with white print border
    x0, y0, x1, y1 = FRIDGE_DECALS["fridge_photo"]
    _rect(c, x0, y0, x1, y1, (0.95, 0.94, 0.90), r=r, rv=0.40)
    photo = _crop_aspect(_load_original("family-photo-staged.png"), (x1 - x0 - 16) / (y1 - y0 - 16))
    c[y0 + 8:y1 - 8, x0 + 8:x1 - 8] = _print_tone(_resize(photo, x1 - x0 - 16, y1 - y0 - 16), fade=0.06, sat=0.80)
    r[y0 + 8:y1 - 8, x0 + 8:x1 - 8] = 0.25
    # Sari-sari store calendar magnet
    x0, y0, x1, y1 = FRIDGE_DECALS["fridge_calendar"]
    _rect(c, x0, y0, x1, y1, (0.97, 0.96, 0.92))
    _rect(c, x0, y0, x1, y0 + 46, (0.18, 0.40, 0.30))
    _draw_text(c, "ALING NENA", (x0 + x1) * 0.5, y0 + 8, 2, (0.98, 0.96, 0.86), center=True)
    _draw_text(c, "SARI-SARI", (x0 + x1) * 0.5, y0 + 26, 2, (0.96, 0.84, 0.40), center=True)
    _draw_text(c, "NOV 2026", (x0 + x1) * 0.5, y0 + 56, 2, (0.70, 0.18, 0.14), center=True)
    for row in range(5):
        for col in range(7):
            day = row * 7 + col + 1
            if day > 30:
                continue
            gx, gy = x0 + 8 + col * 18, y0 + 80 + row * 22
            _draw_text(c, str(day), gx + 9, gy, 1, (0.70, 0.18, 0.14) if col == 0 else (0.18, 0.20, 0.22), center=True)
    # Souvenir magnets
    x0, y0, x1, y1 = FRIDGE_DECALS["fridge_sogod"]
    _rect(c, x0, y0, x1, y1, (0.20, 0.52, 0.66), h=h, hv=0.70, r=r, rv=0.30)
    _rect(c, x0, y0 + 56, x1, y1, (0.86, 0.78, 0.58), h=h, hv=0.70)
    _ellipse(c, yy, xx, x0 + 66, y0 + 24, 12, 12, (0.98, 0.84, 0.36))
    _draw_text(c, "SOGOD", (x0 + x1) * 0.5, y0 + 68, 2, (0.18, 0.24, 0.30), center=True)
    _border(c, x0, y0, x1, y1, 4, (0.94, 0.93, 0.88), h=h, hv=0.75)
    x0, y0, x1, y1 = FRIDGE_DECALS["fridge_leyte"]
    _rect(c, x0, y0, x1, y1, (0.74, 0.20, 0.17), h=h, hv=0.70, r=r, rv=0.30)
    _draw_text(c, "I", (x0 + x1) * 0.5, y0 + 12, 3, (0.98, 0.96, 0.90), center=True)
    _ellipse(c, yy, xx, (x0 + x1) * 0.5 - 7, y0 + 50, 9, 9, (0.98, 0.96, 0.90))
    _ellipse(c, yy, xx, (x0 + x1) * 0.5 + 7, y0 + 50, 9, 9, (0.98, 0.96, 0.90))
    _poly(c, yy, xx, [((x0 + x1) * 0.5 - 16, y0 + 53), ((x0 + x1) * 0.5 + 16, y0 + 53), ((x0 + x1) * 0.5, y0 + 70)], (0.98, 0.96, 0.90))
    _draw_text(c, "LEYTE", (x0 + x1) * 0.5, y0 + 76, 2, (0.98, 0.96, 0.90), center=True)
    # Child's crayon boat drawing
    x0, y0, x1, y1 = FRIDGE_DECALS["fridge_drawing"]
    _rect(c, x0, y0, x1, y1, (0.97, 0.96, 0.92))
    _rect(c, x0 + 6, y0 + 84, x1 - 6, y1 - 6, (0.40, 0.66, 0.80))
    _poly(c, yy, xx, [(x0 + 50, y0 + 80), (x0 + 140, y0 + 80), (x0 + 126, y0 + 100), (x0 + 64, y0 + 100)], (0.70, 0.34, 0.20))
    _poly(c, yy, xx, [(x0 + 96, y0 + 24), (x0 + 96, y0 + 78), (x0 + 136, y0 + 74)], (0.98, 0.97, 0.92))
    _line(c, yy, xx, x0 + 96, y0 + 22, x0 + 96, y0 + 80, 3.0, (0.30, 0.22, 0.16))
    _ellipse(c, yy, xx, x0 + 30, y0 + 28, 14, 14, (0.96, 0.80, 0.26))
    _draw_text(c, "PAPA", x0 + 140, y0 + 14, 2, (0.20, 0.30, 0.60), center=True)
    # Fish-shaped souvenir magnet
    x0, y0, x1, y1 = FRIDGE_DECALS["fridge_fish"]
    _rect(c, x0, y0, x1, y1, (0.90, 0.88, 0.82))
    _ellipse(c, yy, xx, x0 + 52, y0 + 58, 40, 24, (0.96, 0.66, 0.20), h=h, hv=0.75, r=r, rv=0.28)
    _poly(c, yy, xx, [(x0 + 88, y0 + 58), (x1 - 4, y0 + 34), (x1 - 4, y0 + 82)], (0.92, 0.50, 0.16), h=h, hv=0.72)
    _ellipse(c, yy, xx, x0 + 30, y0 + 52, 5, 5, (0.08, 0.08, 0.10))
    _draw_text(c, "BAKUNAWA", (x0 + x1) * 0.5, y0 + 92, 1, (0.18, 0.24, 0.30), center=True)
    _add_paper_grain(rng, c, h, 0.012)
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
        [_tile_book_notebook, _tile_fridge_magnets, _tile_welcome_plaque, _tile_kids_sea_drawing],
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


# ---------------------------------------------------------------------------
# Wall prints: a 2048x2048 2x2 atlas of 1024 px cells for the framed prints read up close
# ---------------------------------------------------------------------------
PRINTS_DIR = Path(__file__).resolve().parent.parent / "prints"
PRINT_ATLAS_SIZE = 2048
PRINT_CELL = 1024
# (col, row) of each print; row 0 is the top of the PNG. make_prints.py paints them at their frames' proportions.
WALL_PRINTS = {"calendar-nov": (0, 0), "katibayan": (1, 0), "tide-chart": (0, 1)}


def _load_print(name: str) -> np.ndarray:
    global ORIGINALS_DIR
    saved, ORIGINALS_DIR = ORIGINALS_DIR, PRINTS_DIR
    try:
        return _load_original(name)
    finally:
        ORIGINALS_DIR = saved


def gen_wall_prints(rng: np.random.Generator, height_to_normal, pack_surface, to_u8_color):
    """Pack the Pillow-painted prints (see make_prints.py) into the `wall-prints` atlas with paper PBR channels.

    Each print is squeezed into its square cell; the frame's face UVs restore its proportions.
    """
    size, cell = PRINT_ATLAS_SIZE, PRINT_CELL
    color = np.full((size, size, 3), 0.92, dtype=np.float32)
    lum = np.full((size, size), 0.92, dtype=np.float32)
    for name, (col, row) in WALL_PRINTS.items():
        img = _resize(_load_print(name + ".png"), cell, cell)
        y0, x0 = row * cell, col * cell
        color[y0:y0 + cell, x0:x0 + cell] = img
        lum[y0:y0 + cell, x0:x0 + cell] = img @ np.array([0.30, 0.59, 0.11], dtype=np.float32)
    grain = rng.normal(0.0, 1.0, size=(size, size)).astype(np.float32)
    # Matte uncoated paper with slightly glossier ink; printed ink sits a hair proud of the sheet.
    rough = np.clip(0.80 - 0.10 * (1.0 - lum) + 0.02 * grain, 0.0, 1.0)
    metal = np.zeros((size, size), dtype=np.float32)
    ao = np.ones((size, size), dtype=np.float32)
    height = np.clip(0.50 + 0.012 * grain + 0.02 * (1.0 - lum), 0.0, 1.0)
    return to_u8_color(color), pack_surface(rough, metal, ao), height_to_normal(height, strength=0.8)
