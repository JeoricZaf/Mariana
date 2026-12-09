"""Paint Papa's buri hat: plaited palm straw gone pale in the sun, a faded cloth band, a brim split he sewed shut
with fishing line (by the front door, Days 2-5).

  python assets/source/prop/papa-hat/paint.py

Writes textures/hat-color.png. The top 896 rows wrap the hat's lathe (u around the hat, v from the brim's edge at
the bottom to the crown's top); the bottom 128 rows are the band. model.py uses the same profile and split.
"""
from pathlib import Path
import math
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

HERE = Path(__file__).resolve().parent
W, H, HAT_H = 2048, 1024, 896
SEGMENTS = 11          # profile segments in model.py; segment 4/5 is where the brim meets the crown
SPLIT_U = .69          # where the brim split runs in from the edge (lower right once hung)


def weave() -> Image.Image:
    yy, xx = np.mgrid[0:HAT_H, 0:W].astype(np.float32)
    u, v = xx / W, 1 - yy / HAT_H
    rng = np.random.default_rng(3)
    # Diagonal plain weave: strips about 1.2 cm wide that run both ways around the hat.
    p, q = u * 96, v * 28
    a, b = p + q, p - q
    i, j = np.floor(a), np.floor(b)
    over = ((i + j) % 2) == 0
    frac = np.where(over, a - i, b - j)
    shade = .68 + .32 * np.sin(np.pi * frac)
    tone_i = rng.normal(0, 1, 400)[(i.astype(int) % 400)]
    tone_j = rng.normal(0, 1, 400)[(j.astype(int) % 400)]
    tone = np.where(over, tone_i, tone_j) * 11
    base = np.array([210, 188, 140], np.float32)
    arr = (base[None, None, :] + tone[..., None]) * shade[..., None]
    arr += rng.normal(0, 3, (HAT_H, W))[..., None]
    # Sun-bleached on top and on the brim's edge, darker where Papa's hands and sweat met the straw.
    top = np.clip((v - .55) / .45, 0, 1)
    arr = arr * (1 - .12 * top[..., None]) + np.array([236, 228, 206]) * .12 * top[..., None]
    sweat = np.exp(-((v - 5.0 / SEGMENTS) / .06) ** 2) * .30
    arr = arr * (1 - sweat[..., None]) + np.array([112, 84, 50]) * sweat[..., None]
    edge = np.exp(-(v / .05)) * .45
    arr = arr * (1 - edge[..., None]) + np.array([118, 104, 82]) * edge[..., None]
    grip = np.exp(-((u - .25) / .05) ** 2 - ((v - .25) / .14) ** 2) * .22  # where he took it off by the brim
    arr = arr * (1 - grip[..., None]) + np.array([104, 82, 56]) * grip[..., None]
    img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")
    d = ImageDraw.Draw(img)
    r = random.Random(4)
    for _ in range(700):  # frayed strip ends along the brim's edge
        x = r.uniform(0, W)
        d.line((x, HAT_H - 1, x + r.uniform(-4, 4), HAT_H - r.uniform(4, 18)), fill=(150, 130, 96), width=2)
    # The split in the brim, and the blue nylon line Papa stitched it with.
    sx = SPLIT_U * W
    top_y = HAT_H * (1 - 3.1 / SEGMENTS)
    pts = [(sx + math.sin(k * .9) * 3, HAT_H - (HAT_H - top_y) * k / 14) for k in range(15)]
    d.line(pts, fill=(64, 48, 30), width=5)
    for k in range(1, 13):
        x, y = pts[k]
        d.line((x - 14, y - 6, x + 14, y + 6), fill=(120, 176, 206), width=3)
        d.line((x - 14, y - 6, x - 15, y - 2), fill=(90, 140, 176), width=2)
    d.ellipse((pts[13][0] - 5, pts[13][1] - 5, pts[13][0] + 5, pts[13][1] + 5), fill=(110, 166, 200))  # the knot
    return img.filter(ImageFilter.GaussianBlur(.5))


def band() -> Image.Image:
    rng = np.random.default_rng(5)
    yy, xx = np.mgrid[0:H - HAT_H, 0:W].astype(np.float32)
    thread = .9 + .1 * np.sin(xx * 1.7) * np.sin(yy * 1.9)
    fade = .65 + .35 * np.clip(yy / (H - HAT_H), 0, 1)  # the sun took the top edge first
    base = np.array([148, 58, 52], np.float32)
    arr = base[None, None, :] * thread[..., None] * fade[..., None] + (1 - fade[..., None]) * 160
    arr += rng.normal(0, 4, arr.shape[:2])[..., None]
    img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")
    d = ImageDraw.Draw(img)
    for y in (18, H - HAT_H - 18):
        d.line((0, y, W, y), fill=(214, 186, 150), width=4)  # two pale stripes
    d.rectangle((W * .74, 0, W * .80, H - HAT_H), fill=(132, 50, 46))  # the knot of the band, at the side
    return img


if __name__ == "__main__":
    out = HERE / "textures"
    out.mkdir(exist_ok=True)
    img = Image.new("RGB", (W, H))
    img.paste(weave(), (0, 0))
    img.paste(band(), (0, HAT_H))
    img.save(out / "hat-color.png", optimize=True)
    print("wrote", out / "hat-color.png")
