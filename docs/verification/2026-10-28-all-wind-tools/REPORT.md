# All hotbar tools can be windblown

28 October 2026. Extends the earlier quick-hop/blank-rod update to every tool.

Wind randomly selects an available rod, bucket, hammer or spear. The lost tool's hotbar slot becomes an empty box, the held model disappears, and its domain actions are blocked. The other tools remain available. Follow the gold deck marker and hold E for 1.6 seconds to retrieve the named tool; its hotbar content, held model and actions return together. Dawn/retry restores all tools. Attempt-only losses do not change the campaign save schema.

Tool choice has its own seeded random stream, preserving hazard scheduling while keeping the same dropped tool on dawn retry. Faster hops from the preceding change remain: approximately 0.37-0.40 seconds airtime with a 0.30-second wave recovery cooldown.

## Verified

- Canonical build and custom model/input suite: **57 passed, 0 failed**. Coverage includes displacement and partial/full recovery for every tool, only the lost tool unavailable, scheduled gusts selecting all four tools, repeatable dawn retries, action blocking/restoration, and reset behavior.
- Full five-day scripted OpenGL campaign: **PASS**, all seven fish challenges/catches, shark/spear/repulsion, wind/heat/rain, upgrades and ending. An initial run reached the ending but missed shark coverage after tool selection consumed the event random stream; the independent tool stream fixed that sequence change and the final rerun passed all presentation coverage.
- Actual FifthTideGame renderer fixture: bucket present, blank selected bucket slot with its held model hidden after wind, then both restored after recovery. Screenshots inspected and fixture assertions passed.
- Git whitespace check passed.

The UI fixture calls production game methods with controlled input and is not a native-keyboard test. Human balance, urgency and audio comfort remain unverified.
