# Fifth Tide — developer handover

Prepared **26 October 2026** for the next developer and their coding agent.
Open this project root, containing `src`, `lib`, and `build.gradle`. The game
already exists: continue the Java/LibGDX implementation rather than starting
another project. No earlier conversation, connected account, or agent plugin
is needed to understand or build it.

## Start here

1. Read [AGENTS.md](AGENTS.md) for project rules. Claude Code has a small
   [CLAUDE.md](CLAUDE.md) entry point that directs it to the same instructions.
   For other harnesses, explicitly ask the agent to read AGENTS.md; automatic
   instruction discovery varies by tool.
2. Read [current state](docs/handover/CURRENT_STATE.md), then the
   [development runbook](docs/handover/DEVELOPMENT.md).
3. Read the detailed [technical handoff](docs/codex/HANDOFF.md),
   [backlog](docs/codex/BACKLOG.md), [proposal alignment](docs/PROPOSAL_ALIGNMENT.md),
   and [OOP guide](docs/OOP_GUIDE.md). The `docs/codex` folder is retained for
   stable paths; its content applies to every developer and harness.
4. Review the original [proposal PDF](docs/reference/Fisherman_Game_Proposal_draft1.pdf)
   and its [searchable text](docs/reference/Fisherman_Game_Proposal_draft1.txt).
   Later explicit requests from the project owner supersede the draft's original balance.
5. Give the agent [AGENT_PROMPT.txt](AGENT_PROMPT.txt), with the specific task
   you want next. [CODEX_PROMPT.txt](CODEX_PROMPT.txt) remains a compatibility
   entry point. Neither prompt requires a particular vendor or model.

## Establish the receiving machine

With a **Java 17+ JDK** and **Python 3.9+**, from this root:

```sh
java -version
javac -version
python3 tools/build.py --test
sh play.sh --save-dir ./build/handover-save --screenshots ./build/handover-captures
```

On Windows PowerShell, use `python` if necessary and replace the last command
with `./play.bat --save-dir ./build/handover-save --screenshots ./build/handover-captures`.
The normal build uses bundled libraries without downloads. Java is not bundled.
The graphical game requires a desktop/OpenGL display. Run only the checks
relevant to the next change; report checks that cannot run as unverified.

## What is ready, and what needs work

The implemented campaign has five three-minute days, seven fish challenges,
seven hazard types, physical family deliveries, rarity sales, upgrades, dawn
retries, persistence, stylized boat/ocean motion, and weather feedback.

The handover's [dated validation report](docs/verification/2026-10-26-developer-handover/REPORT.md)
records fresh build/package checks separately from prior gameplay evidence.
Human difficulty and comfort, Windows execution, and performance on the actual
classroom computer still need checking. Start with the
[human playtest checklist](docs/codex/PLAYTEST_CHECKLIST.md); campaign survival
and meeting every family target are separate outcomes.

This supplied workspace has **no `.git` repository**, commit history, configured
remote, or known open PR. Do not invent a branch, commit identifier, or remote.
The recipient can initialize their own version control after reviewing the
files; the proposal's team roles, deadline and marking rubric remain unconfirmed.

## Contents and ownership

| Context | Location |
| --- | --- |
| Binding project instructions | [AGENTS.md](AGENTS.md) |
| Current rules, compatibility and open risks | [CURRENT_STATE.md](docs/handover/CURRENT_STATE.md) |
| Code map, workflow, troubleshooting and delivery | [DEVELOPMENT.md](docs/handover/DEVELOPMENT.md) |
| Controls, normal play and launch options | [README.md](README.md) |
| Detailed architecture, phase transitions and traps | [HANDOFF.md](docs/codex/HANDOFF.md) |
| Priorities and acceptance criteria | [BACKLOG.md](docs/codex/BACKLOG.md) |
| Human/platform verification | [PLAYTEST_CHECKLIST.md](docs/codex/PLAYTEST_CHECKLIST.md) |
| Latest economy implementation report | [SESSION_REPORT.md](docs/codex/SESSION_REPORT.md) |
| Original provenance and original validation | [BASELINE.md](docs/codex/BASELINE.md), [HANDOFF_VALIDATION.json](docs/codex/HANDOFF_VALIDATION.json) |
| Historical and subsequent evidence | [verification index](docs/VERIFICATION.md), `docs/verification/` |
| Next session reporting format | [SESSION_REPORT_TEMPLATE.md](docs/codex/SESSION_REPORT_TEMPLATE.md) |
| Dependencies, licenses and upstream sources | [DEPENDENCIES.json](DEPENDENCIES.json), [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md), `third-party-licenses/`, `third-party-sources/` |
| Current packaged-file hashes | [BUILD_MANIFEST.json](BUILD_MANIFEST.json) |

Keep historical reports intact. Add a dated report for new work and update
the current-state guide when behavior changes. `docs/codex/SESSION_REPORT.md`
describes the economy continuation; it is not evidence that later sessions
reran all its checks.

## Transfer a complete copy

```sh
python3 tools/package_codex.py --output ./build/Fifth_Tide_Developer_Handover.zip
```

The legacy script name is retained. It packages source, resources, dependencies,
all these guides, evidence, proposal, notices, upstream sources, launchers and
the root JAR, with SHA-256 inventory checks. It excludes `build/`, test saves,
caches and local JDKs. Extract the ZIP into a new folder before testing delivery.
The ZIP is a shareable output; the maintained handover lives in this repo.
