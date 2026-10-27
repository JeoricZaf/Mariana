# Fifth Tide — human and platform playtest

This checklist is **unperformed in this handoff**. Historical automated
results are in docs/VERIFICATION.md. Use normal gameplay; --smoke is not a
human playthrough. Record findings before changing balance.

## Session record

- Tester:
- Date:
- OS / CPU / GPU:
- Java version and architecture:
- Resolution / window mode:
- Build or commit identifier:
- Save directory:
- Previous familiarity with this game:
- Assist/coaching supplied:

Use an isolated save:

    sh play.sh --save-dir ./build/playtest-save --screenshots ./build/playtest-captures

On Windows use play.bat with the same arguments. Start New Game in that test
save. F12 captures a screenshot and scene-state text; record the capture
filename with a bug report.

## A. First five minutes

- [ ] The title, story, family target, and main action are legible.
- [ ] WASD and mouse look feel controllable; pointer capture/release works.
- [ ] The player can reach the deck sides, shade, crate, and bailing station.
- [ ] The player recognizes a sparkling shoal without coaching.
- [ ] The contextual cast prompt appears when aimed at an available shoal.
- [ ] The player catches one fish through the actual species challenge.
- [ ] Sprat: tap on the bite prompt before it expires.
- [ ] Bream: release any button held from casting, then hold until the reel meter fills.
- [ ] Trevally: tap when the moving marker is inside the green zone.
- [ ] Sardine: tap Space ten times before the three-second timer expires; holding does not count.
- [ ] Anchovy: read and press the displayed random letter; a wrong letter fails clearly.
- [ ] Mackerel: alternate A/D eight times without walking or cancelling the challenge.
- [ ] After mackerel, releasing A/D restores ordinary walking; W/S and Q can still cancel it.
- [ ] Snapper: read bars travelling right to left and tap Space for all four beats in sequence.
- [ ] An extra or missed rhythm tap fails clearly, without awarding a partial fish.
- [ ] Across several sessions, the player encounters all seven species; record their observed counts.
- [ ] Each species instruction is understandable without outside coaching.
- [ ] An early/late strike gives understandable feedback and no phantom catch.
- [ ] Q cancels; movement cancels; looking alone does not cancel.
- [ ] Pause/help freezes gameplay time and movement; resume works.
- [ ] The player understands that family fish are reserved before sale.

Record time to first successful fish, unclear prompts, missed cues, and any
camera discomfort. These observations are for prioritization; no target time
has been asserted by the project owner.

## B. Hazard responses during normal play

- [ ] Wind: see displaced gear, reach it, hold E to recover, then fish again.
- [ ] Wave: identify the indicated side, move there, and remain long enough.
- [ ] Heat: identify the warning, put the line away, reach shade, see heat fall.
- [ ] Typhoon: see water/hull pressure; bail at the rail or station.
- [ ] Leak: patch the breach; recognize that existing water still needs bailing.
- [ ] Crate: find and secure the catch before it is lost.
- [ ] Shark: recognize the affected side and five-second warning from Day 2 onward.
- [ ] Shark: cancel fishing, reach its rail within 2.5 m, aim, and land two spear thrusts with E or left click.
- [ ] Spear cooldown and hit feedback are clear; holding the button does not count as repeated thrusts.
- [ ] Ignoring a shark causes repeated hull damage; repelling it stops further bites.
- [ ] Bantay's alert is understandable and does not obscure higher-priority cues.
- [ ] Weather reduces visibility without making the necessary response unreadable.
- [ ] Overlapping events leave an understandable opportunity to respond.

Record the day, event combination, starting position, equipment level,
observed warning, action taken, time available, and result. A difficult
combination is not automatically a bug; look for unreachable interactions,
contradictory cues, or no physically possible response.

## C. Campaign and family record

Complete one five-day campaign with ordinary input. A shortfall can still
produce a completed campaign.

| Day | Target | Caught | Delivered | Shortfall | Sold | Cash after purchases | Upgrades | Retries / cause |
| --- | ---: | ---: | ---: | ---: | ---: | --- | --- | --- |
| 1 | 5 | | | | | | | |
| 2 | 10 | | | | | | | |
| 3 | 15 | | | | | | | |
| 4 | 20 | | | | | | | |
| 5 | 25 | | | | | | | |

- [ ] Below-target fish are delivered; the next day remains available.
- [ ] No fish are sold until the family target is reserved.
- [ ] Sale income equals the sum of species prices (PHP 50/100/250); cheapest fish are sent home first.
- [ ] Purchases obey price/level limits and their effects are understandable.
- [ ] Earlier shortages appear in later family feedback and the ending.
- [ ] A fatal attempt retries the same dawn with prior completed days preserved.
- [ ] Day 5 settlement reaches the ending, including a shortage outcome.
- [ ] Previous completed days are not replayable through Continue.

Record “campaign survived” and “family target met on every day” as separate
outcomes. Avoid making the failed-survival route the only thing evaluated.

## D. Save and resume

Use a second isolated save if needed to exercise the failure route.

- [ ] During a live attempt, pause/exit and Continue: restart at that day's dawn.
- [ ] No partial-day fish or money are duplicated after Continue.
- [ ] At the shop, purchase an upgrade, exit, and Continue: purchase persists.
- [ ] A loaded shop cannot sell the completed catch a second time.
- [ ] Prior family history remains after a later death/retry.
- [ ] A completed campaign resumes as completed.
- [ ] New Game uses its existing confirmation and starts a fresh campaign.

For persistence failures, retain the isolated save and record the exact action
sequence. Avoid testing against the user's ordinary campaign file.

## E. Presentation readiness

- [ ] The actual classroom machine launches through its bundled script.
- [ ] Sound and mute work; no unexpected audio device failure blocks play.
- [ ] Fullscreen/window changes and common target resolutions are readable.
- [ ] Bright sea, rain, and typhoon scenes have measured performance notes.
- [ ] Steady camera and sensitivity options are discoverable.
- [ ] Credits and license notices are present in the delivered package.
- [ ] The team can explain one real example for each required OOP concept.
- [ ] The final ZIP is extracted to a new location and launches there.

## Finding template

**ID / severity:**  
**Expected behavior:**  
**Observed behavior:**  
**Steps to reproduce:**  
**Day / save / seed if known:**  
**Machine / resolution:**  
**Screenshot or diagnostic file:**  
**Proposed smallest fix:**  
**Retest result:**

Use reproducible facts. Keep tuning opinions distinct from defects, and keep
unperformed checks visibly open.


## Feedback-update checks

- [ ] Day timer starts at 3:00 and expires at sunset; five days total 15 active minutes.
- [ ] Escape and Resume keep the camera direction, including after moving the menu pointer.
- [ ] Shoals beyond 5 m cannot be cast at; the near rail allows fishing.
- [ ] Tutorial ends at the first catch or first minute and never returns on later days.
- [ ] Species icons, rarity, prices, and cheapest-first delivery are understandable.
- [ ] Space jumps without affecting deck collision; the bite card identifies Space, hold, displayed-letter, or alternating-key fishing input.
- [ ] Looking at nearby Bantay offers E to pet; hands and his tail respond.
- [ ] All three rod models and cast/reel/work/bail motion read clearly.
- [ ] Sunrise/noon/sunset, rain haze, heat red tint, wind streaks, and wave effects remain readable.
- [ ] Shark silhouette, warning marker, and spear motion remain readable in rain and typhoon scenes.
- [ ] Pausing during any species challenge or shark warning freezes its progress and countdown.
- [ ] A key held while resuming must be released before it can answer a prompt.
- [ ] Seven species icons and names remain distinguishable in catches and settlement.
- [ ] Mackerel A/D controls, random-key letters, and rhythm bars are readable on the classroom keyboard and display.
