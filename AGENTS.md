# Mariana
Java 17 + LibGDX desktop game. Read the code and tests; ask the owner when intent is unclear.
Use the words in `CONTEXT.md` when you talk to the owner and when you name things. If a word there is unclear or missing, ask the owner instead of inventing one.

- The whole game is first person. Every camera, cutscenes included, is the player character's own eyes, moving only as their body could; never a detached, orbiting or third-person shot.
- Character mouths (Neighbours, Bystanders, family) are never animated: no jaw movement on lines, no smile. Keep mouths at rest.
- Before reading story, cutscene, ashore, NPC, or progression code, run `python tools/story_brief.py` (supports `--day N [--lines]`, `--scene <id>`, `--ashore`, `--triggers`, `--json`) to inspect the live 5-day flow from `src/main/resources/story/day*.properties` and `DayConfig.java`.
- Test with `python tools/build.py --test`; CI runs the same command.
- For visual, animation, or control changes, check the affected behavior in a representative rendered scene or playtest. Report any details or interactions you couldn't verify, including checks that timed out.
- Check screenshots with `python tools/inspect_shots.py <dir> --out build/<name>-sheet.png --fail-on-issues` (`--help` for brightness and diff limits). Once it passes, open only the packed sheet, once. Don't re-open shots another agent already checked.
- Keep coordinator threads lean: run `/compact` every ~15–20 turns (especially after viewing images) and give cheap subagents exact numeric targets/coordinates/commands so they succeed on the first try.
- Commit or push only when asked. Never discard uncommitted work.
- Commit subjects use Conventional Commits: `type(scope): subject`, with `type` one of `feat`, `fix`, `refactor`, `docs`, `test`, `build`, `chore`, `perf`, or `style`. Use `!` or a `BREAKING CHANGE:` footer for breaking changes. Keep the subject short, in lowercase imperative mood, with no full stop; add a body when it explains why. Example: `feat(cutscenes): add guarded click-to-skip`.
- Put new gameplay and persistence rules in the pure-Java model.
- Logs, screenshots and reports go under `build/`. Don't add docs unless asked.
- Actively offload support, helper, grunt, and high-volume tasks to subagents running either GPT 6 Luna or Haiku 5.5 (both on medium effort), asking the owner for per-model caps before starting subagent orchestration.

## Assets
One path for every model and texture, on any machine or agent.

- Check source coverage with `python tools/asset_pipeline/pipeline.py validate` (omit the bundle argument). Every shipped model and texture must map to an editable recipe or a named `legacy-blocker` in `tools/asset_pipeline/asset-recipes.json`; do not label an asset recipe-backed until its declared source exists.
- The asset pipeline and test harness check exported house G3DJ meshes for same-facing coplanar overlap. Run `python tools/asset_pipeline/check_zfight.py <model.g3dj>` to check another export.
- Run the source coverage audit before cleaning build folders or pruning worktrees. Copy in-progress recipes and their dependencies into the canonical source tree first. Before pruning a worktree, check its uncommitted and unpublished recipe changes and preserve them in the checkout being kept.
- Source lives in `assets/source/<kind>/<slug>/`; runtime output lives in `src/main/resources/models/`. Never hand-edit runtime output: change the source, re-export.
- The folder's contract doc (`ASSET_CONTRACT.md`, `ASSETS.md`, `README.md`) is the law for that kind: read it first; a new kind gets one before any export.
- Export, validate and probe with `tools/asset_pipeline/pipeline.py` (or that kind's script it names). Pass `--blender` explicitly; don't assume one on PATH.
- Units are metres. Runtime axes: X right, Y up, -Z forward. Textures are PNG: `-color` sRGB, `-surface` and `-normal` linear (OpenGL +green).
- Every new third-party file gets a `PROVENANCE.md`/`SOURCES.md` entry with source URL and license. No license, no commit.
- Keep supplied originals byte-exact in `originals/`. Run `git lfs install` before cloning or committing.
- Done means: pipeline validate passes, `python tools/build.py --test` passes, and an in-game screenshot under `build/` shows the asset. Attach the screenshot path in your report.
- Scratch exports, renders and probes go under `build/`, never beside source.
- Only when retargeting or making character skeletal animation, read `tools/asset_pipeline/animation/README.md` first.
