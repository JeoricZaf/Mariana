"""Build the brownout notice stapled to a concrete power pole over a torn older one (one `Posted` collection).

  "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/brownout-notice/model.py

Origin on the pole's face at the new notice's centre; Blender +X (runtime +Z) points out of the pole. Both sheets
fit the 0.24 m face; the humid air has rippled the new one between its staples.
"""
from pathlib import Path
import math
import random
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[3] / "tools/asset_pipeline"))
import prop_kit as kit  # noqa: E402

W, H = 2048, 1464
REGIONS = {"notice": (0, 0, 1024, 1464), "old": (1030, 0, 2048, 1388)}  # paint.py uses the same
NW, NH = .21, .30           # the new notice
OW, OH = .22, .30           # the old notice, before it was torn
OLD_Y, OLD_Z = .007, -.052  # the old notice's centre


def notice(u, v):
    ripple = .0016 * math.sin(u * math.pi) * math.sin(v * math.pi * 2.2 + .4) + .0010 * math.sin(v * math.pi)
    return (.0024 + ripple, (u - .5) * NW, (v - .5) * NH)


def torn_old(group, mat):
    """What is left of the old notice: its bottom and sides, torn off in a ragged line under the new one."""
    r = random.Random(7)
    u0, v0, u1, v1 = kit.uv_box(REGIONS["old"], (W, H))
    outline = [(0.0, 0.0), (1.0, 0.0), (1.0, .74)]
    steps = 16
    for k in range(1, steps):
        u = 1 - k / steps
        outline.append((u, .70 - .22 * (k / steps) + r.uniform(-.035, .035)))
    outline.append((0.0, .50))
    verts = [(.0009, OLD_Y + (u - .5) * OW, OLD_Z + (v - .5) * OH) for u, v in outline]
    uvs = [(u0 + (u1 - u0) * u, v0 + (v1 - v0) * v) for u, v in outline]
    return kit.faces(group, "Old notice", mat, verts, [tuple(range(len(verts)))], uvs)


def strip(group, name, mat, centre, size, angle, x):
    a = math.radians(angle)
    hw, hh = size[0] / 2, size[1] / 2
    pts = [(-hw, -hh), (hw, -hh), (hw, hh), (-hw, hh)]
    verts = [(x, centre[0] + px * math.cos(a) - pz * math.sin(a), centre[1] + px * math.sin(a) + pz * math.cos(a))
             for px, pz in pts]
    return kit.faces(group, name, mat, verts, [(0, 1, 2, 3)])


if __name__ == "__main__":
    kit.reset()
    group = kit.collection("Posted")
    tex = HERE / "textures" / "notice-color.png"
    paper = kit.material("Notices", (1, 1, 1), .9, 0, tex)
    tape = kit.material("Yellowed tape", (.86, .82, .66), .3)
    steel = kit.material("Staples", (.70, .70, .72), .3, 1.0)
    torn_old(group, paper)
    kit.surface(group, "New notice", paper, 10, 14, notice, kit.uv_box(REGIONS["notice"], (W, H)))
    for side in (-1, 1):
        strip(group, f"Tape {side}", tape, (side * (NW / 2 - .013), NH / 2 - .010), (.044, .017), side * -38, .0042)
    for k, (y, z, angle) in enumerate(((-.094, .128, 8), (.095, .130, -6), (-.093, -.132, -4), (.094, -.130, 11),
                                       (.0, -.140, 2), (OLD_Y - .10, OLD_Z - .14, 6), (OLD_Y + .10, OLD_Z - .141, -9))):
        strip(group, f"Staple {k}", steel, (y, z), (.012, .0016), angle, .0046 if k < 5 else .0026)
    kit.save(HERE, "brownout-notice.blend")
