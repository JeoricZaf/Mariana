# Native Java Vulkan backend

Vulkan is the sole project graphics backend. `play.bat`/`tools/playtest.py`, direct
JAR and Gradle launches all use `VulkanGameHost`, with GLFW `NO_API` and native
world/effects/HUD rendering. `--renderer=vulkan` is an optional compatibility flag;
`--renderer=opengl`, unknown values and duplicate selections fail before window
creation. A missing Vulkan loader/device/driver is a launch failure; there is no
OpenGL fallback. A reported successful Intel Arc game session does not establish
hardware stability or full visual/gameplay acceptance.

Project-owned GL renderers, context initialization, implicit GL constructors and
LWJGL OpenGL bindings/natives have been removed from source, dependency acquisition,
build classpaths and distribution. LibGDX remains for math, CPU ModelData/node
animation, Pixmap decoding, font layout and desktop files/preferences/OpenAL/logger
services. Its bundled unused GL classes/interface types do not select a renderer.
The retained GLSL assets are compiled to SPIR-V by Shaderc for Vulkan; upstream
reference sources, assets and notices remain preserved.

## Device safety and verification

**Hardware Vulkan integration still has an unresolved `VK_ERROR_DEVICE_LOST`.**
The development laptop has also suffered complete hangs requiring forced power
offs. Do not rerun hardware/full-game/stress GPU suites on that device as a
routine check. A process timeout does not prevent a GPU/OS hang. `test_debug_mode.py` runs CLI/rejection checks without a graphics window by
default. Its actual capture test requires `FIFTH_TIDE_GRAPHICS_TESTS=1`; do not
enable that on this laptop as a routine check. Never overlap graphics workloads.

CPU build/model validation uses an isolated output and does not launch a window:

```text
python tools/build.py --test --output-dir build/verification/local-vulkan-cpu
```

An explicit software-only diagnostic is available when a CPU Vulkan ICD such as
SwiftShader is already present. Supply its existing manifest and a fresh output
directory; the tool copies/resolves the manifest without changing its source:

```text
python tools/verify-vulkan-software.py --icd PATH_TO_CPU_ICD.json --output-dir build/verification/local-vulkan-software
```

The child process overrides driver discovery, disables implicit overlay layers,
omits the OpenGL binding/application backend, and enumerates devices before
creating any logical device or window. It rejects every non-CPU device. The small
sequential fixture checks frozen world output, all three native rod bends/rest
restoration, rain contribution, original coastal curtains/spray, hull/bucket/flow/
fluid contributions, an actual wet boat scene, six tool thumbnails, independent
spatial/water/fishing overlays and recognized-device-loss resource disposal through fault injection
after a completed software frame. It limits the child lifetime to 180 seconds.
Software rendering does not certify hardware stability, performance, temporal
quality, or full visual parity. Core and synchronization validation run when the layer is available;
pre-existing loader diagnostics are reported separately from new API errors.
The runner then starts a second, sequential CPU-guarded child for the real native
debug coordinator. It checks script frame barriers, two paired PNG/state captures
and isolated saves/settings. That child includes LibGDX's files/audio backend
interfaces; both children exclude the OpenGL binding and never create a GL context.

Hardware fixtures remain explicit for a stable test device:

```text
python tools/verify-vulkan.py --output-dir build/verification/local-vulkan
python tools/verify-vulkan-integration.py --output-dir build/verification/local-vulkan-integration
```

These commands use isolated builds/saves. The former GL comparison option and
fixtures have been removed. Hidden fixtures inject callbacks and do not prove
physical-input playtesting. Windows hardware certification is outstanding;
Linux/macOS and AMD ML execution are also unverified.

## Ownership and rendering

Use the native objects on one thread. Close scene/HUD/model owners before the
renderer, then close `VulkanContext`. It owns GLFW initialization/termination and
must not share a simultaneous GLFW owner. One frame
is in flight. Resource mutation waits for its frame fence; normal rendering does
not use per-frame device-idle waits. Screenshot readback is explicit.

`VulkanResources` owns buffers, images/views/samplers and indexed meshes. CPU
vertices contain position XYZ, normal XYZ and UV; upload adds white vertex tint
for the shared 48-byte native format. Mutable rod vertices use host-coherent
storage updated only after the frame fence. Vulkan pipeline vertex declarations
match mesh, model, position-only or procedural shader inputs.

`VulkanModel` reads the actual G3DJ `ModelData`, preserves material/node
associations and bind transforms, and retains a GPU-free `CpuRig` for the original
viewmodel animations. Rod bending retains mesh-local `RodDeformation` before applying bind and posed
transforms. Unsupported skeletal/layout
data still fails explicitly; arbitrary skinning is not implemented.

`VulkanMaterials` adapts the bundled LibGDX boat shaders and original
`asset.vert`/`asset.frag`. It supplies original diffuse/specular/shininess values,
normal and packed roughness/metalness/occlusion maps, shared `SceneLighting`,
moving porch light and fog. Material descriptors own their uniform buffers;
texture caches own shared maps. Realistic maps repeat with full mip chains; the
boat atlas clamps with its quality-dependent maximum mip level. Texture quality
retains the original bilinear pixel reduction and takes effect on the next
launch. Anisotropy changes live, clamps to the enabled device limit, and updates
all affected descriptors after the frame fence before retiring old samplers.
Full visual parity still requires completion.

`VulkanWater` ports original sky/ocean shading, foam, FFT, wake, coast and caustics.
Completed simulation fields are published for both drawing and CPU height
queries; next-frame compute/readback is recorded after drawing and collected
after the frame fence. Frozen captures do not advance fields. Shared
`BoatPresentation` supplies rocking, camera, water aim and measured cast geometry.
This architecture still needs hardware/rendered-query parity certification.

`RainGeometry` retains the original seeded rain, full sky-to-drop triangle
occlusion and sea clipping. Native collision collection follows
authored rigid poses and rod flex, including the visible tools and air line.
`VulkanRain` draws the same alpha ribbons against world depth after water and
before the foreground depth clear. `VulkanBreakers` ports the original coastal
transect compute, ballistic curtains and impact spray. Spray uses triangle
billboards with the original point footprint; no large-point feature is needed.
Both native effects test depth without writing it. Weather/effects quality controls
are active; full visual parity and hardware certification remain outstanding.

`WaterFlowGeometry`, `FluidGeometry` and `FloodGeometry` share the original CPU
volume, collision, ballistic, impact, sphere and hull-contour math.
`VulkanLiquids` draws the deformed hull pool, horizontal volume-correct bucket
surface and original flow shader. `VulkanFluid` ports the original sphere
depth/thickness, two/four bilateral blur passes and optical composition. Each
liquid layer captures the preceding scene color/depth outside its render pass;
it cannot sample its own output. Ocean, hull, bucket and flow parameters have
separate buffers/descriptor sets, preserving their distinct draw-time values.
Fluid depth/thickness use private targets and explicit render-pass dependencies.
The order is opaque capture, sea/breakers, hull, bucket, flow, reconstructed fluid,
rain, foreground depth clear/tools, HUD. Empty liquid layers are skipped.
Fluid and the other graphics controls are active. The world has its own color/
depth target at 50/67/75/100% scale; a native linear composite precedes display-size
debug overlays and HUD. Fluid reconstruction, water captures and spray footprints
use the actual world dimensions. MSAA takes effect on the next launch, with the
highest supported count up to the requested 2/4/8 samples. Sample capabilities
include the color/depth formats and Vulkan 1.2 depth resolve support; unsupported
choices are skipped in the menu. Every world/liquid pass resolves color and depth,
retaining the multisample attachments across load passes. Depth uses MIN when
supported, otherwise SAMPLE_ZERO. Private fluid passes, thumbnail atlases and HUD
remain single-sampled. Full visual/motion acceptance remains a manual check.

`VulkanHudCanvas` implements the existing `HudCanvas` contract with persistent
vertex storage, original font atlases, panel patches, shapes and gradients.
`VulkanToolIcons` photographs the actual six tool meshes into a one-time native
128-pixel-cell atlas using the original lighting, clothing exclusion and shared
`ToolIconPose` framing. The HUD borrows sampled regions from the scene-owned atlas.
`SceneGeometry` shares original warning/alert, line, float, bait and metal hook
meshes; native procedural materials retain diffuse/specular/emissive
values. Catch display remains visible independently of selected-tool availability.

Native `--debug` and `--debug-script` use the same coordinator/controller and
isolated output rules. Diagnostics report the actual boat transform,
five CPU water samples, presentation camera and tested cast ray. Native one-pixel
overlays consume `DebugWorldOverlay.geometry` and its original colors after
foreground tools, before HUD. Debug PNG capture uses the backend capture seam.
This is developer tooling, not physical-input or full campaign certification;
native `--smoke` remains gated pending that unfinished acceptance. The laptop's
hardware safety restriction above applies equally to debug launch.

## Temporal resources — integration is still incomplete

The held-tool pass uses a separate depth attachment while loading the original
world color (and retaining its multisample color when enabled). Final post-water
world depth is no longer erased. `VulkanTemporalDepth` composes single-sample R32
world/tool depth on the GPU: tool coverage overrides world depth, even when its
numeric depth is farther away. It must not use MIN between these independent
depth layers. Native overlays and HUD remain after world compositing.

`VulkanFrameHistory` owns immutable prepared/submitted camera snapshots. Only a
successful queue submission publishes history; skipped acquire/resize frames and
repeat captures do not. Invalidation requested by a HUD action after world
preparation still permits that prepared frame to submit, and resets the next
frame. Explicit player/load/retry/scenario reset hooks, day/cinematic/steady-view
changes, target generations, scale/extent, camera projection/cuts and time
discontinuities invalidate history. A pixel-jitter matrix helper does not mutate
the camera used for gameplay aim, collision or diagnostics; production jitter is
not yet enabled.

`VulkanObjectHistory` identifies mesh parts by stable scene-instance keys rather
than draw-list positions. Fish and hazard identities survive reordering; tools,
line segments and warnings have distinct keys. Retired/new instances and
world/foreground transitions reset their previous poses. The native RG32 motion
pass supplies unjittered previous-minus-current UV velocity for cameras, rigid
objects and mutable rod vertices. Mutable meshes retain GPU previous-vertex
buffers and publish them with GPU copies after motion consumers in the same
submission. Infinite-sky motion excludes camera translation. An unchanged camera
has exact zero camera velocity rather than inverse-projection roundoff.

`VulkanWaterMotion` evaluates the original ocean vertex algorithm against both
current and submitted spectral/wake mip chains, coast time/profile, hazard state,
camera-dependent LOD and camera matrices. Its previous fields remain GPU-owned;
no new CPU field readback is used. Frozen captures retain the submitted motion
image. Final depth rejects water/rigid surfaces hidden by foreground geometry.
These paths are exercised by the explicit software runner, including fixed-camera
water deformation, independent vertex deformation, reset/retirement, single/MSAA
depth composition and the actual coordinator. This is not temporal-quality or
hardware certification.

`VulkanFsr` calls the pinned signed AMD SDK Vulkan loader/upscaler and queries the
actual provider/resources. Actual FSR dispatch fixtures exist, but game frames
do not yet use FSR; the linear world composite is not FSR. Temporal liquid/particle
motion and transparency/reactivity/composition masks are implemented. Production
jitter/exposure, FSR resource formats and provider/capability/fallback integration
remain unfinished. The current masks use R32_SFLOAT; the FSR wrapper expects
R8_UNORM. FSR is optional work, separate from removal of the OpenGL backend.
Other scene details and full application acceptance remain unfinished.
No full-game performance or PR-readiness claim is justified.

## Synchronization and shutdown

Acquisition waits explicitly declare their semaphore count. Compatible clear/load
render passes preserve opaque depth for water capture. Swapchain images own
their views, depth targets, framebuffers and presentation semaphores. Out-of-date
or suboptimal surfaces recreate; minimized zero-size surfaces skip rendering.
A format change requires complete renderer/pipeline reconstruction.

Known device loss stops new frame work. Disposal tolerates that condition and
continues destroying owned resources; it does not attempt to resume rendering.
Ordinary synchronization failures still propagate. This cleanup behavior is not
a fix or diagnosis of the hardware device-loss cause.

The software synchronization fixture also covers ocean initialization: only the
base mip is cleared before FFT dispatch, and higher levels are generated from it.
Clearing the whole chain previously left an unsynchronized clear-to-mip layout
transition. Fixing that source defect does not establish the cause of hardware
device loss.

With `VK_EXT_swapchain_maintenance1` and its dependencies/features, presentation
fences retire presentation resources. Otherwise the conventional device/queue-idle
fallback remains. Unextended Vulkan does not formally fence final presentation;
do not claim an idle wait proves presentation-engine completion.

References: [GLFW Vulkan guide](https://www.glfw.org/docs/3.3/vulkan_guide.html),
[Khronos semaphore lifetime](https://docs.vulkan.org/guide/latest/swapchain_semaphore_reuse.html),
[SwiftShader](https://github.com/google/swiftshader),
[Vulkan driver overrides](https://vulkan.lunarg.com/doc/view/latest/windows/LoaderDriverInterface.html).
