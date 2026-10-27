# Development runbook

All commands run from the project root. Paths in this guide are project-relative
so the handover can move between machines. No API key, cloud account, paid asset
service, Codex plugin, MCP connection or earlier chat is a build prerequisite.

## Setup and normal workflow

1. Install or select a Java **17+ JDK**, matching your CPU architecture, and
   Python **3.9+**. Verify both `java -version` and `javac -version`. On macOS a
   `/usr/bin/java` stub can exist without an installed runtime. The previous
   developer's cached JDK is not part of the package; see the optional local
   setup example in [README](../../README.md).
2. Keep `lib/` intact. Dependencies are pinned in
   [DEPENDENCIES.json](../../DEPENDENCIES.json) and bundled for offline builds.
   `tools/fetch-dependencies.py` is a restoration tool, not a required build step.
3. Run `python3 tools/build.py --test` (`python` on Windows if appropriate).
   It compiles with `--release 17`, copies resources, rebuilds root
   `fifth-tide.jar`, compiles test sources, and runs the custom Java test runner
   with assertions. The handover baseline has 55 checks.
4. With a graphical display, launch an isolated normal game:

   ```sh
   sh play.sh --save-dir ./build/dev-save --screenshots ./build/dev-captures
   ```

   Windows: `./play.bat --save-dir ./build/dev-save --screenshots ./build/dev-captures`.
   Never use a personal campaign for developer fixtures. F12 writes a PNG and
   diagnostic text. F1 shows help; V changes camera comfort; M toggles sound.
5. Reproduce a specific issue, inspect its input/model/render path, and make
   a bounded fix. Add regression coverage when a rule or reproducible bug changes.
6. Run relevant checks. Write a dated report under `docs/verification/`, using
   the [report template](../codex/SESSION_REPORT_TEMPLATE.md). Update current
   documentation and backlog only to reflect actual findings.

The IDE/installed-Gradle route is optional. There is no wrapper. `gradle verifyGame`
or `gradle check` runs the custom model suite; `gradle test` alone does not.
Gradle emits its JAR under `build/libs`; packaging consumes the **root JAR**,
so run the Python build before shipping code changes.

## Architecture and edit map

Java paths below are under `src/main/java/com/fifthtide/`.

```mermaid
flowchart LR
    L[DesktopLauncher] --> A[FifthTideGame]
    I[Input helpers] --> A
    A -->|domain actions and positioned tick| M[GameSession and model objects]
    M -->|immutable views| A
    A --> S[SceneState]
    S --> R[WorldRenderer]
    A --> U[GameHud]
    A --> D[AudioDirector]
    M --> P[Schema-2 checkpoint]
```

| Change | Inspect first | Coupled concerns |
| --- | --- | --- |
| Launch options/native window | `DesktopLauncher.java`, root launchers | macOS first-thread flag, JVM/native architecture, save and capture paths |
| Movement/aim/menu/pause | `FifthTideGame.java`, `input/MouseLookFilter.java`, `input/HeldInputGate.java` | deck/cabin bounds, shade region, cursor recapture, held keys |
| Fishing inputs | `input/FishingButtons.java`, `FifthTideGame.java` | fresh press edges, menu-closing clicks, A/D consumption until release |
| Fishing rules/encounters | `model/GameSession.java`, `Ocean.java`, `FishingRod.java`, `Fish.java`, `FishingView.java` | spot locking/cleanup, bite/challenge time, one catch, species saves |
| Day length/targets/story | `model/DayConfig.java` | `FamilyDay`, `FamilyState`, save restoration and balance tests |
| Reserve/sales/upgrades | `model/SettlementPlanner.java`, `Settlement.java`, `Wallet.java`, `UpgradeId.java` | idempotent settlement, history, old economies, SHOP loading |
| Weather/hazards | `model/Hazard.java`, concrete hazard classes, `HazardContext.java` | distinct responses, encounter limits, fatal/dawn behavior |
| Heat/hull/flood | `model/Fisherman.java`, `HeatStatus.java`, `Boat.java` and components | bounded domain values, shade/free-hand rules, UI normalization |
| Rendering/lighting/boat/rod | `render/WorldRenderer.java`, `SceneState.java`, `OceanSwell.java` | cosmetic camera copy, attachment, pause time, comfort mode, CPU/GPU swell agreement |
| HUD and scene mapping | `FifthTideGame.updateScene`, `ui/GameHud.java` | warning visibility, normalized fields, readable prompts; no UI-owned money/history rules |
| Shaders | `src/main/resources/shaders/` | ocean vertex height/normal formulas paired with OceanSwell |
| Audio/fonts | `AudioDirector.java`, `src/main/resources/assets/` | assets already bundled; asset generation is optional |
| Saves/phases | `model/GameSession.save/load`, `settle`, `retryDay`, `beginNextDay` | dawn, SHOP, WON, old targets/economies and species names |
| Automated model/input checks | `src/test/java/com/fifthtide/model/GameSessionTests.java` | custom runner, not JUnit |

`GameSession` coordinates the domain but should not import LibGDX. Input and
rendering must not edit fish collections, money, family records or upgrade
levels behind their domain operations. Existing inheritance is meaningful in
`Hazard` and `StatusEffect`; boat components demonstrate composition. Read the
[OOP guide](../OOP_GUIDE.md) before changing structure for an academic requirement.

Production tick is `tick(dt, playerX, playerZ, inShade)`; the old boolean
overload does not exercise real lateral wave movement. Domain water, heat and
durability use 0..100; some SceneState values use 0..1. Inspect conversion
before tuning graphics. `coins()` means PHP; `foodUnits()` currently counts
one per fish. These legacy names are not additional currencies.

## Verification: choose the right evidence

| Check | What it proves | Limits |
| --- | --- | --- |
| `python3 tools/build.py --test` | Compile/resources/JAR plus deterministic model/input-helper checks | No graphics, native input, performance or human difficulty |
| `sh play.sh --smoke --screenshots ./build/dev-smoke` | Real renderer with scripted domain actions through five days | Requires display; audio disabled; does not prove native controls or balance |
| Normal game with isolated save | Actual input, aiming, UI, audio and save flow you exercised | Record exactly what was tried; starting a window is not a full campaign |
| Dated Java graphics harnesses in `docs/verification/` | Focused visual behavior and mapping described by their reports | Some use reflection/fixtures; not part of normal launch or the model suite |
| `tools/input-smoke-x11.py` | Native events on Linux X11 | Sends real keyboard/mouse events; only use an isolated 1600x900 test display |
| [Human checklist](../codex/PLAYTEST_CHECKLIST.md) | Readability, difficulty, comfort, demonstration readiness | Remains open until a person records results |

`--smoke` always stores its save under the screenshot directory, even when
`--save-dir` is also passed. Keep each run's output separate. Use the shipped
launchers so macOS gets `-XstartOnFirstThread`. On Windows direct Java harness
commands use `;` for classpaths instead of the Unix `:`.

## Troubleshooting and coordination

- **No Java runtime / compiler:** select a real matching JDK through JAVA_HOME
  and PATH, verify versions, then retry. Do not assume the prior machine's cache.
- **Native load or first-thread error:** keep lib beside the JAR, use the
  launcher, and check JVM/OS architecture. A JAR alone is not the full game.
- **No display/OpenGL:** run the model suite and record graphical checks as
  unavailable; do not report renderer readiness from model tests.
- **Old graphics after a build:** an existing JVM has already loaded classes.
  Close/relaunch when the player is ready. Active attempts Continue at dawn;
  preserve their save rather than forcing a restart during play.
- **Unexpected class-loading error:** preserve the log and JAR hash. Do not
  overwrite the root JAR while another developer/test is loading it. Prior
  settlement error passed reruns but its original cause was not confirmed.
- **Concurrent coding agents:** agree on file ownership before editing. Build
  and package sequentially after source stabilizes. Shared GameSession,
  FifthTideGame, WorldRenderer and manifest outputs are common collision points.
  Never discard another developer's work to make a check pass.
- **Save rejected:** retain the isolated fixture and inspect schema/economy,
  species, day and family consistency. Do not weaken validation or reset a
  personal save as a shortcut. Current compatibility rules are in
  [CURRENT_STATE.md](CURRENT_STATE.md).

Asset regeneration is optional and currently uses NumPy, Pillow and configured
Linux font paths. Normal builds use committed assets, with shaders in the
separate `resources/shaders` directory. No art-generation service is required.

## Deliver a continuation

1. Stabilize source; run the relevant checks. For game changes, rebuild the
   root JAR with `python3 tools/build.py --test` before packaging.
2. Update current docs; retain the original PDF, notices, upstream source
   archives and historical verification files. Add new dated evidence instead
   of relabeling an older result as current.
3. Run:

   ```sh
   python3 tools/package_codex.py --output ./build/Fifth_Tide_Developer_Handover.zip
   ```

   Without `--output`, the legacy default is
   `../output/Fifth_Tide_Codex_Kickoff.zip`. `tools/package.py` is the original
   game-only exporter and omits newer root handover files.
4. Check ZIP integrity, inventory and manifest hashes (the packager does this),
   extract to a fresh location, run the extracted build/tests, and launch the
   extracted game when a graphics check is relevant and a display is available.
   After source testing, the extracted build has replaced its root JAR; check
   the original archive's immutable JAR separately when validating that binary.
5. Report the source/build identity, commands, actual results, unperformed
   checks and next action. The manifest has file hashes; its own hash is not
   included in its file table. A rebuilt JAR hash may change from ZIP timestamps
   without a code change.

The packager includes an explicit top-level allowlist plus the source, tools,
docs, lib, previews and license/source directories. Add any new required root
entry point to `TOP_FILES`. Keep outputs/test saves under `build/`, never under
included docs/lib/src directories. Review evidence for private machine paths
and save contents before sharing. Historical evidence remains historical.
