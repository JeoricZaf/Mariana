# Developer mode

Build an isolated executable from the repository root (Java 17+ and Python required):

```sh
python tools/build.py --test --output-dir build/verification/developer-mode/work
java -jar build/verification/developer-mode/work/fifth-tide.jar --debug --mute --size 960x540
```

Developer mode always shows DEBUG and starts a fresh, frozen practice session.
It bypasses campaign loading and checkpointing. `--debug` rejects `--save-dir`,
`--screenshots`, and `--smoke`; `--debug-script` requires `--debug`.
Output is confined to a unique directory below
`build/verification/developer-mode/runtime/`, relative to the working directory.
There is no listener or network control service.

| Key | Action |
| --- | --- |
| F2 | Toggle read-only panel; does not pause or change cursor ownership |
| F3 | Toggle independent debug freeze |
| F4 | Advance one 1/60 second step while frozen, outside pause/help |
| F5 | Reset/cycle calm, rough, fishing |
| F6 / F7 / F8 | Toggle spatial / water / fishing overlays independently |
| F9 | Capture PNG and structured state |
| F10 | Toggle input telemetry (off initially) |
| F1 / Escape | Existing help / pause |
| F11 / F12 | Existing fullscreen / screenshot |

Scenarios use seed 72831: calm and fishing use Day 1, rough uses Day 5.
Reset creates a new practice model and renderer, clearing temporal history.
Debug simulation uses fixed steps with a render between every step; frozen frames
do not advance simulation or visual time. Resuming drops elapsed wall time.
These are reproducible starting conditions, not guaranteed hazard combinations.

## File automation

Save this document as `build/verification/developer-mode/scenario.json`:

```json
{
  "version": 1,
  "commands": [
    {"action": "scenario", "name": "rough"},
    {"action": "overlay", "name": "water", "enabled": true},
    {"action": "overlay", "name": "spatial", "enabled": true},
    {"action": "step", "count": 180},
    {"action": "capture"},
    {"action": "quit"}
  ]
}
```

```sh
java -jar build/verification/developer-mode/work/fifth-tide.jar --debug --debug-script build/verification/developer-mode/scenario.json --mute --size 960x540
python -m unittest -v tools.test_debug_mode
```

The input is one UTF-8 JSON object, version 1, at most 64 KiB and 128 commands.
Only the fields shown above are supported. Scenario names are calm/rough/fishing;
overlay names are spatial/water/fishing. `step.count` is an integer 1–600.
`capture` and `quit` take no extra fields; a final quit is required.
Unknown fields, malformed input and invalid options fail before window creation.
Scripts run in a hidden native window; each step has a rendered frame barrier.
Vulkan is the sole renderer and supports `--debug` and `--debug-script` with
native diagnostics, overlays, tool thumbnails and captures. Full hardware and
physical-input certification remain incomplete. Follow the
[Vulkan device-safety restrictions](VULKAN_BACKEND.md#device-safety-and-verification);
do not run hardware graphics on the development laptop as a routine check.
The explicit CPU-driver runner documented there verifies the native debug
coordinator without exercising that laptop's hardware graphics driver.
Capture occurs after world and HUD drawing. Completion prints
`DEBUG_RESULT <absolute-result-path>` and records command outcomes and capture paths.

Each `capture-0001/` directory contains `frame.png` and `state.json`; `result.json`
lives at the run root. State records model values, fixed steps, camera coordinates,
actual post-update renderer matrix/water samples, backend/runtime identity and executing
JAR SHA-256 (unavailable when running classes). Failure reporting is best effort;
native crashes need not leave a screenshot. Input samples record GLFW virtual cursor
position changes and applied filter deltas, not raw OS mouse events. Logs are bounded
to 120 samples; CPU wall timings are not GPU measurements. Captures show the game
frame and may include local runtime paths, but do not contain campaign save data.
The schema-1 `glVendor`, `glRenderer` and `glVersion` keys retain their names for
compatibility; native captures put Vulkan device/API identity in those fields.

## Reading diagnostics

Boat-local forward is -Z, port is -X; positions use metres. Gameplay coordinates
remain stationary while presentation applies the recorded boat matrix. FloodPercent
is model 0–100; floodNormalized is presentation 0–1. Green marks the rectangular
walk boundary, red the crate exclusion; yellow marks player/gear and horizontal
interaction reach at deck height (gear, crate, active leaks and sharks). These
circles show distance thresholds, not aim-cone approval. Cyan marks five
CPU water height samples and transformed boat axes. CPU samples approximate the
rendered water; they are not exact per-pixel GPU surface measurements. Fishing
shows the actual tested ray, yellow when clear and red when rejected; it does not
claim to show a cast arc or collision identity. Missing diagnostics are null.

1. Boat/ocean: reset rough, enable water and spatial, step, capture, compare matrix
   and CPU heights with the image. This does not fix the wave-clipping issue.
2. Fishing/reach: reset fishing, enable fishing and spatial, resume, aim and cast
   through ordinary controls; freeze and capture the displayed action/reason.
3. Weather: reset rough, step forward in bounded increments, capture actual rain
   and storm frames. Per-triangle weather-path diagnostics are deferred.
4. Input: enable F10, resume and move/look, then capture; compare virtual cursor
   deltas with applied deltas and CPU frame times. Logging can perturb timing.

## Manual acceptance and limitations

Run the interactive command above. Verify the DEBUG label throughout, every key
in the table, movement and fishing after resume, held-button release across
pause/help, and independent overlays. Verify F9 outputs and F12 screenshots.
This physical-input checklist remains pending until a person actually performs it.
Hidden renderer tests do not prove mouse feel, comfort or normal-input playability.
GPU pixels need not match across hardware; compare tested model fields on one build.
Automation is a control aid, not a JVM debugger or physical playtest replacement.

The real spectral renderer requires a compatible Vulkan device/driver; a successful model suite does not
prove a display/GPU is available. Check Java 17+, matching native architecture and
the repository's bundled `lib/` dependencies. Missing GPU checks are incomplete
acceptance, never passes. On Windows where `python` is an inaccessible Store alias,
use an already installed Python executable; no new software is needed.
