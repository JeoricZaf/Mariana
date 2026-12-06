# Mariana
Java 17 + LibGDX desktop game. Read the code and tests; ask the owner when intent is unclear.
Use the words in `CONTEXT.md` when you talk to the owner and when you name things. If a word there is unclear or missing, ask the owner instead of inventing one.

- The whole game is first person. Every camera, cutscenes included, is the player character's own eyes, moving only as their body could; never a detached, orbiting or third-person shot.
- NPC mouths are never animated: no jaw movement on lines, no smile. Keep mouths at rest.
- Before reading story, cutscene, ashore, NPC, or progression code, run `python tools/story_brief.py` (supports `--day N [--lines]`, `--scene <id>`, `--ashore`, `--triggers`, `--json`) to inspect the live 5-day flow from `src/main/resources/story/day*.properties` and `DayConfig.java`.
- Test with `python tools/build.py --test`. Gradle `test` alone skips the suite.
- For visual, animation, or control changes, check the affected behavior in a representative rendered scene or playtest. Report any details or interactions you couldn't verify, including checks that timed out.
- **Low-cost visual verification:** Never open multiple raw screenshots or double-inspect screenshots already verified by a builder/QA agent. Run `python tools/inspect_shots.py <dir> --out build/<name>-sheet.png [--expect-dark <glob>=<max>] [--expect-lit <glob>=<min>] [--prev-dir <prev>] --fail-on-issues` first to check luminance/blank-frames/diffs at 0 tokens and pack all shots into 1 contact sheet. Only open the single packed sheet once numeric checks pass; coordinators read the 5-line summary instead of re-opening PNGs.
- Keep coordinator threads lean: run `/compact` every ~15–20 turns (especially after viewing images) and give cheap subagents exact numeric targets/coordinates/commands so they succeed on the first try.
- Don't overwrite the JAR of a running game.
- Commit or push only when asked. Never discard uncommitted work.
- Before pushing, use descriptive commit subjects and add a body when it can explain why the change was made.
- Commit subjects use Conventional Commits: `type(scope): subject`, with `type` one of `feat`, `fix`, `refactor`, `docs`, `test`, `build`, `chore`, `perf`, or `style`. Use `!` or a `BREAKING CHANGE:` footer for breaking changes. Keep the subject short, in lowercase imperative mood, with no full stop. Example: `feat(cutscenes): add guarded click-to-skip`.
- Gameplay and persistence live in the pure-Java model; render, input and HUD call into it.
- Logs, screenshots and reports go under `build/`. Don't add docs unless asked.
- Actively offload support, helper, grunt, and high-volume tasks to subagents running either GPT 6 Luna or Haiku 5.5 (both on medium effort).

## Assets
One path for every model and texture, on any machine or agent.

- Check source coverage with `python tools/asset_pipeline/pipeline.py validate` (omit the bundle argument). Every shipped model and texture must map to an editable recipe or a named `legacy-blocker` in `tools/asset_pipeline/asset-recipes.json`; do not label an asset recipe-backed until its declared source exists.
- Run the source coverage audit before cleaning build folders or pruning worktrees. Copy in-progress recipes and their dependencies into the canonical source tree first. Before pruning a worktree, check its uncommitted and unpublished recipe changes and preserve them in the checkout being kept.

- Source lives in `assets/source/<kind>/<slug>/`; runtime output lives in `src/main/resources/models/`. Never hand-edit runtime output: change the source, re-export.
- `<kind>/<slug>` = lowercase `a-z0-9-`. The folder's contract doc (`ASSET_CONTRACT.md`, `ASSETS.md`, `README.md`) is the law for that kind: read it first; a new kind gets one before any export.
- Export, validate and probe with `tools/asset_pipeline/pipeline.py` (or that kind's script it names). Pass `--blender` explicitly; don't assume one on PATH.
- Units are metres. Runtime axes: X right, Y up, -Z forward. Textures are PNG: `-color` sRGB, `-surface` and `-normal` linear (OpenGL +green).
- Every new third-party file gets a `PROVENANCE.md`/`SOURCES.md` entry with source URL and license. No license, no commit.
- Keep supplied originals byte-exact in `originals/`. `.g3db` goes through Git LFS; run `git lfs install` before cloning or committing.
- Done means: pipeline validate passes, `python tools/build.py --test` passes, and an in-game screenshot under `build/` shows the asset. Attach the screenshot path in your report.
- Scratch exports, renders and probes go under `build/`, never beside source.
- Only when retargeting or making character skeletal animation, read `tools/asset_pipeline/animation/README.md` first.

## Backlog
Known gaps. When work runs into one, stop and tell the owner before working around it.
