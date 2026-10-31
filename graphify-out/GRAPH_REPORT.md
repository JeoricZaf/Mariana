# Graph Report - fishing-game  (2026-11-01)

## Corpus Check
- 107 files · ~214,585 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 34 file(s) not represented in the graph (top: .log 11, .blend 4, .fnt 3)

## Summary
- 1120 nodes · 3521 edges · 53 communities (24 shown, 29 thin omitted)
- Extraction: 71% EXTRACTED · 29% INFERRED · 0% AMBIGUOUS · INFERRED: 1008 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `2d50cfb1`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- WorldRenderer
- FifthTideGame
- Dog
- com.badlogic.gdx.math.Vector3
- Species
- .pump
- Hazard
- BoatRoof
- pipeline.py
- GameSession
- Tool
- BlenderEndToEndTests
- .resolved
- .updateStep
- .startFishing
- WorldRenderer
- .buyUpgrade
- com.badlogic.gdx.graphics.Mesh
- fetch-dependencies.py
- Boat
- FishingCastRenderChecks
- ModelValidationTests
- test_pipeline.py
- FifthTideGame.java
- json
- HazardContext
- Action
- G3djProbe.java
- .sharkBehavior
- build_boat.py
- build_studies.py
- math
- .componentUpgrades
- SharkVisual
- input-smoke-x11.py
- generate_presentation_assets.py
- LeakHazard
- Phase
- HeatwaveHazard
- TyphoonHazard
- Boat editable-source handoff
- WeatherPreview
- SpotVisual
- Fifth Tide — moderate marine material studies
- play.sh
- PROVENANCE.md
- OceanSwell
- originals/README.md
- RepositoryHygieneTests

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 133 edges
2. `WorldRenderer` - 88 edges
3. `GameSessionTests` - 81 edges
4. `FifthTideGame` - 74 edges
5. `GameHud` - 35 edges
6. `Boat` - 30 edges
7. `Species` - 24 edges
8. `HazardContext` - 24 edges
9. `require()` - 23 edges
10. `Hazard` - 22 edges

## Surprising Connections (you probably didn't know these)
- `rope_path()` --indirect_call--> `rope()`  [INFERRED]
  assets/source/material-studies/build_studies.py → assets/source/boat/originals/build_boat.py
- `FifthTideGame` --references--> `FishingButtons`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/input/FishingButtons.java
- `FifthTideGame` --references--> `Frame`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/input/FishingButtons.java
- `FifthTideGame` --references--> `Fish`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/model/Fish.java
- `FifthTideGame` --references--> `Species`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/model/Fish.java

## Import Cycles
- None detected.

## Communities (53 total, 29 thin omitted)

### Community 1 - "WorldRenderer"
Cohesion: 0.22
Nodes (3): LeakVisual, SceneState, WorldRenderer

### Community 2 - "FifthTideGame"
Cohesion: 0.06
Nodes (6): AudioDirector, FifthTideGame, InputAdapter, HeldInputGate, MouseLookFilter, GameHud

### Community 4 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.06
Nodes (10): FishingButtons, Frame, DayConfig, Index, Placed, Triangle, TriangleOps, WeatherSurfaces (+2 more)

### Community 5 - "Species"
Cohesion: 0.05
Nodes (25): Fish, Minigame, ALTERNATE, HOLD, MASH, RANDOM_KEY, RHYTHM, TAP (+17 more)

### Community 7 - "Hazard"
Cohesion: 0.12
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "GameSession"
Cohesion: 0.05
Nodes (9): FamilyDay, FamilyState, Dawn, GameSession, Settlement, SpotView, Wallet, CheckedRunnable (+1 more)

### Community 11 - "Tool"
Cohesion: 0.15
Nodes (6): Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 18 - ".buyUpgrade"
Cohesion: 0.14
Nodes (7): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer

### Community 20 - "fetch-dependencies.py"
Cohesion: 0.32
Nodes (3): coordinates(), download(), main()

### Community 21 - "Boat"
Cohesion: 0.12
Nodes (3): Boat, BoatRoof, Hull

### Community 24 - "test_pipeline.py"
Cohesion: 0.09
Nodes (7): FullRigBoatTests, BundleSafetyTests, compile_java(), main(), manifest_line(), main(), GraphifyLauncherTests

### Community 26 - "json"
Cohesion: 0.10
Nodes (13): main(), inventory(), main(), sha(), checked(), inventory(), load(), main() (+5 more)

### Community 28 - "Action"
Cohesion: 0.20
Nodes (10): Action, CRATE, FISH, GEAR, NONE, PATCH, PET, PUMP (+2 more)

### Community 29 - "G3djProbe.java"
Cohesion: 0.10
Nodes (3): BoatAsset, BoatAssetChecks, G3djProbe

### Community 31 - "build_boat.py"
Cohesion: 0.19
Nodes (8): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes()

### Community 32 - "build_studies.py"
Cohesion: 0.14
Nodes (13): apply(), bamboo_piece(), box(), curve(), cylinder(), light(), material(), mathnode() (+5 more)

### Community 33 - "math"
Cohesion: 0.19
Nodes (8): bounds(), custom_properties(), digest_mesh(), main(), object_record(), scalar_properties(), snapshot(), main()

### Community 34 - ".componentUpgrades"
Cohesion: 0.12
Nodes (3): CatchCrate, CrateHazard, FishingRod

### Community 36 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 37 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

### Community 39 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 42 - "Boat editable-source handoff"
Cohesion: 0.22
Nodes (8): Actual Blender verification, Boat editable-source handoff, Bounded scope and limitations, Coordinates and dimensions, Re-run without overwriting the working source, Resolved 169 versus 184 discrepancy, Source retention and provenance, What to open

### Community 45 - "Fifth Tide — moderate marine material studies"
Cohesion: 0.25
Nodes (7): Actual renders, Exact reproduction commands, Fifth Tide — moderate marine material studies, File inventory, Open the deliverable, Provenance and limitations, Verification and scope

## Knowledge Gaps
- **48 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+43 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 249 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **29 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `WorldRenderer`, `com.badlogic.gdx.math.Vector3`, `Species`, `Hazard`, `Phase`, `GameSession`, `Tool`, `FishingCastRenderChecks`, `FifthTideGame.java`, `Action`?**
  _High betweenness centrality (0.357) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _48 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `WorldRenderer.java` be split into smaller, more focused modules?**
  _Cohesion score 0.10526315789473684 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `FifthTideGame`, `Dog`, `com.badlogic.gdx.math.Vector3`, `Species`, `.componentUpgrades`, `Phase`, `Hazard`, `.updateStep`, `.startFishing`, `Boat`, `HazardContext`?**
  _High betweenness centrality (0.325) - this node is a cross-community bridge._
- **Should `FifthTideGame` be split into smaller, more focused modules?**
  _Cohesion score 0.05832467982000692 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `WorldRenderer.java`, `FifthTideGame`, `com.badlogic.gdx.math.Vector3`, `WeatherPreview`, `com.badlogic.gdx.graphics.g3d.ModelInstance`, `WorldRenderer`, `com.badlogic.gdx.graphics.Mesh`, `FishingCastRenderChecks`, `FifthTideGame.java`?**
  _High betweenness centrality (0.098) - this node is a cross-community bridge._
- **Should `com.badlogic.gdx.math.Vector3` be split into smaller, more focused modules?**
  _Cohesion score 0.061175666438824335 - nodes in this community are weakly interconnected._