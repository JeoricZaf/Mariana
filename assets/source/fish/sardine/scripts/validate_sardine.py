"""Assert the staged model and PNG maps meet fish asset contract v1."""
from pathlib import Path
import json
import math
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
model = json.loads((ROOT / "staged/fish-sardine.g3dj").read_text(encoding="utf-8"))
assert model["id"] == "fish-sardine"
assert len(model["materials"]) <= 3
assert all(material["id"].startswith("real-") for material in model["materials"])
assert len(model["meshes"]) == len(model["nodes"])
textures = {}
for material in model["materials"]:
    maps = material["textures"]
    assert {item["type"] for item in maps} == {"DIFFUSE", "SPECULAR", "NORMAL"}
    for item in maps:
        name = item["filename"]
        assert Path(name).name == name
        path = ROOT / "staged" / name
        assert path.is_file()
        with Image.open(path) as image:
            image.verify()
        with Image.open(path) as image:
            w, h = image.size
            assert image.mode in ("RGB", "RGBA")
            assert w <= (1024 if item["type"] == "DIFFUSE" else 512)
            assert h <= (1024 if item["type"] == "DIFFUSE" else 512)
            bands = image.getextrema()
            if item["type"] == "NORMAL":
                assert all(110 <= low <= high <= 145 for low, high in bands[:2])
                assert bands[2] == (255, 255)
            elif item["type"] == "SPECULAR":
                assert bands[0][1] <= 180 and bands[1][1] <= 80 and bands[2][0] >= 220
            textures[name] = {"width": w, "height": h, "mode": image.mode}
        assert path.read_bytes() == (ROOT / "textures" / name).read_bytes()

triangles = vertices = 0
bounds = [[math.inf]*3, [-math.inf]*3]
reversed_faces = degenerate = 0
for mesh in model["meshes"]:
    assert mesh["attributes"] == ["POSITION", "NORMAL", "TEXCOORD0"]
    data = mesh["vertices"]
    assert len(data) % 8 == 0
    vertices += len(data) // 8
    for i in range(0, len(data), 8):
        p, n, uv = data[i:i+3], data[i+3:i+6], data[i+6:i+8]
        assert all(math.isfinite(v) for v in p+n+uv)
        assert all(0 <= v <= 1 for v in uv)
        assert abs(sum(v*v for v in n) - 1) < .01
        for axis in range(3):
            bounds[0][axis] = min(bounds[0][axis], p[axis])
            bounds[1][axis] = max(bounds[1][axis], p[axis])
    for part in mesh["parts"]:
        indices = part["indices"]
        assert part["type"] == "TRIANGLES" and len(indices) % 3 == 0
        assert all(0 <= i < len(data)//8 for i in indices)
        triangles += len(indices)//3
        for i in range(0, len(indices), 3):
            a,b,c = [data[j*8:j*8+3] for j in indices[i:i+3]]
            ab = [b[k]-a[k] for k in range(3)]
            ac = [c[k]-a[k] for k in range(3)]
            normal = [ab[1]*ac[2]-ab[2]*ac[1], ab[2]*ac[0]-ab[0]*ac[2], ab[0]*ac[1]-ab[1]*ac[0]]
            area = math.sqrt(sum(x*x for x in normal))
            if area < 1e-12:
                degenerate += 1
                continue
            averaged = [sum(data[j*8+3+k] for j in indices[i:i+3])/3 for k in range(3)]
            if sum(normal[k]*averaged[k] for k in range(3)) < -area*.1:
                reversed_faces += 1
                print("REVERSED", mesh["id"], indices[i:i+3], flush=True)
assert triangles <= 12000
assert degenerate == 0
assert reversed_faces == 0, reversed_faces
assert -.20 < bounds[0][2] < -.18 and .18 < bounds[1][2] < .20  # nose forward, tail aft
assert .37 <= bounds[1][2] - bounds[0][2] <= .39
report = {"triangles":triangles,"vertices":vertices,"materials":len(model["materials"]),
          "material_ids":[m["id"] for m in model["materials"]],"textures":textures,
          "bounds":{"min":bounds[0],"max":bounds[1]},
          "degenerate_triangles":degenerate,"reversed_triangles":reversed_faces}
(ROOT / "logs/validation.json").write_text(json.dumps(report, indent=2)+"\n", encoding="utf-8")
print(json.dumps(report, indent=2))
