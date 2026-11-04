# Graph Report - fishing-game  (2026-11-03)

## Corpus Check
- 164 files · ~91,559 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 71 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 10)

## Summary
- 1968 nodes · 5736 edges · 90 communities (44 shown, 46 thin omitted)
- Extraction: 75% EXTRACTED · 25% INFERRED · 0% AMBIGUOUS · INFERRED: 1413 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `86a2e229`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- .clock
- GameSession
- com.badlogic.gdx.graphics.PerspectiveCamera
- WaterFlows
- com.badlogic.gdx.utils.Disposable
- com.badlogic.gdx.math.Vector3
- G3djProbe.java
- GameHud
- pipeline.py
- GameSettings
- .globalInput
- .parse
- ScreenSpaceFluid
- Tool
- Fifth Tide Boat and Fishing Integration — Implementer Handoff
- BlenderEndToEndTests
- WorldRenderer
- .buyUpgrade
- SpectralOcean
- com.badlogic.gdx.math.Matrix4
- SpectralTransform
- WaterRenderChecks
- ModelValidationTests
- WorldRenderer.java
- FifthTideGame
- LeakHazard
- WaterSettingsGpuChecks
- DebugEvidence
- steps
- HullRipples
- WaveHazard
- build_studies.py
- Key
- HazardContext
- SharkHazard
- WaterLod
- .startDay
- SettingsGpuChecks.java
- test_pipeline.py
- com.badlogic.gdx.graphics.g3d.ModelInstance
- Boat
- boat/README.md
- HeatwaveHazard
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- GameSessionTests
- generate_presentation_assets.py
- TyphoonHazard
- originals/README.md
- build.py
- json
- Dog
- com.badlogic.gdx.graphics.g3d.Model
- Hazard
- WindowsMonitorNames.java
- Fish
- RepositoryHygieneTests
- DebugTelemetry
- New Boat Integration: Regression Scope and Investigation Plan
- Working bangka material sources and reproduction
- Phase
- FishingCastRenderChecks.java
- 2. Build the debug mode in vertical TDD slices
- WeatherPreview
- .draw
- Action
- DebugModeIntegration
- Action
- .create
- .scenarioResetDoesNotRetainSessionState
- .get
- .dispose
- DebugController
- Fisherman
- .render
- HullWaterRenderChecks
- WaterHazard
- .validateNode
- WaterDetailChecks
- .renderWorld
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
7. `SceneState` - 45 edges
8. `Key` - 40 edges
9. `Boat` - 33 edges
10. `WaterFlows` - 33 edges

## Surprising Connections (you probably didn't know these)
- `Task 3.1 — Add an executable Python integration check` --references--> `DebugRenderChecks`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/test/java/com/fifthtide/render/DebugRenderChecks.java
- `Task 1.2 — Register a focused test runner with the existing build` --references--> `DebugOptions`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/debug/DebugOptions.java
- `Evidence bundle, identity, overlays` --references--> `MouseLookFilter`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/input/MouseLookFilter.java
- `Task 2.9 — Bounded input and frame-time observation` --references--> `MouseLookFilter`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/input/MouseLookFilter.java
- `4. Design flooding after the baseline` --references--> `Boat`  [INFERRED]
  .hermes/plans/2026-11-01_133855-boat-integration-regression-scope.md → src/main/java/com/fifthtide/model/Boat.java

## Import Cycles
- None detected.

## Communities (90 total, 46 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 4 - "WaterFlows"
Cohesion: 0.14
Nodes (4): WaterFlowMath, Parcel, Surface, WaterFlows

### Community 5 - "com.badlogic.gdx.utils.Disposable"
Cohesion: 0.15
Nodes (3): WaterBreakers, FluidGpuChecks, OceanHullMaskGpuChecks

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.13
Nodes (6): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WeatherChecks

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 12 - ".parse"
Cohesion: 0.16
Nodes (9): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript (+1 more)

### Community 14 - "Tool"
Cohesion: 0.16
Nodes (6): Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 15 - "Fifth Tide Boat and Fishing Integration — Implementer Handoff"
Cohesion: 0.12
Nodes (16): 0. Mandate, context and non-negotiable safety, 1. Current source map — verify before relying on it, 2. Approved experience and explicit engineering defaults, 3. Investigation and baseline tasks — do these before choosing coordinates, 4. TDD discipline and exact isolated commands, 5. Implementation slices — one test/red/green cycle per checkbox, 6. Risks and decision gates, A. Spatial contract (+8 more)

### Community 16 - "BlenderEndToEndTests"
Cohesion: 0.16
Nodes (3): p(), BlenderEndToEndTests, SyntheticBlenderTests

### Community 17 - "WorldRenderer"
Cohesion: 0.11
Nodes (5): LeakVisual, SceneState, SharkVisual, RodFlex, WorldRenderer

### Community 18 - ".buyUpgrade"
Cohesion: 0.09
Nodes (9): DayConfig, UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer (+1 more)

### Community 19 - "SpectralOcean"
Cohesion: 0.06
Nodes (6): OceanSpectrum, SpectralOcean, WaterCaustics, WaterCoast, WaterWake, OceanGpuChecks

### Community 20 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.27
Nodes (3): BucketWater, DebugWorldOverlay, Segment

### Community 22 - "WaterRenderChecks"
Cohesion: 0.18
Nodes (3): BoatAsset, TextureSettings, TextureQualityGpuChecks

### Community 25 - "FifthTideGame"
Cohesion: 0.10
Nodes (5): Read first, FifthTideGame, CastFrame, FishingButtons, HeldInputGate

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 32 - "build_studies.py"
Cohesion: 0.14
Nodes (13): rope(), apply(), bamboo_piece(), box(), curve(), cylinder(), light(), material() (+5 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (26): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+18 more)

### Community 36 - "WaterLod"
Cohesion: 0.12
Nodes (6): WaterLod, HIGH, LOW, NORMAL, WaterLodChecks, WaterRenderChecks

### Community 37 - ".startDay"
Cohesion: 0.16
Nodes (3): FamilyDay, FamilyState, Dawn

### Community 39 - "test_pipeline.py"
Cohesion: 0.12
Nodes (3): BundleSafetyTests, main(), GraphifyLauncherTests

### Community 40 - "com.badlogic.gdx.graphics.g3d.ModelInstance"
Cohesion: 0.08
Nodes (6): Locally authored fishing assets, First-person tools, RealisticAssets, Viewmodel, RealisticAssetRenderChecks, ViewmodelRenderChecks

### Community 41 - "Boat"
Cohesion: 0.08
Nodes (5): BilgePump, Boat, BoatRoof, CatchCrate, Hull

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.13
Nodes (36): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+28 more)

### Community 52 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

### Community 56 - "build.py"
Cohesion: 0.14
Nodes (6): FullRigBoatTests, compile_java(), main(), manifest_line(), main(), BuildWorkflowTests

### Community 57 - "json"
Cohesion: 0.09
Nodes (14): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+6 more)

### Community 61 - "Hazard"
Cohesion: 0.13
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 62 - "WindowsMonitorNames.java"
Cohesion: 0.11
Nodes (4): WindowsMonitorNames, AudioDirectorChecks, Voice, MonitorNameChecks

### Community 63 - "Fish"
Cohesion: 0.15
Nodes (4): Fish, Settlement, Selection, SettlementPlanner

### Community 67 - "New Boat Integration: Regression Scope and Investigation Plan"
Cohesion: 0.15
Nodes (12): 1. Establish a reproducible baseline, 2. Agree on gameplay and visual behavior, 3. Design a coherent spatial contract, 4. Design flooding after the baseline, 5. Implementation and verification, only after scope approval, Acceptance criteria to finalize with owner, Expanded boat-asset impact audit, Investigation and decision gates (+4 more)

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 70 - "FishingCastRenderChecks.java"
Cohesion: 0.16
Nodes (4): BoatDeck, Position, FishView, FishingCastRenderChecks

### Community 71 - "2. Build the debug mode in vertical TDD slices"
Cohesion: 0.06
Nodes (35): 0. Context, working-tree safety, and scope, 1. Baseline and test harness, 2. Build the debug mode in vertical TDD slices, 3. Integration tests and exact executable examples, 4. Documentation and final review, Automation protocol: file-based, bounded, explicit, CLI and safety, Confirmed historical use cases (+27 more)

### Community 73 - ".draw"
Cohesion: 0.16
Nodes (3): SettingsRuntime, Host, SettingsMenu

### Community 74 - "Action"
Cohesion: 0.22
Nodes (9): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+1 more)

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 84 - "DebugController"
Cohesion: 0.16
Nodes (9): DebugController, Overlay, FISHING, SPATIAL, WATER, DebugScenario, CALM, FISHING (+1 more)

### Community 85 - "Fisherman"
Cohesion: 0.10
Nodes (3): Fisherman, HeatStatus, StatusEffect

### Community 86 - ".render"
Cohesion: 0.13
Nodes (3): Blit, WorldTarget, DebugRenderChecks

### Community 94 - ".renderWorld"
Cohesion: 0.14
Nodes (5): BucketCycle, FloodSurface, HullWaterMotion, Diagnostics, WaterSample

### Community 100 - "build_boat.py"
Cohesion: 0.15
Nodes (7): bevel(), box(), lashing(), material(), mesh(), tube(), tubes()

### Community 139 - "Species"
Cohesion: 0.06
Nodes (27): Task 2.7 — Record the actual render and interaction state, Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL (+19 more)

## Knowledge Gaps
- **106 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+101 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 444 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **46 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `.clock`, `GameSession`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `com.badlogic.gdx.math.Vector3`, `GameHud`, `GameSettings`, `.globalInput`, `.parse`, `Species`, `Tool`, `WorldRenderer`, `WaterSettingsGpuChecks`, `DebugEvidence`, `WaterLod`, `.startDay`, `.playDay`, `Hazard`, `Fish`, `DebugTelemetry`, `list`, `Phase`, `2. Build the debug mode in vertical TDD slices`, `.draw`, `Action`, `.create`, `.scenarioResetDoesNotRetainSessionState`, `.get`, `DebugController`?**
  _High betweenness centrality (0.323) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `GameSessionTests` (e.g. with `1. Current source map — verify before relying on it` and `Read first`) actually correct?**
  _`GameSessionTests` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _106 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `GameSession` be split into smaller, more focused modules?**
  _Cohesion score 0.13109243697478992 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `HazardContext`, `list`, `.startDay`, `Phase`, `GameHud`, `Boat`, `Species`, `.scenarioResetDoesNotRetainSessionState`, `.buyUpgrade`, `.playDay`, `DebugController`, `Fisherman`, `GameSessionTests`, `FifthTideGame`, `Hazard`, `Fish`?**
  _High betweenness centrality (0.155) - this node is a cross-community bridge._
- **Should `WaterFlows` be split into smaller, more focused modules?**
  _Cohesion score 0.14112903225806453 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `com.badlogic.gdx.graphics.PerspectiveCamera`, `WaterFlows`, `com.badlogic.gdx.utils.Disposable`, `com.badlogic.gdx.math.Vector3`, `GameSettings`, `ScreenSpaceFluid`, `SpectralOcean`, `com.badlogic.gdx.math.Matrix4`, `WorldRenderer.java`, `FifthTideGame`, `HullRipples`, `WaterLod`, `com.badlogic.gdx.graphics.g3d.ModelInstance`, `com.badlogic.gdx.graphics.g3d.Model`, `list`, `FishingCastRenderChecks.java`, `WeatherPreview`, `.create`, `.get`, `.dispose`, `.render`, `HullWaterRenderChecks`, `WaterDetailChecks`, `.renderWorld`?**
  _High betweenness centrality (0.124) - this node is a cross-community bridge._