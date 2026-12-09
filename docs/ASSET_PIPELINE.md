# Blender asset pipeline

Offline, headless Blender to static G3DJ (version 0.1) via `tools/asset_pipeline/pipeline.py`. The runtime has no glTF loader. Kind-specific exporters and PBR contracts live under `assets/source/<kind>/`.

## Requirements

- Python 3.12+ (standard library only).
- Blender 5.2.1 LTS at `C:/Program Files/Blender Foundation/Blender 5.2/blender.exe`. Other versions can change exported bytes.
- `probe-libgdx` only: JDK 17+ (`java`, `javac`; or pass `--java`/`--javac`) and `lib/gdx-1.14.2.jar`.

## Rules

- Never run `assets/source/boat/originals/build_boat.py`; it overwrites the saved model.
- Export from a project-owned `.blend`. Output must be a new directory outside the source directory; existing outputs are never overwritten.
- Pass every collection to export explicitly with repeated `--collection`. Do not include player, hands, dog or presentation collections.
- Never hand-edit a generated G3DJ or manifest; change the `.blend` and re-export.
- Export commands write only the bundle. Copy the runtime files into `src/main/resources/models/<asset>/` yourself.
- Reports and bundles go under `build/verification/<date>-<topic>/`.

## License gate

Every manifest records `license_status: "unverified"`. `package` fails unless `--allow-unverified-license` is passed, which produces a review-only archive and grants no distribution rights. Pass `--readme` (the asset's provenance README) to `export`; `--license-note` adds context.

## Commands

Run from the repository root (Git Bash shown). Boat:

```bash
BLENDER='C:/Program Files/Blender Foundation/Blender 5.2/blender.exe'
OUT=build/verification/<date>-boat

python tools/asset_pipeline/pipeline.py export \
  --blender "$BLENDER" \
  --source assets/source/boat/boat.blend \
  --readme assets/source/boat/originals/README.md \
  --output "$OUT/boat" --asset-id boat \
  --collection '01 Hull' --collection '02 Deck and benches' --collection '03 Outriggers' \
  --collection '04 Canopy and poles' --collection '05 Rigging' --collection '06 Side nets' \
  --collection '07 Boarding plank'

python tools/asset_pipeline/pipeline.py validate "$OUT/boat"
python tools/asset_pipeline/pipeline.py probe-libgdx "$OUT/boat" --jar lib/gdx-1.14.2.jar --work-dir "$OUT/java-probe"
python tools/asset_pipeline/pipeline.py package "$OUT/boat" --output "$OUT/boat-review.zip" --allow-unverified-license
```

After exporting the boat, pack `boat.g3dj` to `boat.g3db` with `tools/asset_pipeline/pack_g3dj.py`, rebake the runtime atlas as described in `src/main/resources/models/boat/TEXTURE_SOURCES.md`, and promote the resulting binary and textures into `src/main/resources/models/boat/`. Saving in Blender alone does not update the game.

## Export contract

- Blender `(x, y, z)` metres map to runtime `(y, z, x)`; scene `scale_length` and all world transforms are baked in. No recentering or rescaling.
- Viewport-evaluated modifiers; triangulated; UV `(u, 1-v)`; deindexed, split at 65,535 vertices per mesh.
- Materials: opaque Principled BSDF, constant Base Color or one PNG image texture on Base Color (`//textures/...` or `//originals/textures/...`). Roughness and metallic are recorded in the manifest only; this static `pipeline.py` exporter writes diffuse-only materials (PBR `-color`/`-surface`/`-normal` maps are emitted by the kind-specific exporters documented under `assets/source/`).
- Rejected: hidden objects, instances, animation, drivers, constraints, shape keys, particle/armature/geometry-nodes/simulation modifiers, missing UVs or materials, transparency, emission, non-PNG or escaping image paths.
- Whole-asset bounds are not walkable bounds. No collision, spawn or interaction data is exported.

## Tests

`python tools/build.py --test` runs these tests and the source coverage audit. Blender-backed tests skip unless these are set; a skip is not a pass. Use a disposable copy of the source directory as `ASSET_PIPELINE_SOURCE`.

```bash
ASSET_PIPELINE_BLENDER="$BLENDER" ASSET_PIPELINE_SOURCE=<copy>/Philippine_Fishing_Boat.blend \
ASSET_PIPELINE_GDX_JAR="$(pwd -W)/lib/gdx-1.14.2.jar" ASSET_PIPELINE_TEST_TMP=<dir> \
python -m unittest discover -s tools/asset_pipeline -p 'test_*.py'
```

The village exporter is documented in `tools/asset_pipeline/VILLAGE_EXPORT.md`.
