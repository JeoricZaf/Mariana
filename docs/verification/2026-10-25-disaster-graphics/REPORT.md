# Disaster graphics and readable danger — 25 October 2026

## Request and findings

the project owner requested obvious graphical feedback for each disaster, specifically red side
gradients for heatstroke, water rising across the whole deck to the top during
sinking, a visibly tilted boat during wave danger, and stronger rocking in strong
waves. This continuation changes presentation only.

The existing flood mesh covered just a central rectangle and side passages, with
only 0.12 m of rising translation. The wave hazard only applied a small view-axis
camera roll; ambient boat banking did not include the hazard's signed tilt.
Heat feedback used narrow stacked rectangles rather than a broad smooth gradient.

## Changes

- `ui/GameHud`: reusable horizontal vertex-color gradients, with no per-frame
  texture creation. Heat now fades from deep red at the sides toward a clear
  center, widening/intensifying with actual heat exposure and pulsing gently at
  high heat. Active heatwaves have a visible warning floor.
- `FifthTideGame`: screen cues for every hazard type: existing wind streaks and
  typhoon rain, wave-side gold tint, leak spray at the bottom, pulsing amber crate
  corners and shark danger edges. Existing contextual prompts remain in front.
  Leak/shark strength is copied into SceneState from read-only hazard views.
- `render/WorldRenderer`: the full deck-shaped flood surface now includes the
  pointed bow, stern and cabin footprint. The surface rises from y=1.015 to
  y=2.035 at full flooding (deck about y=1, rails y=1.95), with small slosh, animated
  ripples, stronger blue coverage and a readable sheen in dark weather. Bailing
  lowers/removes the same surface via the existing normalized flood value.
- The boat and attached props now bank with signed model tilt, smoothly toward a
  26-degree hazard heel. Banking is away from the marked counterweight side;
  combined ambient/hazard roll is bounded to 32 degrees. The earlier separate
  input-camera roll was removed; the render-camera copy carries the motion.
- Roughness and active strong-wave warnings amplify slow roll, pitch and heave.
  Wave periods and the recently fixed constant cloud speed are unchanged.
- V suppresses ambient rocking and holds the horizon level while hazard banking
  remains visible in the deck/boat. It no longer hides the hazard's visual tilt.

Java paths are under `src/main/java/com/fifthtide/`. No model, movement,
collision, aiming/range, hazard thresholds/responses, balance, economy, campaign
or save-schema implementation was changed by this task. The flood surface and
boat banking are bounded stylized effects, not a nautical physics simulation.

## Actual verification

Platform: macOS ARM64, Apple M2 Pro OpenGL renderer, cached Temurin JDK 17.
The user's already-running game and its save were not closed or replaced.
Graphical checks used separate windows and isolated build save paths.

- `python3 tools/build.py --test`: **55 passed, 0 failed**; final JAR rebuilt.
  These are current suite results, including other ongoing project work.
  See `model-tests.txt`.
- `DisasterHudCheck.java`: real FifthTideGame/GameSession HUD scenarios for heat,
  15/55/99 percent flood, wave banking on both sides, steady-camera banking,
  leak, crate, shark, typhoon and bailing. Test-only reflection sets up hazards;
  ordinary domain ticks drive their snapshots. Assertions verify rising water,
  near-full water reaching the rails, bank strength/sign, steady horizon and
  bailing clearing visible flood state. Captures are inspected for visual output.
  See `render-result.txt` and representative PNGs.
- `SwellMotionCheck.java`: 600 rendered frames over ten visual seconds per
  condition, comparing calm water with strong waves. Measured maximum absolute
  roll 0.66 versus 10.00 degrees; heave 0.049 versus 0.408 m. Source camera
  position/direction/up/matrix remain unchanged by rendering. Repeated frozen
  visual time produces the same boat pose. See `swell-result.txt`.
- `python3 tools/package_codex.py --output ./build/Fifth_Tide_Disaster_Graphics.zip`
  packages the continuation with manifest hashes, inventory and ZIP integrity
  checks. Build outputs and test saves remain excluded; historical logs remain.

To repeat graphical checks from the project root after building, on macOS:

```sh
javac --release 17 -cp 'fifth-tide.jar:lib/*' -d build/disaster-graphics-check docs/verification/2026-10-25-disaster-graphics/DisasterHudCheck.java docs/verification/2026-10-25-disaster-graphics/SwellMotionCheck.java
java -XstartOnFirstThread -cp 'fifth-tide.jar:build/disaster-graphics-check:lib/*' com.fifthtide.model.DisasterHudCheck
java -XstartOnFirstThread -cp 'fifth-tide.jar:build/disaster-graphics-check:lib/*' SwellMotionCheck
```

A graphics display is required. These are scripted graphics checks, not native
input, human balancing/comfort evidence or an FPS benchmark. Other platforms
use their classpath separator and omit the macOS first-thread flag.

## Remaining checks and next action

A human hazard-response session, simultaneous severe flooding/wave hazards,
all camera angles, Windows/Linux graphics and classroom performance remain
unverified here. The full scripted campaign was not rerun for this visual-only
change. The previous game process uses the JAR it loaded at launch: relaunch
when ready, then check heat, bailing and counterbalancing during normal play.

JAR SHA-256 at verification: `aa18f9592bf0d053e1414e045ae4ec0a5345209a66a8d9b75064f9a92137f01a`.
