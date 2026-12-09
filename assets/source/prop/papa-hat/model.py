"""Build Papa's buri hat in two collections (`Hung` on a nail by its chin cord, `Worn` for Day 1) and save papa-hat.blend.

  "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/papa-hat/model.py

`Hung`: origin on the wall plane at the hat's axis; Blender +X (runtime +Z) points out of the wall. The brim rests on
the wall and the crown faces the room; the nail sits above, so the cord pulls the hat a few degrees crooked.
`Worn`: upright around Blender +Z (runtime +Y) with Blender +X (runtime +Z) forward, origin at the band base on the
head axis, oval-fitted to Augustin's head with a solid brim underside and no nail.
"""
from pathlib import Path
import math
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[3] / "tools/asset_pipeline"))
import prop_kit as kit  # noqa: E402

W, H, HAT_H = 2048, 1024, 896   # paint.py uses the same atlas
SPLIT_U = .69
# (radius, distance from the wall) from the brim's edge to the crown's top: 11 segments, the band on segment 5.
PROFILE = [(.192, .003), (.182, .009), (.160, .017), (.130, .024), (.104, .029), (.099, .031), (.098, .056),
           (.096, .090), (.091, .114), (.078, .126), (.045, .133), (.015, .135)]
BAND_PROFILE = [(.1004, .0315), (.1008, .0330), (.0994, .0545), (.0984, .0560)]
NAIL_Z = .238
START = math.radians(-40) - 2 * math.pi * SPLIT_U  # the mended split ends up at the lower right
# Worn fit: oval scale (front-back along Blender +X, side-to-side along Blender +Y) and band base height.
WORN_SX, WORN_SY = 1.24, 1.07
WORN_BASE_Z = .031
WORN_THICK = .003
WORN_START = math.radians(-35) - 2 * math.pi * SPLIT_U  # mended split sits at the front-right brim


def ring(angle_deg, radius, x):
    a = math.radians(angle_deg)
    return (x, radius * math.cos(a), radius * math.sin(a))


def worn_lathe(group, name, mat, profile, segments, uv_rect, start, reverse=False):
    """Oval lathe around Blender +Z for the worn hat; `reverse=True` faces inward/downward for the underside."""
    def point(u, v):
        k = v * (len(profile) - 1)
        i = min(int(k), len(profile) - 2)
        t = k - i
        r = profile[i][0] + (profile[i + 1][0] - profile[i][0]) * t
        h = profile[i][1] + (profile[i + 1][1] - profile[i][1]) * t
        a = 2 * math.pi * u + start
        return (r * WORN_SX * math.cos(a), r * WORN_SY * math.sin(a), h - WORN_BASE_Z)
    obj = kit.surface(group, name, mat, segments, len(profile) - 1, point, uv_rect, smooth=True)
    if reverse:
        obj.data.flip_normals()
    return obj


def build_worn(straw, cloth):
    group = kit.collection("Worn")
    hat_uv = kit.uv_box((0, 0, W, HAT_H), (W, H))
    top_uv = kit.uv_box((900, 0, 940, 20), (W, H))
    band_uv = kit.uv_box((0, HAT_H, W, H), (W, H))
    # Outer woven shell + crown cap + faded cloth band.
    worn_lathe(group, "Worn Hat", straw, PROFILE, 72, hat_uv, WORN_START)
    top_z = PROFILE[-1][1] - WORN_BASE_Z
    top = kit.disc(group, "Worn Crown Top", straw, (0, 0, top_z), PROFILE[-1][0], 24, top_uv, normal="Z")
    top.scale = (WORN_SX, WORN_SY, 1)
    # Apply scale on top disc vertices directly so exported normals stay clean.
    for v in top.data.vertices:
        v.co.x *= WORN_SX
        v.co.y *= WORN_SY
    top.scale = (1, 1, 1)
    worn_lathe(group, "Worn Band", cloth, BAND_PROFILE, 72, band_uv, WORN_START)
    # Inner/underside shell so the brim and crown interior render cleanly when viewed from below (e.g. 8-year-old Carlo).
    inner = [(PROFILE[0][0], PROFILE[0][1])]
    for r, h in PROFILE:
        inner.append((max(.008, r - WORN_THICK * (1 if h > .035 else .25)), h - WORN_THICK))
    worn_lathe(group, "Worn Hat Underside", straw, inner, 72, hat_uv, WORN_START, reverse=True)
    return group


if __name__ == "__main__":
    kit.reset()
    group = kit.collection("Hung")
    tex = HERE / "textures" / "hat-color.png"
    straw = kit.material("Buri straw", (1, 1, 1), .85, 0, tex)
    cloth = kit.material("Hat band", (1, 1, 1), .9, 0, tex)
    cord = kit.material("Chin cord", (.20, .14, .09), .8)
    iron = kit.material("Nail", (.20, .18, .17), .45, .7)
    hat = kit.lathe(group, "Hat", straw, PROFILE, 72, axis="X", uv_rect=kit.uv_box((0, 0, W, HAT_H), (W, H)), start=START)
    top = kit.disc(group, "Crown top", straw, (.135, 0, 0), .015, 24, kit.uv_box((900, 0, 940, 20), (W, H)), normal="X")
    band = kit.lathe(group, "Band", cloth, BAND_PROFILE, 72,
                     axis="X", uv_rect=kit.uv_box((0, HAT_H, W, H), (W, H)), start=START)
    pieces = [hat, top, band]
    # The chin cord: tied to the band at both sides, over the brim and up to the nail.
    for side in (-1, 1):
        a0 = 90 + side * 58
        a1 = 90 + side * 40
        path = [ring(a0, .1015, .040), ring(a0, .108, .033), ring(a0 - side * 4, .150, .024),
                ring(a1, .186, .014), ring(90 + side * 22, .212, .010), (.010, side * .012, NAIL_Z - .006)]
        pieces.append(kit.tube(group, f"Chin cord {side}", cord, path, .0018, 6))
    kit.place(pieces, (0, 0, 0), (-4, 0, 0))
    shank = kit.lathe(group, "Nail shank", iron, [(.0018, 0), (.0018, .012)], 10, axis="X")
    head = kit.lathe(group, "Nail head", iron, [(.0045, .012), (.0042, .0138), (.0025, .0145)], 14, axis="X")
    kit.place([shank, head], (0, 0, NAIL_Z))
    build_worn(straw, cloth)
    kit.save(HERE, "papa-hat.blend")
