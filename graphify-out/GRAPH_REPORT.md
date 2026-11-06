# Graph Report - fishing-game  (2026-11-06)

## Corpus Check
- 206 files · ~117,045 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 91 file(s) not represented in the graph (top: .g3dj 26, .blend 10, .frag 10)

## Summary
- 2921 nodes · 8554 edges · 110 communities (55 shown, 55 thin omitted)
- Extraction: 82% EXTRACTED · 18% INFERRED · 0% AMBIGUOUS · INFERRED: 1558 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `aef83d33`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- DebugEvidence
- ffx_a.h
- GameSession
- com.badlogic.gdx.math.Vector3
- AH4
- .draw
- .validateNode
- FifthTideGame
- pipeline.py
- math
- FifthTideGame
- .parse
- FluidGeometry
- AF1
- json
- GameSessionTests
- WorldRenderer
- Hazard
- VulkanOcean
- DebugWorldOverlay.java
- SpectralTransform
- AW2
- ModelValidationTests
- render/WorldRenderer.java
- WaterWake
- AH2
- A_STATIC
- HullRipples
- steps
- AF3
- AF2
- build_studies.py
- Key
- StatusEffect
- ffx_fsr1.h
- .buyUpgrade
- .startDay
- MenuPresentationGpuChecks
- gdx
- HazardContext
- Boat
- boat/README.md
- AF4
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- .globalInput
- WorldTarget
- .render
- originals/README.md
- make_tuna.py
- main
- json
- WaveHazard
- Dog
- com.badlogic.gdx.graphics.g3d.Model
- HazardContext
- WindowsMonitorNames.java
- WorldTarget
- math
- GameSettings
- .debugSnapshot
- .windBehavior
- Working bangka material sources and reproduction
- Phase
- build_round_scad.py
- build_trevally.py
- .render
- .stationReach
- RealisticAssetRenderChecks
- RealisticAssets
- DebugModeIntegration
- Action
- .create
- Fish
- AoWorldChecks
- AudioDirector
- AB1
- .dispose
- build_mackerel.py
- DesktopLauncher.java
- MouseLookFilter
- OceanSpectrum
- main
- WaterHazard
- FishingButtons
- WaterDetailChecks
- BundleSafetyTests
- Species
- HeldInputGate
- WeatherPreview
- Ocean
- LeakHazard
- flying-fish/PROVENANCE.md
- mackerel/PROVENANCE.md
- round-scad/PROVENANCE.md
- sardine/provenance.md
- realistic-README.md
- trevally/provenance.md
- tuna/PROVENANCE.md
- FishingState
- WorldRenderer.java
- FishingRod
- Action
- SOURCES.md

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 119 edges
2. `WorldRenderer` - 112 edges
3. `FifthTideGame` - 105 edges
4. `GameSessionTests` - 83 edges
5. `GameSettings` - 57 edges
6. `GameHud` - 53 edges
7. `SceneState` - 46 edges
8. `Key` - 42 edges
9. `WaterFlows` - 33 edges
10. `Boat` - 32 edges

## Surprising Connections (you probably didn't know these)
- `First-person tools` --references--> `RealisticAssetRenderChecks`  [INFERRED]
  assets/source/viewmodels/README.md → src/test/java/com/fifthtide/render/RealisticAssetRenderChecks.java
- `Fifth Tide fish asset contract v1` --references--> `paths()`  [INFERRED]
  assets/source/fish/ASSET_CONTRACT.md → tools/asset_pipeline/check_fish_handoffs.py
- `Activity-based water LOD` --references--> `RealisticAssets`  [INFERRED]
  assets/source/fish/ASSET_CONTRACT.md → src/main/java/com/fifthtide/render/RealisticAssets.java
- `Activity-based water LOD` --references--> `RealisticAssetChecks`  [INFERRED]
  assets/source/fish/ASSET_CONTRACT.md → src/test/java/com/fifthtide/render/RealisticAssetChecks.java
- `First-person tools` --references--> `ViewmodelRenderChecks`  [INFERRED]
  assets/source/viewmodels/README.md → src/test/java/com/fifthtide/render/ViewmodelRenderChecks.java

## Import Cycles
- None detected.

## Communities (110 total, 55 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 2 - "ffx_a.h"
Cohesion: 0.03
Nodes (147): AAbsSL1(), AAbsSL2(), AAbsSL3(), AAbsSL4(), AAbsSU3(), AAbsSU4(), AAbsSW1(), AAbsSW3() (+139 more)

### Community 4 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.07
Nodes (13): BucketWater, LeakVisual, WaterFlowMath, Parcel, Surface, WaterFlows, Index, Placed (+5 more)

### Community 5 - "AH4"
Cohesion: 0.07
Nodes (36): AClampH1(), ACpySgnH1(), AFractH1(), AFrom709H1(), AFromGammaH1(), AFromGammaH2(), AFromThreeH1(), AFromTwoH1() (+28 more)

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "math"
Cohesion: 0.15
Nodes (11): texture(), detail(), ball(), fin_prism(), material(), mesh_object(), png(), tube() (+3 more)

### Community 12 - ".parse"
Cohesion: 0.22
Nodes (8): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript

### Community 13 - "FluidGeometry"
Cohesion: 0.11
Nodes (3): OceanMaterial, ScreenSpaceFluid, FluidGpuChecks

### Community 14 - "AF1"
Cohesion: 0.03
Nodes (102): AAbsSU1(), ABfe(), ABfi(), ABfiM(), ABsc0FromU1(), ABsc0FromZbU1(), ABsc0ToU1(), ABsc0ToZbU1() (+94 more)

### Community 15 - "json"
Cohesion: 0.09
Nodes (16): check(), paths(), export(), category(), generate(), reduce_copy(), triangles(), runtime() (+8 more)

### Community 16 - "GameSessionTests"
Cohesion: 0.12
Nodes (4): Selection, SettlementPlanner, CheckedRunnable, GameSessionTests

### Community 17 - "WorldRenderer"
Cohesion: 0.05
Nodes (14): BucketCycle, SceneState, SharkVisual, Viewmodel, Diagnostics, RodFlex, WaterSample, WorldRenderer (+6 more)

### Community 18 - "Hazard"
Cohesion: 0.12
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 19 - "VulkanOcean"
Cohesion: 0.09
Nodes (3): OceanSpectrum, SpectralOcean, OceanGpuChecks

### Community 22 - "AW2"
Cohesion: 0.12
Nodes (19): AAbsSW2(), ABsc01ToW2(), ABuc01ToW2(), AFisFromW2(), AFisToW2(), AMaxSW2(), AMinSW2(), APermGCEA() (+11 more)

### Community 24 - "render/WorldRenderer.java"
Cohesion: 0.08
Nodes (4): First-person tools, ToolIcons, BoatMaterialsGpuChecks, ViewmodelRenderChecks

### Community 26 - "AH2"
Cohesion: 0.04
Nodes (82): AAbsSU2(), ABsc0FromU2(), ABsc0FromZbU2(), ABsc0ToU2(), ABsc0ToZbU2(), ABsc1FromU2(), ABsc1FromZbU2(), ABsc1ToU2() (+74 more)

### Community 27 - "A_STATIC"
Cohesion: 0.07
Nodes (76): AAbsD1(), AClampD1(), ACosD1(), AD1_x(), AD2_x(), AD3_x(), AD4_x(), ADotD2() (+68 more)

### Community 28 - "HullRipples"
Cohesion: 0.13
Nodes (4): FloodSurface, HullRipples, HullWaterMotion, BoatAssetChecks

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "AF3"
Cohesion: 0.05
Nodes (58): AAbsF1(), AClampF1(), AClampF3(), ACpySgnF3(), ADotF3(), AF3_x(), AFractF3(), AFrom709F3() (+50 more)

### Community 31 - "AF2"
Cohesion: 0.05
Nodes (57): AClampF2(), ACpySgnF2(), ADotF2(), AF2_AH2_AU1_x(), AF2_x(), AFractF2(), AFrom709F2(), AFromGammaF2() (+49 more)

### Community 32 - "build_studies.py"
Cohesion: 0.08
Nodes (21): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+13 more)

### Community 33 - "Key"
Cohesion: 0.06
Nodes (28): Key, AMBIENCE, AMBIENT_OCCLUSION, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID (+20 more)

### Community 34 - "StatusEffect"
Cohesion: 0.13
Nodes (3): BoatRoof, HeatStatus, StatusEffect

### Community 35 - "ffx_fsr1.h"
Cohesion: 0.08
Nodes (43): AFrom709H2(), AGtZeroF3(), AGtZeroH2(), AHromSrgbF2(), AMax3H1(), AMax3H2(), AMin3H1(), APrxMedRcpF3() (+35 more)

### Community 36 - ".buyUpgrade"
Cohesion: 0.11
Nodes (8): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer, Wallet

### Community 37 - ".startDay"
Cohesion: 0.16
Nodes (4): FamilyDay, FamilyState, Dawn, Settlement

### Community 39 - "gdx"
Cohesion: 0.06
Nodes (6): DebugOptions, TextureSettings, WaterBreakers, WaterCaustics, WaterCoast, OceanHullMaskGpuChecks

### Community 41 - "Boat"
Cohesion: 0.08
Nodes (4): BilgePump, Boat, CatchCrate, Hull

### Community 43 - "AF4"
Cohesion: 0.06
Nodes (47): AClampF4(), ACpySgnF4(), ADotF4(), AF4_x(), AFractF4(), AGtZeroF4(), ALerpF4(), AMax3F4() (+39 more)

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.08
Nodes (39): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+31 more)

### Community 50 - ".globalInput"
Cohesion: 0.12
Nodes (3): SettingsMenu.Host, SettingsEdit, SettingsStore

### Community 52 - "WorldTarget"
Cohesion: 0.07
Nodes (5): AmbientOcclusion, FullscreenState, AoGpuChecks, Image, FsrGpuChecks

### Community 55 - "make_tuna.py"
Cohesion: 0.17
Nodes (9): clamp(), fin_color(), make_image(), material(), mesh_object(), mix(), skin_color(), smooth() (+1 more)

### Community 56 - "main"
Cohesion: 0.09
Nodes (6): FullRigBoatTests, compile_java(), main(), manifest_line(), main(), BuildWorkflowTests

### Community 57 - "json"
Cohesion: 0.14
Nodes (7): coordinates(), download(), main(), collect_files(), main(), sha256(), RepositoryHygieneTests

### Community 60 - "com.badlogic.gdx.graphics.g3d.Model"
Cohesion: 0.09
Nodes (12): Activity-based water LOD, Fifth Tide fish asset contract v1, Locally authored fishing assets, Activity, APPROACHING, BITING, HOOKED, SWIMMING (+4 more)

### Community 64 - "math"
Cohesion: 0.08
Nodes (19): body(), eye_disc(), mesh_object(), pectoral(), thick_polygon(), tube(), clamp(), fin() (+11 more)

### Community 65 - "GameSettings"
Cohesion: 0.09
Nodes (6): DesktopLauncher, Display, GameSettings, SettingsRuntime, FsrSettingsChecks, SettingsChecks

### Community 67 - ".windBehavior"
Cohesion: 0.09
Nodes (7): Fisherman, Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 70 - "build_round_scad.py"
Cohesion: 0.25
Nodes (10): body(), center_x(), eyes_and_mouth(), fins(), head_and_line(), mesh_object(), prism(), radii() (+2 more)

### Community 71 - "build_trevally.py"
Cohesion: 0.20
Nodes (9): clamp(), constant(), eye_color(), fin_color(), image(), material(), mesh_object(), skin_color() (+1 more)

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 78 - ".create"
Cohesion: 0.07
Nodes (5): AudioDirector, InputAdapter, WaterLodChecks, WaterSettingsGpuChecks, ZeroBackbufferGpuChecks

### Community 79 - "Fish"
Cohesion: 0.24
Nodes (4): DebugScenario, CALM, FISHING, ROUGH

### Community 82 - "AB1"
Cohesion: 0.25
Nodes (4): AB1_x(), AB2_x(), AB3_x(), AB4_x()

### Community 84 - "build_mackerel.py"
Cohesion: 0.11
Nodes (5): bead(), fin(), mesh_object(), solid_uv(), tube()

### Community 85 - "DesktopLauncher.java"
Cohesion: 0.44
Nodes (5): DebugController, Overlay, FISHING, SPATIAL, WATER

### Community 93 - "Species"
Cohesion: 0.06
Nodes (25): Species, ANCHOVY, FLYING_FISH, LARGE, MACKEREL, MEDIUM, ROUND_SCAD, SARDINE (+17 more)

### Community 97 - "Ocean"
Cohesion: 0.25
Nodes (6): FsrPreset, BALANCED, OFF, PERFORMANCE, QUALITY, ULTRA_QUALITY

### Community 109 - "WorldRenderer.java"
Cohesion: 0.04
Nodes (8): BoatDeck, Fish, FishView, WaterLod, HIGH, LOW, NORMAL, FishingCastRenderChecks

### Community 112 - "Action"
Cohesion: 0.22
Nodes (9): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+1 more)

## Knowledge Gaps
- **117 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+112 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 491 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **55 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `DebugEvidence`, `GameSession`, `com.badlogic.gdx.math.Vector3`, `.draw`, `FifthTideGame`, `.parse`, `GameSessionTests`, `WorldRenderer`, `Hazard`, `MenuPresentationGpuChecks`, `gdx`, `.globalInput`, `.playDay`, `.render`, `GameSettings`, `.debugSnapshot`, `.windBehavior`, `Phase`, `.render`, `.stationReach`, `RealisticAssets`, `.create`, `DesktopLauncher.java`, `MouseLookFilter`, `FishingButtons`, `Species`, `HeldInputGate`, `WorldRenderer.java`, `Action`?**
  _High betweenness centrality (0.182) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _117 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ffx_a.h` be split into smaller, more focused modules?**
  _Cohesion score 0.025634901679802563 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `.windBehavior`, `.buyUpgrade`, `.startDay`, `Phase`, `gdx`, `HazardContext`, `Boat`, `RealisticAssets`, `FifthTideGame`, `WorldRenderer.java`, `Fish`, `AoWorldChecks`, `GameSessionTests`, `Hazard`, `.playDay`, `DesktopLauncher.java`, `Species`?**
  _High betweenness centrality (0.104) - this node is a cross-community bridge._
- **Should `GameSession` be split into smaller, more focused modules?**
  _Cohesion score 0.08244897959183674 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `com.badlogic.gdx.math.Vector3`, `FifthTideGame`, `FifthTideGame`, `FluidGeometry`, `VulkanOcean`, `DebugWorldOverlay.java`, `render/WorldRenderer.java`, `WaterWake`, `HullRipples`, `gdx`, `com.badlogic.gdx.graphics.g3d.Model`, `WorldTarget`, `GameSettings`, `RealisticAssetRenderChecks`, `.create`, `.dispose`, `WaterDetailChecks`, `Species`, `WeatherPreview`, `WorldRenderer.java`?**
  _High betweenness centrality (0.073) - this node is a cross-community bridge._
- **Should `com.badlogic.gdx.math.Vector3` be split into smaller, more focused modules?**
  _Cohesion score 0.07416267942583732 - nodes in this community are weakly interconnected._