"""Check the staged tuna against the fish asset contract."""
import json
import math
from pathlib import Path

from PIL import Image

root = Path(__file__).resolve().parents[1]
model = json.loads((root / "staged/fish-tuna.g3dj").read_text(encoding="utf-8"))
assert model["id"] == "fish-tuna"
assert len(model["materials"]) <= 3
assert all(m["id"].startswith("real-") for m in model["materials"])
textures = {}
for material in model["materials"]:
    assert len(material["textures"]) == 3
    for texture in material["textures"]:
        filename = texture["filename"]
        assert Path(filename).name == filename
        path = root / "staged" / filename
        assert path.is_file()
        with Image.open(path) as image:
            image.load()
            assert image.mode in ("RGB", "RGBA")
            limit = 1024 if filename.endswith("-color.png") else 512
            assert image.width <= limit and image.height <= limit
            textures[filename] = {"size": [image.width, image.height], "mode": image.mode}

points, triangles, vertices = [], 0, 0
for mesh in model["meshes"]:
    values = mesh["vertices"]
    assert mesh["attributes"] == ["POSITION", "NORMAL", "TEXCOORD0"]
    assert len(values) % 8 == 0
    vertices += len(values) // 8
    for i in range(0, len(values), 8):
        p = values[i:i+3]
        n = values[i+3:i+6]
        uv = values[i+6:i+8]
        assert all(math.isfinite(x) for x in (*p, *n, *uv))
        assert .95 < math.sqrt(sum(x*x for x in n)) < 1.05
        assert all(-1e-6 <= x <= 1 + 1e-6 for x in uv)
        points.append(p)
    for part in mesh["parts"]:
        indices = part["indices"]
        assert len(indices) % 3 == 0
        assert min(indices) >= 0 and max(indices) < len(values) // 8
        triangles += len(indices) // 3
assert triangles <= 18000
bounds = {
    axis: [min(p[i] for p in points), max(p[i] for p in points)]
    for i, axis in enumerate(("x", "y", "z"))
}
assert abs(bounds["z"][0] + .525) < .005
assert abs(bounds["z"][1] - .525) < .005
assert abs(bounds["x"][0] + bounds["x"][1]) < .03
report = {
    "triangles": triangles, "vertices": vertices,
    "materials": [m["id"] for m in model["materials"]],
    "textures": textures, "bounds_runtime_m": bounds,
}
print(json.dumps(report, indent=2))
