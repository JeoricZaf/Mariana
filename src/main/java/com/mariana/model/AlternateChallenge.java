package com.mariana.model;

/** Alternate left and right as the fish darts from side to side. A repeated side loses it. */
final class AlternateChallenge extends FishingChallenge {
    private final int required;
    private final float duration;

    AlternateChallenge(int rodLevel, float effort) {
        super(Mode.ALTERNATE, rodLevel, effort);
        required = 2 * scaled(4, effort, 3);
        duration = (3f + rodLevel * .2f) * required / 8f;
    }

    @Override String instruction() { return "Alternate A and D to tire the fish."; }
    @Override float duration() { return duration; }
    @Override int requiredPresses() { return required; }
    @Override Control nextInput() { return presses % 2 == 0 ? Control.LEFT : Control.RIGHT; }
    @Override Outcome wrongInput() { return Outcome.WRONG_KEY; }
}
