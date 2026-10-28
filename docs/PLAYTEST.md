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
- [ ] Recognize shoals without coaching; cast within 5 m, not beyond it.
      Left click and E both cast without a first-frame crash; repeated casts work.
- [ ] Looking does not cancel; Q, movement and tool switching do. Mackerel A/D
      stays in its challenge until released; W/S and Q can still cancel.
- [ ] Sprat: tap Space. Bream: release a held button, then hold to fill.
      Trevally: strike in the green zone.
- [ ] Sardine: ten fresh taps, not a held key. Anchovy: the displayed letter;
      a wrong letter fails. Mackerel: eight alternating A/D presses starting A.
- [ ] Snapper: four correctly timed beats; early/extra/missed beats fail without
      partial fish. Encounter and distinguish all seven species over several runs.
- [ ] Menus freeze challenges; a resume click/held key does not answer a prompt.
- [ ] Tutorial ends at the first catch or first minute of Day 1; F1 remains.
- [ ] Jump, Ctrl fast-fall, petting, rod variants and tool motion are understandable.

Record time to first catch, misunderstood prompts, missed cues and discomfort;
no owner-specified target time is assumed.

## Hazards

- [ ] Wind can remove each tool: slot blanks, use is blocked, recovery restores it.
- [ ] Wave: find the long gold raised-side rail zone and jump after landing at
      least ten times until level. Standing alone does not resolve it; creaking,
      upright view, visible boat tilt and the vertical capsize limit read clearly.
- [ ] Heat: put the line away, reach shade and observe recovery.
- [ ] Typhoon: identify fog/flood/hull danger and bail with the bucket at a rail.
- [ ] Leak: hammer the breach, then bucket existing water. Secure loose crates.
- [ ] Sharks: approach/aim within 2.5 m and land two deliberate spaced spear hits.
      Each shark in a pack has distinct hit/warning/cooldown feedback; ignored
      sharks bite, repelled sharks stop. Check Days 4/5 after typhoon introduction.
- [ ] Bantay alerts and weather cues remain readable during overlapping events.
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

## Classroom readiness and findings

- [ ] Actual classroom launcher, audio/mute, fullscreen/resizing and common
      resolutions work. Record measured clear/rain/typhoon performance.
- [ ] Warnings, letters, rhythm bars, fish icons and steady-camera settings are
      readable. The team can explain real OOP examples and included notices.
- [ ] A fresh final ZIP extraction builds/launches when those checks are required.

For each issue: ID/severity, expected versus observed, reproduction steps,
day/save/seed if known, machine/display, capture path, smallest proposed fix and
retest result. Keep defects separate from tuning opinions and unchecked items open.
