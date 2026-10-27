# Wind graphics and displaced rod — 25 October 2026

## Request and findings

the project owner reported that the held fishing rod remained visible after wind displaced it,
requested stronger on-screen wind effects, and asked that clouds not speed up
in wind. The model already correctly disabled fishing until gear recovery.
The view incorrectly set rodVisible for every active-play frame, regardless
of gear availability. The sky shader also multiplied cloud drift by storm level.

## Changes

- `FifthTideGame`: held-rod visibility now requires available gear. Wind strength
  ramps with the existing warning severity and reaches full strength once gear
  is displaced. Curved, staggered gust/spray streaks and a faint edge wash make
  the strong wind visible across the screen, behind the HUD. Animation uses
  visual time, so pause/help freeze it.
- `render/WorldRenderer`: suppress the rod and its line whenever gear is loose,
  including a defensive check independent of rodVisible. The tool layer still
  renders recovery/work hands, petting, bucket and spear when the rod is absent.
- `shaders/sky.frag`: cloud drift remains a constant gentle (0.008,0.003) UV per
  second. Weather still changes cloud cover/color, without a speed multiplier.
- No changes to WindHazard timing, recovery, fishing availability, movement,
  campaign, economy or persistence.

Java paths are under `src/main/java/com/fifthtide/`; shaders are under
`src/main/resources/`.

## Actual verification

Platform: macOS ARM64, Apple M2 Pro OpenGL renderer, cached Temurin JDK 17.
No personal save or native desktop events were used.

1. `python3 tools/build.py --test`: **53 passed, 0 failed**; JAR rebuilt.
   See `model-tests.txt`.
2. `WindHudCheck.java` set up a real normal GameSession/FifthTideGame HUD with one
   existing WindHazard. The model drove warning, displacement and recovery:
   warning keeps the rod visible; displacement sets gear unavailable and hides
   the held rod; full wind streaks are visible; recovery restores the rod and
   clears event gusts. Assertions passed, and warning/displaced/recovered captures
   were visually inspected. See `render-result.txt` and the PNGs.
3. The modified sky shader compiled during the real rendered check. Source
   inspection confirms no storm/wind factor in cloudUV's time offset. No cloud
   time-lapse or manual wind-response gameplay was recorded.
4. `python3 tools/package_codex.py --output ./build/Fifth_Tide_Wind_Graphics.zip`
   regenerates the continuation archive and checks integrity, inventory and
   manifest hashes. Build outputs/test saves stay excluded.

The harness injects the existing wind hazard through test-only reflection, then
uses domain ticks and recoverGear; it does not alter production hazard rules.
To repeat on macOS from the project root after building:

```sh
javac --release 17 -cp 'fifth-tide.jar:lib/*' -d build/wind-graphics-check docs/verification/2026-10-25-wind-graphics/WindHudCheck.java
java -XstartOnFirstThread -cp 'fifth-tide.jar:build/wind-graphics-check:lib/*' com.fifthtide.model.WindHudCheck
```

A graphics display is required; other platforms use their own classpath
separator and omit the macOS first-thread flag.

## Remaining checks and next action

Native hold-E recovery, human visibility/comfort during a typhoon, other OS
renderers and classroom performance remain unverified by this task. The full
rendered smoke campaign was not rerun for these presentation-only changes.
Next: relaunch and encounter strong wind; the held rod should disappear until
recovered while gusts cross the view and clouds keep their normal pace.

Verified JAR SHA-256: `56fdef746edf6fcb89cb3529ec0fc56eab622ddc0d5a7039a0bec9daac53c8da`.
