# Preserved renderer benchmarks

`tools/benchmark.py` drives the **benchmark branches**, not the distribution launcher.
Use `codex/benchmark-opengl` (base `382cb4e5e5c4caf4e5feec71be6b0fae13f20939`)
and `codex/benchmark-vulkan` (base `f6e186c0c82487c947f9b554404186ffc2ecb5f1`).
Preservation branches and `dev/nate` remain unchanged. Builds leave the root JAR untouched.

## Build and CPU validation

From each benchmark worktree in PowerShell:

```powershell
$env:PATH='C:\Program Files\Java\jdk-27.0.1.0.3\bin;'+$env:PATH
$env:FIFTH_TIDE_BENCHMARK_JAVA='C:\Users\Nathaniel\.jdks\corretto-22.0.2\bin\java.exe'
python tools/build.py --test --output-dir build/benchmark
python -m unittest tools.test_benchmark -v
java --enable-native-access=ALL-UNNAMED -cp 'build/benchmark/fifth-tide.jar;lib/*' com.fifthtide.benchmark.BenchmarkSpec
```

The Java spec checks initialization, bounded options and reproducible snapshots for all
six scenes without initializing graphics. Game CPU tests do not prove GPU safety.
On Vulkan also run `com.fifthtide.render.VulkanShaderSourceChecks` using classpath
`build/benchmark/build/test-classes;build/benchmark/fifth-tide.jar;lib/*`. It compiles
the actual FFT/wake sources using shaderc on CPU without Vulkan initialization.

The first Vulkan world attempt exposed a Windows CRLF checkout portability bug:
multiline source adapters could not replace standalone uniforms. The benchmark
variant normalizes CRLF to the preserved Git blob's LF at the existing text-resource
boundary. Original asset bytes and shader expressions are unchanged. Identity
labels this as **Vulkan + Windows shader newline portability fix**; the failed
unmodified attempt remains evidence, separate from subsequent measurements.

## Progressive execution

Use a **single shared results directory** for both worktrees, so the backend STOP
latches and GPU lock apply to every run. Start with context/device creation only.
The following Vulkan example can also target `--backend opengl --root <GL-worktree>`:

```powershell
$results='C:\Users\Nathaniel\Desktop\USC COLLEGE\OOP\fishing-game\build\verification\2026-11-04-renderer-benchmark\results'
python tools/benchmark.py run --backend vulkan --output "$results/vulkan-init" --stage init --width 320 --height 180 --quality low --warmup 0 --seconds 1 --frames 1 --comparison safety
python tools/benchmark.py run --backend vulkan --output "$results/vulkan-tiny" --width 320 --height 180 --quality low --warmup 0 --seconds 1 --frames 3 --comparison safety
```

Review each run's logs, identity, telemetry and Windows events before increasing load.
An output directory is never reused. A device loss, driver reset, native crash,
timeout or abnormal exit creates `STOP-vulkan.json` or `STOP-opengl.json` and blocks
subsequent runs. An interrupted runner retains `ACTIVE-<backend>.json`. These files
are never cleared automatically. A timeout can stop a process but cannot guarantee
recovery from a GPU/OS hang. Do not retry after device loss/reset/hang.

Only after successful safety checks, use the native-resolution high preset:

```powershell
python tools/benchmark.py run --backend vulkan --output "$results/vulkan-calm-720-high-r1" --scenario calm --width 1280 --height 720 --quality high --warmup 10 --seconds 120 --comparison as-implemented --timeout 600
python tools/benchmark.py run --backend vulkan --output "$results/vulkan-calm-1080-high-r1" --scenario calm --width 1920 --height 1080 --quality high --warmup 10 --seconds 120 --comparison matched --timeout 600
```

Repeat only while stable, targeting five 120-second runs. Alternate the backend
order on successive repetitions. Run all six scenarios at each resolution.
Use `--vsync true` for a separately labelled frame-paced comparison, never pooled
with throughput. `--instrument false` measures instrumentation overhead in otherwise
identical runs. `--dry-run` prints the command without launching graphics.

`--comparison matched` is a **label**, not proof of visual equivalence. High uses
100% world scale, requested4x MSAA, full textures and4x anisotropy on both branches;
identity records actual MSAA/internal dimensions. Low uses67% world scale and is
only a safety tier. Backend differences in assets, shaders, temporal passes and
implementation remain part of the production comparison and must be reviewed.

## Workloads and time

Both adapters use the identical `BenchmarkSpec`, seed72831,75-degree camera,
daylight progress.35, fixed1/60-second presentation steps and periodic camera motion.
Spec V2 fixes camera near/far to 0.08/650 and FOV to 75; fishing and composite include one hooked fish at the bait. They render the actual production world, water, effects and foreground models.
HUD, menus, audio, input and campaign simulation are excluded. `update_ms` measures
snapshot/camera generation, **not gameplay simulation cost**.
The initial 24-fish population comes from `GameSession(72831)` and is reused
unchanged while presentation animation advances. No personal campaign is loaded.

Warmup is `ceil(--warmup*60)` **simulated frames**, not elapsed wall seconds. Both
backends therefore reach the same deterministic scene time/history before measuring.
`--seconds` is measurement wall time. Faster renderers traverse more simulation
time; summaries report this span. `--frames` optionally bounds total rendered
frames, including warmup. Very short safety runs are not benchmark baselines.

Scenes: calm ocean, full tropical storm/rain/fog, a camera near the existing
shoreline,65% interior flood with bailing/leak, rod reeling/tension animation,
and composite storm/flood/leak/shark effects. These are controlled presentation
snapshots, not claims that normal gameplay necessarily produces all combinations.

For corresponding captures run each backend separately with `--capture true
--warmup 0 --frames 121 --seconds 120`. PNGs are taken at global simulation frames
0,60,120. All capture-run rows are excluded from timing summaries; image readback
can stall and affects later frames. No pixel matching is asserted automatically.

## Metrics and evidence

Each run saves command, tested commit, JAR SHA256, environment inventory,
`identity.json`, raw `frames.csv`, keyed asynchronous `gpu.csv`, process log and
external `telemetry.jsonl` (Windows). The runner never estimates unavailable GPU
metrics. Missing thermals/counters remain null and telemetry errors are retained.
External telemetry samples process CPU/memory, GPU adapter memory, per-process GPU memory and
engine utilization and CPU clocks every2seconds where Windows permits. Adapter
memory is system-wide; integrated graphics shared memory is not dedicated VRAM.
Available system RAM and page-read/input rates help identify paging confounders.
CPU clock is not a GPU frequency measurement. Sensor absence limits thermal claims.
Windows thread CPU time can be quantized to 15.625 ms; zero per-frame median does
not establish zero CPU work. Prefer mean/summed CPU time over a longer interval.

Vulkan timestamp queries bracket the submitted frame command buffer and five
coarse intervals: prepare, opaque, water/foreground, temporal, composite. Queries
are read without `WAIT` after the renderer's **existing** reusable-frame fence;
no additional queue-idle/fence waits are introduced for timing. Initialization,
uploads and any standalone submissions are outside this scope. CPU frame period
includes CSV/logging overhead. Vulkan `wait_ms` measures the existing prior-frame
fence; `render_ms` includes CPU preparation, native recording/submission and
swapchain acquire/presentation waits. GPU intervals do not measure those CPU waits.
Vulkan also separates `prepare_ms` (world presentation and mesh preparation) from
`submission_ms` (command recording, submission, acquire and present CPU wall time).
`wait_ms` includes completed-query collection along with the existing frame fence.
Runs abort if a frame is skipped or not presented, so a minimized window cannot
artificially increase reported throughput.
OpenGL scope is the asynchronous elapsed-time query around its production world
render. Compare these scopes explicitly before interpreting differences.
Draw/dispatch counts and native-call overhead are currently unavailable (blank),
not fabricated from scene-object counts.

```powershell
python tools/benchmark.py analyze "$results/vulkan-calm-720-high-r1" "$results/opengl-calm-720-high-r1"
```

This regenerates each run's `summary.json` and sorted frame-time
`distribution.svg` without pooling configurations. Average FPS is1000*N/sum(ms).
P95/P99 use nearest-rank percentiles.1%/0.1% lows are1000 divided by the mean of
the slowest `ceil(N*.01)`/`ceil(N*.001)` frame times. Variance is population ms²;
stutter counts report frames>50ms and>2x median separately. GPU rows join exact
frame IDs and include only measured frames with completed timestamp results.
Available coarse GPU pass intervals also report mean, nearest-rank P95, sample
count and exact zero count; a zero interval is retained rather than invented or
discarded. These are command-timeline intervals, not GPU utilization percentages.
Cold context/ready/first-render CPU wall timings are separate from steady frames.
`first_frame_ms` ends at the first present call's return; it does not measure
physical display scanout or guarantee the first image has finished displaying.
No generated frames or upscaling are part of the baseline. FSR remains separate.

For paired frames, optional already-installed Pillow supplies pixel diagnostics:

```powershell
python tools/benchmark.py compare-images "$results/opengl-calm-720-capture/frame-000060.png" "$results/vulkan-calm-720-capture/frame-000060.png" --output "$results/visual-calm-frame60" --tolerance 8
```

This writes normalized RGB mean absolute error, root mean square error, fraction
of pixels exceeding the maximum-channel8/255 tolerance and a4x brightened absolute
difference PNG. Different dimensions fail rather than silently resampling.
Pixel scores cannot rank realism or establish visual equivalence; corresponding
screenshots and sequences still require human review of effects and continuity.
If Pillow is absent, the tool reports that fact and installs nothing.

`plan --opengl-root <path> --vulkan-root <path> --output <shared-results>` emits
the proposed five-repetition120-second protocol in alternating backend order.
It never executes the plan or treats proposed runs as evidence.

`compare-runs FIRST SECOND --output DIRECTORY --matched-prefix` rejects missing or
different Spec V2 camera, settings, source hash or JVM identities and compares only
an identical contiguous measured frame/time prefix. The source hash records the
worktree source at launch; build the JAR from that source before running. Matching
inputs do not establish pixel or temporal visual parity. Old pilot runs lack the
required camera identity and cannot be treated as matched evidence.
