# Fifth Tide — prioritized next work

Use the harness-neutral [handover](../../HANDOVER.md) and
[current state](../handover/CURRENT_STATE.md) before choosing a task.
Later rod, wave, wind, heat and flood presentation continuations are already
implemented; assess them through normal play rather than recreating them.

These are continuation tasks, not claims of known failures. The first build is
already playable. “Open” means the task has not been completed on the receiving
machine. No deadline, team size, or target hardware has been invented.

## P0 — establish the local baseline

**Status:** Established on macOS ARM64 on 25 October 2026, with the input
limitations in `SESSION_REPORT.md`. Missing Java was resolved with a local
JDK; the Retina viewport and missing packaging `.gitignore` were repaired.
The fresh model suite and rendered five-day campaign passed. Precise captured
mouse aiming and looking during a cast still require normal human input.

Read the handoff, check the JDK/Python/display, build and run the model suite,
then launch with an isolated save. Exercise normal controls when possible.
Use the scripted rendered campaign for transition coverage, keeping its
meaning distinct from human playtesting.

**Acceptance:** source compiles; model result is recorded; the normal game
starts on an available graphics display; actual controls and save behavior
are checked or explicitly marked unverified; any reproducible startup or
progression blocker is fixed and rechecked. Record the OS, JVM architecture,
commands, and relevant output. A missing GUI is a limitation, not a false pass.

**Owner:** coding agent, with the user supplying access to a target machine
only when that access is actually needed.

## Adopted feedback update — 25 October 2026

Implemented: 180-second days, first-minute/first-catch tutorial, 5 m casting,
menu mouse-warp suppression, rarity prices with cheapest-first family reserve,
fish icons/counts, cosmetic jump, dog petting, rod models, procedural action
motion, moving sunlight, passing rain and weather effects. Current automated
results and remaining human checks are in SESSION_REPORT.md. Validate the
shorter days with the existing 5/10/15/20/25 targets before further tuning.

the project owner's follow-up adds a random shark hazard from Day 2, repelled with two nearby
spear thrusts, and species challenges. Sprat tap, bream hold, and trevally
green-zone timing now share the encounter pool with sardine ten-tap,
anchovy random-letter, mackerel alternating-A/D, and snapper four-beat
challenges. Common/uncommon/rare aggregate chances and prices are unchanged.
Their human readability, response time, and effect on catch rates remain part
of the P1 playthrough below. Automated results belong in
SESSION_REPORT.md, separately from those human checks.

## P1 — human playthrough and interaction clarity

**Status:** Open. Domain automation is not human balancing evidence.

Use PLAYTEST_CHECKLIST.md. Start with a new player's first fish and first
weather response, then complete all five days with normal inputs. Record fish,
family deliveries, retries, hazard causes, time lost, and upgrade choices.

**Acceptance:** the tester can identify fishing spots, complete each species
minigame, see all seven species over several sessions, distinguish the random
letter from the alternating-A/D prompt, hit all four rhythm bars, cancel a cast,
approach and repel a shark, recover gear, move to the wave side, stop fishing to cool in shade, and distinguish
patching from bailing without outside coaching. Misunderstood prompts are
recorded and any fix is retested. Campaign completion and food-target success
are reported separately.

**Constraints:** keep the newly adopted rarity economy and shortfall/retry
rule. The current quotas remain 5/10/15/20/25. If evidence supports quota
changes and the project owner adopts them, update FamilyDay validation and persistence
handling together. Avoid changing several difficulty variables at once.

**Owner:** human tester plus coding agent for evidenced improvements.

## P1 — classroom computer and display verification

**Status:** Open for the actual classroom computer. macOS ARM64 startup,
Retina rendering, fullscreen/window restoration, and partial native input
were checked on an Apple M2 Pro; Windows and target-device measurements remain
open. See `SESSION_REPORT.md` for the evidence and limits.

Test the actual demonstration OS/JVM, sound, pointer capture, window resizing,
fullscreen, text readability, and weather-heavy rendering. Measure before
making performance claims or adding visual complexity.

**Acceptance:** a normal launch works; a representative storm scene has
recorded performance on the named hardware; controls remain responsive;
important warnings are visible; no observed rendering, audio, or save-path
blocker remains. Record any frame-rate target agreed with the project owner separately
from measured results.

**Constraints:** the existing package covers Windows x86-64, Linux x86-64,
and macOS Intel/ARM64 natives. Java is not bundled. Report each platform's
actual checks and limits separately; macOS results do not establish Windows
or classroom-machine readiness.

## P1 — OOP demonstration and rubric alignment

**Status:** Existing guide ready; exact marking rubric not supplied.

Walk through actual classes using docs/OOP_GUIDE.md. Connect one visible
hazard to inheritance/polymorphism, one boat upgrade to composition, and one
rejected invalid purchase or duplicate settlement to encapsulation.

**Acceptance:** the team can explain the real code and show the behavior.
Diagrams match the implementation. Any additional instructor requirement is
recorded as a concrete gap rather than assumed. If an exact class hierarchy
is required, implement the useful missing responsibilities and update tests
and diagrams together.

**Constraints:** do not invent team contributions, rubric compliance, or
classes absent from source. Separate managers and extra fish/rod subclasses
are conditional refinements, not automatic prerequisites.

## P2 — bounded polish informed by the above checks

**Status:** Candidates, not promised scope.

Possible work includes clearer contextual event instructions, better storm
visibility cues, smoother audio transitions, and measured reductions in
render cost. Pick one evidenced problem and define its expected behavior
before editing.

**Acceptance:** before/after evidence explains the improvement; relevant
controls and model checks still work; performance is measured if it was the
reason for the change; the team can maintain the change.

A GameSession refactor is also conditional: split responsibilities only when
a concrete change is becoming difficult to understand or test, retaining the
current phase/save behavior. No rewrite is scheduled just because the class
is central.

## Deferred scope

Navigable seas, additional boats/maps, multiplayer, endless mode, a browser
port, general player HP, a new survival-economy layer, paid asset dependencies,
and a wholesale engine migration are outside the current kickoff.
Revisit them only when the project owner explicitly adds them.

## First-session completion

The first coding session is complete when the local baseline is established
as far as the environment permits, reproducible blockers discovered in that
work are addressed or precisely documented, verification evidence is recorded,
and the next action is clear. If no blocker exists, a clean baseline report
is the correct outcome.

