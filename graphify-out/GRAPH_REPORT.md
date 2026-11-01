# Graph Report - fishing-game  (2026-11-01)

## Corpus Check
- 119 files · ~218,526 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 44 file(s) not represented in the graph (top: .log 11, .frag 5, .vert 5)

## Summary
- 1232 nodes · 3801 edges · 62 communities (30 shown, 32 thin omitted)
- Extraction: 72% EXTRACTED · 28% INFERRED · 0% AMBIGUOUS · INFERRED: 1048 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `b16542eb`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- json
- GameSession
- FifthTideGame
- Fisherman
- com.badlogic.gdx.math.Vector3
- Species
- Boat
- Hazard
- GameSessionTests
- pipeline.py
- .phase
- .render
- BlenderEndToEndTests
- .walletRules
- .resolved
- WorldRenderer
- .buyUpgrade
- com.badlogic.gdx.graphics.glutils.ShaderProgram
- hashlib
- SpectralTransform
- .dispose
- ModelValidationTests
- test_pipeline.py
- FifthTideGame.java
- pathlib
- HazardContext
- Action
- G3djProbe.java
- .sharkBehavior
- build_boat.py
- build_studies.py
- math
- CatchCrate
- Fish
- input-smoke-x11.py
- FifthTideGame.java
- LeakHazard
- Phase
- HeatwaveHazard
- TyphoonHazard
- Boat editable-source handoff
- SpectralOcean
- WaterWake
- Fifth Tide — moderate marine material studies
- play.sh
- PROVENANCE.md
- FishingRod
- AudioDirector
- generate_presentation_assets.py
- OceanSpectrum
- originals/README.md
- WeatherPreview
- Minigame
- MouseLookFilter
- FishingState
- BilgePump
- CheckedRunnable
- WaterHazard

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 133 edges
2. `WorldRenderer` - 98 edges
3. `GameSessionTests` - 82 edges
4. `FifthTideGame` - 75 edges
5. `GameHud` - 35 edges
6. `Boat` - 30 edges
7. `SceneState` - 27 edges
8. `Species` - 24 edges
9. `HazardContext` - 24 edges
10. `require()` - 23 edges

## Surprising Connections (you probably didn't know these)
- `rope_path()` --indirect_call--> `rope()`  [INFERRED]
  assets/source/material-studies/build_studies.py → assets/source/boat/originals/build_boat.py
- `FifthTideGame` --references--> `AudioDirector`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/AudioDirector.java
- `FifthTideGame` --references--> `HeldInputGate`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/input/HeldInputGate.java
- `FifthTideGame` --references--> `MouseLookFilter`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/input/MouseLookFilter.java
- `FifthTideGame` --references--> `Fish`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/model/Fish.java

## Import Cycles
- None detected.

## Communities (62 total, 32 thin omitted)

### Community 0 - "json"
Cohesion: 0.19
Nodes (11): inventory(), main(), sha(), checked(), inventory(), load(), main(), sha() (+3 more)

### Community 1 - "GameSession"
Cohesion: 0.08
Nodes (3): DayConfig, GameSession, Spot

### Community 2 - "FifthTideGame"
Cohesion: 0.06
Nodes (6): FifthTideGame, InputAdapter, FishingButtons, Frame, Dog, GameHud

### Community 3 - "Fisherman"
Cohesion: 0.07
Nodes (9): Fisherman, HeatStatus, StatusEffect, Tool, BUCKET, HAMMER, ROD, SPEAR (+1 more)

### Community 4 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.09
Nodes (7): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WindPaths, WeatherChecks

### Community 5 - "Species"
Cohesion: 0.15
Nodes (8): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER

### Community 6 - "Boat"
Cohesion: 0.12
Nodes (3): Boat, BoatRoof, Hull

### Community 7 - "Hazard"
Cohesion: 0.12
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - ".phase"
Cohesion: 0.16
Nodes (3): FamilyDay, FamilyState, Dawn

### Community 11 - ".render"
Cohesion: 0.13
Nodes (4): LeakVisual, SceneState, SharkVisual, SpotVisual

### Community 17 - "WorldRenderer"
Cohesion: 0.16
Nodes (4): RodFlex, Shapes, WorldRenderer, WaterDetailChecks

### Community 18 - ".buyUpgrade"
Cohesion: 0.15
Nodes (7): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer

### Community 19 - "com.badlogic.gdx.graphics.glutils.ShaderProgram"
Cohesion: 0.13
Nodes (3): OceanMaterial, WaterBreakers, WaterCaustics

### Community 20 - "hashlib"
Cohesion: 0.13
Nodes (7): coordinates(), download(), main(), collect_files(), main(), sha256(), RepositoryHygieneTests

### Community 22 - ".dispose"
Cohesion: 0.10
Nodes (3): BoatRenderCheck, FishingCastRenderChecks, WaterRenderChecks

### Community 24 - "test_pipeline.py"
Cohesion: 0.09
Nodes (4): FullRigBoatTests, BundleSafetyTests, main(), GraphifyLauncherTests

### Community 28 - "Action"
Cohesion: 0.20
Nodes (10): Action, CRATE, FISH, GEAR, NONE, PATCH, PET, PUMP (+2 more)

### Community 29 - "G3djProbe.java"
Cohesion: 0.10
Nodes (3): BoatAsset, BoatAssetChecks, G3djProbe

### Community 31 - "build_boat.py"
Cohesion: 0.16
Nodes (10): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+2 more)

### Community 32 - "build_studies.py"
Cohesion: 0.15
Nodes (11): apply(), bamboo_piece(), box(), cylinder(), light(), material(), mathnode(), mesh_digest() (+3 more)

### Community 33 - "math"
Cohesion: 0.25
Nodes (8): bounds(), custom_properties(), digest_mesh(), main(), object_record(), scalar_properties(), snapshot(), main()

### Community 35 - "Fish"
Cohesion: 0.19
Nodes (4): Fish, Settlement, Selection, SettlementPlanner

### Community 36 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 39 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 42 - "Boat editable-source handoff"
Cohesion: 0.22
Nodes (8): Actual Blender verification, Boat editable-source handoff, Bounded scope and limitations, Coordinates and dimensions, Re-run without overwriting the working source, Resolved 169 versus 184 discrepancy, Source retention and provenance, What to open

### Community 45 - "Fifth Tide — moderate marine material studies"
Cohesion: 0.25
Nodes (7): Actual renders, Exact reproduction commands, Fifth Tide — moderate marine material studies, File inventory, Open the deliverable, Provenance and limitations, Verification and scope

### Community 52 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

### Community 56 - "Minigame"
Cohesion: 0.22
Nodes (8): Minigame, ALTERNATE, HOLD, MASH, RANDOM_KEY, RHYTHM, TAP, TIMING

### Community 58 - "FishingState"
Cohesion: 0.29
Nodes (5): FishingState, NONE, STRIKE, WAITING, FishingView

## Knowledge Gaps
- **48 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+43 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 271 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **32 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `GameSession`, `Fish`, `com.badlogic.gdx.math.Vector3`, `FifthTideGame.java`, `Species`, `Hazard`, `Phase`, `Fisherman`, `.render`, `.playDay`, `WorldRenderer`, `AudioDirector`, `FifthTideGame.java`, `FishingState`, `Action`, `MouseLookFilter`?**
  _High betweenness centrality (0.357) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _48 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `GameSession` be split into smaller, more focused modules?**
  _Cohesion score 0.08395989974937343 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `FifthTideGame`, `Fish`, `Fisherman`, `FifthTideGame.java`, `Boat`, `Species`, `GameSessionTests`, `Phase`, `.phase`, `Hazard`, `.walletRules`, `.playDay`, `FishingRod`, `.buyUpgrade`, `FishingState`, `HazardContext`?**
  _High betweenness centrality (0.283) - this node is a cross-community bridge._
- **Should `FifthTideGame` be split into smaller, more focused modules?**
  _Cohesion score 0.05555555555555555 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `FifthTideGame`, `com.badlogic.gdx.math.Vector3`, `.render`, `SpectralOcean`, `WaterWake`, `WorldRenderer.java`, `com.badlogic.gdx.graphics.glutils.ShaderProgram`, `.dispose`, `WeatherPreview`, `FifthTideGame.java`?**
  _High betweenness centrality (0.161) - this node is a cross-community bridge._
- **Should `Fisherman` be split into smaller, more focused modules?**
  _Cohesion score 0.06504065040650407 - nodes in this community are weakly interconnected._