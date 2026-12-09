"""Build Papa's buri hat hanging by its chin cord from a nail (one `Hung` collection) and save papa-hat.blend.

  "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/papa-hat/model.py

Origin on the wall plane at the hat's axis; Blender +X (runtime +Z) points out of the wall. The brim rests on the
wall and the crown faces the room; the nail sits above, so the cord pulls the hat a few degrees crooked.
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
NAIL_Z = .238
START = math.radians(-40) - 2 * math.pi * SPLIT_U  # the mended split ends up at the lower right


def ring(angle_deg, radius, x):
    a = math.radians(angle_deg)
    return (x, radius * math.cos(a), radius * math.sin(a))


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
    band = kit.lathe(group, "Band", cloth, [(.1004, .0315), (.1008, .0330), (.0994, .0545), (.0984, .0560)], 72,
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
    kit.save(HERE, "papa-hat.blend")
