# Graph Report - opengl  (2026-11-04)

## Corpus Check
- 165 files · ~82,273 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 71 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 10)

## Summary
- 1962 nodes · 5808 edges · 96 communities (38 shown, 58 thin omitted)
- Extraction: 76% EXTRACTED · 24% INFERRED · 0% AMBIGUOUS · INFERRED: 1406 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `90182e7f`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- Fish
- com.badlogic.gdx.ApplicationAdapter
- com.badlogic.gdx.math.Matrix4
- gdx
- com.badlogic.gdx.math.Vector3
- G3djProbe.java
- GameHud
- pipeline.py
- GameSettings
- .globalInput
- .scenarioResetDoesNotRetainSessionState
- ScreenSpaceFluid
- Tool
- .globalInput
- BlenderEndToEndTests
- WorldRenderer
- .buyUpgrade
- SpectralOcean
- WaterWake
- SpectralTransform
- AudioDirectorChecks.java
- ModelValidationTests
- ViewmodelRenderChecks
- WaterCaustics
- LeakHazard
- WaterSettingsGpuChecks
- DebugEvidence
- steps
- generate_presentation_assets.py
- .waveBehavior
- build_studies.py
- Key
- HazardContext
- SharkHazard
- .phase
- OceanSpectrum
- main
- .dispose
- Boat
- boat/README.md
- .update
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- GameSessionTests
- GameSession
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
- SettingsMenu.java
- RepositoryHygieneTests
- DebugWorldOverlay
- .debugSnapshot
- FishingButtons
- Working bangka material sources and reproduction
- Phase
- WorldRenderer.java
- FifthTideGame
- WeatherPreview
- .draw
- CrateHazard
- HeldInputGate
- DebugModeIntegration
- Action
- .create
- .render
- .day
- MouseLookFilter
- WorldTarget
- .tick
- BenchmarkChecks
- HullWaterRenderChecks
- WaterHazard
- BundleSafetyTests
- .validateNode
- WaterLod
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
- `First-person tools` --references--> `RealisticAssetRenderChecks`  [INFERRED]
  assets/source/viewmodels/README.md → src/test/java/com/fifthtide/render/RealisticAssetRenderChecks.java
- `First-person tools` --references--> `ViewmodelRenderChecks`  [INFERRED]
  assets/source/viewmodels/README.md → src/test/java/com/fifthtide/render/ViewmodelRenderChecks.java
- `rope_path()` --indirect_call--> `rope()`  [INFERRED]
  assets/source/material-studies/build_studies.py → assets/source/boat/originals/build_boat.py
- `AudioDirector` --references--> `GameSettings`  [EXTRACTED]
  src/main/java/com/fifthtide/AudioDirector.java → src/main/java/com/fifthtide/model/GameSettings.java
- `FifthTideGame` --references--> `AudioDirector`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/AudioDirector.java

## Import Cycles
- None detected.

## Communities (96 total, 58 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 2 - "Fish"
Cohesion: 0.20
Nodes (3): Fish, Selection, SettlementPlanner

### Community 4 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.11
Nodes (7): BucketWater, LeakVisual, WaterFlowMath, Parcel, Surface, WaterFlows, WaterFlowChecks

### Community 5 - "gdx"
Cohesion: 0.11
Nodes (4): WaterBreakers, WaterCoast, FluidGpuChecks, OceanHullMaskGpuChecks

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.16
Nodes (6): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WeatherChecks

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "GameSettings"
Cohesion: 0.17
Nodes (3): DesktopLauncher, Display, GameSettings

### Community 12 - ".scenarioResetDoesNotRetainSessionState"
Cohesion: 0.05
Nodes (22): DebugClock, DebugController, Overlay, FISHING, SPATIAL, WATER, DebugScenario, CALM (+14 more)

### Community 14 - "Tool"
Cohesion: 0.16
Nodes (6): Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 16 - "BlenderEndToEndTests"
Cohesion: 0.16
Nodes (3): p(), BlenderEndToEndTests, SyntheticBlenderTests

### Community 17 - "WorldRenderer"
Cohesion: 0.09
Nodes (7): SceneState, SharkVisual, Viewmodel, WaterSample, WorldRenderer, FishingCastRenderChecks, WaterRenderChecks

### Community 18 - ".buyUpgrade"
Cohesion: 0.15
Nodes (7): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer

### Community 24 - "ViewmodelRenderChecks"
Cohesion: 0.13
Nodes (4): Locally authored fishing assets, First-person tools, RealisticAssets, ViewmodelRenderChecks

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

### Community 32 - "build_studies.py"
Cohesion: 0.14
Nodes (13): rope(), apply(), bamboo_piece(), box(), curve(), cylinder(), light(), material() (+5 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (26): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+18 more)

### Community 37 - ".phase"
Cohesion: 0.11
Nodes (5): FamilyDay, FamilyState, Dawn, Settlement, Wallet

### Community 40 - ".dispose"
Cohesion: 0.06
Nodes (4): BoatRenderCheck, RealisticAssetRenderChecks, WaterDetailChecks, WeatherRenderingChecks

### Community 41 - "Boat"
Cohesion: 0.07
Nodes (5): BilgePump, Boat, BoatRoof, CatchCrate, Hull

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.13
Nodes (36): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+28 more)

### Community 52 - "benchmark.py"
Cohesion: 0.22
Nodes (14): analyze_run(), command_output(), compare_images(), hazard(), inventory(), java_executable(), main(), metrics() (+6 more)

### Community 55 - "BenchmarkMain"
Cohesion: 0.12
Nodes (4): BenchmarkMain, GpuTimer, BenchmarkSpec, TextureQualityGpuChecks

### Community 56 - "build.py"
Cohesion: 0.10
Nodes (6): FullRigBoatTests, compile_java(), main(), manifest_line(), main(), BuildWorkflowTests

### Community 57 - "pathlib"
Cohesion: 0.09
Nodes (14): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+6 more)

### Community 60 - "com.badlogic.gdx.graphics.g3d.Model"
Cohesion: 0.12
Nodes (4): BoatAsset, RodFlex, Shapes, BoatMaterialsGpuChecks

### Community 61 - "Hazard"
Cohesion: 0.12
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 65 - "DebugWorldOverlay"
Cohesion: 0.19
Nodes (4): DebugWorldOverlay, Segment, Diagnostics, DebugRenderChecks

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 70 - "WorldRenderer.java"
Cohesion: 0.07
Nodes (4): BoatDeck, Position, FishView, ToolIcons

### Community 71 - "FifthTideGame"
Cohesion: 0.12
Nodes (10): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+2 more)

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 85 - ".tick"
Cohesion: 0.09
Nodes (3): Fisherman, HeatStatus, StatusEffect

### Community 92 - "WaterLod"
Cohesion: 0.40
Nodes (4): WaterLod, HIGH, LOW, NORMAL

### Community 94 - ".poolHeight"
Cohesion: 0.15
Nodes (3): FloodSurface, HullRipples, HullWaterMotion

### Community 100 - "build_boat.py"
Cohesion: 0.15
Nodes (7): bevel(), box(), lashing(), material(), mesh(), tube(), tubes()

### Community 139 - "Species"
Cohesion: 0.06
Nodes (26): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER (+18 more)

## Knowledge Gaps
- **106 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+101 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 416 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **58 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `.renderFrame`, `Fish`, `com.badlogic.gdx.ApplicationAdapter`, `com.badlogic.gdx.math.Vector3`, `GameHud`, `GameSettings`, `.globalInput`, `.scenarioResetDoesNotRetainSessionState`, `Species`, `Tool`, `.globalInput`, `WorldRenderer`, `WaterSettingsGpuChecks`, `DebugEvidence`, `.phase`, `GameSession`, `SettingsRuntime`, `Hazard`, `.debugSnapshot`, `FifthTideGame.java`, `FishingButtons`, `Phase`, `.draw`, `HeldInputGate`, `.create`, `.render`, `MouseLookFilter`, `WaterLod`?**
  _High betweenness centrality (0.311) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _106 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `com.badlogic.gdx.ApplicationAdapter` be split into smaller, more focused modules?**
  _Cohesion score 0.13937282229965156 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `com.badlogic.gdx.ApplicationAdapter`, `com.badlogic.gdx.math.Matrix4`, `gdx`, `com.badlogic.gdx.math.Vector3`, `GameSettings`, `ScreenSpaceFluid`, `SpectralOcean`, `WaterWake`, `ViewmodelRenderChecks`, `WaterCaustics`, `.dispose`, `BenchmarkMain`, `com.badlogic.gdx.graphics.g3d.Model`, `DebugWorldOverlay`, `.debugSnapshot`, `FifthTideGame.java`, `WorldRenderer.java`, `FifthTideGame`, `WeatherPreview`, `.create`, `.collectSurface`, `WorldTarget`, `HullWaterRenderChecks`, `WaterLod`, `.poolHeight`?**
  _High betweenness centrality (0.137) - this node is a cross-community bridge._
- **Should `com.badlogic.gdx.math.Matrix4` be split into smaller, more focused modules?**
  _Cohesion score 0.11205073995771671 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `Fish`, `FifthTideGame.java`, `HazardContext`, `.phase`, `Phase`, `FifthTideGame`, `GameHud`, `Boat`, `Species`, `.scenarioResetDoesNotRetainSessionState`, `.globalInput`, `.day`, `GameSessionTests`, `.buyUpgrade`, `.tick`, `Hazard`?**
  _High betweenness centrality (0.132) - this node is a cross-community bridge._
- **Should `gdx` be split into smaller, more focused modules?**
  _Cohesion score 0.10897435897435898 - nodes in this community are weakly interconnected._