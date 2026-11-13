# Malitbog village asset inventory

## Sogod map data (old art retained until the art swap)

`make_layout.py` deterministically generates the runtime `layout.properties` and
`heights.csv` from the checked-in `barangay_layout.json` and `terrain_heights.csv`;
it needs only Python's standard library. The JSON is cropped to instance origins
within runtime Z -48..48, annotated with wall/post collision envelopes and policy.
Original source: `C:/Users/Nathaniel/Desktop/sogod-barangay-sandbox/scene/layout.json`,
SHA-256 `38a65d1130b322208dc7028cbabbb62713d330d914661ed5822168f5ee358b4b`.
Terrain source: sandbox `assets/terrain_shore/terrain_shore.blend`, SHA-256
`e333321dd6f53c1be99f21cbe60bd54cb522cb03740836277302e6fcb6b95b96`.

```powershell
# Read-only Blender sampling; substitute the final terrain .blend and --object name later.
& 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' -b 'C:/Users/Nathaniel/Desktop/sogod-barangay-sandbox/assets/terrain_shore/terrain_shore.blend' --python-exit-code 2 --python assets/source/malitbog/sample_terrain.py -- --output assets/source/malitbog/terrain_heights.csv
python assets/source/malitbog/make_layout.py
```

Grid CSV header is `originX,originZ,spacing,countX,countZ`, followed by Z-major
rows of X samples in metres. Runtime (X,Y,Z)=(Blender X,Z,-Y). The grid covers
X -52..4, Z -66..66 at 0.5 m; `ground` bilinearly samples it, clamps outside the
grid, and smoothsteps from the unchanged formula to samples over the first metre
inland of the lip. An absent `heightGrid` key retains the old formula exactly.
Nonfinite values, invalid spacing/dimensions and sample-count mismatches fail load.

The 16-knot shore is the 0.28 m contour, simplified by largest X-error splitting
(current maximum 0.061796 m against the 0.5 m samples; generation requires <0.12 m).
Walking follows that coast with the original 0.32 m setback, west limit X -48,
north/south limits Z +/-46; the exact polygon is generated in `layout.properties`.
The original `.28,.055,1.12,.32` ground fallback and `.10,.85,.12,7` foreshore
are intentionally retained, rather than claiming the old seabed matches Blender.
Final visible terrain must conform to this foreshore seaward of the lip and to
the one-metre inland blend; re-sample from that final terrain before generating.

Closed building rectangles use wall/post envelopes, not roof overhangs. The
raised house's low floor prevents underpass; its stairs are a separate blocker.
The boathouse is open between four posts, with its stored boat blocked. Beached
boats, both rock groups, gear, racks, laundry supports, banana stems, palm trunks
and utility poles block; low flexible scrub/leaves do not. Off-axis walls
(masonry_a, raised_a, amakan_a and the three inland B houses), stairs, rotated
boats and props use conservative AABBs; source annotations record each envelope.
The generator asserts walkable anchors, landing/shop/departure routes at 0.25 m,
and an offshore mooring. Reach stays 2.5 m. Lamp is pole_3's head at
(-17.9,9.295,-8). Omit sandbox water and `boat_hero` from final art; the renderer
owns water and the player boat at (9.0774,-6), yaw 90, 12.5 m beyond the lip.
Keep the full boat clear of static props. Old path/apron foam carriers and old
shed-roof GPU views remain art-coupled and must be finalized with the art swap.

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
