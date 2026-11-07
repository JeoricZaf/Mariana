---
name: graphify
description: Query and maintain Fifth Tide's shared code graph.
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

When a refresh is required, run `.\tools\graphify.cmd update .` on Windows or
`python tools/graphify.py update .` elsewhere and review the shared
`graphify-out/graph.json` diff. Do not install global hooks, run semantic/paid
extraction, overwrite a smaller graph with `--force`, or commit caches without
explicit authorization. Graphify may not discover this skill in every agent;
`AGENTS.md` contains the canonical repository instructions.
