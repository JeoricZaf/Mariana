"""Check the six isolated handoffs and staged dependency closure before promotion."""
import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
SPECIES = {"sardine": "SARDINE", "round-scad": "ROUND_SCAD", "mackerel": "MACKEREL",
           "trevally": "TREVALLY", "flying-fish": "FLYING_FISH", "tuna": "TUNA"}


def paths(value):
    if isinstance(value, str):
        yield value
    elif isinstance(value, dict):
        for item in value.values():
            yield from paths(item)
    elif isinstance(value, list):
        for item in value:
            yield from paths(item)


def check(slug):
    folder = ROOT / "assets/source/fish" / slug
    data = json.loads((folder / "handoff.json").read_text(encoding="utf-8"))
    assert data["species_id"] == SPECIES[slug]
    assert data["contract_version"] == "v1" and data["exporter_version"] == "fish-g3dj-v1"
    assert data["status"] == "ready_for_review"
    # Handoffs record historical work directories. Preview renders, logs and
    # duplicate staged exports are local evidence, not repository dependencies.
    for item in paths(data["paths"]):
        path = ROOT / item
        assert not Path(item).is_absolute() and path.resolve().is_relative_to(folder.resolve()), item
        relative = path.relative_to(folder)
        if relative.parts[0] not in {"logs", "renders", "staged"}:
            assert path.is_file(), item
    model_path = ROOT / "src/main/resources/models/realistic" / f"fish-{slug}.g3dj"
    model = json.loads(model_path.read_text(encoding="utf-8"))
    assert model["id"] == f"fish-{slug}" and len(model["materials"]) <= 3
    triangles = sum(len(part["indices"]) // 3 for mesh in model["meshes"] for part in mesh["parts"])
    assert triangles == data["metrics"]["triangles"] and triangles <= (18000 if slug == "tuna" else 12000)
    textures = {texture["filename"] for material in model["materials"] for texture in material["textures"]}
    assert len(textures) == 3 * len(model["materials"])
    metrics=data["metrics"]
    assert len(metrics["bounds_runtime_m"]["min"]) == len(metrics["bounds_runtime_m"]["max"]) == 3
    assert len(metrics["nose_anchor_runtime_m"]) == 3 and metrics["intended_length_m"] > 0
    assert metrics["measured_length_m"] > 0 and set(metrics["textures"]) == textures
    for filename in textures:
        assert Path(filename).name == filename and filename.endswith(".png") and (model_path.parent / filename).is_file(), filename
    print(f"{slug}: {triangles} triangles, {len(model['materials'])} materials, {len(textures)} closed textures")


if __name__ == "__main__":
    for name in sys.argv[1:] or SPECIES:
        check(name)
