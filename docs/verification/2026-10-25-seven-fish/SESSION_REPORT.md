# Fifth Tide — session report

## Scope

- Date: 25 October 2026.
- User request: add four fish/minigames: two common (ten quick Space taps and a random keyboard key) and two uncommon (alternating A/D and sequential incoming rhythm bars).
- Baseline: existing Java/LibGDX workspace, with three species and preceding macOS, shark, random-bite, ocean-motion and rod-tension work. No Git repository is present. Previous session report retained in `docs/verification/2026-10-25-shark-minigames/SESSION_REPORT.md`.
- Platform: macOS 26.6.2, Apple M2 Pro ARM64, active Retina display; Temurin 17.0.21+9 ARM64; Python 3.12.4. User-local JDK stays outside the deliverable.
- Completed: seven-species model, input, HUD, procedural fish models, focused regression coverage, current documentation and evidence. Human difficulty validation remains open.

## Findings and decisions

| Finding | Evidence / reproduction | Decision | Status |
| --- | --- | --- | --- |
| Only one common species existed | Fish enum contained one species in each rarity | Add two common and two uncommon species; retain the original three | Implemented |
| A/D fishing would otherwise move the player and cancel the cast | Actual movement runs before fishing input | Claim A/D during the alternating challenge and until each key is released; W/S and Q still cancel | Implemented and native fixture checked |
| Held buttons and menu-closing keys must not count as repeated taps | Existing held-input/menu boundary inspected | Poll fresh physical press edges; require release after menu transitions | Model/helper regression and native held-Space check passed |
| Random keyboard input needs to coexist with movement, pause and work controls | Normal input mapping reviewed | Select F/G/H/J/K/L; wrong challenge letters fail, global movement/menu controls keep their purpose | Implemented |
| Four new species must not silently alter rarity economics | Existing aggregate probabilities and cheapest-first reserve inspected | Keep 48% common / 39% uncommon / 13% rare; divide common and uncommon evenly among their three species | Regression passed |
| No further reproduced startup, settlement or persistence blocker | Full current suite, rendered campaign and independent code review | Preserve schema 2 and existing domain boundaries | Verified within stated limits |

New stock-rod challenges:

| Fish | Rarity / surplus price | Challenge |
| --- | --- | --- |
| Blue sardine | Common / PHP 100 | Ten distinct Space taps within three seconds; holding does not repeat |
| Striped anchovy | Common / PHP 100 | One displayed random letter within two seconds; wrong challenge letter fails |
| Island mackerel | Uncommon / PHP 200 | Eight alternating taps, A/D/A/D/A/D/A/D, within three seconds |
| Coral snapper | Uncommon / PHP 200 | Four bars move right to left; tap Space at each target crossing; a missed, extra or offbeat tap fails |

Snapper beat times are 0.8, 1.45, 2.1 and 2.75 seconds, with a stock tolerance
of 0.18 seconds either side. Rod upgrades extend the other new deadlines and
widen the beat tolerance. Each success uses the same one-physical-fish landing
operation. Sprat tap, bream hold and trevally green-band timing remain.

Days, tutorial, quotas, family-first reserve, rarity prices, shark/weather rules,
and the current random bite wait remain unchanged. Existing ocean motion and
rod-tension rendering work was preserved during integration.

## Changes

| File / component | What changed | Why |
| --- | --- | --- |
| `model/Fish.java`, `model/Ocean.java` | Four appended species, challenge enum, deterministic random letter and tier-balanced selection | Requested variety without repricing existing fish |
| `model/GameSession.java`, `model/FishingView.java` | Challenge counters, required key, beat times/tolerance, deadlines and immutable presentation fields | Rules remain pure Java; one shared landing path |
| New `input/FishingButtons.java` | Physical press edges, menu release gate, temporary A/D ownership | Avoid autorepeat and accidental walking/casting from challenge keys |
| `FifthTideGame.java` | Input routing, four challenge panels, seven inventory rows/icons, help/tutorial, F12 state and smoke coverage | Playable, visible feedback for every challenge |
| `render/WorldRenderer.java` | Seven cached procedural fish forms/colors, forked tails, stripes/dots and snapper dorsal fins | Distinguishable catches without extra dependencies |
| `src/test/java/com/fifthtide/model/GameSessionTests.java` | Eight added test groups and updated ideal campaign helpers | Success/failure/timeout/cleanup, press edges, selection, expanded save content |
| `README.md`, `START_HERE.md`, handoff, backlog, playtest checklist, proposal alignment, OOP guide, verification index | Current roster, controls, compatibility and human checks | Accurate handoff |
| This report and `docs/verification/2026-10-25-seven-fish/` | Logs, representative renders, native state pairs and fixture source | Reproducible evidence |
| `fifth-tide.jar`, `BUILD_MANIFEST.json`, handoff ZIP | Rebuilt distribution | Deliver matching source and binary |

Java paths above are under `src/main/java/com/fifthtide/` unless stated.

## Verification performed in this session

Java commands used command-scoped JAVA_HOME/PATH for the cached Temurin JDK.
The evidence directory is `docs/verification/2026-10-25-seven-fish/`.

| Command / procedure | Actual result | Evidence | Limits |
| --- | --- | --- | --- |
| `python3 tools/build.py --test` | 53 passed, zero failed; JAR rebuilt | `model-tests.txt` | Model/input-helper automation, not human play |
| `sh play.sh --smoke --screenshots ./build/seven-fish-smoke` | PASS, 698 frames, five days through WON, all seven minigames and catches; weather, shark and presentation coverage retained | `rendered-campaign-result.txt`, `rendered-launch.txt`, PNG/TXT pairs | Scripted ideal domain actions with real rendering |
| Native CUA keyboard events into actual FifthTideGame via isolated SevenFishInputCheck | Mackerel's eight A/D taps catch one without movement; a 700 ms Space hold counts once, nine further taps catch sardine; displayed K catches anchovy | `native-input-result.txt`, six `native-*.txt` captures, fixture source | Scripted setup directly enters STRIKE; not normal aiming/casting or human timing |
| Fresh candidate extraction: `python3 tools/build.py --test`, then suite against copied delivered JAR | 53 passed for fresh source and 53 against delivered JAR | `fresh-extraction-result.txt` | Same Mac/JDK; no second graphical run from extraction |
| `python3 tools/package_codex.py` | ZIP integrity, inventory and every manifest SHA-256 verified | `BUILD_MANIFEST.json` and package output | Final documentation follows tested candidate; source/JAR/libraries/tools matched against it |

Four new challenge panels and representative fish rendering were visually
inspected. Native fixture setup retries are documented, not counted as passes:
the first A/D sequence began before the menu-release gate cleared, and a
modifier-only UI-tool wait was rejected. The reset fixture then passed with a
released-input frame before the sequence. The test app was closed afterward;
the user's separate running game and its save were left untouched.

Skipped: native snapper rhythm timing; normal dawn-to-catch acquisition for
every new species; human five-day difficulty testing; Windows execution;
Linux-specific X11 harness on this Mac; target-hardware benchmark. Historical
Linux results and preceding session counts are not claimed as reruns here.

## Save compatibility

- Schema before / after: 2 / 2; economy metadata remains unchanged.
- Original `SMALL`, `MEDIUM`, `LARGE` enum names remain intact, so this build reads existing schema-2 saves. Four species names were appended.
- Existing generated fixtures exercise dawn restoration, historical PHP-100 settlements, family shortfalls, SHOP purchases, idempotent sales and WON. Added round trips include all seven species, purchases and duplicate-sale prevention.
- Active attempts still reload at dawn without partial catches/challenges. SHOP and WON retain their settled history; no completed sale is repriced.
- Forward compatibility limit: an older binary cannot understand newly saved species names. Keep the updated JAR with saves produced by this build. The user's personal save was not migrated or overwritten by automation.

## Deliverable

- Root `fifth-tide.jar`; handoff `../output/Fifth_Tide_Codex_Kickoff.zip`.
- JAR SHA-256: `9538140734ca3962b195af5351d90e5a7efb0ec6c4301fcca77d46e96f569bca`.
- `BUILD_MANIFEST.json` records packaged-file hashes. JDK, temporary app wrapper, build outputs and developer saves remain excluded.
- Fresh extraction passed as recorded above. Final documentation changes do not alter the tested game files.
- Known limits: human readability and difficulty of all seven challenges, especially four-beat timing under hazards, remain unverified. No additional blocker was found after implementation.

## Next action

Restart into the updated build and play each new fish challenge, then complete
five days using normal controls. Record misses, response times, catch totals,
shortfalls and weather interruptions before tuning deadlines or quotas. No
missing rubric or team assignment blocks this playtest; the classroom machine
is needed for performance verification only.
