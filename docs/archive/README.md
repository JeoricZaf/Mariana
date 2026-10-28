# Historical evidence: opt-in only

`history-2026-10.zip` preserves the pre-cleanup instructions/handoffs, reporting
index, verification reports, logs, screenshots and one-off Java harnesses from
25-28 October 2026. Members keep their original repository-relative paths and
were verified byte-for-byte before the loose copies were removed. This includes
the previously uncommitted weather/casting reports and handover additions.

Do not use archived instructions as current policy. They may describe superseded
controls or earlier builds; [AGENTS.md](../../AGENTS.md) is authoritative.

List or extract only the relevant member when a historical claim needs checking:

```sh
python -m zipfile -l docs/archive/history-2026-10.zip
python -m zipfile -e docs/archive/history-2026-10.zip build/history-review
```

Prefer selective extraction in a ZIP viewer for one report. Never extract into
the project root: that would restore obsolete instruction files. Historical
commands may need their archived layout and platform. No legacy harness is a
normal build input; inspect it before execution. This ZIP is packaged for
traceability but excluded from Graphify and routine context. Do not create a
new historical bundle after every agent session; keep new output in `build/`.
