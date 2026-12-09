"""Build Carlo's acceptance letter pinned to the wall with its envelope (one `Pinned` collection).

  "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/acceptance-letter/model.py

Origin on the wall plane at the letter's centre; Blender +X (runtime +Z) points out of the wall. The letter keeps
the bulge of its old tri-fold creases; the opened envelope is pinned over its lower right corner.
"""
from pathlib import Path
import math
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[3] / "tools/asset_pipeline"))
import prop_kit as kit  # noqa: E402

W, H = 2048, 1584
REGIONS = {"letter": (0, 0, 1226, 1584), "envelope": (1232, 0, 2048, 356)}  # paint.py uses the same
LW, LH = .216, .279               # short bond paper
EW, EH = .241, .105               # long envelope
LETTER_Y, LETTER_Z = -.030, .030  # letter centre on the wall
ENV_Y, ENV_Z, ENV_TILT = .058, -.128, -6


def bump(v, at, width):
    return max(0.0, 1 - abs(v - at) / width)


def smooth(t):
    t = min(1.0, max(0.0, t))
    return t * t * (3 - 2 * t)


def letter_x(u, v):
    """The letter stands off the wall along its old creases and curls at the unpinned bottom corners."""
    return (.0012 + .0060 * bump(v, 1 / 3, .30) + .0022 * bump(v, 2 / 3, .18)
            + .0035 * (1 - v) ** 3 * (abs(u - .5) * 2) ** 2)


def letter(u, v):
    return (letter_x(u, v), LETTER_Y + (u - .5) * LW, LETTER_Z + (v - .5) * LH)


def envelope(u, v):
    a = math.radians(ENV_TILT)
    ly, lz = (u - .5) * EW, (v - .5) * EH
    y = ENV_Y + ly * math.cos(a) - lz * math.sin(a)
    z = ENV_Z + ly * math.sin(a) + lz * math.cos(a)
    # Over the letter the envelope rides on it; past the letter's edges it bends back to the wall.
    over = smooth((LETTER_Y + LW / 2 + .012 - y) / .024) * smooth((z - (LETTER_Z - LH / 2 - .012)) / .024)
    lu = min(1.0, max(0.0, (y - LETTER_Y) / LW + .5))
    lv = min(1.0, max(0.0, (z - LETTER_Z) / LH + .5))
    return (.0016 + (letter_x(lu, lv) + .0012) * over + .0025 * u * (1 - v), y, z)


def pin(group, name, mat, y, z, base_x):
    head = kit.lathe(group, name + " head", mat, [(.0035, 0), (.0058, .002), (.0058, .007), (.0045, .0085)], 20, axis="X")
    collar = kit.lathe(group, name + " collar", mat, [(.0025, -.003), (.0031, 0)], 12, axis="X")
    cap = kit.disc(group, name + " cap", mat, (.0085, 0, 0), .0045, 20, normal="X")
    return kit.place([head, collar, cap], (base_x + .003, y, z))


if __name__ == "__main__":
    kit.reset()
    group = kit.collection("Pinned")
    tex = HERE / "textures" / "letter-color.png"
    paper = kit.material("Letter paper", (1, 1, 1), .9, 0, tex)
    red = kit.material("Red pushpin", (.72, .10, .10), .35)
    green = kit.material("Green pushpin", (.12, .46, .24), .35)
    kit.surface(group, "Letter", paper, 10, 30, letter, kit.uv_box(REGIONS["letter"], (W, H)))
    kit.surface(group, "Envelope", paper, 12, 6, envelope, kit.uv_box(REGIONS["envelope"], (W, H)))
    for k, side in enumerate((-1, 1)):
        y, z = LETTER_Y + side * (LW / 2 - .014), LETTER_Z + LH / 2 - .012
        pin(group, f"Letter pin {k}", red, y, z, letter_x(.5 + side * .44, .96))
    ey, ez = envelope(.08, .86)[1:]
    pin(group, "Envelope pin", green, ey, ez, envelope(.08, .86)[0])
    kit.save(HERE, "acceptance-letter.blend")
