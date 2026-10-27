# Verification record

Latest tuning: [jump, camera, rail zones and shark frequency](verification/2026-10-28-jump-camera-sharks/REPORT.md).

Latest sharks: [boat-facing shark packs](verification/2026-10-28-shark-packs/REPORT.md).

Latest tools: [all four tools can be windblown](verification/2026-10-28-all-wind-tools/REPORT.md).

Latest controls: [Space fishing and E tools](verification/2026-10-28-space-and-e-controls/REPORT.md).

Latest correction: [fully vertical capsize limit](verification/2026-10-28-vertical-capsize/REPORT.md).

Latest: [28 October hotbar, stage and weather verification](verification/2026-10-28-hotbar-stages-weather/REPORT.md).

For the harness-neutral handover's fresh build and package checks, see the
[26 October 2026 report](verification/2026-10-26-developer-handover/REPORT.md).
The original Linux results below and subsequent continuation sections retain
their historical scope; they are not fresh passes on the receiving machine.

Date: 25 October 2026.

## Environment

- Ubuntu 24.04, Linux x86-64.
- OpenJDK 17.0.20 compiler module and runtime.
- LibGDX 1.14.2 and LWJGL 3.3.3.
- An isolated 1600x900 Xvfb display using Mesa llvmpipe OpenGL 4.5
  Compatibility Profile. This is software rendering, not a measured target
  gaming GPU.
- No system packages were installed for the test. Display dependencies were
  extracted into a temporary directory.

## Completed checks

| Check | Result | Evidence |
| --- | --- | --- |
| Java source compilation | Passed | `python3 tools/build.py --test` |
| Pure-Java proposal-baseline model suite | 33 tests passed, 0 failed | `GameSessionTests`; `docs/verification/model-test-summary.txt` |
| Official dependency downloads | 38 artifacts verified against publisher checksums | `DEPENDENCIES.json` |
| Real OpenGL context creation | Passed | Mesa vendor, llvmpipe renderer, OpenGL 4.5 reported by LWJGL |
| Proposal-aligned scripted rendered campaign | Passed, all five days completed in 1,196 rendered frames | `docs/verification/rendered-campaign-result.txt` |
| Normal-game native keyboard/mouse and fishing checks | 18 checks passed | `docs/verification/native-input-result.txt` |
| Freshly extracted download: bundled launcher and libraries | Passed; `sh play.sh --smoke` completed all five days | `docs/verification/extracted-package-result.txt` |

The scripted campaign test uses public domain actions to exercise fishing,
hazards, settlement, upgrades, persistence, and transitions while the actual
renderer runs. It is not a player-performance test. The native-input test
launches the normal game without that automation and checks the real input
path separately.

Representative rendered captures include the title, daily story, fishing
interaction, shop, a typhoon, and the ending. The real native-input run also
captured a successful fish catch after aiming, casting, and hooking through
the normal controls.

The native-input checks verified:

1. The title accepts keyboard input.
2. Enter starts the story.
3. Enter begins live gameplay.
4. D changes the player's horizontal position.
5. W moves the player forward.
6. Mouse motion changes camera yaw.
7. Mouse aiming acquires an actual fishing spot under the crosshair.
8. E starts a fishing cast.
9. A bite enters the quick-time strike window.
10. Space during that window adds a caught fish.
11. Another cast can begin after the successful catch.
12. Q cancels it without granting a phantom fish or losing the earlier catch.
13. Escape activates pause.
14. Movement remains frozen while a movement key is held during pause.
15. The simulation clock also remains frozen during pause.
16. Pausing writes a checkpoint to the isolated test save directory.
17. F1 opens the controls overlay.
18. Help, steady-camera, and mute shortcuts leave the game running.

The 33 domain checks include the proposal's four weather events, real lateral
wave response, shade cooling, gear recovery, bucket/roof/hull effects, dog
assistance, fish reservation before PHP 100 sales, all five days with starter
equipment, all five days with zero income and persistent family shortages,
same-day death retry, and version-2 save/load without duplicate settlement.
The final shade regression verifies that shade prevents new exposure while
casting, but existing heat recovers only after the line is put away and the
fisher rests.

## Remaining limits

- Windows and macOS native libraries and launch scripts are included, but
  execution on those operating systems has not been tested in this environment.
- Linux ARM and Windows ARM natives are not bundled.
- A complete manual five-day playthrough by a human has not been performed.
  Fish timing, food targets, and overlapping events still benefit from
  classroom playtesting.
- No target-hardware frame-rate benchmark or long-duration memory soak has
  been performed. Software-renderer screenshots establish actual rendering,
  not a GPU performance guarantee.
- The marking rubric was not supplied. The OOP guide identifies implemented
  concepts; the team should align the presentation with the instructor's rubric.
- The proposal-based save format is version 2. Earlier internal prototype
  version-1 saves are intentionally rejected; a New Game starts a compatible
  campaign. The distributed game uses version 2 throughout.

## Reproducing checks

Compile and run domain checks:

```sh
python3 tools/build.py --test
```

Run the rendered integration check on a machine with a graphics display:

```sh
sh play.sh --smoke --screenshots ./build/smoke-captures
```

For Linux native-input verification, use a 1600x900 X display and Python 3
with the system `libX11` and `libXtst` libraries:

```sh
python3 tools/input-smoke-x11.py
```

The native harness intentionally creates its own save and does not overwrite
the user's ordinary campaign checkpoint.

## Distributed binary

The final compiled JAR was launched successfully from a fresh extraction of the ZIP.
Its SHA-256 is `356f5965eb02bd5e67381d17f259f1177184db91552aa0e03c25994bb52ad1b4`. The archived source and dependencies are listed in
`BUILD_MANIFEST.json`; `tools/package.py` checks ZIP integrity after creation.


## macOS continuation â€” shark and species challenges (25 October 2026)

The earlier sections above are historical Linux baseline evidence. The current
macOS ARM64 build has 44 passing model/input-helper checks and a rendered
five-day smoke PASS in 685 frames, including all three species challenges and
shark warning, spear use and repel. Basic native start, pause/help, keyboard
movement and preserved view angle were checked separately. Fresh extraction
passed the suite against both rebuilt source and the delivered JAR.

See `verification/2026-10-25-shark-minigames/SESSION_REPORT.md` and
`verification/2026-10-25-shark-minigames/` for commands, captures and limits.
Native captured-mouse fishing/spear targeting, human difficulty, Windows, and
classroom performance remain unverified. Historical Linux counts are not
claimed as rerun results.

## macOS continuation â€” seven fish (25 October 2026)

The seven-species build passed **53 model/input-helper checks**, with zero
failures. The rendered smoke campaign passed in **698 frames**, reached WON
after five days, and exercised and caught all seven species. Four new fish
add ten Space taps, a random displayed letter, alternating A/D, and four
incoming rhythm bars. Representative challenge screens were visually checked.

A separate native keyboard fixture used the real FifthTideGame input path:
mackerel's eight A/D presses caught one fish without moving the player;
holding Space for 700 ms counted only one sardine tap, and nine further taps
completed it; pressing the anchovy's displayed K caught one fish. Setup was
scripted to enter each challenge. This is neither normal dawn-to-catch
playtesting nor human difficulty evidence. Native snapper timing remains
unverified; its rule and rendering are covered by the suite and smoke run.

See `codex/SESSION_REPORT.md` and `verification/2026-10-25-seven-fish/` for
commands, captures, fixture source, package checks and save compatibility.
Windows execution, the Linux X11 harness on this Mac, human balancing and
target-classroom performance remain open. The older counts above are
historical results, not the current suite size.

## macOS continuation â€” easier quotas and economy (25 October 2026)

Family targets are now 5/10/15/20/25; future fish payouts and both upgrade levels
are halved. The current canonical build passed **55 checks, zero failures**.
New regressions exercise five catches feeding Day 1, exact-price affordability,
both historical economy versions in STORY/SHOP/WON, old shortages, unchanged
cash/purchases, dawn retry, and mixed historical/current targets.

The first graphical attempt failed at settlement with a class-loading error;
the intact JAR contains the class and an identical-launch rerun completed all
five days in **698 frames**, caught all seven species and reached WON. Both
logs are retained. Day-1 shop and Day-5 deck captures were visually inspected
for targets and prices. Fresh-extraction results and the full compatibility
contract are in `codex/SESSION_REPORT.md` and
`verification/2026-10-25-easier-economy/`. Human difficulty, native input for
this balance change, Windows and classroom performance were not tested.

Fresh source and delivered-JAR suites each passed 55 checks; its rendered
campaign also passed. A concurrent flooding-material edit was then preserved
in the final combined build: 55 checks and another 698-frame rendered PASS
using an immutable JAR copy. Final archive hashes and extracted-JAR results
are recorded in the dated evidence directory.
