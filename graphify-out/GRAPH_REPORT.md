# Graph Report - fishing-game  (2026-11-01)

## Corpus Check
- 150 files · ~251,197 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 45 file(s) not represented in the graph (top: .log 11, .vert 6, .frag 5)

## Summary
- 1547 nodes · 4582 edges · 80 communities (34 shown, 46 thin omitted)
- Extraction: 74% EXTRACTED · 26% INFERRED · 0% AMBIGUOUS · INFERRED: 1210 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `857b917d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- verify_assets.py
- GameSessionTests
- FifthTideGame
- Tool
- com.badlogic.gdx.math.Vector3
- Fisherman
- Boat
- Hazard
- .scenarioResetDoesNotRetainSessionState
- pipeline.py
- New Boat Integration: Regression Scope and Investigation Plan
- DebugTelemetry
- .reset
- com.badlogic.gdx.graphics.glutils.ShaderProgram
- WaveHazard
- Action
- .easierEconomy
- .render
- UpgradeId
- SpectralOcean
- package_codex.py
- SpectralTransform
- 2. Build the debug mode in vertical TDD slices
- ModelValidationTests
- test_pipeline.py
- com.badlogic.gdx.ApplicationAdapter
- GameHud
- HazardContext
- Fifth Tide Boat and Fishing Integration — Implementer Handoff
- G3djProbe.java
- SharkHazard
- build_boat.py
- build_studies.py
- .parse
- FishingCastRenderChecks.java
- input-smoke-x11.py
- .phase
- .renderFrame
- LeakHazard
- HeatwaveHazard
- TyphoonHazard
- Boat editable-source handoff
- WaterCoast
- WaterWake
- Fifth Tide — moderate marine material studies
- play.sh
- PROVENANCE.md
- generate_presentation_assets.py
- WorldRenderer.java
- originals/README.md
- WeatherPreview
- Species
- json
- BoatRoof
- Dog
- WorldRenderer
- .dispose
- DebugWorldOverlay.java
- fetch-dependencies.py
- OceanMaterial
- WaterDetailChecks
- .resize
- Working bangka material sources and reproduction
- Phase
- DebugRenderChecks
- inspect_blender.py
- AudioDirector
- FloodSurface
- WaterHazard
- DebugEvidence
- DebugModeIntegration
- CatchCrate
- DesktopLauncher.java
- GameSession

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

## Communities (80 total, 46 thin omitted)

### Community 0 - "verify_assets.py"
Cohesion: 0.14
Nodes (14): inventory(), main(), sha(), checked(), inventory(), load(), main(), sha() (+6 more)

### Community 1 - "GameSessionTests"
Cohesion: 0.13
Nodes (4): Selection, SettlementPlanner, CheckedRunnable, GameSessionTests

### Community 2 - "FifthTideGame"
Cohesion: 0.11
Nodes (6): Read first, FifthTideGame, InputAdapter, CastFrame, FishingButtons, HeldInputGate

### Community 3 - "Tool"
Cohesion: 0.16
Nodes (6): Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 4 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.08
Nodes (10): DebugWorldOverlay, Segment, Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WindPaths (+2 more)

### Community 6 - "Boat"
Cohesion: 0.09
Nodes (4): BilgePump, Boat, BoatRoof, Hull

### Community 7 - "Hazard"
Cohesion: 0.13
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "New Boat Integration: Regression Scope and Investigation Plan"
Cohesion: 0.15
Nodes (12): 1. Establish a reproducible baseline, 2. Agree on gameplay and visual behavior, 3. Design a coherent spatial contract, 4. Design flooding after the baseline, 5. Implementation and verification, only after scope approval, Acceptance criteria to finalize with owner, Expanded boat-asset impact audit, Investigation and decision gates (+4 more)

### Community 12 - ".reset"
Cohesion: 0.14
Nodes (9): DebugController, Overlay, FISHING, SPATIAL, WATER, DebugScenario, CALM, FISHING (+1 more)

### Community 15 - "Action"
Cohesion: 0.22
Nodes (9): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+1 more)

### Community 17 - ".render"
Cohesion: 0.11
Nodes (5): BucketCycle, HullWaterMotion, LeakVisual, SceneState, SharkVisual

### Community 18 - "UpgradeId"
Cohesion: 0.14
Nodes (7): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer

### Community 22 - "2. Build the debug mode in vertical TDD slices"
Cohesion: 0.06
Nodes (35): 0. Context, working-tree safety, and scope, 1. Baseline and test harness, 2. Build the debug mode in vertical TDD slices, 3. Integration tests and exact executable examples, 4. Documentation and final review, Automation protocol: file-based, bounded, explicit, CLI and safety, Confirmed historical use cases (+27 more)

### Community 23 - "ModelValidationTests"
Cohesion: 0.09
Nodes (4): BlenderEndToEndTests, ModelValidationTests, SyntheticBlenderTests, triangle()

### Community 24 - "test_pipeline.py"
Cohesion: 0.09
Nodes (4): FullRigBoatTests, BundleSafetyTests, main(), GraphifyLauncherTests

### Community 28 - "Fifth Tide Boat and Fishing Integration — Implementer Handoff"
Cohesion: 0.12
Nodes (16): 0. Mandate, context and non-negotiable safety, 1. Current source map — verify before relying on it, 2. Approved experience and explicit engineering defaults, 3. Investigation and baseline tasks — do these before choosing coordinates, 4. TDD discipline and exact isolated commands, 5. Implementation slices — one test/red/green cycle per checkbox, 6. Risks and decision gates, A. Spatial contract (+8 more)

### Community 31 - "build_boat.py"
Cohesion: 0.16
Nodes (10): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+2 more)

### Community 32 - "build_studies.py"
Cohesion: 0.16
Nodes (10): apply(), bamboo_piece(), box(), cylinder(), light(), material(), mathnode(), node() (+2 more)

### Community 34 - ".parse"
Cohesion: 0.15
Nodes (9): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript (+1 more)

### Community 36 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 37 - ".phase"
Cohesion: 0.17
Nodes (3): FamilyDay, FamilyState, Dawn

### Community 42 - "Boat editable-source handoff"
Cohesion: 0.22
Nodes (8): Actual Blender verification, Boat editable-source handoff, Bounded scope and limitations, Coordinates and dimensions, Re-run without overwriting the working source, Resolved 169 versus 184 discrepancy, Source retention and provenance, What to open

### Community 45 - "Fifth Tide — moderate marine material studies"
Cohesion: 0.25
Nodes (7): Actual renders, Exact reproduction commands, Fifth Tide — moderate marine material studies, File inventory, Open the deliverable, Provenance and limitations, Verification and scope

### Community 52 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

### Community 56 - "Species"
Cohesion: 0.06
Nodes (27): Task 2.7 — Record the actual render and interaction state, Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL (+19 more)

### Community 57 - "json"
Cohesion: 0.09
Nodes (11): main(), main(), mesh_digest(), digest(), bake(), geometry_digest(), make_charts(), pack() (+3 more)

### Community 60 - "WorldRenderer"
Cohesion: 0.15
Nodes (4): BoatAsset, RodFlex, Shapes, WorldRenderer

### Community 64 - "fetch-dependencies.py"
Cohesion: 0.32
Nodes (3): coordinates(), download(), main()

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Existing model provenance is NOT cleared by the texture licence, Included third-party texture, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 70 - "DebugRenderChecks"
Cohesion: 0.26
Nodes (3): Diagnostics, WaterSample, DebugRenderChecks

### Community 71 - "inspect_blender.py"
Cohesion: 0.36
Nodes (7): bounds(), custom_properties(), digest_mesh(), main(), object_record(), scalar_properties(), snapshot()

### Community 81 - "GameSession"
Cohesion: 0.10
Nodes (3): Fish, GameSession, Settlement

## Knowledge Gaps
- **59 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+54 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 358 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **46 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `Tool`, `com.badlogic.gdx.math.Vector3`, `Hazard`, `DebugTelemetry`, `.reset`, `Action`, `.render`, `2. Build the debug mode in vertical TDD slices`, `com.badlogic.gdx.ApplicationAdapter`, `GameHud`, `.parse`, `.phase`, `.renderFrame`, `.text`, `.playDay`, `Species`, `WorldRenderer`, `FifthTideGame.java`, `.resize`, `Phase`, `AudioDirector`, `DebugEvidence`, `GameSession`?**
  _High betweenness centrality (0.288) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `GameSessionTests` (e.g. with `1. Current source map — verify before relying on it` and `Read first`) actually correct?**
  _`GameSessionTests` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _59 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `verify_assets.py` be split into smaller, more focused modules?**
  _Cohesion score 0.14285714285714285 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `list`, `FifthTideGame`, `GameSessionTests`, `.phase`, `Boat`, `Fisherman`, `.scenarioResetDoesNotRetainSessionState`, `Phase`, `Hazard`, `.reset`, `.easierEconomy`, `.playDay`, `Species`, `HazardContext`?**
  _High betweenness centrality (0.178) - this node is a cross-community bridge._
- **Should `GameSessionTests` be split into smaller, more focused modules?**
  _Cohesion score 0.1253968253968254 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `OceanMaterial`, `FifthTideGame`, `.resize`, `com.badlogic.gdx.math.Vector3`, `FishingCastRenderChecks.java`, `DebugRenderChecks`, `WaterDetailChecks`, `WaterCoast`, `WaterWake`, `com.badlogic.gdx.graphics.glutils.ShaderProgram`, `.render`, `SpectralOcean`, `WorldRenderer.java`, `WeatherPreview`, `com.badlogic.gdx.ApplicationAdapter`, `FifthTideGame.java`, `.dispose`?**
  _High betweenness centrality (0.135) - this node is a cross-community bridge._