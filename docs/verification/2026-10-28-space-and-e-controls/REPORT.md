# Fishing and E tool controls

28 October 2026. Supersedes the earlier same-day left-click fishing minigame bindings.

- Aim at a shoal with the rod selected, then left click or press E to cast.
- Space handles tap, hold, timing, mash and rhythm fishing minigames. Mouse clicks and E do not substitute for Space. Anchovy letters and mackerel A/D remain distinct prompts.
- Space jumps only when not fishing. Q or another hotbar tool puts the line away before jumping.
- Left click or E uses the spear; hold either input for bucket bailing, hammer repairs or securing the crate. Menu/tool-change release guards apply to both E and mouse input.
- Updated in-game prompts, help, README and current project instructions.

Canonical Java build and model/input suite: 56 passed, 0 failed.

ToolInputCheck calls the actual production sampleFishingButtons, movePlayer and handleInteraction methods with controlled input state and no native window. All 14 assertions passed: E and mouse casting; mouse/E do not answer a tap minigame; Space catches without jumping/cancelling; mouse cannot hold-reel; Space reels a bream; E bails, patches, secures the crate and thrusts the spear. The source fixture is included for reproduction with the compiled game and bundled libraries. This is a production-method input check, not native keyboard/mouse or human playtesting.