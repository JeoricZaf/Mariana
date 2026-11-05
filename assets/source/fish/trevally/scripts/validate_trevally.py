"""Validate the staged fish without modifying the shared asset pipeline."""
import json
import math
import struct
from pathlib import Path


root = Path(__file__).resolve().parents[1]
model_path = root / "staged" / "fish-trevally.g3dj"
model = json.loads(model_path.read_text(encoding="utf-8"))
assert model["id"] == "fish-trevally"
assert len(model["materials"]) <= 3
triangles = 0
vertices = 0
positions = []
for mesh in model["meshes"]:
    assert mesh["attributes"] == ["POSITION", "NORMAL", "TEXCOORD0"]
    data = mesh["vertices"]
    assert len(data) % 8 == 0
    vertices += len(data) // 8
    for i in range(0, len(data), 8):
        point = data[i:i+8]
        assert all(math.isfinite(x) for x in point)
        assert 0 <= point[6] <= 1 and 0 <= point[7] <= 1
        assert .97 <= math.sqrt(sum(x*x for x in point[3:6])) <= 1.03
        positions.append(point[:3])
    for part in mesh["parts"]:
        assert part["type"] == "TRIANGLES" and len(part["indices"]) % 3 == 0
        assert all(0 <= i < len(data)//8 for i in part["indices"])
        triangles += len(part["indices"]) // 3
assert 0 < triangles <= 12000
bounds = {axis: [min(p[k] for p in positions), max(p[k] for p in positions)]
          for k, axis in enumerate("xyz")}
assert .64 <= bounds["z"][1] - bounds["z"][0] <= .70
assert bounds["z"][0] < -.30 and bounds["z"][1] > .30
texture_info = {}
for mat in model["materials"]:
    assert mat["id"].startswith("real-trevally-")
    assert len(mat["textures"]) == 3
    for tex in mat["textures"]:
        name = tex["filename"]
        assert name == Path(name).name and name.endswith(".png")
        path = root / "staged" / name
        header = path.read_bytes()[:24]
        assert header[:8] == b"\x89PNG\r\n\x1a\n" and header[12:16] == b"IHDR"
        width, height = struct.unpack(">II", header[16:24])
        limit = 1024 if tex["type"] == "DIFFUSE" else 512
        assert width <= limit and height <= limit
        assert (root / "textures" / name).read_bytes() == path.read_bytes()
        texture_info[name] = [width, height]
assert {t["type"] for m in model["materials"] for t in m["textures"]} == {
    "DIFFUSE", "SPECULAR", "NORMAL"}
result = {"triangles": triangles, "vertices": vertices,
          "materials": [m["id"] for m in model["materials"]],
          "textures": texture_info, "bounds_runtime_m": bounds,
          "runtime_nose_positive_extent_z": bounds["z"][0]}
(root / "logs" / "validate.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
print(json.dumps(result, indent=2))
