# Fifth Tide — development handoff

**Shared developer entry point:** [HANDOVER.md](../../HANDOVER.md).
The [current-state guide](../handover/CURRENT_STATE.md) consolidates the adopted
rules and later continuations for every coding harness. This detailed document
retains its historical path; prior reports below describe their own builds.

**Latest continuation:** `SESSION_REPORT.md` records the latest macOS ARM64
implementation work and current verification limits.
The earlier baseline report is retained in `docs/verification/2026-10-25-macos-arm64/SESSION_REPORT.md`.
Historical Linux results below remain the original delivery evidence.

**Graphics continuation, 25 October 2026:** wave-driven boat heave/pitch/roll and
height-based storm swells are now implemented entirely in presentation code.
Gameplay coordinates and model rules are unchanged. See
`../verification/2026-10-25-graphics-waves/REPORT.md` for current evidence and limits.

**Fishing timing continuation, 25 October 2026:** stock-rod bite waits now vary
from immediate to ten seconds per cast; upgraded rods retain shorter waits.
The waiting progress bar is removed, and species challenges remain after the
bite. See `../verification/2026-10-25-random-bites/REPORT.md` for current checks.

**Seven-fish continuation, 25 October 2026:** two more common and two more
uncommon species add ten-tap, random-letter, alternating-A/D and four-beat
challenges, with distinct models and inventory icons. That continuation passed
53 checks; rendered smoke caught all seven species over five days.
Native fixture checks covered A/D, tap counting and the displayed letter.
See `SESSION_REPORT.md` for scope, compatibility and remaining human checks.

**Difficulty continuation, 25 October 2026:** family targets are now
5/10/15/20/25, with fish payouts and both upgrade levels halved. Existing cash,
purchases, completed targets and settlement earnings survive schema-2 loading;
economy version 3 identifies the current payout scale. The current model suite
has 55 passing checks. See `SESSION_REPORT.md` for rendered/package evidence.

## 1. Who and what this is for

The project owner supplied the concept and requirements. Follow those requirements;
unrelated personal preferences or projects are not requirements.

The game is an OOP class project described in the supplied University of San
Carlos CIS 2103 proposal. The user asked for a playable Java/LibGDX game and
later supplied the initial proposal with the instruction to build on it.
The proposed four-week schedule is planning context from that PDF, not a
confirmed remaining deadline.

**Player promise:** bring fish home while keeping a small boat and its fisher
alive through increasingly disruptive weather. The interesting decision is
when to stop fishing to deal with a problem. The family's needs give each
catch a purpose and each poor day a lasting consequence.

Fifth Tide is a working title. The current artifact is a playable desktop
prototype with source; it is already beyond an empty scaffold or concept
document. The next session should validate the receiving environment, fix
evidenced problems, and work toward a dependable classroom demonstration.

## 2. Sources and resolved decisions

The original proposal is docs/reference/Fisherman_Game_Proposal_draft1.pdf.
Its text extraction is a reading aid; diagrams and original layout remain in
the PDF. docs/PROPOSAL_ALIGNMENT.md provides page-level traceability, including
implementation choices that differ from the draft UML.

Current instructions from the project owner take precedence. Use the recorded requirements
and proposal alignment to interpret the baseline. Code is evidence of current
behavior; it should not silently overrule a requirement if a bug is found.

The earlier spoken wording about retrying after failure was clarified by the
proposal: **insufficient food continues with a persistent shortage; fatal
failure retries the current day.** This rule was implemented and documented
when the proposal was supplied. Do not restore shortage-triggered retries.

An early internal INTEGRATION.md contained superseded values and rules. It
was excluded from the original game ZIP and is excluded here. It is not a
source for future requirements.

### Core design baseline

| Area | Current decision | Where it lives |
| --- | --- | --- |
| Platform | Desktop Java 17+, LibGDX 1.14.2, LWJGL 3.3.3 | build.gradle, DEPENDENCIES.json, DesktopLauncher |
| View and space | First-person WASD/mouse look; stationary wooden bangka; large bounded deck and small cabin | FifthTideGame, WorldRenderer |
| Fishing | Up to three temporary sparkling shoals; 5 m casting range; seven species with tap, hold, timing, mash, random-key, alternating-key, or rhythm responses; one fish per success | GameSession, Ocean, FishingRod |
| Fishing interruption | Movement cancels except A/D consumed by the mackerel challenge; looking does not; Q explicitly cancels; a live cast holds its shoal | FifthTideGame, GameSession |
| Campaign | Five days with story/forecast; Day 5 typhoon finale | DayConfig, FifthTideGame |
| Clock | 180 active seconds per day, mapped from 05:00 to 17:00 | DayConfig, FifthTideGame |
| Family | 5/10/15/20/25 actual fish; physical fish reserved before sale | DayConfig, FamilyDay, SettlementPlanner |
| Economy | Common PHP 50 / uncommon PHP 100 / rare PHP 250; cheapest family fish first | Fish, Wallet, SettlementPlanner |
| Poor catch | Give available fish, record the shortage, continue; no surplus sale below target | FamilyState, GameSession.settle |
| Fatal failure | Same-day dawn retry; failed attempt's catch discarded; earlier completed days remain | GameSession.retryDay |
| Wind | Recover displaced gear before fishing | WindHazard, recoverGear |
| Wave | Move to the indicated side and counterbalance | WaveHazard, player position |
| Heat | Stop fishing and rest under the roof; heat is a specific status, not general HP | HeatwaveHazard, HeatStatus |
| Typhoon | Reduced visibility, flooding, hull pressure; bucket water out | TyphoonHazard, Boat, bailWater |
| Shark | Random from Day 2; warning then repeated hull bites; approach its rail and land two spear thrusts | SharkHazard, GameSession |
| Additional hazards | Leaks and loose catch crate retained alongside proposed weather | LeakHazard, CrateHazard |
| Companion | Bantay alerts to spots/threats and provides a small wave assist | Dog, AudioDirector, WorldRenderer |
| Upgrades | Rod, hull, bucket/repair kit, crate, roof; two levels each | UpgradeId, GameSession, Boat |
| End condition | Survive and settle Day 5; ending reflects actual family record | GameSession, FamilyState, FifthTideGame |

The fish targets and economy were initial balancing values in the proposal.
They are the preserved current baseline, not proof of a balanced human
difficulty curve. Timing and event values can be revised from playtest
evidence. Quota changes have an additional validation/save coupling described
below.

### Existing visual direction

The user described low-poly 3D with a retro, sometimes pixel-like feel, weather
that changes the palette, and the best polish feasible within the stack and
resources. The current implementation uses stylized procedural geometry,
custom ocean/sky shaders, haze, rain, lightning, a first-person rod/bucket, and
generated sound. Sunny conditions are warmer and brighter; storms become
darker and less visible.

Treat “as close to AAA as possible” as an aspiration for polish. It is not a
verified quality level or a reason to replace the stack, require paid assets,
or make the game unreadable on presentation hardware. Improve legibility,
feedback, lighting, motion, and consistency before adding expensive detail.

## 3. Repository map

Paths below are relative to the project root. Java files are under
src/main/java/com/fifthtide unless another root is shown.

| Path | Responsibility / when to edit |
| --- | --- |
| DesktopLauncher.java | Launch arguments, display setup, save/capture paths, backend configuration |
| FifthTideGame.java | Real input, movement/collision, interaction targeting, screen composition, pause/menus, scene snapshots, smoke driver |
| AudioDirector.java | Ambient/event audio and mute behavior |
| ui/GameHud.java | Drawing primitives, fonts, layout helpers, and button handling used by FifthTideGame's screens |
| model/GameSession.java | Session phases, species challenges, encounters, actions, settlement, purchases, retries, persistence |
| model/DayConfig.java | Five days, story, real duration, targets, storm/event settings |
| model/Hazard.java and concrete hazards | Common event lifecycle and distinct responses |
| model/Boat.java and components | Flood, hull durability, roof protection, pump/repair, crate |
| model/Fisherman.java, HeatStatus.java | Position/shade/gear context and specific heat status |
| model/FamilyState.java, FamilyDay.java | Permanent completed-day delivery history and family feedback |
| model/SettlementPlanner.java, Settlement.java | Reserve fish first; immutable settlement result |
| model/Fish.java, FishingRod.java, Ocean.java | Seven species and minigame data, rarity selection, bite/strike timing, rod level |
| model/UpgradeId.java, Wallet.java | Upgrade values/limits and protected money operations |
| render/WorldRenderer.java | Boat/dog/props, water/sky/weather, first-person viewmodels |
| render/SceneState.java | Presentation-only transfer values; not authoritative gameplay state |
| src/main/resources/shaders | Ocean, sky, and rain shader sources |
| src/main/resources/assets | Bundled font atlases and synthesized audio |
| src/test/java/com/fifthtide/model/GameSessionTests.java | Pure-Java deterministic model checks |
| tools/build.py | Offline compilation, resource copying, JAR, optional model suite |
| tools/input-smoke-x11.py | Normal-game native events on an isolated Linux X11 display |
| tools/package_codex.py | Full continuation package, hashes, ZIP integrity verification |
| tools/package.py | Original game-only package tool, retained unchanged |

The model has no LibGDX dependency in its code. Keep input/rendering concerns
out of it. GameSession translates domain actions into state; FifthTideGame
translates real input into those actions; WorldRenderer and GameHud display
the result. The smoke driver deliberately calls domain actions and cannot
prove that a human can aim, travel, prioritize, or meet the quotas.

## 4. State and persistence contracts

The domain phases are STORY, PLAYING, DAY_END, SHOP, FAILED, and WON.

| From | Action / condition | To |
| --- | --- | --- |
| STORY | startDay | PLAYING |
| PLAYING | Day clock expires while alive | DAY_END |
| PLAYING | Fatal event, fatal heat, sinking, capsizing, or hull destruction | FAILED |
| DAY_END | settle, Days 1–4 | SHOP |
| DAY_END | settle, Day 5 | WON |
| SHOP | beginNextDay | Next day's STORY |
| FAILED | retryDay | Same day's STORY |

A shortfall affects the settlement result and family history, not this
progression structure. Settlement.success means “target met.” Phase.WON means
the campaign completed and can coexist with one or more recorded shortfalls.
Do not gate the next day on Settlement.success.

Save schema is **2**. The default is ~/.fifth-tide/save.properties. Use a
separate --save-dir during development.

- During STORY/PLAYING/FAILED or an unsettled sunset, save records the current
  dawn as STORY. Continue restarts that morning; it does not resume a QTE.
- In SHOP, save retains the completed settlement, family entry, cash, and
  purchased upgrades. Loading must not sell those fish again.
- In WON, save retains the completed campaign and ending state.
- Retry restores dawn cash/upgrades and the prior family history, discarding
  the failed attempt's catches.
- Previously completed days are not individually replayable.
- Schema-1 saves from an earlier internal prototype are rejected intentionally.
- The implementation writes a temporary file and attempts an atomic replace,
  with a replacement fallback if atomic movement is unsupported.

Check save/load together with any changes to progression, money, upgrades,
family history, or quotas. Do not weaken validation merely to make a broken
save appear to load.

Useful behavior examples for future regression work:

- Day 1 with 8 common fish at current prices: reserve 5 and sell 3 for PHP 150.
  A repeated settlement must not credit another PHP 150. Mixed-species catches reserve
  the cheapest fish first and sell the rest at their species prices.
- Day 1 with 3 fish: deliver all 3, record a shortfall of 2, earn no sale income,
  and proceed through the shop to Day 2.
- A death on Day 2 after that shortfall restores Day 2's dawn equipment/cash
  and preserves the Day 1 shortfall of 2.
- Loading a shop after a purchase preserves the upgrade and remaining cash
  without allowing the completed catch to be sold again.
- Completing five days with poor catches still reaches an ending reflecting
  the actual family history.

## 5. OOP and implementation traps

The actual OOP examples are documented in docs/OOP_GUIDE.md. Hazard is the
abstract disaster base with seven concrete event implementations. StatusEffect
and HeatStatus form another meaningful abstract/concrete relationship. Boat
owns Hull, BoatRoof, BilgePump, and CatchCrate. Wallet, family records, upgrade
operations, and immutable views enforce rules.

The PDF calls the disaster base Disaster; this code uses Hazard. Fish species
use enum data and rods use levels. Separate DayManager, DisasterScheduler,
and Shop classes from the illustrative UML were not created; GameSession
coordinates those responsibilities. If the instructor requires those exact
classes, that is an explicit future refinement. Do not claim they exist.

### Watch these details before changing code

1. **Quota coupling.** New results use DayConfig (day * 5); FamilyDay also accepts
   historical day * 10 results. Completed settlements load against their recorded
   family target. Quota edits require configuration, validation and save tests.
2. **Naming versus meaning.** GameSession.coins is legacy Java naming for PHP.
   foodUnits sums fish food values; the current species each count as one fish.
   Neither name implies a separate nutritional-currency mechanic.
3. **Scale conversion.** Domain flood/heat/durability are 0..100.
   SceneState receives normalized presentation fields for some effects.
4. **Wave input.** Production tick receives actual player X/Z and shade.
   The older boolean overload remains for compatibility; “braced” is not a
   stand-in for moving to the correct side.
5. **Shade and fishing.** Shade prevents new sun exposure while casting,
   but accumulated heat recovers in shade only after putting the line away.
   There is still separate open-air passive cooling in the current model.
6. **World changes.** Cabin, dog, rails, shade region, interaction distances,
   and fishing positions must agree between FifthTideGame and WorldRenderer.
   A visible station is not automatically reachable.
7. **Readonly views.** Catches and settlement lists are immutable copies.
   reservedFish and soldFish are collections; use their sizes for counts.
8. **Between-day repair.** The existing implementation resets hull/water for
   the next dawn. The proposal did not define an overnight repair economy.
   Preserve this protection against a campaign becoming impossible.
9. **Build outputs.** tools/build.py rebuilds the root JAR. A new build's ZIP
   metadata can change its hash even with identical source. Keep baseline
   provenance as history; do not call a different hash proof of a code change.
10. **Packaging.** Use package_codex.py for complete handoffs. Its manifest
    describes current packaged files; the original manifest is retained under
    docs/codex/baseline for comparison.

## 6. Build, launch, and verification

Rebuilding requires a Java 17+ **JDK** and Python 3.9+. The binary only needs a
Java 17+ runtime. The normal build uses bundled libraries and no network:

    python3 tools/build.py --test

The script uses javac when available and otherwise tries the compiler module
through java. A runtime without the compiler is insufficient for rebuilding.
There is an optional Gradle project, but no wrapper and no Maven requirement.
If using installed Gradle, its Java compatibility must match the local setup.
Use gradle verifyGame (or check) for the custom model runner; gradle test alone
does not execute that runner. Gradle writes its JAR under build/libs, while the
packagers consume the root fifth-tide.jar. Use the Python build before packaging.

Fonts/audio are already generated and bundled. Asset regeneration is optional;
tools/generate_presentation_assets.py needs NumPy, Pillow, and its configured
Linux DejaVu font paths. It is not a normal build prerequisite. Downloading
dependencies is likewise unnecessary while the included lib directory is intact.

For a normal desktop session:

    sh play.sh --save-dir ./build/codex-save --screenshots ./build/codex-captures

On Windows PowerShell, use .\play.bat with the same arguments and python if
that is the installed command. The macOS launcher adds -XstartOnFirstThread.
Keep fifth-tide.jar beside lib. Bundled natives cover Linux x86-64, Windows
x86-64, and macOS Intel/ARM64; use a JVM matching the native architecture.

For rendered integration:

    sh play.sh --smoke --screenshots ./build/codex-smoke

A display/OpenGL context is necessary. In a headless environment, run the
model checks and report rendering as unavailable. Do not install large
platform tooling merely to simulate an unverified target unless needed and
authorized by the receiving environment.

The native X11 harness requires libX11, libXtst, and an isolated 1600x900 X
display. It injects real input and should not run on someone's active desktop.
It is optional developer verification; it is not a cross-platform test runner.
Do not assume a display number, temporary tool installation, process, or
permission from the earlier session exists in this workspace.

### Historical evidence, not a new-session claim

| Evidence in delivered build | Result |
| --- | --- |
| Pure-Java model suite | 33 passed, 0 failed |
| Normal-game native input | 18 checks passed |
| Rendered five-day campaign | Completed in 1,196 frames |
| Fresh original ZIP / bundled launcher | Rendered smoke campaign passed |
| Environment | Ubuntu 24.04 x86-64, Java 17.0.20, Mesa llvmpipe under Xvfb |

These results are preserved in docs/VERIFICATION.md and docs/verification.
The handoff packaging checks are recorded separately in BASELINE.md.
These historical Linux checks do not cover other platforms. Later macOS work
is recorded separately in SESSION_REPORT.md; Windows execution, complete human
play, target-device performance, and the instructor's exact rubric remain open.

## 7. Recommended next session

Follow BACKLOG.md in order. Establish the local baseline and fix any
reproducible blocker first. A clean baseline is a valid result; do not
manufacture a feature to justify a session. Then use normal play and measured
evidence to select a bounded clarity, balance, performance, or presentation
improvement.

Record new work in a dated docs/verification report using the included template.
If updating SESSION_REPORT.md, preserve its preceding report in dated evidence. Keep the
original proposal and historical evidence unchanged. The recipient should
leave with a working artifact, understandable code, an honest test report,
and a specific next action.


## Adopted playtest feedback (25 October 2026)

the project owner explicitly shortened days to three active minutes and requested rarity
pricing, cheapest-first family fish, a short tutorial, jumping, petting Bantay,
rod variants, action motion, moving sunlight, and random rain/visibility effects.
These supersede the earlier timing and uniform-price tuning. Space jumps with
no cast and operates the fishing minigame with a line out. E pets a nearby dog
when looking at him.
Tutorial prompts stop at the first catch or 60 seconds of Day 1. The cursor
look filter suppresses menu recapture warps. Schema remains 2, with optional
`economy` metadata: absent/1 means historical PHP-100 completed sales; 2 means
original PHP-100/200/500 rarity pricing; 3 means current PHP-50/100/250 pricing.
Historical settled income, wallet balances and purchases are preserved across
save/load. New upgrades cost half their original amounts. Completed family
targets remain historical; unfinished days adopt 5/10/15/20/25.

the project owner's next request adds a distinct simple challenge for each existing species:
tap on the sprat bite, hold about 0.65 seconds for bream, or tap in the green
zone for trevally. For bream, release a fishing button held from casting before
starting the hold. Four further species broaden the same encounter pool:

| Species | Rarity / price | Response with a stock rod |
| --- | --- | --- |
| Blue sardine | Common / PHP 50 | Ten fresh Space presses within three seconds |
| Striped anchovy | Common / PHP 50 | One displayed random F/G/H/J/K/L key within two seconds |
| Island mackerel | Uncommon / PHP 100 | Eight alternating A/D presses, starting A, within three seconds |
| Coral snapper | Uncommon / PHP 100 | Four Space beats as incoming bars cross the target; any early, extra, or missed beat fails |

Aggregate rarity chances remain 48% common / 39% uncommon / 13% rare, divided
equally among each tier's species. Rod levels extend the new mash, letter, and
alternating windows, and widen rhythm tolerance. Q and movement still cancel;
A/D are consumed by the mackerel challenge and remain blocked from walking
until released. W/S can cancel that challenge. Looking leaves the line out.
`FishingButtons` tracks fresh key edges so holding or keyboard repeats cannot
complete a tap sequence, and a menu-resume click cannot answer a challenge.

The original persisted species names `SMALL`, `MEDIUM`, and `LARGE` remain.
`SARDINE`, `ANCHOVY`, `MACKEREL`, and `SNAPPER` append to the enum and use the
existing schema-2 species-name serialization. Existing saves load unchanged;
new completed saves may contain those added names and need this build or later.
No live minigame is persisted: an active-attempt Continue still restores dawn.

The new shark event shares the encounter cap and can occur from Day 2. After
a five-second warning it bites every four seconds, causing 8 raw hull damage
per bite before hull-upgrade protection. Two spear hits repel it; accepted
hits are at least 0.65 seconds apart. Put the line away, approach the affected
rail within 2.5 m, look at the shark, and tap E or left click. The spear equips
automatically. Shark and fishing challenge state are part of the attempt and
are discarded on dawn restoration; save schema, completed settlements,
quotas, and the 180-second day clock remain unchanged.


### Rod graphics continuation — 25 October 2026

Fish challenges now load/bend the held rod, tighten its line and spring back on
landing. All three rod appearances are supported; the line follows the flexed
tip. SceneState carries read-only pull/effort values. No tension gameplay rule
was added. See `../verification/2026-10-25-rod-tension/REPORT.md` for integrated
build/HUD checks and remaining human checks.


### Wind graphics continuation — 25 October 2026

Held-rod visibility now follows gear availability; loose gear also suppresses
rod rendering defensively. The tool layer retains recovery hands and other
tools. Wind has stronger screen gusts; cloud drift is independent of weather.
See `../verification/2026-10-25-wind-graphics/REPORT.md` for current checks.


### Disaster graphics continuation — 25 October 2026

Heat now has smooth red side gradients. Floodwater covers the full deck footprint
and rises to rail height. Wave hazard tilt banks the whole boat, and rough water
amplifies slow rocking. V keeps the horizon steady but still shows hazard banking.
Leak/crate/shark cues complement existing wind/rain effects. No model rules were
changed. See `../verification/2026-10-25-disaster-graphics/REPORT.md` for checks.


### Heat effect recheck — 25 October 2026

A report of missing heat effects was traced to a game process launched before
the graphics build. Natural heat buildup/cooling and the disaster HUD checks
passed on the current JAR. The old Day 3 failure screen was closed normally;
the latest build reopened with Continue Day 3 and preserved completed history.
After rebuilding, reload the game before judging effects. Coordinate a restart
around an active attempt, since its save restores dawn. Evidence:
`../verification/2026-10-25-heat-recheck/REPORT.md`.
