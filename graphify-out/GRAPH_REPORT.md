# Graph Report - fishing-game  (2026-11-02)

## Corpus Check
- 150 files · ~88,951 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 71 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 10)

## Summary
- 1740 nodes · 5108 edges · 86 communities (34 shown, 52 thin omitted)
- Extraction: 76% EXTRACTED · 24% INFERRED · 0% AMBIGUOUS · INFERRED: 1234 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `b009adef`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- .scenarioResetDoesNotRetainSessionState
- .renderFrame
- .tick
- com.badlogic.gdx.math.Matrix4
- gdx
- com.badlogic.gdx.math.Vector3
- G3djProbe.java
- pipeline.py
- New Boat Integration: Regression Scope and Investigation Plan
- .captureCursor
- .scenarioResetDoesNotRetainSessionState
- ScreenSpaceFluid
- Tool
- Action
- BlenderEndToEndTests
- WorldRenderer
- UpgradeId
- SpectralOcean
- DebugWorldOverlay.java
- SpectralTransform
- 2. Build the debug mode in vertical TDD slices
- ModelValidationTests
- .startPracticeDay
- FifthTideGame
- HazardContext
- StatusEffect
- StrictJson
- steps
- .reset
- WaveHazard
- build_studies.py
- WaterCaustics
- .parse
- .resolved
- DebugController
- .phase
- WeatherPreview
- test_pipeline.py
- com.badlogic.gdx.graphics.g3d.ModelInstance
- Boat
- boat/README.md
- .update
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
- .day
- pathlib
- Fish
- Dog
- WorldRenderer
- Hazard
- WaterWake
- WaterDetailChecks
- RepositoryHygieneTests
- HazardContext
- .debugSnapshot
- RealisticAssetRenderChecks
- Working bangka material sources and reproduction
- Phase
- WorldRenderer.java
- DebugEvidence
- .easierEconomy
- WaterCoast
- DebugClock
- OceanSpectrum
- DebugModeIntegration
- FishingButtons
- OceanHullMaskGpuChecks
- AudioDirector
- build_boat.py
- Species
- WaterLod
- .dispose
- SOURCES.md

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 119 edges
2. `WorldRenderer` - 106 edges
3. `FifthTideGame` - 86 edges
4. `GameSessionTests` - 85 edges
5. `SceneState` - 42 edges
6. `GameHud` - 42 edges
7. `Boat` - 33 edges
8. `WaterFlows` - 32 edges
9. `SpectralOcean` - 26 edges
10. `require()` - 23 edges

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

## Communities (86 total, 52 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.22
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 4 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.08
Nodes (10): BucketWater, FloodSurface, HullRipples, HullWaterMotion, LeakVisual, WaterFlowMath, Parcel, Surface (+2 more)

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.14
Nodes (7): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WindPaths, WeatherChecks

### Community 7 - "G3djProbe.java"
Cohesion: 0.05
Nodes (21): 0. Mandate, context and non-negotiable safety, 1. Current source map — verify before relying on it, 2. Approved experience and explicit engineering defaults, 3. Investigation and baseline tasks — do these before choosing coordinates, 4. TDD discipline and exact isolated commands, 5. Implementation slices — one test/red/green cycle per checkbox, 6. Risks and decision gates, A. Spatial contract (+13 more)

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "New Boat Integration: Regression Scope and Investigation Plan"
Cohesion: 0.15
Nodes (12): 1. Establish a reproducible baseline, 2. Agree on gameplay and visual behavior, 3. Design a coherent spatial contract, 4. Design flooding after the baseline, 5. Implementation and verification, only after scope approval, Acceptance criteria to finalize with owner, Expanded boat-asset impact audit, Investigation and decision gates (+4 more)

### Community 13 - "ScreenSpaceFluid"
Cohesion: 0.11
Nodes (3): OceanMaterial, ScreenSpaceFluid, FluidGpuChecks

### Community 14 - "Tool"
Cohesion: 0.16
Nodes (6): Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 15 - "Action"
Cohesion: 0.22
Nodes (9): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+1 more)

### Community 16 - "BlenderEndToEndTests"
Cohesion: 0.16
Nodes (3): p(), BlenderEndToEndTests, SyntheticBlenderTests

### Community 17 - "WorldRenderer"
Cohesion: 0.06
Nodes (12): BucketCycle, SceneState, SharkVisual, Diagnostics, RodFlex, WaterSample, WorldRenderer, BoatRenderCheck (+4 more)

### Community 18 - "UpgradeId"
Cohesion: 0.14
Nodes (7): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer

### Community 22 - "2. Build the debug mode in vertical TDD slices"
Cohesion: 0.06
Nodes (35): 0. Context, working-tree safety, and scope, 1. Baseline and test harness, 2. Build the debug mode in vertical TDD slices, 3. Integration tests and exact executable examples, 4. Documentation and final review, Automation protocol: file-based, bounded, explicit, CLI and safety, Confirmed historical use cases (+27 more)

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - ".reset"
Cohesion: 0.22
Nodes (4): DebugScenario, CALM, FISHING, ROUGH

### Community 32 - "build_studies.py"
Cohesion: 0.16
Nodes (10): apply(), bamboo_piece(), box(), cylinder(), light(), material(), mathnode(), node() (+2 more)

### Community 34 - ".parse"
Cohesion: 0.14
Nodes (9): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript (+1 more)

### Community 36 - "DebugController"
Cohesion: 0.38
Nodes (5): DebugController, Overlay, FISHING, SPATIAL, WATER

### Community 37 - ".phase"
Cohesion: 0.15
Nodes (3): FamilyDay, FamilyState, Dawn

### Community 39 - "test_pipeline.py"
Cohesion: 0.07
Nodes (9): FullRigBoatTests, BundleSafetyTests, compile_java(), main(), manifest_line(), main(), main(), BuildWorkflowTests (+1 more)

### Community 40 - "com.badlogic.gdx.graphics.g3d.ModelInstance"
Cohesion: 0.12
Nodes (3): Viewmodel, BoatMaterialsGpuChecks, ViewmodelRenderChecks

### Community 41 - "Boat"
Cohesion: 0.08
Nodes (5): BilgePump, Boat, BoatRoof, CatchCrate, Hull

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.13
Nodes (36): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+28 more)

### Community 52 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

### Community 57 - "pathlib"
Cohesion: 0.09
Nodes (14): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+6 more)

### Community 58 - "Fish"
Cohesion: 0.18
Nodes (4): Fish, Settlement, Selection, SettlementPlanner

### Community 61 - "Hazard"
Cohesion: 0.13
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 67 - "RealisticAssetRenderChecks"
Cohesion: 0.21
Nodes (3): Locally authored fishing assets, First-person tools, RealisticAssetRenderChecks

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 70 - "WorldRenderer.java"
Cohesion: 0.07
Nodes (3): DebugOptions, FishView, RealisticAssets

### Community 100 - "build_boat.py"
Cohesion: 0.16
Nodes (10): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+2 more)

### Community 139 - "Species"
Cohesion: 0.06
Nodes (27): Task 2.7 — Record the actual render and interaction state, Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL (+19 more)

### Community 153 - "WaterLod"
Cohesion: 0.17
Nodes (5): WaterLod, HIGH, LOW, NORMAL, WaterLodChecks

## Knowledge Gaps
- **62 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+57 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 382 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **52 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `.scenarioResetDoesNotRetainSessionState`, `.renderFrame`, `com.badlogic.gdx.math.Vector3`, `.text`, `.captureCursor`, `Species`, `Tool`, `Action`, `WorldRenderer`, `2. Build the debug mode in vertical TDD slices`, `.startPracticeDay`, `WaterLod`, `.parse`, `.dispose`, `DebugController`, `.phase`, `GameSession`, `Fish`, `Hazard`, `.debugSnapshot`, `Phase`, `WorldRenderer.java`, `DebugEvidence`, `FishingButtons`, `AudioDirector`?**
  _High betweenness centrality (0.276) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `GameSessionTests` (e.g. with `1. Current source map — verify before relying on it` and `Read first`) actually correct?**
  _`GameSessionTests` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _62 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.tick` be split into smaller, more focused modules?**
  _Cohesion score 0.14035087719298245 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `.tick`, `.text`, `Species`, `.scenarioResetDoesNotRetainSessionState`, `.captureCursor`, `.startPracticeDay`, `FifthTideGame`, `.reset`, `DebugController`, `.phase`, `Boat`, `GameSessionTests`, `.day`, `Fish`, `Hazard`, `HazardContext`, `FifthTideGame.java`, `Phase`, `.easierEconomy`?**
  _High betweenness centrality (0.163) - this node is a cross-community bridge._
- **Should `com.badlogic.gdx.math.Matrix4` be split into smaller, more focused modules?**
  _Cohesion score 0.07548076923076923 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `com.badlogic.gdx.math.Matrix4`, `gdx`, `com.badlogic.gdx.math.Vector3`, `.captureCursor`, `ScreenSpaceFluid`, `SpectralOcean`, `DebugWorldOverlay.java`, `WaterLod`, `FifthTideGame`, `WaterCaustics`, `.dispose`, `WeatherPreview`, `com.badlogic.gdx.graphics.g3d.ModelInstance`, `ToolIcons`, `WorldRenderer`, `WaterWake`, `WaterDetailChecks`, `RealisticAssetRenderChecks`, `WorldRenderer.java`, `WaterCoast`?**
  _High betweenness centrality (0.143) - this node is a cross-community bridge._