# Alignment with the supplied project proposal

## Source and scope

The baseline is the user's **Fisherman_Game_Proposal_draft1.pdf**, 10 pages,
provided during the build. An unedited copy is retained in
`docs/reference/Fisherman_Game_Proposal_draft1.pdf`; its checksum is recorded in
`docs/reference/SOURCE_REFERENCE.txt`. Page references below refer to the
numbered pages of that PDF.

The earlier spoken clarifications also remain relevant: first-person mouse
look and WASD; up to three temporary sparkling fishing spots; a small quick-time
fishing interaction; family fish reserved before selling surplus; a stationary
boat with a large deck; stories before each day; and the typhoon on Day 5.
"Fifth Tide" is a working title for the executable, not a change to the
proposal's unnamed team, course, instructor, or author placeholders.

## A consequential rule clarified by the PDF

The first implementation treated an insufficient family catch as a reason to
retry. The proposal explicitly specifies a different outcome on **page 4**:
give the family the available fish, record the shortage in `FamilyState`, and
continue the campaign. Only boat destruction or a fatal disaster/status causes
Game Over and a same-day retry. The proposal-based build follows this rule.

This preserves consequences across completed days. Poor catches reduce future
spending power and alter family feedback; replaying a failed survival attempt
does not erase a shortfall that happened on an earlier completed day.

## Requirements and implementation map

This table maps the proposal to the integrated source. Class
names in the proposal are design suggestions; where the implementation
consolidates responsibilities or uses different names, the difference is
identified explicitly.

| Proposal requirement | Source | Implementation / evidence |
| --- | --- | --- |
| Java and LibGDX; single-player first-person 3D | pp. 2, 6, 10 | Java 17 / LibGDX 1.14.2 desktop app; first-person WASD and mouse look in `FifthTideGame`. |
| Filipino fisher and eastern Philippine livelihood theme | p. 2 | `DayConfig` sets the story on Sogod Bay, Southern Leyte; `FamilyState.feedback()` recalls earlier deliveries and shortages. Credits explain the livelihood / climate theme. |
| Stationary wooden boat, large deck, fabric roof, bangka inspiration | pp. 2, 5 | The owner's smaller runtime bangka supersedes the proposed large walking deck. Movement uses its measured central floor; raised ends and outriggers are excluded. The canopy and bamboo floats remain. |
| Temporary visible fishing spots; timing interaction | pp. 3, 4; spoken clarification | Owner's November redesign supersedes circles and species keyboard minigames: identified living fish approach and bite charged casts; the player hooks and manages reel tension. See Development for controls and provisional tuning. |
| Strong wind displaces equipment | pp. 3, 5–6 | `WindHazard` can displace any hotbar tool to a reachable deck point; its slot blanks and that tool is unavailable until recovery. Hold E by the marked gear. |
| Waves require movement to rebalance | pp. 3, 5–6 | Owner revision supersedes the proposal's run-to-side response: hold E to grip both inside cockpit rails, then follow HOLD A / HOLD D against downhill roll. `WaveHazard` owns direction, recovery and capsize pressure; jumping and lateral position do not recover the boat. |
| Heatwave requires shade | pp. 3, 5–7 | `HeatwaveHazard`, `HeatStatus`, and `BoatRoof` implement exposure and recovery. Fatal heat ends the day; no general player-health meter is added. |
| Typhoon reduces visibility and floods the boat; bucket response | pp. 3, 5–6 | `TyphoonHazard` admits rain and damages the hull; `bailWater` clears flooding. Equip the bucket (2), reach a rail and hold left click or E. Weather changes light, ocean, rain, and visibility. |
| Random shark bites; repel it with a spear | the project owner's follow-up request, 25 October 2026; not in the original PDF | A shark can appear from Day 2 within the existing encounter cap. Approach its rail, aim, and land two spear thrusts before repeated bites destroy the hull. |
| Hull durability; failure when hull is destroyed | pp. 5–6 | `Hull` stores protected durability; direct damage and severe flooding can destroy it. The HUD shows hull condition. |
| Dog alerts to fish or threats and may help balance | pp. 5–6 | Explicit owner revision retires Bantay and his active features. Neutral warnings replace alerts; the former 10% assistance is retained as baseline boat stability. This differs from the original proposal. |
| Family fish reserved before surplus sale | pp. 3–4 | `SettlementPlanner` / `Settlement`; reserved and sold fish remain separate collections. |
| Starting family targets 10, 20, 30, 40, 50 fish | pp. 4–5 | the project owner explicitly lowered these after playtesting to 5/10/15/20/25. Every fish still contributes one. Historical completed-save targets remain intact. |
| Starting sale price PHP 100 per surplus fish | p. 4 | Original proposal value; the project owner later requested rarity prices. Current common/uncommon/rare fish sell for PHP 50/100/250; cheapest fish go home first. |
| Below-target catch persists and affects later story | pp. 2, 4, 7 | `FamilyState` records each completed day's delivery and shortfall; story feedback reads it. |
| Death retries current day; completed progress remains | p. 4; spoken clarification | Dawn checkpoint restores current-day equipment/cash and discards the failed attempt's catches. No previous-day replay action. |
| Five-day campaign ending in the harshest storm | pp. 4–5; spoken clarification | `DayConfig` drives five days; Day 5 is the typhoon finale. |
| Day advances from 05:00 to 17:00 | p. 5 | The game clock maps each 180-second active day (the project owner's later three-minute request) onto the proposed twelve-hour period; real time remaining also appears. |
| Dialogue / instruction boxes | p. 5 | Story screens, contextual prompts, family feedback, and event announcements. |
| Menu: New Game, Continue with current day, Options, Credits | p. 6 | Main menu supplies all four, with Continue when a valid save exists. Options covers controls, sensitivity, and steady camera; M toggles audio. |
| Four OOP pillars and composition | pp. 6–8 | Actual inherited disaster classes, boat components, controlled resource mutation, and domain operations are mapped in `OOP_GUIDE.md`. |
| Optional design-pattern bonus | p. 9 | Not treated as mandatory; the code uses explicit responsibilities without claiming a bonus pattern solely for naming. |
| Optional endless mode | p. 5, 9–10 | Deferred. The deliverable is the five-day campaign. |
| Editable source, running build, matching diagrams, README and credits | p. 10 | Source, launchers, tests, documentation, upstream notices, and the supplied proposal are packaged together. |

## Implementation choices to explain during the demo

- The boat is a bounded first-person play space. Ocean movement and boat roll
  are presentation effects; the project does not simulate full nautical
  buoyancy or navigation.
- The owner's November redesign uses one fish-driven hook/reel loop for all species;
  actual identity/contact gates catches, with strain and slack permitting escape.
- Visual effects use generated geometry, shaders, and sound. The build does
  not depend on paid external models or a commercial asset service.
- The proposal calls its disaster base `Disaster`; the existing implementation
  calls that shared behavior contract `Hazard`. The classroom explanation
  should use the names actually present in the submitted code.
- `Ocean`, `Fisherman`, `FishingLine`, `BoatRoof`, `StatusEffect`, and `FamilyState` are
  real model classes. Day-manager, scheduler, and shop responsibilities remain
  coordinated in `GameSession`. Fish species are enum data, and the rod uses an
  upgrade level; the proposal's separate fish and rod subclass hierarchies are
  not implemented. `OOP_GUIDE.md` explains these differences and shows the
  actual inheritance/composition diagrams.
- Overnight repair returns hull durability to 100 and clears water for the
  next day. This keeps earlier structural damage from permanently blocking
  campaign progress; the PDF did not define an overnight repair economy.
- The initial prototype's leak and catch-crate events are retained as
  supplementary hazards alongside the proposal's four weather types.
  The later requested shark adds a nearby spear response to that hazard system;
  it does not introduce navigation or a separate combat progression.
- Gameplay values are centralized so the team can adjust event frequency,
  fish targets, timing, and prices after classmates play it. The proposal
  explicitly identifies its initial targets and economy as balancing values.

## Evaluation boundaries

The proposal lists a four-week schedule and suggested team roles on page 9.
This generated implementation does not establish that those team activities
or individual contributions occurred. The team should review the source,
make and track its own changes, and explain the decisions it presents.

Likewise, the PDF says grading weights follow the course requirements. The
build and documentation do not claim compliance with an instructor rubric
that has not been provided.

## Homecoming extension

The Malitbog cinematic, catch receipt and walkable boathouse extend the
proposal’s settlement and shop presentation. The original five-day structure,
family reserve, surplus prices, shop rules and dawn retries still apply.
