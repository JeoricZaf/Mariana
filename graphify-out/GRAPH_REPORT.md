# Graph Report - opengl  (2026-11-04)

## Corpus Check
- 163 files · ~81,031 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 71 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 10)

## Summary
- 1934 nodes · 5746 edges · 88 communities (41 shown, 47 thin omitted)
- Extraction: 76% EXTRACTED · 24% INFERRED · 0% AMBIGUOUS · INFERRED: 1406 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `382cb4e5`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- .renderFrame
- GameSession
- BenchmarkMain.java
- com.badlogic.gdx.math.Vector3
- gdx
- WeatherSurfaces
- G3djProbe.java
- GameHud
- pipeline.py
- GameSettings
- .globalInput
- .scenarioResetDoesNotRetainSessionState
- ScreenSpaceFluid
- Tool
- BlenderEndToEndTests
- WorldRenderer
- .buyUpgrade
- SpectralOcean
- com.badlogic.gdx.math.Matrix4
- SpectralTransform
- TextureQualityGpuChecks
- ModelValidationTests
- com.badlogic.gdx.graphics.g3d.ModelInstance
- FifthTideGame
- LeakHazard
- .dispose
- DebugEvidence
- steps
- HullRipples
- .waveBehavior
- build_studies.py
- Key
- HazardContext
- SharkHazard
- WaterLod
- .phase
- SettingsGpuChecks.java
- test_pipeline.py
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
- generate_presentation_assets.py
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
- AudioDirectorChecks.java
- RepositoryHygieneTests
- WorldTarget
- .debugSnapshot
- Working bangka material sources and reproduction
- Phase
- com.badlogic.gdx.graphics.PerspectiveCamera
- .captureCursor
- WeatherPreview
- .draw
- DebugModeIntegration
- Action
- .create
- ToolIcons
- .fatalHeatRetry
- .render
- HullWaterRenderChecks
- WaterHazard
- .validateNode
- WaterDetailChecks
- .poolHeight
- build_boat.py
- Species
- SOURCES.md
- FifthTideGame.java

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
- `FifthTideGame` --references--> `AudioDirector`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/AudioDirector.java
- `FifthTideGame` --references--> `DebugController`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/debug/DebugController.java

## Import Cycles
- None detected.

## Communities (88 total, 47 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 2 - "GameSession"
Cohesion: 0.09
Nodes (5): DayConfig, Fish, Dawn, GameSession, Settlement

### Community 4 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.16
Nodes (6): Parcel, Surface, WaterFlows, Index, Placed, TriangleOps

### Community 5 - "gdx"
Cohesion: 0.11
Nodes (5): WaterBreakers, FluidGpuChecks, OceanHullMaskGpuChecks, WakeHeightGpuChecks, WaterRenderChecks

### Community 6 - "WeatherSurfaces"
Cohesion: 0.26
Nodes (3): Triangle, WeatherSurfaces, WeatherChecks

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "GameSettings"
Cohesion: 0.13
Nodes (4): AudioDirector, DesktopLauncher, Display, GameSettings

### Community 12 - ".scenarioResetDoesNotRetainSessionState"
Cohesion: 0.06
Nodes (20): DebugClock, DebugController, Overlay, FISHING, SPATIAL, WATER, DebugScenario, CALM (+12 more)

### Community 14 - "Tool"
Cohesion: 0.16
Nodes (6): Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 16 - "BlenderEndToEndTests"
Cohesion: 0.16
Nodes (3): p(), BlenderEndToEndTests, SyntheticBlenderTests

### Community 17 - "WorldRenderer"
Cohesion: 0.10
Nodes (6): LeakVisual, SceneState, SharkVisual, Viewmodel, RodFlex, WorldRenderer

### Community 18 - ".buyUpgrade"
Cohesion: 0.11
Nodes (8): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer, Wallet

### Community 19 - "SpectralOcean"
Cohesion: 0.06
Nodes (6): OceanSpectrum, SpectralOcean, WaterCaustics, WaterCoast, WaterWake, OceanGpuChecks

### Community 20 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.22
Nodes (5): BucketWater, DebugWorldOverlay, Segment, Diagnostics, WaterSample

### Community 25 - "FifthTideGame"
Cohesion: 0.11
Nodes (10): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+2 more)

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "HullRipples"
Cohesion: 0.17
Nodes (3): HullRipples, WaterFlowMath, WaterFlowChecks

### Community 32 - "build_studies.py"
Cohesion: 0.14
Nodes (13): rope(), apply(), bamboo_piece(), box(), curve(), cylinder(), light(), material() (+5 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (26): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+18 more)

### Community 36 - "WaterLod"
Cohesion: 0.12
Nodes (4): WaterLod, HIGH, LOW, NORMAL

### Community 39 - "test_pipeline.py"
Cohesion: 0.12
Nodes (3): BundleSafetyTests, main(), GraphifyLauncherTests

### Community 40 - "RealisticAssetRenderChecks"
Cohesion: 0.22
Nodes (3): Locally authored fishing assets, First-person tools, RealisticAssetRenderChecks

### Community 41 - "Boat"
Cohesion: 0.08
Nodes (5): BilgePump, Boat, BoatRoof, CatchCrate, Hull

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.13
Nodes (36): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+28 more)

### Community 50 - "GameSessionTests"
Cohesion: 0.10
Nodes (4): Selection, SettlementPlanner, CheckedRunnable, GameSessionTests

### Community 52 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

### Community 55 - "BenchmarkMain"
Cohesion: 0.16
Nodes (3): BenchmarkMain, GpuTimer, BenchmarkSpec

### Community 56 - "build.py"
Cohesion: 0.14
Nodes (6): FullRigBoatTests, compile_java(), main(), manifest_line(), main(), BuildWorkflowTests

### Community 57 - "pathlib"
Cohesion: 0.09
Nodes (14): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+6 more)

### Community 61 - "Hazard"
Cohesion: 0.13
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 70 - "com.badlogic.gdx.graphics.PerspectiveCamera"
Cohesion: 0.10
Nodes (3): BoatDeck, Position, FishingCastRenderChecks

### Community 71 - ".captureCursor"
Cohesion: 0.15
Nodes (5): CastFrame, FishingButtons, HeldInputGate, Motion, MouseLookFilter

### Community 73 - ".draw"
Cohesion: 0.15
Nodes (3): SettingsEdit, Host, SettingsMenu

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 78 - ".create"
Cohesion: 0.13
Nodes (3): SettingsStore, WaterLodChecks, SettingsGpuChecks

### Community 86 - ".render"
Cohesion: 0.11
Nodes (3): BoatRenderCheck, DebugRenderChecks, WeatherRenderingChecks

### Community 94 - ".poolHeight"
Cohesion: 0.21
Nodes (3): FloodSurface, HullWaterMotion, BoatAssetChecks

### Community 100 - "build_boat.py"
Cohesion: 0.15
Nodes (7): bevel(), box(), lashing(), material(), mesh(), tube(), tubes()

### Community 139 - "Species"
Cohesion: 0.05
Nodes (27): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER (+19 more)

## Knowledge Gaps
- **106 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+101 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 407 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **47 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `.renderFrame`, `GameSession`, `com.badlogic.gdx.math.Vector3`, `gdx`, `GameHud`, `GameSettings`, `.globalInput`, `.scenarioResetDoesNotRetainSessionState`, `Species`, `Tool`, `.text`, `WorldRenderer`, `.dispose`, `DebugEvidence`, `WaterLod`, `.phase`, `GameSessionTests`, `.playDay`, `SettingsRuntime`, `Hazard`, `.debugSnapshot`, `FifthTideGame.java`, `Phase`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `.captureCursor`, `.draw`, `.create`?**
  _High betweenness centrality (0.315) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _106 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `GameSession` be split into smaller, more focused modules?**
  _Cohesion score 0.08776595744680851 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `BenchmarkMain.java`, `com.badlogic.gdx.math.Vector3`, `gdx`, `WeatherSurfaces`, `G3djProbe.java`, `GameSettings`, `ScreenSpaceFluid`, `SpectralOcean`, `com.badlogic.gdx.math.Matrix4`, `com.badlogic.gdx.graphics.g3d.ModelInstance`, `FifthTideGame`, `.dispose`, `HullRipples`, `WaterLod`, `RealisticAssetRenderChecks`, `BenchmarkMain`, `com.badlogic.gdx.graphics.g3d.Model`, `WorldTarget`, `FifthTideGame.java`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `.captureCursor`, `WeatherPreview`, `.create`, `ToolIcons`, `.render`, `HullWaterRenderChecks`, `WaterDetailChecks`, `.poolHeight`?**
  _High betweenness centrality (0.139) - this node is a cross-community bridge._
- **Should `gdx` be split into smaller, more focused modules?**
  _Cohesion score 0.11183673469387755 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `HazardContext`, `FifthTideGame.java`, `.phase`, `Phase`, `Boat`, `Species`, `.scenarioResetDoesNotRetainSessionState`, `.text`, `.buyUpgrade`, `.playDay`, `GameSessionTests`, `.fatalHeatRetry`, `FifthTideGame`, `Hazard`, `.waveBehavior`?**
  _High betweenness centrality (0.137) - this node is a cross-community bridge._
- **Should `G3djProbe.java` be split into smaller, more focused modules?**
  _Cohesion score 0.10826210826210826 - nodes in this community are weakly interconnected._