# Heat-effect recheck — 25 October 2026

## Reported problem and actual cause

the project owner reported that heatstroke's side effect was not showing. Inspection found the
open game process started at 23:11, before the disaster-effects JAR was built at
23:26. Java had already loaded the previous FifthTideGame/GameHud classes.
Replacing the JAR on disk does not reload an existing game process. No additional
render-code change was needed to make the current red gradients work.

## Fresh verification

Platform: macOS ARM64, Apple M2 Pro OpenGL renderer, cached Temurin JDK 17.
The root JAR was first on the graphical-check classpath.

- `HeatLifecycleCheck.java` uses a real GameSession/FifthTideGame HUD. Test-only
  reflection inserts the existing HeatwaveHazard, then ordinary domain ticks
  build exposure naturally. Unlike the preceding high-heat fixture, it does not
  assign a heat value. Rendered and inspected: no heat, heatwave onset at 0%,
  30%, 70%, 90%, then cooling to 0% in shade after the heatwave ends.
- Assertions confirm model-to-scene heat mapping, the active onset warning,
  continued play during the test, and clearing of the heat effect after cooling.
  All passed. See `heat-lifecycle-result.txt` and representative PNGs.
- Reran the prior `DisasterHudCheck` from the current JAR: heat, low/mid/full
  flooding, both wave-bank directions, steady-camera banking, leak, crate, shark,
  typhoon and bailing passed. See `disaster-recheck.txt`.
- Native CUA inspection found the user's old window on the Day 3 heat-failure
  retry screen. With no active attempt left to lose, closed it normally to save
  its checkpoint, then reopened the existing app wrapper against the current JAR.
  Verified the new title screen offers Continue / Day 3. A before/after checkpoint
  comparison confirmed day, completed family history and coins stayed identical.
  The private test backup remains under build and is excluded from the package.

No production source, model rule or personal save content was edited for this
recheck. The model suite was not rerun without a code change; the previous
55-pass result remains the prior build's test evidence.

To repeat the natural heat check on macOS from the project root:

```sh
javac --release 17 -cp 'fifth-tide.jar:lib/*' -d build/heat-effect-recheck docs/verification/2026-10-25-heat-recheck/HeatLifecycleCheck.java
java -XstartOnFirstThread -cp 'fifth-tide.jar:build/heat-effect-recheck:lib/*' com.fifthtide.model.HeatLifecycleCheck
```

A graphics display is required. These are scripted graphics/domain checks,
not a native-control human playthrough or a performance benchmark.

## Result and next action

The latest build is now running, with the Day 3 checkpoint available. The red
side gradient appears from heatwave onset, strengthens with accumulated heat,
and clears after recovery. Next: Continue Day 3 and check it during normal play.
After future builds, close and reopen the game before judging new effects;
coordinate this around any active attempt because active saves restore dawn.

Verified JAR SHA-256: `aa18f9592bf0d053e1414e045ae4ec0a5345209a66a8d9b75064f9a92137f01a`.
