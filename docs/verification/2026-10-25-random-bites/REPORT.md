# Random bite timing and waiting HUD — 25 October 2026

## Request and implementation

the project owner requested removal of the rising waiting bar and an unpredictable bite delay,
with a possible instant bite and a maximum of ten seconds. This explicitly
changes fishing timing in addition to the HUD; the preceding boat-motion work
was graphical only.

- `model/Ocean.java`: sample a fresh uniform random delay in [0,10) seconds per
  stock-rod cast, replacing the previous narrow 1.1–2.1 second base range and
  species multiplier. Retain rod upgrade benefits: maximum 8.6 / 7.2 seconds.
  The seeded random stream still provides deterministic dawn retries.
- `model/GameSession.java`: a zero-delay cast enters STRIKE immediately, preserving
  the full species challenge window. Progress division is guarded for zero.
- `FifthTideGame.java`: WAITING has instructions but no countdown/progress bar.
  The challenge deadline, bream hold meter and trevally timing band still appear
  after a bite. Fish are awarded only after successfully completing a challenge.
- `GameSessionTests.java`: cover fresh varied draws, bounds, near-zero/near-ten
  samples, seeded repeatability, upgraded rod benefit and an exact zero-delay
  cast through a successful catch. Timeout tests now await the bite rather than
  assuming a short wait.

The initial test run found two fixtures assuming the previous quick waits would
feed every family target during an automated campaign. The longer waits caused
real shortfalls. Those campaign/victory-save tests now verify exact physical
fish deliveries, truthful settlement success and preserved family history,
including shortfalls, consistent with the existing progression contract.
No target, day length, economy, challenge, hazard or save-schema change was made.

Paths are under `src/main/java/com/fifthtide/` unless otherwise specified;
tests are under `src/test/java/com/fifthtide/model/`.

## Actual verification

Platform: macOS ARM64, Apple M2 Pro OpenGL renderer, cached Temurin JDK 17.
Commands used command-scoped JAVA_HOME/PATH. No personal save was used.

- `python3 tools/build.py --test`: **45 passed, 0 failed**, final JAR rebuilt.
  See `model-tests.txt`. The campaign tests exercise five-day model progression
  and save restoration; they are not human balance evidence.
- `FishingHudCheck.java`, included as a temporary verification harness, rendered
  the real FifthTideGame HUD with a seeded normal session. It captured WAITING,
  advanced the model until the bite (another approximately 8.52 seconds), and
  captured the bream challenge. See `hud-check.txt` and the two PNGs.
  Visual inspection confirmed no waiting bar, with the bream reel meter and
  deadline bar still visible after the bite.
- Repackaged via `python3 tools/package_codex.py --output ./build/Fifth_Tide_Random_Bites.zip`,
  which validates archive integrity, inventory and manifest hashes.

To repeat the graphical check from the root after building, on macOS:

```sh
javac --release 17 -cp 'fifth-tide.jar:lib/*' -d build/random-bite-check docs/verification/2026-10-25-random-bites/FishingHudCheck.java
java -XstartOnFirstThread -cp 'build/random-bite-check:fifth-tide.jar:lib/*' FishingHudCheck
```

The harness uses temporary reflection to set up a real session without sending
native desktop inputs. It is evidence, not part of the normal launch or suite.
It writes captures and an isolated save under build. A graphics display is required.

## Limits and next action

The full rendered `--smoke` campaign, native fishing input, target-hardware
performance and other OS graphics were not rerun for this change. Prior graphics
reports describe their own earlier JARs. Save schema remains 2, with active-attempt
dawn restoration; completed sales and family deliveries are not repriced.

Longer average waits reduce fish available in the existing 180-second days.
Family shortfalls continue normally. Next: relaunch and fish several shoals to
assess the random pacing and bite cue; human quota/balance assessment remains open.
