package com.mariana.model;

/** Rapid clicks to tire the fish, or one quick Space tap before a small fish slips off. */
final class TapChallenge extends FishingChallenge {
    private final int required;
    private final float duration;

    TapChallenge(Mode mode, int rodLevel, float effort) {
        super(mode, rodLevel, effort);
        if (mode == Mode.MASH) {
            required = scaled(6, effort, 4);
            duration = (3f + rodLevel * .2f) * required / 6f;
        } else if (mode == Mode.SINGLE_TAP) {
            required = 1;
            duration = (2f + rodLevel * .2f) / effort;
        } else throw new IllegalArgumentException("Tap fights are MASH or SINGLE_TAP");
    }

    @Override String instruction() {
        return mode() == Mode.MASH ? "Left-click rapidly to tire the fish." : "Tap Space once before the fish escapes.";
    }

    @Override float duration() { return duration; }
    @Override int requiredPresses() { return required; }
    @Override Control nextInput() { return mode() == Mode.MASH ? Control.USE : Control.SPACE; }
}
