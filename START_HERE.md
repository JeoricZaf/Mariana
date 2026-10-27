# Fifth Tide — start here

The shared entry point for the next developer is [HANDOVER.md](HANDOVER.md).
It covers Codex, Claude Code and other coding agents, with a complete reading
order and links to the existing detailed project documentation.

1. Open this project root, containing `src`, `lib`, and `build.gradle`.
2. Read [AGENTS.md](AGENTS.md), [HANDOVER.md](HANDOVER.md), and
   [current state](docs/handover/CURRENT_STATE.md).
3. Give your coding agent [AGENT_PROMPT.txt](AGENT_PROMPT.txt) plus the next task.
   [CLAUDE.md](CLAUDE.md) and [CODEX_PROMPT.txt](CODEX_PROMPT.txt) lead to the same
   shared instructions. Other harnesses can read those files explicitly.
4. Follow the [development runbook](docs/handover/DEVELOPMENT.md) to build,
   test, play with an isolated save, and package a continuation.

Quick build with Java 17+ JDK and Python 3.9+:

```sh
python3 tools/build.py --test
sh play.sh --save-dir ./build/dev-save --screenshots ./build/dev-captures
```

On Windows use `python` if needed and `./play.bat` with the same arguments.
Java is not bundled. Libraries are bundled, so normal builds need no download.
A graphical display is required for playing or rendered verification.

The project is already implemented. Current targets are 5/10/15/20/25 actual
fish; surplus pays PHP 50/100/250 by rarity. Shortfalls continue the campaign;
fatal failure retries the current dawn. Preserve completed-save history.

The [handover validation report](docs/verification/2026-10-26-developer-handover/REPORT.md)
separates fresh checks from historical Linux/macOS gameplay evidence. Human
five-day balancing, Windows and classroom-hardware performance remain open.
The maintained checkout now has clean Git history and a configured GitHub remote. Earlier conversations are not required.
