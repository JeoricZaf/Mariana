"""Check the staged G3DJ and its exact runtime texture dependencies."""
import json
import math
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
MODEL = ROOT / "staged" / "fish-round-scad.g3dj"
data = json.loads(MODEL.read_text(encoding="utf-8"))
assert data["id"] == "fish-round-scad"
assert len(data["materials"]) <= 3
assert all(m["id"].startswith("real-") for m in data["materials"])
material_ids = {m["id"] for m in data["materials"]}
assert all(p["materialid"] in material_ids for n in data["nodes"] for p in n["parts"])

textures = {}
for material in data["materials"]:
    assert {t["type"] for t in material["textures"]} == {"DIFFUSE", "SPECULAR", "NORMAL"}
    for tex in material["textures"]:
        name = tex["filename"]
        assert name == Path(name).name and ".." not in name
        assert (ROOT / "textures" / name).read_bytes() == (ROOT / "staged" / name).read_bytes()
        with Image.open(ROOT / "staged" / name) as img:
            assert img.mode == "RGB" and img.format == "PNG"
            limit = 1024 if tex["type"] == "DIFFUSE" else 512
            assert img.width <= limit and img.height <= limit
            textures[name] = {"size": [img.width, img.height], "mode": img.mode,
                              "role": tex["type"]}

triangles = vertices = 0
mins = [math.inf] * 3
maxs = [-math.inf] * 3
for mesh in data["meshes"]:
    assert mesh["attributes"] == ["POSITION", "NORMAL", "TEXCOORD0"]
    values = mesh["vertices"]
    assert len(values) % 8 == 0
    vertices += len(values) // 8
    for i in range(0, len(values), 8):
        vertex = values[i:i+8]
        assert all(math.isfinite(x) for x in vertex)
        assert .95 <= sum(x*x for x in vertex[3:6]) <= 1.05
        assert all(-1e-6 <= x <= 1+1e-6 for x in vertex[6:8])
        for j in range(3):
            mins[j] = min(mins[j], vertex[j])
            maxs[j] = max(maxs[j], vertex[j])
    for part in mesh["parts"]:
        indices = part["indices"]
        assert part["type"] == "TRIANGLES" and len(indices) % 3 == 0
        assert max(indices) < len(values)//8
        triangles += len(indices)//3
assert triangles <= 12000
assert .475 <= maxs[2]-mins[2] <= .485
assert mins[2] < -.235 and maxs[2] > .235
handoff = json.loads((ROOT / "handoff.json").read_text(encoding="utf-8"))
assert handoff["metrics"]["triangles"] == triangles
assert handoff["metrics"]["vertices"] == vertices
assert handoff["metrics"]["bounds_runtime_m"] == {"min": mins, "max": maxs}
def check_path(value):
    if isinstance(value, str):
        path = Path(value)
        assert not path.is_absolute() and ".." not in path.parts
        assert (ROOT.parents[3] / path).is_file(), value
    elif isinstance(value, list):
        for item in value:
            check_path(item)
    elif isinstance(value, dict):
        for item in value.values():
            check_path(item)
check_path(handoff["paths"])
metrics = {"triangles": triangles, "vertices": vertices,
           "materials": sorted(material_ids), "bounds_runtime_m": {"min": mins, "max": maxs},
           "textures": textures}
(ROOT / "logs" / "validation.json").write_text(json.dumps(metrics, indent=2)+"\n", encoding="utf-8")
print(json.dumps(metrics, indent=2))
