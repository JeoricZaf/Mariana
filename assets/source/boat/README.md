# Boat editable-source handoff

## What to open

Open `boat.blend` with the installed Blender 5.2.1 LTS. This is a project-local editable working copy, not a claim of copyright ownership or a new runtime export. No geometry was remodeled, joined, triangulated, transformed, or decimated. Existing editable modifiers, UVs, materials, object names, parent hierarchy, collections, presentation setup and source metadata were retained.

Chosen source: `originals/Philippine_Fishing_Boat.blend1`.
Chosen snapshot SHA-256: `98e3e59ca772069f0263a467573fc7a553b2383a11c861518831a4711ab468d6`.

Only working-copy metadata and paths were changed: four `Project ...` scene provenance properties were added, the seven packed-image fallback paths now point to project-local `originals/textures`, and scene render destinations now point to `//evidence/..._render.png`. Packed texture bytes were retained without re-encoding. No modifiers were applied. No armature, animation or new rig was invented; the source's rigging consists of static editable poles, ropes, stays, bindings and lifelines.

## Source retention and provenance

`originals/` retains all 18 supplied files byte-for-byte, including both `.blend` and `.blend1`, glTF, BIN, all seven PNG textures, the supplied ZIP and preview, source README, generator/validator scripts and their historical JSON results. The external directory was read/copied only. SHA-256, sizes and file modification times were compared before/after; the retained snapshot matches. The snapshot is retained by convention, not filesystem write protection.

See `evidence/source_manifest.json` for each original relative path, size, SHA-256 and modification time, plus the original absolute source directory and provenance statement.

The supplied README describes an independent visual reconstruction from the Philippine Fishing Boat reference credited to AnshiNoWara, not a copy of that seller's original geometry/textures. This statement is retained as supplied, not independently verified. See `originals/README.md` for the original reference URL and wording. No explicit license or redistribution grant was found in the supplied README/scripts, and no third-party permission is inferred from the owner supplying these files. Resolve rights before publishing/distributing this asset or its retained source archive.

Do not run `originals/build_boat.py` or `originals/validate_boat.py` as this workflow: they are retained historical source, not new project tools. Neither was executed for this task. The validator's assumptions do not describe the supplied current `.blend`.

## Resolved 169 versus 184 discrepancy

Headless Blender inspections found:

- Supplied current `.blend`: 169 boat mesh objects.
- Supplied `.blend1`: 184 boat mesh objects.
- Supplied glTF: 184 mesh definitions; fresh Blender import creates the same 184 named boat meshes.

These counts refer only to descendants of `BOAT - move this to transform the whole model`, not all scene/data objects. Both Blender sources also contain studio objects and a separate default Scene with Cube, Camera and Light; these were preserved, not cleaned up.

The current `.blend` is missing exactly these 15 meshes present in the backup and glTF:

1. Aft outrigger stay -1 -4.45
2. Aft outrigger stay -1 3.98
3. Aft outrigger stay 1 -4.45
4. Aft outrigger stay 1 3.98
5. Aft rigging pole
6. Aft stem stay
7. Forward outrigger stay -1 -4.45
8. Forward outrigger stay -1 3.98
9. Forward outrigger stay 1 -4.45
10. Forward outrigger stay 1 3.98
11. Forward rigging pole
12. Forward stem stay
13. Side overhead lifeline -1
14. Side overhead lifeline 1
15. Upper ridge lifeline

No mesh-vs-curve conversion or material splitting explains this difference: the missing items are mesh objects absent from the current `.blend`, not simply hidden in its scene. All shared objects match in the audited base geometry/topology/UV fingerprints, material assignments, transforms, parent relationships, modifier and constraint scalar settings, and collection membership. This is not a claim to exhaustively compare every possible Blender datablock/property.

The `.blend1` was therefore chosen to avoid discarding rigging or rebuilding editable source from a baked glTF. Both supplied Blender files remain unchanged in `originals/`. The comparison does not establish why, when, or by whom the 15 parts became absent. The original current scene's `Boat mesh objects = 184` property and supplied README/stats/validation results are stale relative to its actual 169 objects; they have not been silently rewritten.

The backup and imported glTF match all 184 boat names, evaluated per-object triangle counts, summed triangle areas (relative tolerance 1e-5 / absolute 1e-6), and world bounds (1e-5 m). This is a geometry-summary comparison, not proof of byte-identical or exhaustive surface equivalence. Details: `evidence/comparison.json` and `evidence/audit_*.json`.

## Coordinates and dimensions

Source units are metric, metres, scale_length 1.0. Supplied provenance identifies +X as bow and +Z as up. No axis or scale conversion was applied to the editable source.

The complete evaluated boat's world bounding-box dimensions are approximately 13.027115 m X, 7.740000 m Y, 3.971189 m Z. Its Z bounds are approximately 0.089497 to 4.060686 m. The supplied nominal hull shell length of 12.96 m is not the evaluated overall boat X bound; rail/edge geometry and modifiers extend the overall bound. None of these measurements establishes usable player walkable area or engine transforms. The current 169-mesh version's highest point is approximately Z 2.922825 m, reflecting the absent upper rigging/poles.

## Actual Blender verification

Installed executable used, without installing anything:
`C:\Program Files\Blender Foundation\Blender 5.2\blender.exe`

Verified version: Blender 5.2.1 LTS, build hash `9e2066aef7ef`.
All invocations used `--background --factory-startup --disable-autoexec --python-exit-code 1`. All final verification Blender processes exited 0; the working-copy creation also exited 0. Exact commands, exit codes and logs are retained in `evidence/blender_runs.json`, `evidence/blender_runs.creation.json`, and `evidence/*.log`.

Checks completed:

- Opened copied current `.blend`, copied `.blend1` and imported copied glTF in separate headless Blender processes.
- Saved `boat.blend` from the complete backup and reopened it in another fresh Blender process.
- Compared reopened objects, geometry/UV fingerprints, modifiers, materials, hierarchy, collections, units, bounds, actions and libraries against the backup audit.
- Confirmed 184 boat meshes, finite mesh coordinates, seven packed 512 x 512 images with unchanged packed SHA-256, and no linked library dependencies.
- Copied the actual saved `boat.blend` byte-for-byte to `evidence/isolated_probe/boat.blend`. Reopened it in a fresh Blender process where all seven resolved relative PNG fallback paths do not exist; decoded all seven packed images, read every pixel value, and checked finite data and unchanged packed hashes. No external directory was renamed or temporarily hidden.
- Verified the supplied glTF BIN size/dependencies and PNG presence.
- Verified external originals, retained snapshot and graph-output hashes/sizes/mtimes remained unchanged.

The isolated probe is retained test evidence, not the working editable asset. See `evidence/packed_probe.json` and `evidence/verification.json` for machine-readable results.

One initial creation attempt stopped before saving because the audit checked `has_data` before Blender's lazy packed-image decode; this was fixed by forcing the decode first. That failed attempt's log is retained as `evidence/create_editable.first_attempt_failed.log`. A subsequent verification assertion initially rejected Blender's Windows backslash serialization of valid relative image paths; the verifier now checks path components and resolved location instead. Neither issue required changing source content or packed image bytes. Blender emits a non-fatal `Material.use_nodes` deprecation warning concerning Blender 6.0.

## Re-run without overwriting the working source

From the repository root, using the already installed system Python:

    python assets/source/boat/workflow/verify_assets.py

This refreshes only evidence under this directory and the isolated test copy; it does not save `boat.blend` or modify `originals/`. It requires the recorded external source directory to remain available for the final unchanged-source comparison; the editable boat itself has packed images and no such opening dependency. `--create` is only for an initial creation into an absent `boat.blend` and refuses to overwrite an existing file. `prepare_sources.py` similarly refuses to overwrite an existing originals snapshot.

Blender-only scripts import `bpy`/`mathutils` from Blender's Python, not from the system interpreter; no pip installation is needed.

## Bounded scope and limitations

No Java/gameplay edits, engine integration, collision/player-bound changes, game build/tests, packaging test, new runtime export, modeling/weathering pass, render/visual review or engineering validation was performed. Existing source preview is retained evidence supplied by the owner, not a new render. Graphify was queried read-only; graph regeneration was intentionally skipped because the owner's current instruction prohibited graph-output edits. No software was installed; no GUI automation, agents, commits or pushes were used by this task. The pre-existing untracked repository `DIRECTIONS.md` was left untouched. All task-created project files are under `assets/source/boat/`.

Workspace limitation: untracked files under `assets/source/material-studies/` and `tools/asset_pipeline/` appeared after the initial Git-status inspection. They were not created, read for content, edited or removed by this task. This is an observed shared-workspace change, not a claim that this task's files are the repository's only new files. See `evidence/scope_check.json` for the final observed Git state.
