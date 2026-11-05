"""Small contract audit of the staged Indian mackerel export."""
from pathlib import Path
import json
import math
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
model = json.loads((ROOT / "staged/fish-mackerel.g3dj").read_text())
assert model["id"] == "fish-mackerel"
assert len(model["materials"]) == 3
names = {m["id"] for m in model["materials"]}
assert names == {"real-mackerel-skin", "real-mackerel-fin", "real-mackerel-detail"}
textures = {}
for mat in model["materials"]:
    assert {t["type"] for t in mat["textures"]} == {"DIFFUSE", "SPECULAR", "NORMAL"}
    for ref in mat["textures"]:
        filename = ref["filename"]
        assert filename == Path(filename).name and ".." not in filename
        staged = ROOT / "staged" / filename
        source = ROOT / "textures" / filename
        assert staged.read_bytes() == source.read_bytes()
        with Image.open(staged) as im:
            assert im.format == "PNG" and im.mode == "RGB"
            ceiling = 1024 if filename.endswith("-color.png") else 512
            assert max(im.size) <= ceiling
            if filename.endswith("-normal.png"):
                assert im.getpixel((0, 0))[1] >= 128
            textures[filename] = {"size": list(im.size), "channels": "RGB"}

points = []
vertices = triangles = 0
for mesh in model["meshes"]:
    data = mesh["vertices"]
    assert mesh["attributes"] == ["POSITION", "NORMAL", "TEXCOORD0"]
    assert len(data) % 8 == 0 and all(math.isfinite(v) for v in data)
    count = len(data) // 8
    vertices += count
    for i in range(0, len(data), 8):
        points.append(data[i:i+3])
        assert 0 <= data[i+6] <= 1 and 0 <= data[i+7] <= 1
    for part in mesh["parts"]:
        indices = part["indices"]
        assert len(indices) % 3 == 0 and max(indices) < count and min(indices) >= 0
        triangles += len(indices) // 3
assert 0 < triangles <= 12000
assert all(part["materialid"] in names for node in model["nodes"] for part in node["parts"])
bounds = [[round(min(p[axis] for p in points), 6), round(max(p[axis] for p in points), 6)] for axis in range(3)]
assert -.29 < bounds[2][0] < -.27 and .27 < bounds[2][1] < .29
assert bounds[1][0] < -.07 and bounds[1][1] > .11
result = {"triangles": triangles, "vertices": vertices, "materials": sorted(names),
          "bounds_runtime_xyz": {axis: pair for axis, pair in zip("xyz", bounds)},
          "textures": textures}
print(json.dumps(result, indent=2))
