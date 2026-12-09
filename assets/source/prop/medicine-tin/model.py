"""Build the butter-cookie tin of medicine and receipts (one `Tin` collection) and save medicine-tin.blend.

  "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/medicine-tin/model.py

Origin at the centre of the tin's base; Blender +X (runtime +Z) faces the reader. The lid sits ajar, slid toward
the back, so the receipts, a blister strip and an amber bottle show in the gap. 0.14 m across, 0.09 m tall.
"""
from pathlib import Path
import math
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[3] / "tools/asset_pipeline"))
import prop_kit as kit  # noqa: E402

S = 2048
# Pixel boxes painted by paint.py (left, top, right, bottom).
REGIONS = {
    "side": (0, 0, 2048, 300), "lid_side": (0, 300, 2048, 380), "lid_top": (0, 384, 1024, 1408),
    "pile": (1024, 384, 1536, 896), "receipts": (1536, 384, 2048, 1408), "blister": (1024, 896, 1536, 1152),
    "bottle": (1024, 1152, 1536, 1408), "rx": (0, 1408, 512, 1920), "inside": (512, 1408, 1024, 1920),
}
R, H = .070, .065          # tin radius and height
LR, LH = .0725, .018       # lid radius and skirt depth


def uv(name, inset=0):
    box = REGIONS[name]
    l, t, r, b = box
    return kit.uv_box((l + inset, t + inset, r - inset, b - inset), S)


def receipt_rect(k):
    l, t, r, b = REGIONS["receipts"]
    q = (b - t) / 4
    return kit.uv_box((l, t + q * k, r, t + q * (k + 1)), S)


def curled(w, h, curl):
    """A small paper slip, curling back along its height (u across, v up)."""
    def point(u, v):
        y = (u - .5) * w
        z = v * h
        x = -curl * (v ** 2) - .004 * math.sin(u * math.pi)
        return (x, y, z)
    return point


if __name__ == "__main__":
    kit.reset()
    group = kit.collection("Tin")
    tex = HERE / "textures" / "tin-color.png"
    printed = kit.material("Printed tin", (1, 1, 1), .38, .0, tex)
    metal = kit.material("Tin inside", (1, 1, 1), .45, .0, tex)
    paper = kit.material("Receipts", (1, 1, 1), .9, 0, tex)
    amber = kit.material("Amber bottle", (1, 1, 1), .25, 0, tex)
    cap = kit.material("White cap", (.92, .92, .90), .5)
    # Body: the brand panel (second quarter of the band) faces +X, the seam hides at the back.
    start = -2 * math.pi * .375
    kit.lathe(group, "Tin wall", printed, [(R - .002, 0), (R, .003), (R, H - .004), (R - .001, H - .001), (R - .003, H)],
              64, uv_rect=uv("side", 2), start=start)
    kit.lathe(group, "Tin inner wall", metal, [(R - .003, H), (R - .004, H - .004), (R - .004, .004)], 64,
              uv_rect=uv("inside", 4))
    kit.disc(group, "Tin base", metal, (0, 0, .0005), R - .002, 64, uv("inside", 4))
    # The pile of receipts under the lid, a few slips standing in the gap, Papa's bottle and a blister strip.
    kit.disc(group, "Receipt pile", paper, (0, 0, .048), R - .0045, 48, uv("pile", 6))
    for k, (y, lean, turn, height) in enumerate(((-.026, 8, -14, .064), (.002, 13, 6, .058), (.024, 6, 18, .070))):
        slip = kit.surface(group, f"Standing receipt {k}", paper, 6, 8, curled(.042, height, .010), receipt_rect(k))
        kit.place([slip], (.046, y, .022), (0, -lean, turn))
    bottle = kit.lathe(group, "Amber bottle", amber,
                       [(.016, 0), (.016, .060), (.012, .066), (.009, .070), (.009, .074)], 32,
                       uv_rect=uv("bottle", 3), start=-math.pi * .45)
    lid_cap = kit.lathe(group, "Bottle cap", cap, [(.0095, .072), (.0105, .072), (.0105, .084), (.0095, .085)], 24)
    cap_top = kit.disc(group, "Bottle cap top", cap, (0, 0, .085), .0095, 24)
    kit.place([bottle, lid_cap, cap_top], (.030, .036, .008), (-6, 9, 0))
    strip = kit.surface(group, "Blister strip", paper, 2, 6, lambda u, v: (v * .016, (u - .5) * .040, v * .086),
                        uv("blister", 4))
    kit.place([strip], (.034, -.050, .014), (0, -22, -18))
    # The doctor's prescription, folded once, poking out from under the lid at the back.
    rx = kit.surface(group, "Prescription", paper, 4, 6,
                     lambda u, v: ((u - .5) * .060, v * .055, .050 + .006 * math.sin(v * math.pi) - (max(0, v - .7) ** 2) * .35),
                     uv("rx", 8))
    kit.place([rx], (-.010, .036, 0), (0, 0, 50))
    # The lid, slid back and resting crooked on the pile.
    skirt = kit.lathe(group, "Lid skirt", printed, [(LR, 0), (LR, LH - .002), (LR - .002, LH)], 64,
                      uv_rect=uv("lid_side", 2))
    inner = kit.lathe(group, "Lid inside", metal, [(LR - .0015, 0), (LR - .0015, LH - .002)], 64, uv_rect=uv("inside", 4))
    top = kit.disc(group, "Lid top", printed, (0, 0, LH), LR - .002, 64, uv("lid_top", 4))
    kit.place([top], (0, 0, 0), (0, 0, 90))
    kit.place([skirt, inner, top], (-.046, .006, .064), (3, -7, 14))
    kit.save(HERE, "medicine-tin.blend")
