#!/usr/bin/env python3
"""Deterministic generator for Mariana v4 coastal HUD craft textures.

Generates feathered painterly washes, hand-inked deck tool tiles, and a torn
ledger paper strip from ``src/main/resources/assets/coastal/ledger-paper.png``
directly into ``src/main/resources/assets/coastal/``.
"""
from __future__ import annotations

import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parents[4]
COASTAL = ROOT / "src" / "main" / "resources" / "assets" / "coastal"


def smooth_noise_1d(n: int, seed: int = 0, octaves: tuple[int, ...] = (4, 11, 27, 61)) -> np.ndarray:
    rng = np.random.default_rng(seed)
    x = np.linspace(0.0, 1.0, n, endpoint=False)
    out = np.zeros(n, dtype=np.float32)
    amp = 1.0
    total = 0.0
    for freq in octaves:
        phase = float(rng.uniform(0.0, 2.0 * math.pi))
        out += amp * np.sin(2.0 * math.pi * freq * x + phase)
        total += amp
        amp *= 0.52
    return out / total


def load_paper_crop(w: int, h: int) -> np.ndarray:
    src = Image.open(COASTAL / "ledger-paper.png").convert("RGBA")
    sw, sh = src.size
    box = (int(sw * 0.14), int(sh * 0.14), int(sw * 0.86), int(sh * 0.86))
    inner = src.crop(box).resize((w, h), Image.Resampling.LANCZOS)
    arr = np.array(inner, dtype=np.float32)
    arr[:, :, 0] = np.clip(arr[:, :, 0] * 1.02 + 4.0, 0.0, 255.0)
    arr[:, :, 1] = np.clip(arr[:, :, 1] * 1.02 + 4.0, 0.0, 255.0)
    arr[:, :, 2] = np.clip(arr[:, :, 2] * 1.03 + 6.0, 0.0, 255.0)
    arr[:, :, 3] = 255.0
    return arr


def make_thought_strip() -> None:
    w, h = 680, 116
    arr = load_paper_crop(w, h)
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)

    top_n = 7.0 + 2.2 * smooth_noise_1d(w, seed=22, octaves=(3, 11, 29, 67))
    bot_n = (h - 8.0) + 2.6 * smooth_noise_1d(w, seed=23, octaves=(3, 13, 31, 71))
    left_n = 14.0 + 4.5 * smooth_noise_1d(h, seed=24, octaves=(2, 7, 17, 37))
    right_n = (w - 14.0) + 4.5 * smooth_noise_1d(h, seed=25, octaves=(2, 7, 19, 41))

    sdf = np.minimum(
        np.minimum(yy - top_n[None, :], bot_n[None, :] - yy),
        np.minimum(xx - left_n[:, None], right_n[:, None] - xx),
    )
    alpha = np.clip(sdf * 0.85 + 0.4, 0.0, 1.0)

    rim = np.clip(1.0 - sdf / 5.5, 0.0, 1.0) * alpha
    for c, col in enumerate((148.0, 134.0, 112.0)):
        arr[:, :, c] = arr[:, :, c] * (1.0 - 0.25 * rim) + col * (0.25 * rim)

    band = np.exp(-((yy - 38.0) ** 2) / 0.8) * (xx > 54.0) * (xx < w - 54.0)
    for c, col in enumerate((27.0, 50.0, 63.0)):
        arr[:, :, c] = arr[:, :, c] * (1.0 - 0.16 * band) + col * (0.16 * band)

    arr[:, :, 3] = np.clip(alpha * 244.0, 0.0, 255.0)
    Image.fromarray(arr.astype(np.uint8), "RGBA").save(COASTAL / "thought-strip.png")


def make_tool_tile(active: bool = False) -> None:
    w, h = 88, 88
    rng = np.random.default_rng(43 if active else 42)
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)

    if active:
        base = np.array([24.0, 62.0, 78.0], dtype=np.float32)
        border_col = np.array([228.0, 180.0, 90.0], dtype=np.float32)
        border_alpha = 0.90
        fill_alpha = 236.0
    else:
        base = np.array([14.0, 34.0, 47.0], dtype=np.float32)
        border_col = np.array([238.0, 231.0, 214.0], dtype=np.float32)
        border_alpha = 0.42
        fill_alpha = 208.0

    arr = np.zeros((h, w, 4), dtype=np.float32)
    arr[:, :, :3] = base[None, None, :]

    row_grain = smooth_noise_1d(h, seed=51 if active else 50, octaves=(5, 14, 31))
    fine_grain = rng.normal(0.0, 2.2, (h, w))
    grad_y = (1.0 - yy / h) * 8.0 - 3.5
    for c in range(3):
        arr[:, :, c] = np.clip(arr[:, :, c] + row_grain[:, None] * 4.5 + fine_grain + grad_y, 0.0, 255.0)

    cx, cy = w / 2.0, h / 2.0
    dx = np.abs(xx - cx) - (w / 2.0 - 9.0)
    dy = np.abs(yy - cy) - (h / 2.0 - 9.0)
    dist_box = np.hypot(np.maximum(dx, 0.0), np.maximum(dy, 0.0)) + np.minimum(np.maximum(dx, dy), 0.0) - 4.5

    ang = np.arctan2(yy - cy, xx - cx)
    wobble = 0.55 * np.sin(3.0 * ang + 0.4) + 0.40 * np.sin(7.0 * ang + 1.8) + 0.25 * np.sin(13.0 * ang + 0.9)
    sdf = -(dist_box + wobble)
    alpha = np.clip(sdf * 1.2 + 0.5, 0.0, 1.0)

    stroke = np.exp(-((sdf - 1.8) ** 2) / 0.85)
    for c in range(3):
        arr[:, :, c] = arr[:, :, c] * (1.0 - border_alpha * stroke) + border_col[c] * (border_alpha * stroke)

    inner_stroke = np.exp(-((sdf - 5.2) ** 2) / 0.65)
    ia = 0.28 if active else 0.12
    for c in range(3):
        arr[:, :, c] = arr[:, :, c] * (1.0 - ia * inner_stroke) + border_col[c] * (ia * inner_stroke)

    for tx, ty in ((12.0, 12.0), (w - 12.0, 12.0), (12.0, h - 12.0), (w - 12.0, h - 12.0)):
        d_t = np.hypot(xx - tx, yy - ty)
        tack = np.clip(1.0 - d_t / 2.1, 0.0, 1.0)
        ta = 0.75 if active else 0.28
        for c, col in enumerate((228.0, 180.0, 90.0)):
            arr[:, :, c] = arr[:, :, c] * (1.0 - ta * tack) + col * (ta * tack)

    arr[:, :, 3] = np.clip(alpha * fill_alpha, 0.0, 255.0)
    name = "tool-tile-active.png" if active else "tool-tile.png"
    Image.fromarray(arr.astype(np.uint8), "RGBA").save(COASTAL / name)


def make_ink_wash(name: str, w: int, h: int, max_alpha: float = 0.76, seed: int = 70) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)

    nx = (xx / (w - 1)) * 2.0 - 1.0
    ny = (yy / (h - 1)) * 2.0 - 1.0

    low_x = 0.035 * smooth_noise_1d(h, seed=seed + 1, octaves=(2, 5))
    low_y = 0.040 * smooth_noise_1d(w, seed=seed + 2, octaves=(2, 5))

    ax = np.maximum(np.abs(nx) - (0.58 + low_x[:, None]), 0.0) / 0.42
    ay = np.maximum(np.abs(ny) - (0.34 + low_y[None, :]), 0.0) / 0.66
    r = np.hypot(ax, ay)

    t = np.clip(1.0 - r, 0.0, 1.0)
    mask = t * t * (3.0 - 2.0 * t)

    tooth = rng.normal(0.0, 0.018, (h, w))
    mask = np.clip(mask + tooth * mask * (1.0 - mask), 0.0, 1.0)

    arr = np.zeros((h, w, 4), dtype=np.float32)
    arr[:, :, 0] = 9.0 + (1.0 - np.abs(ny)) * 4.0
    arr[:, :, 1] = 25.0 + (1.0 - np.abs(ny)) * 7.0
    arr[:, :, 2] = 36.0 + (1.0 - np.abs(ny)) * 9.0
    arr[:, :, 3] = np.clip(mask * max_alpha * 255.0, 0.0, 255.0)

    img = Image.fromarray(arr.astype(np.uint8), "RGBA").filter(ImageFilter.GaussianBlur(radius=2.2))
    img.save(COASTAL / name)


def main() -> None:
    make_thought_strip()
    make_tool_tile(active=False)
    make_tool_tile(active=True)
    make_ink_wash("ink-wash-strip.png", 860, 148, max_alpha=0.82, seed=70)
    make_ink_wash("boat-wash.png", 330, 132, max_alpha=0.72, seed=80)
    make_ink_wash("prompt-wash.png", 340, 68, max_alpha=0.72, seed=90)
    print(f"Generated 6 coastal HUD textures in {COASTAL}")


if __name__ == "__main__":
    main()
