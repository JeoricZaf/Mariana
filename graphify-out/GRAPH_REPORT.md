# Graph Report - fishing-game  (2026-11-01)

## Corpus Check
- 258 files · ~586,682 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 46 file(s) not represented in the graph (top: .log 11, .vert 6, .frag 5)

## Summary
- 4346 nodes · 9731 edges · 204 communities (171 shown, 33 thin omitted)
- Extraction: 82% EXTRACTED · 18% INFERRED · 0% AMBIGUOUS · INFERRED: 1744 edges (avg confidence: 0.88)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `4a5bb1c2`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- verify_assets.py
- GameSessionTests
- FifthTideGame
- .windBehavior
- com.badlogic.gdx.math.Vector3
- numpy
- Boat
- GameHud
- .stepCountHasExactTickCount
- pipeline.py
- New Boat Integration: Regression Scope and Investigation Plan
- DebugTelemetry
- bx_retopo.py
- bx_kits.py
- .waveBehavior
- Action
- bx_export.py
- .render
- UpgradeId
- SpectralOcean
- Sculptor
- SpectralTransform
- 2. Build the debug mode in vertical TDD slices
- ModelValidationTests
- bmesh
- FifthTideGame.java
- bx_light.py
- carve_rings
- Fifth Tide Boat and Fishing Integration — Implementer Handoff
- Workflow
- bx_rig.py
- build_boat.py
- build_studies.py
- G3djProbe.java
- .parse
- Retopology procedures (tested bpy, Blender 5.2.1)
- UV unwrapping and baking
- .phase
- .scenarioResetDoesNotRetainSessionState
- sys
- Raw bpy snippets
- bx_sculpt.py
- Boat editable-source handoff
- fcurves
- Scenario Game Assets
- Fifth Tide — moderate marine material studies
- play.sh
- PROVENANCE.md
- FifthTideGame
- GameSession
- generate_presentation_assets.py
- WorldRenderer.java
- originals/README.md
- WeatherPreview
- Species
- json
- socket_tube
- Dog
- WorldRenderer
- bx_audit.py
- bx_gn.py
- motivated_interior
- _object_mode
- bx_materials.py
- WaterDetailChecks
- _new
- Working bangka material sources and reproduction
- Phase
- com.badlogic.gdx.math.Matrix4
- bx_previs.py
- _topo
- FloodSurface
- WaterHazard
- .renderFrame
- DebugModeIntegration
- weight_report
- Workflow
- Quality gates
- bx_anim.py
- bake_high_to_low
- Builder
- Prim
- Procedures (tested on Blender 5.2.1 LTS)
- bx_gp.py
- Tested procedures (Blender 5.2.1)
- bouncing_ball
- bx_hair.py
- shading_audit
- _scene
- bx_hardsurface.py
- remesh_stage
- Tested procedures (Blender 5.2.1 LTS, headless)
- Expert notes: sculpting (principles and judgment, by expert)
- bx_gui.py
- bx_review.py
- Tested procedures: scenario-blender-rigging
- Expert notes: scenario-blender-rigging
- preview
- cut_to_disks
- bx_blockout.py
- Quality gates
- Lighting, rendering and compositing
- Workflow
- Geometry Nodes procedures (tested on Blender 5.2.1 LTS)
- Tested procedures (Blender 5.2.1 LTS, headless)
- activate
- Blender retopology
- Expert notes: retopology
- Tested sculpting procedures (Blender 5.2.1 LTS)
- Blender rigging
- _frames
- Blender version deltas: what makes 2.8x to 4.x tutorials misleading in 5.2.1 LTS
- Expert notes: hard surface
- Critique rubric: judge a render like a lighter
- Critique rubric: judging a previs like the experts
- world_coords
- Tested procedures (Blender 5.2.1)
- BlenderEndToEndTests
- Expert notes: animation (by expert, with sources)
- world_bbox
- lightgroup_mix
- Clay
- Expert notes: UV unwrapping and baking
- Grease Pencil (v3, Blender 5.2)
- Critique rubric: judging Grease Pencil output like a 2D lead
- Expert notes: Grease Pencil (principles and judgment, by expert)
- Expert notes: hair and fur
- Tested procedures (Blender 5.2.1 LTS)
- Hair and fur grooming (hair curves, Blender 5.2)
- light_report
- Expert notes: previs, layout, storyboarding, camera language
- audit_material
- Blockout contract tables
- Critique rubric: judging a Geometry Nodes tree, asset or simulation
- Previs, layout and storyboarding
- mirror_drivers
- generate
- Fish
- fit_metarig
- Procedures: Grease Pencil v3 in Blender 5.2 (tested)
- inbetween
- cards_group
- sliver_report
- role
- landmarks
- render_stills
- _own
- Expert notes: previs, layout, storyboarding, camera language
- sock
- Critique rubric: judging a groom like the experts
- Sculpting (heads and characters, Blender 5.2)
- FishingState
- curvature_attribute
- gui_frame
- controls
- Critique rubric: judge a sculpt the way the experts do
- Expert notes: texturing and shading
- 2. Build the debug mode in vertical TDD slices
- Scenario 3D Asset Workflows
- Hand-off sheet and the render-to-real pass
- count
- clamp_probe
- make_cutter
- coll
- FishingButtons
- test_pipeline.py
- ok
- Blender blockout for a render-to-real video pass
- key
- Blender hard surface
- scenario-blender-texturing-shading/SKILL.md
- OceanSpectrum
- breakdown
- Cast styles: what stands in for a character
- audit_handheld
- Expert notes: how the Geometry Nodes experts think
- bx_gp recipes
- onion
- review
- cross_section
- Contract the implementation must satisfy
- Texturing and shading (Blender 5.2)
- check
- Blockout audits
- _Selected
- srgb
- closeup
- Example library
- Levels: density, fidelity, color
- paint
- Blender expert (router and agent protocol)
- light_groups
- _count_path
- ensure_action
- FishingCastRenderChecks.java
- collection
- frame_range_for
- .items
- solid_view
- _sample_points
- verdict

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 119 edges
2. `WorldRenderer` - 114 edges
3. `GameSessionTests` - 85 edges
4. `FifthTideGame` - 83 edges
5. `Sculptor` - 39 edges
6. `GameHud` - 39 edges
7. `Boat` - 33 edges
8. `SceneState` - 32 edges
9. `carve_rings()` - 29 edges
10. `SpectralOcean` - 26 edges

## Surprising Connections (you probably didn't know these)
- `Evidence bundle, identity, overlays` --references--> `MouseLookFilter`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/input/MouseLookFilter.java
- `Automation protocol: file-based, bounded, explicit` --references--> `count()`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → .agents/skills/scenario-blender-hair/scripts/bx_hair.py
- `Refining meshes` --references--> `mesh()`  [INFERRED]
  .agents/skills/scenario-3d/SKILL.md → assets/source/boat/originals/build_boat.py
- `LODs and collision` --references--> `mesh()`  [INFERRED]
  .agents/skills/scenario-blender-export/SKILL.md → assets/source/boat/originals/build_boat.py
- `Task 1.2 — Register a focused test runner with the existing build` --references--> `DebugOptions`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/debug/DebugOptions.java

## Import Cycles
- None detected.

## Communities (204 total, 33 thin omitted)

### Community 0 - "verify_assets.py"
Cohesion: 0.08
Nodes (21): inventory(), main(), sha(), checked(), inventory(), load(), main(), sha() (+13 more)

### Community 1 - "GameSessionTests"
Cohesion: 0.07
Nodes (8): Task 2.9 — Bounded input and frame-time observation, Motion, MouseLookFilter, DayConfig, Selection, SettlementPlanner, CheckedRunnable, GameSessionTests

### Community 2 - "FifthTideGame"
Cohesion: 0.11
Nodes (3): Read first, AudioDirector, InputAdapter

### Community 3 - ".windBehavior"
Cohesion: 0.06
Nodes (9): Fisherman, HeatStatus, StatusEffect, Tool, BUCKET, HAMMER, ROD, SPEAR (+1 more)

### Community 4 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.13
Nodes (7): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WindPaths, WeatherChecks

### Community 5 - "numpy"
Cohesion: 0.11
Nodes (21): _Arrays, _corner_angles(), distortion_review(), _face_measures(), _island_quality(), _min_gap(), move_to_tile(), normalize_texel_density() (+13 more)

### Community 6 - "Boat"
Cohesion: 0.06
Nodes (6): BilgePump, Boat, BoatRoof, CatchCrate, Hull, SharkHazard

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "New Boat Integration: Regression Scope and Investigation Plan"
Cohesion: 0.15
Nodes (12): 1. Establish a reproducible baseline, 2. Agree on gameplay and visual behavior, 3. Design a coherent spatial contract, 4. Design flooding after the baseline, 5. Implementation and verification, only after scope approval, Acceptance criteria to finalize with owner, Expanded boat-asset impact audit, Investigation and decision gates (+4 more)

### Community 12 - "bx_retopo.py"
Cohesion: 0.06
Nodes (31): _adjacency(), clear_cache(), _ctx(), density_unwarp(), density_warp(), fidelity(), freeze(), grid_fill() (+23 more)

### Community 13 - "bx_kits.py"
Cohesion: 0.04
Nodes (36): _animated(), audit_budget(), building(), _capsule(), cast(), _crosses(), crowd(), drive() (+28 more)

### Community 14 - ".waveBehavior"
Cohesion: 0.05
Nodes (15): CrateHazard, Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON (+7 more)

### Community 15 - "Action"
Cohesion: 0.22
Nodes (9): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+1 more)

### Community 16 - "bx_export.py"
Cohesion: 0.06
Nodes (35): stage_backup(), Apple AR Quick Look, Blender 5.2 exporters, Engine facts for Blender exports, Godot 4, Headless check, Roblox, three.js and the web (+27 more)

### Community 17 - ".render"
Cohesion: 0.07
Nodes (8): BucketCycle, HullWaterMotion, LeakVisual, SceneState, SharkVisual, BoatRenderCheck, HullWaterRenderChecks, WaterRenderChecks

### Community 18 - "UpgradeId"
Cohesion: 0.12
Nodes (8): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer, Wallet

### Community 19 - "SpectralOcean"
Cohesion: 0.05
Nodes (7): OceanMaterial, SpectralOcean, WaterBreakers, WaterCaustics, WaterCoast, WaterWake, OceanGpuChecks

### Community 22 - "2. Build the debug mode in vertical TDD slices"
Cohesion: 0.15
Nodes (12): 0. Context, working-tree safety, and scope, 1. Baseline and test harness, 4. Documentation and final review, Confirmed historical use cases, Do not erase the owner's work, Fifth Tide Developer Mode Implementation Plan, Required first-sitting acceptance, Risks, tradeoffs, and decisions (+4 more)

### Community 24 - "bmesh"
Cohesion: 0.09
Nodes (16): 0. Setup for the review, 1. Fit for purpose (budget and brief), 2. Flow (wire sheet), 3. Poles, 4. Shape (subdivided matcap sheet vs sculpt), 5. Hygiene, 6. Game-specific, 7. Honesty of the report (+8 more)

### Community 25 - "FifthTideGame.java"
Cohesion: 0.05
Nodes (5): DebugOptions, DesktopLauncher, BoatDeck, Position, DebugScriptIntegrationChecks

### Community 26 - "bx_light.py"
Cohesion: 0.06
Nodes (29): 2. Value structure, desaturated (blocker), 9. Sequences (major), analyse(), back_to_beauty(), _box_mean(), _box_sum(), clay(), contact_sheet() (+21 more)

### Community 27 - "carve_rings"
Cohesion: 0.10
Nodes (13): add_ring(), _align_cyclic(), _angle_corner(), bridge(), bridge_reduce(), carve_rings(), resample_ring(), _corner_resample() (+5 more)

### Community 28 - "Fifth Tide Boat and Fishing Integration — Implementer Handoff"
Cohesion: 0.12
Nodes (16): 0. Mandate, context and non-negotiable safety, 1. Current source map — verify before relying on it, 2. Approved experience and explicit engineering defaults, 3. Investigation and baseline tasks — do these before choosing coordinates, 4. TDD discipline and exact isolated commands, 5. Implementation slices — one test/red/green cycle per checkbox, 6. Risks and decision gates, A. Spatial contract (+8 more)

### Community 29 - "Workflow"
Cohesion: 0.12
Nodes (17): E. Bake setup (before pressing bake), bake_review(), aim(), checker_review(), _copy_with_material(), curvature_from_normal(), _drop_scene(), explode() (+9 more)

### Community 30 - "bx_rig.py"
Cohesion: 0.07
Nodes (29): D. Deformation (numbers guide, renders decide), aim(), apply_pose(), bones_mesh(), closeup(), deformation_report(), _dist_to_chain(), hinge() (+21 more)

### Community 31 - "build_boat.py"
Cohesion: 0.10
Nodes (18): Refining meshes, Batch conversion, Blender export (engine-ready files), Characters, Common mistakes, LODs and collision, Procedure, Quick reference (+10 more)

### Community 32 - "build_studies.py"
Cohesion: 0.14
Nodes (13): P13. Checks: audit, value report, previews, apply(), bamboo_piece(), box(), curve(), cylinder(), light(), material() (+5 more)

### Community 34 - ".parse"
Cohesion: 0.10
Nodes (17): bpy reliability checklist (compact), bpy reliability for agents (Blender 5.2), GUI habits and their agent substitutes, Measurable in code, Needs a render and visual judgment, Procedures (all ran in 5.2.1 unless marked), Quality gates for generated scripts, Why each rule exists (ranked, with sources) (+9 more)

### Community 35 - "Retopology procedures (tested bpy, Blender 5.2.1)"
Cohesion: 0.07
Nodes (24): P0. Import (every session), P10. Checks and review renders, P11. Game low poly finishing (SpeedChar, Lampel), P12. Expression / deformation smoke test (Surface Deform follows shape keys), P13. Handoff hygiene (Kaspar Finale [01:56:19], [01:58:41]), P14. Finishing an AI-generated or scanned mesh (composition), P1b. Read the sculptor's face sets: a ready-made landmark map, P2. The retopo stack (Kaspar Snow Live #1 [00:11:32], BCON22 frames 00:22:53 to 00:26:38) (+16 more)

### Community 36 - "UV unwrapping and baking"
Cohesion: 0.09
Nodes (17): A. Seams, B. Unwrap and stretch, C. Texel density, Critique rubric: judging UVs and bakes like the experts, D. Packing, G. The visual pass (always, before saying done), Digests, Sources (+9 more)

### Community 37 - ".phase"
Cohesion: 0.14
Nodes (4): FamilyDay, FamilyState, Dawn, Settlement

### Community 38 - ".scenarioResetDoesNotRetainSessionState"
Cohesion: 0.13
Nodes (9): DebugController, Overlay, FISHING, SPATIAL, WATER, DebugScenario, CALM, FISHING (+1 more)

### Community 39 - "sys"
Cohesion: 0.12
Nodes (7): lane_x(), finish(), pose(), start(), sun(), main(), GraphifyLauncherTests

### Community 40 - "Raw bpy snippets"
Cohesion: 0.09
Nodes (22): AO bake: distance and occluders, Custom cage object, DirectX output (Unreal) and reading a DirectX map, Game low: triangulate what you ship, Mirror U + Flip UDIM (film symmetry), Move a region to a UDIM tile, Multires bake, Offset a stacked copy one tile before baking (+14 more)

### Community 41 - "bx_sculpt.py"
Cohesion: 0.07
Nodes (19): Measurements made while building this skill [added], P14. Explicit planes on a mesh: plane_cut, corner_cut, planarity, P2. Blockout: smooth-blend Clay (default for heads), bezier(), _components(), curvature_radius(), ellipsoid(), expert_brush() (+11 more)

### Community 42 - "Boat editable-source handoff"
Cohesion: 0.22
Nodes (8): Actual Blender verification, Boat editable-source handoff, Bounded scope and limitations, Coordinates and dimensions, Re-run without overwriting the working source, Resolved 169 versus 184 discrepancy, Source retention and provenance, What to open

### Community 43 - "fcurves"
Cohesion: 0.08
Nodes (17): P4 Blocking to spline (verbatim, test_rigify_jump.py), add_cycles(), auto_holds(), blocking_to_spline(), capture_pose(), channelbag(), fcurves(), fill_key_columns() (+9 more)

### Community 44 - "Scenario Game Assets"
Cohesion: 0.05
Nodes (31): Isometric templates, Maintaining the template references, Publication, Scenarians only, Common mistakes, Isometric tiles and masked fills, Overview, Parallax backgrounds, Preparing a variation-batch reference (+23 more)

### Community 45 - "Fifth Tide — moderate marine material studies"
Cohesion: 0.25
Nodes (7): Actual renders, Exact reproduction commands, Fifth Tide — moderate marine material studies, File inventory, Open the deliverable, Provenance and limitations, Verification and scope

### Community 52 - "generate_presentation_assets.py"
Cohesion: 0.18
Nodes (7): build(), geometry(), mask(), write_bundle(), generate_creak(), noise_loop(), save_sound()

### Community 56 - "Species"
Cohesion: 0.13
Nodes (8): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER

### Community 57 - "json"
Cohesion: 0.06
Nodes (22): glb_summary(), main(), bounds(), custom_properties(), digest_mesh(), main(), object_record(), scalar_properties() (+14 more)

### Community 58 - "socket_tube"
Cohesion: 0.11
Nodes (14): 8. Baking, P8. Replace a limb the auto-remesh got wrong with a geodesic socket tube, boundary_loops(), inside(), _cut(), ins(), cut_region(), nearest_vertex() (+6 more)

### Community 60 - "WorldRenderer"
Cohesion: 0.20
Nodes (3): RodFlex, Shapes, WorldRenderer

### Community 61 - "bx_audit.py"
Cohesion: 0.09
Nodes (19): _attached(), audit(), _bm_from(), _boundary_loops(), _cli(), deliverable(), fidelity(), _flipped() (+11 more)

### Community 62 - "bx_gn.py"
Cohesion: 0.07
Nodes (16): _aim(), append_group(), _assign(), attach(), idname(), _input_item(), _is_source(), material() (+8 more)

### Community 63 - "motivated_interior"
Cohesion: 0.10
Nodes (19): aim(), bounds(), direction(), eevee_softness(), energy_for(), eye_light(), fake_sun(), free_distance() (+11 more)

### Community 64 - "_object_mode"
Cohesion: 0.15
Nodes (14): Jonathan Lampel (BCON23), _edit_mode(), _get_pins(), _get_uv(), _layer(), _object_mode(), pin_loops(), prepare_low() (+6 more)

### Community 65 - "bx_materials.py"
Cohesion: 0.06
Nodes (19): classify_texture(), _dab_weights(), dilate(), find_texture_set(), gaussian_blur(), high_pass(), _light(), _load_exr() (+11 more)

### Community 67 - "_new"
Cohesion: 0.14
Nodes (22): add_decal(), add_wear(), _attr_fac(), edge_wear_group(), _feed(), get_material(), _group_node(), grunge_group() (+14 more)

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Existing model provenance is NOT cleared by the texture licence, Included third-party texture, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 70 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.14
Nodes (6): DebugWorldOverlay, Segment, Diagnostics, WaterSample, DebugRenderChecks, OceanHullMaskGpuChecks

### Community 71 - "bx_previs.py"
Cohesion: 0.08
Nodes (20): audit(), _belongs(), _cam_view(), coverage(), eye_z(), fcurves(), handheld(), _height() (+12 more)

### Community 72 - "_topo"
Cohesion: 0.15
Nodes (8): _face_components(), face_set_border(), face_set_components(), face_set_map(), face_set_review(), face_sets(), face_verts(), _topo()

### Community 75 - ".renderFrame"
Cohesion: 0.13
Nodes (3): DebugEvidence, DebugScriptRunner, DebugEvidenceChecks

### Community 77 - "weight_report"
Cohesion: 0.10
Nodes (19): P4. Bind with verification and fallback, armature_first(), assign_rigid(), bind(), clean_weights(), deform_names(), islands(), nearest_deform_bone() (+11 more)

### Community 78 - "Workflow"
Cohesion: 0.09
Nodes (20): P11. Face: shape keys, L/R split, on-face controls, P8. Weight fixes as data (no brush), action_drive(), activate(), con(), copy_bone(), face_control(), fk_ik_switch() (+12 more)

### Community 79 - "Quality gates"
Cohesion: 0.12
Nodes (18): 1. Intent and staging (Block A), 2. Timing and spacing, 3. Arcs and paths, 5. Overlap, secondary, attention, 6. Squash, stretch, smears, Critique rubric: how these animators judge a shot, Staging thresholds: calibration [added], The review pack (render it, then open every image) (+10 more)

### Community 80 - "bx_anim.py"
Cohesion: 0.09
Nodes (23): 4. Weight, contacts, physics, _auto_camera(), balance_report(), _dot(), format_staging(), _frame_set(), graph_image(), _hull2d() (+15 more)

### Community 81 - "bake_high_to_low"
Cohesion: 0.19
Nodes (9): F. Baked maps, bake_high_to_low(), bake_multires(), bake_sanity(), _bake_target(), _drop_targets(), island_mask(), _save_image() (+1 more)

### Community 82 - "Builder"
Cohesion: 0.17
Nodes (6): Builder, curve_array_tree(), growth_tree(), particle_drop_tree(), scatter_tree(), Workflow

### Community 83 - "Prim"
Cohesion: 0.09
Nodes (16): P17. Costume cue, _local(), Prim, _rot(), sd_cone(), sd_ellipsoid(), fn(), sd_mirror_x() (+8 more)

### Community 84 - "Procedures (tested on Blender 5.2.1 LTS)"
Cohesion: 0.07
Nodes (28): Andrew Price (Blender Guru) on fundamentals, ENnEYoUpFfU, Andrew Price on composition, O8i7OKbWmRM, Andrew Price on EEVEE, -gW6vk_OuNQ, Andy Goralczyk (Blender Studio art director) on film lighting, APgQKQgAdyU, Expert notes: lighting, color, rendering, compositing, composition, Gleb Alexandrov (Creative Shrimp) on EEVEE portraits, 6hPZ0ckL5I0, Jacob Holiday (VFX) and Nathan Vegdahl (color science), qt1GidFwVt0, SqJ_rtaPqg4, Lino Thomas (Egosoft art director) on color, Xqne7oRxSjM (+20 more)

### Community 85 - "bx_gp.py"
Cohesion: 0.08
Nodes (14): add_shape(), circle(), drawing_stats(), edit_op(), ellipse(), layer(), lineart(), material() (+6 more)

### Community 86 - "Tested procedures (Blender 5.2.1)"
Cohesion: 0.09
Nodes (20): P0. Import the toolkit, P12. Story Tools wiring for a live session, P13. Camera moves that feel physical (Dillon Gu), P14. 2D/3D hybrid boards: carriers, glass rig, facing, P16. The traps, reproduced, P18. Coverage run in the animatic: one scene, several scene strips, retime by moving the cut (Story Tools), P1. Beats of information, then shots (Hjalti), P20. Cost and camera gates: what the audit refuses (+12 more)

### Community 87 - "bouncing_ball"
Cohesion: 0.13
Nodes (18): bx_anim API (one line each; docstrings have the details), bouncing_ball(), axis_angle(), dz_at(), fl_of(), key_x(), stretched(), vx_at() (+10 more)

### Community 88 - "bx_hair.py"
Cohesion: 0.14
Nodes (15): add_asset(), along_curve_attr(), _attr_group(), build_stack(), _ctx_obj(), move(), _object_mode(), _place_after() (+7 more)

### Community 89 - "shading_audit"
Cohesion: 0.14
Nodes (16): _bm(), boolean_report(), _curved_faces_pre(), cuts_on_curvature(), cutter_report(), _dihedral(), find_edges(), _free() (+8 more)

### Community 90 - "_scene"
Cohesion: 0.09
Nodes (15): aim_camera_at_frame_point(), bake_probes(), _collection(), color_setup(), cycles_gpu(), freestyle(), mask_workbench(), matte() (+7 more)

### Community 91 - "bx_hardsurface.py"
Cohesion: 0.11
Nodes (15): apply_scale(), as_cutter(), _bbox_world(), _collection(), cutters_of(), _face_samples(), hide_cutters(), _link_only() (+7 more)

### Community 92 - "remesh_stage"
Cohesion: 0.10
Nodes (12): P1. Inspect the source before planning, P13. Test character, P3. Resolution ladder, _co_of(), drop_islands(), _labels(), mirror_error(), remesh_stage() (+4 more)

### Community 93 - "Tested procedures (Blender 5.2.1 LTS, headless)"
Cohesion: 0.10
Nodes (19): P10 Layering in 5.2 (verbatim, test_bx_anim.py), P11 Pose propagation on dense or baked keys (verbatim, test_procedures.py), P12 Pose library as data, partial blend (verbatim, test_procedures.py), P13 Playblast with audio (test_procedures.py), P14 Rotate about a contact point (verbatim, test_procedures.py), P15 Measurement loop (verbatim, test_rigify_jump.py), P16 Bouncing ball on one object (verbatim, test_bx_anim.py), P18 A ball shot staged and reviewed (verbatim, test_ball_shot.py) (+11 more)

### Community 94 - "Expert notes: sculpting (principles and judgment, by expert)"
Cohesion: 0.08
Nodes (19): Damiaan Thelen (lead character artist, Egosoft), Expert notes: sculpting (principles and judgment, by expert), Grant Abbitt (long-time Blender educator), Henning Sanden (FlippedNormals co-founder, film and games sculptor), Jim Morren (CG Boost; realistic head), Julien Kaspar (Blender Studio character artist: Spring, Coffee Run, Sprite Fright), Keelan Jon (character artist and teacher; the most scriptable method), Nikolay Naydenov (SpeedChar; character artist at Gameloft, 15 years) (+11 more)

### Community 95 - "bx_gui.py"
Cohesion: 0.14
Nodes (11): activate_brush(), brush(), redraw(), run(), screenshot(), set_paint_color(), set_view(), stroke() (+3 more)

### Community 96 - "bx_review.py"
Cohesion: 0.16
Nodes (14): _cleanup(), _cli(), _extent(), _face_count(), _fcurves(), _look_at(), _make_wires(), _persp_distance() (+6 more)

### Community 97 - "Tested procedures: scenario-blender-rigging"
Cohesion: 0.15
Nodes (11): P10. Preserve Volume done right (Blender-only rigs), P12. Mechanical / hard surface, P14. Rigify internals worth knowing when scripting, P1. Model check and fix, P2. Landmarks from the mesh (volume snapping substitute), P5. Test poses, numbers, renders, P6. Manual rig: skeleton, twist chains, FK/IK, IK, foot roll, symmetry, DEF, organization, P9. Corrective shape key without sculpting (+3 more)

### Community 98 - "Expert notes: scenario-blender-rigging"
Cohesion: 0.09
Nodes (18): 1. Placement, roll, hierarchy, 2. Rigify (CGDive, Demeter, Ivan Cappiello), 3. Manual rig architecture (CGDive, Level 3), 4. Weighting, 5. Corrective shape keys, 6. Faces, 7. Mechanical and special rigs, 8. Fundamentals as pitfalls (Wayne Dixon) (+10 more)

### Community 99 - "preview"
Cohesion: 0.16
Nodes (13): cornea_material(), _drop_scene(), _frame(), _materials(), output_node(), preview(), _preview_shapes(), principled() (+5 more)

### Community 100 - "cut_to_disks"
Cohesion: 0.07
Nodes (19): bake_id(), cut_to_disks(), _dijkstra(), _edge_cost(), _edge_pairs(), _face_labels(), face_weights_from_vgroup(), island_topology() (+11 more)

### Community 101 - "bx_blockout.py"
Cohesion: 0.11
Nodes (10): audit_cuts(), audit_frames(), bind_cuts(), _bound_markers(), cut_list(), guard(), lens_for_coverage(), _shots() (+2 more)

### Community 102 - "Quality gates"
Cohesion: 0.10
Nodes (19): B. Rig structure and usability, C. Weights (numbers), Critique rubric: scenario-blender-rigging, E. Correctives and faces, F. Report honesty, P7. Rig test suite (manual rigs), cycle_check(), evaluate() (+11 more)

### Community 103 - "Lighting, rendering and compositing"
Cohesion: 0.11
Nodes (15): 7. Engine artifacts (major for finals, minor for previews), P15. Stylized / NPR, outline_hull(), probe_points(), probe_report(), register_aovs(), sun_azimuth(), Blender 5.2 notes (+7 more)

### Community 104 - "Workflow"
Cohesion: 0.10
Nodes (14): 7. Face and lip sync, 8. Technical hygiene, GUI-only techniques and their substitutes, P17 Knee pop, rotation flips, balance (verbatim, test_rigify_jump.py), accent_frames(), audio_envelope(), fix_rotation_flips(), floor_slab() (+6 more)

### Community 105 - "Geometry Nodes procedures (tested on Blender 5.2.1 LTS)"
Cohesion: 0.11
Nodes (19): 0. Build rules for 5.2 (raw bpy), 1. bx_gn quick reference, Geometry Nodes procedures (tested on Blender 5.2.1 LTS), Node identifiers (verified to instantiate in 5.2.1), Procedure A: attribute pipeline to the shader (Thommes BCON22 00:09:19), Procedure B: custom simulation with a float state (Thommes BCON23 00:11:12 to 00:16:11), Procedure C: iterative topology operation with a repeat zone (Erindale 00:47:08), Procedure D: per-element generator with for-each (Thommes BCON24 00:28:54) (+11 more)

### Community 106 - "Tested procedures (Blender 5.2.1 LTS, headless)"
Cohesion: 0.11
Nodes (17): Not run here, P0. Import and conventions, P10. School B: barrel as a lathe cage, P11. Support loops, creases, P12. Game routes, P13. PzThree iteration: apply one subdivision level per pass, P14. Review renders, P15. Collapse for rigging or export (du Mont) (+9 more)

### Community 107 - "activate"
Cohesion: 0.15
Nodes (13): 6. Readability, Hjalti Hjalmarsson, Blender Studio director (Charge, Sprite Fright), P15. Depth fog planes (Hjalti, Charge), activate(), _bm_mesh(), floor_plan(), add(), label() (+5 more)

### Community 108 - "Blender retopology"
Cohesion: 0.12
Nodes (12): Film and animation retopology, Game low poly, Ground truth files (CC-BY, Blender Studio), Setup, tools and beginner-level confirmations, Sources (24 videos, 2 Blender Studio files), Blender 5.2 notes, Blender retopology, Establish first (+4 more)

### Community 109 - "Expert notes: retopology"
Cohesion: 0.12
Nodes (15): 10. GUI-only techniques and the headless substitute, 2. Jonathan Lampel (BCON24, PAK5zQONgvs): why topology behaves, 3. Vilem Duha (BCON23, 7AR9-LxY6AQ): fit the subdivided surface, 4. Dikko: face map (SwM19PgSdCM) and body layout (3WnW_ZFXudk), 5. Nikolay Naydenov (SpeedChar, Gameloft): game character low poly, 6. Setup and confirmations (Jamie Dunbar, CG Boost, Grant Abbitt, Ryan King, Kenny), 7. Ground truth: Blender Studio production meshes (bx_audit, calibration file), 8. Disagreements and the deciding condition (+7 more)

### Community 110 - "Tested sculpting procedures (Blender 5.2.1 LTS)"
Cohesion: 0.12
Nodes (17): P10. Face sets without sculpt operators, P11. Expression on a shape key (neutral basis), readable size, and the hand-off reprojection, P12. Headless operator matrix (Blender 5.2.1, `probe_headless_ops.py`), P13. Real brushes in a live GUI session (bx_gui + the experts' settings), P15. Shading-level form check, P16. Stylized hair as clumps (separate object), P1. Design table before geometry, P4. Place strokes like a viewport (view rays, not nearest) (+9 more)

### Community 111 - "Blender rigging"
Cohesion: 0.11
Nodes (13): add_metarig(), corrective_driver(), drive(), drive_shape(), enable_rigify(), remap_driver(), Blender 5.2 notes, Blender rigging (+5 more)

### Community 112 - "_frames"
Cohesion: 0.18
Nodes (10): 1. Watchmaker: still, one character, interior, audit_distance(), audit_framing(), audit_ground(), audit_intersections(), audit_occlusion(), _camera(), _frames() (+2 more)

### Community 113 - "Blender version deltas: what makes 2.8x to 4.x tutorials misleading in 5.2.1 LTS"
Cohesion: 0.06
Nodes (34): X(), 10. EEVEE (legacy 2.8 to 4.1) vs EEVEE Next (4.2+), 11. Cycles, 12. Color management, 13. Compositor, 14. Geometry nodes, 15. Animation, 16. Rigging (+26 more)

### Community 114 - "Expert notes: hard surface"
Cohesion: 0.12
Nodes (12): Added by this skill (measured in 5.2.1), Disagreements and deciding conditions, Expert notes: hard surface, Jonathan Lampel (CG Cookie, loops vs bevels vs creases, 2021), Josh Gambrell (Blender Bros), Pedro Augusto (BCON23, hard surface for games, 2023), PzThree (subD to multires, 2022), rileyb3d (Mastering subD, 2025) (+4 more)

### Community 115 - "Critique rubric: judge a render like a lighter"
Cohesion: 0.12
Nodes (11): 1. One-second read (blocker), 5. Color (major), 6. Composition (major), 8. Comp finish (minor), Critique rubric: judge a render like a lighter, Report template, Lighting design and color, Rendering, compositing, composition, stylized (+3 more)

### Community 116 - "Critique rubric: judging a previs like the experts"
Cohesion: 0.18
Nodes (10): 1. Beats and structure (Hjalti), 3. Each shot, 4. Camera language and mood (Dillon, Hjalti), 5. Continuity, 8. Hybrid boards (Spitfire, Renato, BouncyBrain), 9. Honesty of the delivery, Critique rubric: judging a previs like the experts, What the numbers cannot judge (+2 more)

### Community 117 - "world_coords"
Cohesion: 0.18
Nodes (5): corrective_from_targets(), mannequin(), model_check(), skin_jacobian(), world_coords()

### Community 118 - "Tested procedures (Blender 5.2.1)"
Cohesion: 0.12
Nodes (16): P11. Headless painting through UV space, P12. Photo texture pattern extraction (Kaspar, Snow #4), P14. Camera-ray world for lookdev (Kaspar, Snow #7), P15. Global clay switch driven by one property (Kaspar, Snow finale), P17. Hand-painted stylized light, procedurally (Grant Abbitt, 5.1 guide), P18. Environment grime from a numpy color-attribute mask plus Color Burn (Price), P19. Physical UV scale for tiling sets (Price), P20. Baking procedural channels (pointer to scenario-blender-uv-baking) (+8 more)

### Community 120 - "Expert notes: animation (by expert, with sources)"
Cohesion: 0.09
Nodes (17): 5.2 translation of old UI in these videos, Alex Nagy (character animator, "Alex on Story"), Animation and Rigging module (Sybren Stuvel, Christoph Lendenfeld, Nathan Vegdahl), Dillon Gu (founder, DillonGoo Studios), Disagreements and the deciding condition, Expert notes: animation (by expert, with sources), Hjalti Hjalmarsson (Blender Studio veteran animator; many open movies), Joey Carlino (Blender educator) (+9 more)

### Community 121 - "world_bbox"
Cohesion: 0.19
Nodes (10): _attr_summary(), attribute(), _components(), evaluated(), instance_transforms(), positions(), _read(), _ref_bounds() (+2 more)

### Community 122 - "lightgroup_mix"
Cohesion: 0.12
Nodes (10): 4. Motivation and plausibility (major), Wyatt Hall and the Singularity team on stylized looks, M4v_hfGF4EM, NJGyiWqNJoE, P14. S7 end to end (stylized character, workshop at dusk), comp_finish(), comp_tree(), _gain3(), lightgroup_mix(), load_comp_asset() (+2 more)

### Community 124 - "Expert notes: UV unwrapping and baking"
Cohesion: 0.14
Nodes (13): Expert notes: UV unwrapping and baking, Grant Abbitt, Multires bake in 5.x, Jim Morren (CG Boost), Josh Gambrell (Blender Bros), Juan Hernandez (CG Boost), UDIMs, Julien Kaspar (Blender Studio), Snow UV lives and the 2024 UV guide, My measurements in 5.2.1 [added, verified], Nikolay Naydenov (SpeedChar, Gameloft), production frame (+5 more)

### Community 125 - "Grease Pencil (v3, Blender 5.2)"
Cohesion: 0.13
Nodes (10): Sources: Grease Pencil, Blender 5.2 notes, Common mistakes, Establish first, Grease Pencil (v3, Blender 5.2), Numbers, Quality gates, References (+2 more)

### Community 126 - "Critique rubric: judging Grease Pencil output like a 2D lead"
Cohesion: 0.14
Nodes (12): 1. Structure and editability, 2. Line quality, 3. Fills and color, 4. Staging and depth, 5. Timing, spacing and in-betweens, 6. 2.5D and hybrid, 7. Delivery evidence, Critique rubric: judging Grease Pencil output like a 2D lead (+4 more)

### Community 127 - "Expert notes: Grease Pencil (principles and judgment, by expert)"
Cohesion: 0.14
Nodes (12): Expert notes: Grease Pencil (principles and judgment, by expert), Falk David (led the GP3 rewrite), Falk David, Rik Schutte, Pablo Fournier (Blender developers and Studio animators): GP3 updates and showcase (BCON24, 4.3), Grant Abbitt (educator, gamedev.tv): GP drawing for absolute beginners (4.4, GP v3), Outdated content vs 5.2 (do not follow), Pablo Fournier (Studio animator, NPR cowboy), Rik Schutte (Studio animator), Tom Viguier (technical director, Andarta Pictures): Ewilan's Quest, a 2D series in GP (BCON24, legacy GP on 3.6) (+4 more)

### Community 128 - "Expert notes: hair and fur"
Cohesion: 0.13
Nodes (10): Daniel Bystedt: GN hair cards for games (own channel, `g_ZIOafq4QU`), Daniel Bystedt: human hairstyle as a layered node graph (BCON23, `Kx88edAbiek`), Expert notes: hair and fur, Kerstin Schmidbauer: full-body animal fur (BCON25, `ZrBbNhCgGww`), Sara Matsumoto: mesh hair from hair curves (BCON24, `vXBL-oiqY7Q`), Simon Thommes: procedural fur in geometry nodes (Blender Studio, `gCQN5vNgHiI`), Where they disagree, and what decides, Best timestamps (+2 more)

### Community 129 - "Tested procedures (Blender 5.2.1 LTS)"
Cohesion: 0.14
Nodes (13): P11. Live session: brush setup and hand-off (GUI), P1. Surface prep and UV check, P2. Groom object, even roots, guides as data, attachment, P3. Guide resolution and shaping, P4. Asset modifiers and inputs, P5. Masks and density maps, P6. Procedural stacks, P7. Part and hairline (Bystedt) (+5 more)

### Community 130 - "Hair and fur grooming (hair curves, Blender 5.2)"
Cohesion: 0.13
Nodes (12): distance_weights(), group_weights(), _mesh_arrays(), sample_roots(), Blender 5.2 notes, Common mistakes, Establish first, Hair and fur grooming (hair curves, Blender 5.2) (+4 more)

### Community 131 - "light_report"
Cohesion: 0.17
Nodes (8): 3. Form and light quality (major), angles(), angular_size(), _cam_axes(), level_of(), light_report(), _source_m(), _sync()

### Community 132 - "Expert notes: previs, layout, storyboarding, camera language"
Cohesion: 0.22
Nodes (6): 7. Edit and timing, Pablo Fournier (Blender Studio) and Falk David (Blender developer), P11. Coverage from one action (Story Tools, Pablo Fournier), move_cut(), retime_cut(), slip()

### Community 133 - "audit_material"
Cohesion: 0.17
Nodes (7): 4. Bump and normals, P1. PBR material from a downloaded texture set, audit_material(), _consumers(), linear_to_srgb(), _upstream(), value_report()

### Community 134 - "Blockout contract tables"
Cohesion: 0.14
Nodes (13): Blockout contract tables, Camera rigs, Color, Dimensions, Easing and motion, Format, Handheld budgets, Lenses (+5 more)

### Community 135 - "Critique rubric: judging a Geometry Nodes tree, asset or simulation"
Cohesion: 0.14
Nodes (9): 1. The tree is sound (always), 2. The result is right (numbers before looks), 3. It is a tool, not a tree (reusable assets), 4. It is cheap enough, 5. Simulations behave, 6. It looks right (render and open it), Critique rubric: judging a Geometry Nodes tree, asset or simulation, Sources (+1 more)

### Community 136 - "Previs, layout and storyboarding"
Cohesion: 0.08
Nodes (22): cross(), layout(), _node_height(), 2. Treatment and length (Hjalti), Additions in this skill [added], P17. Layout bone subset on a real rig (Selection Sets substitute), P19. Rigify proxies: enable Rigify first, ensure_rigify() (+14 more)

### Community 137 - "mirror_drivers"
Cohesion: 0.15
Nodes (10): Apple ARKit: 52 blend shapes, Export, Face shape sets, Meta Lipsync: 15 visemes, Roblox dynamic heads: 50 FACS poses, _flip(), _is_array(), mirror_drivers() (+2 more)

### Community 138 - "generate"
Cohesion: 0.13
Nodes (13): A. Model and placement (before generating or binding), P3. Rigify metarig: add, fit, check, face, generate, bend_angle(), _bvh(), check_metarig(), generate(), inside(), Common mistakes (+5 more)

### Community 139 - "Fish"
Cohesion: 0.12
Nodes (5): Fish, FishingLine, FishingRod, Ocean, Swimmer

### Community 140 - "fit_metarig"
Cohesion: 0.20
Nodes (6): _descendants(), fit_metarig(), _frame(), move_points(), _set_limb_roll(), transform_bones()

### Community 141 - "Procedures: Grease Pencil v3 in Blender 5.2 (tested)"
Cohesion: 0.15
Nodes (11): P1. Data model from scratch: object, layers, materials, strokes, fill with a hole, P2. Stage, lighting and render settings, P3. Timing: blank, additive, instanced and empty keys, native interpolation, P4. Masked Multiply shadow layer (Grant Abbitt) and layer groups, P5. Modifiers are regular object modifiers, P6. Line Art object from the add operator, baked to strokes, P7. Procedural strokes with a fill from Geometry Nodes, baked to editable layers (Weigl's bridge), P8. Layer parented to an object, layer transforms (+3 more)

### Community 142 - "inbetween"
Cohesion: 0.19
Nodes (8): _arrays(), cycle(), _ease(), exposures(), inbetween(), interpolate(), _layer(), match()

### Community 143 - "cards_group"
Cohesion: 0.15
Nodes (7): resample(), P10. Hair cards and tubes for games (Bystedt, Matsumoto), add_cards(), card_material(), cards_group(), hair_material(), _s()

### Community 144 - "sliver_report"
Cohesion: 0.19
Nodes (8): Rubric, Louis du Mont (CG Boost, Frogbot course, 2026, Blender 5.x), collapse(), _eval_copy(), game_version(), sliver_report(), _toggle_eval(), tri_count()

### Community 145 - "role"
Cohesion: 0.19
Nodes (8): P5. Shading audit and triage loop, hard_surface_stack(), _micro(), mirror_seam_fix(), order_stack(), role(), _state_before(), Common mistakes

### Community 146 - "landmarks"
Cohesion: 0.10
Nodes (15): 1.1 The requirement map (BCON22, OLwtul3ngB8), 1.2 Setup and maintenance (Snow), 1.3 Face (Snow #1, #2), 1.4 Hair shells, eyes, reuse (Snow #3), 1.5 Limbs, hands, body (Snow #4, #5), 1.6 Volume (Snow #5, #6), 1.7 Clothing (Snow #6, #7, Finale), 1.8 Handoff and effort (Finale, #6) (+7 more)

### Community 147 - "render_stills"
Cohesion: 0.19
Nodes (9): P10. The animatic edit, P7. Stills, contact sheet, single frames, ab_lens(), animatic(), contact_sheet(), render_stills(), _stamp(), _tile() (+1 more)

### Community 148 - "_own"
Cohesion: 0.20
Nodes (7): box(), _constraint(), _empty(), make_scene(), _own(), proxy_figure(), rail_camera()

### Community 149 - "Expert notes: previs, layout, storyboarding, camera language"
Cohesion: 0.17
Nodes (7): BouncyBrain, story artist (billed as DreamWorks), Dillon Gu, animation director, Disagreements and deciding conditions, Expert notes: previs, layout, storyboarding, camera language, Paul Coulthard, Spitfire Storyboards, Renato Roldan, storyboard artist (The Third Floor, Star Wars), Sources

### Community 150 - "sock"
Cohesion: 0.17
Nodes (9): sock(), _socks(), Blender 5.2 notes, Blender Geometry Nodes (procedural systems and simulations), Common mistakes, Establish first, Numbers, References (+1 more)

### Community 151 - "Critique rubric: judging a groom like the experts"
Cohesion: 0.17
Nodes (11): A. Attachment and setup (code), B. Guides (render the guides alone with a thick Profile, or Workbench), C. Density and coverage (full-density render, rest pose), Critique rubric: judging a groom like the experts, D. Variation: Thommes' first-render critique plus Schmidbauer's "never straight", Delivery report (what to hand back), E. Subject-specific, F. Shading and light (Cycles or EEVEE render) (+3 more)

### Community 152 - "Sculpting (heads and characters, Blender 5.2)"
Cohesion: 0.17
Nodes (10): surface_area(), voxel_for_faces(), write_shape_key(), Blender 5.2 notes, Common mistakes, Establish first, Numbers, References (+2 more)

### Community 153 - "FishingState"
Cohesion: 0.17
Nodes (10): Task 2.7 — Record the actual render and interaction state, FishingState, APPROACH, BITE, CASTING, CHARGING, HOOKED, NONE (+2 more)

### Community 154 - "curvature_attribute"
Cohesion: 0.23
Nodes (8): curvature_attribute(), mask_from_points(), _mesh_arrays(), _neighbor_mean(), read_vertex_values(), smooth_attribute(), _vertex_normals(), write_vertex_values()

### Community 155 - "gui_frame"
Cohesion: 0.25
Nodes (7): _enter(), _gui(), gui_erase_box(), gui_frame(), gui_reproject(), gui_trim(), _to_region()

### Community 156 - "controls"
Cohesion: 0.18
Nodes (6): controls(), hand_point(), mannequin(), part(), movables(), pose()

### Community 157 - "Critique rubric: judge a sculpt the way the experts do"
Cohesion: 0.18
Nodes (10): Character-level questions (after every stage, answer in one line each), Critique rubric: judge a sculpt the way the experts do, Lessons from the evaluation runs (2026-09-24) [eval], Order of looking (never skip ahead), Reporting, Stage 1: blockout (voxel about H/40), Stage 2: primary forms and landmarks (H/65 to H/100), Stage 3: secondary forms and lines (H/130 to H/235) (+2 more)

### Community 158 - "Expert notes: texturing and shading"
Cohesion: 0.11
Nodes (19): Andrew Price (Blender Guru, founder of Poliigon): "How to Texture in Blender", 2024, Baking, presentation, housekeeping, Cloth, seams, painted height, Disagreements and deciding conditions (whole skill), Expert notes: texturing and shading, Eyes (Snow #5), Grant Abbitt (Gabbitt): texture painting 2021, 4.0, 4.3, 5.1, Hair shading (+11 more)

### Community 159 - "2. Build the debug mode in vertical TDD slices"
Cohesion: 0.20
Nodes (10): 2. Build the debug mode in vertical TDD slices, Task 2.10 — Bundle same-frame screenshot, state and best-effort failure, Task 2.11 — Execute the script to completion through the real render loop, Task 2.1 — Parse flags without initializing the graphics backend, Task 2.2 — Enforce isolated ephemeral practice sessions, Task 2.3 — Parse the bounded JSON script, Task 2.4 — Share command actions and scenario reset, Task 2.5 — Freeze and fixed-step the actual game (+2 more)

### Community 160 - "Scenario 3D Asset Workflows"
Cohesion: 0.20
Nodes (9): A staged chain toward game-ready, Common mistakes, Inspecting results, Overview, Quick reference, Rigging and animation, Scenario 3D Asset Workflows, Texture and lighting controls (+1 more)

### Community 161 - "Hand-off sheet and the render-to-real pass"
Cohesion: 0.17
Nodes (12): Hand-off sheet and the render-to-real pass, Judge the pass, Prompt grammar: motion first, Route 1: the plugin's Render Video lane, Sheet template, Style board, Tested limits (observed at authoring time), Plugin channel: tools and limits (+4 more)

### Community 162 - "count"
Cohesion: 0.24
Nodes (7): count(), _curve_arrays(), get_inputs(), groom_report(), _input_items(), _resolve(), Quality gates

### Community 163 - "clamp_probe"
Cohesion: 0.22
Nodes (8): Critique rubric: judge a hard-surface part like the experts do, Delivery statement, Design critique (no metric, still required), Triage: symptom to cause, P4. Gate after every cut, clamp_culprits(), clamp_probe(), _coords()

### Community 164 - "make_cutter"
Cohesion: 0.22
Nodes (6): P2. Cutter recipes, add_boolean(), make_cutter(), _prism(), slice_boolean(), Workflow

### Community 165 - "coll"
Cohesion: 0.20
Nodes (6): P2. Scene with the format locked first (Charge), coll(), glass_rig(), gp_carrier(), prop(), setup_scene()

### Community 166 - "FishingButtons"
Cohesion: 0.24
Nodes (3): CastFrame, FishingButtons, HeldInputGate

### Community 168 - "ok"
Cohesion: 0.29
Nodes (7): Quality gates, ok(), 3. Integration tests and exact executable examples, Automation protocol: file-based, bounded, explicit, Task 3.1 — Add an executable Python integration check, Task 3.2 — Direct agent usage smoke, Task 3.3 — Normal human playtest instructions

### Community 169 - "Blender blockout for a render-to-real video pass"
Cohesion: 0.22
Nodes (9): 1. Restate the brief as a build plan, 2. Output contract, 3. Channel: the plugin or headless, 4. Build order, 5. Audits: numbers judge, then look, 6. Playblast, hand-off sheet, video pass, Blender blockout for a render-to-real video pass, Common mistakes and downstream misreads (+1 more)

### Community 170 - "key"
Cohesion: 0.22
Nodes (5): Elijah Sheffield (3D motion designer): GP quick start, hybrid motion graphics (2025, GP v3), end_exposure(), key(), px_size(), report()

### Community 171 - "Blender hard surface"
Cohesion: 0.22
Nodes (8): stack_problems(), Blender 5.2 notes, Blender hard surface, Establish first, Numbers, Quality gates, References, Stance (the expert delta)

### Community 172 - "scenario-blender-texturing-shading/SKILL.md"
Cohesion: 0.12
Nodes (12): 1. Values (before anything else), 2. Roughness (the map that sells the surface; framing [added]: Kaspar puts micro detail here, Price varies it everywhere), 3. Masks and detail placement, 5. Light response, 6. Engines and portability, 7. Node tree hygiene, Critique rubric: judging your own materials, Report format (+4 more)

### Community 174 - "breakdown"
Cohesion: 0.22
Nodes (6): Severity and phrasing, _bd_insert(), bone_of(), breakdown(), ease_inbetweens(), _quat_paths()

### Community 176 - "Cast styles: what stands in for a character"
Cohesion: 0.25
Nodes (8): Cast styles: what stands in for a character, Judge the cast, Motion, Prompt clauses, Results (Sky Islands, October 2026), Test before the long pass, The dial, Which style, by model

### Community 177 - "audit_handheld"
Cohesion: 0.29
Nodes (4): audit_handheld(), fcurves(), key_rail(), smooth_keys()

### Community 178 - "Expert notes: how the Geometry Nodes experts think"
Cohesion: 0.22
Nodes (9): 1. The mental model (Thommes), 2. Simulation (Thommes BCON23, BCON26), 3. The 5.2 physics framework (Thommes BCON26), 4. Loops, assets and gizmos (Thommes BCON24 and the 4.3 video), 5. Matrices (Blender Studio "New Matrix Socket" video, narrator likely Thommes [?]), 6. Selections (Erindale), 7. Closures and bundles (Johnny Matthews), Expert notes: how the Geometry Nodes experts think (+1 more)

### Community 179 - "bx_gp recipes"
Cohesion: 0.25
Nodes (8): bx_gp recipes, R1. Part-based cutout character (Tom Viguier's architecture), R2. Frame-by-frame with holds, instances, cycles and a blink, R3. In-betweens with Tom's rule and the animator's spacing, R4. Headless sculpt and eraser substitutes, R5. Live session only: trim, box erase, reproject, R6. 2.5D: Line Art in pixels, strokes on a mesh, relight, depth, R7. Review renders

### Community 180 - "onion"
Cohesion: 0.32
Nodes (5): _load(), onion(), render_frame(), render_strip(), _save()

### Community 181 - "review"
Cohesion: 0.25
Nodes (4): eval_bbox(), review(), _review_mod(), setup_render()

### Community 182 - "cross_section"
Cohesion: 0.20
Nodes (5): cross_section(), _field_contours(), iso_contours(), _mesh_arrays(), ring()

### Community 183 - "Contract the implementation must satisfy"
Cohesion: 0.40
Nodes (5): CLI and safety, Contract the implementation must satisfy, Evidence bundle, identity, overlays, Fixed time and execution, Human controls (only active under `--debug`)

### Community 184 - "Texturing and shading (Blender 5.2)"
Cohesion: 0.15
Nodes (11): gui_redraw(), gui_texture_stroke(), Blender 5.2 notes, Common mistakes, Establish first, Numbers, Quality gates, References (+3 more)

### Community 186 - "Blockout audits"
Cohesion: 0.29
Nodes (6): Blockout audits, By eye, every time, Cost of a call, Does the hero render at all, Looking, The checks

### Community 187 - "_Selected"
Cohesion: 0.29
Nodes (3): bake(), free_bake(), _Selected

### Community 188 - "srgb"
Cohesion: 0.29
Nodes (4): Michael Weigl (TD, Filmakademie Baden-Wuerttemberg): bridging GP and Geometry Nodes for 2.5D (BCON25), relight(), scene_2d(), srgb()

### Community 189 - "closeup"
Cohesion: 0.33
Nodes (4): closeup(), _collapsed_copies(), _remove_copies(), review()

### Community 190 - "Example library"
Cohesion: 0.20
Nodes (9): Probes change state, 2. Salt flat: fast, two vehicles, wide, 3. Salvage bridge: medium pace, three characters, interior sci-fi, 4. Sky islands: fast, five characters, wide stylized, Example library, Render pass results, Route 2: the hosted Scenario MCP, deck_z() (+1 more)

### Community 191 - "Levels: density, fidelity, color"
Cohesion: 0.33
Nodes (6): Color: what each mass reads as, Density: how much scene, Fidelity: how far each proxy is shaped, Levels: density, fidelity, color, The prompt per level, The test behind these numbers

### Community 192 - "paint"
Cohesion: 0.33
Nodes (3): identity_material(), material_name_for(), paint()

### Community 193 - "Blender expert (router and agent protocol)"
Cohesion: 0.25
Nodes (5): 2. The expert loop (every domain), 3. Persona pipelines, 5. Version traps that break most remembered code, Blender expert (router and agent protocol), References

### Community 194 - "light_groups"
Cohesion: 0.33
Nodes (3): _emits(), light_groups(), light_object()

### Community 196 - "_count_path"
Cohesion: 0.33
Nodes (3): _count_path(), _strip_ok(), _unit_edges()

### Community 197 - "ensure_action"
Cohesion: 0.40
Nodes (3): ensure_action(), push_layer(), Blender 5.2 notes

### Community 199 - "FishingCastRenderChecks.java"
Cohesion: 0.14
Nodes (7): Activity, APPROACHING, BITING, HOOKED, SWIMMING, FishView, FishingCastRenderChecks

## Knowledge Gaps
- **59 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+54 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1718 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **33 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `GameSessionTests`, `FifthTideGame`, `.windBehavior`, `com.badlogic.gdx.math.Vector3`, `GameHud`, `.stepCountHasExactTickCount`, `DebugTelemetry`, `Fish`, `Action`, `.render`, `FishingState`, `FifthTideGame.java`, `.parse`, `.phase`, `.scenarioResetDoesNotRetainSessionState`, `FishingButtons`, `GameSession`, `Species`, `WorldRenderer`, `Phase`, `.renderFrame`?**
  _High betweenness centrality (0.106) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `GameSessionTests` (e.g. with `1. Current source map — verify before relying on it` and `Read first`) actually correct?**
  _`GameSessionTests` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _59 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `verify_assets.py` be split into smaller, more focused modules?**
  _Cohesion score 0.08282828282828283 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `GameSessionTests`, `FifthTideGame`, `.windBehavior`, `.phase`, `.scenarioResetDoesNotRetainSessionState`, `Boat`, `.stepCountHasExactTickCount`, `Phase`, `Fish`, `.waveBehavior`, `FifthTideGame`, `UpgradeId`, `FifthTideGame.java`?**
  _High betweenness centrality (0.063) - this node is a cross-community bridge._
- **Should `GameSessionTests` be split into smaller, more focused modules?**
  _Cohesion score 0.07259528130671507 - nodes in this community are weakly interconnected._
- **Why does `FishingLine` connect `Fish` to `FishingState`, `GameSession`, `WorldRenderer.java`?**
  _High betweenness centrality (0.053) - this node is a cross-community bridge._