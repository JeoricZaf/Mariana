# Graph Report - fishing-game  (2026-10-29)

## Corpus Check
- 63 files · ~31,348 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 14 file(s) not represented in the graph (top: .fnt 3, .frag 3, .vert 3)

## Summary
- 899 nodes · 3017 edges · 38 communities (12 shown, 26 thin omitted)
- Extraction: 67% EXTRACTED · 33% INFERRED · 0% AMBIGUOUS · INFERRED: 1003 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `75289f08`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- GameSessionTests
- WorldRenderer
- FifthTideGame
- WindHazard
- com.badlogic.gdx.math.Vector3
- Species
- list
- Hazard
- GameSession
- .playDay
- .startFishing
- GameHud
- .resolved
- HeldInputGate
- WeatherPreview
- .buyUpgrade
- .updateScene
- input-smoke-x11.py
- Boat
- FishingCastRenderChecks.java
- .componentUpgrades
- .findInteraction
- FifthTideGame.java
- HazardContext
- Action
- StatusEffect
- .sharkBehavior
- LeakHazard
- Phase
- HeatwaveHazard
- TyphoonHazard
- BilgePump
- play.sh

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 133 edges
2. `WorldRenderer` - 87 edges
3. `GameSessionTests` - 81 edges
4. `FifthTideGame` - 74 edges
5. `GameHud` - 35 edges
6. `Boat` - 30 edges
7. `Species` - 24 edges
8. `HazardContext` - 24 edges
9. `Hazard` - 22 edges
10. `SceneState` - 20 edges

## Surprising Connections (you probably didn't know these)
- `FifthTideGame` --references--> `HeldInputGate`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/input/HeldInputGate.java
- `FifthTideGame` --references--> `Fish`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/model/Fish.java
- `FifthTideGame` --references--> `Species`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/model/Fish.java
- `FifthTideGame` --references--> `FishingState`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/model/FishingState.java
- `FifthTideGame` --references--> `GameSession`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/model/GameSession.java

## Import Cycles
- None detected.

## Communities (38 total, 26 thin omitted)

### Community 0 - "GameSessionTests"
Cohesion: 0.08
Nodes (7): FamilyDay, FamilyState, Dawn, SpotView, Wallet, CheckedRunnable, GameSessionTests

### Community 1 - "WorldRenderer"
Cohesion: 0.10
Nodes (8): OceanSwell, LeakVisual, SceneState, SharkVisual, SpotVisual, RodFlex, Shapes, WorldRenderer

### Community 2 - "FifthTideGame"
Cohesion: 0.07
Nodes (6): AudioDirector, FifthTideGame, InputAdapter, FishingButtons, Frame, MouseLookFilter

### Community 4 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.15
Nodes (7): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WindPaths, WeatherChecks

### Community 5 - "Species"
Cohesion: 0.05
Nodes (26): Fish, Minigame, ALTERNATE, HOLD, MASH, RANDOM_KEY, RHYTHM, TAP (+18 more)

### Community 7 - "Hazard"
Cohesion: 0.13
Nodes (9): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+1 more)

### Community 11 - ".startFishing"
Cohesion: 0.14
Nodes (6): Fisherman, Tool, BUCKET, HAMMER, ROD, SPEAR

### Community 18 - ".buyUpgrade"
Cohesion: 0.13
Nodes (7): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer

### Community 20 - "input-smoke-x11.py"
Cohesion: 0.05
Nodes (21): compile_java(), main(), manifest_line(), coordinates(), download(), main(), generate_creak(), noise_loop() (+13 more)

### Community 21 - "Boat"
Cohesion: 0.09
Nodes (4): Boat, BoatRoof, CatchCrate, Hull

### Community 28 - "Action"
Cohesion: 0.20
Nodes (10): Action, CRATE, FISH, GEAR, NONE, PATCH, PET, PUMP (+2 more)

### Community 39 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

## Knowledge Gaps
- **48 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+43 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 168 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **26 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `GameSession` connect `GameSession` to `GameSessionTests`, `FifthTideGame`, `Species`, `Phase`, `GameSession.java`, `Hazard`, `.playDay`, `.startFishing`, `.updateStep`, `.buyUpgrade`, `.updateScene`, `Boat`, `.componentUpgrades`, `.findInteraction`, `HazardContext`?**
  _High betweenness centrality (0.315) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _48 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `GameSessionTests` be split into smaller, more focused modules?**
  _Cohesion score 0.08135382704548984 - nodes in this community are weakly interconnected._
- **Why does `FifthTideGame` connect `FifthTideGame` to `WorldRenderer`, `com.badlogic.gdx.math.Vector3`, `Species`, `Phase`, `GameSession`, `.playDay`, `.startFishing`, `GameHud`, `HeldInputGate`, `.updateScene`, `FishingCastRenderChecks.java`, `.findInteraction`, `FifthTideGame.java`, `Action`?**
  _High betweenness centrality (0.308) - this node is a cross-community bridge._
- **Should `WorldRenderer` be split into smaller, more focused modules?**
  _Cohesion score 0.09908069458631256 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `FifthTideGame`, `com.badlogic.gdx.math.Vector3`, `GameHud`, `WorldRenderer.java`, `WeatherPreview`, `FishingCastRenderChecks.java`, `FifthTideGame.java`?**
  _High betweenness centrality (0.152) - this node is a cross-community bridge._
- **Should `FifthTideGame` be split into smaller, more focused modules?**
  _Cohesion score 0.07106227106227106 - nodes in this community are weakly interconnected._