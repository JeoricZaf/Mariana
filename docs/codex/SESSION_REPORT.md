# Fifth Tide — session report

## Scope

- Date: 25 October 2026.
- User request: reduce required family fish to five on Day 1, increasing by five per day, and scale prices/cash accordingly because the game is too hard.
- Baseline: seven-species Java/LibGDX continuation, 53 checks in the preceding session; no Git repository. Prior report retained in `docs/verification/2026-10-25-seven-fish/SESSION_REPORT.md`.
- Environment: macOS 26.6.2, Apple M2 Pro ARM64, active Retina display; cached user-local Temurin 17.0.21+9 ARM64 and Python 3.12.4. No JDK is packaged.
- Completed: coordinated quota/economy change, backward-compatible schema-2 loading, regression coverage, documentation, rebuilt JAR and package. Human difficulty validation remains open.

## Findings and decisions

| Finding | Evidence / reproduction | Decision | Status |
| --- | --- | --- | --- |
| Previous targets demanded 150 fish across five three-minute days | DayConfig, FamilyDay and user difficulty feedback | New targets 5/10/15/20/25, totaling 75 physical fish | Implemented |
| Payout and upgrade prices must scale together | Fish enum and UpgradeId costs | Halve future payouts and both upgrade levels; preserve rarity ratios | Implemented |
| Changing only DayConfig rejects old completed saves | FamilyDay enforced day * 10; loader compared historical reserves with current target | Accept historical targets and validate completed settlements against their recorded target | Fixed with legacy phase/shortfall regressions |
| Old sales must not be recomputed at new rates | Schema-2 economy metadata reconstructs income from sold species | Add economy version 3; retain version 1 uniform PHP-100 and version 2 original rarity payouts | Implemented |
| Existing cash and gear were already earned | Wallet/purchase and dawn contracts | Retain nominal balances and upgrades; cheaper future costs apply immediately | Implemented |
| First rendered attempt failed at sunset with SettlementPlanner class-not-found | Preserved first-attempt log; class is present and JAR CRC is valid | Repeat the identical launcher and verify fresh extraction before accepting delivery | Identical-launch rerun, fresh extraction and final immutable JAR run passed; cause unconfirmed |

New prices:

| Item | Price / level 1 | Level 2 |
| --- | --- | --- |
| Common fish surplus | PHP 50 | — |
| Uncommon fish surplus | PHP 100 | — |
| Rare fish surplus | PHP 250 | — |
| Rod | PHP 600 | PHP 1,100 |
| Hull | PHP 700 | PHP 1,250 |
| Bucket / repair kit | PHP 450 | PHP 800 |
| Crate | PHP 400 | PHP 700 |
| Roof | PHP 500 | PHP 900 |

A five-fish Day-1 catch feeds the family with no surplus income. Physical fish
still go home cheapest-first. Shortfalls continue the campaign; fatal failure
retries dawn. The quota/economy work changes no timing or minigame rules. A concurrent
flooding-visibility material adjustment in WorldRenderer was preserved and
included in the final combined build/test and rendered campaign.

## Changes

| File / component | What changed | Why |
| --- | --- | --- |
| `model/DayConfig.java` | Targets 5/10/15/20/25 | Explicit difficulty reduction |
| `model/Fish.java`, `model/UpgradeId.java` | All future sale values and upgrade costs halved | Keep earnings and costs on the same scale |
| `model/FamilyDay.java`, `model/FamilyState.java` | Historical ten-per-day targets accepted; new records enforce current DayConfig | Preserve completed history without recording obsolete targets for new days |
| `model/GameSession.java` | Economy version 3; validate historical settlement against recorded target and restore old sale income at its original scale | Compatible dawn/SHOP/WON saves without resale or repricing |
| `src/test/java/com/fifthtide/model/GameSessionTests.java` | Update balance assertions; two new regression groups spanning exact five-fish delivery, cost boundaries, old economies/phases, shortages, retries and mixed old/new history | Protect changed rules and compatibility |
| AGENTS, CODEX_PROMPT, README, START_HERE, handoff, backlog, playtest checklist, proposal alignment, OOP guide, verification index | Current targets, prices and persistence rules | Accurate next-session context |
| This report and `docs/verification/2026-10-25-easier-economy/` | Dated evidence; earlier evidence retained | Reproducibility |
| Root JAR, manifest and continuation ZIP | Rebuilt delivery | Match source and binary |

Java paths in this table are under `src/main/java/com/fifthtide/` unless stated.

## Verification performed in this session

All Java commands use command-scoped JAVA_HOME/PATH for the cached Temurin JDK.
Evidence is under `docs/verification/2026-10-25-easier-economy/`.

| Command / procedure | Actual result | Evidence | Limits |
| --- | --- | --- | --- |
| `python3 tools/build.py --test` | 55 passed, zero failed; JAR rebuilt | `model-tests.txt` | Pure Java model and input helpers |
| `sh play.sh --smoke --screenshots ./build/easier-economy-smoke` | First attempt failed at settlement with class-loading error; identical-launch rerun passed in 698 frames, five days through WON and all seven catches | `rendered-first-attempt-error.txt`, `rendered-launch.txt`, `rendered-campaign-result.txt` | Scripted domain actions with actual renderer; first error was not silently discarded |
| Visual inspection of Day-1 shop and Day-5 deck captures | Five required on Day 1; 25 on Day 5; correct lower fish/upgrade prices and savings | `day-1-shop.png`, `day-5-deck.png`, ending capture | Render output, not human balancing or performance |
| Fresh candidate extraction | 55 passed from source, 55 against delivered JAR, five-day rendered PASS | `fresh-extraction-result.txt`, `fresh-rendered-campaign-result.txt` | Initial candidate before concurrent flooding-material change |
| Final combined build and immutable JAR rendered run | 55 passed; rendered five-day PASS in 698 frames | `model-tests.txt`, `final-rendered-launch.txt`, `final-rendered-campaign-result.txt` | Uses copied JAR to avoid changes during class loading |
| Final archive extracted JAR | 55 passed, zero failed; test sources compiled against extracted delivered JAR | Same evidence directory | Final source/JAR/libraries/tools checked against tested hashes |
| `python3 tools/package_codex.py` | ZIP CRC, inventory and manifest-file hashes checked by packager | `BUILD_MANIFEST.json` | Build outputs, test saves and JDK excluded |

No native-input test was rerun: this change affects pure model data and loading,
not bindings. Linux X11 harness, Windows execution, human five-day playthrough
and classroom-hardware performance remain unverified. The user's running game
and personal save were not modified by test automation.

## Save compatibility

- Schema before / after: 2 / 2. Economy 3 identifies current half-size payouts; absent/1 and 2 retain their historical income rules.
- Old STORY/dawn, SHOP and WON fixtures were exercised for both previous economy versions, with fully fed and shortfall histories. Completed targets, provided fish, shortages, cash, upgrades and nominal settlement income remain intact.
- Unfinished days use current five-per-day targets. A campaign may contain old ten-per-day completed results followed by new five-per-day results; this mixed history is tested.
- Old shortfalls are not retroactively reclassified as successes. Historical purchases are neither refunded nor charged again.
- New saves round-trip at current prices; loaded sales cannot run twice, completed days cannot replay, and failed attempts return to dawn without partial catches.
- Older binaries do not understand economy version 3 or reduced-target records. Use the updated build for saves written by this version. No user's save was overwritten for migration testing.

## Deliverable

- Root `fifth-tide.jar`; continuation `../output/Fifth_Tide_Codex_Kickoff.zip`.
- JAR SHA-256: `aa18f9592bf0d053e1414e045ae4ec0a5345209a66a8d9b75064f9a92137f01a`.
- `BUILD_MANIFEST.json` lists all packaged-file hashes. Fresh-extraction results are retained beside this session's model/render evidence.
- Remaining uncertainty: human difficulty under overlapping hazards. The first
  run's class-loading error did not reproduce in the normal rerun, fresh
  extraction or final immutable JAR run. Concurrent rebuilding was observed
  later in the shared workspace; the original error's cause is unconfirmed.

## Next action

Restart the updated game and play five days with normal controls. Record fish
caught, family shortfalls, upgrade choices and retries to assess the new curve.
An existing campaign can Continue; completed history stays intact and its next
unfinished day uses the lower target. No New Game is required for compatibility.
