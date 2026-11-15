# Development

Commands run from the project root. Java 17+ JDK and Python 3.9+ are sufficient;
use `python3` if that is the installed command. Verify `java -version` and
`javac -version`, not just command existence. Java is not bundled. Keep `lib/`
intact; pinned versions/checksums are in [DEPENDENCIES.json](../DEPENDENCIES.json).
No API key, IDE, agent plugin, Gradle installation or network is a build prerequisite.

## Local code graph

Graphify output is local to each checkout and ignored by Git. To use the CLI,
install Python 3.10+
with `venv` and pip support, then from the project root run:

```sh
python tools/graphify.py setup
python tools/graphify.py update .
python tools/graphify.py query "Where is game state managed?" --budget 1500
```

Use `python3` when that is the Python 3 command. Setup downloads the pinned
`graphifyy` package and dependencies into `.graphify-venv/` in this checkout; it
does not modify a global Python environment or install Git hooks. Network access
is needed for setup, not for querying the local graph or AST-only updates.
Graphify is optional for building and playing the game. On unsupported Python or
platform combinations, report the failure and use targeted source search.

On Windows, once the local environment is present, agents should use
`.\tools\graphify.cmd query "your question" --budget 1500` and
`.\tools\graphify.cmd update .`. This avoids reliance on the WindowsApps Python
alias and Python launcher discovery. The script prefers `.graphify-runtime`, a
checkout-local Windows runtime, then falls back to `.graphify-venv`. Both are
ignored local environments. If neither works, report the exact error; do not
disable the sandbox or install packages without permission. The local runtime
is not part of the repository and must be recreated on another checkout.

When a refresh is required by [AGENTS.md](../AGENTS.md), run the platform update
command above. Generate it before the first query in a new checkout. Avoid `--force`
unless an intentional graph shrink is understood. Local caches and manifests
are ignored, so the first update in a new checkout can take longer. Do not run
LLM-backed extraction or install hooks without explicit approval. The shared
`.agents/skills/graphify/SKILL.md` is a project-specific agent guide; discovery
depends on the agent. `AGENTS.md` remains the repository's canonical guidance.
The developer ZIP excludes the graph; generate one locally when needed.

## Workflow

1. Inspect Git state and preserve existing work. Agents follow [AGENTS.md](../AGENTS.md);
   there is no mandatory handoff-reading chain.
2. Reproduce the specific issue. Keep changes within the requested scope and add
   regression coverage for changed rules or reproducible bugs.
3. For game changes, run `python tools/build.py --test`. It compiles main/test
   Java with `--release 17`, copies resources, builds under `build/dev/` and runs the
   custom assertion-based suite, including CPU weather geometry checks.
4. For hygiene/packaging, run the headless tooling checks below.
   Documentation-only work need not rebuild/replace the root JAR. A disposable
   extracted package can establish a fresh compile without touching that binary.
5. Launch normal play only when needed and with an isolated save:

   ```sh
   python tools/playtest.py
   ```

   On Windows, double-click `play.bat` instead. This creates a temporary
   build per run and uses `build/playtest-save/`. Close
   one playtest before starting another with that save. Do not use a personal campaign.
   Player launchers allow a 3 GiB Java heap for the packaged village; native texture
   and graphics allocations use additional process memory. Binary model loading
   reads counted float vertices and legacy short indices directly into mesh buffers.
6. Record exact results and unperformed checks. New evidence goes under ignored
   `build/verification/<date>-<topic>/`, not a new tracked narrative report.

Installed Gradle's `verifyGame` or `check` runs the custom suite; `test` alone does
not. Gradle writes `build/libs`. Ordinary builds leave the root distribution JAR untouched. This checkout still
tracks that binary: update it together with the generated distribution manifest
when packaging a code change. CI builds the distribution in its own checkout.
Asset generation is optional: its script requires NumPy/Pillow and uses font
sources in tools/fonts/alegreya. Normal builds consume committed assets unchanged.

### Tooling checks

Run the same headless checks as CI (use `python3` where appropriate):

```sh
python -m unittest discover -s tools -p 'test_repository.py'
python -m unittest discover -s tools -p 'test_graphify.py'
python -m unittest discover -s tools -p 'test_boat_materials.py'
python -m unittest discover -s tools -p 'test_build_workflow.py'
python -m unittest discover -s tools/asset_pipeline -p 'test_*.py'
```

For developer-mode changes, also run `python -m unittest -v tools.test_debug_mode`
with an OpenGL 4.3 display and the isolated JAR and test classes prepared as in
[DEBUGGING.md](DEBUGGING.md). These graphical checks are not part of CI.

The realistic held tools, fish, shark and props are authored offline in
Blender. Their packed source, regeneration command and material format are in
[the asset source guide](../assets/source/realistic/README.md). Runtime meshes and
shared color/surface/normal maps live in `src/main/resources/models/realistic/`.
The tool motion, CC0 donors and action clips are documented in
[the viewmodel source guide](../assets/source/viewmodels/README.md).
`RealisticAssetRenderChecks` captures all held poses and species in a hidden window;
it needs the same isolated test-class/JAR classpath as the water fixtures below.

## Domain and rendering contracts

- Gameplay/persistence remains pure Java in `model`; input is translated by the
  application, and render/HUD consume views. Use domain operations, not mutable
  collection/money/history shortcuts. [OOP guide](OOP_GUIDE.md) explains the
  actual inheritance and composition; query Graphify for source relationships.
- New family results use `DayConfig` targets (`day * 5`). `FamilyDay` also accepts
  historical `day * 10` records. Quota changes require coordinated config,
  validation and persistence tests. `Settlement.success` means target met;
  `WON` means five days completed and may include shortfalls.
- Production tick is `tick(dt, playerX, playerZ, inShade)`; the legacy boolean
  overload supplies shade only. Wave balance uses the tick overload with a signed
  boat-relative held input (-1 A/port, +1 D/starboard, 0 neither/both) and `braceWave`. Water/heat/hull use 0..100 in the
  domain, sometimes 0..1 in presentation. `coins()` means PHP; each fish's
  `foodUnits()` currently contributes one actual fish.
- Preserve dawn retries, idempotent settlement, immutable result lists and
  overnight hull/water restoration. Do not relax validation to load a bad save.
- Keep cabin/deck bounds, shade, rails, interaction reach and geometry consistent.
  Presentation boat transforms do not change stationary gameplay coordinates.
  Water queries use the same-frame spectral displacement readback, including the
  inverse horizontal-displacement solve, wake and coast. Rod flex consumes model tension.
- World-space rain follows its full sky trajectory to physical triangles,
  including transformed canopy, deck, fittings and held tools; it cannot reappear
  beneath a roof. Foam/markers are not physical obstacles.
- The first cast frame can collapse adjacent line points. Segments shorter than
  one millionth of a world unit must not submit singular transforms to weather
  inversion. A fully cast line retains five physical segments.

## Spectral water

The production ocean requires OpenGL 4.3. It uses Tidewater's four 256² cascades
(733, 157, 33.3 and 7.1 m), paired JONSWAP wind/swell systems,
packed GPU IFFTs, persistent compression foam and mip-filtered displacement and
derivatives. Weather blends its Calm/Breezy/Choppy/Storm spectra (3.5/7/12/20 m/s,
40/120/300/900 km fetch), .75–1.2 choppiness and wind-dependent foam without
resetting wave phases. Total energy is calibrated to .55/1/1.4/1.8 times Breezy's
RMS height to preserve Mariana's boat/hazard scale; Breezy is unscaled.
Wave damage, timing and balance rules live in
the model; the marked crest is now part of the rendered/sampled interface.
Steady-camera retains the existing ambient boat-motion suppression.
The complete boat presentation has a -.53 m draft offset, matching the imported
outrigger centres at model Y=.40 to mean sea level -.13. Attached props and the
rendered eye share it. Aiming uses that same presentation transform and sampled
water; gameplay coordinates, aim-cone thresholds and reach limits stay unchanged.

The anchored hull and fishing impulses drive a 512², .4 m wake grid with the
deep-water `|k| tanh(|k| depth)` operator and absorbing edge. Fishing has no
engine or helm. The homecoming uses a moving presentation transform and an
analytic foam trail during the crossing shots.
The renderer resolves opaque color/depth (including MSAA), then shades water with
dielectric Fresnel, sky/scene reflections, Snell refraction, absorption/scattering,
GGX highlights, crest translucency, procedural foam and refracted caustic maps.
The sea surface extends to 20 km using depth clamping. Reflections and marine haze use Mariana's sky/cloud function.

Sogod Bay is rendered in a separate far pass at chart scale, anchored to the
offshore fishing ground or to Malitbog's landing. The gameplay camera still
clips at 650 m. The village layout and shoreline share
`src/main/resources/models/malitbog/layout.properties` with Blender authoring.
The near-shore water uses inferred depth based on that shoreline, with shoaling
and breakers confined to the landing scene. Offshore water retains the deep
spectrum. The far terrain is schematic and the village is fictional. See
[the reference sheet](../assets/source/malitbog/REFERENCE.md) for sources and
the authoring coordinates.

Build without touching the root JAR:

```powershell
python tools/build.py --test --output-dir build/verification/2026-11-01-tidewater-water/isolated
java -ea -cp 'build/verification/2026-11-01-tidewater-water/isolated/build/test-classes;build/verification/2026-11-01-tidewater-water/isolated/mariana.jar;lib/*' com.mariana.render.OceanGpuChecks
java -ea -cp 'build/verification/2026-11-01-tidewater-water/isolated/build/test-classes;build/verification/2026-11-01-tidewater-water/isolated/mariana.jar;lib/*' com.mariana.render.WaterRenderChecks
```

The second fixture captures five 1280×720 views and reports synchronous median/p95
frame costs after warmup. Both run hidden, without desktop input or saves. Use
`-Dwater.output=...`, `-Dwater.frames=...`, `-Dwater.deck=true`, and `-Dwater.samples=4`
for isolated output, duration, normal fishing viewpoint and MSAA. Run the identical WaterRenderChecks bytecode against
an unchanged baseline JAR for a comparable performance test. Do not run GPU
benchmarks concurrently. `--smoke` also uses a hidden application window.

`com.mariana.render.WakeHeightGpuChecks` uses the same isolated test/JAR
classpath. It checks current-frame CPU water queries against the rendered wake
texture across multiple substeps, zero delta, repeated timestamps, fishing and
bucket impulses, and grid boundaries. It requires a hidden OpenGL 4.3 window;
it does not measure performance or establish Vulkan support.

## Hull and bucket water

Interior impacts drive a metre-based, fixed-step height/velocity grid with closed
wet hull boundaries and zero-mean displacement, adapted from Evan Wallace's WebGL
Water. HullWaterMotion retains the boat-tilt response; the model still owns flood
accounting. Bucket water uses a horizontal plane through the measured tapered
container, integrated volume and gravity-driven overflow at its lowest rim.

Leaks and bucket discharge render through a Babylon.js-derived screen-space
fluid pipeline: overlapping sphere depth, additive thickness, bilateral depth
smoothing, reconstructed normals, scene refraction, absorption and Fresnel.
Ballistic parcels retain swept boat-triangle contacts and receiver impacts.
Bailing bucket geometry participates in world depth before the liquid pass;
other held tools retain their foreground layer. Both depth accumulation and the
final liquid composite reject opaque hull/tool occlusion. This is a bounded
surface/ballistic approximation, not a full 3D SPH/PBF fluid solver. Elevated leak
seams still use authored pressure because the gameplay view has no breach depth.
Licenses and unmodified upstream shaders are retained with the source and JAR.

HullWaterRenderChecks runs without saves or desktop input. Use the isolated
test/JAR classpath described above with -Dhull.output=build/verification/<run>,
-Dhull.close=true, -Dhull.side=true or -Dhull.pour=true for camera views.
-Dhull.sequence=true captures every third frame; -Dhull.frames=240 covers
multiple cycles, pause/history retention, ocean impact and cleanup. Diagnostic
-Dhull.fluidDebug=1 displays reconstructed normals; =2 displays thickness.
Frame timings exclude PNG writes and include synchronous GPU completion. Run
comparisons sequentially with the same fixture bytecode against baseline and
revised JARs. These captures establish rendering behavior, not human visual
acceptance or native held-input playability.

## Settings

Title **Options**, pause **Settings**, or the current Help binding (default F1) opens
one menu. Tab/Up/Down moves the gold focus; Enter/Space activates buttons, and
Left/Right changes a focused value. Escape discards pending changes. Apply keeps
non-display settings immediately; Reset stages defaults until Apply. There are no
live previews before Apply. A display trial previews the complete draft, shows a
15-second real-time Keep/Revert dialog, and restores the complete previous state
on Escape, timeout or failure. Only Keep writes a trial to disk. A marker written
before the trial recovers the previous window dimensions on interrupted startup.
If recovery itself fails, the game attempts a 960×540 window.

Preferences use `settings.properties` beside the selected campaign file, separately
from schema-2 campaign data. `--settings-dir <directory>` overrides this location;
`--save-dir` alone already gives ordinary playtests independent preferences. Normal
player storage is `~/.fifth-tide/settings.properties`. The former LibGDX
`fifth-tide-settings` waterDetail preference is imported only for the normal player
profile when the new file is absent; its old file is preserved. Missing, invalid or
partial values use validated defaults. Binding conflicts in a hand-edited file
restore the default binding set. Save failures remain visible in the menu/toast;
current usable values remain in memory and Cancel can restore uncommitted changes.
Writes replace the preference file atomically where supported. No campaign
settlement, purchased upgrade or family record is edited by settings.

Startup precedence is defaults, stored settings, then CLI overrides. `--size` only
overrides the current launch dimensions, and `--mute` locks audio off for that run;
neither rewrites its preference merely by launching. Smoke uses an isolated file
under captures, disabled audio, 0x samples, no VSync, unlimited frames and a hidden
window. Debug defaults to its own run directory; scripts retain fixed stepping,
hidden windows and uncapped frames. Use an explicit `--settings-dir` to test other
preferences in those modes. Game input bindings never replace script commands or
reserved F2–F10 diagnostics. `tools/playtest.py` keeps preferences under
`build/playtest-settings/`, apart from `build/playtest-save/`.

Display offers windowed and exclusive fullscreen, device monitor/resolution/rate
choices, VSync, and independent limits of 30/60/90/120/144/240 FPS or unlimited.
Single-choice monitor/rate rows show the applicable value and are disabled.
Monitor choices show their position and primary status; on Windows the menu uses
the display target's friendly name when available and unambiguous, otherwise the
graphics backend's name. Numbers can change when the display setup changes.
Borderless mode is not exposed. Windowed dimensions are remembered independently
of fullscreen. Unsupported startup sizes are bounded to the display. F11 uses the
same confirmation path; exiting fullscreen restores the remembered window size.
Logical input/HUD coordinates remain independent of native backbuffer pixels.

The presets below control only presentation. Changing any preset-controlled value
that no longer matches a preset displays Custom. Default/reset is High.

| Graphics control | Low | Medium | High (default) |
| --- | --- | --- | --- |
| Anti-aliasing * | Off | 4x | 4x |
| World render scale | 67% | 100% | 100% |
| AMD FSR 1 | Off | Off | Off |
| Ambient occlusion | Off | Low: half resolution, 16 samples | High: full resolution, 32 samples |
| Anisotropy | 1x | 4x | 4x |
| Texture quality * | Half | Full | Full |
| Ocean mesh | Low | Normal | Normal |
| Reflections | Sky only | 12 ocean / 8 fluid ray steps | 24 ocean / 16 fluid ray steps |
| Caustics | Off | 80/40 photon grids, every other frame | 320/160 grids, every frame |
| Fluid | 50% resolution, 2 blur passes | 75%, 4 passes | 100%, 4 passes |
| Weather | 1/3 cosmetic rain/wind count | 2/3 | Full |
| Decorative water effects | 4 splash droplets, no shore breakers | 12 droplets, shore sheets | 28 droplets, shore sheets/spray |

Individual options also include 50/75/100% world resolution, Off/2x/4x/8x MSAA,
1/2/4/8/16x anisotropy, Quarter textures, and High ocean mesh. Unsupported MSAA and
anisotropy levels are excluded or clamped to device limits; the graphics page shows
running samples and maximum anisotropy. MSAA is a startup framebuffer choice, with
a lower-sample retry if GLFW cannot create a requested window. Texture quality
loads genuinely smaller base images and mip chains for boat/realistic asset maps:
Half uses 1/4 and Quarter 1/16 of Full's texels, before shared-map reuse. Atlas mip
limits shrink with their gutters. These two options show requested next-launch
values; the rest applies without recreating the complete world.

World scaling uses a separate depth/color framebuffer and resolves MSAA before
presentation. With AO also Off, FSR Off preserves linear SCALE presentation; Off at 100% retains
the direct rendering path and releases cached upscale targets. AMD FSR 1 offers
Ultra Quality (1.3x), Quality (1.5x), Balanced (1.7x), and Performance (2x).
When enabled it overrides SCALE, floors each physical backbuffer dimension divided
by that preset divisor (minimum one pixel), runs reference FP32 EASU into one
native RGBA8 intermediate, then RCAS (fixed 0.2 stops) into the original output.
The HUD/text and screen overlays remain native. Both programs and all targets are
checked before world updates; setup failure logs once and renders native that
same frame. Failure is latched until restart. A later FSR pass failure uses linear
presentation of the already-rendered world for that frame and native thereafter;
world exceptions propagate without repeating simulation. Resize/fullscreen and
MSAA changes recreate targets using actual physical dimensions.

FSR uses the game's existing display-oriented RGBA8 colors without gamma changes.
It adds no temporal anti-aliasing: fine lines, rain, foam and existing sky dither
can shimmer or sharpen. No performance improvement or visual score is implied.
It requires the same OpenGL 4.3 context as the ocean, without AMD-only extensions.
Ambient occlusion defaults to High, applies immediately, and uses the world target
even at native resolution. It reconstructs view-space geometry from resolved opaque
depth using the presentation camera, before any water capture, rain or held-tool
foreground. A deterministic .5 m hemisphere with .02 m bias, depth-aware filtering
and a 35% darkening limit shades nearby opaque contacts. Water captures that shaded
scene; sky, water, rain, foreground tools and HUD have no separate AO pass. Low
samples at half world resolution; High samples at full world resolution, before
scaling/FSR. Off releases AO targets. AO setup/pass failure logs once, keeps the
original scene that frame, and disables only AO until renderer recreation. Opaque
depth stays intact, including MSAA. SSAO cannot see offscreen/hidden geometry and
High adds GPU work; there is no temporal accumulation.
Fluid has its own lower-resolution depth/thickness/normal filtering
and full-target opaque-depth rejection. Reflections retain environment fallback;
disabled caustics uses neutral illumination. The fixed spectral simulation, wake,
coast queries, sampled heights, boat motion, flood accounting and action feedback
are independent of tiers. Core fluid streams and warning markers remain visible;
decorative droplet counts/shore sheets are the effects group. Physical weather
occlusion and hazard conditions remain active at every tier.

Audio exposes master, mute, effects and ambience. Sea/wind/rain loops use ambience;
creaks and one-shot interaction/thunder sounds use effects. Gain is master times
category; mute zeroes both, including active voices. There is no music/dialogue
category. Bite prompts, catch feedback, hull/tilt warnings and hazard panels provide
visual equivalents of essential sound cues. Reduced flashing removes lightning
light flashes while preserving thunder and storm/warning state.

Comfort offers sensitivity .04–.30 (default .13), inverted vertical look, steady
camera, 60–100° FOV (default 75), 100/110/120% text, toggle/hold bailing/patching/crate
work and wave bracing. Casting/reeling retains physical press/hold/release semantics.
Movement, tool changes and menus cancel ongoing work toggles; wave direction still
requires held port/starboard input. Bindings accept keyboard or five mouse buttons,
reject duplicates, and preserve Escape/Enter/Tab/arrows plus F2–F10 for navigation
and diagnostics. Escape cancels capture. The bindings page doubles as active control
help; gameplay prompts and hotbar labels use the same bindings.

Settings checks (isolated files and hidden OpenGL 4.3 windows):

```powershell
python tools/build.py --test
java -ea -cp 'build/dev/build/test-classes;build/dev/mariana.jar;lib/*' com.mariana.SettingsGpuChecks
java -ea -cp 'build/dev/build/test-classes;build/dev/mariana.jar;lib/*' com.mariana.render.TextureQualityGpuChecks
java -ea '-Dfsr.samples=4' -cp 'build/dev/build/test-classes;build/dev/mariana.jar;lib/*' com.mariana.render.FsrGpuChecks
java -ea '-Dao.samples=4' -cp 'build/dev/build/test-classes;build/dev/mariana.jar;lib/*' com.mariana.render.AoGpuChecks
java -ea '-Dao.samples=4' -cp 'build/dev/build/test-classes;build/dev/mariana.jar;lib/*' com.mariana.render.AoWorldChecks
```

`SettingsGpuChecks` uses instrumented input, not physical desktop events. It checks
apply/cancel/reset, window/fullscreen trials, timeout, shortcuts, bindings and menu
captures at 960×540/120% text plus 4:3 resize. `WaterRenderChecks` and
`HullWaterRenderChecks` accept `-Dsettings.tier=0/1/2` and `-Dsettings.fov=60/100`.
Use `-Dwater.samples=0/2/4/8` for startup sample checks where supported. Water timings
measure synchronous CPU render cost including GPU completion, without VSync/swap or
PNG writes; they are not GPU timer queries. Use identical fixture bytecode, scene,
frame count, hardware and samples for baseline/tier comparisons, sequentially.
None of these fixtures establishes human comfort or normal physical-input play.
`FsrGpuChecks` checks actual EASU/RCAS compilation, all presets, edge pixels,
separate framebuffer/viewport/fullscreen-state restoration, odd resize, Off/native,
shader-failure fallback and repeated disposal. Repeat with `-Dfsr.samples=0` for
single-sample coverage; it measures no FPS or visual-quality score.
`AoGpuChecks` checks flat/background preservation, contact darkening, unchanged
depth, GL state, both tiers/all FSR presets, scaling, odd resize, Off/disposal, and
forced AO setup/pass failure with FSR still usable. Repeat with `-Dao.samples=0`.
`AoWorldChecks` captures fixed deck/support and storm/tool views at Off/Low/High,
with synchronous median/p95 timings after warmup. It accepts `-Dao.output=...`,
`-Dao.samples=0/4`, `-Dao.fsr=0..4` and `-Dao.scale=50/67/75/100`.

## Save compatibility

Schema is **2**; default is `~/.fifth-tide/save.properties`.

| Economy metadata | Completed-sale interpretation |
| --- | --- |
| Absent / 1 | Historical PHP 100 per sold fish |
| 2 | Original common/uncommon/rare PHP 100/200/500 |
| 3 | Current PHP 50/100/250 |

Preserve nominal cash, purchased upgrades, recorded targets, deliveries,
shortfalls and settled earnings. Mixed historical/current targets are valid.
Never reprice a completed sale, resell a loaded catch or charge/refund a purchase
again. Future shop costs use the current scale; old wallets are not rescaled.

STORY/PLAYING/FAILED and unsettled sunset restore that day's STORY dawn,
discarding the attempt. Sunset settlement is automatic. SHOP retains the
settlement and purchases and resumes at the landing. WON retains the ending.
Cinematic progress and village position are session-only. Fatal retry preserves
earlier family history and restores dawn equipment.
Schema 1 is intentionally rejected. Persisted SMALL/MEDIUM/LARGE species names
remain valid; appended species names require a supporting binary. Older binaries
may reject newer species, targets or economy 3. Keep explicit compatibility tests
with any persistence change. Choose stage never saves campaign progress.

## Choose the right check

| Check | Proves / does not prove |
| --- | --- |
| Build with `--test` | Compilation and deterministic model/input/CPU-weather rules; not graphics or human difficulty |
| `sh play.sh --smoke --screenshots ./build/smoke` | Real renderer and scripted campaign; not native aiming or balance |
| Normal isolated game | Only the input, sound, saving and interactions actually exercised |
| [Human checklist](PLAYTEST.md) | Open until actual observations are recorded |
| `tools/input-smoke-x11.py` | Linux-only real input; requires an isolated 1600x900 X11 display, never an active personal desktop |

`--smoke` stores saves below the screenshot directory even if `--save-dir` is
also passed. A GUI/OpenGL context is required for graphical checks. Windows
classpaths use `;`; Unix uses `:`. Use launchers for macOS's first-thread option.

After building, these Windows PowerShell commands run existing fixtures without
reading/writing a campaign or injecting desktop input:

```powershell
java -ea -cp 'build/dev/build/test-classes;build/dev/mariana.jar;lib/*' com.mariana.render.FishingCastRenderChecks
java -ea -Xmx1G -cp 'build/dev/build/test-classes;build/dev/build/classes;lib/*' com.mariana.render.WeatherPreview --scripted
```

The cast fixture checks 96 cast poses and 24 hauling poses across rod levels/weather. WeatherPreview's
script runs 1,560 frames; interactive keys: 1/2/3 rain/wind/both, Space viewpoint,
T tilt, M moving prop, P pause, C capture, Esc exit. Output: `build/weather-preview`.
Historical one-off Java harnesses remain inside the [history archive](archive/README.md),
not active build inputs or proof of current behavior.

## Package and troubleshoot

```sh
python tools/build.py --test
python tools/build.py --root
python tools/package_codex.py --output ./build/Mariana_Developer.zip
```

The legacy script name remains; its default output is
`../output/Mariana_Codex_Kickoff.zip`. It packages source, bundled dependencies,
resources, guides, compact historical archive, notices, upstream sources, launchers
and the root JAR. It verifies ZIP inventory/CRC and every distribution hash,
and refreshes BUILD_MANIFEST.json. Graphify data and build/test outputs are
excluded. `tools/package.py` is the game-only exporter.
The explicit `--root` build replaces the tracked root JAR; close any game using it
first. Packaging refreshes the tracked manifest; review it before committing. GitHub Actions runs
these steps in a clean checkout and uploads the ZIP after successful checks. Its
tooling checks exclude graphical developer-mode checks, which require an OpenGL
4.3 display; Blender integration remains opt-in.

Extract into a new location to test delivery. Check the immutable packaged JAR
before rebuilding there: a rebuild can change ZIP metadata and its hash without
changing behavior. The original provenance manifest is retained under
`docs/reference/ORIGINAL_BUILD_MANIFEST.json`; it is not current navigation context.

For native-load errors, check JVM/native architecture, adjacent `lib/` and the
launcher. For stale graphics, coordinate a normal relaunch with the player;
Continue restores dawn. Never overwrite a JAR while another JVM is loading it.
An earlier settlement class-loading error passed reruns but has no confirmed
cause: preserve logs and the JAR hash if it recurs. No display means graphical
checks are unavailable, not passed. Build/package sequentially after source
stabilizes; do not discard another developer's work to obtain a clean result.

### Boat-balance emergency

Hold E anywhere during a wave to brace in the central cockpit at (0, 1.4).
This intentionally avoids a run to a marker. Releasing E frees movement and tools;
use click for tools during a wave because E takes priority for bracing. Bracing
cancels fishing, blocks tools and jumping, and rests under the canopy. Other
hazards continue; pause/help freeze game time. Resolution/failure/retry clear the
brace view and held direction never persists between ticks.

A is port/-X, D starboard/+X regardless of camera yaw. The incoming/raised side
is the required key; downhill rocking is the opposite side. A 9-second cosine
roll cycle changes direction every 4.5 seconds (first switch 2.25 seconds after
the 3.5-second warning). Ten accumulated seconds following the cue level the
boat; mistakes erode recovery at .25 seconds per second and increase capsize
pressure, with wrong input 1.5 times worse than neutral. The event is bounded at
32 seconds: capsize is fatal; surviving an incomplete recovery adds 9 water and
5 hull damage, successful recovery adds 2 water. Campaign/save rules are unchanged.

Runtime rail meshes 0105/0137 map to the source inside top rails. After the
renderer’s 180-degree yaw their bounds are |x|=.586..966, y=1.186..1.380;
benches top out at 1.045. Grips at (+/-.91, 1.28, 1.10) sit between canopy
posts at z=.55 and 3.55; braced eye height is 1.9. General walking now follows
the measured central floor via `BoatDeck`. CPU checks verify
the grip resource bounds, but clipping and comfort require a normal-input playtest.

The spectral ocean keeps running. Emergency roughness targets its strongest
preset and a broad additive crest follows the model’s direction/strength, using
the same CPU and shader profile. Emergency blending and boat heel unwind after
resolution. This presentation cannot decide recovery or failure.

### Measured boat and fishing loop

The runtime asset has identity nodes; the renderer applies a 180-degree yaw.
Boat-local forward is -Z, port -X. `BoatDeck` owns the measured floor, player margin,
crate, gear and shade contract. Floor top is .688 m; side benches and end bulkheads
exclude the outriggers and raised ends from walking. Normal eye height is 2.15 m;
jumping under the canopy is limited by headroom. The -.53 m draft offset remains.

Hold left click (or E outside a wave), then release toward unobstructed water.
Charge fills in 1.2 seconds and sets 4.5..11.5 m range independently of pitch.
`Ocean` owns at most 24 identified living fish in schools, groups and singles.
`FishingLine` attracts an actual nearby fish, moves its mouth to visible bait .07 m
below sampled sea, exposes a bite,
and requires a fresh click to hook. Hold to reel; release to ease tension. Sustained
strain breaks the line and sustained slack frees the fish. Q, movement, tool swaps,
bracing, rod loss, sunset and retry release ownership. Pause/help freeze time;
release physical controls before resuming. All seven persisted species names and
food/sale values remain unchanged. Rod upgrades improve attraction, hook time,
reel speed and strain growth. No species keyboard challenges or selectable circles remain.

`FloodSurface` fits conservative hull sections cut from runtime triangles. It rises
from .700 to 1.160 m with bounded slosh; 100 model water still means failure. Leaks,
typhoon rain and wave outcomes remain the only ingress sources; ordinary showers
remain visual. Typhoon ingress counts only time after its five-second warning.
Bailing subtracts model water and drives visible pouring. This is not a fluid solver.
The hooked fish and line share a smooth hauling envelope over the measured floats
and net platforms and raised ends; articulated tackle, snag physics and human
realism remain unverified.

Bantay is retired from active play, including spotting, petting, alerts and bark.
His former 10% wave assistance is now the explicit .90 baseline stability factor;
brace controls, direction cycle, recovery, timeout and water/damage outcomes remain.
Inactive dog source/assets are retained. No dog fields occur in schema-2 saves.

## Developer diagnostics

See [Developer mode](DEBUGGING.md) for isolated practice scenarios, fixed stepping, overlays and evidence.
