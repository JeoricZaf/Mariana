# Graph Report - fishing-game  (2026-11-02)

## Corpus Check
- 163 files · ~2,101,393 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 71 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 10)

## Summary
- 1957 nodes · 5578 edges · 104 communities (45 shown, 59 thin omitted)
- Extraction: 76% EXTRACTED · 24% INFERRED · 0% AMBIGUOUS · INFERRED: 1341 edges (avg confidence: 0.81)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `0eb559b0`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- .renderFrame
- GameHud
- BoatRoof
- WaterFlows
- gdx
- com.badlogic.gdx.math.Vector3
- G3djProbe.java
- pipeline.py
- GameSettings
- DebugScript
- ScreenSpaceFluid
- Tool
- Fifth Tide Boat and Fishing Integration — Implementer Handoff
- BlenderEndToEndTests
- WorldRenderer
- .buyUpgrade
- SpectralOcean
- com.badlogic.gdx.math.Matrix4
- SpectralTransform
- .captureCursor
- ModelValidationTests
- WorldRenderer.java
- FifthTideGame
- LeakHazard
- WaterWake
- RealisticAssetRenderChecks
- steps
- WaterSettingsGpuChecks
- WaveHazard
- build_studies.py
- Key
- HazardContext
- SharkHazard
- WaterLod
- DebugEvidence.java
- GraphifyLauncherTests
- com.badlogic.gdx.graphics.g3d.ModelInstance
- Boat
- boat/README.md
- HeatwaveHazard
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- GameSessionTests
- GameSession
- generate_presentation_assets.py
- TyphoonHazard
- originals/README.md
- ToolIcons
- pathlib
- json
- .startPracticeDay
- Dog
- com.badlogic.gdx.graphics.g3d.Model
- Hazard
- WindowsMonitorNames.java
- Fish
- RepositoryHygieneTests
- CatchCrate
- DebugTelemetry
- New Boat Integration: Regression Scope and Investigation Plan
- Working bangka material sources and reproduction
- Phase
- FifthTideGame.java
- DebugEvidence
- WeatherPreview
- .draw
- .with
- .stepCountHasExactTickCount
- DebugModeIntegration
- Action
- .create
- .scenarioResetDoesNotRetainSessionState
- StrictJson
- AudioDirector
- SettingsRuntime
- .dispose
- .reset
- .tick
- WorldTarget
- 2. Build the debug mode in vertical TDD slices
- HullWaterRenderChecks
- WaterHazard
- DebugController
- .validateNode
- WaterCoast
- fetch-dependencies.py
- BuildWorkflowTests
- .parse
- BundleSafetyTests
- SKILL.md
- build_boat.py
- Species
- SOURCES.md

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 119 edges
2. `WorldRenderer` - 109 edges
3. `FifthTideGame` - 103 edges
4. `GameSessionTests` - 85 edges
5. `GameHud` - 50 edges
6. `GameSettings` - 48 edges
7. `SceneState` - 44 edges
8. `Key` - 40 edges
9. `Boat` - 33 edges
10. `WaterFlows` - 33 edges

## Surprising Connections (you probably didn't know these)
- `Task 1.2 — Register a focused test runner with the existing build` --references--> `DebugOptions`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/debug/DebugOptions.java
- `Evidence bundle, identity, overlays` --references--> `MouseLookFilter`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/input/MouseLookFilter.java
- `Task 2.9 — Bounded input and frame-time observation` --references--> `MouseLookFilter`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/input/MouseLookFilter.java
- `4. Design flooding after the baseline` --references--> `Boat`  [INFERRED]
  .hermes/plans/2026-11-01_133855-boat-integration-regression-scope.md → src/main/java/com/fifthtide/model/Boat.java
- `4. Design flooding after the baseline` --references--> `SceneState`  [INFERRED]
  .hermes/plans/2026-11-01_133855-boat-integration-regression-scope.md → src/main/java/com/fifthtide/render/SceneState.java

## Import Cycles
- None detected.

## Communities (104 total, 59 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.19
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 3 - "BoatRoof"
Cohesion: 0.12
Nodes (3): BoatRoof, HeatStatus, StatusEffect

### Community 4 - "WaterFlows"
Cohesion: 0.07
Nodes (9): FloodSurface, HullRipples, HullWaterMotion, LeakVisual, WaterFlowMath, Parcel, Surface, WaterFlows (+1 more)

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.19
Nodes (6): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WeatherChecks

### Community 9 - "pipeline.py"
Cohesion: 0.17
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 12 - "DebugScript"
Cohesion: 0.17
Nodes (8): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript

### Community 13 - "ScreenSpaceFluid"
Cohesion: 0.13
Nodes (3): OceanMaterial, ScreenSpaceFluid, FluidGpuChecks

### Community 14 - "Tool"
Cohesion: 0.12
Nodes (6): Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 15 - "Fifth Tide Boat and Fishing Integration — Implementer Handoff"
Cohesion: 0.12
Nodes (16): 0. Mandate, context and non-negotiable safety, 1. Current source map — verify before relying on it, 2. Approved experience and explicit engineering defaults, 3. Investigation and baseline tasks — do these before choosing coordinates, 4. TDD discipline and exact isolated commands, 5. Implementation slices — one test/red/green cycle per checkbox, 6. Risks and decision gates, A. Spatial contract (+8 more)

### Community 16 - "BlenderEndToEndTests"
Cohesion: 0.16
Nodes (3): p(), BlenderEndToEndTests, SyntheticBlenderTests

### Community 17 - "WorldRenderer"
Cohesion: 0.09
Nodes (10): Read first, BucketCycle, SceneState, SharkVisual, Diagnostics, RodFlex, WaterSample, WorldRenderer (+2 more)

### Community 18 - ".buyUpgrade"
Cohesion: 0.11
Nodes (8): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer, Wallet

### Community 19 - "SpectralOcean"
Cohesion: 0.09
Nodes (4): OceanSpectrum, SpectralOcean, WaterCaustics, OceanGpuChecks

### Community 20 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.30
Nodes (3): BucketWater, DebugWorldOverlay, Segment

### Community 22 - ".captureCursor"
Cohesion: 0.23
Nodes (3): HeldInputGate, Motion, MouseLookFilter

### Community 25 - "FifthTideGame"
Cohesion: 0.11
Nodes (12): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+4 more)

### Community 28 - "RealisticAssetRenderChecks"
Cohesion: 0.21
Nodes (3): Locally authored fishing assets, First-person tools, RealisticAssetRenderChecks

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 32 - "build_studies.py"
Cohesion: 0.15
Nodes (10): apply(), bamboo_piece(), box(), cylinder(), light(), material(), mathnode(), node() (+2 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (26): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+18 more)

### Community 36 - "WaterLod"
Cohesion: 0.29
Nodes (4): WaterLod, HIGH, LOW, NORMAL

### Community 40 - "com.badlogic.gdx.graphics.g3d.ModelInstance"
Cohesion: 0.12
Nodes (4): RealisticAssets, Viewmodel, BoatMaterialsGpuChecks, ViewmodelRenderChecks

### Community 41 - "Boat"
Cohesion: 0.10
Nodes (3): BilgePump, Boat, Hull

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.13
Nodes (36): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+28 more)

### Community 56 - "pathlib"
Cohesion: 0.09
Nodes (4): FullRigBoatTests, compile_java(), main(), manifest_line()

### Community 57 - "json"
Cohesion: 0.10
Nodes (10): bake(), geometry_digest(), make_charts(), pack(), shade(), collect_files(), main(), sha256() (+2 more)

### Community 58 - ".startPracticeDay"
Cohesion: 0.13
Nodes (4): DayConfig, FamilyDay, FamilyState, Dawn

### Community 60 - "com.badlogic.gdx.graphics.g3d.Model"
Cohesion: 0.14
Nodes (3): BoatAsset, TextureSettings, Shapes

### Community 61 - "Hazard"
Cohesion: 0.12
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 63 - "Fish"
Cohesion: 0.14
Nodes (4): Fish, Settlement, Selection, SettlementPlanner

### Community 66 - "DebugTelemetry"
Cohesion: 0.17
Nodes (4): Automation protocol: file-based, bounded, explicit, Evidence bundle, identity, overlays, DebugTelemetry, Input

### Community 67 - "New Boat Integration: Regression Scope and Investigation Plan"
Cohesion: 0.15
Nodes (12): 1. Establish a reproducible baseline, 2. Agree on gameplay and visual behavior, 3. Design a coherent spatial contract, 4. Design flooding after the baseline, 5. Implementation and verification, only after scope approval, Acceptance criteria to finalize with owner, Expanded boat-asset impact audit, Investigation and decision gates (+4 more)

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 71 - "DebugEvidence"
Cohesion: 0.07
Nodes (21): 0. Context, working-tree safety, and scope, 1. Baseline and test harness, 3. Integration tests and exact executable examples, 4. Documentation and final review, CLI and safety, Confirmed historical use cases, Contract the implementation must satisfy, Do not erase the owner's work (+13 more)

### Community 73 - ".draw"
Cohesion: 0.15
Nodes (3): SettingsEdit, Host, SettingsMenu

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 78 - ".create"
Cohesion: 0.15
Nodes (3): SettingsStore, TextureQualityGpuChecks, SettingsGpuChecks

### Community 83 - ".dispose"
Cohesion: 0.07
Nodes (5): FishView, BoatRenderCheck, WaterDetailChecks, WaterRenderChecks, WeatherRenderingChecks

### Community 84 - ".reset"
Cohesion: 0.20
Nodes (4): DebugScenario, CALM, FISHING, ROUGH

### Community 87 - "2. Build the debug mode in vertical TDD slices"
Cohesion: 0.20
Nodes (10): 2. Build the debug mode in vertical TDD slices, Task 2.10 — Bundle same-frame screenshot, state and best-effort failure, Task 2.11 — Execute the script to completion through the real render loop, Task 2.1 — Parse flags without initializing the graphics backend, Task 2.2 — Enforce isolated ephemeral practice sessions, Task 2.3 — Parse the bounded JSON script, Task 2.4 — Share command actions and scenario reset, Task 2.6 — Bind controls and show an unambiguous HUD (+2 more)

### Community 90 - "DebugController"
Cohesion: 0.38
Nodes (5): DebugController, Overlay, FISHING, SPATIAL, WATER

### Community 93 - "fetch-dependencies.py"
Cohesion: 0.32
Nodes (3): coordinates(), download(), main()

### Community 100 - "build_boat.py"
Cohesion: 0.16
Nodes (10): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+2 more)

### Community 139 - "Species"
Cohesion: 0.06
Nodes (27): Task 2.7 — Record the actual render and interaction state, Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL (+19 more)

## Knowledge Gaps
- **167 isolated node(s):** `play.sh script`, `NONE`, `FISH`, `PATCH`, `PUMP` (+162 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 462 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **59 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `.renderFrame`, `GameHud`, `com.badlogic.gdx.math.Vector3`, `.text`, `GameSettings`, `.globalInput`, `DebugScript`, `Species`, `Tool`, `WorldRenderer`, `.captureCursor`, `WaterSettingsGpuChecks`, `WaterLod`, `GameSessionTests`, `GameSession`, `Hazard`, `Fish`, `DebugTelemetry`, `Phase`, `FifthTideGame.java`, `DebugEvidence`, `.draw`, `.create`, `AudioDirector`, `SettingsRuntime`, `DebugController`?**
  _High betweenness centrality (0.303) - this node is a cross-community bridge._
- **Why does `GameSession` connect `GameSession` to `GameHud`, `list`, `.startPracticeDay`, `.startDay`, `Phase`, `HazardContext`, `Boat`, `Species`, `.globalInput`, `.scenarioResetDoesNotRetainSessionState`, `.buyUpgrade`, `GameSessionTests`, `.reset`, `.tick`, `FifthTideGame`, `DebugController`, `Hazard`, `Fish`?**
  _High betweenness centrality (0.169) - this node is a cross-community bridge._
- **Why does `WorldRenderer` connect `WorldRenderer` to `WaterFlows`, `gdx`, `com.badlogic.gdx.math.Vector3`, `GameSettings`, `ScreenSpaceFluid`, `SpectralOcean`, `com.badlogic.gdx.math.Matrix4`, `.captureCursor`, `WorldRenderer.java`, `FifthTideGame`, `WaterWake`, `RealisticAssetRenderChecks`, `WaterLod`, `com.badlogic.gdx.graphics.g3d.ModelInstance`, `ToolIcons`, `com.badlogic.gdx.graphics.g3d.Model`, `list`, `FifthTideGame.java`, `WeatherPreview`, `.create`, `.dispose`, `WorldTarget`, `HullWaterRenderChecks`, `WaterCoast`?**
  _High betweenness centrality (0.110) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `GameSessionTests` (e.g. with `1. Current source map — verify before relying on it` and `Read first`) actually correct?**
  _`GameSessionTests` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `play.sh script`, `NONE`, `FISH` to the rest of the system?**
  _167 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `GameHud` be split into smaller, more focused modules?**
  _Cohesion score 0.13725490196078433 - nodes in this community are weakly interconnected._
- **Should `BoatRoof` be split into smaller, more focused modules?**
  _Cohesion score 0.11578947368421053 - nodes in this community are weakly interconnected._