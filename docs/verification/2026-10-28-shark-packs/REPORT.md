# Sharks face the hull and attack in packs

28 October 2026.

Sharks now rotate their local forward (-Z) axis toward the nearest hull side: port sharks face starboard and starboard sharks face port. Small independent sway and tail motion preserve that orientation. Warning rings follow the shark's heading.

Shark events can start a pair if the daily hazard capacity permits. Up to three sharks can coexist, respecting the existing total active-hazard limits (two on Days 2-4, three on Day 5). Six separated, reachable rail positions prevent overlapping spawns. Each shark keeps its own warning, bite timer, two-hit requirement and strike cooldown; repelling one leaves the others active. Spear targeting chooses the highest aim alignment among reachable sharks instead of the first in the hazard list.

## Verification

- Canonical Java build and custom suite: **58 passed, 0 failed**. New checks cover simultaneous pairs, opposite-rail approaches, independent bite damage, separate hit/cooldown state, removing only the selected shark, distinct occupied positions, early/late-day caps, and inactive-day guards. Existing retry and campaign reachability coverage still passes.
- Actual OpenGL fixture: all six spawn poses have a forward vector aligned toward the hull (dot product above 0.99); three sharks render together; production findInteraction selects the better-aimed shark from two reachable candidates. Screenshot evidence inspected.
- Full five-day scripted rendered campaign: **PASS**, including shark/spear/repulsion, all seven fish challenges/catches, weather, upgrades and ending.
- Git whitespace check passed.

These are controlled production-method/model/render checks, not a native-input or human balance playtest. Human timing and comfort with multiple simultaneous sharks remain to be assessed.
