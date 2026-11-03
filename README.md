# Fifth Tide

Fifth Tide is a Java/LibGDX first-person fishing game and OOP class project set in the Philippines.

## Start the game

For development on Windows, double-click `play.bat` to build and start the current source with an isolated playtest save. Install a Java 17+ JDK and Python 3.9+ first.

Open **Options** on the title screen or **Settings** while paused. F1 also opens settings.
Use mouse buttons, or Tab/arrow keys and Enter; Escape cancels. Changes stay pending
until **Apply**. Display changes require **Keep display** within 15 seconds or revert.
Preferences survive restart separately from the voyage. M, V and F11 share the same
mute, steady-camera and display settings (and can be rebound).

Graphics, sound, mouse bindings and comfort controls are available. Anti-aliasing
and texture quality are marked **\*** and require a relaunch. The default High preset
preserves the existing appearance, including Normal ocean mesh detail and 4x MSAA.
See [settings details and presets](docs/DEVELOPMENT.md#settings) for hardware limits,
preference storage, graphics controls and isolated verification.

For a downloaded CI distribution, keep `fifth-tide.jar` beside `lib/` and run `play.bat` on Windows or `sh play.sh` on macOS or Linux.
A desktop display and compatible Vulkan loader/device/driver are required; Java is
not bundled. Vulkan is the sole renderer for the launchers, direct JAR and Gradle.
`--renderer=vulkan` remains accepted for scripts; `--renderer=opengl` fails before
window creation. There is no graphics fallback. See [Vulkan requirements and known
hardware limitations](docs/VULKAN_BACKEND.md), including unresolved device loss
and laptop/OS hangs. Manual playtesting remains separate from CPU checks.

## Build and test

From the repository root, install a Java 17+ JDK and Python 3.9+, then run:

```sh
python tools/build.py --test
```

Use `python3` where appropriate. This builds under `build/dev/` and runs the custom test suite without changing the root JAR. The build uses bundled libraries and needs no network. Gradle is optional; `gradle verifyGame` or `gradle check` runs the suite, but `gradle test` alone does not.

## Repository map

- `src/main/java/com/fifthtide/` — application and desktop launcher; `model/` holds game rules and persistence, `input/` handles input, `render/` draws the world, and `ui/` contains the HUD.
- `src/main/resources/` — audio, fonts, and shaders.
- `src/test/` — model and rendering checks.
- `tools/` — build, packaging, dependency, and verification scripts.
- `lib/` — bundled runtime and build dependencies; see [DEPENDENCIES.json](DEPENDENCIES.json).
- `docs/` — development guidance, backlog, playtesting, and project references.

## Developer workflow

1. Read [Development](docs/DEVELOPMENT.md) for architecture, contracts, and verification guidance. Coding agents should start with [AGENTS.md](AGENTS.md).
2. Keep gameplay and persistence logic in the model; input, rendering, and the HUD should use the appropriate domain operations and views. Add regression coverage for changed rules or bugs.
3. Run `python tools/build.py --test` for game changes. Use the [playtest checklist](docs/PLAYTEST.md) for behavior requiring human observation; automated smoke checks do not establish normal-input behavior or game balance.
4. After each source change, double-click `play.bat` on Windows. On macOS or Linux, run:

   ```sh
   python tools/playtest.py
   ```

   The command keeps a separate save in `build/playtest-save/` and leaves the root JAR untouched. Close the game before running it again to continue that playtest save. The normal launchers use `~/.fifth-tide/save.properties` by default; preserve [save compatibility](docs/DEVELOPMENT.md#save-compatibility) when changing persistence.

GitHub Actions runs the checks on pushes and pull requests. Download the developer ZIP from a successful run's **Artifacts** section; it contains a freshly built JAR and `lib/`.

Documentation-only changes do not require rebuilding the JAR. See the development guide for hygiene checks and packaging.

## Shared code graph

The repository includes a shared Graphify code graph. To query or refresh it on a new device, run `python tools/graphify.py setup` once, then use `python tools/graphify.py query "your question"`. Setup requires Python 3.10+ and internet access; see the [Graphify workflow](docs/DEVELOPMENT.md#shared-code-graph) for details.

## Further documentation

- [Backlog](docs/BACKLOG.md) and [verification evidence](docs/VERIFICATION.md)
- [OOP guide](docs/OOP_GUIDE.md) and [proposal alignment](docs/PROPOSAL_ALIGNMENT.md)
- [Third-party notices](THIRD_PARTY_NOTICES.md) and [Alegreya font license](src/main/resources/assets/ALEGREYA_LICENSE.txt)

Developer diagnostics: [Developer mode](docs/DEBUGGING.md) (isolated builds, scripts and evidence).
