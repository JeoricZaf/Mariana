# Graph Report - fishing-game  (2026-11-01)

## Corpus Check
- 149 files · ~250,892 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 45 file(s) not represented in the graph (top: .log 11, .vert 6, .frag 5)

## Summary
- 1540 nodes · 4558 edges · 80 communities (36 shown, 44 thin omitted)
- Extraction: 73% EXTRACTED · 27% INFERRED · 0% AMBIGUOUS · INFERRED: 1210 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `22da8942`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- verify_assets.py
- GameSessionTests
- .drawPlay
- Fisherman
- com.badlogic.gdx.math.Vector3
- .startDay
- Boat
- Hazard
- .scenarioResetDoesNotRetainSessionState
- pipeline.py
- New Boat Integration: Regression Scope and Investigation Plan
- DebugTelemetry
- FifthTideGame
- Ocean
- WaveHazard
- Action
- .startPracticeDay
- WorldRenderer
- .buyUpgrade
- .findInteraction
- package_codex.py
- SpectralTransform
- DebugEvidence
- ModelValidationTests
- test_pipeline.py
- FifthTideGame.java
- json
- HazardContext
- Fifth Tide Boat and Fishing Integration — Implementer Handoff
- SharkHazard
- build_boat.py
- build_studies.py
- .dispose
- input-smoke-x11.py
- .phase
- Species
- .leakBehavior
- HeatwaveHazard
- TyphoonHazard
- Boat editable-source handoff
- SpectralOcean
- WaterWake
- Fifth Tide — moderate marine material studies
- play.sh
- PROVENANCE.md
- MouseLookFilter
- .playDay
- generate_presentation_assets.py
- WorldRenderer.java
- originals/README.md
- WeatherPreview
- FishingLine
- math
- BoatRoof
- Dog
- .render
- FishingState
- .fatalHeatRetry
- DebugWorldOverlay.java
- FloodSurface
- BoatAsset.java
- WaterHazard
- 5. Implementation slices — one test/red/green cycle per checkbox
- Working bangka material sources and reproduction
- Phase
- Activity
- G3djProbe
- 2. Build the debug mode in vertical TDD slices
- OceanSpectrum
- DebugEvidence
- DebugModeIntegration
- CatchCrate
- FishingRod
- .load
- .pump

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 119 edges
2. `WorldRenderer` - 112 edges
3. `GameSessionTests` - 85 edges
4. `FifthTideGame` - 83 edges
5. `GameHud` - 35 edges
6. `Boat` - 33 edges
7. `SceneState` - 32 edges
8. `require()` - 23 edges
9. `Hazard` - 22 edges
10. `HazardContext` - 22 edges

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

## Communities (80 total, 44 thin omitted)

### Community 0 - "verify_assets.py"
Cohesion: 0.11
Nodes (13): inventory(), main(), sha(), checked(), inventory(), load(), main(), sha() (+5 more)

### Community 3 - "Fisherman"
Cohesion: 0.15
Nodes (6): Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 4 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.11
Nodes (9): DebugWorldOverlay, Segment, Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WindPaths (+1 more)

### Community 7 - "Hazard"
Cohesion: 0.14
Nodes (9): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+1 more)

### Community 8 - ".scenarioResetDoesNotRetainSessionState"
Cohesion: 0.05
Nodes (23): DebugClock, DebugController, Overlay, FISHING, SPATIAL, WATER, DebugScenario, CALM (+15 more)

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "New Boat Integration: Regression Scope and Investigation Plan"
Cohesion: 0.15
Nodes (12): 1. Establish a reproducible baseline, 2. Agree on gameplay and visual behavior, 3. Design a coherent spatial contract, 4. Design flooding after the baseline, 5. Implementation and verification, only after scope approval, Acceptance criteria to finalize with owner, Expanded boat-asset impact audit, Investigation and decision gates (+4 more)

### Community 12 - "FifthTideGame"
Cohesion: 0.10
Nodes (4): FifthTideGame, CastFrame, FishingButtons, HeldInputGate

### Community 15 - "Action"
Cohesion: 0.22
Nodes (9): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+1 more)

### Community 18 - ".buyUpgrade"
Cohesion: 0.11
Nodes (8): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer, Wallet

### Community 19 - ".findInteraction"
Cohesion: 0.07
Nodes (4): Read first, AudioDirector, InputAdapter, HazardView

### Community 20 - "package_codex.py"
Cohesion: 0.14
Nodes (7): coordinates(), download(), main(), collect_files(), main(), sha256(), RepositoryHygieneTests

### Community 22 - "DebugEvidence"
Cohesion: 0.09
Nodes (22): 0. Context, working-tree safety, and scope, 1. Baseline and test harness, 3. Integration tests and exact executable examples, 4. Documentation and final review, Automation protocol: file-based, bounded, explicit, CLI and safety, Confirmed historical use cases, Contract the implementation must satisfy (+14 more)

### Community 23 - "ModelValidationTests"
Cohesion: 0.09
Nodes (4): BlenderEndToEndTests, ModelValidationTests, SyntheticBlenderTests, triangle()

### Community 26 - "json"
Cohesion: 0.09
Nodes (10): main(), mesh_digest(), digest(), bake(), geometry_digest(), make_charts(), pack(), shade() (+2 more)

### Community 28 - "Fifth Tide Boat and Fishing Integration — Implementer Handoff"
Cohesion: 0.20
Nodes (10): 0. Mandate, context and non-negotiable safety, 1. Current source map — verify before relying on it, 2. Approved experience and explicit engineering defaults, 3. Investigation and baseline tasks — do these before choosing coordinates, 4. TDD discipline and exact isolated commands, 6. Risks and decision gates, Boat, water, hazards and dog, Fifth Tide Boat and Fishing Integration — Implementer Handoff (+2 more)

### Community 31 - "build_boat.py"
Cohesion: 0.19
Nodes (8): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes()

### Community 32 - "build_studies.py"
Cohesion: 0.15
Nodes (12): apply(), bamboo_piece(), box(), curve(), cylinder(), light(), material(), mathnode() (+4 more)

### Community 35 - ".dispose"
Cohesion: 0.08
Nodes (4): BoatRenderCheck, HullWaterRenderChecks, WaterDetailChecks, WaterRenderChecks

### Community 36 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 37 - ".phase"
Cohesion: 0.20
Nodes (3): FamilyDay, FamilyState, Dawn

### Community 38 - "Species"
Cohesion: 0.14
Nodes (8): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER

### Community 42 - "Boat editable-source handoff"
Cohesion: 0.22
Nodes (8): Actual Blender verification, Boat editable-source handoff, Bounded scope and limitations, Coordinates and dimensions, Re-run without overwriting the working source, Resolved 169 versus 184 discrepancy, Source retention and provenance, What to open

### Community 43 - "SpectralOcean"
Cohesion: 0.07
Nodes (5): OceanMaterial, SpectralOcean, WaterBreakers, WaterCaustics, WaterCoast

### Community 45 - "Fifth Tide — moderate marine material studies"
Cohesion: 0.25
Nodes (7): Actual renders, Exact reproduction commands, Fifth Tide — moderate marine material studies, File inventory, Open the deliverable, Provenance and limitations, Verification and scope

### Community 52 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

### Community 53 - "WorldRenderer.java"
Cohesion: 0.07
Nodes (3): FishView, BoatMaterialsGpuChecks, FishingCastRenderChecks

### Community 57 - "math"
Cohesion: 0.25
Nodes (8): bounds(), custom_properties(), digest_mesh(), main(), object_record(), scalar_properties(), snapshot(), main()

### Community 60 - ".render"
Cohesion: 0.08
Nodes (10): BucketCycle, HullWaterMotion, LeakVisual, SceneState, SharkVisual, Diagnostics, RodFlex, WaterSample (+2 more)

### Community 61 - "FishingState"
Cohesion: 0.17
Nodes (10): Task 2.7 — Record the actual render and interaction state, FishingState, APPROACH, BITE, CASTING, CHARGING, HOOKED, NONE (+2 more)

### Community 67 - "5. Implementation slices — one test/red/green cycle per checkbox"
Cohesion: 0.33
Nodes (6): 5. Implementation slices — one test/red/green cycle per checkbox, A. Spatial contract, B. Fish entities and casting, C. Bantay retirement and wave integration, D. Flooding and environment, E. Campaign, documentation and delivery

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Existing model provenance is NOT cleared by the texture licence, Included third-party texture, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 70 - "Activity"
Cohesion: 0.40
Nodes (5): Activity, APPROACHING, BITING, HOOKED, SWIMMING

### Community 72 - "2. Build the debug mode in vertical TDD slices"
Cohesion: 0.18
Nodes (11): 2. Build the debug mode in vertical TDD slices, Task 2.10 — Bundle same-frame screenshot, state and best-effort failure, Task 2.11 — Execute the script to completion through the real render loop, Task 2.1 — Parse flags without initializing the graphics backend, Task 2.2 — Enforce isolated ephemeral practice sessions, Task 2.3 — Parse the bounded JSON script, Task 2.4 — Share command actions and scenario reset, Task 2.5 — Freeze and fixed-step the actual game (+3 more)

### Community 81 - ".load"
Cohesion: 0.12
Nodes (4): Fish, Settlement, Selection, SettlementPlanner

## Knowledge Gaps
- **59 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+54 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 357 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **44 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `.drawPlay`, `.renderFrame`, `com.badlogic.gdx.math.Vector3`, `Phase`, `Species`, `Fisherman`, `.scenarioResetDoesNotRetainSessionState`, `DebugEvidence`, `DebugTelemetry`, `Action`, `.load`, `MouseLookFilter`, `.findInteraction`, `.playDay`, `FifthTideGame.java`, `.render`, `FishingState`?**
  _High betweenness centrality (0.284) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `GameSessionTests` (e.g. with `1. Current source map — verify before relying on it` and `Read first`) actually correct?**
  _`GameSessionTests` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _59 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `verify_assets.py` be split into smaller, more focused modules?**
  _Cohesion score 0.10795454545454546 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `.playDay` to `GameSessionTests`, `.drawPlay`, `.startDay`, `Boat`, `Hazard`, `.scenarioResetDoesNotRetainSessionState`, `FifthTideGame`, `Ocean`, `.startPracticeDay`, `.buyUpgrade`, `.findInteraction`, `HazardContext`, `list`, `.renderFrame`, `.phase`, `FishingLine`, `.fatalHeatRetry`, `Phase`, `FishingRod`, `.load`?**
  _High betweenness centrality (0.175) - this node is a cross-community bridge._
- **Should `.drawPlay` be split into smaller, more focused modules?**
  _Cohesion score 0.1310344827586207 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `.render` to `.dispose`, `com.badlogic.gdx.math.Vector3`, `SpectralOcean`, `FifthTideGame`, `WaterWake`, `WorldRenderer`, `.findInteraction`, `WorldRenderer.java`, `WeatherPreview`, `FifthTideGame.java`?**
  _High betweenness centrality (0.138) - this node is a cross-community bridge._