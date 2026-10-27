# Vertical capsize correction

28 October 2026. The requested loss pose is fully vertical (90 degrees), with half the boat below the waterline. This supersedes the earlier same-day 45-degree interpretation.

The renderer now rolls around the waterline to 90 degrees. The normalized roll rate and jump impulse are halved so the boat keeps its prior angular speed and each jump its prior angular effect, while offering twice the angular recovery range. The wave duration is extended to 52 seconds so an unattended boat can reach vertical instead of ending early. Ambient rocking fades as the boat tips, keeping the vertical endpoint consistent.

Regression coverage explicitly keeps the boat alive past 45 degrees and checks loss only at the full vertical threshold, plus repeated-jump recovery and no passive recovery. The complete model suite and build results are recorded after verification.

Verified: canonical build succeeded; 56 model/input checks passed, 0 failed. No fresh native-input or visual playtest is claimed for this correction.
