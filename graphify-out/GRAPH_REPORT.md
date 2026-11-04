# Graph Report - vulkan  (2026-11-04)

## Corpus Check
- 232 files · ~96,346 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 69 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 8)

## Summary
- 2829 nodes · 7971 edges · 142 communities (56 shown, 86 thin omitted)
- Extraction: 77% EXTRACTED · 23% INFERRED · 0% AMBIGUOUS · INFERRED: 1808 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `e35dfed3`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- Species
- VulkanRibbonHistoryChecks
- RealisticAssets
- WaterFlowGeometry
- HazardContext
- com.badlogic.gdx.math.Vector3
- VulkanScene
- GameHud
- pipeline.py
- GameSettings
- .main
- Mesh
- .parse
- HullRipples
- Tool
- .draw
- com.badlogic.gdx.graphics.PerspectiveCamera
- .verify
- VulkanOcean
- Frame
- SpectralTransform
- test_fsr_runtime.py
- ModelValidationTests
- .software
- VulkanMaterials
- VulkanRenderer
- .globalInput
- DebugEvidence
- steps
- Image
- build_studies.py
- DebugOptions
- Key
- VulkanContext
- .geometry
- VulkanWater
- .phase
- Buffer
- .upgradeLevel
- boat/README.md
- org.lwjgl.vulkan.VkCommandBuffer
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- FishingLine
- GameSession
- G3djProbe.java
- MouseLookFilter
- originals/README.md
- VulkanObjectHistory
- subprocess
- json
- VulkanContext
- Dog
- BoatAsset
- Hazard
- build_boat.py
- VulkanModel
- DebugController
- VulkanFluid
- VulkanFsr
- .validateNode
- Working bangka material sources and reproduction
- SceneState
- org.lwjgl.system.MemoryStack
- mathutils
- .build
- VulkanWaterMotion
- .windBehavior
- .awaitDisposal
- DebugModeIntegration
- Action
- CoastField
- VulkanGameHost
- Part
- GameSessionTests
- WaveHazard
- CrateHazard
- benchmark.py
- .day
- DebugScript
- GlfwGameGraphics
- FifthTideGame
- WaterHazard
- VulkanContext.java
- Phase
- GlfwGameInput
- .update
- .prepare
- realistic/README.md
- VulkanHudCanvas
- SharkHazard
- .scenarioResetDoesNotRetainSessionState
- TyphoonHazard
- VulkanRenderer.WorldPass
- generate_presentation_assets.py
- .main
- VulkanFrameHistoryChecks
- Monitor
- StrictJson
- BenchmarkChecks
- AudioDirectorChecks.java
- VulkanRenderer.WorldPass
- DebugScriptRunner
- .newCursor
- TextureCache
- .resource
- VulkanFsr.java
- GamePlatform
- Clipboard
- .render
- FifthTideGame.java
- Draw
- main
- .overlay
- .walletRules
- VulkanBenchmarkTiming
- .create
- LeakHazard
- TextureSettings
- .verify
- VulkanBreakers
- AudioDirector
- SceneState
- VulkanRenderer.WorldPass
- HeldInputGate
- BundleSafetyTests
- SOURCES.md

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 119 edges
2. `FifthTideGame` - 105 edges
3. `VulkanRenderer` - 104 edges
4. `VulkanContext` - 85 edges
5. `GameSessionTests` - 83 edges
6. `GlfwGameGraphics` - 72 edges
7. `GameSettings` - 67 edges
8. `VulkanWater` - 67 edges
9. `SceneState` - 59 edges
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

## Communities (142 total, 86 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.17
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 1 - "Species"
Cohesion: 0.08
Nodes (17): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER (+9 more)

### Community 4 - "WaterFlowGeometry"
Cohesion: 0.13
Nodes (9): BucketCrossing, EventSplash, FlowIdentity, LeakSplash, Parcel, Surface, WaterFlowGeometry, WaterFlowMath (+1 more)

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.16
Nodes (5): Index, Placed, Triangle, WeatherSurfaces, WeatherChecks

### Community 7 - "VulkanScene"
Cohesion: 0.16
Nodes (4): BucketCycle, Placed, VulkanScene, VulkanShapes

### Community 8 - "GameHud"
Cohesion: 0.10
Nodes (4): GameHud, HudCanvas, Image, HudContractScene

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "GameSettings"
Cohesion: 0.08
Nodes (6): Display, GameSettings, SettingsRuntime, Host, SettingsMenu, SettingsChecks

### Community 11 - ".main"
Cohesion: 0.18
Nodes (4): VulkanIntegrationTests, VulkanMsaaChecks, VulkanSoftwareChecks, VulkanWaterMotionChecks

### Community 12 - "Mesh"
Cohesion: 0.23
Nodes (3): Glyph, VulkanHud, Mesh

### Community 14 - "HullRipples"
Cohesion: 0.13
Nodes (6): FloodSurface, HullRipples, HullWaterMotion, BoatAssetChecks, LiquidGeometryChecks, WaterFlowChecks

### Community 15 - "Tool"
Cohesion: 0.16
Nodes (6): Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 17 - "com.badlogic.gdx.graphics.PerspectiveCamera"
Cohesion: 0.15
Nodes (4): BoatPresentation, Obstruction, Surface, FluidGeometry

### Community 20 - "Frame"
Cohesion: 0.07
Nodes (3): Frame, VulkanFrameHistory, VulkanWorldView

### Community 22 - "test_fsr_runtime.py"
Cohesion: 0.09
Nodes (4): collect_files(), FsrRuntimeTests, RepositoryHygieneTests, VulkanSoftwareRunnerTests

### Community 25 - "VulkanMaterials"
Cohesion: 0.12
Nodes (4): SceneLighting, Surface, VulkanMaterials, VulkanMaterialChecks

### Community 26 - "VulkanRenderer"
Cohesion: 0.15
Nodes (9): VulkanRenderer, VulkanToolIcons, VulkanMotionChecks, VulkanTemporalDepthChecks, VulkanTemporalMaskChecks, VulkanBucketMotionChecks, VulkanFloodMotionChecks, VulkanFlowMotionChecks (+1 more)

### Community 28 - "DebugEvidence"
Cohesion: 0.16
Nodes (3): Capture, DebugEvidence, DebugEvidenceChecks

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "Image"
Cohesion: 0.09
Nodes (4): Image, VulkanResources, VulkanTemporalDepth, VulkanFsrChecks

### Community 31 - "build_studies.py"
Cohesion: 0.15
Nodes (11): apply(), bamboo_piece(), box(), cylinder(), light(), material(), mathnode(), mesh_digest() (+3 more)

### Community 32 - "DebugOptions"
Cohesion: 0.20
Nodes (5): DebugOptions, DesktopLauncher, RendererOption, VULKAN, RendererOptionChecks

### Community 33 - "Key"
Cohesion: 0.07
Nodes (26): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+18 more)

### Community 34 - "VulkanContext"
Cohesion: 0.08
Nodes (12): VertexInput, FLUID, MESH, MODEL, MOTION, NONE, POSITION, POSITION_COLOR (+4 more)

### Community 35 - ".geometry"
Cohesion: 0.17
Nodes (5): BoatDeck, Position, DebugWorldOverlay, Segment, DebugGeometryChecks

### Community 36 - "VulkanWater"
Cohesion: 0.18
Nodes (5): VulkanWater, WaterLod, HIGH, LOW, NORMAL

### Community 37 - ".phase"
Cohesion: 0.15
Nodes (3): FamilyDay, FamilyState, Dawn

### Community 40 - "Buffer"
Cohesion: 0.09
Nodes (6): VulkanCompute, VulkanMotion, Buffer, VulkanRibbonMotion, VulkanCaustics, VulkanWake

### Community 41 - ".upgradeLevel"
Cohesion: 0.06
Nodes (10): BilgePump, CatchCrate, Hull, UpgradeId, CRATE, HULL, PUMP, ROD (+2 more)

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.08
Nodes (39): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+31 more)

### Community 50 - "FishingLine"
Cohesion: 0.14
Nodes (4): FishingLine, FishingRod, Ocean, Swimmer

### Community 52 - "G3djProbe.java"
Cohesion: 0.08
Nodes (3): ClasspathFile, RealisticAssetChecks, VulkanShaderSourceChecks

### Community 55 - "VulkanObjectHistory"
Cohesion: 0.14
Nodes (6): BucketWater, Frame, Input, Motion, VulkanObjectHistory, VulkanObjectHistoryChecks

### Community 56 - "subprocess"
Cohesion: 0.10
Nodes (10): FullRigBoatTests, compile_java(), main(), manifest_line(), main(), BuildWorkflowTests, main(), main() (+2 more)

### Community 57 - "json"
Cohesion: 0.11
Nodes (14): bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download(), fetch_fsr() (+6 more)

### Community 61 - "Hazard"
Cohesion: 0.12
Nodes (10): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+2 more)

### Community 62 - "build_boat.py"
Cohesion: 0.16
Nodes (10): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+2 more)

### Community 63 - "VulkanModel"
Cohesion: 0.24
Nodes (4): FlexiblePart, Material, Part, VulkanModel

### Community 64 - "DebugController"
Cohesion: 0.20
Nodes (5): DebugController, DebugScenario, CALM, FISHING, ROUGH

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 72 - ".build"
Cohesion: 0.17
Nodes (3): RainGeometry, Sea, RainGeometryChecks

### Community 74 - ".windBehavior"
Cohesion: 0.05
Nodes (8): BoatRoof, Fish, Fisherman, HeatStatus, Settlement, Selection, SettlementPlanner, StatusEffect

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 80 - "Part"
Cohesion: 0.10
Nodes (11): Part, ALERT, BAIT, FLOAT_BODY, FLOAT_STEM, HOOK, LINE, RING (+3 more)

### Community 81 - "GameSessionTests"
Cohesion: 0.08
Nodes (3): Boat, CheckedRunnable, GameSessionTests

### Community 84 - "benchmark.py"
Cohesion: 0.21
Nodes (16): analyze_run(), command_output(), compare_images(), compare_runs(), hazard(), inventory(), java_executable(), main() (+8 more)

### Community 86 - "DebugScript"
Cohesion: 0.22
Nodes (8): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript

### Community 88 - "FifthTideGame"
Cohesion: 0.07
Nodes (12): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+4 more)

### Community 91 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 94 - ".prepare"
Cohesion: 0.14
Nodes (3): Frame, VulkanRibbonHistory, VulkanRain

### Community 96 - "VulkanHudCanvas"
Cohesion: 0.06
Nodes (6): VulkanGamePlatform, Range, Region, Texture, VulkanHudCanvas, BitmapFont

### Community 102 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

### Community 116 - "GamePlatform"
Cohesion: 0.09
Nodes (3): DebugTelemetry, Input, GamePlatform

### Community 122 - ".overlay"
Cohesion: 0.43
Nodes (4): Overlay, FISHING, SPATIAL, WATER

### Community 125 - ".create"
Cohesion: 0.07
Nodes (5): InputAdapter, SettingsStore, Diagnostics, WaterSample, WorldView

### Community 132 - "SceneState"
Cohesion: 0.09
Nodes (13): BenchmarkMain, BenchmarkSpec, Activity, APPROACHING, BITING, HOOKED, SWIMMING, FishView (+5 more)

## Knowledge Gaps
- **123 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+118 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 593 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **86 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `Species`, `AudioDirector`, `WaterFlowGeometry`, `SceneState`, `HeldInputGate`, `GameHud`, `GameSettings`, `Tool`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `.globalInput`, `DebugEvidence`, `VulkanWater`, `GameSession`, `MouseLookFilter`, `Hazard`, `DebugController`, `.windBehavior`, `VulkanGameHost`, `DebugScript`, `Phase`, `DebugScriptRunner`, `GamePlatform`, `FifthTideGame.java`, `.create`?**
  _High betweenness centrality (0.317) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _123 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Species` be split into smaller, more focused modules?**
  _Cohesion score 0.08 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `DebugController`, `.scenarioResetDoesNotRetainSessionState`, `list`, `.phase`, `HazardContext`, `GameHud`, `.upgradeLevel`, `.windBehavior`, `.walletRules`, `GameSessionTests`, `FishingLine`, `.day`, `FifthTideGame`, `Phase`, `Hazard`?**
  _High betweenness centrality (0.139) - this node is a cross-community bridge._
- **Should `WaterFlowGeometry` be split into smaller, more focused modules?**
  _Cohesion score 0.13333333333333333 - nodes in this community are weakly interconnected._
- **Why does `VulkanGameHost` connect `VulkanGameHost` to `DebugOptions`, `VulkanHudCanvas`, `VulkanRenderer`, `GameSettings`, `.verify`, `FifthTideGame.java`, `Clipboard`, `GlfwGameGraphics`, `FifthTideGame`, `VulkanContext`, `GlfwGameInput`, `.create`?**
  _High betweenness centrality (0.134) - this node is a cross-community bridge._
- **Should `GameHud` be split into smaller, more focused modules?**
  _Cohesion score 0.09633649932157395 - nodes in this community are weakly interconnected._