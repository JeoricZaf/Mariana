# Graph Report - fishing-game  (2026-11-01)

## Corpus Check
- 126 files · ~654,655 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 44 file(s) not represented in the graph (top: .log 11, .frag 5, .vert 5)

## Summary
- 1274 nodes · 3695 edges · 65 communities (27 shown, 38 thin omitted)
- Extraction: 73% EXTRACTED · 27% INFERRED · 0% AMBIGUOUS · INFERRED: 981 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `9474dec7`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- verify_assets.py
- GameSessionTests
- FifthTideGame
- Fisherman
- com.badlogic.gdx.math.Vector3
- BlenderEndToEndTests
- Boat
- Hazard
- FamilyState
- pipeline.py
- New Boat Integration: Regression Scope and Investigation Plan
- .render
- .dispose
- WaveHazard
- Action
- GameSession
- WorldRenderer
- .buyUpgrade
- com.badlogic.gdx.graphics.glutils.ShaderProgram
- package_codex.py
- SpectralTransform
- fetch-dependencies.py
- ModelValidationTests
- test_pipeline.py
- FifthTideGame.java
- pathlib
- HazardContext
- Fifth Tide Boat and Fishing Integration — Implementer Handoff
- G3djProbe.java
- SharkHazard
- build_boat.py
- build_studies.py
- .pump
- CatchCrate
- SettlementPlanner.java
- input-smoke-x11.py
- .phase
- LeakHazard
- OceanSpectrum
- HeatwaveHazard
- TyphoonHazard
- Boat editable-source handoff
- SpectralOcean
- WaterWake
- Fifth Tide — moderate marine material studies
- play.sh
- PROVENANCE.md
- FishingButtons
- generate_presentation_assets.py
- originals/README.md
- WeatherPreview
- Species
- Wallet
- G3djProbe
- Dog
- SKILL.md
- HeldInputGate
- BoatDeck
- MouseLookFilter
- WaterHazard

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 113 edges
2. `WorldRenderer` - 99 edges
3. `GameSessionTests` - 81 edges
4. `FifthTideGame` - 72 edges
5. `GameHud` - 35 edges
6. `Boat` - 33 edges
7. `SceneState` - 27 edges
8. `require()` - 23 edges
9. `Hazard` - 22 edges
10. `HazardContext` - 22 edges

## Surprising Connections (you probably didn't know these)
- `4. Design flooding after the baseline` --references--> `Boat`  [INFERRED]
  .hermes/plans/2026-11-01_133855-boat-integration-regression-scope.md → src/main/java/com/fifthtide/model/Boat.java
- `4. Design flooding after the baseline` --references--> `SceneState`  [INFERRED]
  .hermes/plans/2026-11-01_133855-boat-integration-regression-scope.md → src/main/java/com/fifthtide/render/SceneState.java
- `1. Current source map — verify before relying on it` --references--> `GameSessionTests`  [INFERRED]
  .hermes/plans/2026-11-01_150016-boat-fishing-integration-implementer-handoff.md → src/test/java/com/fifthtide/model/GameSessionTests.java
- `4. TDD discipline and exact isolated commands` --references--> `FishingCastRenderChecks`  [INFERRED]
  .hermes/plans/2026-11-01_150016-boat-fishing-integration-implementer-handoff.md → src/test/java/com/fifthtide/render/FishingCastRenderChecks.java
- `1. Current source map — verify before relying on it` --references--> `BoatAssetChecks`  [INFERRED]
  .hermes/plans/2026-11-01_150016-boat-fishing-integration-implementer-handoff.md → src/test/java/com/fifthtide/render/BoatAssetChecks.java

## Import Cycles
- None detected.

## Communities (65 total, 38 thin omitted)

### Community 0 - "verify_assets.py"
Cohesion: 0.23
Nodes (8): inventory(), main(), sha(), checked(), inventory(), load(), main(), sha()

### Community 2 - "FifthTideGame"
Cohesion: 0.06
Nodes (10): AudioDirector, FifthTideGame, Phase, DAY_END, FAILED, PLAYING, SHOP, STORY (+2 more)

### Community 3 - "Fisherman"
Cohesion: 0.06
Nodes (9): Fisherman, HeatStatus, StatusEffect, Tool, BUCKET, HAMMER, ROD, SPEAR (+1 more)

### Community 4 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.15
Nodes (7): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WindPaths, WeatherChecks

### Community 6 - "Boat"
Cohesion: 0.11
Nodes (3): Boat, BoatRoof, Hull

### Community 7 - "Hazard"
Cohesion: 0.13
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 8 - "FamilyState"
Cohesion: 0.21
Nodes (3): FamilyDay, FamilyState, Dawn

### Community 9 - "pipeline.py"
Cohesion: 0.17
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "New Boat Integration: Regression Scope and Investigation Plan"
Cohesion: 0.15
Nodes (12): 1. Establish a reproducible baseline, 2. Agree on gameplay and visual behavior, 3. Design a coherent spatial contract, 4. Design flooding after the baseline, 5. Implementation and verification, only after scope approval, Acceptance criteria to finalize with owner, Expanded boat-asset impact audit, Investigation and decision gates (+4 more)

### Community 11 - ".render"
Cohesion: 0.13
Nodes (3): LeakVisual, SceneState, SharkVisual

### Community 13 - ".dispose"
Cohesion: 0.09
Nodes (3): BoatRenderCheck, WaterDetailChecks, WaterRenderChecks

### Community 15 - "Action"
Cohesion: 0.22
Nodes (9): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+1 more)

### Community 17 - "WorldRenderer"
Cohesion: 0.20
Nodes (3): RodFlex, Shapes, WorldRenderer

### Community 18 - ".buyUpgrade"
Cohesion: 0.14
Nodes (7): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer

### Community 20 - "package_codex.py"
Cohesion: 0.18
Nodes (4): collect_files(), main(), sha256(), RepositoryHygieneTests

### Community 22 - "fetch-dependencies.py"
Cohesion: 0.32
Nodes (3): coordinates(), download(), main()

### Community 24 - "test_pipeline.py"
Cohesion: 0.08
Nodes (6): FullRigBoatTests, BundleSafetyTests, compile_java(), main(), manifest_line(), GraphifyLauncherTests

### Community 25 - "FifthTideGame.java"
Cohesion: 0.10
Nodes (4): DesktopLauncher, FishView, FishingCastRenderChecks, OceanGpuChecks

### Community 26 - "pathlib"
Cohesion: 0.09
Nodes (7): bounds(), custom_properties(), digest_mesh(), main(), object_record(), scalar_properties(), snapshot()

### Community 28 - "Fifth Tide Boat and Fishing Integration — Implementer Handoff"
Cohesion: 0.10
Nodes (17): 0. Mandate, context and non-negotiable safety, 1. Current source map — verify before relying on it, 2. Approved experience and explicit engineering defaults, 3. Investigation and baseline tasks — do these before choosing coordinates, 4. TDD discipline and exact isolated commands, 5. Implementation slices — one test/red/green cycle per checkbox, 6. Risks and decision gates, A. Spatial contract (+9 more)

### Community 31 - "build_boat.py"
Cohesion: 0.16
Nodes (10): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+2 more)

### Community 32 - "build_studies.py"
Cohesion: 0.15
Nodes (10): apply(), bamboo_piece(), box(), cylinder(), light(), material(), mathnode(), node() (+2 more)

### Community 36 - "input-smoke-x11.py"
Cohesion: 0.29
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 42 - "Boat editable-source handoff"
Cohesion: 0.22
Nodes (8): Actual Blender verification, Boat editable-source handoff, Bounded scope and limitations, Coordinates and dimensions, Re-run without overwriting the working source, Resolved 169 versus 184 discrepancy, Source retention and provenance, What to open

### Community 43 - "SpectralOcean"
Cohesion: 0.11
Nodes (3): SpectralOcean, WaterBreakers, WaterCoast

### Community 45 - "Fifth Tide — moderate marine material studies"
Cohesion: 0.25
Nodes (7): Actual renders, Exact reproduction commands, Fifth Tide — moderate marine material studies, File inventory, Open the deliverable, Provenance and limitations, Verification and scope

### Community 56 - "Species"
Cohesion: 0.05
Nodes (27): Fish, Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL (+19 more)

## Knowledge Gaps
- **84 isolated node(s):** `play.sh script`, `NONE`, `FISH`, `PATCH`, `PUMP` (+79 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 319 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **38 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `MouseLookFilter`, `Fisherman`, `com.badlogic.gdx.math.Vector3`, `Hazard`, `.render`, `Action`, `GameSession`, `WorldRenderer`, `FishingButtons`, `.render`, `Species`, `FifthTideGame.java`, `HeldInputGate`, `BoatDeck`?**
  _High betweenness centrality (0.250) - this node is a cross-community bridge._
- **Why does `GameSession` connect `GameSession` to `GameSessionTests`, `FifthTideGame`, `Fisherman`, `.phase`, `Boat`, `Hazard`, `FamilyState`, `GameSession.java`, `.render`, `Species`, `Wallet`, `HazardContext`?**
  _High betweenness centrality (0.238) - this node is a cross-community bridge._
- **Why does `WorldRenderer` connect `WorldRenderer` to `FifthTideGame`, `com.badlogic.gdx.math.Vector3`, `.render`, `SpectralOcean`, `WaterWake`, `.dispose`, `com.badlogic.gdx.graphics.glutils.ShaderProgram`, `WorldRenderer.java`, `WeatherPreview`, `FifthTideGame.java`?**
  _High betweenness centrality (0.174) - this node is a cross-community bridge._
- **What connects `play.sh script`, `NONE`, `FISH` to the rest of the system?**
  _84 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `GameSessionTests` be split into smaller, more focused modules?**
  _Cohesion score 0.12395929694727105 - nodes in this community are weakly interconnected._
- **Should `FifthTideGame` be split into smaller, more focused modules?**
  _Cohesion score 0.06497849976110846 - nodes in this community are weakly interconnected._
- **Should `Fisherman` be split into smaller, more focused modules?**
  _Cohesion score 0.05708245243128964 - nodes in this community are weakly interconnected._