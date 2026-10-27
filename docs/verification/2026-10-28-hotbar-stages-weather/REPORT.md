# Hotbar, stage selection and weather update

28 October 2026. Windows, Java 17, Intel HD Graphics 630, 1280 x 720 OpenGL.

## Implemented

- Hotbar: 1 rod, 2 bucket, 3 hammer, 4 spear; mouse wheel cycles. Left click uses the selected tool; hold for bailing/repairs. E remains for petting/recovering gear; Q reels in. Space jumps and cancels fishing. Mackerel and anchovy keep their distinct letter challenges.
- Choose stage opens any of five days with stock gear in a separate practice session. Practice ends after that day, cannot save, and restores the campaign session on exit.
- Waves give a 3.5-second warning and substantially longer recovery time. Standing on the indicated raised side slows roll; six or more deliberate grounded jumps reduce tilt and level the boat. Holding Space does not repeat jumps. Full normalized tilt maps to a 45-degree capsize limit. Wood creaking rises with tilt.
- Sharks scale to 2.3 times the previous size; their fins reach the railing.
- Typhoon fog affects the sky, ocean and models, and reduces distant shoal sparkles. Fog applies on Day 5 and during active typhoon hazards.

## Checks actually run

- Canonical Python build and custom Java model suite: **56 passed, 0 failed**. Includes same-side jump recovery, repeat suppression, no passive recovery, late recovery, capsize threshold, stage bounds, practice settlement and refusal to save.
- Full rendered scripted campaign: all five days completed, viewport passed; seven fish challenges/catches and shark/spear, weather, upgrades and ending coverage passed. This uses domain actions, not native input.
- Standalone OpenGL fixture rendered rod, bucket, hammer, spear, large shark and fog. Ocean/sky/default model shaders compiled and rendered successfully.
- Actual FifthTideGame UI fixture rendered title, all stage buttons, Day 5 story and bucket/hotbar/fog gameplay. It verified that practice checkpoints created no file, original campaign save bytes stayed identical, and the same campaign object returned on leaving practice. Source: MainUiCheck.java. Screenshot evidence accompanies this report.
- Wood-creak WAV validated as mono 22050 Hz, 3.6 seconds, without clipping. Audio service compiled; mute and pause behavior reviewed.
- Git whitespace check passed after preserving the repository's LF line endings.

## Limits

Native Windows screen capture repeatedly timed out, so real keyboard/mouse actions were not verified. The UI fixture calls production menu actions and supplies controlled input state. No human balance, comfort, creak loudness or storm performance claim is made. Play a selected Day 2/5 next to assess jump urgency, tool feel and fog visibility.
