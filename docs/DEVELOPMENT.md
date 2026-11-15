# Development

Requires a Java 17+ JDK and Python 3.9+ (use `python3` where that is the command). Java is not bundled. Keep `lib/` intact; pinned versions and checksums are in `DEPENDENCIES.json`. The build needs no network.

## Build and test

```sh
python tools/build.py --test                  # compile and run the custom suite under build/dev/; root JAR untouched
python tools/build.py --test --output-dir D   # same, under directory D
python tools/build.py --root                  # rebuild the root mariana.jar (tracked); close any running game first
```

Gradle is optional. `gradle verifyGame` or `gradle check` runs the custom suite; `gradle test` alone does not.

Tooling checks (CI runs these plus the build above):

```sh
python -m unittest discover -s tools -p "test_graphify.py"
python -m unittest discover -s tools -p "test_boat_materials.py"
python -m unittest discover -s tools -p "test_build_workflow.py"
python -m unittest discover -s tools/asset_pipeline -p "test_*.py"
```

`tools/test_agent.py` and `tools/test_debug_mode.py` need an OpenGL 4.3 display and a prepared isolated build; they are not in CI.

GPU fixtures (`*GpuChecks`, `*RenderChecks` under `src/test/java/com/mariana/`) run after a build, with a hidden OpenGL 4.3 window. Windows classpath uses `;`, Unix `:`:

```powershell
java -ea -cp 'build/dev/build/test-classes;build/dev/mariana.jar;lib/*' com.mariana.render.WaterRenderChecks
```

## Run

```sh
python tools/playtest.py      # builds a disposable JAR and runs it; or double-click play.bat on Windows
```

This uses `build/playtest-save/` and `build/playtest-settings/`. Close one playtest before starting another. Launchers run `java -Xmx3G`: the village map needs a heap above the JVM default.

Options: `--save-dir <dir>` (save as `<dir>/save.properties`), `--settings-dir <dir>`, `--size WxH`, `--mute`, `--smoke`, `--screenshots <dir>`. `--smoke` stores saves under the screenshot directory regardless of `--save-dir`.

## Package

```sh
python tools/build.py --root
python tools/package_dev.py --output build/Mariana_Developer.zip
```

`package_dev.py` zips source, `lib/`, resources, docs and the root JAR (or `--jar <path>`); it fails if the JAR is missing. The default output is `../output/Mariana_Developer.zip`. `tools/package.py` is the game-only exporter. Documentation-only changes do not need a rebuild.

## Save compatibility

Campaign save: `~/.fifth-tide/save.properties`, schema `2` (`schema=2`; schema 1 is rejected). Preferences: `settings.properties` beside the save file (`~/.fifth-tide/settings.properties` by default); a one-time import reads the legacy LibGDX preferences `fifth-tide-settings` for the default profile when the new file is absent. Do not rename these paths.

`economy` metadata decides how completed sales are read:

| `economy` | Completed-sale value |
| --- | --- |
| absent / 1 | PHP 100 per sold fish |
| 2 | PHP 100 / 200 / 500 (common / uncommon / rare) |
| 3 (current) | PHP 50 / 100 / 250 |

- Loading must not reprice a completed sale, resell a loaded catch, or charge/refund a purchase again. Keep recorded targets, deliveries, shortfalls, earnings and upgrades. Do not relax validation to load a bad save.
- Family targets: new records use `DayConfig` targets; `FamilyDay` also accepts historical `day * 10` targets. Mixed histories are valid.
- Persisted fish species names stay valid; new species are appended only. Older binaries may reject newer species, targets or economy 3.
- STORY/PLAYING/FAILED and unsettled sunset restore that day's dawn. SHOP resumes at the landing with settlement and purchases kept. WON keeps the ending.
- Keep explicit compatibility tests with any persistence change.
