# Graph Report - opengl  (2026-11-04)

## Corpus Check
- 165 files · ~82,157 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 71 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 10)

## Summary
- 1959 nodes · 5803 edges · 99 communities (39 shown, 60 thin omitted)
- Extraction: 76% EXTRACTED · 24% INFERRED · 0% AMBIGUOUS · INFERRED: 1406 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `957275b4`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- .renderFrame
- GameSession
- com.badlogic.gdx.ApplicationAdapter
- com.badlogic.gdx.math.Vector3
- gdx
- com.badlogic.gdx.math.Vector3
- G3djProbe.java
- GameHud
- pipeline.py
- GameSettings
- .globalInput
- .parse
- ScreenSpaceFluid
- Tool
- AudioDirector
- BlenderEndToEndTests
- WorldRenderer
- .buyUpgrade
- SpectralOcean
- DebugWorldOverlay
- SpectralTransform
- .scenarioResetDoesNotRetainSessionState
- ModelValidationTests
- com.badlogic.gdx.graphics.g3d.ModelInstance
- .updateGameplay
- LeakHazard
- WaterSettingsGpuChecks
- DebugEvidence
- steps
- HullRipples
- .waveBehavior
- build_studies.py
- Key
- HazardContext
- SharkHazard
- WaterRenderChecks
- .phase
- DebugController
- main
- RealisticAssetRenderChecks
- Boat
- boat/README.md
- .update
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- GameSessionTests
- .playDay
- benchmark.py
- TyphoonHazard
- originals/README.md
- BenchmarkMain
- build.py
- pathlib
- SettingsRuntime
- Dog
- com.badlogic.gdx.graphics.g3d.Model
- Hazard
- WindowsMonitorNames.java
- DebugEvidence.java
- RepositoryHygieneTests
- .dispose
- .debugSnapshot
- .dispose
- Working bangka material sources and reproduction
- Phase
- WorldRenderer.java
- FifthTideGame
- WeatherPreview
- .draw
- CatchCrate
- DebugModeIntegration
- Action
- .create
- .render
- com.badlogic.gdx.graphics.g3d.ModelInstance
- MouseLookFilter
- .pump
- WaterFlows
- WorldTarget
- .tick
- OceanMaterial
- BenchmarkChecks
- HullWaterRenderChecks
- WaterHazard
- BundleSafetyTests
- .validateNode
- WaterLod
- WaterDetailChecks
- .poolHeight
- build_boat.py
- Species
- SOURCES.md

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 119 edges
2. `WorldRenderer` - 112 edges
3. `FifthTideGame` - 103 edges
4. `GameSessionTests` - 83 edges
5. `GameSettings` - 51 edges
6. `GameHud` - 50 edges
7. `SceneState` - 48 edges
8. `Key` - 40 edges
9. `WaterFlows` - 33 edges
10. `Boat` - 32 edges

## Surprising Connections (you probably didn't know these)
- `First-person tools` --references--> `ViewmodelRenderChecks`  [INFERRED]
  assets/source/viewmodels/README.md → src/test/java/com/fifthtide/render/ViewmodelRenderChecks.java
- `First-person tools` --references--> `RealisticAssetRenderChecks`  [INFERRED]
  assets/source/viewmodels/README.md → src/test/java/com/fifthtide/render/RealisticAssetRenderChecks.java
- `rope_path()` --indirect_call--> `rope()`  [INFERRED]
  assets/source/material-studies/build_studies.py → assets/source/boat/originals/build_boat.py
- `AudioDirector` --references--> `GameSettings`  [EXTRACTED]
  src/main/java/com/fifthtide/AudioDirector.java → src/main/java/com/fifthtide/model/GameSettings.java
- `FifthTideGame` --references--> `AudioDirector`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/AudioDirector.java

## Import Cycles
- None detected.

## Communities (99 total, 60 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 2 - "GameSession"
Cohesion: 0.09
Nodes (4): DayConfig, Fish, GameSession, Settlement

### Community 3 - "com.badlogic.gdx.ApplicationAdapter"
Cohesion: 0.12
Nodes (4): DebugOptions, BoatDeck, Position, TextureSettings

### Community 4 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.20
Nodes (3): LeakVisual, WaterFlowMath, Surface

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.14
Nodes (6): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WeatherChecks

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "GameSettings"
Cohesion: 0.17
Nodes (4): DesktopLauncher, Display, GameSettings, SettingsChecks

### Community 12 - ".parse"
Cohesion: 0.16
Nodes (9): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript (+1 more)

### Community 14 - "Tool"
Cohesion: 0.15
Nodes (6): Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 16 - "BlenderEndToEndTests"
Cohesion: 0.16
Nodes (3): p(), BlenderEndToEndTests, SyntheticBlenderTests

### Community 17 - "WorldRenderer"
Cohesion: 0.12
Nodes (7): SceneState, SharkVisual, WaterBreakers, Diagnostics, RodFlex, WaterSample, WorldRenderer

### Community 18 - ".buyUpgrade"
Cohesion: 0.09
Nodes (8): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer, Wallet

### Community 19 - "SpectralOcean"
Cohesion: 0.05
Nodes (7): OceanSpectrum, SpectralOcean, WaterCaustics, WaterCoast, WaterWake, OceanGpuChecks, WakeHeightGpuChecks

### Community 24 - "com.badlogic.gdx.graphics.g3d.ModelInstance"
Cohesion: 0.09
Nodes (3): ToolIcons, BoatMaterialsGpuChecks, ViewmodelRenderChecks

### Community 25 - ".updateGameplay"
Cohesion: 0.17
Nodes (9): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+1 more)

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 32 - "build_studies.py"
Cohesion: 0.11
Nodes (13): rope(), apply(), bamboo_piece(), box(), curve(), cylinder(), light(), material() (+5 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (26): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+18 more)

### Community 37 - ".phase"
Cohesion: 0.18
Nodes (3): FamilyDay, FamilyState, Dawn

### Community 38 - "DebugController"
Cohesion: 0.15
Nodes (9): DebugController, Overlay, FISHING, SPATIAL, WATER, DebugScenario, CALM, FISHING (+1 more)

### Community 40 - "RealisticAssetRenderChecks"
Cohesion: 0.13
Nodes (4): Locally authored fishing assets, First-person tools, BoatRenderCheck, RealisticAssetRenderChecks

### Community 41 - "Boat"
Cohesion: 0.12
Nodes (3): Boat, BoatRoof, Hull

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.13
Nodes (36): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+28 more)

### Community 50 - "GameSessionTests"
Cohesion: 0.10
Nodes (4): Selection, SettlementPlanner, CheckedRunnable, GameSessionTests

### Community 52 - "benchmark.py"
Cohesion: 0.25
Nodes (13): analyze_run(), command_output(), hazard(), inventory(), java_executable(), main(), metrics(), native_command() (+5 more)

### Community 55 - "BenchmarkMain"
Cohesion: 0.12
Nodes (4): BenchmarkMain, GpuTimer, BenchmarkSpec, TextureQualityGpuChecks

### Community 56 - "build.py"
Cohesion: 0.09
Nodes (6): FullRigBoatTests, compile_java(), main(), manifest_line(), main(), BuildWorkflowTests

### Community 57 - "pathlib"
Cohesion: 0.10
Nodes (14): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+6 more)

### Community 61 - "Hazard"
Cohesion: 0.14
Nodes (9): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+1 more)

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 71 - "FifthTideGame"
Cohesion: 0.13
Nodes (4): FifthTideGame, CastFrame, FishingButtons, HeldInputGate

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 78 - ".create"
Cohesion: 0.12
Nodes (3): InputAdapter, SettingsStore, WaterLodChecks

### Community 85 - ".tick"
Cohesion: 0.11
Nodes (3): Fisherman, HeatStatus, StatusEffect

### Community 92 - "WaterLod"
Cohesion: 0.29
Nodes (4): WaterLod, HIGH, LOW, NORMAL

### Community 94 - ".poolHeight"
Cohesion: 0.16
Nodes (3): FloodSurface, HullRipples, HullWaterMotion

### Community 100 - "build_boat.py"
Cohesion: 0.12
Nodes (10): bevel(), box(), lashing(), material(), mesh(), tube(), tubes(), generate_creak() (+2 more)

### Community 139 - "Species"
Cohesion: 0.06
Nodes (26): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER (+18 more)

## Knowledge Gaps
- **106 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+101 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 414 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **60 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `.renderFrame`, `GameSession`, `com.badlogic.gdx.ApplicationAdapter`, `com.badlogic.gdx.math.Vector3`, `GameHud`, `GameSettings`, `.globalInput`, `.parse`, `Species`, `Tool`, `AudioDirector`, `WorldRenderer`, `.scenarioResetDoesNotRetainSessionState`, `.updateGameplay`, `WaterSettingsGpuChecks`, `DebugEvidence`, `.phase`, `DebugController`, `.playDay`, `SettingsRuntime`, `.debugSnapshot`, `FifthTideGame.java`, `Phase`, `.draw`, `.retryCheckpoint`, `.create`, `.render`, `MouseLookFilter`, `WaterLod`?**
  _High betweenness centrality (0.309) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _106 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `GameSession` be split into smaller, more focused modules?**
  _Cohesion score 0.09082125603864734 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `com.badlogic.gdx.ApplicationAdapter`, `gdx`, `com.badlogic.gdx.math.Vector3`, `GameSettings`, `SpectralOcean`, `DebugWorldOverlay`, `com.badlogic.gdx.graphics.g3d.ModelInstance`, `HullRipples`, `WaterRenderChecks`, `RealisticAssetRenderChecks`, `BenchmarkMain`, `com.badlogic.gdx.graphics.g3d.Model`, `.dispose`, `FifthTideGame.java`, `.dispose`, `WorldRenderer.java`, `FifthTideGame`, `WeatherPreview`, `.create`, `com.badlogic.gdx.graphics.g3d.ModelInstance`, `WaterFlows`, `WorldTarget`, `OceanMaterial`, `HullWaterRenderChecks`, `WaterLod`, `WaterDetailChecks`, `.poolHeight`?**
  _High betweenness centrality (0.137) - this node is a cross-community bridge._
- **Should `com.badlogic.gdx.ApplicationAdapter` be split into smaller, more focused modules?**
  _Cohesion score 0.11627906976744186 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `HazardContext`, `FifthTideGame.java`, `.phase`, `DebugController`, `FifthTideGame`, `GameHud`, `Boat`, `Phase`, `Species`, `.retryCheckpoint`, `.buyUpgrade`, `.playDay`, `GameSessionTests`, `.tick`, `.scenarioResetDoesNotRetainSessionState`, `Hazard`?**
  _High betweenness centrality (0.133) - this node is a cross-community bridge._
- **Should `com.badlogic.gdx.math.Vector3` be split into smaller, more focused modules?**
  _Cohesion score 0.14285714285714285 - nodes in this community are weakly interconnected._