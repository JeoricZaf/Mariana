# Graph Report - settings-worktree  (2026-11-08)

## Corpus Check
- 219 files · ~129,935 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 93 file(s) not represented in the graph (top: .g3dj 28, .blend 12, .frag 10)

## Summary
- 3184 nodes · 9066 edges · 108 communities (67 shown, 41 thin omitted)
- Extraction: 82% EXTRACTED · 18% INFERRED · 0% AMBIGUOUS · INFERRED: 1606 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `22194098`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- .renderFrame
- GameHud
- .updateStep
- WaterFlows
- sogod-bay/manifest.json
- .draw
- G3djProbe.java
- .renderFrame
- pipeline.py
- build_boat.py
- .globalInput
- .parse
- ScreenSpaceFluid
- Tool
- .load
- BlenderEndToEndTests
- WorldRenderer
- .waveBehavior
- SpectralOcean
- DebugWorldOverlay
- SpectralTransform
- MouseLookFilter
- ModelValidationTests
- com.badlogic.gdx.graphics.g3d.ModelInstance
- FifthTideGame
- .leakBehavior
- .dispose
- com.badlogic.gdx.math.Vector3
- steps
- .isPlaying
- WaveHazard
- build_studies.py
- Key
- make_village.py
- .resolved
- WaterLod
- .phase
- WaterSettingsGpuChecks.java
- test_pipeline.py
- files
- Boat
- boat/README.md
- .update
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- Malitbog and Sogod Bay reference sheet
- ToolIcons.java
- .renderFrame
- generate_presentation_assets.py
- TyphoonHazard
- originals/README.md
- ToolIcons.java
- build.py
- SettingsRuntime
- Fish
- Dog
- com.badlogic.gdx.graphics.g3d.Model
- malitbog/manifest.json
- WindowsMonitorNames.java
- statistics
- RepositoryHygieneTests
- GameSettings
- .debugSnapshot
- Fisherman
- Working bangka material sources and reproduction
- Phase
- build_round_scad.py
- DebugEvidence
- malitbog/make_textures.py
- AudioDirector
- coordinates
- WaterLod
- DebugModeIntegration
- Action
- .create
- HomecomingView
- .debugSnapshot
- WeatherRenderingChecks
- SettingsRuntime
- AoWorldChecks
- com.badlogic.gdx.math.Matrix4
- HomecomingDirector
- .dispose
- .verify
- HullWaterRenderChecks
- WaterHazard
- .sample
- .validateNode
- pipeline_sha256
- Species
- selection
- WeatherPreview
- source_bounds_m
- FsrPreset
- .parse
- build_boat.py
- mackerel/PROVENANCE.md
- round-scad/PROVENANCE.md
- sardine/provenance.md
- trevally/provenance.md
- tuna/PROVENANCE.md
- WorldRenderer.java
- Action
- SOURCES.md

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 122 edges
2. `FifthTideGame` - 119 edges
3. `WorldRenderer` - 113 edges
4. `GameSessionTests` - 86 edges
5. `GameSettings` - 57 edges
6. `GameHud` - 53 edges
7. `SceneState` - 47 edges
8. `Key` - 42 edges
9. `WaterFlows` - 33 edges
10. `Boat` - 32 edges

## Surprising Connections (you probably didn't know these)
- `Fifth Tide fish asset contract v1` --references--> `paths()`  [INFERRED]
  assets/source/fish/ASSET_CONTRACT.md → tools/asset_pipeline/check_fish_handoffs.py
- `Activity-based water LOD` --references--> `RealisticAssets`  [INFERRED]
  assets/source/fish/ASSET_CONTRACT.md → src/main/java/com/fifthtide/render/RealisticAssets.java
- `Activity-based water LOD` --references--> `RealisticAssetChecks`  [INFERRED]
  assets/source/fish/ASSET_CONTRACT.md → src/test/java/com/fifthtide/render/RealisticAssetChecks.java
- `First-person tools` --references--> `RealisticAssetRenderChecks`  [INFERRED]
  assets/source/viewmodels/README.md → src/test/java/com/fifthtide/render/RealisticAssetRenderChecks.java
- `First-person tools` --references--> `ViewmodelRenderChecks`  [INFERRED]
  assets/source/viewmodels/README.md → src/test/java/com/fifthtide/render/ViewmodelRenderChecks.java

## Import Cycles
- None detected.

## Communities (108 total, 41 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 2 - "GameHud"
Cohesion: 0.02
Nodes (176): AAbsSL2(), AAbsSL3(), AAbsSL4(), AAbsSU3(), AAbsSU4(), AAbsSW1(), AAbsSW3(), AAbsSW4() (+168 more)

### Community 4 - "WaterFlows"
Cohesion: 0.07
Nodes (11): BucketWater, FloodSurface, HullRipples, HullWaterMotion, LeakVisual, WaterFlowMath, Parcel, Surface (+3 more)

### Community 5 - "sogod-bay/manifest.json"
Cohesion: 0.04
Nodes (47): asset_id, blender, build_hash, version, max, min, size, coordinates (+39 more)

### Community 6 - ".draw"
Cohesion: 0.08
Nodes (5): SettingsMenu.Host, SettingsEdit, SettingsStore, Host, SettingsMenu

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "build_boat.py"
Cohesion: 0.11
Nodes (12): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+4 more)

### Community 12 - ".parse"
Cohesion: 0.15
Nodes (10): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, SUNSET, Command (+2 more)

### Community 13 - "ScreenSpaceFluid"
Cohesion: 0.11
Nodes (3): OceanMaterial, ScreenSpaceFluid, FluidGpuChecks

### Community 14 - "Tool"
Cohesion: 0.04
Nodes (92): AAbsSU1(), ABfe(), ABfi(), ABfiM(), ABsc0FromU1(), ABsc0FromZbU1(), ABsc0ToU1(), ABsc0ToZbU1() (+84 more)

### Community 15 - ".load"
Cohesion: 0.06
Nodes (23): check(), paths(), export(), category(), generate(), reduce_copy(), triangles(), runtime() (+15 more)

### Community 16 - "BlenderEndToEndTests"
Cohesion: 0.07
Nodes (5): Position, DayConfig, Wallet, CheckedRunnable, GameSessionTests

### Community 17 - "WorldRenderer"
Cohesion: 0.06
Nodes (11): BucketCycle, SceneState, SharkVisual, Diagnostics, WaterSample, WorldRenderer, BoatRenderCheck, DebugRenderChecks (+3 more)

### Community 18 - ".waveBehavior"
Cohesion: 0.04
Nodes (17): CrateHazard, Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON (+9 more)

### Community 19 - "SpectralOcean"
Cohesion: 0.05
Nodes (9): Footprint, LightPosition, Point, VillageLayout, OceanSpectrum, SpectralOcean, WaterCaustics, WaterCoast (+1 more)

### Community 22 - "MouseLookFilter"
Cohesion: 0.15
Nodes (15): AAbsSW2(), ABsc01ToW2(), ABuc01ToW2(), AFisFromW2(), AFisToW2(), AMaxSW2(), AMinSW2(), APermGCEA() (+7 more)

### Community 24 - "com.badlogic.gdx.graphics.g3d.ModelInstance"
Cohesion: 0.10
Nodes (5): First-person tools, Viewmodel, BoatMaterialsGpuChecks, RealisticAssetRenderChecks, ViewmodelRenderChecks

### Community 26 - ".leakBehavior"
Cohesion: 0.04
Nodes (86): AAbsSU2(), ABsc0FromU2(), ABsc0FromZbU2(), ABsc0ToU2(), ABsc0ToZbU2(), ABsc1FromU2(), ABsc1FromZbU2(), ABsc1ToU2() (+78 more)

### Community 27 - ".dispose"
Cohesion: 0.04
Nodes (120): AAbsD1(), AAbsF1(), AAbsSL1(), AClampD1(), AClampF1(), ACosD1(), ACosF1(), AD1_x() (+112 more)

### Community 28 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.12
Nodes (8): Index, Placed, Refittable, Triangle, TriangleOps, WeatherSurfaces, RodFlex, WeatherChecks

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - ".isPlaying"
Cohesion: 0.06
Nodes (53): AClampF3(), ACpySgnF3(), ADotF3(), AF3_x(), AFractF3(), AFrom709F3(), AFromGammaF3(), AFromPqF1() (+45 more)

### Community 31 - "WaveHazard"
Cohesion: 0.06
Nodes (43): AClampF2(), ACpySgnF2(), AF2_AH2_AU1_x(), AF2_x(), AFractF2(), AFrom709F2(), AFromGammaF2(), AFromSrgbF2() (+35 more)

### Community 32 - "build_studies.py"
Cohesion: 0.14
Nodes (13): apply(), bamboo_piece(), box(), curve(), cylinder(), light(), material(), mathnode() (+5 more)

### Community 33 - "Key"
Cohesion: 0.06
Nodes (28): Key, AMBIENCE, AMBIENT_OCCLUSION, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID (+20 more)

### Community 34 - "make_village.py"
Cohesion: 0.12
Nodes (22): banana(), basket(), boathouse(), coil(), diffuse_material(), drawn_bangka(), fence_and_utilities(), gabled_roof() (+14 more)

### Community 35 - ".resolved"
Cohesion: 0.09
Nodes (41): AGtZeroH2(), AGtZeroH3(), AMax3H1(), AMax3H2(), AMin3H1(), APrxMedRcpF3(), APrxMedRcpH1(), APrxMedRcpH2() (+33 more)

### Community 36 - "WaterLod"
Cohesion: 0.15
Nodes (7): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer

### Community 37 - ".phase"
Cohesion: 0.16
Nodes (3): FamilyDay, FamilyState, Dawn

### Community 39 - "test_pipeline.py"
Cohesion: 0.07
Nodes (3): DebugOptions, TextureSettings, WaterBreakers

### Community 40 - "files"
Cohesion: 0.07
Nodes (28): files, runtime/textures/0038a43b67cc56ed6b03ff5aeebdd87aab899c5564b2d214af77c0e152431f2e.png, runtime/textures/015d99cb15ed7dfed3ac67e8250ff990968ef6f14a5bce28bbf12e983841fd25.png, runtime/textures/0a9f24b03cc8f7fa3ac0b76f205b329d2b95cda152607c98ad8fce91518fcf62.png, runtime/textures/2d5880db99bf5295f6bad097b9744c330bd8ec2f86b7ea2c50fd13b564d1ae19.png, runtime/textures/6320df95d07958d84436651d36472b3299846f1e8306de9a991e19055c46107b.png, runtime/textures/77a33370a899149999af524b4787f6986d5e8e24de6f56d8471c37bf8a47ef6e.png, runtime/textures/8a3d862f01f153669ca84c2582822d9a349ebdf6e9fa878783f5e48469aca2ad.png (+20 more)

### Community 41 - "Boat"
Cohesion: 0.07
Nodes (5): BilgePump, Boat, BoatRoof, CatchCrate, Hull

### Community 43 - ".update"
Cohesion: 0.07
Nodes (41): AClampF4(), ACpySgnF4(), ADotF4(), AF4_x(), AFractF4(), AGtZeroF4(), ALerpF4(), AMax3F4() (+33 more)

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.08
Nodes (39): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+31 more)

### Community 49 - "Malitbog and Sogod Bay reference sheet"
Cohesion: 0.11
Nodes (13): Malitbog village asset inventory, Rebuild and validate, Malitbog village asset provenance, Bay sketch and scale, Geography, Malitbog and Sogod Bay reference sheet, Production plan, Village and boathouse (+5 more)

### Community 51 - ".renderFrame"
Cohesion: 0.12
Nodes (3): CastFrame, FishingButtons, HeldInputGate

### Community 52 - "generate_presentation_assets.py"
Cohesion: 0.07
Nodes (7): AmbientOcclusion, FullscreenState, WorldTarget, AMD FidelityFX Super Resolution 1, AoGpuChecks, Image, FsrGpuChecks

### Community 55 - "ToolIcons.java"
Cohesion: 0.18
Nodes (9): clamp(), fin_color(), make_image(), material(), mesh_object(), mix(), skin_color(), smooth() (+1 more)

### Community 56 - "build.py"
Cohesion: 0.08
Nodes (7): FullRigBoatTests, BundleSafetyTests, compile_java(), main(), manifest_line(), main(), BuildWorkflowTests

### Community 58 - "Fish"
Cohesion: 0.16
Nodes (5): Fish, FishGroup, Settlement, Selection, SettlementPlanner

### Community 60 - "com.badlogic.gdx.graphics.g3d.Model"
Cohesion: 0.08
Nodes (12): Activity-based water LOD, Fifth Tide fish asset contract v1, Locally authored fishing assets, Activity, APPROACHING, BITING, HOOKED, SWIMMING (+4 more)

### Community 61 - "malitbog/manifest.json"
Cohesion: 0.14
Nodes (13): asset_id, blender, build_hash, version, license_note, license_status, limitations, materials (+5 more)

### Community 63 - "statistics"
Cohesion: 0.18
Nodes (11): max, min, size, statistics, bounds_m, materials, meshes, nodes (+3 more)

### Community 64 - "RepositoryHygieneTests"
Cohesion: 0.08
Nodes (27): body(), eye_disc(), mesh_object(), pectoral(), thick_polygon(), tube(), body_color(), body_normal() (+19 more)

### Community 65 - "GameSettings"
Cohesion: 0.15
Nodes (4): Display, GameSettings, FsrSettingsChecks, SettingsChecks

### Community 67 - "Fisherman"
Cohesion: 0.06
Nodes (9): Fisherman, HeatStatus, StatusEffect, Tool, BUCKET, HAMMER, ROD, SPEAR (+1 more)

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 70 - "build_round_scad.py"
Cohesion: 0.10
Nodes (21): clamp(), detail(), fin(), save_set(), skin(), body(), center_x(), eyes_and_mouth() (+13 more)

### Community 71 - "DebugEvidence"
Cohesion: 0.20
Nodes (9): clamp(), constant(), eye_color(), fin_color(), image(), material(), mesh_object(), skin_color() (+1 more)

### Community 72 - "malitbog/make_textures.py"
Cohesion: 0.31
Nodes (4): draw_tiles(), noise_field(), rgb(), write_png()

### Community 74 - "coordinates"
Cohesion: 0.29
Nodes (7): coordinates, mapping, metres_per_blender_unit, runtime, source, transforms, uv

### Community 75 - "WaterLod"
Cohesion: 0.29
Nodes (4): WaterLod, HIGH, LOW, NORMAL

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 78 - ".create"
Cohesion: 0.11
Nodes (3): InputAdapter, WaterSettingsGpuChecks, ZeroBackbufferGpuChecks

### Community 79 - "HomecomingView"
Cohesion: 0.29
Nodes (7): HomecomingView, CINEMATIC, DEBRIEF, DEPARTURE, NONE, SHOP, VILLAGE

### Community 80 - ".debugSnapshot"
Cohesion: 0.08
Nodes (13): DebugClock, DebugController, Overlay, FISHING, SPATIAL, WATER, DebugScenario, CALM (+5 more)

### Community 82 - "SettingsRuntime"
Cohesion: 0.25
Nodes (4): AB1_x(), AB2_x(), AB3_x(), AB4_x()

### Community 83 - "AoWorldChecks"
Cohesion: 0.15
Nodes (3): DesktopLauncher, AoWorldChecks, TextureQualityGpuChecks

### Community 84 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.13
Nodes (5): bead(), fin(), mesh_object(), solid_uv(), tube()

### Community 92 - "pipeline_sha256"
Cohesion: 0.50
Nodes (4): pipeline_sha256, blender_export.py, G3djProbe.java, pipeline.py

### Community 93 - "Species"
Cohesion: 0.06
Nodes (25): Species, ANCHOVY, FLYING_FISH, LARGE, MACKEREL, MEDIUM, ROUND_SCAD, SARDINE (+17 more)

### Community 94 - "selection"
Cohesion: 0.50
Nodes (4): selection, collections, frame, mesh_objects

### Community 96 - "source_bounds_m"
Cohesion: 0.50
Nodes (4): source_bounds_m, max, min, size

### Community 97 - "FsrPreset"
Cohesion: 0.25
Nodes (6): FsrPreset, BALANCED, OFF, PERFORMANCE, QUALITY, ULTRA_QUALITY

### Community 109 - "WorldRenderer.java"
Cohesion: 0.04
Nodes (3): BoatDeck, FishView, FishingCastRenderChecks

### Community 112 - "Action"
Cohesion: 0.22
Nodes (9): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+1 more)

## Knowledge Gaps
- **124 isolated node(s):** `NONE`, `CINEMATIC`, `DEBRIEF`, `VILLAGE`, `SHOP` (+119 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 622 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **41 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `.globalInput` to `.renderFrame`, `.updateStep`, `.draw`, `.renderFrame`, `.parse`, `WorldRenderer`, `SpectralOcean`, `com.badlogic.gdx.math.Vector3`, `.phase`, `WaterSettingsGpuChecks.java`, `test_pipeline.py`, `.renderFrame`, `TyphoonHazard`, `SettingsRuntime`, `Fish`, `GameSettings`, `.debugSnapshot`, `Fisherman`, `Phase`, `AudioDirector`, `WaterLod`, `.create`, `HomecomingView`, `.debugSnapshot`, `HomecomingDirector`, `.dispose`, `Species`, `WorldRenderer.java`, `Action`?**
  _High betweenness centrality (0.167) - this node is a cross-community bridge._
- **What connects `NONE`, `CINEMATIC`, `DEBRIEF` to the rest of the system?**
  _124 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `GameHud` be split into smaller, more focused modules?**
  _Cohesion score 0.02230060302651041 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `.updateStep` to `Fisherman`, `WaterLod`, `.phase`, `Phase`, `Boat`, `.globalInput`, `WorldRenderer.java`, `.debugSnapshot`, `BlenderEndToEndTests`, `.waveBehavior`, `.renderFrame`, `Fish`, `Species`?**
  _High betweenness centrality (0.088) - this node is a cross-community bridge._
- **Should `.updateStep` be split into smaller, more focused modules?**
  _Cohesion score 0.09890710382513661 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `WaterFlows`, `.draw`, `.globalInput`, `ScreenSpaceFluid`, `SpectralOcean`, `DebugWorldOverlay`, `com.badlogic.gdx.graphics.g3d.ModelInstance`, `FifthTideGame`, `com.badlogic.gdx.math.Vector3`, `test_pipeline.py`, `ToolIcons.java`, `generate_presentation_assets.py`, `com.badlogic.gdx.graphics.g3d.Model`, `GameSettings`, `WaterLod`, `WeatherRenderingChecks`, `AoWorldChecks`, `.dispose`, `.validateNode`, `Species`, `WeatherPreview`, `WorldRenderer.java`?**
  _High betweenness centrality (0.086) - this node is a cross-community bridge._
- **Should `WaterFlows` be split into smaller, more focused modules?**
  _Cohesion score 0.07023705004389816 - nodes in this community are weakly interconnected._