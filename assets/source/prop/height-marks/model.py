"""Build the boys' height board beside the bedroom door frame: `Day1` and `Grown` collections.

  "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/height-marks/model.py

Origin on the wall plane at the board's foot; Blender +X (runtime +Z) points out of the wall. A cream-painted plank,
0.12 m wide and 1.25 m tall, held by four nails; only its painted face differs between the looks.
"""
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[3] / "tools/asset_pipeline"))
import prop_kit as kit  # noqa: E402

BOARD_W, BOARD_H, DEPTH = .12, 1.25, .016  # paint.py uses the same size


def board(group, look, face, edge, iron):
    hw = BOARD_W / 2
    verts = [(0, -hw, 0), (0, hw, 0), (DEPTH, hw, 0), (DEPTH, -hw, 0),
             (0, -hw, BOARD_H), (0, hw, BOARD_H), (DEPTH, hw, BOARD_H), (DEPTH, -hw, BOARD_H)]
    kit.faces(group, f"{look} board face", face, [verts[3], verts[2], verts[6], verts[7]], [(0, 1, 2, 3)],
              [(0, 0), (1, 0), (1, 1), (0, 1)])
    kit.faces(group, f"{look} board edges", edge, verts,
              [(0, 3, 7, 4), (2, 1, 5, 6), (4, 7, 6, 5), (0, 1, 2, 3), (1, 0, 4, 5)])
    for k, (y, z) in enumerate(((-.035, .045), (.035, .040), (-.033, BOARD_H - .040), (.034, BOARD_H - .046))):
        head = kit.lathe(group, f"{look} nail {k}", iron, [(.0042, 0), (.0040, .0012), (.0026, .0022)], 12, axis="X")
        cap = kit.disc(group, f"{look} nail cap {k}", iron, (.0022, 0, 0), .0026, 12, normal="X")
        kit.place([head, cap], (DEPTH, y, z))


if __name__ == "__main__":
    kit.reset()
    edge = kit.material("Cream enamel edge", (.80, .75, .62), .7)
    iron = kit.material("Nail heads", (.18, .16, .15), .5, .6)
    for look, texture in (("Day1", "board-day1-color.png"), ("Grown", "board-grown-color.png")):
        group = kit.collection(look)
        face = kit.material(f"{look} painted face", (1, 1, 1), .7, 0, HERE / "textures" / texture)
        board(group, look, face, edge, iron)
    kit.save(HERE, "height-marks.blend")
