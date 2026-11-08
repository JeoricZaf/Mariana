# Malitbog village asset inventory

All dimensions and the collision layout are defined by the [shared metre plan](../../../src/main/resources/models/malitbog/layout.properties). The scene is exported as one model with 24 material batches and 46,050 triangles. It uses twelve original, tileable 256 × 256 RGB diffuse PNGs and twelve solid materials. The runtime asset adds about 27.5 MB of uncompressed deindexed G3DJ geometry. There are no animation, normal, roughness, or specular textures.

| Asset | Purpose | Triangles | Diffuse texture families | Origin |
| --- | --- | ---: | --- | --- |
| Shore and coastal strip | Sand, shingle, dirt and sloping water edge | 3,440 | sand, pebbles, earth | New |
| Shore stones and outcrops | Pebbles and rocky pockets at the water edge | 1,386 | rock | New |
| Path and drainage | Walking route and landing aprons | 144 | concrete | New |
| Plank house | CHB plinth, wood upper walls, GI roof | 1,578 | concrete, wood, roof-zinc | New |
| Amakan house | Exposed masonry base, woven bamboo, painted GI | 1,578 | block, amakan, wood, concrete, roof-painted | New |
| Masonry house | Block-and-plaster walls, GI roof and louvers | 1,418 | block, concrete, wood, roof-zinc | New |
| Raised house | Low raised timber house and plank walls | 1,754 | wood, painted-wood, concrete, roof-zinc | New |
| General store | Compact counter and separate doorway | 1,102 | concrete, painted-wood, wood, roof-painted | New |
| Nipa service shelter | Raised bamboo-and-nipa building | 1,466 | concrete, amakan, wood, nipa | New |
| Fences | Low boundary rails matching the three colliders | 648 | wood | New |
| Utility poles and laundry | Utility runs along the inland edge, laundry behind a house | 664 | wood | New |
| Boathouse frame and corrugated roof | Open timber shed with four collidable posts | 3,124 | concrete, wood, roof-zinc | New |
| Boathouse bench and gear | Shore-facing lamp, work platform, tools, floats, rope and basket | 1,238 | wood, amakan | New |
| Beached bangkas | Two small working craft beyond the walkable edge | 896 | painted-wood, wood | New |
| Net rack, floats and fish baskets | Fishing work beside the southern beach | 3,358 | wood, amakan | New |
| Coconut palms | Leaning trunks and layered crowns | 12,544 | wood | New |
| Banana plants and coastal scrub | Clustered plantings at the inland edge | 9,712 | Solid diffuse colours | New |
| Moored player bangka | Existing game boat placed by the renderer | 82,480 | Existing boat bundle textures | Reused, outside village bundle |

Original village asset licensing is recorded in [provenance](PROVENANCE.md). The reused boat has separate [provenance](../../../src/main/resources/models/boat/PROVENANCE.md).

Building walls, steps and frames stay within their six game footprints. Eaves above the walking height can overhang them. Fences and shed posts use the shared colliders. The shore apron and path follow the walking grade. Bench gear sits on the water side, outside the walking area and clear of the moored boat. Fishing props and plant stems are placed past the walkable limits. The exported footprint includes unwalkable terrain, vegetation and lead-ins at both ends of the walk.

## Rebuild and validate

Run from the repository root in PowerShell. Set the Blender path and choose a fresh output path on each run. The script writes only the village editable source and its original texture files. The asset pipeline publishes a separate, validated bundle.

```powershell
$blender = 'D:/Steam/steamapps/common/Blender/blender.exe'
$source = 'assets/source/malitbog'
$bundle = 'build/verification/2026-11-08-homecoming/M3/village-export'

python "$source/make_textures.py"
& $blender --background --factory-startup --disable-autoexec --threads 1 --python-exit-code 2 --python "$source/make_village.py"
python tools/asset_pipeline/pipeline.py export --blender $blender --source "$source/source/asset.blend" --readme "$source/PROVENANCE.md" --asset-id village --collection 'Malitbog Village' --license-note 'Original Fifth Tide village meshes and generated diffuse textures. References only; no third-party model, image or geographic dataset is embedded. Project release review pending.' --output $bundle
python tools/asset_pipeline/pipeline.py validate $bundle
python tools/asset_pipeline/pipeline.py probe-libgdx $bundle --jar 'lib/gdx-1.14.2.jar' --work-dir "$bundle-probe"
```

Copy the bundle's runtime files into `src/main/resources/models/malitbog/` and its `manifest.json` into this directory. Keep the shared `layout.properties` alongside the runtime model. The committed files contain one copy of each exported resource. To reconstruct the exact checked-in bundle for hash validation, use the following mapping in a fresh folder.

| Bundle path | Repository copy |
| --- | --- |
| `manifest.json` | `assets/source/malitbog/manifest.json` |
| `source/asset.blend` | `assets/source/malitbog/source/asset.blend` |
| `source/README.md` | `assets/source/malitbog/PROVENANCE.md` |
| `source/textures/*.png` | `assets/source/malitbog/source/textures/*.png` |
| `runtime/village.g3dj` | `src/main/resources/models/malitbog/village.g3dj` |
| `runtime/textures/*.png` | `src/main/resources/models/malitbog/textures/*.png` |
