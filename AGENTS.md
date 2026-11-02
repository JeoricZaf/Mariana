# Fifth Tide: agent instructions

## Authority and boundaries

- This is the sole repository instruction file for coding agents. Do not recreate
  vendor-specific instruction files or kickoff prompts. Current explicit owner
  instructions take precedence; documentation does not authorize unrelated work.
- Continue the existing Java 17+/LibGDX desktop game. Keep work bounded and
  understandable for the OOP class; no engine rewrite or speculative features.
- Inspect Git status before editing. Preserve existing staged, unstaged and
  untracked work. Never reset, clean, blanket-stage, commit or push without the
  owner's instruction. Hygiene work must not change gameplay, assets or saves.
- Never test against a personal campaign. Use `--save-dir` under `build/`.
  Do not restart a player's game or overwrite a running game's JAR.

## Mandatory navigation: Graphify first, not Graphify only

1. For initial code discovery or a codebase question, first run
   `.\tools\graphify.cmd query "<specific question>" --budget 1500` on Windows,
   or `python tools/graphify.py query "<question>" --budget 1500` elsewhere, when
   `graphify-out/graph.json` exists. Use `explain` for a focused concept and
   `path` for relationships. See the development guide for one-time setup.
2. Read relevant source returned by the query; source inspection and tests remain
   necessary. Narrow an insufficient query before broad repository search.
3. If the graph is missing/stale and Graphify is available, on Windows use
   `.\tools\graphify.cmd update .`; elsewhere use `python tools/graphify.py update .`.
   Windows launcher avoids PATH and `py`.
   If unavailable, failing, or still insufficient, state the limitation and use
   targeted file search; preference alone is not grounds to bypass Graphify.
   Do not install tools, call paid/semantic extraction or alter user-wide hooks
   merely to navigate this repository.
4. After code edits or file moves/deletions, run the platform update command; check that
   results reference existing files. Use `--force` only for an understood,
   intentional shrink after checking the normal rebuild's refusal.
5. Never read raw graph/cache JSON or the whole `GRAPH_REPORT.md` by default.
   Use a generated wiki's index for broad navigation if present; reserve the
   full report for architecture reviews or insufficient scoped results.
6. Include Graphify refreshes in the code commit they describe; do not make
   standalone routine `build:` commits for graph updates.

## Documentation: read only what the task needs

- [README](README.md): quick start and developer entry point.
- [Development](docs/DEVELOPMENT.md): build/test/package workflow and save contracts.
- [Playtest](docs/PLAYTEST.md): normal-input, campaign and classroom checks.
- For gameplay, rendering, input or spatial bugs, use [developer diagnostics](docs/DEBUGGING.md) when useful; they do not replace regression tests or physical-input playtests.
- [Backlog](docs/BACKLOG.md): unresolved work, not feature authorization.
- [Verification](docs/VERIFICATION.md): historical evidence and limitations.
- [Proposal alignment](docs/PROPOSAL_ALIGNMENT.md) and [OOP guide](docs/OOP_GUIDE.md):
  academic requirements when relevant; the original proposal is in `docs/reference/`.
- Do not bulk-read this list on startup. Graphify replaces repeated narrative code
  maps, not requirements, original evidence, direct source reads or tests.
- When code and requirements disagree, identify the discrepancy; do not silently
  redefine a requirement to match a bug.

## Preserve domain contracts

- Keep gameplay/persistence in the pure-Java model; input/render/HUD forward domain
  operations and consume views. Do not bypass wallet, family or upgrade invariants.
- Family shortfall continues; fatal failure retries the current dawn. Settlement
  success means food target met, not permission to advance the campaign.
- Preserve schema-2 historical targets, economy versions, earnings, purchases and
  idempotent settlement. Read the development guide before persistence changes.
- Production tick uses position and shade. The old boolean overload does not test
  lateral waves. Domain values use 0..100; presentation may use 0..1.
- Preserve meaningful Hazard/StatusEffect inheritance and Boat composition. Do not
  invent classes or claim compliance with an unknown grading rubric.

## Validation and retention

- Game changes: `python tools/build.py --test` (`python3` where appropriate).
  Installed Gradle's `verifyGame`/`check` runs the custom suite; `test` alone does not.
- Hygiene/packaging: `python -m unittest discover -s tools -p 'test_*.py'`, link
  checks, and `python tools/package_codex.py --output build/Fifth_Tide_Developer.zip`.
  Do not rebuild the root JAR for documentation-only work; use a disposable copy
  if fresh compilation is needed. Never report skipped checks as passing.
- Keep AGENTS.md within 100 lines/6,000 characters. Store enduring facts once in
  the appropriate guide, not session appendices, agent memories, repeated handoffs,
  copied code maps or redundant JSON inventories.
- New reports, logs, screenshots, saves and packages belong under ignored
  `build/verification/<date>-<topic>/` or external task storage. Update an active
  guide only when enduring facts change; hand off actual results in the response.
- Share the graph JSON, HTML and report; other Graphify outputs and the local
  environment are ignored. The graph is AST-only, not a game dependency or a substitute for
  source. `.graphifyignore` excludes guides, dependencies and generated output.
- `docs/archive/` preserves prior evidence in an opt-in ZIP. Do not expand it in
  the source tree or create historical bundles for routine tasks. Preserve the
  original proposal, notices, upstream sources and provenance manifest.
- Use `tools/package_codex.py`. BUILD_MANIFEST.json is a generated distribution
  inventory, not navigation context. Report changed scope, actual checks and risks.
