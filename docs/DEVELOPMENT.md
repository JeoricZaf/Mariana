# Development

Requires a Java 17+ JDK and Python 3.9+ to play, 3.12+ to run the checks (use `python3` where that is the command). Java is not bundled. Keep `lib/` intact; pinned versions and checksums are in `DEPENDENCIES.json`. The build needs no network.

## Build and test

```sh
python tools/build.py --test                  # every check CI runs, under build/dev/; root JAR untouched
python tools/build.py --test --output-dir D   # same, under directory D
python tools/build.py --root                  # build the local mariana.jar
```

Gradle is optional and runs only the Java suite: `gradle verifyGame` or `gradle check`, not `gradle test`.

GPU fixtures (`*GpuChecks`, `*RenderChecks` under `src/test/java/com/mariana/`) run after a build, with a hidden OpenGL 4.3 window. Windows classpath uses `;`, Unix `:`:

```powershell
java -ea -cp 'build/dev/build/test-classes;build/dev/mariana.jar;lib/*' com.mariana.render.WaterRenderChecks
```

## Run

```sh
python tools/playtest.py      # builds a disposable JAR and runs it; or double-click play.bat on Windows
```

This uses `build/playtest-save/` and `build/playtest-settings/`. Close one playtest before starting another. Launchers run `java -Xmx3G`: the village map needs a heap above the JVM default.

Options forwarded to the game: `--save-dir <dir>` (save as `<dir>/save.properties`), `--settings-dir <dir>`, `--size WxH`, `--mute`. `playtest.py` always enables `--cheats`; `--smoke` and `--screenshots <dir>` cannot combine with `--cheats` and require running `mariana.jar` directly (`--smoke` stores saves under the screenshot directory regardless of `--save-dir`).

## Package

```sh
python tools/build.py --root
python tools/package_dev.py --output build/Mariana_Developer.zip
```

`tools/package_dev.py --help` lists its options. `tools/package.py` packages the root JAR, source, docs, and libraries into `../output/Mariana_Java_Game.zip` (no CLI flags). Documentation-only changes do not need a rebuild.

## Save compatibility

Campaign save: `~/.fifth-tide/save.properties`, schema `2` (`schema=2`; schema 1 is rejected). Preferences: `settings.properties` beside the save file (`~/.fifth-tide/settings.properties` by default); a one-time import reads the legacy LibGDX preferences `fifth-tide-settings` for the default profile when the new file is absent. Do not rename these paths.

Each save records its `economy` version, and completed sales keep the prices of that version (`CURRENT_ECONOMY` in `GameSession`).

- Loading must not reprice a completed sale, resell a loaded catch, or charge/refund a purchase again. Keep recorded targets, deliveries, shortfalls, earnings and upgrades. Do not relax validation to load a bad save.
- Persisted fish species names stay valid; new species are appended only. Older binaries may reject newer saves.
- Keep explicit compatibility tests with any persistence change.
