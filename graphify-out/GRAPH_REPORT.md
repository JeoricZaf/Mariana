# Graph Report - settings-worktree  (2026-11-02)

## Corpus Check
- 158 files · ~80,350 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 71 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 10)

## Summary
- 1885 nodes · 5627 edges · 92 communities (39 shown, 53 thin omitted)
- Extraction: 75% EXTRACTED · 25% INFERRED · 0% AMBIGUOUS · INFERRED: 1388 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `8f8c6386`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- GameHud
- .updateStep
- WaterFlows
- gdx
- com.badlogic.gdx.math.Vector3
- G3djProbe.java
- pipeline.py
- GameSettings
- .globalInput
- .scenarioResetDoesNotRetainSessionState
- ScreenSpaceFluid
- Tool
- .load
- BlenderEndToEndTests
- WorldRenderer
- UpgradeId
- SpectralOcean
- DebugWorldOverlay
- SpectralTransform
- MouseLookFilter
- ModelValidationTests
- FishingCastRenderChecks.java
- FifthTideGame
- .leakBehavior
- .dispose
- RealisticAssetRenderChecks
- steps
- .isPlaying
- WaveHazard
- build_studies.py
- Key
- HazardContext
- .resolved
- WaterLod
- .phase
- test_pipeline.py
- ViewmodelRenderChecks
- Boat
- boat/README.md
- .update
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- GameSessionTests
- generate_presentation_assets.py
- TyphoonHazard
- originals/README.md
- ToolIcons.java
- build.py
- pathlib
- GameSession
- Dog
- com.badlogic.gdx.graphics.g3d.Model
- Hazard
- .render
- RepositoryHygieneTests
- HazardContext
- .debugSnapshot
- Working bangka material sources and reproduction
- Phase
- DebugEvidence
- WeatherPreview
- .draw
- HeldInputGate
- HullRipples
- DebugModeIntegration
- Action
- .create
- AudioDirector
- SettingsRuntime
- WaterDetailChecks
- com.badlogic.gdx.math.Matrix4
- .pump
- WorldTarget
- .verify
- HullWaterRenderChecks
- WaterHazard
- .validateNode
- build_boat.py
- FishingLine
- WaterLod
- SOURCES.md

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 119 edges
2. `WorldRenderer` - 110 edges
3. `FifthTideGame` - 103 edges
4. `GameSessionTests` - 83 edges
5. `GameHud` - 50 edges
6. `GameSettings` - 48 edges
7. `SceneState` - 41 edges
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

## Communities (92 total, 53 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 3 - ".updateStep"
Cohesion: 0.06
Nodes (5): Fish, Fisherman, HeatStatus, Settlement, StatusEffect

### Community 4 - "WaterFlows"
Cohesion: 0.17
Nodes (4): WaterFlowMath, Parcel, Surface, WaterFlows

### Community 5 - "gdx"
Cohesion: 0.15
Nodes (3): WaterBreakers, FluidGpuChecks, OceanHullMaskGpuChecks

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.18
Nodes (5): Index, Placed, TriangleOps, WeatherSurfaces, WindPaths

### Community 7 - "G3djProbe.java"
Cohesion: 0.12
Nodes (3): BoatAsset, BoatAssetChecks, RealisticAssetChecks

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "GameSettings"
Cohesion: 0.16
Nodes (4): DesktopLauncher, Display, GameSettings, SettingsChecks

### Community 12 - ".scenarioResetDoesNotRetainSessionState"
Cohesion: 0.05
Nodes (22): DebugClock, DebugController, Overlay, FISHING, SPATIAL, WATER, DebugScenario, CALM (+14 more)

### Community 13 - "ScreenSpaceFluid"
Cohesion: 0.09
Nodes (5): OceanMaterial, LeakVisual, SceneState, SharkVisual, ScreenSpaceFluid

### Community 14 - "Tool"
Cohesion: 0.16
Nodes (6): Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 15 - ".load"
Cohesion: 0.14
Nodes (3): DebugOptions, TextureSettings, TextureQualityGpuChecks

### Community 16 - "BlenderEndToEndTests"
Cohesion: 0.16
Nodes (3): p(), BlenderEndToEndTests, SyntheticBlenderTests

### Community 17 - "WorldRenderer"
Cohesion: 0.13
Nodes (4): Diagnostics, RodFlex, WaterSample, WorldRenderer

### Community 18 - "UpgradeId"
Cohesion: 0.13
Nodes (7): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer

### Community 19 - "SpectralOcean"
Cohesion: 0.07
Nodes (5): OceanSpectrum, SpectralOcean, WaterCaustics, WaterCoast, OceanGpuChecks

### Community 24 - "FishingCastRenderChecks.java"
Cohesion: 0.09
Nodes (4): BoatDeck, Position, FishView, FishingCastRenderChecks

### Community 25 - "FifthTideGame"
Cohesion: 0.11
Nodes (12): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+4 more)

### Community 28 - "RealisticAssetRenderChecks"
Cohesion: 0.22
Nodes (3): Locally authored fishing assets, First-person tools, RealisticAssetRenderChecks

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 32 - "build_studies.py"
Cohesion: 0.14
Nodes (13): rope(), apply(), bamboo_piece(), box(), curve(), cylinder(), light(), material() (+5 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (26): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+18 more)

### Community 36 - "WaterLod"
Cohesion: 0.18
Nodes (5): WaterLod, HIGH, LOW, NORMAL, WaterLodChecks

### Community 39 - "test_pipeline.py"
Cohesion: 0.12
Nodes (3): BundleSafetyTests, main(), GraphifyLauncherTests

### Community 40 - "ViewmodelRenderChecks"
Cohesion: 0.10
Nodes (4): RealisticAssets, Viewmodel, BoatMaterialsGpuChecks, ViewmodelRenderChecks

### Community 41 - "Boat"
Cohesion: 0.12
Nodes (3): Boat, BoatRoof, Hull

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.13
Nodes (36): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+28 more)

### Community 50 - "GameSessionTests"
Cohesion: 0.09
Nodes (6): DayConfig, Selection, SettlementPlanner, Wallet, CheckedRunnable, GameSessionTests

### Community 52 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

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

### Community 75 - "HullRipples"
Cohesion: 0.15
Nodes (3): FloodSurface, HullRipples, HullWaterMotion

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 81 - "AudioDirector"
Cohesion: 0.21
Nodes (3): AudioDirector, AudioDirectorChecks, Voice

### Community 100 - "build_boat.py"
Cohesion: 0.15
Nodes (7): bevel(), box(), lashing(), material(), mesh(), tube(), tubes()

### Community 139 - "FishingLine"
Cohesion: 0.06
Nodes (26): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER (+18 more)

## Knowledge Gaps
- **106 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+101 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 397 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **53 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `.renderFrame`, `GameHud`, `.updateStep`, `com.badlogic.gdx.math.Vector3`, `.renderFrame`, `GameSettings`, `.globalInput`, `.scenarioResetDoesNotRetainSessionState`, `FishingLine`, `Tool`, `ScreenSpaceFluid`, `WorldRenderer`, `MouseLookFilter`, `FishingCastRenderChecks.java`, `.isPlaying`, `WaterLod`, `.phase`, `.playDay`, `GameSession`, `Hazard`, `.debugSnapshot`, `FifthTideGame.java`, `Phase`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `DebugEvidence`, `.draw`, `HeldInputGate`, `.create`, `AudioDirector`, `SettingsRuntime`?**
  _High betweenness centrality (0.336) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _106 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `GameHud` be split into smaller, more focused modules?**
  _Cohesion score 0.14393939393939395 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `GameHud`, `FifthTideGame.java`, `.updateStep`, `.phase`, `Phase`, `HazardContext`, `.renderFrame`, `Boat`, `FishingLine`, `.scenarioResetDoesNotRetainSessionState`, `UpgradeId`, `.playDay`, `GameSessionTests`, `FifthTideGame`, `Hazard`?**
  _High betweenness centrality (0.167) - this node is a cross-community bridge._
- **Should `.updateStep` be split into smaller, more focused modules?**
  _Cohesion score 0.06464646464646465 - nodes in this community are weakly interconnected._
- **Why does `WorldRenderer` connect `WorldRenderer` to `WaterFlows`, `gdx`, `com.badlogic.gdx.math.Vector3`, `GameSettings`, `ScreenSpaceFluid`, `SpectralOcean`, `DebugWorldOverlay`, `FishingCastRenderChecks.java`, `FifthTideGame`, `WaterLod`, `.dispose`, `RealisticAssetRenderChecks`, `WaterLod`, `ViewmodelRenderChecks`, `ToolIcons.java`, `com.badlogic.gdx.graphics.g3d.Model`, `.render`, `.debugSnapshot`, `FifthTideGame.java`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `WeatherPreview`, `HullRipples`, `.create`, `WaterDetailChecks`, `com.badlogic.gdx.math.Matrix4`, `WorldTarget`, `HullWaterRenderChecks`?**
  _High betweenness centrality (0.132) - this node is a cross-community bridge._
- **Should `G3djProbe.java` be split into smaller, more focused modules?**
  _Cohesion score 0.12318840579710146 - nodes in this community are weakly interconnected._
