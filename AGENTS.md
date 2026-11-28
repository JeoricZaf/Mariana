# Mariana
Java 17 + LibGDX desktop game. Read the code and tests; ask the owner when intent is unclear.
Use the words in `CONTEXT.md` when you talk to the owner and when you name things. If a word there is unclear or missing, ask the owner instead of inventing one.

- The whole game is first person. Every camera, cutscenes included, is the player character's own eyes, moving only as their body could; never a detached, orbiting or third-person shot.
- Before reading story, cutscene, ashore, NPC, or progression code, run `python tools/story_brief.py` (supports `--day N [--lines]`, `--scene <id>`, `--ashore`, `--triggers`, `--json`) to inspect the live 5-day flow from `src/main/resources/story/day*.properties` and `DayConfig.java`.
- Test with `python tools/build.py --test`. Gradle `test` alone skips the suite.
- For visual, animation, or control changes, check the affected behavior in a representative rendered scene or playtest. Report any details or interactions you couldn't verify, including checks that timed out.
- Don't overwrite the JAR of a running game.
- Commit or push only when asked. Never discard uncommitted work.
- Before pushing, use descriptive commit subjects and add a body when it can explain why the change was made.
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
