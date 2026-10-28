# Fifth Tide

**Bring enough home. Keep the boat afloat. Make it through five days.**

A Java/LibGDX first-person fishing and crisis-management class project about
an eastern Philippine fisher on a stationary bangka. Catch fish, feed the family,
sell surplus, upgrade equipment and survive the fifth-day typhoon. A poor catch
leaves a lasting family shortfall, not an automatic replay.

## Play

Keep `fifth-tide.jar` beside `lib/`. Install Java 17+ matching your CPU; Java is
not bundled. Windows x86-64: open `play.bat`. macOS Intel/ARM64: `play.command`
or `sh play.sh`. Linux x86-64: `sh play.sh`. Libraries and natives are bundled;
normal play and builds need no network. A desktop/OpenGL display is required.
The macOS launcher supplies the required first-thread JVM option.

For a separate developer game (Windows: use `play.bat` with the same arguments):

```sh
sh play.sh --save-dir ./build/dev-save --screenshots ./build/dev-captures
```

## Controls

| Input | Action |
| --- | --- |
| WASD / mouse / Shift | Walk / aim and look / move faster |
| 1 / 2 / 3 / 4 or wheel | Select rod / bucket / hammer / spear |
| Left click or E, rod equipped | Cast at a sparkling shoal within 5 m |
| Space | Fishing tap/hold/mash/timing/rhythm; jump when not fishing |
| Displayed letter / alternating A,D | Anchovy / mackerel fishing responses |
| Q or changing tools | Cancel the cast; Q frees Space for jumping |
| Ctrl while airborne | Fall faster; normal jumps keep their original rise |
| Hold left click or E, bucket | Bail at a rail |
| Hold left click or E, hammer | Patch a nearby leak or secure the crate |
| Left click or E, spear | Deliberate thrust at the shark under your aim |
| E near Bantay / hold E at loose gear | Pet with a free hand / retrieve gear |
| Esc / Enter | Pause or return to title / advance story and settlement |
| F1 / V / M | Help and comfort / steady camera / mute |
| F11 / F12 | Fullscreen / screenshot with diagnostic state |

Movement cancels a cast; looking does not. Mackerel A/D goes to its challenge
instead of walking until those keys are released; W/S and Q still cancel.
At most three shoals are live, and a cast holds its spot until the attempt ends.
Each cast draws a fresh bite wait in [0,10) seconds with a stock rod; upgraded
maxima are 8.6 and 7.2 seconds. There is no waiting progress bar.

## Seven fish challenges

| Species | Rarity / sale price | Stock-rod response |
| --- | --- | --- |
| Silver sprat | Common / PHP 50 | Tap Space before the bite timer expires |
| Blue sardine | Common / PHP 50 | Ten fresh Space presses within three seconds |
| Striped anchovy | Common / PHP 50 | Press the displayed F/G/H/J/K/L within two seconds; wrong letter fails |
| Reef bream | Uncommon / PHP 100 | Hold Space about 0.65 seconds; release first if held when the bite arrived |
| Island mackerel | Uncommon / PHP 100 | Eight alternating A/D presses, starting A, within three seconds |
| Coral snapper | Uncommon / PHP 100 | Four Space beats as incoming bars cross the target; early/extra/missed beats fail |
| Golden trevally | Rare / PHP 250 | Tap Space while the marker is in the green zone |

A success produces exactly one physical fish; a failure produces none. Holding
or keyboard repeat cannot complete a tap sequence. Rod upgrades extend the
sardine/anchovy/mackerel windows and widen snapper tolerance. Pause/help freezes
challenges. Rarity chances are 48% common, 39% uncommon and 13% rare, split
equally among species in each tier.

## Campaign and economy

- Five 180-second active days (15 active minutes total), mapped from 05:00 to
  17:00, with story/forecast before each day and a Day 5 typhoon. Menus pause
  time. The tutorial stops at the first catch or 60 seconds on Day 1.
- Family targets are 5/10/15/20/25 actual fish. At sunset, reserve the cheapest
  fish first, then sell surplus at the species prices above. Cash cannot replace
  the family reserve. A below-target catch is delivered, recorded and continues;
  it produces no surplus income. Family feedback and the ending retain shortages.
- Fatal heat, sinking, capsize or hull destruction retries the same dawn with
  earlier family results and dawn cash/equipment intact; failed-attempt fish are
  discarded. Completed days cannot be replayed without New Game.
- Settling Day 5 completes the campaign, even with shortfalls. Between days the
  hull is repaired and water cleared. Unspent cash and purchases carry forward.
- Choose stage is a separate stock-equipment single-day playtest ending after
  settlement; it does not overwrite campaign progress or invent earlier history.

| Upgrade | Level 1 | Level 2 |
| --- | --- | --- |
| Rod | PHP 600 | PHP 1,100 |
| Hull | PHP 700 | PHP 1,250 |
| Bucket / repair kit | PHP 450 | PHP 800 |
| Crate | PHP 400 | PHP 700 |
| Roof | PHP 500 | PHP 900 |

## Responding to hazards

- **Wind:** any hotbar tool can blow away. Its slot becomes blank and the tool
  is hidden/unusable until recovered at its marker.
- **Wave:** reach the long gold rectangle along the raised-side rail; jump after
  each landing until level. At least ten accepted jumps and low tilt are needed.
  Standing alone only buys time. Creaking intensifies; capsize is at 90 degrees.
- **Heat:** put the line away and rest in canopy shade. Heat is a specific status,
  not general player HP.
- **Typhoon:** Day 5 fog dims distant shoals; bucket out rising water and watch
  hull condition. Ordinary passing rain is distinct from typhoon flooding.
- **Leak / crate:** hammer the breach or secure the catch. Patching stops new
  water; existing water still needs the bucket.
- **Sharks:** from Day 2, approach within 2.5 m, aim at one shark and land two
  spear hits at least 0.65 seconds apart. A five-second warning precedes bites
  every four seconds for 8 raw hull damage. Larger sharks face the hull in packs;
  each has its own position, hit count and cooldown. Up to three can be active,
  within daily hazard caps (two on Days 2-4, three on Day 5). Days 4/5 introduce
  sharks after the first typhoon; three random-choice entries increase frequency.

Bantay gives fish/threat alerts and a small wave assist. Weather, tool motion,
rod flex and boat swells are presentation feedback; there is no tension meter.
The player view stays upright while the boat tilts. V suppresses ambient rocking,
not hazard banking. The bounded deck/cabin does not support boat navigation.

## Saves

Default: `~/.fifth-tide/save.properties`. An active-attempt save restores that
day's **dawn**, not a partial catch. SHOP keeps settlement/purchases; WON keeps
the ending. Sales cannot be credited twice. New Game replaces the campaign only
after its confirmation. Existing schema-2 cash, gear, completed targets and
original sale income remain intact; see [compatibility](docs/DEVELOPMENT.md#save-compatibility).

## Develop and learn

A Java 17+ JDK and Python 3.9+ build with bundled libraries:

```sh
python tools/build.py --test
```

Use `python3` where appropriate. There is optional Gradle IDE support, but no
wrapper; `gradle verifyGame`/`check`, not `test` alone, runs the custom suite.
Launch options include `--mute`, `--size 1280x720`, `--save-dir` and `--screenshots`.
F12 defaults to `build/screenshots`. Scripted `--smoke` uses an isolated save
beneath its screenshot directory; it is not normal-input or balance evidence.

- Agents start with [AGENTS.md](AGENTS.md), then scoped Graphify queries.
- Developers: [workflow and contracts](docs/DEVELOPMENT.md), [open work](docs/BACKLOG.md).
- Testing: [human checklist](docs/PLAYTEST.md), [evidence and limits](docs/VERIFICATION.md).
- Class presentation: [OOP guide](docs/OOP_GUIDE.md), [proposal alignment](docs/PROPOSAL_ALIGNMENT.md),
  original proposal and extraction under `docs/reference/`.
- Attribution: [third-party notices](THIRD_PARTY_NOTICES.md), [pinned dependencies](DEPENDENCIES.json),
  font license at `src/main/resources/assets/FONT_LICENSE.txt`.

No rubric, team contributions or classroom performance are claimed without
evidence. Navigable seas, multiplayer, endless mode and an engine migration
remain out of scope unless explicitly requested.
