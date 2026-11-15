# Mariana
Java 17 + LibGDX desktop game. Read the code and tests; ask the owner when intent is unclear.

- Test with `python tools/build.py --test`. Gradle `test` alone skips the suite.
- Never run against the personal save: pass `--save-dir` under `build/`.
- Don't overwrite the JAR of a running game.
- Commit or push only when asked. Never discard uncommitted work.
- Gameplay and persistence live in the pure-Java model; render, input and HUD call into it.
- Existing saves must keep loading. Ask before changing the save schema.
- Logs, screenshots and reports go under `build/`. Don't add docs unless asked.
