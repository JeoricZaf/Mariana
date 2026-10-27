# Quick hops and missing-item hotbar

28 October 2026.

Jump launch speed stays at 3.7 m/s. Rising gravity is 18 m/s2 and falling gravity is 36 m/s2, giving a shorter hop with a faster drop. Wave recovery cooldown is 0.30 seconds so each completed fast hop can help; holding Space still cannot repeat a jump.

The wind-displaced rod retains its hotbar box and selection border but shows no name or number until recovered. The model's existing gear availability controls the display, so the rod reappears as soon as recovery completes. Other tool slots stay visible.

Canonical build and custom model/input suite: 56 passed, 0 failed. Wave regression also checks a second recovery impulse after 0.4 seconds.

A controlled fixture called the production movePlayer integration at three frame rates:

| Rate | Airtime | Peak |
| --- | --- | --- |
| 30 FPS | 0.400 s | 0.443 m |
| 60 FPS | 0.383 s | 0.412 m |
| 120 FPS | 0.367 s | 0.396 m |

QuickHopCheck.java reuses the helper fixture in the earlier Space/E report. Native-input playtesting and subjective jump feel were not verified in this check. The low-impact hotbar conditional was inspected against the existing wind displacement/recovery state checks.