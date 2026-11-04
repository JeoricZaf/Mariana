# Graph Report - vulkan  (2026-11-04)

## Corpus Check
- 230 files · ~95,309 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 69 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 8)

## Summary
- 2806 nodes · 7921 edges · 139 communities (52 shown, 87 thin omitted)
- Extraction: 77% EXTRACTED · 23% INFERRED · 0% AMBIGUOUS · INFERRED: 1808 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `f6e186c0`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- Draw
- VulkanRibbonHistoryChecks
- RealisticAssets
- WaterFlowGeometry
- DebugOptions
- com.badlogic.gdx.math.Vector3
- G3djProbe.java
- .renderFrame
- pipeline.py
- GameSettings
- Fish
- .close
- SceneState
- HullRipples
- VulkanWater
- com.badlogic.gdx.graphics.PerspectiveCamera
- .buyUpgrade
- VulkanOcean
- Frame
- SpectralTransform
- pathlib
- ModelValidationTests
- VulkanFlowMotion
- VulkanMaterials
- VulkanRenderer
- GamePlatform
- DebugEvidence
- steps
- Image
- WaveHazard
- build_studies.py
- Key
- Buffer
- .geometry
- WaterLod
- GameSessionTests
- .verify
- Mesh
- Boat
- boat/README.md
- .scenarioResetDoesNotRetainSessionState
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- FishingLine
- GameSession
- Species
- DebugScript
- originals/README.md
- Viewmodel
- main
- json
- VulkanContext
- Dog
- BoatAsset
- Hazard
- VulkanFsr.java
- tempfile
- RepositoryHygieneTests
- VulkanLiquids
- VulkanFsr
- .texture
- Working bangka material sources and reproduction
- VulkanWaterMotion
- .graphics
- MouseLookFilter
- .build
- org.lwjgl.vulkan.VkCommandBuffer
- .windBehavior
- .awaitDisposal
- DebugModeIntegration
- Action
- .create
- VulkanGameHost
- Part
- VulkanModel
- DebugTelemetry
- VulkanWake
- benchmark.py
- StatusEffect
- .main
- GlfwGameGraphics
- FifthTideGame
- WaterHazard
- VulkanContext.java
- VulkanDebugOverlay
- GlfwGameInput
- StrictJson
- .stationReach
- realistic/README.md
- VulkanHudCanvas
- .globalInput
- .reset
- VulkanShapes
- VulkanRenderer.WorldPass
- .clock
- BucketWater
- VulkanFrameHistoryChecks
- Monitor
- .prepare
- .main
- VulkanRenderer.WorldPass
- .newCursor
- VulkanObjectHistoryChecks
- .resource
- VulkanRibbonHistory
- DebugController
- Clipboard
- .render
- com.badlogic.gdx.audio.Sound
- java.awt.image.BufferedImage
- test_benchmark.py
- AudioDirector
- com.badlogic.gdx.math.Matrix4
- TextureSettings
- DebugClock
- .main
- generate_presentation_assets.py
- VulkanBenchmarkTiming
- .main
- VulkanRenderer.WorldPass
- .software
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

## Communities (139 total, 87 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 1 - "Draw"
Cohesion: 0.16
Nodes (5): BucketCycle, Draw, InstanceKey, Placed, VulkanScene

### Community 4 - "WaterFlowGeometry"
Cohesion: 0.09
Nodes (11): FluidGeometry, HullWaterMotion, LeakVisual, BucketCrossing, EventSplash, FlowIdentity, LeakSplash, Parcel (+3 more)

### Community 5 - "DebugOptions"
Cohesion: 0.20
Nodes (5): DebugOptions, DesktopLauncher, RendererOption, VULKAN, RendererOptionChecks

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.16
Nodes (6): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WeatherChecks

### Community 7 - "G3djProbe.java"
Cohesion: 0.10
Nodes (3): BoatAssetChecks, RealisticAssetChecks, G3djProbe

### Community 8 - ".renderFrame"
Cohesion: 0.09
Nodes (4): GameHud, HudCanvas, Image, HudContractScene

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "GameSettings"
Cohesion: 0.12
Nodes (4): Display, GameSettings, SettingsRuntime, SettingsChecks

### Community 11 - "Fish"
Cohesion: 0.18
Nodes (4): Fish, Settlement, Selection, SettlementPlanner

### Community 13 - "SceneState"
Cohesion: 0.10
Nodes (3): BenchmarkSpec, SceneState, SharkVisual

### Community 14 - "HullRipples"
Cohesion: 0.18
Nodes (3): FloodSurface, HullRipples, LiquidGeometryChecks

### Community 18 - ".buyUpgrade"
Cohesion: 0.11
Nodes (8): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer, Wallet

### Community 19 - "VulkanOcean"
Cohesion: 0.09
Nodes (4): CoastField, OceanSpectrum, OceanSurface, VulkanOcean

### Community 22 - "pathlib"
Cohesion: 0.14
Nodes (8): FullRigBoatTests, compile_java(), main(), manifest_line(), main(), main(), diagnostic(), main()

### Community 25 - "VulkanMaterials"
Cohesion: 0.11
Nodes (4): SceneLighting, Surface, VulkanMaterials, SceneLightingChecks

### Community 26 - "VulkanRenderer"
Cohesion: 0.18
Nodes (9): VulkanFrameHistory, VulkanRenderer, VulkanToolIcons, VulkanMotionChecks, VulkanTemporalMaskChecks, VulkanBucketMotionChecks, VulkanFloodMotionChecks, VulkanFlowMotionChecks (+1 more)

### Community 28 - "DebugEvidence"
Cohesion: 0.19
Nodes (3): Capture, DebugEvidence, DebugEvidenceChecks

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "Image"
Cohesion: 0.10
Nodes (5): VulkanMotion, Image, VulkanTemporalDepth, VulkanTemporalMasks, VulkanFsrChecks

### Community 32 - "build_studies.py"
Cohesion: 0.06
Nodes (21): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+13 more)

### Community 33 - "Key"
Cohesion: 0.05
Nodes (29): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+21 more)

### Community 34 - "Buffer"
Cohesion: 0.17
Nodes (3): Buffer, VulkanRibbonMotion, VulkanRain

### Community 35 - ".geometry"
Cohesion: 0.27
Nodes (5): DebugWorldOverlay, Segment, Diagnostics, WaterSample, DebugGeometryChecks

### Community 36 - "WaterLod"
Cohesion: 0.18
Nodes (5): WaterLod, HIGH, LOW, NORMAL, WaterLodChecks

### Community 37 - "GameSessionTests"
Cohesion: 0.09
Nodes (6): DayConfig, FamilyDay, FamilyState, Dawn, CheckedRunnable, GameSessionTests

### Community 40 - "Mesh"
Cohesion: 0.23
Nodes (3): Glyph, VulkanHud, Mesh

### Community 41 - "Boat"
Cohesion: 0.05
Nodes (8): BilgePump, Boat, BoatRoof, CatchCrate, CrateHazard, HazardContext, Hull, SharkHazard

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.08
Nodes (39): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+31 more)

### Community 50 - "FishingLine"
Cohesion: 0.11
Nodes (10): FishingLine, FishingRod, Activity, APPROACHING, BITING, HOOKED, SWIMMING, FishView (+2 more)

### Community 52 - "Species"
Cohesion: 0.08
Nodes (17): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER (+9 more)

### Community 53 - "DebugScript"
Cohesion: 0.22
Nodes (8): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript

### Community 57 - "json"
Cohesion: 0.08
Nodes (16): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+8 more)

### Community 61 - "Hazard"
Cohesion: 0.06
Nodes (13): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+5 more)

### Community 63 - "tempfile"
Cohesion: 0.14
Nodes (3): main(), BuildWorkflowTests, VulkanSoftwareRunnerTests

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 70 - ".graphics"
Cohesion: 0.13
Nodes (11): VertexInput, FLUID, MESH, MODEL, MOTION, NONE, POSITION, POSITION_COLOR (+3 more)

### Community 72 - ".build"
Cohesion: 0.17
Nodes (3): RainGeometry, Sea, RainGeometryChecks

### Community 74 - ".windBehavior"
Cohesion: 0.09
Nodes (7): Fisherman, Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 80 - "Part"
Cohesion: 0.10
Nodes (11): Part, ALERT, BAIT, FLOAT_BODY, FLOAT_STEM, HOOK, LINE, RING (+3 more)

### Community 81 - "VulkanModel"
Cohesion: 0.26
Nodes (4): FlexiblePart, Material, Part, VulkanModel

### Community 84 - "benchmark.py"
Cohesion: 0.29
Nodes (11): analyze_run(), command_output(), hazard(), inventory(), java_executable(), main(), metrics(), native_command() (+3 more)

### Community 86 - ".main"
Cohesion: 0.19
Nodes (5): VulkanIntegrationTests, VulkanMsaaChecks, VulkanSoftwareChecks, VulkanTemporalDepthChecks, VulkanWaterMotionChecks

### Community 88 - "FifthTideGame"
Cohesion: 0.05
Nodes (21): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+13 more)

### Community 96 - "VulkanHudCanvas"
Cohesion: 0.06
Nodes (6): VulkanGamePlatform, Range, Region, Texture, VulkanHudCanvas, BitmapFont

### Community 98 - ".reset"
Cohesion: 0.22
Nodes (4): DebugScenario, CALM, FISHING, ROUGH

### Community 100 - "VulkanShapes"
Cohesion: 0.22
Nodes (3): Obstruction, Surface, VulkanShapes

### Community 114 - ".resource"
Cohesion: 0.20
Nodes (3): CpuRig, ClasspathFile, CpuRigChecks

### Community 116 - "DebugController"
Cohesion: 0.38
Nodes (5): DebugController, Overlay, FISHING, SPATIAL, WATER

### Community 126 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.24
Nodes (4): Frame, Input, Motion, VulkanObjectHistory

### Community 130 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

## Knowledge Gaps
- **123 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+118 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 588 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **87 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `com.badlogic.gdx.math.Vector3`, `.renderFrame`, `GameSettings`, `Fish`, `SceneState`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `GamePlatform`, `DebugEvidence`, `Key`, `WaterLod`, `GameSessionTests`, `GameSession`, `Species`, `DebugScript`, `Hazard`, `list`, `MouseLookFilter`, `.windBehavior`, `.create`, `VulkanGameHost`, `DebugTelemetry`, `.stationReach`, `.globalInput`, `.clock`, `BenchmarkMain.java`, `DebugController`, `AudioDirector`?**
  _High betweenness centrality (0.326) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _123 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `WaterFlowGeometry` be split into smaller, more focused modules?**
  _Cohesion score 0.09468599033816426 - nodes in this community are weakly interconnected._
- **Why does `VulkanGameHost` connect `VulkanGameHost` to `VulkanHudCanvas`, `VulkanRenderer`, `DebugOptions`, `.verify`, `GameSettings`, `.create`, `BenchmarkMain.java`, `Clipboard`, `GlfwGameGraphics`, `FifthTideGame`, `VulkanContext`, `GlfwGameInput`?**
  _High betweenness centrality (0.127) - this node is a cross-community bridge._
- **Should `G3djProbe.java` be split into smaller, more focused modules?**
  _Cohesion score 0.10037878787878787 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `.globalInput`, `.reset`, `list`, `GameSessionTests`, `.renderFrame`, `Boat`, `.windBehavior`, `.scenarioResetDoesNotRetainSessionState`, `Fish`, `FishingLine`, `.buyUpgrade`, `DebugController`, `FifthTideGame`, `Hazard`?**
  _High betweenness centrality (0.126) - this node is a cross-community bridge._
- **Should `.renderFrame` be split into smaller, more focused modules?**
  _Cohesion score 0.09194053208137715 - nodes in this community are weakly interconnected._