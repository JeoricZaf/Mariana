"""Check the staged flying-fish model and maps without game dependencies."""
import json
from pathlib import Path
import struct

root = Path(__file__).resolve().parents[1]
model = json.loads((root / "staged/fish-flying-fish.g3dj").read_text())
assert model["id"] == "fish-flying-fish"
assert len(model["materials"]) <= 3
triangles = 0
vertices = 0
points = []
for mesh in model["meshes"]:
    data = mesh["vertices"]
    assert len(data) % 8 == 0
    vertices += len(data) // 8
    for i in range(0, len(data), 8):
        x, y, z, nx, ny, nz, u, v = data[i:i + 8]
        points.append((x, y, z))
        assert 0 <= u <= 1 and 0 <= v <= 1, (mesh["id"], u, v)
        assert .95 < nx * nx + ny * ny + nz * nz < 1.05
    for part in mesh["parts"]:
        assert part["type"] == "TRIANGLES" and len(part["indices"]) % 3 == 0
        assert max(part["indices"]) < len(data) // 8
        triangles += len(part["indices"]) // 3
assert triangles <= 12000
assert {m["id"] for m in model["materials"]} == {
    p["materialid"] for n in model["nodes"] for p in n["parts"]}
maps = {}
for material in model["materials"]:
    assert material["id"].startswith("real-")
    assert len(material["textures"]) == 3
    for texture in material["textures"]:
        name = texture["filename"]
        assert name == Path(name).name and name.endswith(".png")
        data = (root / "staged" / name).read_bytes()
        assert data[:8] == b"\x89PNG\r\n\x1a\n"
        width, height = struct.unpack(">II", data[16:24])
        limit = 1024 if name.endswith("-color.png") else 512
        assert 0 < width <= limit and 0 < height <= limit
        maps[name] = (width, height)
bounds = [[min(p[k] for p in points), max(p[k] for p in points)] for k in range(3)]
assert abs(bounds[2][0] + .220) < .001 and abs(bounds[2][1] - .250) < .001
print(json.dumps({"triangles": triangles, "vertices": vertices,
                  "materials": len(model["materials"]), "maps": maps,
                  "bounds_runtime_xyz": bounds}, indent=2))
handoff = json.loads((root / "handoff.json").read_text())
repository = root.parents[3]
for value in handoff["paths"].values():
    for path in value if isinstance(value, list) else [value]:
        assert (repository / path).is_file(), path
for staged in handoff["paths"]["textures"]:
    source = root / "textures" / Path(staged).name
    assert source.read_bytes() == (repository / staged).read_bytes()
print("HANDOFF_PATHS_PASS")
