# Graph Report - vulkan  (2026-11-04)

## Corpus Check
- 232 files · ~95,734 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 69 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 8)

## Summary
- 2823 nodes · 7956 edges · 134 communities (55 shown, 79 thin omitted)
- Extraction: 77% EXTRACTED · 23% INFERRED · 0% AMBIGUOUS · INFERRED: 1808 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `b18aa47f`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- Draw
- VulkanRibbonHistoryChecks
- RealisticAssets
- WaterFlowGeometry
- HazardContext
- com.badlogic.gdx.math.Vector3
- VulkanModel
- .renderFrame
- pipeline.py
- GameSettings
- shaderc
- .create
- WaterLod
- HullRipples
- VulkanRain
- com.badlogic.gdx.graphics.PerspectiveCamera
- .buyUpgrade
- VulkanOcean
- Frame
- SpectralTransform
- pathlib
- ModelValidationTests
- com.badlogic.gdx.math.Matrix4
- VulkanMaterials
- VulkanRenderer
- .draw
- DebugEvidence
- steps
- Image
- build_studies.py
- build_boat.py
- Key
- VulkanRenderer
- .geometry
- VulkanWater
- .phase
- .verify
- Buffer
- Boat
- boat/README.md
- org.lwjgl.vulkan.VkCommandBuffer
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- FishingLine
- G3djProbe.java
- .create
- originals/README.md
- VulkanObjectHistory
- subprocess
- json
- VulkanContext
- Dog
- BoatAsset
- Hazard
- .write
- VulkanFlowMotion
- RepositoryHygieneTests
- VulkanFluid
- VulkanFsr
- .main
- Working bangka material sources and reproduction
- SceneState
- .graphics
- SettingsRuntime
- .build
- VulkanWorldView
- .windBehavior
- .awaitDisposal
- DebugModeIntegration
- Action
- CoastField
- VulkanGameHost
- Part
- Fish
- DebugTelemetry
- VulkanWake
- benchmark.py
- GameSession
- VulkanScene
- GlfwGameGraphics
- FifthTideGame
- WaterHazard
- VulkanContext.java
- Phase
- GlfwGameInput
- VulkanHud
- .prepare
- realistic/README.md
- VulkanHudCanvas
- .globalInput
- DebugController
- VulkanBreakers
- VulkanRenderer.WorldPass
- generate_presentation_assets.py
- TextureCache
- VulkanFrameHistoryChecks
- Monitor
- .prepare
- main
- VulkanRenderer.WorldPass
- .newCursor
- .resource
- BenchmarkMain.java
- DebugScript
- Clipboard
- .render
- AudioDirector
- VulkanBenchmarkTiming
- .isPlaying
- LeakHazard
- TextureSettings
- .verify
- .main
- VulkanRenderer.WorldPass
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

## Communities (134 total, 79 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.22
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 1 - "Draw"
Cohesion: 0.18
Nodes (5): Surface, Draw, InstanceKey, Mesh, VulkanShapes

### Community 4 - "WaterFlowGeometry"
Cohesion: 0.13
Nodes (9): HullWaterMotion, BucketCrossing, EventSplash, FlowIdentity, LeakSplash, Parcel, Surface, WaterFlowGeometry (+1 more)

### Community 5 - "HazardContext"
Cohesion: 0.07
Nodes (5): CrateHazard, HazardContext, HeatwaveHazard, TyphoonHazard, WaveHazard

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.15
Nodes (6): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WeatherChecks

### Community 7 - "VulkanModel"
Cohesion: 0.18
Nodes (5): Surface, FlexiblePart, Material, Part, VulkanModel

### Community 8 - ".renderFrame"
Cohesion: 0.09
Nodes (4): GameHud, HudCanvas, Image, HudContractScene

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "GameSettings"
Cohesion: 0.16
Nodes (3): Display, GameSettings, SettingsChecks

### Community 12 - ".create"
Cohesion: 0.08
Nodes (3): SettingsStore, GamePlatform, WaterLodChecks

### Community 13 - "WaterLod"
Cohesion: 0.29
Nodes (4): WaterLod, HIGH, LOW, NORMAL

### Community 14 - "HullRipples"
Cohesion: 0.14
Nodes (4): FloodSurface, HullRipples, LiquidGeometryChecks, WaterFlowChecks

### Community 18 - ".buyUpgrade"
Cohesion: 0.11
Nodes (8): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer, Wallet

### Community 22 - "pathlib"
Cohesion: 0.07
Nodes (5): FullRigBoatTests, BundleSafetyTests, BenchmarkChecks, FsrRuntimeTests, VulkanSoftwareRunnerTests

### Community 26 - "VulkanRenderer"
Cohesion: 0.18
Nodes (7): VulkanFrameHistory, VulkanMotionChecks, VulkanTemporalMaskChecks, VulkanBucketMotionChecks, VulkanFloodMotionChecks, VulkanFlowMotionChecks, VulkanRainMotionChecks

### Community 28 - "DebugEvidence"
Cohesion: 0.19
Nodes (3): Capture, DebugEvidence, DebugEvidenceChecks

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "Image"
Cohesion: 0.10
Nodes (5): Image, VulkanResources, VulkanTemporalDepth, VulkanToolIcons, VulkanFsrChecks

### Community 31 - "build_studies.py"
Cohesion: 0.16
Nodes (10): apply(), bamboo_piece(), box(), cylinder(), light(), material(), mathnode(), node() (+2 more)

### Community 32 - "build_boat.py"
Cohesion: 0.16
Nodes (10): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+2 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (26): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+18 more)

### Community 34 - "VulkanRenderer"
Cohesion: 0.09
Nodes (3): VulkanRenderer, VulkanTemporalMasks, VulkanStructChecks

### Community 35 - ".geometry"
Cohesion: 0.25
Nodes (5): DebugWorldOverlay, Segment, Diagnostics, WaterSample, DebugGeometryChecks

### Community 37 - ".phase"
Cohesion: 0.10
Nodes (5): FamilyDay, FamilyState, Settlement, CheckedRunnable, GameSessionTests

### Community 40 - "Buffer"
Cohesion: 0.13
Nodes (4): VulkanMotion, Buffer, VulkanCaustics, VulkanWaterMotion

### Community 41 - "Boat"
Cohesion: 0.07
Nodes (6): BilgePump, Boat, BoatRoof, CatchCrate, Hull, SharkHazard

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.06
Nodes (42): FloodGeometry, RodDeformation, RodDeformationChecks, export_tool(), frame(), hammer_material(), main(), material_data() (+34 more)

### Community 50 - "FishingLine"
Cohesion: 0.06
Nodes (27): Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL, SNAPPER (+19 more)

### Community 52 - "G3djProbe.java"
Cohesion: 0.10
Nodes (3): BoatAssetChecks, RealisticAssetChecks, G3djProbe

### Community 53 - ".create"
Cohesion: 0.10
Nodes (4): HeldInputGate, Motion, MouseLookFilter, WorldView

### Community 55 - "VulkanObjectHistory"
Cohesion: 0.18
Nodes (5): Frame, Input, Motion, VulkanObjectHistory, VulkanObjectHistoryChecks

### Community 56 - "subprocess"
Cohesion: 0.12
Nodes (9): compile_java(), main(), manifest_line(), main(), BuildWorkflowTests, main(), main(), diagnostic() (+1 more)

### Community 57 - "json"
Cohesion: 0.09
Nodes (15): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+7 more)

### Community 61 - "Hazard"
Cohesion: 0.08
Nodes (12): BoatDeck, Position, Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK (+4 more)

### Community 67 - ".main"
Cohesion: 0.18
Nodes (5): VulkanIntegrationTests, VulkanMsaaChecks, VulkanSoftwareChecks, VulkanTemporalDepthChecks, VulkanWaterMotionChecks

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "SceneState"
Cohesion: 0.08
Nodes (7): BenchmarkSpec, SceneLighting, LeakVisual, SceneState, SharkVisual, WakeEvents, SceneLightingChecks

### Community 70 - ".graphics"
Cohesion: 0.13
Nodes (11): VertexInput, FLUID, MESH, MODEL, MOTION, NONE, POSITION, POSITION_COLOR (+3 more)

### Community 72 - ".build"
Cohesion: 0.17
Nodes (3): RainGeometry, Sea, RainGeometryChecks

### Community 74 - ".windBehavior"
Cohesion: 0.07
Nodes (9): Fisherman, HeatStatus, StatusEffect, Tool, BUCKET, HAMMER, ROD, SPEAR (+1 more)

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 80 - "Part"
Cohesion: 0.10
Nodes (11): Part, ALERT, BAIT, FLOAT_BODY, FLOAT_STEM, HOOK, LINE, RING (+3 more)

### Community 81 - "Fish"
Cohesion: 0.14
Nodes (3): Fish, Selection, SettlementPlanner

### Community 84 - "benchmark.py"
Cohesion: 0.22
Nodes (14): analyze_run(), command_output(), compare_images(), hazard(), inventory(), java_executable(), main(), metrics() (+6 more)

### Community 85 - "GameSession"
Cohesion: 0.10
Nodes (3): DayConfig, Dawn, GameSession

### Community 86 - "VulkanScene"
Cohesion: 0.24
Nodes (3): BucketCycle, Placed, VulkanScene

### Community 88 - "FifthTideGame"
Cohesion: 0.10
Nodes (12): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+4 more)

### Community 91 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 96 - "VulkanHudCanvas"
Cohesion: 0.06
Nodes (6): VulkanGamePlatform, Range, Region, Texture, VulkanHudCanvas, BitmapFont

### Community 98 - "DebugController"
Cohesion: 0.08
Nodes (12): DebugClock, DebugController, Overlay, FISHING, SPATIAL, WATER, DebugScenario, CALM (+4 more)

### Community 102 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

### Community 114 - ".resource"
Cohesion: 0.17
Nodes (3): CpuRig, ClasspathFile, CpuRigChecks

### Community 116 - "DebugScript"
Cohesion: 0.08
Nodes (16): DebugOptions, Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command (+8 more)

### Community 118 - ".render"
Cohesion: 0.12
Nodes (3): WorldPass, VulkanEffectsChecks, VulkanLiquidChecks

### Community 119 - "AudioDirector"
Cohesion: 0.21
Nodes (3): AudioDirector, AudioDirectorChecks, Voice

## Knowledge Gaps
- **123 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+118 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 590 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **79 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `com.badlogic.gdx.math.Vector3`, `.renderFrame`, `GameSettings`, `.create`, `WaterLod`, `.renderFrame`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `.draw`, `DebugEvidence`, `.phase`, `util`, `FishingLine`, `GameSession`, `.create`, `Hazard`, `list`, `SceneState`, `SettingsRuntime`, `.windBehavior`, `VulkanGameHost`, `Fish`, `DebugTelemetry`, `GameSession`, `Phase`, `.globalInput`, `DebugController`, `.VulkanGameHost`, `DebugScript`, `AudioDirector`, `.isPlaying`?**
  _High betweenness centrality (0.320) - this node is a cross-community bridge._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _123 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `WaterFlowGeometry` be split into smaller, more focused modules?**
  _Cohesion score 0.13015873015873017 - nodes in this community are weakly interconnected._
- **Why does `VulkanGameHost` connect `VulkanGameHost` to `VulkanHudCanvas`, `VulkanRenderer`, `util`, `.verify`, `SettingsRuntime`, `.VulkanGameHost`, `DebugScript`, `Clipboard`, `GlfwGameGraphics`, `FifthTideGame`, `VulkanContext`, `GlfwGameInput`?**
  _High betweenness centrality (0.132) - this node is a cross-community bridge._
- **Should `HazardContext` be split into smaller, more focused modules?**
  _Cohesion score 0.07446808510638298 - nodes in this community are weakly interconnected._
- **Why does `GameSession` connect `GameSession` to `DebugController`, `list`, `.phase`, `HazardContext`, `Boat`, `.windBehavior`, `.renderFrame`, `Fish`, `FishingLine`, `GameSession`, `.buyUpgrade`, `FifthTideGame`, `Phase`, `Hazard`?**
  _High betweenness centrality (0.125) - this node is a cross-community bridge._
- **Should `com.badlogic.gdx.math.Vector3` be split into smaller, more focused modules?**
  _Cohesion score 0.14795008912655971 - nodes in this community are weakly interconnected._