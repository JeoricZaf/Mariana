---
name: graphify
description: Query and maintain a local code graph for Fifth Tide.
---

# Graphify in Fifth Tide

Follow `AGENTS.md` for when to use and refresh the graph. From the repository root,
on Windows run `.\tools\graphify.cmd query "<question>" --budget 1500`; on other
platforms run `python tools/graphify.py query "<question>" --budget 1500`. The
Windows launcher avoids the WindowsApps Python alias and `py` discovery. Use
`explain` and `path` for focused exploration; inspect source and tests too.

If the tool is not installed in this checkout, ask the collaborator before
running `python tools/graphify.py setup`: it downloads packages into the ignored
project-local environment. See `docs/DEVELOPMENT.md` for prerequisites and usage.
If setup is unavailable, say so and use targeted source search instead.

Generate or refresh the local graph with `.\tools\graphify.cmd update .` on Windows
or `python tools/graphify.py update .` elsewhere. Output is ignored by Git.
Do not install global hooks, run semantic/paid
extraction, overwrite a smaller graph with `--force`, or commit caches without
explicit authorization. Graphify may not discover this skill in every agent;
`AGENTS.md` contains the canonical repository instructions.
