# Fifth Tide — moderate marine material studies

Status: editable Blender art/material studies, not finished realism and not boat/game integration.

## Open the deliverable

Open `Fifth_Tide_Moderate_Material_Studies.blend` in installed Blender 5.2.1 LTS. The active scene is the labelled material board. Select other scenes in the scene selector:

- `00 Supplied boat reference`: retained owner-supplied boat, original materials and studio.
- `01 Boat material application`: independent editable copy of the same 169 boat meshes, UVs, transforms and original modifier settings; study shaders applied throughout the supplied construction.
- `02 Six material specimens`: wood, cobalt-painted timber, galvanized metal, three-strand rope, hollow bamboo with raised nodes, and draped woven fabric.
- `03 In-scope tool finish studies`: separate rod, bucket, hammer and spear component forms based on the components in `WorldRenderer.java`, not runtime replacement meshes. No character, hands, gloves, sleeves or dog were imported or modeled.

Ten `STUDY |` family materials expose named grain/fiber direction, roughness variation, submillimetre bump, localized end/edge masks, and `WEAR STRENGTH - moderate` controls. Paint chips expose timber only in broken contact-edge patches; metal oxide is sparse and localized. Wood, bamboo, rope and fabric use subtle contact darkening rather than blanket damage. Study geometry, curves, seams, fabric thickness and bevels remain editable. Display labels/backings are presentation only, not proposed gameplay props.

The original seven finish image textures remain packed in the blend. All new study shaders are procedural. No linked blend libraries, downloaded textures, external fonts, HDRIs, add-ons or installed packages are needed to open/render it. `STUDY_README` is embedded in Blender's Text Editor.

## Actual renders

- `material-board.png`: six labelled specimen studies.
- `boat-study.png`: study materials on the actual supplied boat geometry in a studio, not an in-engine capture.
- `tool-studies.png`: four standalone component finish studies, without excluded character geometry.

All three are actual Cycles CPU background renders, 1600 x 1100, 48 samples, seed 31, denoising, AgX. `render-results.json` records actual timings and file sizes. The final previews were visually inspected after rendering; labels and tool framing were checked. Wood grain and fabric weave are intentionally fine and less obvious at reduced image sizes. These are clean, lightly used studies: photorealism is not signed off, and the source boat's geometric simplifications remain.

`self-containment-check.png` and `packed-reference-check.png` are small verification renders. The verifier deliberately points every source image's external filepath to an unavailable Z: location IN MEMORY, then renders the procedural board and the original textured reference. No modified filepaths or proof settings are saved back to the blend.

## Exact reproduction commands

Run from the repository root, using Git Bash or a shell that accepts these quoted Windows forward-slash paths:

```sh
"C:/Program Files/Blender Foundation/Blender 5.2/blender.exe" --background --factory-startup --python-exit-code 1 --python assets/source/material-studies/inspect_source.py > assets/source/material-studies/inspect.log 2>&1
"C:/Program Files/Blender Foundation/Blender 5.2/blender.exe" --background --factory-startup --python-exit-code 1 --python assets/source/material-studies/build_studies.py > assets/source/material-studies/build.log 2>&1
"C:/Program Files/Blender Foundation/Blender 5.2/blender.exe" --background --factory-startup --python-exit-code 1 --python assets/source/material-studies/render_studies.py > assets/source/material-studies/render.log 2>&1
"C:/Program Files/Blender Foundation/Blender 5.2/blender.exe" --background --factory-startup --python-exit-code 1 --python assets/source/material-studies/verify_studies.py > assets/source/material-studies/verify.log 2>&1
```

These four commands were actually run successfully, exit code 0. The build command recreates the owned blend and manifest; the render command explicitly reopens that saved blend before rendering. Rendering and editing the delivered blend do not need the external source directory. Re-authoring with `build_studies.py` or `inspect_source.py` requires the original source at the path below. The verifier's historical preservation baseline is specific to this checkout and external source location.

The first rendering-script attempt exposed Windows UNC-style interpretation of `//preview.png` in pathlib; the final renderer extracts Blender-relative filenames explicitly. Initial verification attempts exposed inactive-scene dependency-graph matrices and Blender 5.2's `Bfont Regular` built-in font naming. Those verifier assumptions were corrected and the final commands passed. `diagnose_saved.py` is the read-only diagnostic used to distinguish cached matrices from actual mesh changes. Blender emitted use_nodes deprecation warnings about Blender 6.0; these were not render errors.

## Verification and scope

`verification.json` and `verify.log` record actual reopen checks:

- Four intended scenes, all six material families, ten family materials with connected color/roughness/bump/wear controls.
- 169 source boat meshes match SHA-256 geometry/UV/world-transform digests in BOTH retained reference and material-application scene. Original relevant bevel/solidify modifier settings match, and the copy has independent mesh datablocks.
- Seven packed source images; no linked libraries or external font dependency.
- Each main preview decoded from PNG, checked for 1600 x 1100 dimensions, non-flat finite pixel data, current timestamps and SHA-256.
- Two additional renders work with source image filepaths made unavailable in memory.
- 174 preservation-baseline files checked: external source, all runtime source/resources, AGENTS.md, DIRECTIONS.md and graph outputs/cache. All source/runtime/graph CONTENT checks match.

Important scope observation: the one baseline mismatch is `graphify-out/cache/last_query_stamp`, a volatile Graphify query timestamp. Its mismatch is explicitly retained in `verification.json`; verification status is `PASS_WITH_SCOPE_OBSERVATION`, not an unqualified claim that every outside-owned byte stayed unchanged. Initial read-only navigation used `graphify query ...` and the repository's `python tools/graphify.py query ... --budget 1700`; no Graphify rebuild/update was run and no graph file was manually edited or restored. Additional out-of-scope untracked files appeared during the run; their origin was not established, and they were left alone. All authored deliverables/scripts/logs for this task are under this directory. No agents, GUI automation, package installation, commit, push or external source save was performed.

The source README says 184 parts, but the seven actual boat collections contain 169 mesh objects (plus the root empty). An unrelated startup cube belongs to another source scene and is not counted as boat geometry. The copy omits that unrelated startup scene. Evaluated study boat bounds are about 13.0271 m X by 7.7400 m Y by 2.8333 m Z; these are whole-model bounds, NOT hull walkable dimensions. Source coordinates remain metres, +X bow, +Z up. Tool orientations are display layouts, not engine-ready transforms.

## Provenance and limitations

Owner source, opened read-only:
`C:/Users/Nathaniel/Desktop/USC COLLEGE/OOP/3d models/Philippine_Fishing_Boat.blend`

The supplied README describes an independent visual reconstruction of AnshiNoWara's Philippine Fishing Boat Sketchfab reference, not the seller's original mesh/textures. That attribution/reference is preserved in the embedded text. No explicit redistribution license was found beside the supplied source; do not treat this task as licensing clearance. New study geometry/shaders are authored here, without new third-party assets.

Not done: game integration, exports, baking PBR texture maps, a tested glTF/LibGDX PBR pipeline, runtime loading, player bounds/collision, interactions, packaging, performance budgets, day/weather variants, fish/island/ocean work or realism approval. Java tests and game builds were not run because runtime code was not changed. The supplied geometry was intentionally not redesigned. Parametric wear masks are art-study approximations, not artist-painted per-contact UV maps; their placement and intensity require further review on final assets. Original rope geometry on the boat remains relatively coarse; the specimen provides a higher-detail three-strand target. No claim of finished boat/game art is made.

## File inventory

`file-inventory.json` lists every owned file with exact byte size and SHA-256 (excluding that inventory itself). Main authoring/verification scripts: `build_studies.py`, `render_studies.py`, `inspect_source.py`, `verify_studies.py`, `diagnose_saved.py`. Evidence: `preservation-before.json`, `source-inspection.json`, `study-manifest.json`, `render-results.json`, `verification.json`, `scope-check.json`, and the four `.log` files. No output from this task is intended for runtime loading yet.
