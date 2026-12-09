"""Build the painted flood line as a decal (one `Painted` collection) and save flood-line.blend.

  "<blender>" --background --factory-startup --python-exit-code 1 --python assets/source/prop/flood-line/model.py

Origin on the wall plane at the decal's centre; Blender +X (runtime +Z) points out of the wall. One quad carrying
an RGBA map; export it as `flood-line-decal` so the game cuts the unpainted texels out with an alpha test.
"""
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[3] / "tools/asset_pipeline"))
import prop_kit as kit  # noqa: E402

DECAL_W, DECAL_H = .60, .34   # paint.py uses the same
OFFSET = .003                 # off the plank faces, against depth fighting

if __name__ == "__main__":
    kit.reset()
    group = kit.collection("Painted")
    paint = kit.material("Flood line paint", (1, 1, 1), .8, 0, HERE / "textures" / "flood-line-color.png")
    kit.surface(group, "Flood line", paint, 1, 1, lambda u, v: (OFFSET, (u - .5) * DECAL_W, (v - .5) * DECAL_H), smooth=False)
    kit.save(HERE, "flood-line.blend")
