"""Build Vincent's eight tuition receipts, fanned under a binder clip (one `Clipped` collection).

  "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/tuition-receipts/model.py

Origin under the stack's centre on the console top. The receipts lie flat and read the right way up from Blender +X
(runtime +Z), oldest at the bottom; the clip bites their far left corner, so they fan out from it.
"""
from pathlib import Path
import math
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[3] / "tools/asset_pipeline"))
import prop_kit as kit  # noqa: E402

CELL_W, CELL_H = 512, 708            # paint.py uses the same grid
W, H = CELL_W * 4, CELL_H * 2
RW, RL = .105, .145                  # one receipt: width (Blender Y) and length (Blender X)
PIVOT = (-RL / 2 + .012, -RW / 2 + .016)  # the clip's bite, near the far left corner
FAN = [-13, -9.5, -7, -3.5, -1.5, 1, 3, 4.5]  # degrees, oldest first


def receipt_uv(k):
    col, row = k % 4, k // 4
    return kit.uv_box((col * CELL_W, row * CELL_H, (col + 1) * CELL_W, (row + 1) * CELL_H), (W, H))


def sheet(k):
    """Image up is the far side (-X); the free corner lifts a little where the paper has curled."""
    def point(u, v):
        x = (.5 - v) * RL
        y = (u - .5) * RW
        lift = .0016 * max(0.0, (1 - v) * u - .35) ** 2 * 10
        return (x, y, .0007 * (k + 1) + lift + .0004 * math.sin(math.pi * u) * (1 - v))
    return point


if __name__ == "__main__":
    kit.reset()
    group = kit.collection("Clipped")
    paper = kit.material("Receipt paper", (1, 1, 1), .9, 0, HERE / "textures" / "receipts-color.png")
    black = kit.material("Binder clip", (.03, .03, .035), .35)
    steel = kit.material("Clip handles", (.72, .72, .74), .3, 1.0)
    px, py = PIVOT
    for k, angle in enumerate(FAN):
        piece = kit.surface(group, f"Receipt {k + 1}", paper, 6, 8, sheet(k), receipt_uv(k))
        kit.place([piece], (-px, -py, 0), (0, 0, 0))
        kit.place([piece], (px, py, 0), (0, 0, angle))
    # A 32 mm binder clip: a folded black steel jaw over the corner, its two wire handles folded back flat.
    top = .0007 * (len(FAN) + 1)
    jaw = kit.faces(group, "Clip jaw", black,
                    [(-.010, -.016, -.0004), (-.010, .016, -.0004), (.006, .016, top + .0006), (.006, -.016, top + .0006),
                     (-.010, -.016, top + .0100), (-.010, .016, top + .0100)],
                    [(0, 1, 2, 3), (3, 2, 5, 4), (0, 4, 5, 1), (0, 3, 4), (1, 5, 2)])
    lower = kit.faces(group, "Clip underside", black,
                      [(-.010, -.016, -.0004), (.006, -.016, -.0012), (.006, .016, -.0012), (-.010, .016, -.0004)],
                      [(0, 1, 2, 3)])
    wires = []
    for side in (-1, 1):
        y = side * .011
        wires.append(kit.tube(group, f"Clip handle {side}", steel,
                              [(-.004, y, top + .0075), (-.018, y, top + .0105), (-.034, y * 1.05, top + .0050),
                               (-.036, y * .2, top + .0040), (-.034, -y * .2, top + .0040)], .0009, 6))
    kit.place([jaw, lower, *wires], (px + .004, py + .002, 0), (0, 0, -40))
    kit.save(HERE, "tuition-receipts.blend")
