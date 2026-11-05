# Graph Report - fishing-game  (2026-11-05)

## Corpus Check
- 173 files · ~109,797 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 77 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 10)

## Summary
- 2796 nodes · 8200 edges · 112 communities (58 shown, 54 thin omitted)
- Extraction: 81% EXTRACTED · 19% INFERRED · 0% AMBIGUOUS · INFERRED: 1541 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `4bc8c7a3`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- .renderFrame
- ffx_a.h
- gdx
- .prepare
- WaterWake
- com.badlogic.gdx.math.Vector3
- G3djProbe.java
- GameHud
- pipeline.py
- GameSettings
- GameSession
- .parse
- FluidGeometry
- AF1
- Fifth Tide Boat and Fishing Integration — Implementer Handoff
- GameSessionTests
- WorldRenderer
- .buyUpgrade
- VulkanOcean
- com.badlogic.gdx.math.Matrix4
- SpectralTransform
- Fisherman
- ModelValidationTests
- .updateGameplay
- AH2
- A_STATIC
- DebugEvidence
- steps
- AF3
- AF2
- build_studies.py
- Key
- Tool
- ffx_fsr1.h
- WaterLod
- .startDay
- DesktopLauncher.java
- com.badlogic.gdx.graphics.glutils.ShaderProgram
- BoatDeck
- Boat
- boat/README.md
- AF4
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- AL1
- WorldTarget
- AW2
- originals/README.md
- Species
- main
- json
- WaveHazard
- Dog
- BoatAsset
- Hazard
- WindowsMonitorNames.java
- HazardContext
- RepositoryHygieneTests
- .with
- VulkanFsr
- New Boat Integration: Regression Scope and Investigation Plan
- Working bangka material sources and reproduction
- Phase
- build_viewmodels.py
- 2. Build the debug mode in vertical TDD slices
- Fifth Tide Developer Mode Implementation Plan
- .draw
- BlenderEndToEndTests
- com.badlogic.gdx.graphics.g3d.ModelInstance
- DebugModeIntegration
- Action
- .create
- VulkanGameHost
- DebugController
- FishingState
- AB1
- .dispose
- SettingsRuntime
- GameSession
- MouseLookFilter
- LeakHazard
- SharkHazard
- WaterHazard
- HullWaterRenderChecks
- HeatwaveHazard
- TyphoonHazard
- Ocean
- CatchCrate
- WeatherPreview
- .render
- AoWorldChecks
- main
- FishingRod
- build_boat.py
- FsrPreset
- OceanSpectrum
- ToolIcons
- BilgePump
- HeldInputGate
- Activity
- .sample
- BundleSafetyTests
- FishingLine
- SOURCES.md

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 119 edges
2. `WorldRenderer` - 111 edges
3. `FifthTideGame` - 103 edges
4. `GameSessionTests` - 85 edges
5. `GameSettings` - 57 edges
6. `GameHud` - 50 edges
7. `SceneState` - 47 edges
8. `Key` - 42 edges
9. `Boat` - 33 edges
10. `WaterFlows` - 33 edges

## Surprising Connections (you probably didn't know these)
- `Evidence bundle, identity, overlays` --references--> `MouseLookFilter`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/input/MouseLookFilter.java
- `Task 2.9 — Bounded input and frame-time observation` --references--> `MouseLookFilter`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/input/MouseLookFilter.java
- `Task 3.1 — Add an executable Python integration check` --references--> `DebugRenderChecks`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/test/java/com/fifthtide/render/DebugRenderChecks.java
- `Task 1.2 — Register a focused test runner with the existing build` --references--> `DebugOptions`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/debug/DebugOptions.java
- `4. Design flooding after the baseline` --references--> `Boat`  [INFERRED]
  .hermes/plans/2026-11-01_133855-boat-integration-regression-scope.md → src/main/java/com/fifthtide/model/Boat.java

## Import Cycles
- None detected.

## Communities (112 total, 54 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.22
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 1 - ".renderFrame"
Cohesion: 0.14
Nodes (3): DebugClock, DebugScriptRunner, DebugScriptIntegrationChecks

### Community 2 - "ffx_a.h"
Cohesion: 0.03
Nodes (151): AAbsSU3(), AAbsSU4(), AAbsSW1(), AAbsSW3(), AClampH1(), AClampH3(), AClampH4(), ACpySgnH1() (+143 more)

### Community 3 - "gdx"
Cohesion: 0.17
Nodes (3): DebugOptions, OceanGpuChecks, WakeHeightGpuChecks

### Community 4 - ".prepare"
Cohesion: 0.08
Nodes (9): FloodSurface, HullRipples, HullWaterMotion, LeakVisual, WaterFlowMath, Parcel, Surface, WaterFlows (+1 more)

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.15
Nodes (6): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WeatherChecks

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 11 - "GameSession"
Cohesion: 0.12
Nodes (3): Read first, FifthTideGame, SettingsMenu.Host

### Community 12 - ".parse"
Cohesion: 0.17
Nodes (9): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript (+1 more)

### Community 14 - "AF1"
Cohesion: 0.03
Nodes (101): AAbsSU1(), ABfe(), ABfi(), ABfiM(), ABsc0FromU1(), ABsc0FromZbU1(), ABsc0ToU1(), ABsc0ToZbU1() (+93 more)

### Community 15 - "Fifth Tide Boat and Fishing Integration — Implementer Handoff"
Cohesion: 0.12
Nodes (16): 0. Mandate, context and non-negotiable safety, 1. Current source map — verify before relying on it, 2. Approved experience and explicit engineering defaults, 3. Investigation and baseline tasks — do these before choosing coordinates, 4. TDD discipline and exact isolated commands, 5. Implementation slices — one test/red/green cycle per checkbox, 6. Risks and decision gates, A. Spatial contract (+8 more)

### Community 16 - "GameSessionTests"
Cohesion: 0.09
Nodes (6): Fish, Settlement, Selection, SettlementPlanner, CheckedRunnable, GameSessionTests

### Community 17 - "WorldRenderer"
Cohesion: 0.08
Nodes (10): FishView, SceneState, SharkVisual, Diagnostics, RodFlex, WaterSample, WorldRenderer, DebugRenderChecks (+2 more)

### Community 18 - ".buyUpgrade"
Cohesion: 0.10
Nodes (9): Dawn, UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer (+1 more)

### Community 20 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.30
Nodes (3): BucketWater, DebugWorldOverlay, Segment

### Community 22 - "Fisherman"
Cohesion: 0.10
Nodes (3): Fisherman, HeatStatus, StatusEffect

### Community 25 - ".updateGameplay"
Cohesion: 0.12
Nodes (11): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+3 more)

### Community 26 - "AH2"
Cohesion: 0.04
Nodes (86): AAbsSU2(), ABsc0FromU2(), ABsc0FromZbU2(), ABsc0ToU2(), ABsc0ToZbU2(), ABsc1FromU2(), ABsc1FromZbU2(), ABsc1ToU2() (+78 more)

### Community 27 - "A_STATIC"
Cohesion: 0.07
Nodes (76): AAbsD1(), AClampD1(), ACosD1(), AD1_x(), AD2_x(), AD3_x(), AD4_x(), ADotD2() (+68 more)

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "AF3"
Cohesion: 0.05
Nodes (62): AAbsF1(), AClampF1(), AClampF3(), ACpySgnF3(), ADotF3(), AF3_x(), AFractF3(), AFrom709F3() (+54 more)

### Community 31 - "AF2"
Cohesion: 0.06
Nodes (55): AClampF2(), ACpySgnF2(), ADotF2(), AF2_AH2_AU1_x(), AF2_x(), AFractF2(), AFrom709F2(), AFromGammaF2() (+47 more)

### Community 32 - "build_studies.py"
Cohesion: 0.14
Nodes (13): rope(), apply(), bamboo_piece(), box(), curve(), cylinder(), light(), material() (+5 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (28): Key, AMBIENCE, AMBIENT_OCCLUSION, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID (+20 more)

### Community 34 - "Tool"
Cohesion: 0.15
Nodes (6): Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 35 - "ffx_fsr1.h"
Cohesion: 0.09
Nodes (43): AGtZeroF3(), AGtZeroH2(), AGtZeroH3(), AMax3F1(), AMax3H1(), AMax3H2(), APrxMedRcpF3(), APrxMedRcpH2() (+35 more)

### Community 36 - "WaterLod"
Cohesion: 0.11
Nodes (5): WaterLod, HIGH, LOW, NORMAL, WaterLodChecks

### Community 39 - "com.badlogic.gdx.graphics.glutils.ShaderProgram"
Cohesion: 0.16
Nodes (3): WaterBreakers, WaterCaustics, FluidGpuChecks

### Community 41 - "Boat"
Cohesion: 0.11
Nodes (3): Boat, BoatRoof, Hull

### Community 43 - "AF4"
Cohesion: 0.07
Nodes (44): AClampF4(), ACpySgnF4(), ADotF4(), AF4_x(), AFractF4(), AGtZeroF4(), ALerpF4(), AMax3F4() (+36 more)

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.23
Nodes (22): bag(), ribbon(), box(), bucket(), crate(), ellipsoid(), fin(), fish() (+14 more)

### Community 50 - "AL1"
Cohesion: 0.09
Nodes (19): AAbsSL1(), AAbsSL2(), AAbsSL3(), AAbsSL4(), AL1_x(), AL2_x(), AL3_x(), AL4_x() (+11 more)

### Community 52 - "WorldTarget"
Cohesion: 0.07
Nodes (7): AmbientOcclusion, FullscreenState, WorldTarget, AMD FidelityFX Super Resolution 1, AoGpuChecks, Image, FsrGpuChecks

### Community 53 - "AW2"
Cohesion: 0.07
Nodes (30): AAbsSW2(), AAbsSW4(), ABsc01ToW2(), ABuc01ToW2(), AFisFromW2(), AFisToW2(), AMaxSW2(), AMaxSW4() (+22 more)

### Community 55 - "Species"
Cohesion: 0.14
Nodes (8): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER

### Community 56 - "main"
Cohesion: 0.10
Nodes (6): FullRigBoatTests, compile_java(), main(), manifest_line(), main(), BuildWorkflowTests

### Community 57 - "json"
Cohesion: 0.09
Nodes (14): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+6 more)

### Community 60 - "BoatAsset"
Cohesion: 0.14
Nodes (3): BoatAsset, TextureSettings, Shapes

### Community 61 - "Hazard"
Cohesion: 0.12
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 65 - ".with"
Cohesion: 0.18
Nodes (3): Display, FsrSettingsChecks, SettingsChecks

### Community 67 - "New Boat Integration: Regression Scope and Investigation Plan"
Cohesion: 0.15
Nodes (12): 1. Establish a reproducible baseline, 2. Agree on gameplay and visual behavior, 3. Design a coherent spatial contract, 4. Design flooding after the baseline, 5. Implementation and verification, only after scope approval, Acceptance criteria to finalize with owner, Expanded boat-asset impact audit, Investigation and decision gates (+4 more)

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 70 - "build_viewmodels.py"
Cohesion: 0.20
Nodes (14): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+6 more)

### Community 71 - "2. Build the debug mode in vertical TDD slices"
Cohesion: 0.18
Nodes (11): 2. Build the debug mode in vertical TDD slices, Task 2.10 — Bundle same-frame screenshot, state and best-effort failure, Task 2.11 — Execute the script to completion through the real render loop, Task 2.1 — Parse flags without initializing the graphics backend, Task 2.2 — Enforce isolated ephemeral practice sessions, Task 2.3 — Parse the bounded JSON script, Task 2.4 — Share command actions and scenario reset, Task 2.5 — Freeze and fixed-step the actual game (+3 more)

### Community 72 - "Fifth Tide Developer Mode Implementation Plan"
Cohesion: 0.09
Nodes (22): 0. Context, working-tree safety, and scope, 1. Baseline and test harness, 3. Integration tests and exact executable examples, 4. Documentation and final review, Automation protocol: file-based, bounded, explicit, CLI and safety, Confirmed historical use cases, Contract the implementation must satisfy (+14 more)

### Community 73 - ".draw"
Cohesion: 0.14
Nodes (3): SettingsEdit, Host, SettingsMenu

### Community 74 - "BlenderEndToEndTests"
Cohesion: 0.16
Nodes (3): p(), BlenderEndToEndTests, SyntheticBlenderTests

### Community 75 - "com.badlogic.gdx.graphics.g3d.ModelInstance"
Cohesion: 0.11
Nodes (4): RealisticAssets, Viewmodel, BoatMaterialsGpuChecks, ViewmodelRenderChecks

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 78 - ".create"
Cohesion: 0.09
Nodes (4): AudioDirector, InputAdapter, SettingsStore, WaterSettingsGpuChecks

### Community 80 - "DebugController"
Cohesion: 0.15
Nodes (9): DebugController, Overlay, FISHING, SPATIAL, WATER, DebugScenario, CALM, FISHING (+1 more)

### Community 81 - "FishingState"
Cohesion: 0.17
Nodes (10): Task 2.7 — Record the actual render and interaction state, FishingState, APPROACH, BITE, CASTING, CHARGING, HOOKED, NONE (+2 more)

### Community 82 - "AB1"
Cohesion: 0.25
Nodes (4): AB1_x(), AB2_x(), AB3_x(), AB4_x()

### Community 83 - ".dispose"
Cohesion: 0.06
Nodes (7): Locally authored fishing assets, First-person tools, BoatRenderCheck, FsrWorldGpuChecks, RealisticAssetRenderChecks, WaterDetailChecks, WeatherRenderingChecks

### Community 100 - "build_boat.py"
Cohesion: 0.12
Nodes (10): bevel(), box(), lashing(), material(), mesh(), tube(), tubes(), generate_creak() (+2 more)

### Community 101 - "FsrPreset"
Cohesion: 0.25
Nodes (6): FsrPreset, BALANCED, OFF, PERFORMANCE, QUALITY, ULTRA_QUALITY

### Community 106 - "Activity"
Cohesion: 0.40
Nodes (5): Activity, APPROACHING, BITING, HOOKED, SWIMMING

## Knowledge Gaps
- **113 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+108 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 468 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **54 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `GameSession` to `.renderFrame`, `gdx`, `com.badlogic.gdx.math.Vector3`, `GameHud`, `GameSettings`, `.parse`, `GameSessionTests`, `WorldRenderer`, `.updateGameplay`, `DebugEvidence`, `Tool`, `WaterLod`, `BoatDeck`, `GameSession`, `Species`, `Hazard`, `.with`, `VulkanFsr`, `Phase`, `.draw`, `.create`, `VulkanGameHost`, `DebugController`, `FishingState`, `SettingsRuntime`, `GameSession`, `MouseLookFilter`, `.render`, `HeldInputGate`?**
  _High betweenness centrality (0.175) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _113 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.renderFrame` be split into smaller, more focused modules?**
  _Cohesion score 0.1396011396011396 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `.prepare`, `WaterWake`, `com.badlogic.gdx.math.Vector3`, `GameHud`, `GameSettings`, `GameSession`, `FluidGeometry`, `VulkanOcean`, `com.badlogic.gdx.math.Matrix4`, `VulkanRibbonMotion`, `WaterLod`, `com.badlogic.gdx.graphics.glutils.ShaderProgram`, `WorldTarget`, `BoatAsset`, `com.badlogic.gdx.graphics.g3d.ModelInstance`, `.create`, `.dispose`, `HullWaterRenderChecks`, `WeatherPreview`, `AoWorldChecks`, `ToolIcons`?**
  _High betweenness centrality (0.096) - this node is a cross-community bridge._
- **Should `ffx_a.h` be split into smaller, more focused modules?**
  _Cohesion score 0.0269882971101027 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `list`, `FishingRod`, `.startDay`, `Phase`, `GameHud`, `Boat`, `GameSession`, `FishingLine`, `VulkanGameHost`, `DebugController`, `GameSessionTests`, `.buyUpgrade`, `GameSession`, `Ocean`, `Fisherman`, `Hazard`, `HazardContext`?**
  _High betweenness centrality (0.072) - this node is a cross-community bridge._
- **Should `.prepare` be split into smaller, more focused modules?**
  _Cohesion score 0.07683000604960677 - nodes in this community are weakly interconnected._