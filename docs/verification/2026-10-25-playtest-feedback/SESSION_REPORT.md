# Fifth Tide — session report

## Scope

- Date: 25 October 2026, subsequent to the macOS baseline session.
- User request: three-minute days; repair Escape camera jumps and distant casting;
  shorten tutorial; show species/rarity and prices; feed cheapest fish first;
  animate actions; add cosmetic jump, dog petting, rod variants, weather effects,
  moving sunlight, and passing rain that reduces visibility.
- Baseline: the supplied implementation plus the completed Retina/package repair.
  The earlier session report is retained at
  `docs/verification/2026-10-25-macos-arm64/SESSION_REPORT.md`.
- Environment: macOS 26.6.2, Apple M2 Pro ARM64, Retina display, Python 3.12.4,
  user-local Temurin 17.0.21+9. No global Java configuration changed.
- Task: implementation completed; human difficulty and cross-platform verification remain open.

## Findings and decisions

| Finding | Evidence / reproduction | Decision | Status |
| --- | --- | --- | --- |
| Days were 360 seconds | DayConfig and existing model assertions | Each day is 180 active seconds; five days total 900 active seconds | Implemented/tested |
| Distant casts were possible | Input allowed 10.3 m and model had no range guard | One 5 m planar range rule shared by targeting and domain casting; distant aimed shoals show distance feedback | Implemented/tested |
| Escape could change the view | the project owner's human report; cursor capture can generate stale/warp deltas | Suppress look for 0.20 s on capture changes and reject large warp deltas | Model filter and native moved-pointer resume passed; intermittent behavior still merits human confirmation |
| All species sold for PHP 100 | Fish.Species | Common sprat 100, uncommon bream 200, rare trevally 500; existing 48/39/13 percent species weights retained | Implemented/tested |
| Family reserve already minimized sale value | SettlementPlanner | Keep allocation algorithm, sort by price then id for cheapest-first deterministic delivery | Implemented/tested |
| Old schema-2 settled earnings would otherwise be repriced | Save/load recomputed income from current species values | Optional economy metadata; absent/1 preserves old PHP-100 completed sales; 2 uses rarity prices | Legacy and current round trips passed |
| Guidance repeated on later days | HUD day-progress condition | Tutorial only on Day 1, ends on first catch or 60 seconds; F1 remains available | Implemented/tested |

The 15-minute limit covers active days. Reading, shopping, pausing, and same-day
fatal retries add wall-clock time. Fish targets remain 10/20/30/40/50. The shorter
clock plus proximity requirement changes difficulty; automated reachability is
not evidence of human balance.

## Changes

| File / component | What changed | Why |
| --- | --- | --- |
| model/DayConfig | 180-second days, passing-shower forecast | Requested pacing |
| model/Fish, SettlementPlanner | Rarity labels/prices and cheapest-first ordering | Catch value and family prioritization |
| model/GameSession | Cast range, tutorial availability, seeded showers, pet operation, economy compatibility | Keep game rules in the model |
| model/Dog | Timed happy response and repeat guard | Pet feedback without changing survival bonuses |
| input/MouseLookFilter, FifthTideGame | Menu warp suppression, jump, native interactions, species HUD, action state and weather overlay | Requested controls and feedback |
| render/SceneState, WorldRenderer, sky.frag | Three rod models, species models, cast/reel/land/work/pet motion, sun arc and daylight | Cohesive procedural graphics without external assets |
| GameSessionTests | Five new focused tests; updated duration/economy/range fixtures | Regression protection |
| FifthTideGame smoke driver | Casts from a reachable rail and asserts/captures presentation coverage | Keep integration automation consistent with new range rule |
| README, AGENTS, CODEX_PROMPT, START_HERE, handoff, backlog, OOP guide, proposal alignment, playtest checklist | Adopted decisions, commands, compatibility and follow-up | Keep continuation instructions consistent |

Animation includes casting, hooking/reeling, landed-fish movement, bailing,
patching, crate securing, gear recovery and petting, alongside existing walk,
dog and hazard motion. Jump changes only camera height: collision, shade and
wave counterweight still use deck position. Space jumps with no line out and
hooks during a cast. E pets nearby Bantay when looking at him, with a free hand.

Rain is a seeded, smoothly varying shower cycle independent of spot/event RNG;
retry reproduces it. Drops, marine haze, lower contrast and overcast lighting
reduce visibility. Ordinary showers do not silently add a new flooding rule.
Heat red tint, wind streaks, wave wash and flood tint appear behind the HUD.
The sun travels east to west with a higher, brighter noon and warmer dawn/dusk.

## Verification performed in this session

Use the existing local JDK with command-scoped environment variables:

```sh
FIFTH_TIDE_JDK="$HOME/.cache/fifth-tide/jdks/jdk-17.0.21+9/Contents/Home"
env JAVA_HOME="$FIFTH_TIDE_JDK" PATH="$FIFTH_TIDE_JDK/bin:$PATH" python3 tools/build.py --test
env JAVA_HOME="$FIFTH_TIDE_JDK" PATH="$FIFTH_TIDE_JDK/bin:$PATH" sh play.sh --smoke --screenshots ./build/playtest-update-smoke
python3 tools/package_codex.py
```

| Command or procedure | Actual result | Evidence | Limits |
| --- | --- | --- | --- |
| Canonical build/model suite | 38 passed, 0 failed; JAR rebuilt | model-tests.txt | Pure Java; includes five-day ideal-input campaign and existing shortfall/retry/purchase/save checks |
| New regressions | Range boundary/rejection, rarity/reserve ordering, legacy income, tutorial/rain/pet rules, cursor filter passed | model-tests.txt | The filter test is not an OS input test |
| Normal native app: Escape, move menu pointer, click Resume, pause again | Yaw 0 / pitch -8 unchanged across all captures | native-input-result.txt and native-*.txt | CUA native keyboard/mouse events, isolated codex-save; no precise mouse-aiming or human balance claim |
| Normal native Space jump | Positive height, unchanged deck x/z | native-jump.txt/png | Cosmetic action only |
| Rendered five-day smoke | PASS, 667 frames, full Retina viewport, all days settled and WON | rendered-campaign-result.txt/log | Scripted domain automation; explicitly supplies reachable rail positions |
| Presentation coverage | Pet, heat, wind, rain, catch, noon/sunset, rod levels 0/1/2 captured and coverage assertion passed | Named PNG/TXT captures | Representative frames visually inspected; no hardware benchmark |
| Package/fresh extraction | PASS: CRC/manifest checks and extracted five-day smoke (667 frames) | packaging-result.txt | Same local Java runtime |

Evidence paths in this table are relative to
`docs/verification/2026-10-25-playtest-feedback/`.
The normal native check uses a temporary app wrapper only to make Java's
window selectable by CUA; it runs the same JAR with ordinary input. The wrapper,
test saves, build outputs, and local JDK are excluded from the package.

No new Linux X11 harness, Windows, macOS Intel, full human campaign, target-PC
performance, or human audio-listening result is claimed. Precise captured-mouse
aiming and look-during-cast still need a human check. Historical evidence has
not been overwritten or counted as fresh passes.

## Save compatibility

- Schema before / after: 2 / 2.
- New optional `economy` field: absent or 1 means legacy completed-day sale
  income of PHP 100 per sold fish; 2 means current species prices.
- Existing schema-2 Day-1 dawn loaded through the normal native game.
  A legacy-format shop fixture with no economy field retained old earnings
  after load, save/load again, and a duplicate-settlement attempt.
- Dawn attempts reset to the new 180-second day with no live catches.
  SHOP retains purchases, wallet, fish allocation and original settled income;
  WON remains completed. Family history and quotas are unchanged.
- New settlements use rarity pricing. Old completed fish are not paid again.
  Pre-rarity executables do not understand new pricing; use the updated build.

## Deliverable

- Rebuilt `fifth-tide.jar` and `../output/Fifth_Tide_Codex_Kickoff.zip`.
- Root BUILD_MANIFEST.json regenerated by tools/package_codex.py.
- Package/extraction verification is recorded in packaging-result.txt.
- No new external dependencies, downloaded art, or save-schema bump.

## Next action

the project owner: test a first fish, Escape/Resume after moving the menu pointer, jumping,
and petting Bantay, then play all five shortened days with ordinary inputs.
Record catch totals, shortfalls, lost time, deaths and upgrades. Use those
results to decide whether fish targets or timing need further tuning.
