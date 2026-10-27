# FIFTH TIDE

Next developer: start with [HANDOVER.md](HANDOVER.md) for setup, current rules,
architecture, evidence, next tasks and a shared Codex/Claude/other-agent prompt.

**Bring enough home. Keep the boat afloat. Make it through five days.**

Fifth Tide is a small first-person 3D fishing and crisis-management game written
in Java 17 with LibGDX. It implements the project owner's class-project concept and the
supplied ten-page proposal: a stationary Filipino bangka, temporary fishing
spots, seven simple species minigames, weather emergencies, a dog companion, and a
typhoon on the fifth day. Physical fish are sent to the family before any
surplus is sold for equipment upgrades. Poor catches remain part of the
family's story rather than forcing an automatic replay.

This is an editable playable prototype, with original procedural scenery and
sound effects. The complete Java source and a guide to its OOP concepts are
included. It is intended as a foundation the team can understand, tune, extend,
and present. `docs/PROPOSAL_ALIGNMENT.md` maps requirements to the implementation
and identifies deliberate simplifications. The original supplied PDF is
preserved unchanged under `docs/reference`.

## Play

1. Extract the complete ZIP. Keep `fifth-tide.jar` beside the `lib` directory.
2. Install a **Java 17 or later runtime** if Java is not already available.
   `java -version` should report 17 or later. A JDK is needed only for rebuilding.
3. Start the launcher for your computer:

| Computer | Launcher |
| --- | --- |
| Windows, 64-bit | Double-click `play.bat` |
| macOS, Intel or Apple silicon | Open `play.command`, or run `sh play.sh` in Terminal |
| Linux, x86-64 | Run `sh play.sh` |

The macOS launcher supplies the first-thread JVM option required by this
desktop backend. Use a Java runtime matching the computer's architecture.
Library natives for Linux x86-64, Windows x86-64, and both macOS architectures
are bundled. Java itself is not bundled. The game does not need an internet
connection after extraction and Java installation.

If the operating system asks how to open a `.command` file, run the terminal
command instead. On Windows, open `play.bat` rather than double-clicking the
JAR, so launch errors remain visible.

### Using a local JDK on macOS

The October 2026 macOS baseline uses an ARM64 Temurin 17.0.21+9 JDK extracted
under the user's cache. It is not bundled with the game or registered as the
system Java installation. For that setup, run these commands from the project
directory (adjust the JDK directory if you extracted a different version):

```sh
FIFTH_TIDE_JDK="$HOME/.cache/fifth-tide/jdks/jdk-17.0.21+9/Contents/Home"
env JAVA_HOME="$FIFTH_TIDE_JDK" PATH="$FIFTH_TIDE_JDK/bin:$PATH" python3 tools/build.py --test
env JAVA_HOME="$FIFTH_TIDE_JDK" PATH="$FIFTH_TIDE_JDK/bin:$PATH" sh play.sh --save-dir ./build/codex-save --screenshots ./build/codex-captures
```

These environment settings apply only to each command. A double-clicked
launcher still needs a normally installed Java runtime. On a Mac without
Java, `/usr/bin/java` can exist but report "Unable to locate a Java Runtime";
check `java -version`, not merely whether the command exists. Download a JDK
for the correct architecture from [Adoptium](https://adoptium.net/temurin/releases/)
and verify the archive's published SHA-256 before extracting it.

## Controls

| Input | Action |
| --- | --- |
| W A S D | Move around the deck |
| Mouse | Look around and aim at sparkling fishing spots |
| Shift | Move faster |
| 1 / 2 / 3 / 4 or mouse wheel | Equip fishing rod / bucket / hammer / spear. A windblown tool leaves a blank slot and reappears on recovery. |
| Left click or E with the rod | Cast at the shoal under the crosshair within 5 m |
| Displayed letter | Answer the anchovy's random key prompt |
| A then D, repeatedly | Alternate eight taps during the mackerel challenge |
| Space | Play fishing tap/hold/mash/timing/rhythm prompts; jump when not fishing; hold Ctrl in mid-air to fall faster. Q reels in so you can jump to recover a tilting boat. |
| Left click or E with the spear | Thrust at a nearby shark while looking at it |
| Hold left click or E with the bucket | Bail at a rail |
| Hold left click or E with the hammer | Patch a nearby leak or secure the loose catch crate |
| E near Bantay, looking at him | Pet the dog (requires a free hand) |
| Hold E near displaced gear | Retrieve the fishing gear |
| Q or selecting another tool | Cancel the current cast |
| Move to the gold rail-side jump rectangle, then jump repeatedly | Push the raised side down until the boat levels out |
| Stand under the fabric canopy | Cool down during a heatwave |
| Esc | Pause / resume; from story or settlement screens, return to the title |
| F1 | Controls and comfort options |
| V | Toggle steady camera |
| M | Toggle sound |
| F11 | Toggle fullscreen |
| F12 | Save a screenshot and diagnostic state text |
| Enter | Activate the main story / progression action |

Moving during a cast cancels it. During the mackerel challenge, A/D answer the
minigame instead of moving; W/S or Q still cancel. Release A/D after the
challenge before using them to walk. Looking around does not cancel. Aim at a visible
shoal until the interaction prompt appears; sparkling spots exist only for a
limited time. Once a cast has begun, its spot is held until the attempt ends.

Every cast draws a new random bite delay from immediate to 10 seconds with a
stock rod. There is no waiting progress bar: watch the line and listen for the
bite cue. Rod upgrades shorten the maximum wait (8.6 seconds at level 1,
7.2 seconds at level 2). The species challenge begins only when a fish bites.

Each species has one simple response after the bite:

| Fish | Rarity / sale price | Minigame |
| --- | --- | --- |
| Silver sprat | Common / PHP 50 | Tap Space before the bite timer runs out. |
| Blue sardine | Common / PHP 50 | Press Space ten times within three seconds. Holding does not repeat taps. |
| Striped anchovy | Common / PHP 50 | Press the displayed random letter (F, G, H, J, K, or L) within two seconds. A wrong letter fails. |
| Reef bream | Uncommon / PHP 100 | Hold Space until the reel meter fills (about 0.65 seconds). Release first if Space was held when the bite arrived. |
| Island mackerel | Uncommon / PHP 100 | Press A, D, A, D, A, D, A, D within three seconds. The prompt shows the next key; repeating the previous A/D key fails. |
| Coral snapper | Uncommon / PHP 100 | Four bars arrive from right to left. Press Space as each crosses the target, in order. An early, extra, or missed beat fails. |
| Golden trevally | Rare / PHP 250 | Press Space when the moving marker enters the green zone. |

The prompt names the species and explains its response. Each success still
lands exactly one fish; a missed challenge gives no catch. New species appear
through the same shoals as existing fish. The overall rarity chances remain
48% common, 39% uncommon, and 13% rare, shared equally within each rarity.
Rod upgrades give more time for sardine, anchovy, and mackerel responses and a
wider beat tolerance for snapper. Pause and help freeze every challenge.

## The five-day campaign

The title menu's **Choose stage** button starts any individual day with stock
gear for playtesting. The selected day ends after its settlement; it does not
advance the campaign, invent earlier family deliveries, or overwrite your save.
Return to the harbor to resume your voyage or choose another stage.

Each campaign day starts with a brief story, forecast, and feedback about the family.
A normal day lasts **180 seconds of active play**, mapping 05:00 AM to 05:00 PM
on the game clock. Menus, the pause screen, and the help screen stop the active
attempt. Days target **5, 10, 15, 20, and 25 fish** respectively. Each successful
minigame produces one fish. The seven fish species have different
responses and rarities, but each counts as one fish for the family.
The five days total 15 active minutes; reading, shopping, pauses, and retries add
to wall-clock session time. Tutorial prompts appear only before the first catch
or first 60 seconds of Day 1, whichever comes first. F1 help remains available.

At sunset, choose **Send the fish home**. The game selects physical fish to
cover that day's food requirement, choosing the cheapest first. It sells the
unreserved fish at **PHP 50 common / PHP 100 uncommon / PHP 250 rare**. Reserved fish never produce money. The shop offers fishing-rod, hull,
bucket/repair, crate, and fabric-roof upgrades, with two levels each. Unspent
cash carries forward. Upgrade prices are halved alongside payouts:

| Upgrade | Level 1 | Level 2 |
| --- | --- | --- |
| Rod | PHP 600 | PHP 1,100 |
| Hull | PHP 700 | PHP 1,250 |
| Bucket / repair kit | PHP 450 | PHP 800 |
| Crate | PHP 400 | PHP 700 |
| Roof | PHP 500 | PHP 900 |

Existing saves retain earned cash, purchased gear and completed family results.
Unfinished days adopt the lower targets. Completed sales retain their original
income; future sales use the new prices.

If the catch is below target, the family receives the available fish. The
shortfall is recorded and the campaign continues; later dialogue and the
ending reflect those difficult evenings. There is no surplus sale on a
below-target day, although previously saved money remains available.

If the boat sinks, capsizes, loses all hull durability, or the fisher suffers
fatal heat exposure, retry the **current day**. The failed day's catches
disappear, and the money and equipment from dawn are restored. Completed days,
including their family shortfalls, cannot be replayed unless you start a New
Game. Surviving and settling Day 5 completes the campaign; the outcome reflects
the family's five-day record.

### Dealing with trouble

- **Strong wind:** equipment can be blown to another reachable part of the
  deck. Any of the four tools can be lost. Its slot goes blank and the tool becomes unusable; follow its marker and hold E to recover it.
- **Large wave:** reach the long gold rectangle along the raised-side rail, then repeatedly
  press Space after each landing to drive that side down. At least ten accepted
  jumps are needed; keep jumping until the boat levels out. Standing alone only
  buys time. Timber creaks grow louder as tilt increases. The longer recovery
  window now ends in capsize only when the roll reaches 90 degrees (fully vertical).
- **Heatwave:** stop fishing and stand under the fabric roof until the heat
  status falls. This is a specific exposure status; there is no general
  fisherman-health meter.
- **Typhoon:** Day 5 fog reduces visibility and dims distant shoal sparkles;
  rain admits water. Equip the bucket (2), reach a rail,
  and hold left click or E to bail. Watch both water and hull durability.
- **Leak:** equip the hammer (3), reach the breach and hold left click or E to patch
  it. Patching stops additional water; use the bucket to remove existing water.
- **Loose crate:** equip the hammer (3), return to the catch crate and hold
  left click to secure it before fish are lost.
- **Shark:** from Day 2, a shark may approach either side of the boat. Its
  enlarged body and fin rise to railing height. Equip the spear (4), reach the
  affected rail, and aim at the shark within 2.5 m. Left click or press E twice, allowing
  the spear to recover between thrusts. After a five-second warning, an
  unresolved shark bites every four seconds and damages the hull; two hits
  drive it away.

Bantay, the dog, gives timed alerts to fish and danger and provides a small
balance assist. The fisher must still make the decisions and respond. Weather
becomes more disruptive over the five days, reducing visibility and increasing
the number of competing problems. The family target, water, and hull condition
remain visible. Between completed days, the boat is repaired for the next
morning so past damage does not make the remaining campaign impossible.

## Saving and continuing

The default save is `~/.fifth-tide/save.properties`, under the current user's
home directory. Saving during active play preserves the current **dawn
checkpoint**. Continuing restarts that morning, including the money and
equipment held at dawn. It does not resume a half-completed cast. Completed
days and shop purchases are saved without allowing a second sale of the same
catch.

New Game replaces the current campaign after the in-game confirmation. To
keep a separate test save, launch with `--save-dir`:

```sh
sh play.sh --save-dir ./my-test-save
```

## Build and inspect the source

The source layout is conventional:

- `src/main/java/com/fifthtide/model`: pure Java gameplay and persistence.
- `src/main/java/com/fifthtide/render`: procedural 3D scene and effects.
- `src/main/java/com/fifthtide/ui`: the user interface.
- `src/main/java/com/fifthtide/FifthTideGame.java`: input and game coordination.
- `src/main/java/com/fifthtide/DesktopLauncher.java`: desktop entry point.
- `src/main/resources/assets`: bundled fonts and generated audio.
- `src/main/resources/shaders`: ocean, sky, and rain shaders.
- `src/test/java`: deterministic domain tests.
- `docs/OOP_GUIDE.md`: class responsibilities, diagrams, and demonstration notes.

With Java 17+ JDK and Python 3 installed, build using the included dependencies:

```sh
python3 tools/build.py
python3 tools/build.py --test
```

On Windows, use `python` if that is the name of your Python command. The script
uses `javac` when available and the Java compiler module otherwise. It needs no
Gradle installation and no network download when `lib` is present.

A Gradle project is also provided for import into an IDE. With a compatible
Gradle installation, `gradle run` launches the game and `gradle verifyGame`
runs the model checks. There is no Gradle wrapper in this package.

`tools/fetch-dependencies.py` can restore the pinned jars from Maven Central if
you deliberately remove the `lib` folder. It verifies the publisher's checksum
before accepting each download.

## Useful launch options

```sh
sh play.sh --mute
sh play.sh --size 1280x720
sh play.sh --screenshots ./captures
sh play.sh --save-dir ./separate-save
```

F12 captures are written to `build/screenshots` by default. The accompanying
text contains scene state useful for debugging movement and interactions.

For rendering and integration verification, `--smoke` runs a scripted campaign,
captures representative screens, uses an isolated save beneath the screenshot
directory, and exits after writing its result. It deliberately drives domain
actions for coverage and is not a substitute for manual playtesting or an
example of ordinary player input:

```sh
sh play.sh --smoke --screenshots ./build/smoke-captures
```

`tools/input-smoke-x11.py` is a separate native keyboard/mouse test harness for
a 1600x900 Linux X display with the XTest extension. It starts a normal game,
with scripted smoke mode disabled, and sends real native events to verify
title/story input, movement, mouse look, aiming, fishing, and pause. It writes results beneath
`build/input-smoke` and uses its own save. It is a developer verification aid,
not a prerequisite for playing the game.

## Scope and compatibility

The game is a desktop Java application, not an HTML game. Its scene uses
stylized geometry, custom ocean/sky effects, weather, and sound to create a
cohesive small environment. It does not include a navigable ocean, realistic
boat buoyancy, multiplayer, or a production-scale asset pipeline.

The code can be tuned without adding new levels: day settings live in
`DayConfig`, fish values in `Fish`, and upgrade values in `UpgradeId`. Balance
and first-time-player difficulty should be assessed with your classmates on
the machines used for the presentation.

See `docs/VERIFICATION.md` for the checks actually performed and any remaining
platform limits. See `THIRD_PARTY_NOTICES.md` for bundled library notices and
source archives. All game art in this build is generated procedurally; font
licensing is retained in `assets/FONT_LICENSE.txt`.

## Playtest feedback update â€” 25 October 2026

The catch display now shows species icons, rarity, counts, and surplus prices.
Fishing has cast/reel and landed-fish motion; patching, securing the crate,
recovering gear, bailing, and petting have procedural hand/tool motion. Rod
levels have three distinct models. The sun travels across the sky as daylight
and warm dawn/dusk lighting change. Seeded passing rain adds drops and haze;
heat, wind, waves, and flooding have readable screen effects behind the HUD.
Ordinary rain affects visibility; typhoon flooding still requires bailing.

Schema-2 dawn checkpoints, purchases, and family history remain supported.
Old completed settlements retain their original uniform or rarity-based
earnings. Future settlements use PHP 50/100/250 rarity prices; existing cash
and gear remain intact, while future upgrade prices are halved. See docs/codex/SESSION_REPORT.md for verification and limits.


### Wave and boat presentation â€” 25 October 2026

The boat gently rises, pitches, and rolls with the swells. Rough water increases
wave height and rocking strength, with gradual transitions rather than speeding
up the wave cycle. Deck props and the rendered first-person view follow the boat;
fishing markers and the float follow the water. This is graphical: movement,
collision, casting range, wave-response rules, and saves keep their existing
coordinates and behavior. V (steady camera) suppresses ambient rocking; hazard banking stays visible against a level horizon.
Verification and remaining human checks: `docs/verification/2026-10-25-graphics-waves/REPORT.md`.


### Rod tension animation â€” 25 October 2026

A hooked fish bends the rod and tightens the line, with small tugging pulses.
A landed fish lifts the rod before it springs back; cancellation relaxes it.
All three rod upgrades animate. This is visual feedback and adds no tension
rule or meter. Evidence: `docs/verification/2026-10-25-rod-tension/REPORT.md`.


### Strong-wind presentation â€” 25 October 2026

A windblown tool disappears from your hand and leaves its hotbar slot blank until recovery. Strong gusts sweep visible
streaks across the view; clouds keep their normal gentle speed in all weather.
Evidence: `docs/verification/2026-10-25-wind-graphics/REPORT.md`.


### Disaster visibility â€” 25 October 2026

Heat creates broad red side gradients; floodwater rises across the full deck
up to the rails. Wave danger banks the whole boat, and rough waves amplify slow
rocking. Steady camera keeps the horizon level while the deck still visibly
banks. Leaks, loose crates and sharks also have screen cues alongside wind/rain.
These effects display existing hazard states without changing survival rules.
Evidence: `docs/verification/2026-10-25-disaster-graphics/REPORT.md`.

Sharks face nose-first toward the hull and may attack in small packs. Up to three can be active, within each day's total hazard limit (two on Days 2-4, three on Day 5). Each occupies a separate rail position and needs two spear hits; hits, bite warnings and cooldowns are independent. Aim at the shark you want to strike.

Current jump/camera tuning: normal jumps retain the original rise with a slightly faster fall; Ctrl increases downward acceleration while airborne. Jump recovery is smaller and needs at least ten deliberate jumps in the long gold rail strip. The player view stays upright while the boat visibly tilts. Sharks are eligible on Days 4 and 5 as well as Days 2 and 3.

Shark encounters now have three entries in the random hazard choices, increasing their chance when eligible. Days 4 and 5 introduce sharks after the first typhoon instead of letting the other introductions crowd them out. Active hazard and shark caps still apply.
