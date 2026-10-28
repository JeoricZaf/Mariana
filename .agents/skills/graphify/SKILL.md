---
name: graphify
description: Query and maintain Fifth Tide's shared code graph.
---

# Graphify in Fifth Tide

Use for codebase discovery and relationship questions. From the repository root,
run `python tools/graphify.py query "<question>" --budget 1500`; use `explain`
and `path` for focused exploration. Inspect the relevant source and tests too.

If the tool is not installed in this checkout, ask the collaborator before
running `python tools/graphify.py setup`: it downloads packages into the ignored
project-local environment. See `docs/DEVELOPMENT.md` for prerequisites and usage.
If setup is unavailable, say so and use targeted source search instead.

After code edits, run `python tools/graphify.py update .` and review the shared
`graphify-out/graph.json` diff. Do not install global hooks, run semantic/paid
extraction, overwrite a smaller graph with `--force`, or commit caches without
explicit authorization. Graphify may not discover this skill in every agent;
`AGENTS.md` contains the canonical repository instructions.
