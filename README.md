# Fifth Tide

Fifth Tide is a Java/LibGDX first-person fishing game and OOP class project set in the Philippines.

## Start the game

Install Java 17 or newer and keep `fifth-tide.jar` beside the `lib/` folder.
On Windows, run `play.bat`; on macOS or Linux, run `sh play.sh`.
A desktop display with OpenGL 4.3 compute shader support is required for the spectral
ocean; Java is not bundled. This backend is verified on the available Intel Arc
Windows device. macOS OpenGL (maximum 4.1) cannot run this backend.

## Build and test

From the repository root, install a Java 17+ JDK and Python 3.9+, then run:

```sh
python tools/build.py --test
```

Use `python3` where appropriate. The build uses bundled libraries and does not require a network connection. It rebuilds the root JAR and runs the custom test suite. Gradle is optional; `gradle verifyGame` or `gradle check` runs the suite, but `gradle test` alone does not.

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
4. For manual testing, use an isolated save rather than a personal campaign:

   ```sh
   sh play.sh --save-dir ./build/dev-save --screenshots ./build/dev-captures
   ```

   On Windows, use `play.bat` with the same arguments. The default save is `~/.fifth-tide/save.properties`; preserve [save compatibility](docs/DEVELOPMENT.md#save-compatibility) when changing persistence.

Documentation-only changes do not require rebuilding the JAR. See the development guide for hygiene checks and packaging.

## Shared code graph

The repository includes a shared Graphify code graph. To query or refresh it on a new device, run `python tools/graphify.py setup` once, then use `python tools/graphify.py query "your question"`. Setup requires Python 3.10+ and internet access; see the [Graphify workflow](docs/DEVELOPMENT.md#shared-code-graph) for details.

## Further documentation

- [Backlog](docs/BACKLOG.md) and [verification evidence](docs/VERIFICATION.md)
- [OOP guide](docs/OOP_GUIDE.md) and [proposal alignment](docs/PROPOSAL_ALIGNMENT.md)
- [Third-party notices](THIRD_PARTY_NOTICES.md) and [font license](src/main/resources/assets/FONT_LICENSE.txt)

Developer diagnostics: [Developer mode](docs/DEBUGGING.md) (isolated builds, scripts and evidence).
