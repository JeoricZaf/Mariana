# Graph Report - vulkan  (2026-11-04)

## Corpus Check
- 232 files · ~95,703 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 69 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 8)

## Summary
- 2822 nodes · 7953 edges · 131 communities (56 shown, 75 thin omitted)
- Extraction: 77% EXTRACTED · 23% INFERRED · 0% AMBIGUOUS · INFERRED: 1808 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `389071aa`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- Mesh
- VulkanRibbonHistoryChecks
- RealisticAssets
- WaterFlowGeometry
- DebugScript
- com.badlogic.gdx.math.Vector3
- VulkanModel
- .renderFrame
- pipeline.py
- GameSettings
- VulkanDebugOverlay
- StrictJson
- WaterLod
- HullRipples
- DebugScriptRunner
- Buffer
- com.badlogic.gdx.graphics.PerspectiveCamera
- .buyUpgrade
- VulkanOcean
- Frame
- SpectralTransform
- pathlib
- ModelValidationTests
- Viewmodel
- VulkanMaterials
- VulkanRenderer
- GamePlatform
- DebugEvidence
- steps
- Image
- .overlay
- math
- Key
- VulkanContext
- .geometry
- VulkanWater
- .phase
- .verify
- .resource
- Boat
- boat/README.md
- org.lwjgl.vulkan.VkCommandBuffer
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- FishingLine
- GameSession
- G3djProbe.java
- .create
- originals/README.md
- com.badlogic.gdx.math.Matrix4
- subprocess
- json
- Dog
- BoatAsset
- Hazard
- .main
- BenchmarkChecks
- RepositoryHygieneTests
- VulkanFluid
- VulkanFsr
- .main
- Working bangka material sources and reproduction
- SceneLighting
- VertexInput
- .main
- .build
- VulkanWorldView
- .windBehavior
- DebugModeIntegration
- Action
- VulkanGameHost
- Part
- GameSessionTests
- DebugTelemetry
- VulkanGamePlatform
- benchmark.py
- .updateStep
- VulkanScene
- GlfwGameGraphics
- FifthTideGame
- WaterHazard
- VulkanContext.java
- Phase
- GlfwGameInput
- BlenderEndToEndTests
- BoatDeck
- realistic/README.md
- VulkanHudCanvas
- .globalInput
- DebugController
- VulkanRenderer.WorldPass
- .renderFrame
- VulkanFrameHistoryChecks
- Monitor
- .prepare
- VulkanRenderer.WorldPass
- .newCursor
- VulkanModel.java
- BenchmarkMain.java
- DebugOptions
- Clipboard
- .render
- com.badlogic.gdx.audio.Sound
- VulkanBenchmarkTiming
- AudioDirector
- VulkanObjectHistoryChecks
- TextureSettings
- .verify
- .main
- VulkanRenderer.WorldPass
- .software
- .software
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

## Communities (131 total, 75 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 1 - "Mesh"
Cohesion: 0.13
Nodes (4): Glyph, VulkanHud, Mesh, VulkanShapes

### Community 4 - "WaterFlowGeometry"
Cohesion: 0.11
Nodes (10): FluidGeometry, LeakVisual, BucketCrossing, EventSplash, FlowIdentity, LeakSplash, Parcel, Surface (+2 more)

### Community 5 - "DebugScript"
Cohesion: 0.22
Nodes (8): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.16
Nodes (6): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WeatherChecks

### Community 7 - "VulkanModel"
Cohesion: 0.16
Nodes (6): FlexiblePart, Material, Part, Texture, TextureCache, VulkanModel

### Community 8 - ".renderFrame"
Cohesion: 0.10
Nodes (4): GameHud, HudCanvas, Image, HudContractScene

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "GameSettings"
Cohesion: 0.15
Nodes (3): Display, GameSettings, SettingsChecks

### Community 13 - "WaterLod"
Cohesion: 0.18
Nodes (5): WaterLod, HIGH, LOW, NORMAL, WaterLodChecks

### Community 14 - "HullRipples"
Cohesion: 0.13
Nodes (6): FloodGeometry, FloodSurface, HullRipples, HullWaterMotion, BoatAssetChecks, LiquidGeometryChecks

### Community 16 - "Buffer"
Cohesion: 0.10
Nodes (5): VulkanMotion, Buffer, VulkanRibbonMotion, VulkanBreakers, VulkanRain

### Community 17 - "com.badlogic.gdx.graphics.PerspectiveCamera"
Cohesion: 0.09
Nodes (5): BoatPresentation, Obstruction, Surface, SceneState, SharkVisual

### Community 18 - ".buyUpgrade"
Cohesion: 0.15
Nodes (7): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer

### Community 19 - "VulkanOcean"
Cohesion: 0.07
Nodes (5): CoastField, OceanSpectrum, OceanSurface, VulkanOcean, VulkanWake

### Community 22 - "pathlib"
Cohesion: 0.07
Nodes (6): FullRigBoatTests, BundleSafetyTests, main(), BuildWorkflowTests, FsrRuntimeTests, VulkanSoftwareRunnerTests

### Community 26 - "VulkanRenderer"
Cohesion: 0.16
Nodes (10): VulkanFrameHistory, VulkanObjectHistory, VulkanRenderer, VulkanToolIcons, VulkanMotionChecks, VulkanTemporalDepthChecks, VulkanTemporalMaskChecks, VulkanBucketMotionChecks (+2 more)

### Community 27 - "GamePlatform"
Cohesion: 0.08
Nodes (4): GamePlatform, SettingsRuntime, Host, SettingsMenu

### Community 28 - "DebugEvidence"
Cohesion: 0.16
Nodes (3): Capture, DebugEvidence, DebugEvidenceChecks

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "Image"
Cohesion: 0.14
Nodes (3): Image, VulkanResources, VulkanFsrChecks

### Community 31 - ".overlay"
Cohesion: 0.43
Nodes (4): Overlay, FISHING, SPATIAL, WATER

### Community 32 - "math"
Cohesion: 0.06
Nodes (23): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+15 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (26): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+18 more)

### Community 34 - "VulkanContext"
Cohesion: 0.07
Nodes (5): VulkanCompute, VulkanContext, VulkanPipeline, VulkanTemporalDepth, VulkanTemporalMasks

### Community 35 - ".geometry"
Cohesion: 0.35
Nodes (3): DebugWorldOverlay, Segment, DebugGeometryChecks

### Community 37 - ".phase"
Cohesion: 0.13
Nodes (4): FamilyDay, FamilyState, Dawn, Settlement

### Community 40 - ".resource"
Cohesion: 0.15
Nodes (3): ClasspathFile, VulkanCaustics, VulkanShaderSourceChecks

### Community 41 - "Boat"
Cohesion: 0.05
Nodes (7): BilgePump, Boat, CatchCrate, CrateHazard, HazardContext, Hull, WaveHazard

### Community 43 - "org.lwjgl.vulkan.VkCommandBuffer"
Cohesion: 0.06
Nodes (5): Frame, VulkanRibbonHistory, VulkanFlowMotion, VulkanLiquids, VulkanRenderer.WorldPass

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.13
Nodes (36): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+28 more)

### Community 50 - "FishingLine"
Cohesion: 0.06
Nodes (27): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER (+19 more)

### Community 53 - ".create"
Cohesion: 0.07
Nodes (6): InputAdapter, HeldInputGate, Motion, MouseLookFilter, SettingsStore, WorldView

### Community 55 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.14
Nodes (5): BucketWater, Frame, Input, Motion, WaterFlowChecks

### Community 56 - "subprocess"
Cohesion: 0.13
Nodes (9): compile_java(), main(), manifest_line(), main(), GraphifyLauncherTests, main(), main(), diagnostic() (+1 more)

### Community 57 - "json"
Cohesion: 0.10
Nodes (15): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+7 more)

### Community 61 - "Hazard"
Cohesion: 0.05
Nodes (14): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+6 more)

### Community 67 - ".main"
Cohesion: 0.16
Nodes (5): VulkanIntegrationTests, VulkanMsaaChecks, VulkanSoftwareChecks, VulkanWaterMotionChecks, VulkanFlowMotionChecks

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
Cohesion: 0.13
Nodes (3): VulkanWorldView, Diagnostics, WaterSample

### Community 74 - ".windBehavior"
Cohesion: 0.07
Nodes (8): Fish, Fisherman, Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 80 - "Part"
Cohesion: 0.10
Nodes (11): Part, ALERT, BAIT, FLOAT_BODY, FLOAT_STEM, HOOK, LINE, RING (+3 more)

### Community 81 - "GameSessionTests"
Cohesion: 0.10
Nodes (5): Selection, SettlementPlanner, Wallet, CheckedRunnable, GameSessionTests

### Community 84 - "benchmark.py"
Cohesion: 0.21
Nodes (14): analyze_run(), command_output(), compare_images(), hazard(), inventory(), java_executable(), main(), metrics() (+6 more)

### Community 85 - ".updateStep"
Cohesion: 0.09
Nodes (4): BoatRoof, DayConfig, HeatStatus, StatusEffect

### Community 86 - "VulkanScene"
Cohesion: 0.20
Nodes (5): BucketCycle, Draw, InstanceKey, Placed, VulkanScene

### Community 88 - "FifthTideGame"
Cohesion: 0.09
Nodes (12): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+4 more)

### Community 91 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 93 - "BlenderEndToEndTests"
Cohesion: 0.16
Nodes (3): p(), BlenderEndToEndTests, SyntheticBlenderTests

### Community 96 - "VulkanHudCanvas"
Cohesion: 0.13
Nodes (5): Range, Region, Texture, VulkanHudCanvas, BitmapFont

### Community 98 - "DebugController"
Cohesion: 0.20
Nodes (5): DebugController, DebugScenario, CALM, FISHING, ROUGH

### Community 116 - "DebugOptions"
Cohesion: 0.20
Nodes (5): DebugOptions, DesktopLauncher, RendererOption, VULKAN, RendererOptionChecks

### Community 132 - ".main"
Cohesion: 0.21
Nodes (3): BenchmarkMain, BenchmarkSpec, BenchmarkJsonChecks

## Knowledge Gaps
- **123 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+118 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 590 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **75 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `DebugScript`, `com.badlogic.gdx.math.Vector3`, `.renderFrame`, `GameSettings`, `WaterLod`, `DebugScriptRunner`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `GamePlatform`, `DebugEvidence`, `.phase`, `FishingLine`, `GameSession`, `.create`, `Hazard`, `list`, `.windBehavior`, `VulkanGameHost`, `DebugTelemetry`, `Phase`, `BoatDeck`, `.globalInput`, `DebugController`, `.getWidth`, `VulkanGameHost.java`, `AudioDirector`?**
  _High betweenness centrality (0.306) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _123 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Mesh` be split into smaller, more focused modules?**
  _Cohesion score 0.1339031339031339 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `.globalInput`, `DebugController`, `list`, `.phase`, `.renderFrame`, `.renderFrame`, `Boat`, `.windBehavior`, `GameSessionTests`, `FishingLine`, `.buyUpgrade`, `.updateStep`, `FifthTideGame`, `Phase`, `Hazard`?**
  _High betweenness centrality (0.133) - this node is a cross-community bridge._
- **Should `WaterFlowGeometry` be split into smaller, more focused modules?**
  _Cohesion score 0.11201079622132254 - nodes in this community are weakly interconnected._
- **Why does `VulkanGameHost` connect `VulkanGameHost` to `VulkanContext`, `.getWidth`, `util`, `.verify`, `VulkanGameHost.java`, `VulkanGamePlatform`, `DebugOptions`, `Clipboard`, `GlfwGameGraphics`, `FifthTideGame`, `VulkanRenderer`, `GamePlatform`, `GlfwGameInput`?**
  _High betweenness centrality (0.122) - this node is a cross-community bridge._
- **Should `.renderFrame` be split into smaller, more focused modules?**
  _Cohesion score 0.09696969696969697 - nodes in this community are weakly interconnected._