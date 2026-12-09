# Sogod Bay skyline assets

One far skyline model (Southern Leyte mainland, Panaon Island, Limasawa Island), three nodes, solid materials only, no textures. One unit per metre; origin is the fictional Trintsera shore anchor, +X east, +Y up, -Z north. No water surface or collision.

`SOGOD_BAY_LAYOUT.json` holds the authored coastline and ridge controls. Local shore points come from `src/main/resources/models/trintsera/layout.properties`; the backdrop joins the village inland edge for Z -82..82 and stays inland of the shared shoreline.

## Rebuild and validate

From the repository root, with a fresh output folder:

```powershell
$blender = 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe'
$source = 'assets/source/realistic/sogod-bay'
$bundle = 'build/verification/<date>-skyline/skyline-export'

& $blender --background --factory-startup --disable-autoexec --threads 1 --python-exit-code 2 --python "$source/make_sogod_bay.py"
python tools/asset_pipeline/pipeline.py export --blender $blender --source "$source/source/asset.blend" --readme "$source/PROVENANCE.md" --asset-id islands-sogod-bay --collection 'Sogod Bay Skyline' --license-note 'Original Mariana skyline shaped from published geographic facts. No third-party digital elevation, traced coastline, imagery, or mesh inputs. Project release review pending.' --output $bundle
python tools/asset_pipeline/pipeline.py validate $bundle
python tools/asset_pipeline/pipeline.py probe-libgdx $bundle --jar lib/gdx-1.14.2.jar --work-dir "$bundle-probe"
```

| Bundle path | Repository copy |
| --- | --- |
| `manifest.json` | `assets/source/realistic/sogod-bay/manifest.json` |
| `source/asset.blend` | `assets/source/realistic/sogod-bay/source/asset.blend` |
| `source/README.md` | `assets/source/realistic/sogod-bay/PROVENANCE.md` |
| `runtime/islands-sogod-bay.g3dj` (pack via `tools/asset_pipeline/pack_g3dj.py`) | `src/main/resources/models/realistic/islands-sogod-bay.g3db` |
