# Current state â€” 28 October 2026

This is the compact behavior baseline for the next developer. Read the
[detailed handoff](../codex/HANDOFF.md) for architecture and contracts, and
[proposal alignment](../PROPOSAL_ALIGNMENT.md) for original versus adopted
requirements. Current explicit instructions from the project owner have priority.

## Product and rules

The project owner supplied the concept. Fifth Tide is the working title of a University of San
Carlos CIS 2103 OOP class project about eastern Philippine fishing livelihoods.
Keep its respectful family theme and maintainable Java/LibGDX desktop stack.
Team membership, actual deadline, exact rubric and classroom hardware were not
supplied. The proposal's four-week plan is historical planning context.

| Area | Implemented baseline |
| --- | --- |
| Runtime | Java 17+, LibGDX 1.14.2, LWJGL 3.3.3; bundled native libraries, no bundled JDK |
| Space | First-person WASD/mouse look on a stationary bounded bangka with canopy/cabin; no navigation |
| Campaign | Five 180-second active days; daily story/forecast; 05:00â€“17:00 game clock; Day 5 typhoon |
| Playtest stages | Choose stage starts one isolated day with stock equipment; settlement ends the playtest; campaign save and family history stay separate |
| Tools | Hotbar 1 rod / 2 bucket / 3 hammer / 4 spear; mouse wheel cycles; left click or E casts/uses the selected tool; Space plays fishing prompts |
| Tutorial | Day 1 until first catch or 60 active seconds, whichever comes first |
| Fishing | At most three expiring shoals, 5 m range, one fish per successful challenge |
| Bite | New random wait in [0,10) seconds with stock rod; maxima 8.6/7.2 seconds with upgrades; no waiting bar |
| Interruption | Q, movement or changing tools cancels; looking does not; mackerel A/D goes to the challenge, W/S still cancels |
| Family | Actual fish targets 5/10/15/20/25; cheapest fish reserved before sale; cash cannot substitute |
| Sale | Common PHP 50, uncommon PHP 100, rare PHP 250; no surplus below food target |
| Progress | A shortfall is recorded and continues; fatal failure retries the current dawn |
| Ending | Settling Day 5 reaches WON even with family shortfalls; completed days cannot replay without New Game |
| Upgrades | Two levels each: rod, hull, bucket/repair kit, crate and roof |
| Companion | Bantay alerts, small wave assist, pet interaction |

The seven species are sprat (tap), bream (hold), trevally (green-zone timing),
sardine (ten Space presses), anchovy (displayed random letter), mackerel
(eight alternating A/D presses), and snapper (four rhythm beats). The stock
input windows, prices, controls and upgrade costs are in [README](../../README.md).
Aggregate rarity chances are 48% common / 39% uncommon / 13% rare.

Left click or E casts at a shoal. Space drives rod tap/hold/timing/mash/rhythm responses; anchovy still uses
the shown letter and mackerel uses A/D. Space jumps only when not fishing, with the original rise and a slightly faster fall. Hold either Ctrl key in mid-air for fast falling. E also pets Bantay or
recovers displaced gear; Q reels in to free Space for jumping. The bucket bails at a rail and the
hammer patches seams or secures the crate while left click or E is held. The spear
uses deliberate clicks or E presses.

Wind requires tool recovery; any of the four tools can blow away, leaving its hotbar slot blank until recovered. Waves allow more recovery time before the
90-degree capsize limit: reach the long gold rectangle along the raised-side rail and repeatedly
jump after landing. At least ten accepted jumps and low tilt resolve the wave;
standing alone only slows the rise. Creaking intensifies with roll. Heat requires
putting the line away and resting in shade. Typhoon flooding requires bailing;
Day 5 fog obscures distant shoals and dims their sparkles. Leaks require patching
and remaining water still needs bailing; crates must be secured. Sharks are
about 2.3 times their former size and rise to railing height. From Day 2,
approach within 2.5 m, equip the spear, aim and land two clicks with at least
0.65 seconds between accepted hits. Sharks warn for five seconds, then bite
every four seconds for 8 raw hull damage.

## Save compatibility â€” preserve deliberately

The default is `~/.fifth-tide/save.properties`; developer runs must use an
isolated `--save-dir`. Schema is **2**, with three recognized economy values:

| Metadata | Completed-sale interpretation |
| --- | --- |
| Absent or `economy=1` | Historical PHP 100 per sold fish |
| `economy=2` | Original rarity values PHP 100/200/500 |
| `economy=3` | Current rarity values PHP 50/100/250 |

Keep nominal cash, bought upgrades, actual completed targets, deliveries,
shortfalls and settlement income. `FamilyDay` accepts historical `day * 10`
targets, while new `FamilyState.record` results require current DayConfig
`day * 5`. A campaign can contain both schedules. Do not reclassify old
shortfalls, resell a loaded catch, refund purchases or charge for them again.

Active/unsettled attempts save as that day's dawn STORY, discarding attempt
progress on Continue. SHOP retains settlement and purchases; WON retains the
ending. Retry restores dawn with prior family history. Schema 1 is intentionally
rejected. Persisted species SMALL/MEDIUM/LARGE retain their names; added species
use appended names. Old binaries may reject new species, targets or economy 3.

## Presentation continuations already included

These are implemented, not future feature requests:

- Warm moving sunlight, seeded passing rain/haze, procedural action motion,
  jump, petting, three rod appearances and species inventory icons.
- Higher/slower-looking storm swells and wave-driven heave/pitch/roll, with
  props and a copied render camera attached to the boat. Gameplay coordinates
  remain stationary. Keep CPU `OceanSwell` and `ocean.vert` formulas aligned.
- Fish pull bends the rod, tightens the line and springs back on landing.
  There is no new tension gameplay rule or meter.
- Wind hides unavailable rod gear and strengthens gust cues; cloud drift
  remains gentle independently of weather.
- Heat red side gradients, full-deck rising floodwater, visible wave hazard
  banking, and leak/crate/shark cues. V suppresses ambient rocking but hazard
  banking remains visible against a steady horizon.

## Evidence and remaining uncertainty

The [handover report](../verification/2026-10-26-developer-handover/REPORT.md)
records historical checks for that earlier handover. Prior economy integration recorded
55 model passes and a five-day rendered campaign on macOS ARM64. Original
Linux evidence recorded 33 model checks and 18 native-input checks on its
earlier build. These are different versions and different evidence scopes.

| Open item | Next concrete action |
| --- | --- |
| Human balance after longer random waits and lower quotas | Normal five-day playthrough; log catches, shortages, upgrades, retries and event combinations |
| All seven prompts and overlapping hazards | Use the human checklist; record misunderstood or unreachable actions before changing them |
| Camera/rod/weather comfort and native targeting | Test normal aim, casts, spear, heat, bailing and wave response; compare V |
| Windows and classroom performance | Launch on the actual target, check sound/input/display and measure storm performance |
| Instructor rubric | Obtain exact requirements before changing class hierarchy or asserting compliance |
| One historical class-loading error at settlement | Prior rerun, fresh extraction and immutable-JAR runs passed; cause unconfirmed. If it recurs, preserve logs/JAR hash and reproduce without concurrent rebuilding |

No reproducible open gameplay blocker was established by the handover review.
This does not certify unperformed human/platform checks. The local repository
was recreated with a clean initial commit on 28 October 2026 and is connected to a GitHub remote.
Local caches, build folders and older extracted packages are working artifacts,
not alternate authoritative source trees.

Sharks face nose-first toward the hull and may attack in small packs. Up to three can be active, within each day's total hazard limit (two on Days 2-4, three on Day 5). Each occupies a separate rail position and needs two spear hits; hits, bite warnings and cooldowns are independent. Aim at the shark you want to strike.

Current jump/camera tuning: normal jumps retain the original rise with a slightly faster fall; Ctrl increases downward acceleration while airborne. Jump recovery is smaller and needs at least ten deliberate jumps in the long gold rail strip. The player view stays upright while the boat visibly tilts. Sharks are eligible on Days 4 and 5 as well as Days 2 and 3.

Shark encounters now have three entries in the random hazard choices, increasing their chance when eligible. Days 4 and 5 introduce sharks after the first typhoon instead of letting the other introductions crowd them out. Active hazard and shark caps still apply.
