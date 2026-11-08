# Human and platform playtest

These boxes are **not completed by automated tests**. Use normal gameplay, not
`--smoke`, and keep results under ignored `build/verification/` or task storage.

## Record the session

Record tester/date, OS/CPU/GPU, Java architecture/version, display mode, build
identity, isolated save path, familiarity and coaching. Use `play.bat` on Windows
or `sh play.sh --save-dir ./build/playtest-save --screenshots ./build/playtest-captures`.
F12 captures diagnostic state. Never test against a personal campaign.

## First catch and controls

- [ ] Title, story, target, hotbar and actions are legible; pointer capture,
      WASD/mouse, pause/help/resume and held-key release work.
- [ ] Recognize actual swimming schools, groups and individual fish without coaching.
      Aim at clear water; hold/release left click (or E outside waves). Half/full
      charge give different distances; sky, floor and obstructed aims reject usefully.
- [ ] Watch the same fish approach and contact the bait. Click on its bite to hook;
      holding through the wait must not hook automatically. Repeated casts work.
- [ ] Hold/release to manage tension; constant strain and prolonged slack lose fish.
      No bite, missed bite, cancel or loss awards a catch. Landing awards one fish.
- [ ] Looking does not cancel; Q, movement and tool switching do. Bracing, lost rod,
      sunset and retry clear the line. Check hauling over floats and raised ends.
- [ ] Menus freeze the loop; closing/resuming with a held button cannot cast or hook.
- [ ] Tutorial ends at the first catch or first minute of Day 1; F1 remains.
- [ ] Walk to every station while staying within the narrow floor; no bench, prop,
      rail or pointed-end escape. Check spawn/retry, sliding and jump headroom.

Record time to first catch, misunderstood prompts, missed cues and discomfort;
no owner-specified target time is assumed.

## Hazards

- [ ] Wind can remove each tool: slot blanks, use is blocked, recovery restores it.
- [ ] Wave: hold E from different deck positions to grip both inside cockpit rails;
  check both hands clear the benches and canopy posts. HOLD A / HOLD D must match
  the raised/incoming side and oppose downhill roll, including when looking sideways.
  Follow direction changes to recover; wrong/no key should worsen the emergency.
  A+D is neutral. Space/CTRL and old rail positions must give no recovery.
  Release E to move or click tools; rebrace, pause/help, resolve, fail and retry:
  no stuck tools, fishing input, hands or cue. Check simultaneous leaks/sharks/heat.
  Check strong broad crests and boat roll, then smooth return to the ordinary sea.

- [ ] Heat: put the line away, reach shade and observe recovery.
- [ ] Typhoon: identify fog/flood/hull danger and bail with the bucket at a rail.
- [ ] Leak: hammer the breach, then bucket existing water. Secure loose crates.
- [ ] Sharks: approach/aim within 2.5 m and land two deliberate spaced spear hits.
      Each shark in a pack has distinct hit/warning/cooldown feedback; ignored
      sharks bite, repelled sharks stop. Check Days 4/5 after typhoon introduction.
- [ ] Neutral hazard warnings remain readable during overlap; no dog interactions,
      bark, spotting cues or hidden balance assistance remain.
- [ ] Floodwater stays inside the hull at low/mid/high levels, responds to rocking,
      enters at active seams and clears while bailing. Check extreme wave heel.
- [ ] Rain stays outside roofs; wind and rain around moving/tilted geometry remain
      credible. Compare V camera comfort in clear weather and storms.

For a finding, record day, event combination, position, gear, warning, response,
time available and result. Difficulty alone is not proof of an impossible action.

## Campaign, economy and saves

For each of Days 1-5, record target/caught/delivered/shortfall/sold/cash/purchases
and retries with cause. Targets are 5/10/15/20/25; each day lasts 180 active seconds.

- [ ] Cheapest physical fish are reserved first; only surplus earns PHP 50/100/250.
      Below-target delivery continues with a lasting shortfall, not a forced retry.
- [ ] Prices and upgrade limits match [README](../README.md); purchases have effects.
- [ ] Fatal retry restores that dawn while retaining earlier history; Day 5
      settlement reaches the ending even with shortages. Continue cannot replay
      earlier completed days.
- [ ] Active-attempt Continue restores dawn without duplicating fish or money.
      SHOP keeps purchases and cannot resell a catch; WON remains completed.
- [ ] New Game requires its confirmation. Choose stage uses stock equipment,
      ends after one day and does not change the separate campaign save.

Report campaign survival and meeting all food targets as separate outcomes.
Keep broken isolated save fixtures and exact action sequences for diagnosis.

## Malitbog homecoming

- [ ] Watch one complete five-shot homecoming and skip another with Enter or click.
      Both reach the catch and surplus receipt without changing the settlement.
- [ ] Reconcile each species row with the receipt total and savings. Check a
      shortfall and a day with no surplus.
- [ ] Walk from the landing to the boathouse with the normal movement and look
      bindings. Check the shore, fence corners and posts for snagging or clipping.
- [ ] Open the shop with the interaction binding, buy an upgrade, and close it
      with Esc. Esc while walking opens pause. Save and return, then Continue at
      the landing and verify the upgrade.
- [ ] Cancel the moored-boat confirmation once, then confirm. The new day opens
      on its forecast. Check the shop's forecast button on another day.
- [ ] Verify the typhoon homecoming reaches the win screen on Day 5. A fatal
      attempt goes directly to Retry. A completed practice day returns to its
      practice ending after the receipt.
- [ ] Compare the bay directions from the deck and the shoreline. Watch the
      cinematic at full speed and record frame pacing and sense of place.

## Classroom readiness and findings

- [ ] Actual classroom launcher, audio/mute, fullscreen/resizing and common
      resolutions work. Record measured clear/rain/typhoon performance.
- [ ] Warnings, charge/tension bars, fish icons and steady-camera settings are
      readable. The team can explain real OOP examples and included notices.
- [ ] A fresh final ZIP extraction builds/launches when those checks are required.

For each issue: ID/severity, expected versus observed, reproduction steps,
day/save/seed if known, machine/display, capture path, smallest proposed fix and
retest result. Keep defects separate from tuning opinions and unchecked items open.

## Developer controls

The [manual developer-mode check](DEBUGGING.md#manual-acceptance-and-limitations) complements the normal-input checklist above.

## Settings and accessibility

Use isolated `--save-dir` and `--settings-dir` paths under `build/`.
Check title Options and pause Settings with mouse and Tab/arrows/Enter; verify gold
focus, Escape from bindings, Apply/Cancel and Reset. Try 960×540 and 4:3 with 120%
text. Let a display trial time out, confirm another, toggle F11, and restart to
verify both preference persistence and remembered window dimensions. Interrupt a
trial only in this disposable profile and verify safe startup recovery. Test Low,
Medium, High and Custom, restart for MSAA/texture changes, and inspect leaks,
flooding, bucket pours, storms and fishing alignment at 60°/100° FOV. Check rebinding
movement, mouse tools and shortcuts, rejected conflicts, hold/toggle work and brace,
M/V/menu synchronization, volume changes during active sounds, command-line mute,
reduced lightning, and warning readability with audio muted. Record actual physical
input and audible observations separately from instrumented GPU checks.
