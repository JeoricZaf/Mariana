"""Remove obsolete baked fish from the runtime crate; leave the wooden crate intact."""
import json
from pathlib import Path

path = Path("src/main/resources/models/realistic/crate.g3dj")
data = json.loads(path.read_text(encoding="utf-8"))
keep = {"real-crate-wood", "real-iron", "real-rope", "real-wood"}
data["nodes"] = [node for node in data["nodes"] if all(part["materialid"] in keep for part in node["parts"])]
meshes = {node["mesh"] for node in data["nodes"]}
data["meshes"] = [mesh for mesh in data["meshes"] if mesh["id"] in meshes]
data["materials"] = [material for material in data["materials"] if material["id"] in keep]
assert len(data["meshes"]) == 4 and len(data["nodes"]) == 4 and len(data["materials"]) == 4
path.write_text(json.dumps(data, separators=(",", ":")) + "\n", encoding="utf-8")
