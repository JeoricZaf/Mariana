"""Paint the original Alumahan texture set with Pillow (no downloaded imagery)."""
from pathlib import Path
import math
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "textures"
OUT.mkdir(exist_ok=True)


def clamp(x):
    return max(0, min(255, round(x)))


def save_set(name, size, color_fn, surface_fn):
    w, h = size
    color = Image.new("RGB", size)
    surface = Image.new("RGB", (min(w, 512), min(h, 512)))
    normal = Image.new("RGB", (min(w, 512), min(h, 512)), (128, 128, 255))
    color.putdata([tuple(map(clamp, color_fn(x / (w - 1), y / (h - 1))))
                   for y in range(h) for x in range(w)])
    sw, sh = surface.size
    surface.putdata([tuple(map(clamp, surface_fn(x / (sw - 1), y / (sh - 1))))
                     for y in range(sh) for x in range(sw)])
    for suffix, image in (("color", color), ("surface", surface), ("normal", normal)):
        image.save(OUT / f"{name}-{suffix}.png", optimize=True)


def skin(u, v):
    # Circular section: UV seam at the back, belly at v=.5.
    a = min(v, 1 - v) * 2
    shimmer = 4 * math.sin(170 * u + 19 * v) + 3 * math.sin(310 * u - 54 * v)
    if a < .38:
        t = a / .38
        base = (17 + 27 * t, 67 + 44 * t, 83 + 46 * t)
    elif a < .61:
        t = (a - .38) / .23
        base = (44 + 130 * t, 111 + 94 * t, 129 + 84 * t)
    else:
        t = min(1, (a - .61) / .25)
        base = (174 + 39 * t, 205 + 24 * t, 213 + 20 * t)
    # Irregular transverse waves, strongest on the dorsal half; head stays clean.
    phase = 25.5 * u + .46 * math.sin(29 * u) + .42 * math.sin(14 * a + 19 * u)
    wave = max(0, math.cos(2 * math.pi * phase)) ** 8
    bands = wave * max(0, min(1, (.56 - a) / .34)) * (1 if .08 < u < .76 else 0)
    # Broken charcoal spots around the lower edge of the band field.
    spots = 0
    for row in (.31, .365):
        q = a - row - .006 * math.sin(63 * u)
        if abs(q) < .012:
            spots = max(spots, max(0, math.cos(2 * math.pi * (39 * u + row * 11))) ** 18 * (1 - abs(q) / .012))
    shade = bands * .73 + spots * .31
    scale = 1 - shade
    line = 5 * math.exp(-((a - .59) / .022) ** 2)
    return (base[0] * scale + shimmer + line,
            base[1] * scale + shimmer + line,
            base[2] * scale + shimmer + line)


def skin_surface(u, v):
    a = min(v, 1 - v) * 2
    return (83 if a < .42 else 104, 38 if a < .42 else 18, 248)


def fin(u, v):
    ray = 14 * max(0, math.cos(2 * math.pi * (18 * u + 2 * v))) ** 8
    edge = 1 - .20 * (v ** 4)
    return ((31 + ray) * edge, (77 + ray) * edge, (92 + ray) * edge)


def detail(u, v):
    if u < 1 / 3:
        return (8, 17, 22)  # pupils, mouth
    if u < 2 / 3:
        return (164, 157, 99)  # iridescent iris rim
    return (36, 80, 91)  # gill border


save_set("mackerel-skin", (1024, 512), skin, skin_surface)
save_set("mackerel-fin", (512, 512), fin, lambda u, v: (112, 22, 245))
save_set("mackerel-detail", (256, 256), detail, lambda u, v: (105, 8, 240))
print("Painted 9 PNG maps in", OUT)
