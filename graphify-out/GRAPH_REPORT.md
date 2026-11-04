# Graph Report - fishing-game  (2026-11-05)

## Corpus Check
- 170 files · ~108,739 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 74 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 10)

## Summary
- 2747 nodes · 8041 edges · 102 communities (63 shown, 39 thin omitted)
- Extraction: 81% EXTRACTED · 19% INFERRED · 0% AMBIGUOUS · INFERRED: 1514 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `06d0d06e`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- VulkanScene
- ffx_a.h
- gdx
- .prepare
- WaterWake
- com.badlogic.gdx.math.Vector3
- G3djProbe.java
- GameHud
- pipeline.py
- .get
- GameSession
- .parse
- FluidGeometry
- AF1
- Fifth Tide Boat and Fishing Integration — Implementer Handoff
- AH1
- com.badlogic.gdx.graphics.PerspectiveCamera
- .buyUpgrade
- VulkanOcean
- DebugWorldOverlay
- SpectralTransform
- .clearCastAim
- ModelValidationTests
- VulkanRibbonMotion
- .updateGameplay
- AH2
- A_STATIC
- DebugEvidence
- steps
- AF3
- AF2
- build_studies.py
- Key
- Fish
- ffx_fsr1.h
- WaterLod
- .startDay
- DesktopLauncher.java
- com.badlogic.gdx.graphics.glutils.ShaderProgram
- FishingCastRenderChecks.java
- Boat
- boat/README.md
- AF4
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- HullRipples
- GameSession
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
- generate_presentation_assets.py
- VulkanFsr
- New Boat Integration: Regression Scope and Investigation Plan
- Working bangka material sources and reproduction
- Phase
- StrictJson
- 2. Build the debug mode in vertical TDD slices
- Fifth Tide Developer Mode Implementation Plan
- GameSettings
- DebugClock
- ToolIcons
- DebugModeIntegration
- Action
- .create
- VulkanGameHost
- DebugController
- FishingState
- AB1
- .dispose
- .resetDebugScenario
- .updateStep
- MouseLookFilter
- LeakHazard
- SharkHazard
- WaterHazard
- WeatherRenderingChecks
- HeatwaveHazard
- TyphoonHazard
- Contract the implementation must satisfy
- CrateHazard
- 0. Context, working-tree safety, and scope
- 3. Integration tests and exact executable examples
- FishingView
- build_boat.py
- Species
- SOURCES.md

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 119 edges
2. `WorldRenderer` - 110 edges
3. `FifthTideGame` - 103 edges
4. `GameSessionTests` - 85 edges
5. `GameSettings` - 55 edges
6. `GameHud` - 50 edges
7. `SceneState` - 46 edges
8. `Key` - 41 edges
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

## Communities (102 total, 39 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 2 - "ffx_a.h"
Cohesion: 0.03
Nodes (147): AAbsSL1(), AAbsSL2(), AAbsSL3(), AAbsSL4(), AAbsSU3(), AAbsSU4(), AAbsSW1(), AAbsSW3() (+139 more)

### Community 4 - ".prepare"
Cohesion: 0.13
Nodes (7): BucketWater, WaterFlowMath, Parcel, Surface, WaterFlows, TriangleOps, WaterFlowChecks

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.20
Nodes (5): Index, Placed, Triangle, WeatherSurfaces, WeatherChecks

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - ".get"
Cohesion: 0.09
Nodes (8): AudioDirector, DesktopLauncher, FsrPreset, BALANCED, OFF, PERFORMANCE, QUALITY, ULTRA_QUALITY

### Community 11 - "GameSession"
Cohesion: 0.09
Nodes (5): Read first, FifthTideGame, SettingsMenu.Host, HeldInputGate, SettingsEdit

### Community 12 - ".parse"
Cohesion: 0.20
Nodes (8): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript

### Community 13 - "FluidGeometry"
Cohesion: 0.12
Nodes (3): OceanMaterial, ScreenSpaceFluid, FluidGpuChecks

### Community 14 - "AF1"
Cohesion: 0.03
Nodes (96): AAbsSU1(), ABfe(), ABfi(), ABfiM(), ABsc0FromU1(), ABsc0FromZbU1(), ABsc0ToU1(), ABsc0ToZbU1() (+88 more)

### Community 15 - "Fifth Tide Boat and Fishing Integration — Implementer Handoff"
Cohesion: 0.12
Nodes (16): 0. Mandate, context and non-negotiable safety, 1. Current source map — verify before relying on it, 2. Approved experience and explicit engineering defaults, 3. Investigation and baseline tasks — do these before choosing coordinates, 4. TDD discipline and exact isolated commands, 5. Implementation slices — one test/red/green cycle per checkbox, 6. Risks and decision gates, A. Spatial contract (+8 more)

### Community 16 - "AH1"
Cohesion: 0.07
Nodes (37): AClampH1(), ACpySgnH1(), AFractH1(), AFrom709H1(), AFromGammaH1(), AFromGammaH2(), AFromThreeH1(), AFromTwoH1() (+29 more)

### Community 17 - "com.badlogic.gdx.graphics.PerspectiveCamera"
Cohesion: 0.09
Nodes (5): BucketCycle, LeakVisual, SceneState, SharkVisual, Viewmodel

### Community 18 - ".buyUpgrade"
Cohesion: 0.10
Nodes (9): Dawn, UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer (+1 more)

### Community 19 - "VulkanOcean"
Cohesion: 0.08
Nodes (4): OceanSpectrum, SpectralOcean, WaterCaustics, OceanGpuChecks

### Community 20 - "DebugWorldOverlay"
Cohesion: 0.17
Nodes (5): DebugWorldOverlay, Segment, Diagnostics, WaterSample, DebugRenderChecks

### Community 24 - "VulkanRibbonMotion"
Cohesion: 0.06
Nodes (4): Locally authored fishing assets, First-person tools, BoatMaterialsGpuChecks, ViewmodelRenderChecks

### Community 25 - ".updateGameplay"
Cohesion: 0.13
Nodes (11): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+3 more)

### Community 26 - "AH2"
Cohesion: 0.04
Nodes (92): AAbsSU2(), ABsc0FromU2(), ABsc0FromZbU2(), ABsc0ToU2(), ABsc0ToZbU2(), ABsc1FromU2(), ABsc1FromZbU2(), ABsc1ToU2() (+84 more)

### Community 27 - "A_STATIC"
Cohesion: 0.04
Nodes (110): AAbsD1(), AAbsF1(), AClampD1(), AClampF1(), ACosD1(), AD1_x(), AD2_x(), AD3_x() (+102 more)

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "AF3"
Cohesion: 0.06
Nodes (45): AClampF3(), ACpySgnF3(), ADotF3(), AF3_x(), AFractF3(), AFrom709F3(), AFromGammaF3(), AFromPqF1() (+37 more)

### Community 31 - "AF2"
Cohesion: 0.06
Nodes (42): AClampF2(), ACpySgnF2(), AF2_AH2_AU1_x(), AF2_x(), AFractF2(), AFrom709F2(), AFromGammaF2(), AFromSrgbF2() (+34 more)

### Community 32 - "build_studies.py"
Cohesion: 0.16
Nodes (10): apply(), bamboo_piece(), box(), cylinder(), light(), material(), mathnode(), node() (+2 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (27): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+19 more)

### Community 34 - "Fish"
Cohesion: 0.07
Nodes (10): Fish, Fisherman, Selection, SettlementPlanner, Tool, BUCKET, HAMMER, ROD (+2 more)

### Community 35 - "ffx_fsr1.h"
Cohesion: 0.09
Nodes (39): AGtZeroF3(), AGtZeroH3(), AMax3F1(), AMax3H1(), AMax3H2(), APrxMedRcpF3(), APrxMedRcpH3(), ARcpF1() (+31 more)

### Community 36 - "WaterLod"
Cohesion: 0.18
Nodes (5): WaterLod, HIGH, LOW, NORMAL, WaterLodChecks

### Community 37 - ".startDay"
Cohesion: 0.15
Nodes (3): FamilyDay, FamilyState, Settlement

### Community 38 - "DesktopLauncher.java"
Cohesion: 0.08
Nodes (3): DebugOptions, AudioDirectorChecks, Voice

### Community 39 - "com.badlogic.gdx.graphics.glutils.ShaderProgram"
Cohesion: 0.12
Nodes (3): WaterBreakers, WaterCoast, OceanHullMaskGpuChecks

### Community 40 - "FishingCastRenderChecks.java"
Cohesion: 0.11
Nodes (9): BoatDeck, Position, Activity, APPROACHING, BITING, HOOKED, SWIMMING, FishView (+1 more)

### Community 41 - "Boat"
Cohesion: 0.06
Nodes (6): BilgePump, Boat, CatchCrate, Hull, CheckedRunnable, GameSessionTests

### Community 43 - "AF4"
Cohesion: 0.06
Nodes (44): AClampF4(), ACpySgnF4(), ADotF4(), AF4_x(), AFractF4(), AGtZeroF4(), AMax3F4(), AMed3F4() (+36 more)

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.08
Nodes (39): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+31 more)

### Community 50 - "HullRipples"
Cohesion: 0.15
Nodes (3): FloodSurface, HullRipples, HullWaterMotion

### Community 52 - "WorldTarget"
Cohesion: 0.09
Nodes (5): FullscreenState, WorldTarget, AMD FidelityFX Super Resolution 1, FsrGpuChecks, WaterDetailChecks

### Community 53 - "AW2"
Cohesion: 0.15
Nodes (15): AAbsSW2(), ABsc01ToW2(), ABuc01ToW2(), AFisFromW2(), AFisToW2(), AMaxSW2(), AMinSW2(), APermGCEA() (+7 more)

### Community 55 - "Species"
Cohesion: 0.14
Nodes (8): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER

### Community 56 - "main"
Cohesion: 0.07
Nodes (9): FullRigBoatTests, BundleSafetyTests, compile_java(), main(), manifest_line(), main(), main(), BuildWorkflowTests (+1 more)

### Community 57 - "json"
Cohesion: 0.08
Nodes (14): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+6 more)

### Community 60 - "BoatAsset"
Cohesion: 0.15
Nodes (5): BoatAsset, RealisticAssets, RodFlex, Shapes, WorldRenderer

### Community 61 - "Hazard"
Cohesion: 0.11
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 65 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

### Community 67 - "New Boat Integration: Regression Scope and Investigation Plan"
Cohesion: 0.15
Nodes (12): 1. Establish a reproducible baseline, 2. Agree on gameplay and visual behavior, 3. Design a coherent spatial contract, 4. Design flooding after the baseline, 5. Implementation and verification, only after scope approval, Acceptance criteria to finalize with owner, Expanded boat-asset impact audit, Investigation and decision gates (+4 more)

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 71 - "2. Build the debug mode in vertical TDD slices"
Cohesion: 0.18
Nodes (11): 2. Build the debug mode in vertical TDD slices, Task 2.10 — Bundle same-frame screenshot, state and best-effort failure, Task 2.11 — Execute the script to completion through the real render loop, Task 2.1 — Parse flags without initializing the graphics backend, Task 2.2 — Enforce isolated ephemeral practice sessions, Task 2.3 — Parse the bounded JSON script, Task 2.4 — Share command actions and scenario reset, Task 2.5 — Freeze and fixed-step the actual game (+3 more)

### Community 72 - "Fifth Tide Developer Mode Implementation Plan"
Cohesion: 0.22
Nodes (8): 1. Baseline and test harness, 4. Documentation and final review, Fifth Tide Developer Mode Implementation Plan, Risks, tradeoffs, and decisions, Task 1.1 — Inventory and reproduce baseline (read-only except ignored verification outputs), Task 1.2 — Register a focused test runner with the existing build, Task 4.1 — Write developer-facing documentation, Task 4.2 — Verify, update graph, and finish

### Community 73 - "GameSettings"
Cohesion: 0.09
Nodes (7): Display, GameSettings, SettingsRuntime, Host, SettingsMenu, FsrSettingsChecks, SettingsChecks

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 78 - ".create"
Cohesion: 0.08
Nodes (5): InputAdapter, SettingsStore, TextureQualityGpuChecks, SettingsGpuChecks, WaterSettingsGpuChecks

### Community 80 - "DebugController"
Cohesion: 0.38
Nodes (5): DebugController, Overlay, FISHING, SPATIAL, WATER

### Community 81 - "FishingState"
Cohesion: 0.22
Nodes (8): FishingState, APPROACH, BITE, CASTING, CHARGING, HOOKED, NONE, WAITING

### Community 82 - "AB1"
Cohesion: 0.25
Nodes (4): AB1_x(), AB2_x(), AB3_x(), AB4_x()

### Community 83 - ".dispose"
Cohesion: 0.07
Nodes (4): BoatRenderCheck, HullWaterRenderChecks, RealisticAssetRenderChecks, WeatherPreview

### Community 84 - ".resetDebugScenario"
Cohesion: 0.20
Nodes (4): DebugScenario, CALM, FISHING, ROUGH

### Community 85 - ".updateStep"
Cohesion: 0.08
Nodes (4): BoatRoof, DayConfig, HeatStatus, StatusEffect

### Community 93 - "Contract the implementation must satisfy"
Cohesion: 0.33
Nodes (6): Automation protocol: file-based, bounded, explicit, CLI and safety, Contract the implementation must satisfy, Evidence bundle, identity, overlays, Fixed time and execution, Human controls (only active under `--debug`)

### Community 95 - "0. Context, working-tree safety, and scope"
Cohesion: 0.50
Nodes (4): 0. Context, working-tree safety, and scope, Confirmed historical use cases, Do not erase the owner's work, Required first-sitting acceptance

### Community 96 - "3. Integration tests and exact executable examples"
Cohesion: 0.50
Nodes (4): 3. Integration tests and exact executable examples, Task 3.1 — Add an executable Python integration check, Task 3.2 — Direct agent usage smoke, Task 3.3 — Normal human playtest instructions

### Community 100 - "build_boat.py"
Cohesion: 0.16
Nodes (10): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+2 more)

### Community 139 - "Species"
Cohesion: 0.15
Nodes (4): FishingLine, FishingRod, Ocean, Swimmer

## Knowledge Gaps
- **112 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+107 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 458 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **39 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `GameSession` to `VulkanScene`, `gdx`, `.prepare`, `GameHud`, `.get`, `.parse`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `.updateGameplay`, `DebugEvidence`, `Fish`, `WaterLod`, `.startDay`, `GameSession`, `Species`, `BoatAsset`, `Hazard`, `VulkanFsr`, `list`, `Phase`, `GameSettings`, `DebugClock`, `.create`, `DebugController`, `FishingState`, `MouseLookFilter`?**
  _High betweenness centrality (0.169) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _112 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ffx_a.h` be split into smaller, more focused modules?**
  _Cohesion score 0.02539606719210254 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `BoatAsset` to `gdx`, `.prepare`, `WaterWake`, `com.badlogic.gdx.math.Vector3`, `.get`, `GameSession`, `FluidGeometry`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `VulkanOcean`, `DebugWorldOverlay`, `.clearCastAim`, `VulkanRibbonMotion`, `WaterLod`, `com.badlogic.gdx.graphics.glutils.ShaderProgram`, `FishingCastRenderChecks.java`, `HullRipples`, `WorldTarget`, `list`, `GameSettings`, `ToolIcons`, `.create`, `.dispose`, `WeatherRenderingChecks`?**
  _High betweenness centrality (0.094) - this node is a cross-community bridge._
- **Should `.prepare` be split into smaller, more focused modules?**
  _Cohesion score 0.12657004830917876 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `Fish`, `list`, `.startDay`, `Phase`, `GameHud`, `Boat`, `GameSession`, `Species`, `VulkanGameHost`, `DebugController`, `.buyUpgrade`, `.resetDebugScenario`, `.updateStep`, `Hazard`, `HazardContext`?**
  _High betweenness centrality (0.079) - this node is a cross-community bridge._
- **Should `G3djProbe.java` be split into smaller, more focused modules?**
  _Cohesion score 0.11330049261083744 - nodes in this community are weakly interconnected._