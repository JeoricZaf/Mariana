# Character animation retargeting

Use this to move a skeletal clip from a source rig (for example, Mesh2Motion CC0 clips) onto a Mariana character rig. The output is a GLB, a numeric QA report, a contact sheet and a `.blend` file to play. These tools don't connect anything to the game. Loading a clip in `src/main/java/com/mariana/render/FatherActor.java` is separate work.

Every step runs in headless Blender. Pass the full path to Blender. Don't count on it being on PATH. Write every output under `build/`. The examples below use:

```sh
B="C:/Program Files/Blender Foundation/Blender 5.2/blender.exe"
A=tools/asset_pipeline/animation
W=build/animation/<job>
run() { "$B" --background --factory-startup --python "$@"; }
```

## Inputs

- **Target rig:** a `.blend` file with the skinned character. The Father source the prototypes used is `build/father-abdomen-fix/final/source/fisherman.blend`. It only exists in this local workspace, because no Father `.blend` is tracked under `assets/source/`. That file also has an inactive *Fisherman Cloth Study* scene with its own armature. `retarget.py` exports only the active scene. For cloth work, use a copy of the study scene.
- **Source clips:** GLB files that are never edited. Each `sources.json` pins the URL, license and SHA-256 for each clip. `fetch_sources.py` downloads clips into a pool folder and checks their hashes. Don't add or swap a clip in a pool after you start. A new third-party clip that will be committed also needs a `PROVENANCE.md` or `SOURCES.md` entry (see `AGENTS.md`).
- **Rig profile:** a `rig_profile.json` file that holds the bone mapping, twist rules, blocked face bones, alignment settings and QA thresholds.

The import branches in `load_asset` for FBX, glTF JSON and BVH have not been tested. Only GLB sources and `.blend` targets have been used.

## Steps

1. **Fetch:** `python $A/fetch_sources.py --sources $A/examples/<example>/sources.json --pool $W/pool`
2. **Inspect:** `run $A/inspect_inputs.py -- --report $W/inspection.json <target.blend> $W/pool/<clip>.glb`. This finds the real bone names, parents and rest matrices. Don't guess them.
3. **Profile:** `python $A/make_profile.py --inspection $W/inspection.json --clip-name <name> --map root=Root --out $W/rig_profile.json`. Bones with the same name map 1:1, and `--map` adds the rest. It stops if a target bone has no rule.
   - For an idle, keep the default `--upperarm-max-degrees 48`.
   - For gestures, use `--upperarm-max-degrees 155 --wrist-max-degrees 60`. The wrist flag turns on palm-frame wrist mapping, which fixes the wrist flip raised hands get.
4. **Pick a clip (optional):** `run $A/candidate_motion.py -- --out $W/candidate_motion.json $W/pool/*.glb` measures how far the hands and feet move and how well each clip loops.
5. **Compose (multi-clip loops only):** `run $A/compose.py -- --spec <compose.json> --pool $W/pool --out-blend $W/combined_source.blend --segments $W/segments.json`. Then use `combined_source.blend` as the `--clip` in step 6.
   - `stance_from_first_clip` cycles the first clip's legs under the whole loop. This stops foot slide, but the later clips lose their own stance.
6. **Retarget:** `run $A/retarget.py -- --target <target.blend> --clip <clip> --profile $W/rig_profile.json --out $W/result.glb`
7. **Verify:** `run $A/verify.py -- --input $W/result.glb --profile $W/rig_profile.json --report $W/qa_report.json`. It exits with code 2 on FAIL.
8. **Contact sheet:** `run $A/render_contact_sheet.py -- --input $W/result.glb --qa $W/qa_report.json --out $W/contact_sheet.png --title "Father  /  Dock idle"`. This needs a Python with Pillow on PATH; otherwise pass `--image-python`.
9. **Preview:** `run $A/create_preview.py -- --input $W/result.glb --out "$W/Preview.blend" --title "Father Dock Idle" [--segments $W/segments.json]`. Open the file in Blender and press Space.

Look at the contact sheet yourself. A PASS only means the numbers are inside loose limits. It doesn't mean the motion looks good.

## Examples

Both examples reproduce the prototype GLBs byte for byte when run against the Father source above (checked 2026-11-25).

- `examples/father-idle-dock/`: `idle-subtle.glb` becomes `idle_dock`. Run steps 6–9 with its `rig_profile.json`.
- `examples/father-gesture-stress/`: the clips listen, greet and talk, about 12 s in total. Run step 5 with its `compose.json`, then steps 6–9 with its `rig_profile.json` and `--segments`.

The original runs and their notes are in `build/anim-experiment/out/`. That folder is not tracked. Its `selection_log.md` explains why each clip was picked.

## Reading a QA failure

`qa_report.json` holds every assertion, plus the measurements behind each one.

| Assertion | What usually broke |
| --- | --- |
| `single_scene_and_expected_action` | A second scene or action was exported, or the action name doesn't match `clip_name`. |
| `animated_nodes_skin_the_default_scene` | Some animation channels target an armature the mesh doesn't use, usually the leaked cloth-study armature. See `non_skin_channels`. |
| `arms_down_in_idle` | The arms rise past `upperarm_max_degrees_from_down`. That's expected for gestures, so raise the limit for gesture clips. |
| `body_and_twist_keyframes` | A mapped or twist bone has no rotation track (`missing_rotation_tracks`), or a curve is not finite (`invalid_curves`). |
| `zero_facial_curves` | A face bone got animation. Face bones stay blocked. |
| `mapped_tracks_only` | A bone outside the mapping was animated (`unexpected_tracks`). |
| `pelvis_in_place` | The root motion wasn't removed. The clip walks. |
| `both_soles_near_ground` | A foot floats or sinks. See `sole_height_range_m`. |
| `foot_horizontal_stability` | The feet slide. In a composed loop, use `stance_from_first_clip`. |
| `joint_rotation_limits` | A joint bends too far (`joint_rotation_failures_degrees` and the knee and elbow ranges). This is often a wrist flip: add `--wrist-max-degrees`. |

When you check a GLB, match channel targets by node index against the joints of the default scene's skin. Bone names alone can match a duplicate skeleton. When you render, select the skinned armature's action explicitly. `verify.py` and `render_contact_sheet.py` already do both.

## Known gaps

- Clothing uses only skeletal weights. In the gesture loop, check the raised wrist and bent sleeve near 3.7 s for skinning problems.
- In the gesture loop, the right sandal sits 14–15 mm above the ground.
- No clip has been played in the game yet.
- `python tools/build.py --test` doesn't run these scripts. To check them, rerun the examples and compare the results.
