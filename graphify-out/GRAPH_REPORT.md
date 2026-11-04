# Graph Report - vulkan  (2026-11-04)

## Corpus Check
- 232 files · ~95,587 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 69 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 8)

## Summary
- 2819 nodes · 7948 edges · 143 communities (54 shown, 89 thin omitted)
- Extraction: 77% EXTRACTED · 23% INFERRED · 0% AMBIGUOUS · INFERRED: 1808 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `9ad781b7`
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
- Fish
- .draw
- HullRipples
- DayConfig
- .resource
- com.badlogic.gdx.graphics.PerspectiveCamera
- .buyUpgrade
- VulkanOcean
- Frame
- SpectralTransform
- pathlib
- ModelValidationTests
- .write
- VulkanMaterials
- VulkanRenderer
- GamePlatform
- DebugEvidence
- steps
- Image
- .waveBehavior
- build_studies.py
- Key
- VulkanContext
- .geometry
- VulkanWater
- GameSessionTests
- util
- .verify
- Buffer
- Boat
- boat/README.md
- VulkanRibbonMotion
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- FishingLine
- GameSession
- G3djProbe.java
- .resetDebugScenario
- originals/README.md
- com.badlogic.gdx.math.Matrix4
- main
- json
- Dog
- BoatAsset
- Hazard
- WindowsMonitorNames
- BenchmarkChecks
- RepositoryHygieneTests
- VulkanLiquids
- VulkanFsr
- .main
- Working bangka material sources and reproduction
- Override
- .graphics
- MouseLookFilter
- .build
- VulkanWorldView
- .windBehavior
- DebugModeIntegration
- Action
- .create
- VulkanGameHost
- Part
- .easierEconomy
- DebugTelemetry
- VulkanGamePlatform
- benchmark.py
- StatusEffect
- VulkanScene
- GlfwGameGraphics
- FifthTideGame
- WaterHazard
- VulkanContext.java
- Phase
- GlfwGameInput
- BlenderEndToEndTests
- list
- realistic/README.md
- VulkanHudCanvas
- .globalInput
- DebugController
- VulkanWake
- VulkanRenderer.WorldPass
- .renderFrame
- OceanSpectrum
- VulkanFrameHistoryChecks
- Monitor
- .prepare
- Draw
- VulkanRenderer.WorldPass
- .newCursor
- .image
- .resource
- DebugOptions
- Clipboard
- .render
- com.badlogic.gdx.audio.Sound
- VulkanBenchmarkTiming
- AudioDirector
- com.badlogic.gdx.math.Matrix4
- TextureSettings
- .verify
- WakeEvents
- CheckedRunnable
- .main
- VulkanFlowMotionChecks
- VulkanRenderer.WorldPass
- .software
- BundleSafetyTests
- VulkanSoftwareRunnerTests
- .software
- FsrRuntimeTests
- FullRigBoatTests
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

## Communities (143 total, 89 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.22
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 1 - "Mesh"
Cohesion: 0.16
Nodes (5): Surface, Glyph, VulkanHud, Mesh, VulkanShapes

### Community 4 - "WaterFlowGeometry"
Cohesion: 0.13
Nodes (9): LeakVisual, BucketCrossing, EventSplash, FlowIdentity, LeakSplash, Parcel, Surface, WaterFlowGeometry (+1 more)

### Community 5 - "DebugScript"
Cohesion: 0.14
Nodes (10): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript (+2 more)

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.16
Nodes (6): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WeatherChecks

### Community 7 - "VulkanModel"
Cohesion: 0.17
Nodes (4): FlexiblePart, Material, Part, VulkanModel

### Community 8 - ".renderFrame"
Cohesion: 0.10
Nodes (4): GameHud, HudCanvas, Image, HudContractScene

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "GameSettings"
Cohesion: 0.15
Nodes (3): Display, GameSettings, SettingsChecks

### Community 11 - "Fish"
Cohesion: 0.15
Nodes (4): Fish, Settlement, Selection, SettlementPlanner

### Community 14 - "HullRipples"
Cohesion: 0.15
Nodes (5): FloodSurface, HullRipples, HullWaterMotion, BoatAssetChecks, LiquidGeometryChecks

### Community 17 - "com.badlogic.gdx.graphics.PerspectiveCamera"
Cohesion: 0.08
Nodes (7): BenchmarkSpec, BoatPresentation, Obstruction, SceneLighting, SceneState, SharkVisual, SceneLightingChecks

### Community 18 - ".buyUpgrade"
Cohesion: 0.15
Nodes (7): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer

### Community 19 - "VulkanOcean"
Cohesion: 0.11
Nodes (3): CoastField, OceanSurface, VulkanOcean

### Community 22 - "pathlib"
Cohesion: 0.08
Nodes (9): compile_java(), main(), manifest_line(), main(), BuildWorkflowTests, main(), main(), diagnostic() (+1 more)

### Community 25 - "VulkanMaterials"
Cohesion: 0.14
Nodes (3): VulkanDebugOverlay, Surface, VulkanMaterials

### Community 26 - "VulkanRenderer"
Cohesion: 0.15
Nodes (9): VulkanFrameHistory, VulkanRenderer, VulkanToolIcons, VulkanMotionChecks, VulkanTemporalDepthChecks, VulkanTemporalMaskChecks, VulkanBucketMotionChecks, VulkanFloodMotionChecks (+1 more)

### Community 28 - "DebugEvidence"
Cohesion: 0.19
Nodes (3): Capture, DebugEvidence, DebugEvidenceChecks

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "Image"
Cohesion: 0.14
Nodes (3): Image, VulkanResources, VulkanFsrChecks

### Community 31 - ".waveBehavior"
Cohesion: 0.11
Nodes (3): CrateHazard, HazardContext, WaveHazard

### Community 32 - "build_studies.py"
Cohesion: 0.16
Nodes (10): apply(), bamboo_piece(), box(), cylinder(), light(), material(), mathnode(), node() (+2 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (26): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+18 more)

### Community 34 - "VulkanContext"
Cohesion: 0.09
Nodes (4): VulkanContext, VulkanTemporalDepth, VulkanTemporalMasks, VulkanStructChecks

### Community 35 - ".geometry"
Cohesion: 0.25
Nodes (5): DebugWorldOverlay, Segment, Diagnostics, WaterSample, DebugGeometryChecks

### Community 36 - "VulkanWater"
Cohesion: 0.08
Nodes (7): VulkanWater, VulkanWaterMotion, WaterLod, HIGH, LOW, NORMAL, WaterLodChecks

### Community 40 - "Buffer"
Cohesion: 0.12
Nodes (3): VulkanMotion, Buffer, VulkanCaustics

### Community 41 - "Boat"
Cohesion: 0.08
Nodes (5): BilgePump, Boat, BoatRoof, CatchCrate, Hull

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.05
Nodes (52): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+44 more)

### Community 50 - "FishingLine"
Cohesion: 0.06
Nodes (27): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER (+19 more)

### Community 52 - "G3djProbe.java"
Cohesion: 0.10
Nodes (3): ClasspathFile, RealisticAssetChecks, G3djProbe

### Community 55 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.16
Nodes (3): BucketWater, Viewmodel, WaterFlowChecks

### Community 57 - "json"
Cohesion: 0.10
Nodes (15): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+7 more)

### Community 61 - "Hazard"
Cohesion: 0.05
Nodes (14): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+6 more)

### Community 67 - ".main"
Cohesion: 0.13
Nodes (4): VulkanIntegrationTests, VulkanMsaaChecks, VulkanSoftwareChecks, VulkanWaterMotionChecks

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
Cohesion: 0.07
Nodes (8): Position, Fisherman, Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 80 - "Part"
Cohesion: 0.10
Nodes (11): Part, ALERT, BAIT, FLOAT_BODY, FLOAT_STEM, HOOK, LINE, RING (+3 more)

### Community 81 - ".easierEconomy"
Cohesion: 0.15
Nodes (3): FamilyDay, FamilyState, Wallet

### Community 84 - "benchmark.py"
Cohesion: 0.23
Nodes (13): analyze_run(), command_output(), hazard(), inventory(), java_executable(), main(), metrics(), native_command() (+5 more)

### Community 86 - "VulkanScene"
Cohesion: 0.25
Nodes (3): BucketCycle, Placed, VulkanScene

### Community 88 - "FifthTideGame"
Cohesion: 0.08
Nodes (12): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+4 more)

### Community 91 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 93 - "BlenderEndToEndTests"
Cohesion: 0.16
Nodes (3): p(), BlenderEndToEndTests, SyntheticBlenderTests

### Community 96 - "VulkanHudCanvas"
Cohesion: 0.16
Nodes (5): Range, Region, Texture, VulkanHudCanvas, BitmapFont

### Community 98 - "DebugController"
Cohesion: 0.14
Nodes (9): DebugController, Overlay, FISHING, SPATIAL, WATER, DebugScenario, CALM, FISHING (+1 more)

### Community 100 - "VulkanWake"
Cohesion: 0.16
Nodes (3): VulkanCompute, VulkanWake, VulkanShaderSourceChecks

### Community 102 - ".renderFrame"
Cohesion: 0.13
Nodes (4): DebugClock, DebugScriptRunner, DebugModeChecks, DebugScriptIntegrationChecks

### Community 107 - ".prepare"
Cohesion: 0.23
Nodes (3): Frame, VulkanRibbonHistory, FlowHistoryChecks

### Community 116 - "DebugOptions"
Cohesion: 0.20
Nodes (5): DebugOptions, DesktopLauncher, RendererOption, VULKAN, RendererOptionChecks

### Community 126 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.18
Nodes (5): Frame, Input, Motion, VulkanObjectHistory, VulkanObjectHistoryChecks

## Knowledge Gaps
- **123 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+118 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 588 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **89 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `DebugScript`, `com.badlogic.gdx.math.Vector3`, `.renderFrame`, `GameSettings`, `Fish`, `.draw`, `.renderFrame`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `GamePlatform`, `DebugEvidence`, `VulkanWater`, `GameSessionTests`, `FishingLine`, `GameSession`, `.resetDebugScenario`, `Hazard`, `list`, `Override`, `MouseLookFilter`, `.windBehavior`, `.create`, `VulkanGameHost`, `DebugTelemetry`, `Phase`, `.globalInput`, `DebugController`, `.renderFrame`, `AudioDirector`?**
  _High betweenness centrality (0.309) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _123 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `WaterFlowGeometry` be split into smaller, more focused modules?**
  _Cohesion score 0.12941176470588237 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `DebugController`, `list`, `GameSessionTests`, `.renderFrame`, `.renderFrame`, `Boat`, `.windBehavior`, `Fish`, `.renderFrame`, `.easierEconomy`, `FishingLine`, `.buyUpgrade`, `FifthTideGame`, `Phase`, `Hazard`, `.waveBehavior`?**
  _High betweenness centrality (0.131) - this node is a cross-community bridge._
- **Should `DebugScript` be split into smaller, more focused modules?**
  _Cohesion score 0.1402116402116402 - nodes in this community are weakly interconnected._
- **Why does `VulkanGameHost` connect `VulkanGameHost` to `VulkanContext`, `list`, `DebugScript`, `.verify`, `.create`, `VulkanGamePlatform`, `DebugOptions`, `Clipboard`, `GlfwGameGraphics`, `FifthTideGame`, `VulkanRenderer`, `GamePlatform`, `GlfwGameInput`?**
  _High betweenness centrality (0.122) - this node is a cross-community bridge._
- **Should `.renderFrame` be split into smaller, more focused modules?**
  _Cohesion score 0.10374149659863946 - nodes in this community are weakly interconnected._