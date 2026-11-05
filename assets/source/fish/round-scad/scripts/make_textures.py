"""Original painted maps for the Fifth Tide round scad."""
from pathlib import Path
from PIL import Image
import math
import shutil

ROOT = Path(__file__).resolve().parents[1]
TEXTURES = ROOT / "textures"
STAGED = ROOT / "staged"
TEXTURES.mkdir(exist_ok=True)
STAGED.mkdir(exist_ok=True)


def clamp(x):
    return max(0, min(255, round(x)))


def save(name, kind, width, height, pixel):
    img = Image.new("RGB", (width, height))
    img.putdata([tuple(clamp(v) for v in pixel(x / (width - 1), y / (height - 1)))
                 for y in range(height) for x in range(width)])
    target = TEXTURES / f"round-scad-{name}-{kind}.png"
    img.save(target, optimize=True)
    shutil.copy2(target, STAGED / target.name)


def body_color(u, v):
    # V goes around the body: top at .25, belly at .75.
    top = max(0, -math.sin(2 * math.pi * v)) ** .6
    belly = max(0, math.sin(2 * math.pi * v))
    shoulder = max(0, 1 - abs(top - .30) / .28)
    shimmer = 6 * math.sin(180 * u + 20 * v) + 4 * math.sin(610 * u - 38 * v)
    base = (143 - 119 * top + 65 * belly,
            163 - 92 * top + 63 * belly,
            164 - 77 * top + 61 * belly)
    gold = 10 * shoulder * (1 - u * .4)
    # Dark, narrow dorsal stripe and a pale blue-green shoulder.
    stripe = 10 * max(0, (top - .83) / .17)
    return (base[0] + shimmer - stripe + gold,
            base[1] + shimmer - stripe * .7 + gold,
            base[2] + shimmer - stripe * .25)


def body_surface(u, v):
    top = max(0, -math.sin(2 * math.pi * v))
    return (82 + 20 * top, 38 + 16 * top, 236)


def body_normal(u, v):
    wave = 2 * math.sin(140 * u + 13 * math.sin(16 * v))
    return (128 + wave, 128 + .5 * wave, 255)


def fin_color(u, v):
    rays = max(0, math.sin(82 * u + 8 * v)) ** 16
    edge = max(0, (v - .72) / .28)
    return (68 + 31 * (1-v) - 18 * rays - 15 * edge,
            113 + 35 * (1-v) - 22 * rays - 18 * edge,
            128 + 26 * (1-v) - 20 * rays - 12 * edge)


def fin_surface(u, v):
    return (118, 18, 230)


def fin_normal(u, v):
    ray = 6 * math.cos(82 * u + 8 * v)
    return (128 + ray, 128, 254)


def detail_color(u, v):
    # Atlas bands: scute, gill, iris, pupil, eye white.
    if u < .2:
        glint = 18 * math.sin(30 * v)
        return (169 + glint, 190 + glint, 191 + glint)
    if u < .4:
        return (33, 70, 78)
    if u < .6:
        return (195 + 18 * math.sin(v * 35), 155, 76)
    if u < .8:
        return (9, 19, 25)
    return (207, 220, 215)


def detail_surface(u, v):
    return (68 if u >= .4 else 102, 58 if u < .2 else 7, 242)


def flat_normal(u, v):
    return (128, 128, 255)


for name, funcs in {
    "skin": (body_color, body_surface, body_normal),
    "fin": (fin_color, fin_surface, fin_normal),
    "detail": (detail_color, detail_surface, flat_normal),
}.items():
    save(name, "color", 1024 if name == "skin" else 512, 512, funcs[0])
    save(name, "surface", 512, 512, funcs[1])
    save(name, "normal", 512, 512, funcs[2])
