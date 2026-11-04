# Graph Report - opengl  (2026-11-04)

## Corpus Check
- 165 files · ~82,869 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 71 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 10)

## Summary
- 1968 nodes · 5823 edges · 98 communities (45 shown, 53 thin omitted)
- Extraction: 76% EXTRACTED · 24% INFERRED · 0% AMBIGUOUS · INFERRED: 1406 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `45dd240f`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- .smokeAutomation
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
- .renderFrame
- BlenderEndToEndTests
- WorldRenderer
- .buyUpgrade
- SpectralOcean
- FishingCastRenderChecks.java
- SpectralTransform
- com.badlogic.gdx.math.Matrix4
- ModelValidationTests
- ViewmodelRenderChecks
- .parse
- LeakHazard
- WaterSettingsGpuChecks
- DebugEvidence
- steps
- generate_presentation_assets.py
- .waveBehavior
- build_studies.py
- Key
- RealisticAssetRenderChecks
- DebugScriptRunner
- DebugController
- .phase
- .render
- BoatMaterialsGpuChecks.java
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
- DebugEvidence.java
- RepositoryHygieneTests
- DebugWorldOverlay
- .debugSnapshot
- StrictJson
- Working bangka material sources and reproduction
- Phase
- FifthTideGame
- WeatherPreview
- .draw
- .main
- .captureCursor
- DebugModeIntegration
- Action
- .create
- .render
- .from
- MouseLookFilter
- ToolIcons
- .overlay
- WorldTarget
- .tick
- WaterDetailChecks
- test_benchmark.py
- HullWaterRenderChecks
- WaterHazard
- DebugClock
- .validateNode
- FifthTideGame.java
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
7. `SceneState` - 49 edges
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

## Communities (98 total, 53 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 4 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.20
Nodes (4): LeakVisual, Parcel, Surface, WaterFlows

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.20
Nodes (4): Index, Placed, TriangleOps, WeatherSurfaces

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "GameSettings"
Cohesion: 0.21
Nodes (3): Display, GameSettings, SettingsChecks

### Community 13 - "ScreenSpaceFluid"
Cohesion: 0.11
Nodes (3): OceanMaterial, ScreenSpaceFluid, FluidGpuChecks

### Community 14 - "Tool"
Cohesion: 0.11
Nodes (7): Fisherman, Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 16 - "BlenderEndToEndTests"
Cohesion: 0.16
Nodes (3): p(), BlenderEndToEndTests, SyntheticBlenderTests

### Community 17 - "WorldRenderer"
Cohesion: 0.11
Nodes (4): SceneState, SharkVisual, RodFlex, WorldRenderer

### Community 18 - ".buyUpgrade"
Cohesion: 0.11
Nodes (8): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer, Wallet

### Community 19 - "SpectralOcean"
Cohesion: 0.05
Nodes (7): OceanSpectrum, SpectralOcean, WaterCaustics, WaterCoast, WaterWake, OceanGpuChecks, WakeHeightGpuChecks

### Community 20 - "FishingCastRenderChecks.java"
Cohesion: 0.14
Nodes (4): BoatDeck, Position, FishView, FishingCastRenderChecks

### Community 22 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.21
Nodes (3): BucketWater, WaterFlowMath, WaterFlowChecks

### Community 24 - "ViewmodelRenderChecks"
Cohesion: 0.15
Nodes (3): RealisticAssets, Viewmodel, ViewmodelRenderChecks

### Community 25 - ".parse"
Cohesion: 0.20
Nodes (8): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

### Community 31 - ".waveBehavior"
Cohesion: 0.09
Nodes (4): CrateHazard, HazardContext, SharkHazard, WaveHazard

### Community 32 - "build_studies.py"
Cohesion: 0.16
Nodes (10): apply(), bamboo_piece(), box(), cylinder(), light(), material(), mathnode(), node() (+2 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (26): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+18 more)

### Community 34 - "RealisticAssetRenderChecks"
Cohesion: 0.21
Nodes (3): Locally authored fishing assets, First-person tools, RealisticAssetRenderChecks

### Community 36 - "DebugController"
Cohesion: 0.22
Nodes (5): DebugController, DebugScenario, CALM, FISHING, ROUGH

### Community 37 - ".phase"
Cohesion: 0.15
Nodes (3): FamilyDay, FamilyState, Dawn

### Community 38 - ".render"
Cohesion: 0.24
Nodes (3): Diagnostics, WaterSample, DebugRenderChecks

### Community 40 - ".dispose"
Cohesion: 0.10
Nodes (3): BoatRenderCheck, WaterRenderChecks, WeatherRenderingChecks

### Community 41 - "Boat"
Cohesion: 0.08
Nodes (5): BilgePump, Boat, BoatRoof, CatchCrate, Hull

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.13
Nodes (36): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+28 more)

### Community 50 - "GameSessionTests"
Cohesion: 0.10
Nodes (4): Selection, SettlementPlanner, CheckedRunnable, GameSessionTests

### Community 51 - "GameSession"
Cohesion: 0.08
Nodes (4): DayConfig, Fish, GameSession, Settlement

### Community 52 - "benchmark.py"
Cohesion: 0.21
Nodes (16): analyze_run(), command_output(), compare_images(), compare_runs(), hazard(), inventory(), java_executable(), main() (+8 more)

### Community 55 - "BenchmarkMain"
Cohesion: 0.15
Nodes (3): BenchmarkMain, GpuTimer, BenchmarkSpec

### Community 56 - "build.py"
Cohesion: 0.07
Nodes (9): FullRigBoatTests, BundleSafetyTests, compile_java(), main(), manifest_line(), main(), main(), BuildWorkflowTests (+1 more)

### Community 57 - "pathlib"
Cohesion: 0.08
Nodes (14): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+6 more)

### Community 61 - "Hazard"
Cohesion: 0.12
Nodes (9): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+1 more)

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 71 - "FifthTideGame"
Cohesion: 0.10
Nodes (12): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+4 more)

### Community 73 - ".draw"
Cohesion: 0.15
Nodes (3): SettingsEdit, Host, SettingsMenu

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 78 - ".create"
Cohesion: 0.13
Nodes (3): InputAdapter, SettingsStore, WaterLodChecks

### Community 83 - ".overlay"
Cohesion: 0.43
Nodes (4): Overlay, FISHING, SPATIAL, WATER

### Community 92 - "FifthTideGame.java"
Cohesion: 0.13
Nodes (4): WaterLod, HIGH, LOW, NORMAL

### Community 94 - ".poolHeight"
Cohesion: 0.16
Nodes (3): FloodSurface, HullRipples, HullWaterMotion

### Community 100 - "build_boat.py"
Cohesion: 0.16
Nodes (10): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+2 more)

### Community 139 - "Species"
Cohesion: 0.06
Nodes (26): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER (+18 more)

## Knowledge Gaps
- **106 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+101 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 419 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **53 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `.renderFrame`, `.smokeAutomation`, `com.badlogic.gdx.ApplicationAdapter`, `com.badlogic.gdx.math.Vector3`, `GameHud`, `GameSettings`, `.globalInput`, `Species`, `Tool`, `.renderFrame`, `WorldRenderer`, `.parse`, `WaterSettingsGpuChecks`, `DebugEvidence`, `DebugScriptRunner`, `DebugController`, `GameSession`, `SettingsRuntime`, `.debugSnapshot`, `Phase`, `.draw`, `.captureCursor`, `.create`, `.render`, `MouseLookFilter`, `FifthTideGame.java`?**
  _High betweenness centrality (0.309) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _106 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `G3djProbe.java` be split into smaller, more focused modules?**
  _Cohesion score 0.13852813852813853 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `.renderFrame`, `.smokeAutomation`, `FifthTideGame.java`, `DebugController`, `.phase`, `Phase`, `FifthTideGame`, `GameHud`, `Boat`, `Species`, `.scenarioResetDoesNotRetainSessionState`, `.captureCursor`, `Tool`, `GameSessionTests`, `.buyUpgrade`, `.tick`, `Hazard`, `.waveBehavior`?**
  _High betweenness centrality (0.136) - this node is a cross-community bridge._
- **Should `GameHud` be split into smaller, more focused modules?**
  _Cohesion score 0.14015151515151514 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `com.badlogic.gdx.ApplicationAdapter`, `com.badlogic.gdx.math.Matrix4`, `gdx`, `com.badlogic.gdx.math.Vector3`, `GameSettings`, `ScreenSpaceFluid`, `SpectralOcean`, `FishingCastRenderChecks.java`, `com.badlogic.gdx.math.Matrix4`, `ViewmodelRenderChecks`, `RealisticAssetRenderChecks`, `.render`, `BoatMaterialsGpuChecks.java`, `.dispose`, `BenchmarkMain`, `com.badlogic.gdx.graphics.g3d.Model`, `DebugWorldOverlay`, `WorldRenderer.java`, `FifthTideGame`, `WeatherPreview`, `.captureCursor`, `.create`, `ToolIcons`, `WorldTarget`, `WaterDetailChecks`, `HullWaterRenderChecks`, `FifthTideGame.java`, `.poolHeight`?**
  _High betweenness centrality (0.132) - this node is a cross-community bridge._
- **Should `ScreenSpaceFluid` be split into smaller, more focused modules?**
  _Cohesion score 0.10967741935483871 - nodes in this community are weakly interconnected._