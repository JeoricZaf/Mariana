"""Verify the house export, including the geometry driven by the game at runtime."""
import json
import math
import os
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[5]
sys.path.insert(0, str(ROOT / "tools/asset_pipeline"))
from check_zfight import check_model, format_findings

ASSET = ROOT / "src/main/resources/models/houses/barangay-house"
STEM = ASSET / "barangay-house"
PIVOTS = {"Door_Bedroom": (3.636, .106, -2.105), "Door_CR": (3.636, .106, -4.635)}


def require(condition, explanation):
    if not condition:
        raise ValueError(explanation)


def bounds(model, meshes, name):
    node = model[name]
    mesh = meshes[node["mesh"]]
    require(mesh["attributes"] == ["POSITION", "NORMAL", "TEXCOORD0"], f"{name}: wrong vertex layout")
    vertices = mesh["vertices"]
    translation = node.get("translation", (0, 0, 0))
    positions = [[value + translation[i] for value in vertices[i::8]] for i in range(3)]
    return tuple(min(axis) for axis in positions), tuple(max(axis) for axis in positions)


def near(actual, expected, what):
    require(len(actual) == len(expected) and all(
        math.isclose(a, b, abs_tol=.001) for a, b in zip(actual, expected)), f"{what}: {actual}, expected {expected}")


def main():
    g3dj, g3db = STEM.with_suffix(".g3dj"), STEM.with_suffix(".g3db")
    data = json.loads(g3dj.read_text(encoding="utf-8"))
    nodes = {node["id"]: node for node in data["nodes"]}
    meshes = {mesh["id"]: mesh for mesh in data["meshes"]}
    require(len(nodes) == len(data["nodes"]), "Duplicate node IDs")
    require(len(meshes) == len(data["meshes"]), "Duplicate mesh IDs")
    require(all(m["id"].startswith("real-house-") for m in data["materials"]), "House must use the packed-map shader")
    require(all({t["type"] for t in m["textures"]} == {"DIFFUSE", "SPECULAR", "NORMAL"}
                for m in data["materials"]), "Missing packed material maps")
    slab_min, slab_max = bounds(nodes, meshes, "Floor_Slab")
    near(slab_min, (-.02, 0, -5.02), "Slab minimum")
    near(slab_max, (6.02, .10, .02), "Slab maximum")
    front_min, front_max = bounds(nodes, meshes, "Door_Front")
    require(front_min[0] < 1.53 and front_max[0] > 2.49
            and front_max[2] - front_min[2] < .12, "Front leaf must cover the closed doorway")
    for name, pivot in PIVOTS.items():
        near(nodes[name]["translation"], pivot, name + " hinge")
        lo, hi = bounds(nodes, meshes, name)
        require(lo[0] > pivot[0]-.09 and hi[0] < pivot[0]+.05
                and hi[2]-pivot[2] > .97 and hi[1]-pivot[1] > 2.07, name + " is not a closed leaf")

    for name in ("TV_News", "TV_Weather"):
        lo, hi = bounds(nodes, meshes, name)
        near(lo, (3.274, .854, -3.213), name + " minimum")
        near(hi, (3.279, 1.256, -2.547), name + " maximum")
        require(any(part["materialid"] == "real-house-Mat_Home_Decals" for part in nodes[name]["parts"]),
                name + " must carry its own atlas face")

    fridge_min, fridge_max = bounds(nodes, meshes, "Furniture_Fridge")
    require(2.74 < fridge_min[0] < fridge_max[0] < 3.25
            and -4.85 < fridge_min[2] < fridge_max[2] < -4.0,
            "Fridge must clear the dispenser, back wall and full CR doorway approach")
    violations = format_findings(g3dj, check_model(data))
    require(not violations, "Z-fighting:\n" + "\n".join(violations))

    classpath = os.pathsep.join(str(jar) for jar in sorted((ROOT/"lib").glob("*.jar")))
    java = ["java", "--class-path", classpath]
    tools = ROOT/"tools/asset_pipeline"
    scratch = ROOT/"build/verification/barangay-house"
    scratch.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=scratch) as temporary:
        exported = Path(temporary)/g3db.name
        subprocess.run(java + [str(tools/"G3dbConvert.java"), str(g3dj), str(exported)], check=True, cwd=ROOT)
        require(exported.read_bytes() == g3db.read_bytes(), "G3DB is stale relative to the G3DJ export")
    for path in (g3dj, g3db):
        subprocess.run(java + [str(tools/"G3djProbe.java"), str(path)], check=True, cwd=ROOT)
    print("Barangay house geometry, hinges, screen feeds, packed maps and binary export passed")


if __name__ == "__main__":
    main()
