# Fishing rod tension animation — 25 October 2026

## Requested change

the project owner requested a fishing-rod tension animation while catching a fish. This change
only animates presentation; it adds no tension meter or gameplay rule.

## Implementation

- `SceneState` carries whether a fish is on the line, a cosmetic fish-size tier,
  and bream reel effort. `FifthTideGame.updateScene` copies these read-only values
  from the existing fishing snapshot. Size tiers use sale rarity, so added fish
  species do not accidentally select nonexistent rod variants.
- `WorldRenderer` bends the rod progressively from its rigid grip to its tip.
  Twelve tapered shaft sections make a continuous arc; guides bend with the
  shaft. Cached rest vertices and normals are deformed together; no rod model is
  rebuilt each frame. All three rod upgrade appearances retain their materials.
- Fish pull applies small irregular pulses and side motion. The fisher lifts
  against the pull. Larger fish and reel effort increase the visible load.
- The fishing line follows the deformed tip. Its small waiting sag tightens under
  load. A successful catch uses the existing reel-kick animation for lift and
  spring-back; cancellation/timeout smoothly unloads the rod.
- Motion follows visual time and freezes during pause/help. The gameplay camera,
  cast position, controls, challenge timing/rewards and saves are not modified.

Java paths are under `src/main/java/com/fifthtide/`.

## Verification performed

Platform: macOS ARM64, Apple M2 Pro OpenGL renderer, cached Temurin JDK 17.
No personal save or native desktop input was used.

The first full build encountered concurrent, unfinished seven-species changes
in another active chat: FishingView's constructor and enum switches were in
transition. Those edits were preserved. Renderer compilation and testing were
then isolated from that in-progress model/HUD work:

```sh
javac --release 17 -cp 'fifth-tide.jar:lib/*' -d build/rod-tension-check src/main/java/com/fifthtide/render/SceneState.java src/main/java/com/fifthtide/render/OceanSwell.java src/main/java/com/fifthtide/render/WorldRenderer.java
javac --release 17 -cp 'build/rod-tension-check:fifth-tide.jar:lib/*' -d build/rod-tension-check docs/verification/2026-10-25-rod-tension/RodTensionCheck.java
java -XstartOnFirstThread -cp 'build/rod-tension-check:fifth-tide.jar:lib/*' RodTensionCheck
```

The final renderer compiled and the 540-frame graphical harness passed across
all three rod levels: waiting, tension, landing and relaxation. Assertions check
visible shaft displacement under load, relaxation after release, finite mesh
positions/normals, unchanged source-camera position/direction and stable rod
pose at frozen visual time. See `render-result.txt`. Captures were inspected:
shaft bends visibly, the grip stays rigid and the line follows its moving tip.

The harness is verification evidence, not normal launch code. Its snapshots
set presentation state directly; they do not establish native fishing input,
human timing/comfort, or a performance measurement. Other OS graphics have not
been tested here.

## Integrated verification

After the concurrent source became compilable, the canonical
`python3 tools/build.py --test` succeeded: **53 passed, 0 failed**, with the rod
animation and concurrent seven-fish changes together. See `model-tests.txt`.
These tests include the other chat's expanded fish tests; this graphics task
has not changed the model tests or game rules.

`RodHudCheck.java` then ran the rebuilt root JAR (first on its classpath) through
the real FifthTideGame HUD. A seeded bream bite drove the presentation mapping
and produced a 0.51 rod bend; cancellation returned the rod toward rest. See
`hud-result.txt`, `live-challenge-tension.png` and `live-cancel-relaxed.png`.
This confirms the model-to-scene-to-renderer path in addition to the earlier
all-three-rods renderer harness. It does not simulate native fishing controls.

```sh
javac --release 17 -cp 'fifth-tide.jar:lib/*' -d build/rod-tension-check docs/verification/2026-10-25-rod-tension/RodHudCheck.java
java -XstartOnFirstThread -cp 'fifth-tide.jar:build/rod-tension-check:lib/*' RodHudCheck
```

The root JAR was rebuilt and the continuation archive regenerated with
`python3 tools/package_codex.py --output ./build/Fifth_Tide_Rod_Tension.zip`.
The packager checks inventory, ZIP integrity and every manifest-listed hash.
Historical evidence is preserved; build outputs/test saves remain excluded.

Remaining checks: a human catch to judge the animation strength and comfort,
other OS graphics, and classroom performance. No new native-input check or
full rendered campaign was run by this graphics task. Next: relaunch the game
and catch a fish to see the loaded rod, taut line and spring-back.

JAR SHA-256 at integrated HUD check: `9538140734ca3962b195af5351d90e5a7efb0ec6c4301fcca77d46e96f569bca`.
