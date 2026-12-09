"""Build last year's kitchen calendar hanging from a nail by its string (one `Hanging` collection).

  "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/old-calendar/model.py

Origin on the wall plane at the calendar's centre; Blender +X (runtime +Z) points out of the wall. The page has
waved in a year of kitchen steam and its lower corner curls away from the wall.
"""
from pathlib import Path
import math
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[3] / "tools/asset_pipeline"))
import prop_kit as kit  # noqa: E402

CAL_W, CAL_H = .26, .40   # paint.py uses the same
NAIL_Z = CAL_H / 2 + .055
EYELET_Z = CAL_H / 2 - .023


def page(u, v):
    y, z = (u - .5) * CAL_W, (v - .5) * CAL_H
    wave = .0018 * math.sin(v * math.pi * 3.2 + .6) * (1 - v) + .0012 * math.sin(u * math.pi)
    curl = .022 * max(0.0, (u - .62) / .38) ** 2 * max(0.0, (.30 - v) / .30) ** 2
    return (.0022 + wave * (1 - v * .7) + curl, y, z)


if __name__ == "__main__":
    kit.reset()
    group = kit.collection("Hanging")
    printed = kit.material("Calendar print", (1, 1, 1), .85, 0, HERE / "textures" / "calendar-color.png")
    card = kit.material("Card backing", (.62, .56, .46), .9)
    string = kit.material("String", (.78, .74, .66), .9)
    iron = kit.material("Nail", (.20, .18, .17), .45, .7)
    kit.surface(group, "Calendar page", printed, 12, 24, page)
    kit.box(group, "Card backing", card, (.0011, 0, .02), (.0018, CAL_W - .006, CAL_H - .08))
    for side in (-1, 1):
        kit.tube(group, f"String {side}", string,
                 [(.0030, 0, EYELET_Z), (.0045, side * .010, EYELET_Z + .016), (.0060, side * .018, EYELET_Z + .036),
                  (.0070, side * .005, NAIL_Z - .004), (.0070, 0, NAIL_Z - .001)], .0009, 6)
    shank = kit.lathe(group, "Nail shank", iron, [(.0018, 0), (.0018, .012)], 10, axis="X")
    head = kit.lathe(group, "Nail head", iron, [(.0042, .012), (.0040, .0136), (.0024, .0143)], 14, axis="X")
    kit.place([shank, head], (0, 0, NAIL_Z))
    kit.save(HERE, "old-calendar.blend")
