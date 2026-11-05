# Graph Report - fifth-tide-index-final  (2026-11-05)

## Corpus Check
- 204 files · ~1,741,229 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 86 file(s) not represented in the graph (top: .g3dj 26, .blend 10, .frag 10)

## Summary
- 2893 nodes · 8263 edges · 123 communities (61 shown, 62 thin omitted)
- Extraction: 83% EXTRACTED · 17% INFERRED · 0% AMBIGUOUS · INFERRED: 1435 edges (avg confidence: 0.81)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- input-smoke-x11.py
- DebugEvidence
- ffx_a.h
- WaterFlows
- AH1
- com.badlogic.gdx.math.Vector3
- G3djProbe.java
- GameHud
- pipeline.py
- math
- FifthTideGame
- DebugScript
- ScreenSpaceFluid
- AF1
- export_fish.py
- GameSessionTests
- WorldRenderer
- Type
- SpectralOcean
- .render
- SpectralTransform
- AL1
- ModelValidationTests
- WorldRenderer.java
- WaterWake
- AH2
- A_STATIC
- HullRipples
- steps
- AF3
- AF2
- build_studies.py
- Key
- BoatRoof
- inout
- .buyUpgrade
- .phase
- gdx
- WaterLod
- Boat
- boat/README.md
- AF4
- generate_realistic_assets.py
- material-studies/README.md
- play.sh
- boat/PROVENANCE.md
- SettingsEdit
- GameSession
- WorldTarget
- bpy
- originals/README.md
- make_tuna.py
- pathlib
- boat_materials.py
- build_boat.py
- Dog
- com.badlogic.gdx.graphics.g3d.Model
- TyphoonHazard
- WindowsMonitorNames.java
- ffx_fsr1.h
- round-scad/scripts/make_textures.py
- GameSettings
- DebugTelemetry
- Fish
- Working bangka material sources and reproduction
- Phase
- build_round_scad.py
- build_trevally.py
- .clock
- .windBehavior
- FsrEasuF
- .stepCountHasExactTickCount
- DebugModeIntegration
- Action
- .create
- .reset
- .scenarioResetDoesNotRetainSessionState
- StrictJson
- AB1
- .dispose
- build_mackerel.py
- DebugController
- MouseLookFilter
- AudioDirector.java
- GraphifyLauncherTests
- WaterHazard
- HullWaterRenderChecks
- WaterDetailChecks
- BundleSafetyTests
- Species
- FsrRcasH
- WeatherPreview
- CatchCrate
- FsrPreset
- com.badlogic.gdx.graphics.g3d.ModelInstance
- LeakHazard
- flying-fish/PROVENANCE.md
- mackerel/PROVENANCE.md
- round-scad/PROVENANCE.md
- Hazard
- sardine/provenance.md
- HeatwaveHazard
- trevally/provenance.md
- tuna/PROVENANCE.md
- SharkHazard
- RealisticAssetRenderChecks.java
- CrateHazard
- BoatMaterialTests
- Action
- BuildWorkflowTests
- RepositoryHygieneTests
- SKILL.md
- Tool sources
- com.badlogic.gdx.ApplicationAdapter

## God Nodes (most connected - your core abstractions)
1. `GameSession` - 119 edges
2. `WorldRenderer` - 112 edges
3. `FifthTideGame` - 103 edges
4. `GameSessionTests` - 83 edges
5. `GameSettings` - 57 edges
6. `GameHud` - 50 edges
7. `SceneState` - 46 edges
8. `Key` - 42 edges
9. `WaterFlows` - 33 edges
10. `Boat` - 32 edges

## Surprising Connections (you probably didn't know these)
- `First-person tools` --references--> `RealisticAssetRenderChecks`  [INFERRED]
  assets/source/viewmodels/README.md → src/test/java/com/fifthtide/render/RealisticAssetRenderChecks.java
- `Fifth Tide fish asset contract v1` --references--> `paths()`  [INFERRED]
  assets/source/fish/ASSET_CONTRACT.md → tools/asset_pipeline/check_fish_handoffs.py
- `Activity-based water LOD` --references--> `RealisticAssets`  [INFERRED]
  assets/source/fish/ASSET_CONTRACT.md → src/main/java/com/fifthtide/render/RealisticAssets.java
- `Activity-based water LOD` --references--> `RealisticAssetChecks`  [INFERRED]
  assets/source/fish/ASSET_CONTRACT.md → src/test/java/com/fifthtide/render/RealisticAssetChecks.java
- `First-person tools` --references--> `ViewmodelRenderChecks`  [INFERRED]
  assets/source/viewmodels/README.md → src/test/java/com/fifthtide/render/ViewmodelRenderChecks.java

## Import Cycles
- None detected.

## Communities (123 total, 62 thin omitted)

### Community 0 - "input-smoke-x11.py"
Cohesion: 0.29
Nodes (6): aim_at_spot(), capture(), flush(), key(), num(), press()

### Community 2 - "ffx_a.h"
Cohesion: 0.03
Nodes (143): AAbsSU3(), AAbsSU4(), AAbsSW1(), AAbsSW2(), AAbsSW3(), AAbsSW4(), ABsc01ToW2(), ABuc01ToW2() (+135 more)

### Community 4 - "WaterFlows"
Cohesion: 0.09
Nodes (8): FloodSurface, HullWaterMotion, LeakVisual, WaterFlowMath, Parcel, Surface, WaterFlows, BoatAssetChecks

### Community 5 - "AH1"
Cohesion: 0.09
Nodes (29): AClampH1(), ACpySgnH1(), AFractH1(), AFrom709H1(), AFromGammaH1(), AFromThreeH1(), AFromTwoH1(), AGtZeroH1() (+21 more)

### Community 6 - "com.badlogic.gdx.math.Vector3"
Cohesion: 0.19
Nodes (6): Index, Placed, Triangle, TriangleOps, WeatherSurfaces, WeatherChecks

### Community 9 - "pipeline.py"
Cohesion: 0.16
Nodes (29): export(), export_material(), image_bytes(), rounded(), static_object(), AssetError, bounds(), canonical_uv() (+21 more)

### Community 10 - "math"
Cohesion: 0.08
Nodes (11): clamp(), detail(), save_set(), check_path(), ball(), fin_prism(), material(), mesh_object() (+3 more)

### Community 11 - "FifthTideGame"
Cohesion: 0.13
Nodes (4): FifthTideGame, CastFrame, FishingButtons, HeldInputGate

### Community 12 - "DebugScript"
Cohesion: 0.21
Nodes (8): Action, CAPTURE, OVERLAY, QUIT, SCENARIO, STEP, Command, DebugScript

### Community 14 - "AF1"
Cohesion: 0.03
Nodes (103): AAbsSU1(), ABfe(), ABfi(), ABfiM(), ABsc0FromU1(), ABsc0FromZbU1(), ABsc0ToU1(), ABsc0ToZbU1() (+95 more)

### Community 15 - "export_fish.py"
Cohesion: 0.33
Nodes (7): export(), category(), generate(), reduce_copy(), triangles(), runtime(), self_test()

### Community 16 - "GameSessionTests"
Cohesion: 0.12
Nodes (4): Selection, SettlementPlanner, CheckedRunnable, GameSessionTests

### Community 17 - "WorldRenderer"
Cohesion: 0.10
Nodes (7): BucketCycle, SceneState, SharkVisual, RodFlex, WaterSample, WorldRenderer, FishingCastRenderChecks

### Community 18 - "Type"
Cohesion: 0.15
Nodes (9): Type, CRATE, HEATWAVE, LEAK, SHARK, TYPHOON, WAVE, WIND (+1 more)

### Community 19 - "SpectralOcean"
Cohesion: 0.08
Nodes (4): OceanSpectrum, SpectralOcean, WaterCoast, OceanGpuChecks

### Community 20 - ".render"
Cohesion: 0.19
Nodes (4): DebugWorldOverlay, Segment, Diagnostics, DebugRenderChecks

### Community 22 - "AL1"
Cohesion: 0.09
Nodes (19): AAbsSL1(), AAbsSL2(), AAbsSL3(), AAbsSL4(), AL1_x(), AL2_x(), AL3_x(), AL4_x() (+11 more)

### Community 26 - "AH2"
Cohesion: 0.04
Nodes (90): AAbsSU2(), ABsc0FromU2(), ABsc0FromZbU2(), ABsc0ToU2(), ABsc0ToZbU2(), ABsc1FromU2(), ABsc1FromZbU2(), ABsc1ToU2() (+82 more)

### Community 27 - "A_STATIC"
Cohesion: 0.07
Nodes (74): AAbsD1(), AClampD1(), ACosD1(), AD1_x(), AD2_x(), AD3_x(), AD4_x(), ADotD2() (+66 more)

### Community 28 - "HullRipples"
Cohesion: 0.19
Nodes (3): BucketWater, HullRipples, WaterFlowChecks

### Community 29 - "steps"
Cohesion: 0.09
Nodes (22): runs-on, steps, ASSET_PIPELINE_TEST_TMP, jobs, build, name, permissions, contents (+14 more)

### Community 30 - "AF3"
Cohesion: 0.06
Nodes (49): AClampF3(), ACpySgnF3(), ADotF3(), AF3_x(), AFractF3(), AFrom709F3(), AFromGammaF3(), AFromPqF1() (+41 more)

### Community 31 - "AF2"
Cohesion: 0.05
Nodes (59): AAbsF1(), AClampF2(), ACpySgnF2(), ADotF2(), AF2_AH2_AU1_x(), AF2_x(), AFractF2(), AFrom709F2() (+51 more)

### Community 32 - "build_studies.py"
Cohesion: 0.15
Nodes (10): apply(), bamboo_piece(), box(), cylinder(), light(), material(), mathnode(), node() (+2 more)

### Community 33 - "Key"
Cohesion: 0.06
Nodes (30): Key, AMBIENCE, AMBIENT_OCCLUSION, ANISOTROPY, CAUSTICS, EFFECTS, FLASHING, FLUID (+22 more)

### Community 34 - "BoatRoof"
Cohesion: 0.12
Nodes (3): BoatRoof, HeatStatus, StatusEffect

### Community 35 - "inout"
Cohesion: 0.15
Nodes (20): AGtZeroH2(), AGtZeroH3(), AMax3H2(), APrxMedRcpH2(), APrxMedRcpH3(), ARcpH2(), ASatH2(), FsrEasuSetH() (+12 more)

### Community 36 - ".buyUpgrade"
Cohesion: 0.07
Nodes (12): DayConfig, FamilyDay, FamilyState, Dawn, UpgradeId, CRATE, HULL, PUMP (+4 more)

### Community 39 - "gdx"
Cohesion: 0.12
Nodes (5): WaterBreakers, WaterCaustics, FluidGpuChecks, OceanHullMaskGpuChecks, WakeHeightGpuChecks

### Community 40 - "WaterLod"
Cohesion: 0.18
Nodes (5): WaterLod, HIGH, LOW, NORMAL, WaterLodChecks

### Community 41 - "Boat"
Cohesion: 0.06
Nodes (5): BilgePump, Boat, HazardContext, Hull, WaveHazard

### Community 43 - "AF4"
Cohesion: 0.05
Nodes (56): AClampF1(), AClampF4(), ACpySgnF4(), ADotF4(), AF4_x(), AFractF4(), AGtZeroF4(), ALerpF4() (+48 more)

### Community 44 - "generate_realistic_assets.py"
Cohesion: 0.08
Nodes (39): export_tool(), frame(), hammer_material(), main(), material_data(), materials(), static_tools(), trs() (+31 more)

### Community 52 - "WorldTarget"
Cohesion: 0.07
Nodes (7): AmbientOcclusion, FullscreenState, WorldTarget, AMD FidelityFX Super Resolution 1, AoGpuChecks, Image, FsrGpuChecks

### Community 53 - "bpy"
Cohesion: 0.14
Nodes (6): body(), eye_disc(), mesh_object(), pectoral(), thick_polygon(), tube()

### Community 55 - "make_tuna.py"
Cohesion: 0.18
Nodes (9): clamp(), fin_color(), make_image(), material(), mesh_object(), mix(), skin_color(), smooth() (+1 more)

### Community 56 - "pathlib"
Cohesion: 0.06
Nodes (6): check(), paths(), FullRigBoatTests, compile_java(), main(), manifest_line()

### Community 57 - "boat_materials.py"
Cohesion: 0.12
Nodes (11): bake(), geometry_digest(), make_charts(), pack(), shade(), coordinates(), download(), main() (+3 more)

### Community 58 - "build_boat.py"
Cohesion: 0.16
Nodes (10): bevel(), box(), lashing(), material(), mesh(), rope(), tube(), tubes() (+2 more)

### Community 60 - "com.badlogic.gdx.graphics.g3d.Model"
Cohesion: 0.08
Nodes (12): Activity-based water LOD, Fifth Tide fish asset contract v1, Activity, APPROACHING, BITING, HOOKED, SWIMMING, BoatAsset (+4 more)

### Community 63 - "ffx_fsr1.h"
Cohesion: 0.26
Nodes (10): AGtZeroF3(), APrxMedRcpF3(), FsrEasuCon(), FsrEasuConOffset(), FsrEasuSetF(), FsrEasuTapF(), FsrLfgaF(), FsrRcasCon() (+2 more)

### Community 65 - "GameSettings"
Cohesion: 0.11
Nodes (6): DesktopLauncher, Display, GameSettings, SettingsRuntime, FsrSettingsChecks, SettingsChecks

### Community 67 - "Fish"
Cohesion: 0.08
Nodes (7): Fish, Fisherman, Tool, BUCKET, HAMMER, ROD, SPEAR

### Community 68 - "Working bangka material sources and reproduction"
Cohesion: 0.25
Nodes (7): Included third-party texture, Model authorship and texture licence, Photographic guidance only (NOT included as textures), Renderer and budget (not PBR), Reproduce after a fresh boat export, Runtime treatment, Working bangka material sources and reproduction

### Community 69 - "Phase"
Cohesion: 0.29
Nodes (7): Phase, DAY_END, FAILED, PLAYING, SHOP, STORY, WON

### Community 70 - "build_round_scad.py"
Cohesion: 0.21
Nodes (11): skin(), body(), center_x(), eyes_and_mouth(), fins(), head_and_line(), mesh_object(), prism() (+3 more)

### Community 71 - "build_trevally.py"
Cohesion: 0.20
Nodes (8): clamp(), constant(), fin_color(), image(), material(), mesh_object(), skin_color(), thick_fin()

### Community 74 - "FsrEasuF"
Cohesion: 0.23
Nodes (8): APrxLoRcpH1(), APrxLoRsqH1(), FsrEasuF(), FsrEasuH(), FsrRcasDepackHx2(), FsrTepdDitF(), FsrTepdDitH(), FsrTepdDitHx2()

### Community 77 - "Action"
Cohesion: 0.10
Nodes (20): Action, BACKWARD, BUCKET, CAPTURE, FALL, FORWARD, FULLSCREEN, HAMMER (+12 more)

### Community 78 - ".create"
Cohesion: 0.07
Nodes (5): AudioDirector, SettingsStore, TextureQualityGpuChecks, SettingsGpuChecks, WaterSettingsGpuChecks

### Community 79 - ".reset"
Cohesion: 0.20
Nodes (4): DebugScenario, CALM, FISHING, ROUGH

### Community 82 - "AB1"
Cohesion: 0.25
Nodes (4): AB1_x(), AB2_x(), AB3_x(), AB4_x()

### Community 83 - ".dispose"
Cohesion: 0.05
Nodes (6): AoWorldChecks, BoatRenderCheck, FsrWorldGpuChecks, RealisticAssetRenderChecks, WaterRenderChecks, WeatherRenderingChecks

### Community 84 - "build_mackerel.py"
Cohesion: 0.24
Nodes (5): bead(), fin(), mesh_object(), solid_uv(), tube()

### Community 85 - "DebugController"
Cohesion: 0.38
Nodes (5): DebugController, Overlay, FISHING, SPATIAL, WATER

### Community 93 - "Species"
Cohesion: 0.06
Nodes (25): Species, ANCHOVY, FLYING_FISH, LARGE, MACKEREL, MEDIUM, ROUND_SCAD, SARDINE (+17 more)

### Community 94 - "FsrRcasH"
Cohesion: 0.32
Nodes (7): AMax3H1(), AMin3H1(), APrxMedRcpH1(), ARcpH1(), FsrRcasH(), FsrSrtmH(), FsrSrtmInvH()

### Community 97 - "FsrPreset"
Cohesion: 0.25
Nodes (6): FsrPreset, BALANCED, OFF, PERFORMANCE, QUALITY, ULTRA_QUALITY

### Community 98 - "com.badlogic.gdx.graphics.g3d.ModelInstance"
Cohesion: 0.12
Nodes (4): Locally authored fishing assets, First-person tools, Viewmodel, ViewmodelRenderChecks

### Community 109 - "RealisticAssetRenderChecks.java"
Cohesion: 0.17
Nodes (3): BoatDeck, Position, FishView

### Community 112 - "Action"
Cohesion: 0.10
Nodes (10): Action, CRATE, FISH, GEAR, NONE, PATCH, PUMP, SHELTER (+2 more)

## Knowledge Gaps
- **152 isolated node(s):** `play.sh script`, `NONE`, `FISH`, `PATCH`, `PUMP` (+147 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 529 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **62 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FifthTideGame` connect `FifthTideGame` to `DebugEvidence`, `com.badlogic.gdx.math.Vector3`, `GameHud`, `DebugScript`, `WorldRenderer`, `Type`, `Key`, `WaterLod`, `SettingsEdit`, `GameSession`, `GameSettings`, `DebugTelemetry`, `com.badlogic.gdx.ApplicationAdapter`, `Fish`, `Phase`, `.clock`, `.create`, `DebugController`, `MouseLookFilter`, `Species`, `Action`?**
  _High betweenness centrality (0.161) - this node is a cross-community bridge._
- **Why does `GameSession` connect `GameSession` to `com.badlogic.gdx.ApplicationAdapter`, `.buyUpgrade`, `Fish`, `.phase`, `Phase`, `Hazard`, `Boat`, `FifthTideGame`, `.reset`, `.scenarioResetDoesNotRetainSessionState`, `GameSessionTests`, `Type`, `DebugController`, `Species`?**
  _High betweenness centrality (0.078) - this node is a cross-community bridge._
- **Why does `WorldRenderer` connect `WorldRenderer` to `list`, `WaterFlows`, `com.badlogic.gdx.math.Vector3`, `FifthTideGame`, `ScreenSpaceFluid`, `SpectralOcean`, `.render`, `WorldRenderer.java`, `WaterWake`, `HullRipples`, `gdx`, `WaterLod`, `WorldTarget`, `com.badlogic.gdx.graphics.g3d.Model`, `GameSettings`, `com.badlogic.gdx.ApplicationAdapter`, `.create`, `.dispose`, `HullWaterRenderChecks`, `WaterDetailChecks`, `Species`, `WeatherPreview`, `com.badlogic.gdx.graphics.g3d.ModelInstance`, `Action`?**
  _High betweenness centrality (0.076) - this node is a cross-community bridge._
- **What connects `play.sh script`, `NONE`, `FISH` to the rest of the system?**
  _152 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ffx_a.h` be split into smaller, more focused modules?**
  _Cohesion score 0.027361449982572325 - nodes in this community are weakly interconnected._
- **Should `WaterFlows` be split into smaller, more focused modules?**
  _Cohesion score 0.08758503401360544 - nodes in this community are weakly interconnected._
- **Should `AH1` be split into smaller, more focused modules?**
  _Cohesion score 0.09195402298850575 - nodes in this community are weakly interconnected._