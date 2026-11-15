# Baked static village export

Requires Blender and Python standard library only.

```
python -B tools/asset_pipeline/village_export.py --blender "C:/Program Files/Blender Foundation/Blender 5.2/blender.exe" --source path/asset.blend --collection Export --output path/bundle --name village --axes sandbox --also-json
```

Repeat `--collection` to select several (recursive, overlaps deduplicate). Existing output is refused unless `--force`; do not point output at a directory with unrelated work.

## Contract

- `--axes sandbox` maps Blender `(x, y, z)` to `(x, z, -y)`; `legacy` maps to `(y, z, x)`. World transforms and unit scale are baked; mirrored transforms reverse winding.
- Output is binary `.g3db` (plus compact JSON with `--also-json`), POSITION/NORMAL/TEXCOORD0 only, UV `(u, 1-v)`, chunks of at most 65,535 vertices. Nodes have identity transforms and no `mesh` field.
- One Principled material per object. Base Color is a direct PNG (DIFFUSE, sRGB); optional tangent Normal Map from a Non-Color PNG (NORMAL). Images are `//textures/*.png`, flat projection, a single UV map named `UVMap`. Realize instances and bake animation first.
- Optional custom property `mariana_orm="file.png"` (in `textures/`) becomes SPECULAR: R roughness, G metalness, B AO, linear. Consumers must supply neutral defaults (normal `(0.5,0.5,1)`) when maps are absent.
- `mariana_cutout` (0..1, 0 opaque; positive requires Alpha linked from the Base Color image) and `mariana_double_sided` (0 or 1) are written as `cutout_threshold` and `double_sided` per material in `<name>.manifest.json`. Alpha test does not enable blending.
- Names `<asset>_LOD0[_cutout]` / `<instance>/LOD0[_cutout]` (also 1, 2) set `lod_level` and `group_id`; keep all nodes at the chosen level. Optional `mariana_lod0_max` / `mariana_lod1_max` (metres, `0 < lod0_max < lod1_max`) write `lod_distances`.
- Objects sharing a mesh datablock and material become a prototype plus `instances` entries with a 16-float column-major world transform and bounds.
- Manifest is schema 1; textures are copied to `textures/<sha256>.png`.

## Consumer requirements

Load `.g3db` with UBJsonReader and apply material flags by material ID: `AlphaTest` float and `CullFace` (GL_NONE when double-sided, else GL_BACK). `asset.frag` must also implement the alpha discard.

## Verification

`VillageProbe.java` loads the bundle on the CPU, decodes PNGs and checks indices, references and winding. `village_fixture.py` builds a small fixture (`--stress` for a 502,002-triangle grid). Run:

```
python -B -m unittest discover -s tools/asset_pipeline
```

Set `ASSET_PIPELINE_BLENDER` and `ASSET_PIPELINE_TEST_TMP` to run the Blender integration tests; otherwise they skip.
