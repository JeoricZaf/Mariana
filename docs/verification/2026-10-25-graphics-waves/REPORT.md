# Boat rocking and ocean graphics — 25 October 2026

## Request and result

the project owner requested slow natural boat rocking that increases with stronger waves, and
higher storm peaks/troughs instead of a sped-up sea. All changes are graphical.
The existing stationary gameplay space, movement/collision, hazard responses,
casting/range checks, campaign, economy, and save schema 2 are unchanged.

- `render/OceanSwell.java` samples the same long swells used by `ocean.vert`.
  Wave periods stay approximately 8.7 and 7.1 seconds in both calm and rough seas.
  Roughness increases amplitude and adds a slightly steeper wave face.
- `WorldRenderer` eases sea strength toward weather/wave-event intensity, then
  samples across the boat footprint with a small phase lag to obtain heave,
  pitch, and roll. Boat, dog, crate, gear, deck markers/leaks and lamp share the
  pose. The renderer copies the gameplay camera and transforms only that copy.
  Held tools follow the rendered view; islands remain stationary.
- Near-hull attenuation keeps the deck readable while allowing larger offshore
  swells. Water normals follow the full height field. Spots, float and shark
  visuals follow sampled water height. Weather color still uses actual weather,
  separately from smoothed wave strength.
- The existing steady-camera option suppresses boat/camera motion while aboard.
  Cinematic views still show the boat rocking. Pausing freezes the visual phase
  and the wave-strength interpolation.
- `FifthTideGame` only passes the existing comfort preference through `SceneState`.
  No model source or authoritative input/camera calculation changed.

Java paths above are under `src/main/java/com/fifthtide/`.

## Actual verification

Platform: macOS ARM64, Apple M2 Pro OpenGL renderer, cached Temurin JDK 17,
Python 3.12. Commands used command-scoped JAVA_HOME/PATH for the local JDK.
No personal save was used. This folder records new checks, separately from
historical evidence.

1. `python3 tools/build.py --test`: 44 passed, 0 failed; Java/resources/JAR built.
   After separating the wave-strength uniform from weather color,
   `python3 tools/build.py` rebuilt the final JAR successfully.
2. `sh play.sh --smoke --screenshots ./build/graphics-waves-smoke --save-dir ./build/graphics-waves-save`:
   PASS, 685 frames, all five days through WON, all existing presentation checks,
   and correct 2880x1620 Retina world viewport. See `rendered-campaign-result.txt`.
   This uses scripted domain actions, not human input or balance evidence.
3. The attached temporary `WaveVisualCheck.java` ran 16 poses: calm exterior,
   storm exterior, storm aboard, and steady aboard at visual times 2/4/6/8.
   All assertions passed: source camera vectors/matrix unchanged, repeated frozen
   visual time produces identical boat pose, and steady aboard produces identity
   boat pose. See `render-pose-check.txt`. This harness is verification evidence,
   not part of the normal model suite or production launch.
4. Inspected calm/storm exterior and campaign typhoon captures: larger visible
   swells and consistent boat/deck attachment, without an observed shader or
   near-deck clipping failure in those views. The paired exterior images use
   the same camera and phase; the two onboard captures show different phases.

To repeat the pose check from the project root after building:

```sh
javac --release 17 -cp 'fifth-tide.jar:lib/*' -d build docs/verification/2026-10-25-graphics-waves/WaveVisualCheck.java
java -XstartOnFirstThread -cp 'build:fifth-tide.jar:lib/*' WaveVisualCheck
```

The command above is for macOS; omit `-XstartOnFirstThread` on other platforms
and use the platform classpath separator. It opens a real graphics window and
writes temporary captures under build. A graphics display is required.

## Remaining limits and next action

The pose checks establish rendered positions and isolation, not a measured
frame-rate result or a human assessment of animation comfort. Native fishing
and spear targeting with the new cosmetic motion, a human rough-weather session,
Windows/Linux graphics and classroom hardware remain unverified. The CPU/GPU
swell formulas are intentionally paired: keep their phases/amplitudes in sync.

Next action: play calm water and Day 5 normally, assess the rocking strength and
wave silhouettes over several cycles, and use V if a steady view is preferred.
The rebuilt root JAR is ready to launch. The continuation archive is regenerated
with `tools/package_codex.py`; build outputs and test saves remain excluded.
