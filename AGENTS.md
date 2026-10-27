# Fifth Tide â€” project instructions for coding agents

## Purpose and authority

Continue the project owner's existing Java/LibGDX first-person fishing game for an OOP class.
Use the supplied code as the implementation baseline. Current explicit
instructions from the project owner take precedence over these recorded project decisions.

Start with HANDOVER.md, docs/handover/CURRENT_STATE.md,
docs/handover/DEVELOPMENT.md, docs/codex/HANDOFF.md, docs/codex/BACKLOG.md,
docs/PROPOSAL_ALIGNMENT.md, and docs/OOP_GUIDE.md. Read the original proposal
under docs/reference; a text extraction is included for search. The alignment
document explains how the proposal and the spoken clarifications were combined.

These instructions apply to Codex, Claude Code, and other coding harnesses.
CLAUDE.md and START_HERE.md point here; AGENT_PROMPT.txt is the shared kickoff.
The docs/codex directory retains its historical name and is harness-neutral.
The local repository was recreated with a clean initial commit on 28 October
2026 and is now connected to a GitHub remote. Inspect actual Git state before making history claims.
Keep dated verification reports intact when adding new work.

If requirements and code disagree, identify the discrepancy and fix a
reproducible defect; do not silently redefine the requirement. Historical
verification logs describe the delivered baseline, not checks you have just run.

## Preserve the game

- Java 17+, LibGDX desktop, first-person WASD/mouse look, stationary bangka,
  bounded deck and cabin. Keep the existing stack.
- Five 180-second active days (15 active minutes) with a Day 5 typhoon.
  Short story/forecast before each day. Tutorial ends at the first fish or 60 seconds on Day 1.
- At most three expiring sparkling fishing spots. Short timing interaction,
  one physical fish per successful catch. Casting range is 5 m. Movement cancels casting; looking does not.
- Current family targets: 5/10/15/20/25 actual fish. Reserve family fish before
  selling surplus by rarity (common PHP 50, uncommon PHP 100, rare PHP 250).
  Reserve the cheapest fish first. Cash does not replace the physical reserve.
- A below-target catch is delivered and recorded in FamilyState; the campaign
  continues. Fatal disasters or boat failure retry the current dawn. Completed
  days cannot be replayed in the campaign without New Game. Choose stage is a
  separate stock-equipment playtest of one day and never saves campaign progress.
- Hotbar: 1 rod, 2 bucket, 3 hammer, 4 spear; mouse wheel cycles. Left click or E
  casts/uses the tool (hold for bailing/patching/crate); E also pets or retrieves gear.
  Space plays fishing prompts and jumps only when not fishing; Q reels in. Keep anchovy letters and mackerel A/D prompts.
- Wind can displace any hotbar tool: blank its slot, hide and block the missing tool, and restore it only after recovery; waves require reaching the gold raised side
  and repeatedly jumping after landing (at least ten accepted jumps). Standing
  alone only buys time; capsize occurs at 90 degrees (fully vertical) with a longer recovery
  window and audible creaking. Heat requires putting the line away and resting
  in shade; typhoon flooding requires bailing. Keep the larger rail-height sharks,
  facing the hull and attacking in packs within the daily hazard cap,
  and Day 5 fog with reduced distant shoal sparkle visibility.
  Retain hull durability, Bantay, and rod/boat upgrades.
- Preserve the current stylized art direction and readable weather effects.
  Prefer bounded improvements the class team can understand and demonstrate.

These are the current design baseline, not an instruction to resist future
explicit changes from the project owner. Do not expand into navigation, multiplayer, a web
port, or endless mode as part of ordinary fixes.

## Architecture and important traps

Keep gameplay rules in the pure-Java model package. Input lives in
FifthTideGame; rendering in render; HUD in ui; sound in AudioDirector.
Use domain operations and immutable views. Do not let the UI edit wallet,
family history, upgrades, or fish collections behind their invariants.

Hazard and StatusEffect provide meaningful inheritance. Boat owns Hull,
BoatRoof, BilgePump, and CatchCrate. Fish species use enum data; rod upgrades
use levels. Do not invent subclasses merely to make a diagram look larger.
An unknown grading rubric is not a reason for a speculative rewrite.

New family results must use DayConfig targets (day * 5). FamilyDay also accepts
historical day * 10 records when loading completed days. Quota changes require
coordinated configuration, family validation, tests, and save handling.
Settlement.success means the food target was met; it does not decide whether
the campaign may continue. Phase.WON means five days were completed and can
include family shortfalls.

Production tick input includes player position and shade. The older boolean
tick overload is not a substitute for lateral wave movement. Model water,
heat, and hull values use 0..100; presentation values in SceneState may be
normalized. Inspect the mapping before changing visual effects.

Save schema 2 retains optional economy metadata: absent/1 preserves historical
PHP-100 settlements; 2 preserves original PHP-100/200/500 rarity sales; 3 uses PHP-50/100/250.
Never reprice completed sales or rewrite completed targets. Existing wallets
and purchased upgrades retain their nominal values; future shop costs are halved.
Save schema 2 restores dawn when saved during an attempt, and preserves
settlement/purchases in SHOP and the ending in WON. Preserve idempotent
settlement and completed family history. If persistence changes, define and
test the compatibility behavior explicitly.

## Work and validation

Use a Java 17+ JDK and Python 3.9+:

    python3 tools/build.py --test

On Windows, python may be the command name. Dependencies are in lib. Do not
assume Maven, a Gradle wrapper, an internet connection, or a particular IDE.
If using installed Gradle, verifyGame runs the custom model suite; test alone
does not. Packaging reads the root JAR, so use the Python build before packaging.

Use an isolated save directory for ordinary developer play:

    sh play.sh --save-dir ./build/codex-save --screenshots ./build/codex-captures

Use play.bat on Windows. A GUI/OpenGL display is required for graphical checks.
Run only relevant checks after a change. Add regression coverage for changed
rules or reproducible bugs, not tests that merely repeat the implementation.

The scripted --smoke campaign is integration evidence, not human balance
evidence. The native X11 input harness is Linux-specific and sends real desktop
events: run it only on an isolated 1600x900 test display. Never report a skipped
platform, renderer, or manual test as passing.

Preserve the original PDF, dependency notices, and corresponding source
archives. Keep historical evidence under docs/verification intact; add dated
results for new work. Repackage with tools/package_codex.py so handoff files
are retained. Exclude build outputs, test saves, private machine paths, and
obsolete internal notes from deliverables.

Proceed with routine reversible fixes. Finish with what changed, why, what
actually ran, remaining risks, and the next concrete action. Do not stop at a
plan when a reproducible blocker can be fixed in the current environment.


Current jump/camera tuning: normal jumps retain the original rise with a slightly faster fall; Ctrl increases downward acceleration while airborne. Jump recovery is smaller and needs at least ten deliberate jumps in the long gold rail strip. The player view stays upright while the boat visibly tilts. Sharks are eligible on Days 4 and 5 as well as Days 2 and 3.
