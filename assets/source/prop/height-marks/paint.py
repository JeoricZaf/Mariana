"""Paint the boys' height board beside the bedroom door frame, in two looks.

  python assets/source/prop/height-marks/paint.py

Papa nailed a cream-painted plank beside the frame and painted a centimetre scale on it; Maria marks the boys on it.
Writes textures/board-day1-color.png (Day 1: Carlo is eight and Vincent six, both marked this morning) and
textures/board-grown-color.png (sixteen years on: Carlo's marks stop at eighteen, Vincent's keep climbing).
Marks carry ages, never years.
"""
from pathlib import Path
import math
import random
import sys

import numpy as np
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "houses/barangay-house/scripts"))
import make_prints as mp  # noqa: E402

BOARD_W, BOARD_H, BOARD_FLOOR = .12, 1.25, .65  # metres; the board's foot is .65 m above the floor (model.py too)
W, H = 288, 3000
PX = H / BOARD_H
CARLO = {3: .95, 4: 1.02, 5: 1.09, 6: 1.15, 7: 1.21, 8: 1.27, 9: 1.32, 10: 1.37, 11: 1.42, 12: 1.48, 13: 1.55,
         14: 1.61, 15: 1.65, 16: 1.67, 17: 1.68, 18: 1.69}
VINCENT = {2: .86, 3: .94, 4: 1.01, 5: 1.08, 6: 1.14, 7: 1.19, 8: 1.25, 9: 1.30, 10: 1.36, 11: 1.42, 12: 1.49,
           13: 1.56, 14: 1.63, 15: 1.68, 16: 1.71, 17: 1.73, 18: 1.74, 19: 1.75, 20: 1.76}
CREAM = (232, 224, 198)


def y_of(height: float) -> float:
    return H - (height - BOARD_FLOOR) * PX


def board(seed: int, years: float) -> Image.Image:
    """Cream enamel over plank grain, chipped at the edges; `years` darkens it and adds handling grime."""
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    grain = np.sin(xx * .21 + np.sin(yy * .004) * 6 + rng.normal(0, .2)) * 3 + rng.normal(0, 2.2, (H, W))
    base = np.array(CREAM, np.float32) * (1 - .10 * years)
    arr = base[None, None, :] + grain[..., None]
    # Grime where hands reach for the door frame, a little higher every year.
    hand = np.exp(-((yy - y_of(1.05)) / (H * .10)) ** 2) * .10 * years
    arr = arr * (1 - hand[..., None]) + np.array([120, 100, 74], np.float32) * hand[..., None]
    img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")
    d = ImageDraw.Draw(img)
    r = random.Random(seed)
    for _ in range(int(14 + 30 * years)):  # chips showing the plank underneath, mostly along the edges
        x = r.choice((r.uniform(0, 8), r.uniform(W - 8, W))) if r.random() < .85 else r.uniform(0, W)
        y, s = r.uniform(0, H), r.uniform(2, 4 + 4 * years)
        d.polygon([(x + s * math.cos(a) * r.uniform(.5, 1), y + s * math.sin(a) * r.uniform(.5, 1))
                   for a in np.linspace(0, 2 * math.pi, 7)[:-1]], fill=(156, 120, 80))
    # Papa's painted scale down the right edge: a tick every centimetre, numbers every ten.
    paint = (70, 62, 54)
    for cm in range(int(BOARD_FLOOR * 100) + 1, int((BOARD_FLOOR + BOARD_H) * 100)):
        y = y_of(cm / 100)
        length = 26 if cm % 10 == 0 else 16 if cm % 5 == 0 else 9
        d.line((W - 4 - length, y, W - 4, y), fill=paint, width=3 if cm % 10 == 0 else 2)
        if cm % 10 == 0:  # numbers stand sideways, as Papa painted them, to leave room for the names
            number = Image.new("RGBA", (64, 26), (0, 0, 0, 0))
            mp.text(ImageDraw.Draw(number), (32, 13), str(cm), mp.font("sans-bold", 22), paint + (255,))
            number = number.rotate(90, expand=True)
            img.paste(number, (W - 56, int(y - number.height / 2)), number)
    mp.text(d, (W * .40, y_of(1.94)), "SUKATAN", mp.font("sc", 32), (150, 46, 40), spacing=3)
    d.line((14, y_of(1.92), W - 14, y_of(1.92)), fill=(150, 46, 40), width=3)
    return img


def mark(d, height, side, label, pen, hand, size=28, fade=1.0, lean=0, crowded=False):
    """One ruled line at the top of a head and the name beside it; a crowded mark gets just its age, at the far end."""
    y = y_of(height)
    col = tuple(int(c + (CREAM[i % 3] - c) * (1 - fade)) for i, c in enumerate(pen[:3])) + (230,)
    x0, x1 = (8, W * .44) if side == "left" else (W * .46, W - 58)
    d.line((x0, y + lean, x1, y - lean), fill=col, width=4)
    if crowded:
        label = label.split()[-1]
        tx, anchor = (x1 - 2, "lm") if side == "left" else (x0 - 2, "rm")
        mp.text(d, (tx + (6 if side == "left" else -4), y), label, hand(size - 4), col, anchor=anchor)
        return
    tx, anchor = (x0 + 4, "ld") if side == "left" else (x1 - 2, "rd")
    mp.text(d, (tx, y - 5), label, hand(size), col, anchor=anchor)


def caveat(size):
    return mp.font("caveat", size, "Bold")


def kalam(size):
    return mp.font("kalam", size)


def day1() -> Image.Image:
    img = board(7, 0)
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for age in range(3, 9):
        mark(d, CARLO[age], "left", f"Carlo {age}" + ("!" if age == 8 else ""), (30, 44, 150), caveat,
             fade=1 if age == 8 else .72, lean=(age % 3) - 1)
    for age in range(2, 7):
        mark(d, VINCENT[age], "right", f"Vince {age}", (170, 40, 46), caveat, fade=1 if age == 6 else .72, lean=1 - (age % 3))
    img.paste(mp.ink_bleed(layer, .8), (0, 0), mp.ink_bleed(layer, .8))
    return img


def grown() -> Image.Image:
    img = board(7, 1)
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for age, h in CARLO.items():
        fade = .45 if age <= 8 else .62 if age < 15 else .8
        mark(d, h, "left", f"Carlo {age}", (30, 44, 150), caveat, fade=fade, lean=(age % 3) - 1,
             crowded=age in (16, 17))
    d.line((8, y_of(CARLO[18]) + 10, W * .44, y_of(CARLO[18]) + 10), fill=(30, 44, 150, 200), width=2)
    for age, h in VINCENT.items():
        if age >= 19:
            continue
        fade = .45 if age <= 6 else .62 if age < 15 else .8
        mark(d, h, "right", f"Vince {age}", (170, 40, 46), caveat, fade=fade, lean=1 - (age % 3),
             crowded=age in (16, 17))
    # Vincent marked the last two himself, in his own hand, the second one gloating.
    mark(d, VINCENT[19], "right", "V 19", (20, 20, 24), kalam, size=26, fade=.85, crowded=True)
    y = y_of(VINCENT[20])
    d.line((8, y, W - 58, y - 2), fill=(20, 20, 24, 235), width=5)
    mp.text(d, (W - 60, y - 6), "V 20", kalam(26), (20, 20, 24, 235), anchor="rd")
    mp.text(d, (10, y - 40), "lagpas na kay Kuya!", kalam(22), (20, 20, 24, 235), anchor="ld")
    img.paste(mp.ink_bleed(layer, .8), (0, 0), mp.ink_bleed(layer, .8))
    return mp.age(img, 9, .5)


if __name__ == "__main__":
    out = HERE / "textures"
    out.mkdir(exist_ok=True)
    day1().save(out / "board-day1-color.png", optimize=True)
    grown().save(out / "board-grown-color.png", optimize=True)
    print("wrote", out / "board-day1-color.png", out / "board-grown-color.png")
