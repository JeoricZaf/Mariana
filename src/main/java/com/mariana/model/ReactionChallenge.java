package com.mariana.model;

/** Press the one shown letter before the fish escapes. Any other letter loses it. */
final class ReactionChallenge extends FishingChallenge {
    private final Control key;
    private final float duration;

    ReactionChallenge(int rodLevel, float effort, int reactionSeed) {
        super(Mode.RANDOM_KEY, rodLevel, effort);
        key = REACTION_KEYS.get(Math.floorMod(reactionSeed, REACTION_KEYS.size()));
        duration = (2f + rodLevel * .2f) / effort;
    }

    @Override String instruction() { return "Press the shown key before the fish escapes."; }
    @Override float duration() { return duration; }
    @Override Control nextInput() { return key; }
    @Override Outcome wrongInput() { return Outcome.WRONG_KEY; }
}
