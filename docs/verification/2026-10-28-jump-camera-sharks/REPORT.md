# Jump feel, rail zones, upright player and more sharks

28 October 2026. Supersedes the quick-hop tuning earlier the same day.

## Result

Normal jumping uses the original 3.7 m/s launch and 10 m/s2 rising gravity, with only falling gravity raised slightly to 13 m/s2. Holding either Ctrl key while airborne raises downward acceleration to 38 m/s2, including when pressed after launch. Space remains the fishing-minigame key while fishing and does not also trigger a jump. Holding Space alone does not repeat grounded jumps.

Each recovery jump removes 0.045 normalized tilt (4.05 degrees) instead of 0.07 (6.3 degrees); at least ten deliberate jumps and low residual tilt are required. The shorter anti-duplicate cooldown accommodates legitimate Ctrl-assisted fast hops.

The recovery area and visual indicator share one rectangular strip on the raised side: local x magnitude 2.4-3.65 m and z -6.9 to 6.9 m. A translucent gold rectangle with bright borders and repeated large chevrons spans that railing; an enlarged HUD panel shows Space and Ctrl guidance. Both rail sides use the same dimensions/rule.

Player feet still follow the deck's position, but eye height stays vertical and view direction/up never rotate with boat roll or pitch. The boat and props continue tilting visibly. This applies in both comfort settings.

The late-day regression found that the former Day 5 introduction order could crowd out sharks even though they were eligible. Days 4 and 5 now introduce a shark encounter after the first typhoon when capacity allows. Eligible random hazard draws also give sharks three entries instead of one, increasing their chance. Existing total-hazard/shark caps and separate shark hit/timer state remain.

## Checks actually run

- Canonical Java build and model/input suite: **59 passed, 0 failed**. Coverage includes reduced jump impulses, both full-length rail strips and excluded inner-deck/wrong-side/end positions, plus actual scheduled sharks on Days 4 and 5.
- Production movePlayer timing fixture at 30/60/120 FPS: normal airtime 0.733/0.717/0.708 s, peak 0.747/0.716/0.700 m; Ctrl held from launch shortens airtime to 0.233/0.217/0.208 s; pressing Ctrl after 0.25 s also shortens the jump. Both Ctrl keys and no held-Space repeat checked.
- Actual game OpenGL fixture: port/starboard rectangles and enlarged jump prompt rendered; camera up remains world-vertical, normalized aim direction is unchanged, eye height remains above transformed feet, deck stays tilted, and marker bounds/centre align with the rule. Both comfort settings checked. Screenshots inspected.
- Full five-day scripted rendered campaign: **PASS**, including weather, all seven fish challenges/catches, shark/spear/repulsion, upgrades and ending.
- Git whitespace check passed.

Controlled fixtures do not replace native keyboard/mouse or human balance/comfort playtesting. The revised feel and increased shark frequency still need a player's assessment.
