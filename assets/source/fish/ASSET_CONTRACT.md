# Fish asset contract

Species folders: `assets/source/fish/<slug>/` with `originals/`, `source/<slug>.blend` (packed), `textures/`, `scripts/`, `staged/`. Promoted runtime outputs go in `src/main/resources/models/realistic/`.

| Species ID | Slug | Length |
| --- | --- | ---: |
| `SARDINE` | `sardine` | 0.38 m |
| `ROUND_SCAD` | `round-scad` | 0.48 m |
| `MACKEREL` | `mackerel` | 0.56 m |
| `TREVALLY` | `trevally` | 0.66 m |
| `FLYING_FISH` | `flying-fish` | 0.47 m |
| `TUNA` | `tuna` | 1.05 m |

## Model

- Blender metres. Runtime is X lateral, Y up, -Z forward; Blender `(x, y, z)` = runtime `(x, -z, y)`. Nose is Blender +Y.
- Body centred at the origin; nose near `(0, 0, -length/2)` in runtime metres.
- Normals outward. UVs within 0..1. Fins are opaque, double-sided geometry (the shader has no alpha).
- At most 12,000 triangles per fish (18,000 tuna) and 3 materials.
- Every visible face has a `real-<unique-material>` material.
- Model name `fish-<slug>.g3dj`.

## Textures

Three PNGs per material beside the model, filenames globally unique (e.g. `sardine-skin-color.png`):

- `<name>-color.png`: sRGB, at most 1024².
- `<name>-surface.png`: linear; R roughness, G metalness, B occlusion; at most 512².
- `<name>-normal.png`: linear OpenGL tangent normal (+green); at most 512².

The G3DJ references bare filenames; no absolute paths or `..`.

## Export

Run from the repository root:

```powershell
& 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' --background --factory-startup --disable-autoexec --threads 2 --python-exit-code 1 --python tools/asset_pipeline/export_fish.py -- --blend assets/source/fish/<slug>/source/<slug>.blend --out assets/source/fish/<slug>/staged/fish-<slug>.g3dj --id fish-<slug>
```

Low-detail variants (`fish-<slug>-low.g3dj`, used for swimming fish) are generated from the six sources without saving them:

```powershell
& 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' --background --factory-startup --disable-autoexec --threads 2 --python-exit-code 1 --python tools/asset_pipeline/export_fish_lod.py
```

Low-detail triangle ceilings (enforced by `RealisticAssetChecks`): sardine 750, round scad 1400, mackerel 850, flying fish 700, trevally 900, tuna 1050.
