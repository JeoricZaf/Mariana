# Mariana

A Java/LibGDX first-person fishing game set in the Philippines.

## Play

Install a Java 17+ JDK and Python 3.9+. On Windows double-click `play.bat`; elsewhere run `python tools/playtest.py`. This builds the current source and runs it with a separate save in `build/playtest-save/`.

Install Git LFS before cloning so the checkout includes the game assets. If you already cloned, run `git lfs pull`.

Standalone packages ship `mariana.jar` beside `lib/`. Use the launchers included in the ZIP. To use `sh play.sh` from a source checkout, first run `python tools/build.py --root`.

Requires a desktop display with OpenGL 4.3 compute shader support (the spectral ocean). macOS OpenGL (maximum 4.1) cannot run it.

## Settings

Options (title screen), Settings (pause) or F1 opens the menu. Mouse, or Tab/arrows and Enter; Escape cancels. Changes apply on **Apply**; display changes revert unless **Keep display** is chosen within 15 seconds. Anti-aliasing and texture quality (marked **\***) need a relaunch. Default graphics preset is High. V and F11 toggle steady camera and fullscreen; all bindings can be changed. Mute is in Settings (or pass `--mute`).

Preferences are stored in `settings.properties` beside the save file, separate from the campaign.

Press K in-game to toggle the FPS HUD.

## Build, test, package

```sh
python tools/build.py --test
python tools/build.py --root
python tools/package_dev.py --output build/Mariana_Developer.zip
```

See [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) for details and save compatibility, [docs/ASSET_PIPELINE.md](docs/ASSET_PIPELINE.md) for assets, and [AGENTS.md](AGENTS.md) for coding agents. GitHub Actions runs `build.py --test` on pull requests and publishes a Windows playtest ZIP from `main`.

Licences: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
