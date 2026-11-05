# Fifth Tide fish asset contract v1

This contract freezes species-local authoring and export. The fish-only exporter is
`tools/asset_pipeline/export_fish.py`, version `fish-g3dj-v1`. The
historical snapshot used during authoring is not distributed; use the current
`tools/asset_pipeline/export_fish.py` to regenerate exports. Promoted runtime
outputs are in `src/main/resources/models/realistic/`. Handoff JSON retains
historical paths and commands: local `staged/`, `logs/`, `renders/` and
`snapshot-v1/` files are not included in the repository. Those records describe
past work, not evidence available in a fresh checkout.

| Species ID | Slug | Intended total length | Role |
| --- | --- | ---: | --- |
| `SARDINE` | `sardine` | 0.38 m | slender silver tamban with dark blue back |
| `ROUND_SCAD` | `round-scad` | 0.48 m | galunggong, long scutes and forked tail |
| `MACKEREL` | `mackerel` | 0.56 m | Indian mackerel, dark wavy back bands |
| `TREVALLY` | `trevally` | 0.66 m | deep talakitok, steep brow and long pectoral fins |
| `FLYING_FISH` | `flying-fish` | 0.47 m | slender body, folded-back long pectorals |
| `TUNA` | `tuna` | 1.05 m | yellowfin shape, yellow sickles and finlets |

Each worker owns `assets/source/fish/<slug>/` only. Put licensed originals in
`originals/` when redistribution allows, the editable packed `.blend` in
`source/`, source PNGs in `textures/`, species-local scripts in `scripts/`, the
G3DJ and copied PNGs in `staged/`, actual render PNGs in `renders/`, logs in
`logs/`, and `handoff.json` at the species root. Build/temp files also stay
there. Production models use `fish-<slug>.g3dj`; texture filenames are globally
unique, e.g. `sardine-skin-color.png`.

Use Blender metres. Runtime is X lateral, Y up, -Z forward. Blender coordinates
are `(runtime X, -runtime Z, runtime Y)`: fish nose is Blender +Y, runtime -Z.
Place the body centre at the origin with a centered, believable swimming pose.
Record mouth/nose anchor in runtime metres and bounds in the manifest; it must
be near `(0, 0, -length/2)`. Exporter applies each visible mesh object's world
transform, including mirrored winding, and outputs runtime metres without a
global size correction. The renderer uses 1.2x in-water scale; parent will tune
close-up/crate scale. UVs must be usable, within 0..1 for unique painted areas;
the exporter flips V for LibGDX. Normals face outward. Thin fins are opaque,
double-sided geometry with deliberate thickness and visible markings. The
current fragment shader has no alpha support.

Every visible face has a `real-<unique-material>` Blender material. The exporter
respects per-face material slots. For each material place three PNGs beside the
staged model: `<name>-color.png` (sRGB), `<name>-surface.png` (linear R roughness,
G metalness, B occlusion), `<name>-normal.png` (linear OpenGL tangent normal,
positive green). Do not pass glTF ORM through unchanged. External images in the
`.blend` must be packed or source-relative. The G3DJ references bare relative
filenames; no absolute paths or parent traversals. Existing LibGDX `real-`
shader routing and shared texture cache remain in use.

Target at most 12,000 triangles per fish, 18,000 for tuna, and three materials
per fish. Use at most 1024² color and 512² surface/normal per material. These
limits keep a crowded 24-fish scene and six species' maps practical compared
with the old generator's 110,000-triangle assertion ceiling. Record any needed
exception with measured costs; parent approval is required before promotion.

Export from the repository root, substituting the slug:

```powershell
& 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' --background --factory-startup --disable-autoexec --threads 2 --python-exit-code 1 --python tools/asset_pipeline/export_fish.py -- --blend assets/source/fish/<slug>/source/<slug>.blend --out assets/source/fish/<slug>/staged/fish-<slug>.g3dj --id fish-<slug>
```

Handoff JSON fields: `species_id`, `contract_version`, `exporter_version`,
`status`, `paths` (editable source, runtime model, every texture, scripts,
originals, provenance, logs, renders), `provenance` (creator, canonical URL,
license, modifications, attribution, restrictions; distinguish originals from
visual references), `metrics` (triangles, vertices, materials, texture sizes and
channels, bounds, axes, transforms, nose anchor, intended size, exceptions),
`commands` (actual command, exit status and output log), `inspected_renders`,
`limitations`, and `unresolved_dependencies`. All paths are repository-relative.
Worker status `ready_for_review` is not parent acceptance.

## Activity-based water LOD

Detailed models remain the source for biting, hooked, foreground and crate fish.
Swimming and approaching fish use `fish-<slug>-low.g3dj`. Both water detail levels
use the detailed model's nose offset and the same 1.2x transform. Textures are
shared through `RealisticAssets`; each level retains the three material parts.

Regenerate the low variants with the installed Blender, from the repository root:

```powershell
& 'C:/Program Files/Blender Foundation/Blender 5.2/blender.exe' --background --factory-startup --disable-autoexec --threads 2 --python-exit-code 1 --python tools/asset_pipeline/export_fish_lod.py
```

This reads the six editable sources without saving them, duplicates their meshes,
applies offline decimation to export copies, retains UV/material routing, clamps
interpolated UVs to their source ranges and restores original object extrema
before exporting. Small fins, tail lobes, tuna
sickles and finlets are unchanged; flying-fish pectorals are reduced. Surface
normals are calculated from the reduced geometry. No textures are regenerated.

| Species | Detailed triangles | Low triangles | Automated ceiling |
| --- | ---: | ---: | ---: |
| Sardine | 2908 | 684 | 750 |
| Round scad | 5268 | 1346 | 1400 |
| Mackerel | 4722 | 790 | 850 |
| Flying fish | 2284 | 626 | 700 |
| Trevally | 4184 | 835 | 900 |
| Tuna | 4904 | 1000 | 1050 |

The provisional budgets were approximate. Round scad retains more geometry in
its narrow scutes, gill and lateral strips; do not remove those just to reach 800.
`RealisticAssetChecks` validates both levels, shared textures, material closure,
bounds, mouth alignment and sampled orthographic silhouette supports. These data
checks do not establish visual acceptance or an FPS improvement. Owner inspection
should cover species silhouettes, texture shading, activity transitions, mouth
contact/retrieval, foreground catch and crate contents.
