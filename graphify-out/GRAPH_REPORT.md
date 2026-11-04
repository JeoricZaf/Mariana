# Graph Report - vulkan  (2026-11-04)

## Corpus Check
- 231 files · ~95,467 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 69 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 8)

## Summary
- 2813 nodes · 7935 edges · 132 communities (49 shown, 83 thin omitted)
- Extraction: 77% EXTRACTED · 23% INFERRED · 0% AMBIGUOUS · INFERRED: 1808 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `7e471a5d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- Draw
- VulkanRibbonHistoryChecks
- RealisticAssets
- WaterFlowGeometry
- DebugScript
- com.badlogic.gdx.math.Vector3
- G3djProbe.java
- .renderFrame
- pipeline.py
- GameSettings
- .draw
- SceneState
- HullRipples
- .startPracticeDay
- VulkanWater
- com.badlogic.gdx.graphics.PerspectiveCamera
- .buyUpgrade
- VulkanOcean
- Frame
- SpectralTransform
- pathlib
- ModelValidationTests
- VulkanMaterials
- VulkanRenderer
- GamePlatform
- DebugEvidence
- steps
- Image
- WaveHazard
- build_studies.py
- Key
- VulkanContext
- .geometry
- WaterLod
- GameSessionTests
- util
- .verify
- .findInteraction
- Boat
- boat/README.md
- CoastField
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- FishingLine
- GameSession
- G3djProbe.java
- .resetDebugScenario
- originals/README.md
- Viewmodel
- main
- json
- Dog
- BoatAsset
- Hazard
- WindowsMonitorNames
- tempfile
- RepositoryHygieneTests
- VulkanFluid
- VulkanFsr
- HazardContext
- Working bangka material sources and reproduction
- Override
- VertexInput
- MouseLookFilter
- .build
- VulkanWorldView
- Tool
- .awaitDisposal
- DebugModeIntegration
- Action
- .create
- VulkanGameHost
- Part
- LeakHazard
- DebugTelemetry
- SharkHazard
- benchmark.py
- .updateStep
- SceneLighting
- GlfwGameGraphics
- FifthTideGame
- WaterHazard
- VulkanContext.java
- Phase
- GlfwGameInput
- HeatwaveHazard
- .stationReach
- realistic/README.md
- VulkanHudCanvas
- .globalInput
- DebugController
- TyphoonHazard
- VulkanRenderer.WorldPass
- .renderFrame
- OceanSpectrum
- VulkanFrameHistoryChecks
- Monitor
- .prepare
- .main
- VulkanRenderer.WorldPass
- .newCursor
- CrateHazard
- .resource
- Clipboard
- .render
- util
- AudioDirector
- com.badlogic.gdx.math.Matrix4
- TextureSettings
- .main
- build_boat.py
- .main
- VulkanRenderer.WorldPass
- BundleSafetyTests
- SOURCES.md
- list

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 119 edges
2. `FifthTideGame` - 105 edges
3. `VulkanRenderer` - 104 edges
4. `VulkanContext` - 85 edges
5. `GameSessionTests` - 83 edges
6. `GlfwGameGraphics` - 72 edges
7. `GameSettings` - 67 edges
8. `VulkanWater` - 67 edges
9. `SceneState` - 58 edges
10. `GlfwGameInput` - 54 edges

## Surprising Connections (you probably didn't know these)
- `rope_path()` --indirect_call--> `rope()`  [INFERRED]
  assets/source/material-studies/build_studies.py → assets/source/boat/originals/build_boat.py
- `AudioDirector` --references--> `GameSettings`  [EXTRACTED]
  src/main/java/com/fifthtide/AudioDirector.java → src/main/java/com/fifthtide/model/GameSettings.java
- `FifthTideGame` --references--> `AudioDirector`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/AudioDirector.java
- `FifthTideGame` --references--> `DebugController`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/debug/DebugController.java
- `FifthTideGame` --references--> `DebugEvidence`  [EXTRACTED]
  src/main/java/com/fifthtide/FifthTideGame.java → src/main/java/com/fifthtide/debug/DebugEvidence.java

## Import Cycles
- None detected.

## Communities (132 total, 83 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.22
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 1 - "Draw"
Cohesion: 0.05
Nodes (15): BucketCycle, Glyph, VulkanHud, FlexiblePart, Material, Part, Texture, TextureCache (+7 more)

### Community 4 - "WaterFlowGeometry"
Cohesion: 0.12
Nodes (9): HullWaterMotion, BucketCrossing, EventSplash, FlowIdentity, LeakSplash, Parcel, Surface, WaterFlowGeometry (+1 more)

### Community 5 - "DebugScript"
Cohesion: 0.08
Nodes (16): DebugOptions, Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command (+8 more)

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.12
Nodes (7): FluidGeometry, Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WeatherChecks

### Community 8 - ".renderFrame"
Cohesion: 0.10
Nodes (4): GameHud, HudCanvas, Image, HudContractScene

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "GameSettings"
Cohesion: 0.16
Nodes (3): Display, GameSettings, SettingsChecks

### Community 13 - "SceneState"
Cohesion: 0.20
Nodes (4): BenchmarkSpec, LeakVisual, SceneState, SharkVisual

### Community 14 - "HullRipples"
Cohesion: 0.18
Nodes (3): FloodSurface, HullRipples, LiquidGeometryChecks

### Community 16 - "VulkanWater"
Cohesion: 0.09
Nodes (5): ClasspathFile, VulkanBreakers, VulkanRain, VulkanWater, VulkanEffectsChecks

### Community 17 - "com.badlogic.gdx.graphics.PerspectiveCamera"
Cohesion: 0.18
Nodes (3): BoatPresentation, Obstruction, Surface

### Community 18 - ".buyUpgrade"
Cohesion: 0.09
Nodes (9): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer, Wallet (+1 more)

### Community 22 - "pathlib"
Cohesion: 0.16
Nodes (7): compile_java(), main(), manifest_line(), main(), main(), diagnostic(), main()

### Community 26 - "VulkanRenderer"
Cohesion: 0.08
Nodes (15): VulkanFrameHistory, VulkanRenderer, VulkanToolIcons, VulkanShapes, VulkanIntegrationTests, VulkanMotionChecks, VulkanMsaaChecks, VulkanSoftwareChecks (+7 more)

### Community 28 - "DebugEvidence"
Cohesion: 0.21
Nodes (3): Capture, DebugEvidence, DebugEvidenceChecks

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "Image"
Cohesion: 0.10
Nodes (4): Image, VulkanTemporalDepth, VulkanTemporalMasks, VulkanFsrChecks

### Community 32 - "build_studies.py"
Cohesion: 0.14
Nodes (13): rope(), apply(), bamboo_piece(), box(), curve(), cylinder(), light(), material() (+5 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (26): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+18 more)

### Community 34 - "VulkanContext"
Cohesion: 0.06
Nodes (8): VulkanCompute, VulkanContext, VulkanPipeline, Buffer, VulkanResources, VulkanRibbonMotion, VulkanCaustics, VulkanWake

### Community 35 - ".geometry"
Cohesion: 0.29
Nodes (3): DebugWorldOverlay, Segment, DebugGeometryChecks

### Community 36 - "WaterLod"
Cohesion: 0.18
Nodes (5): WaterLod, HIGH, LOW, NORMAL, WaterLodChecks

### Community 37 - "GameSessionTests"
Cohesion: 0.13
Nodes (4): FamilyDay, FamilyState, Dawn, GameSessionTests

### Community 40 - ".findInteraction"
Cohesion: 0.20
Nodes (3): Diagnostics, WaterSample, WorldView

### Community 41 - "Boat"
Cohesion: 0.08
Nodes (5): BilgePump, Boat, BoatRoof, CatchCrate, Hull

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.08
Nodes (39): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+31 more)

### Community 50 - "FishingLine"
Cohesion: 0.06
Nodes (27): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER (+19 more)

### Community 57 - "json"
Cohesion: 0.10
Nodes (15): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+7 more)

### Community 61 - "Hazard"
Cohesion: 0.12
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 63 - "tempfile"
Cohesion: 0.07
Nodes (6): FullRigBoatTests, main(), BenchmarkChecks, BuildWorkflowTests, FsrRuntimeTests, VulkanSoftwareRunnerTests

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 70 - "VertexInput"
Cohesion: 0.20
Nodes (10): VertexInput, FLUID, MESH, MODEL, MOTION, NONE, POSITION, POSITION_COLOR (+2 more)

### Community 72 - ".build"
Cohesion: 0.17
Nodes (3): RainGeometry, Sea, RainGeometryChecks

### Community 73 - "VulkanWorldView"
Cohesion: 0.04
Nodes (4): VulkanWorldView, VulkanFlowMotion, VulkanLiquids, VulkanRenderer.WorldPass

### Community 74 - "Tool"
Cohesion: 0.16
Nodes (6): Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 80 - "Part"
Cohesion: 0.09
Nodes (11): Part, ALERT, BAIT, FLOAT_BODY, FLOAT_STEM, HOOK, LINE, RING (+3 more)

### Community 84 - "benchmark.py"
Cohesion: 0.25
Nodes (13): analyze_run(), command_output(), hazard(), inventory(), java_executable(), main(), metrics(), native_command() (+5 more)

### Community 85 - ".updateStep"
Cohesion: 0.06
Nodes (7): Fish, Fisherman, HeatStatus, Settlement, Selection, SettlementPlanner, StatusEffect

### Community 88 - "FifthTideGame"
Cohesion: 0.08
Nodes (12): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+4 more)

### Community 91 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 96 - "VulkanHudCanvas"
Cohesion: 0.07
Nodes (6): VulkanGamePlatform, Range, Region, Texture, VulkanHudCanvas, BitmapFont

### Community 98 - "DebugController"
Cohesion: 0.16
Nodes (9): DebugController, Overlay, FISHING, SPATIAL, WATER, DebugScenario, CALM, FISHING (+1 more)

### Community 107 - ".prepare"
Cohesion: 0.15
Nodes (4): Frame, VulkanRibbonHistory, WakeEvents, FlowHistoryChecks

### Community 114 - ".resource"
Cohesion: 0.17
Nodes (3): CpuRig, CpuRigChecks, VulkanLiquidChecks

### Community 118 - ".render"
Cohesion: 0.10
Nodes (3): VulkanBenchmarkTiming, VulkanMotion, WorldPass

### Community 126 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.14
Nodes (7): BucketWater, Frame, Input, Motion, VulkanObjectHistory, VulkanObjectHistoryChecks, WaterFlowChecks

### Community 130 - "build_boat.py"
Cohesion: 0.12
Nodes (10): bevel(), box(), lashing(), material(), mesh(), tube(), tubes(), generate_creak() (+2 more)

## Knowledge Gaps
- **123 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+118 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 589 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **83 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `DebugScript`, `com.badlogic.gdx.math.Vector3`, `.renderFrame`, `GameSettings`, `.startDay`, `.draw`, `SceneState`, `.startPracticeDay`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `GamePlatform`, `DebugEvidence`, `WaterLod`, `.findInteraction`, `FishingLine`, `GameSession`, `.resetDebugScenario`, `Hazard`, `list`, `Override`, `MouseLookFilter`, `Tool`, `.create`, `VulkanGameHost`, `DebugTelemetry`, `.updateStep`, `Phase`, `.globalInput`, `DebugController`, `.renderFrame`, `util`, `AudioDirector`?**
  _High betweenness centrality (0.318) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _123 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Draw` be split into smaller, more focused modules?**
  _Cohesion score 0.05368289637952559 - nodes in this community are weakly interconnected._
- **Why does `VulkanGameHost` connect `VulkanGameHost` to `VulkanHudCanvas`, `VulkanContext`, `list`, `DebugScript`, `.verify`, `.create`, `Clipboard`, `GlfwGameGraphics`, `FifthTideGame`, `VulkanRenderer`, `GamePlatform`, `GlfwGameInput`?**
  _High betweenness centrality (0.134) - this node is a cross-community bridge._
- **Should `WaterFlowGeometry` be split into smaller, more focused modules?**
  _Cohesion score 0.12462462462462462 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `DebugController`, `list`, `HazardContext`, `GameSessionTests`, `Boat`, `.startDay`, `.startPracticeDay`, `FishingLine`, `.buyUpgrade`, `.updateStep`, `.resetDebugScenario`, `FifthTideGame`, `Phase`, `Hazard`?**
  _High betweenness centrality (0.131) - this node is a cross-community bridge._
- **Should `DebugScript` be split into smaller, more focused modules?**
  _Cohesion score 0.07510204081632653 - nodes in this community are weakly interconnected._