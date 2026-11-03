# Graph Report - fishing-game  (2026-11-03)

## Corpus Check
- 228 files · ~104,863 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 70 file(s) not represented in the graph (top: .g3dj 21, .frag 10, .vert 8)

## Summary
- 2824 nodes · 7878 edges · 131 communities (59 shown, 72 thin omitted)
- Extraction: 77% EXTRACTED · 23% INFERRED · 0% AMBIGUOUS · INFERRED: 1820 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `382cb4e5`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- input-smoke-x11.py
- VulkanScene
- RealisticAssets
- .prepare
- DebugOptions
- com.badlogic.gdx.math.Vector3
- G3djProbe.java
- GameHud
- pipeline.py
- GameSettings
- GameSession
- Buffer
- FluidGeometry
- HullRipples
- Fifth Tide Boat and Fishing Integration — Implementer Handoff
- VulkanWater
- com.badlogic.gdx.graphics.PerspectiveCamera
- .buyUpgrade
- VulkanOcean
- VulkanWorldView
- SpectralTransform
- subprocess
- ModelValidationTests
- VulkanRibbonMotion
- VulkanMaterials
- VulkanRenderer
- .draw
- DebugEvidence
- steps
- Image
- WaveHazard
- build_studies.py
- Key
- .resource
- .geometry
- WaterLod
- .startDay
- util
- .verify
- Mesh
- Boat
- boat/README.md
- .stepCountHasExactTickCount
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- PROVENANCE.md
- Species
- Draw
- DebugScript
- originals/README.md
- Viewmodel
- main
- json
- VulkanContext.java
- Dog
- BoatAsset
- Hazard
- WindowsMonitorNames
- pathlib
- RepositoryHygieneTests
- VulkanFluid
- VulkanFsr
- New Boat Integration: Regression Scope and Investigation Plan
- Working bangka material sources and reproduction
- Phase
- .check
- 2. Build the debug mode in vertical TDD slices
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
- .captureCursor
- VulkanWake
- BlenderEndToEndTests
- .windBehavior
- SceneState
- GlfwGameGraphics
- FifthTideGame
- WaterHazard
- VulkanContext.java
- GameSessionTests
- GlfwGameInput
- StrictJson
- VulkanLiquids
- realistic/README.md
- VulkanHudCanvas
- .globalInput
- .reset
- build_boat.py
- VulkanRenderer.WorldPass
- DebugScriptRunner
- .validateNode
- VulkanFrameHistoryChecks
- Monitor
- .prepare
- .createRenderPass
- VulkanRenderer.WorldPass
- .newCursor
- VulkanObjectHistoryChecks
- .from
- .prepare
- DebugController
- Clipboard
- .render
- AudioDirector.java
- .verify
- .verify
- com.badlogic.gdx.math.Matrix4
- TextureSettings
- generate_presentation_assets.py
- VulkanRenderer.WorldPass
- SOURCES.md
- list

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 119 edges
2. `FifthTideGame` - 105 edges
3. `VulkanRenderer` - 103 edges
4. `GameSessionTests` - 85 edges
5. `VulkanContext` - 82 edges
6. `GlfwGameGraphics` - 72 edges
7. `VulkanWater` - 67 edges
8. `GameSettings` - 64 edges
9. `SceneState` - 55 edges
10. `GlfwGameInput` - 54 edges

## Surprising Connections (you probably didn't know these)
- `Evidence bundle, identity, overlays` --references--> `MouseLookFilter`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/input/MouseLookFilter.java
- `Task 2.9 — Bounded input and frame-time observation` --references--> `MouseLookFilter`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/input/MouseLookFilter.java
- `4. Design flooding after the baseline` --references--> `Boat`  [INFERRED]
  .hermes/plans/2026-11-01_133855-boat-integration-regression-scope.md → src/main/java/com/fifthtide/model/Boat.java
- `Task 2.7 — Record the actual render and interaction state` --references--> `FishingView`  [INFERRED]
  .hermes/plans/2026-11-01_191302-fifth-tide-developer-mode.md → src/main/java/com/fifthtide/model/FishingView.java
- `4. Design flooding after the baseline` --references--> `SceneState`  [INFERRED]
  .hermes/plans/2026-11-01_133855-boat-integration-regression-scope.md → src/main/java/com/fifthtide/render/SceneState.java

## Import Cycles
- None detected.

## Communities (131 total, 72 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.30
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 1 - "VulkanScene"
Cohesion: 0.18
Nodes (3): BucketCycle, Placed, VulkanScene

### Community 4 - ".prepare"
Cohesion: 0.13
Nodes (9): LeakVisual, BucketCrossing, EventSplash, FlowIdentity, LeakSplash, Parcel, Surface, WaterFlowGeometry (+1 more)

### Community 5 - "DebugOptions"
Cohesion: 0.15
Nodes (8): 1. Baseline and test harness, Task 1.1 — Inventory and reproduce baseline (read-only except ignored verification outputs), Task 1.2 — Register a focused test runner with the existing build, DebugOptions, DesktopLauncher, RendererOption, VULKAN, RendererOptionChecks

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.20
Nodes (5): Index, Placed, Triangle, TriangleOps, WeatherSurfaces

### Community 8 - "GameHud"
Cohesion: 0.09
Nodes (4): GameHud, HudCanvas, Image, HudContractScene

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "GameSettings"
Cohesion: 0.12
Nodes (4): AudioDirector, Display, GameSettings, SettingsChecks

### Community 11 - "GameSession"
Cohesion: 0.08
Nodes (5): DayConfig, Fish, Dawn, GameSession, Selection

### Community 12 - "Buffer"
Cohesion: 0.11
Nodes (4): Buffer, VulkanBreakers, VulkanCaustics, VulkanWaterMotion

### Community 14 - "HullRipples"
Cohesion: 0.13
Nodes (5): FloodSurface, HullRipples, HullWaterMotion, LiquidGeometryChecks, WaterFlowChecks

### Community 15 - "Fifth Tide Boat and Fishing Integration — Implementer Handoff"
Cohesion: 0.12
Nodes (16): 0. Mandate, context and non-negotiable safety, 1. Current source map — verify before relying on it, 2. Approved experience and explicit engineering defaults, 3. Investigation and baseline tasks — do these before choosing coordinates, 4. TDD discipline and exact isolated commands, 5. Implementation slices — one test/red/green cycle per checkbox, 6. Risks and decision gates, A. Spatial contract (+8 more)

### Community 17 - "com.badlogic.gdx.graphics.PerspectiveCamera"
Cohesion: 0.20
Nodes (3): BoatPresentation, Obstruction, Surface

### Community 18 - ".buyUpgrade"
Cohesion: 0.11
Nodes (8): UpgradeId, CRATE, HULL, PUMP, ROD, ROOF, UpgradeOffer, Wallet

### Community 19 - "VulkanOcean"
Cohesion: 0.09
Nodes (4): CoastField, OceanSpectrum, OceanSurface, VulkanOcean

### Community 22 - "subprocess"
Cohesion: 0.20
Nodes (7): compile_java(), main(), manifest_line(), main(), main(), diagnostic(), main()

### Community 25 - "VulkanMaterials"
Cohesion: 0.12
Nodes (3): SceneLighting, VulkanMaterials, SceneLightingChecks

### Community 26 - "VulkanRenderer"
Cohesion: 0.13
Nodes (11): VulkanFrameHistory, Region, VulkanRenderer, VulkanToolIcons, VulkanMotionChecks, VulkanTemporalDepthChecks, VulkanTemporalMaskChecks, VulkanBucketMotionChecks (+3 more)

### Community 27 - ".draw"
Cohesion: 0.08
Nodes (4): GamePlatform, SettingsRuntime, Host, SettingsMenu

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "Image"
Cohesion: 0.08
Nodes (4): Image, VulkanResources, VulkanTemporalDepth, VulkanFsrChecks

### Community 32 - "build_studies.py"
Cohesion: 0.16
Nodes (10): apply(), bamboo_piece(), box(), cylinder(), light(), material(), mathnode(), node() (+2 more)

### Community 33 - "Key"
Cohesion: 0.07
Nodes (26): Key, AMBIENCE, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID, FOV (+18 more)

### Community 35 - ".geometry"
Cohesion: 0.20
Nodes (5): DebugWorldOverlay, Segment, Diagnostics, WaterSample, DebugGeometryChecks

### Community 36 - "WaterLod"
Cohesion: 0.18
Nodes (5): WaterLod, HIGH, LOW, NORMAL, WaterLodChecks

### Community 37 - ".startDay"
Cohesion: 0.16
Nodes (3): FamilyDay, FamilyState, Settlement

### Community 40 - "Mesh"
Cohesion: 0.21
Nodes (4): Glyph, VulkanHud, Mesh, VulkanShapes

### Community 41 - "Boat"
Cohesion: 0.05
Nodes (8): BilgePump, Boat, BoatRoof, CatchCrate, CrateHazard, HazardContext, Hull, SharkHazard

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.09
Nodes (39): FloodGeometry, RodDeformation, RodDeformationChecks, export_tool(), frame(), hammer_material(), main(), material_data() (+31 more)

### Community 50 - "Species"
Cohesion: 0.06
Nodes (28): Task 2.7 — Record the actual render and interaction state, Species, ANCHOVY, LARGE, MACKEREL, MEDIUM, SARDINE, SMALL (+20 more)

### Community 53 - "DebugScript"
Cohesion: 0.20
Nodes (8): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript

### Community 57 - "json"
Cohesion: 0.09
Nodes (15): mesh_digest(), bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download() (+7 more)

### Community 61 - "Hazard"
Cohesion: 0.06
Nodes (13): Hazard, Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE (+5 more)

### Community 63 - "pathlib"
Cohesion: 0.06
Nodes (6): FullRigBoatTests, BundleSafetyTests, main(), BuildWorkflowTests, FsrRuntimeTests, VulkanSoftwareRunnerTests

### Community 67 - "New Boat Integration: Regression Scope and Investigation Plan"
Cohesion: 0.15
Nodes (12): 1. Establish a reproducible baseline, 2. Agree on gameplay and visual behavior, 3. Design a coherent spatial contract, 4. Design flooding after the baseline, 5. Implementation and verification, only after scope approval, Acceptance criteria to finalize with owner, Expanded boat-asset impact audit, Investigation and decision gates (+4 more)

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 70 - ".check"
Cohesion: 0.08
Nodes (12): VertexInput, FLUID, MESH, MODEL, MOTION, NONE, POSITION, POSITION_COLOR (+4 more)

### Community 71 - "2. Build the debug mode in vertical TDD slices"
Cohesion: 0.06
Nodes (32): 0. Context, working-tree safety, and scope, 2. Build the debug mode in vertical TDD slices, 3. Integration tests and exact executable examples, 4. Documentation and final review, Automation protocol: file-based, bounded, explicit, CLI and safety, Confirmed historical use cases, Contract the implementation must satisfy (+24 more)

### Community 72 - ".build"
Cohesion: 0.18
Nodes (3): RainGeometry, Sea, RainGeometryChecks

### Community 74 - ".windBehavior"
Cohesion: 0.09
Nodes (8): BoatDeck, Position, Tool, BUCKET, HAMMER, ROD, SPEAR, WindHazard

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 78 - ".create"
Cohesion: 0.06
Nodes (4): InputAdapter, HeldInputGate, SettingsStore, WorldView

### Community 80 - "Part"
Cohesion: 0.10
Nodes (11): Part, ALERT, BAIT, FLOAT_BODY, FLOAT_STEM, HOOK, LINE, RING (+3 more)

### Community 81 - "VulkanModel"
Cohesion: 0.12
Nodes (7): Surface, FlexiblePart, Material, Part, Texture, TextureCache, VulkanModel

### Community 84 - "BlenderEndToEndTests"
Cohesion: 0.16
Nodes (3): p(), BlenderEndToEndTests, SyntheticBlenderTests

### Community 85 - ".windBehavior"
Cohesion: 0.10
Nodes (3): Fisherman, HeatStatus, StatusEffect

### Community 86 - "SceneState"
Cohesion: 0.10
Nodes (7): SceneState, SharkVisual, VulkanIntegrationTests, VulkanMsaaChecks, VulkanSoftwareChecks, VulkanWaterMotionChecks, VulkanLiquidChecks

### Community 88 - "FifthTideGame"
Cohesion: 0.09
Nodes (12): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+4 more)

### Community 96 - "VulkanHudCanvas"
Cohesion: 0.07
Nodes (5): VulkanGamePlatform, Range, Texture, VulkanHudCanvas, BitmapFont

### Community 97 - ".globalInput"
Cohesion: 0.12
Nodes (3): Read first, SettingsMenu.Host, SettingsEdit

### Community 98 - ".reset"
Cohesion: 0.22
Nodes (4): DebugScenario, CALM, FISHING, ROUGH

### Community 100 - "build_boat.py"
Cohesion: 0.16
Nodes (10): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+2 more)

### Community 107 - ".prepare"
Cohesion: 0.20
Nodes (3): VulkanRibbonHistory, WakeEvents, FlowHistoryChecks

### Community 116 - "DebugController"
Cohesion: 0.44
Nodes (5): DebugController, Overlay, FISHING, SPATIAL, WATER

### Community 118 - ".render"
Cohesion: 0.12
Nodes (3): WorldPass, VulkanWaterChecks, VulkanEffectsChecks

### Community 126 - "com.badlogic.gdx.math.Matrix4"
Cohesion: 0.17
Nodes (5): BucketWater, Frame, Input, Motion, VulkanObjectHistory

### Community 130 - "generate_presentation_assets.py"
Cohesion: 0.29
Nodes (3): generate_creak(), noise_loop(), save_sound()

### Community 195 - "list"
Cohesion: 0.08
Nodes (3): SettlementPlanner, DebugEvidenceChecks, VulkanGpuTests

## Knowledge Gaps
- **123 isolated node(s):** `NONE`, `FISH`, `PATCH`, `PUMP`, `CRATE` (+118 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 622 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **72 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `com.badlogic.gdx.math.Vector3`, `GameHud`, `GameSettings`, `GameSession`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `.draw`, `DebugEvidence`, `WaterLod`, `.startDay`, `util`, `Species`, `.playDay`, `DebugScript`, `Hazard`, `list`, `Phase`, `2. Build the debug mode in vertical TDD slices`, `.windBehavior`, `.create`, `VulkanGameHost`, `.captureCursor`, `SceneState`, `.globalInput`, `DebugScriptRunner`, `DebugController`?**
  _High betweenness centrality (0.294) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `GameSessionTests` (e.g. with `1. Current source map — verify before relying on it` and `Read first`) actually correct?**
  _`GameSessionTests` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NONE`, `FISH`, `PATCH` to the rest of the system?**
  _123 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `matrix4` be split into smaller, more focused modules?**
  _Cohesion score 0.12105263157894737 - nodes in this community are weakly interconnected._
- **Why does `VulkanGameHost` connect `VulkanGameHost` to `VulkanHudCanvas`, `VulkanRenderer`, `DebugOptions`, `util`, `.verify`, `.create`, `Clipboard`, `GlfwGameGraphics`, `FifthTideGame`, `VulkanContext.java`, `.draw`, `GlfwGameInput`?**
  _High betweenness centrality (0.140) - this node is a cross-community bridge._
- **Should `.prepare` be split into smaller, more focused modules?**
  _Cohesion score 0.12773109243697478 - nodes in this community are weakly interconnected._
- **Why does `SceneState` connect `SceneState` to `VulkanScene`, `.prepare`, `FluidGeometry`, `HullRipples`, `VulkanWater`, `com.badlogic.gdx.graphics.PerspectiveCamera`, `VulkanMaterials`, `VulkanRenderer`, `Image`, `.geometry`, `util`, `Species`, `Viewmodel`, `VulkanContext.java`, `New Boat Integration: Regression Scope and Investigation Plan`, `list`, `.build`, `.create`, `FifthTideGame`, `.globalInput`, `.prepare`, `.from`, `.render`?**
  _High betweenness centrality (0.124) - this node is a cross-community bridge._