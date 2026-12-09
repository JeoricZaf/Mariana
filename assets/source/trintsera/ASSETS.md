# Trintsera village assets

## Layout and terrain

`make_layout.py` (standard library only) generates `src/main/resources/models/trintsera/layout.properties` and `heights.csv` from `barangay_layout.json` and `terrain_heights.csv`. The layout is shared by the Java renderer and the Blender authoring scripts.

```powershell
# Optional: re-sample terrain heights from a terrain .blend
& 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' -b <terrain.blend> --python-exit-code 2 --python assets/source/trintsera/sample_terrain.py -- --output assets/source/trintsera/terrain_heights.csv
python assets/source/trintsera/make_layout.py
```

- `terrain_heights.csv`: header `originX,originZ,spacing,countX,countZ`, then Z-major rows of X samples in metres. Runtime `(X, Y, Z)` = Blender `(X, Z, -Y)`. The grid covers X -52..4, Z -66..66 at 0.5 m.
- Nonfinite values, invalid spacing/dimensions and sample-count mismatches fail load. An absent `heightGrid` key keeps the old ground formula.
- Walking follows the generated shore polygon with a 0.32 m setback; limits are west X -48, north/south Z +/-46. The generator asserts walkable anchors, landing/shop routes at 0.25 m, and an offshore mooring.
- Collision uses wall/post envelopes, not roof overhangs. Houses, stairs, posts, beached boats, rocks, gear, racks and utility poles block; low scrub does not.
- Do not include sandbox water or `boat_hero`; the renderer owns water and the player boat at (9.0774, -6), yaw 90.

## Village model (legacy G3DJ fallback)

The active runtime village bundle (`src/main/resources/models/trintsera/village.g3db` and `village.manifest.json`) is authored in `assets/source/villages/trintsera/village_game.blend` and exported with `tools/asset_pipeline/village_export.py`; see `assets/source/villages/ASSET_CONTRACT.md` and `tools/asset_pipeline/VILLAGE_EXPORT.md`.

The steps below apply only to the legacy static `village.g3dj` fallback: one model, 12 original tileable 256 x 256 RGB diffuse PNGs plus solid materials, no normal/roughness/specular textures, no animation. Building walls, steps and frames stay within the six game footprints (eaves may overhang). Fences and shed posts use the shared colliders. Bench gear sits on the water side, clear of the moored boat. Fishing props and plants are placed beyond the walkable limits.

## Rebuild and validate

From the repository root in PowerShell, with a fresh output path:

```powershell
$blender = 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe'
$source = 'assets/source/trintsera'
$bundle = 'build/verification/<date>-village/village-export'

python "$source/make_textures.py"
& $blender --background --factory-startup --disable-autoexec --threads 1 --python-exit-code 2 --python "$source/make_village.py"
python tools/asset_pipeline/pipeline.py export --blender $blender --source "$source/source/asset.blend" --readme "$source/PROVENANCE.md" --asset-id village --collection 'Trintsera Village' --license-note 'Original Mariana village meshes and generated diffuse textures. References only; no third-party model, image or geographic dataset is embedded. Project release review pending.' --output $bundle
python tools/asset_pipeline/pipeline.py validate $bundle
python tools/asset_pipeline/pipeline.py probe-libgdx $bundle --jar lib/gdx-1.14.2.jar --work-dir "$bundle-probe"
```

Copy bundle files into the repository:

| Bundle path | Repository copy |
| --- | --- |
| `manifest.json` | `assets/source/trintsera/manifest.json` |
| `source/asset.blend` | `assets/source/trintsera/source/asset.blend` |
| `source/README.md` | `assets/source/trintsera/PROVENANCE.md` |
| `source/textures/*.png` | `assets/source/trintsera/source/textures/*.png` |
| `runtime/village.g3dj` | `src/main/resources/models/trintsera/village.g3dj` |
| `runtime/textures/*.png` | `src/main/resources/models/trintsera/textures/*.png` |

The reused player boat has its own provenance: `src/main/resources/models/boat/PROVENANCE.md`. Village licensing: `PROVENANCE.md`.
