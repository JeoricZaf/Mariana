# Fifth Tide — session report

## Scope

- Date: 25 October 2026 (Asia/Manila).
- Request: establish the macOS baseline, repair reproduced blockers, verify
  controls/progression/saving, and preserve a complete continuation package.
- Baseline: supplied continuation folder; no Git repository was present.
  Before edits, 152 present manifest-listed files matched their hashes;
  `.gitignore` was the only missing manifest entry.
- Platform: macOS 26.6.2 (25G83), ARM64 Apple M2 Pro, built-in Retina display.
  Python 3.12.4; user-local Temurin JDK 17.0.21+9, ARM64.
- Result: local build, normal launch, selected native input, and rendered
  five-day campaign verified. Two reproducible project defects repaired.
  The complete handoff was packaged and its executable passed a fresh-extraction
  rendered campaign.

## Findings and decisions

| Finding | Evidence / reproduction | Decision | Status |
| --- | --- | --- | --- |
| No working Java installation | `java -version`, the build, and normal launcher reported `Unable to locate a Java Runtime`; `/usr/bin/java` was a macOS placeholder | Provision the approved user-local ARM64 JDK, verify its official SHA-256, and use command-scoped environment settings | Resolved; no global Java configuration changed |
| Retina world occupied only the lower-left quarter while HUD filled the window | Normal 1280x720 logical window had a 2560x1440 framebuffer; raw world viewport remained 1280x720 | Use LibGDX's logical-to-framebuffer viewport conversion, retaining logical camera/input coordinates | Fixed; before/after captures and a negative regression control retained |
| Packager could not collect the supplied folder | `collect_files()` reported `Missing required package file: .gitignore` | Recreate the missing ignore file; retain the packager's required-file checks | Fixed |
| No reproduced model/progression/save blocker | All 33 current model tests passed; scripted campaign reached Day 5 WON; native restart restored dawn after a one-fish attempt | Preserve existing rules, classes, and schema | No model changes required |
| Captured relative pointer automation was unreliable | One native motion changed yaw/pitch, but subsequent absolute clicks/drags did not reliably rotate the camera | Do not infer a game defect or change input to accommodate the tool; require a human mouse check | Precise mouse aiming and looking during a cast remain unverified |

## Changes

| File / component | What changed | Why |
| --- | --- | --- |
| `render/WorldRenderer.java` | Replaced raw `glViewport` with `HdpiUtils.glViewport` | Render the world across the physical framebuffer on Retina and retain normal 1x behavior |
| `FifthTideGame.java` | Smoke-only assertion reads actual GL_VIEWPORT after world rendering and before the HUD; records dimensions and fails on mismatch | Catch the observed Retina regression before the HUD can hide it; no per-frame GL query in normal play |
| `.gitignore` | Excludes build/output directories, local Gradle/Python caches, and macOS metadata | Restore the required packaging input and keep developer artifacts separate |
| `README.md` | Portable local-JDK build/play commands and explanation of macOS Java placeholders | Make this machine's working setup reproducible without embedding private paths |
| `START_HERE.md`, `docs/codex/HANDOFF.md`, `docs/codex/BACKLOG.md` | Current macOS status and explicit remaining checks | Distinguish this continuation from the historical Linux baseline |
| This report and dated verification directory | Commands, results, native state captures, and representative screenshots | Preserve actual new evidence without replacing historical logs |
| `fifth-tide.jar`, `BUILD_MANIFEST.json`, continuation ZIP | Rebuilt game and regenerated delivery metadata | Deliver the verified source and matching executable |

No economy, quota, hazard, progression, public domain API, or save-schema change.
The original proposal, notices, source archives, and historical verification
files are preserved.

## Verification performed in this session

Evidence paths below are relative to
`docs/verification/2026-10-25-macos-arm64/`.

| Command or procedure | Actual result | Evidence | Limits |
| --- | --- | --- | --- |
| Environment and original manifest audit; JAR ZIP CRC checks | Python/JDK/display identified; 152 original files matched; 36/36 dependency JARs passed CRC checks | `environment.txt` | Java initially absent; this is not target-classroom performance evidence |
| `python3 tools/build.py --test` with the local JDK | 33 passed, 0 failed, both before and after the renderer fix; final log retained | `model-tests.txt` | Existing deprecated-API compiler note remains; no compilation error |
| `sh play.sh --save-dir ./build/codex-save --screenshots ./build/codex-captures --size 1280x720` | Normal game initialized with Apple M2 Pro renderer and audio enabled | `normal-launch.txt` | Audio initialization is not a human listening check |
| Native keyboard/menu input through the normal game | 17 evidence comparisons passed: movement, pause/help, target acquisition, cast, bite/catch, cancellations, Continue/restart, fullscreen restoration | `native-input-result.txt`, `input-*.txt`, selected PNGs | Target acquired by positioning at a fixed yaw; pauses assisted bite timing. Precise mouse aiming/look-during-cast unverified; no human difficulty claim |
| F12 captures before/after the renderer fix | World now fills the Retina framebuffer with aligned HUD | `retina-before.png`, `retina-after.png` | Same logical window size; title camera animation is time-dependent |
| Isolated compiled copy with only the old raw viewport call restored | New regression check rejected it on frame 1: actual 1280x720 vs expected 2560x1440 | `viewport-negative-control.txt` | Deliberate negative control; production sources/JAR remained fixed |
| `sh play.sh --smoke --screenshots ./build/codex-smoke` | PASS; five days completed in 1,196 frames; viewport 2880x1620 matched framebuffer for logical 1440x810 | `rendered-campaign-result.txt`, `rendered-campaign-log.txt`, `smoke-05-typhoon.png`, `smoke-06-ending.png` | Domain automation with real rendering, not human balance or native weather-response evidence |
| `python3 tools/package_codex.py`, extract, verify hashes, run extracted `sh play.sh --smoke --screenshots ./build/extracted-smoke` | ZIP integrity/inventory/input hashes passed; identical JAR completed all five days in 1,196 frames with Retina viewport PASS | `packaging-result.txt`, `extracted-campaign-result.txt`, `extracted-campaign-log.txt` | Final documentation was added after this campaign run; final archive hashes rechecked, game binary unchanged |

The normal CLI-launched Java process was not selectable by the native UI tool.
A temporary `build/Fifth Tide Verification.app` wrapper launched the same JAR,
arguments, and save directory to permit tool selection. It added only a Dock
name and application identifier; it did not automate domain actions or edit
saves, and it is excluded from the deliverable. All native interaction used
the computer-use tool. The Linux X11 harness was not run on this Mac.

Smoke verification reads `smoke-result.txt` and the log, not just process exit:
the existing smoke driver exits through the application even on a reported FAIL.

### Reproduce the working commands

From the project directory, with the verified JDK already extracted:

```sh
FIFTH_TIDE_JDK="$HOME/.cache/fifth-tide/jdks/jdk-17.0.21+9/Contents/Home"
env JAVA_HOME="$FIFTH_TIDE_JDK" PATH="$FIFTH_TIDE_JDK/bin:$PATH" python3 tools/build.py --test
env JAVA_HOME="$FIFTH_TIDE_JDK" PATH="$FIFTH_TIDE_JDK/bin:$PATH" sh play.sh --save-dir ./build/codex-save --screenshots ./build/codex-captures
env JAVA_HOME="$FIFTH_TIDE_JDK" PATH="$FIFTH_TIDE_JDK/bin:$PATH" sh play.sh --smoke --screenshots ./build/codex-smoke
python3 tools/package_codex.py
```

The JDK is outside the project/package. Its archive and verified SHA-256 are
recorded in `environment.txt`; normal compilation uses only bundled game
dependencies and needs no network access.

## Save compatibility

- Schema before / after: **2 / 2**, unchanged. No migration.
- Native isolated save: closing a paused attempt with one caught fish and
  reopening/Continue restored Day 1 STORY at 360 seconds and zero fish; starting
  the day restored the original position and no duplicate catch.
- Model suite: current-dawn retry, persistent shortfall history, physical-fish
  reservation, idempotent settlement, SHOP purchase restoration, WON restoration,
  and intentional schema-1 rejection passed.
- Rendered automation saved/reloaded SHOP states across the five-day campaign.
- The user's ordinary `~/.fifth-tide` save was not used. Test save files are
  excluded from the package.

## Deliverable

- Rebuilt executable: `fifth-tide.jar` with adjacent `lib/`.
- Full continuation archive: `../output/Fifth_Tide_Codex_Kickoff.zip`.
- Current manifest: root `BUILD_MANIFEST.json`; original manifest retained
  under `docs/codex/baseline/`.
- ZIP integrity, unique inventory, and archived hashes verified. A fresh
  extraction ran the five-day rendered campaign successfully; final archive
  contents were rechecked after adding that evidence. No test saves, build
  directories, local JDK, or temporary app wrapper are included.
- Verified JAR SHA-256:
  `1a5452a7231774278381b6d700a9c622363a591a0fa9bceb418f85436857ded2`.

## Remaining limits and next action

Have the project owner run `docs/codex/PLAYTEST_CHECKLIST.md` on this Mac or the classroom
computer, starting with relative mouse aiming, looking during a cast, and an
unaided first fish/weather response. Then complete all five days with ordinary
inputs and record shortfalls, retries, and upgrade choices.

Windows execution, human audio assessment, a complete human campaign, and
target-hardware frame-rate/memory measurements remain open. Mac Intel was not
tested. No balance or rubric claim is made; the exact rubric and demonstration
hardware are needed only for the subsequent classroom verification work.
