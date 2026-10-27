package com.fifthtide.model;

import java.util.List;

/** Immutable input/HUD snapshot. Challenge progress is a reel fill or a timing marker, in 0..1. */
public record FishingView(FishingState state, float progress, float strikeRemaining, int spotId,
                          Fish.Species species, float challengeProgress, float targetStart,
                          float targetEnd, boolean needsRelease, int presses, int pressTarget,
                          char requiredKey, float challengeElapsed, List<Float> beatTimes,
                          float beatTolerance) {
    public FishingView { beatTimes = List.copyOf(beatTimes); }
}
