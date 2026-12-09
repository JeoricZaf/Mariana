"""Paint the old flood line on a neighbour's clapboard wall (all Days).

  python assets/source/prop/flood-line/paint.py

Writes textures/flood-line-color.png, an RGBA decal 0.60 x 0.34 m: a red line brushed across the planks where
Bagyong Sibyang's water stopped, its name in black enamel above and a note below. Decades of sun have chipped the
paint; the chips are transparent so the wall shows through. Sibyang is a made-up typhoon; no year is written.
"""
from pathlib import Path
import math
import random
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "houses/barangay-house/scripts"))
import make_prints as mp  # noqa: E402

DECAL_W, DECAL_H = .60, .34   # metres; model.py uses the same
W = 2048
H = round(W * DECAL_H / DECAL_W)
LINE_Y = .62                  # the waterline, as a fraction of the height from the top
RED, BLACK = (150, 48, 40), (40, 38, 38)


def brush_line(d, y, x0, x1, thick, seed):
    r = random.Random(seed)
    top, bottom = [], []
    for k in range(41):
        x = x0 + (x1 - x0) * k / 40
        wobble = math.sin(k * .45 + seed) * thick * .08
        top.append((x, y - thick / 2 + wobble + r.uniform(-3, 3)))
        bottom.append((x, y + thick / 2 + wobble + r.uniform(-3, 3)))
    d.polygon(top + bottom[::-1], fill=255)
    for _ in range(6):  # a few short drips where the brush was loaded too full
        x = r.uniform(x0 + 30, x1 - 30)
        length = r.uniform(.15, .55) * thick
        w = r.uniform(6, 13)
        d.rounded_rectangle((x - w / 2, y, x + w / 2, y + thick / 2 + length), radius=w / 2, fill=255)


def letters(text_, at, size, seed):
    """Brush lettering: each letter set by hand, a little crooked, its edges roughened."""
    layer = Image.new("L", (W, H), 0)
    f = mp.font("sans-bold", size)
    r = random.Random(seed)
    probe = ImageDraw.Draw(layer)
    gap = size * .10
    widths = [probe.textlength(ch, font=f) for ch in text_]
    x = at[0] - (sum(widths) + gap * (len(text_) - 1)) / 2
    for ch, w in zip(text_, widths):
        if ch != " ":
            tile = Image.new("L", (int(size * 1.6), int(size * 1.6)), 0)
            ImageDraw.Draw(tile).text((tile.width / 2, tile.height / 2), ch, font=f, fill=255, anchor="mm")
            tile = tile.rotate(r.uniform(-5, 5), resample=Image.BICUBIC)
            layer.paste(255, (int(x + w / 2 - tile.width / 2), int(at[1] - tile.height / 2 + r.uniform(-.04, .04) * size)), tile)
        x += w + gap
    rng = np.random.default_rng(seed)
    soft = np.asarray(layer.filter(ImageFilter.GaussianBlur(2.6)), np.float32) / 255
    noise = rng.normal(0, .14, soft.shape)
    return Image.fromarray(((soft + noise) > .5).astype(np.uint8) * 255)


def chips(mask: Image.Image, seed: int, amount: float) -> Image.Image:
    """Knock small flakes out of the paint, more toward the bottom where the rain splashes."""
    rng = np.random.default_rng(seed)
    low = rng.normal(0, 1, (H // 12 + 2, W // 12 + 2)).astype(np.float32)
    low = np.asarray(Image.fromarray(low).resize((W, H), Image.BICUBIC), np.float32)
    fine = rng.normal(0, 1, (H, W)).astype(np.float32)
    bias = np.linspace(0, .5, H, dtype=np.float32)[:, None]
    keep = (low * .7 + fine * .35 - bias) < (2.2 - amount * 2)
    return Image.fromarray((np.asarray(mask) > 127) & keep).convert("L").point(lambda v: 255 if v else 0)


if __name__ == "__main__":
    out = HERE / "textures"
    out.mkdir(exist_ok=True)
    line = Image.new("L", (W, H), 0)
    brush_line(ImageDraw.Draw(line), H * LINE_Y, W * .02, W * .98, H * .085, 3)
    arrow = Image.new("L", (W, H), 0)
    ad = ImageDraw.Draw(arrow)
    ax, ay = W * .045, H * LINE_Y - H * .06
    ad.polygon([(ax, ay - H * .26), (ax - W * .025, ay - H * .17), (ax + W * .025, ay - H * .17)], fill=255)
    ad.rectangle((ax - W * .007, ay - H * .18, ax + W * .007, ay), fill=255)
    name = letters("BAGYONG SIBYANG", (W * .55, H * .30), H * .150, 5)
    note = letters("UMABOT DITO ANG BAHA", (W * .52, H * .86), H * .085, 6)
    red = chips(Image.fromarray(np.maximum(np.asarray(line), np.asarray(arrow))), 11, .55)
    black = chips(Image.fromarray(np.maximum(np.asarray(name), np.asarray(note))), 12, .6)
    rng = np.random.default_rng(13)
    tone = rng.normal(0, 6, (H, W))[..., None]
    rgba = np.zeros((H, W, 4), np.float32)
    for mask, colour in ((np.asarray(red), RED), (np.asarray(black), BLACK)):
        on = mask > 127
        rgba[on, :3] = np.array(colour, np.float32)
        rgba[on, 3] = 255
    rgba[..., :3] = np.clip(rgba[..., :3] + tone * (rgba[..., 3:] > 0), 0, 255)
    # Fill hidden texels with the nearest paint colour so mipmaps never bleed black at the edges.
    covered = rgba[..., 3] > 0
    fill = np.array(RED, np.float32)
    rgba[~covered, :3] = fill
    Image.fromarray(rgba.astype(np.uint8), "RGBA").save(out / "flood-line-color.png", optimize=True)
    print("wrote", out / "flood-line-color.png")
