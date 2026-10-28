# Verification and evidence

Historical results describe their own build and scope, not tests automatically
rerun for a new session. Normal-input playtesting and classroom performance
remain separate from scripted or hidden-window checks.

## Latest delivered game evidence: 28 October 2026

- Casting crash: reproduced the singular weather-surface transform against the
  pre-fix JAR. The repaired build passed 60 suite checks and a real-OpenGL
  96-pose casting regression across three rod levels and four weather settings.
  Packaged renderer identity, ZIP integrity and distribution hashes were checked.
- The rendering fixture does not inject desktop input or touch campaign saves.
  Normal left-click aiming/casting remains an open [playtest](PLAYTEST.md).
- World-space weather has CPU geometry/path checks and a scripted real-renderer
  fixture. Those checks are not native-control or human comfort certification.
- Historical Mac ARM64 work passed the then-current 55-check economy suite and
  a five-day rendered campaign. Earlier Linux evidence recorded 33 model checks
  and 18 native-input checks. Different counts refer to different versions.
- A historical settlement class-loading error passed reruns/fresh extractions;
  its original cause was not established. Keep original logs if it recurs.

## Where the original evidence lives

[history-2026-10.zip](archive/history-2026-10.zip) retains the original report,
log, screenshot and one-off harness bytes at their former repository paths.
[Archive instructions](archive/README.md) explain opt-in recovery. Important
members (paths **inside** the ZIP, not live source-tree links):

| Topic | ZIP member |
| --- | --- |
| Casting crash and commands | `docs/verification/2026-10-28-casting-crash/REPORT.md` |
| Weather measurements and limitations | `docs/verification/2026-10-28-world-weather/SURFACE_CONTINUATION.md` |
| Independent weather review | `docs/verification/2026-10-28-weather-independent-review/REPORT.md` |
| Jump/camera/shark tuning | `docs/verification/2026-10-28-jump-camera-sharks/REPORT.md` |
| Boat-facing packs | `docs/verification/2026-10-28-shark-packs/REPORT.md` |
| Windblown tools | `docs/verification/2026-10-28-all-wind-tools/REPORT.md` |
| Hotbar and stage checks | `docs/verification/2026-10-28-hotbar-stages-weather/REPORT.md` |
| Prior developer package | `docs/verification/2026-10-26-developer-handover/REPORT.md` |
| Earlier Linux/Mac index | `docs/VERIFICATION.md` |
| Original handoff provenance | `docs/codex/BASELINE.md` |

The original proposal, legal notices, upstream source archives, pinned dependency
checksums and [original inventory](reference/ORIGINAL_BUILD_MANIFEST.json) stay
available outside the evidence ZIP. Root BUILD_MANIFEST.json describes the most
recent developer package, not every later working-tree modification.

## Reproduce or extend

See [development](DEVELOPMENT.md) for build, fixture and packaging commands.
Use isolated saves. New output belongs under ignored
`build/verification/<date>-<topic>/` or external task storage. Do not append
session transcripts or duplicate passing logs to tracked guides. Update this
index only for a lasting change in evidence location or verification scope;
report a session's actual checks and limitations in its handoff.
