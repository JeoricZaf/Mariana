package com.fifthtide.model;

import java.util.Random;

/** Keeps encounter generation and species timing out of the input and render layers. */
public final class Ocean {
    private Random random;
    Ocean(long seed) { reset(seed); }
    void reset(long seed) { random = new Random(seed); }

    Fish.Species nextSpecies() {
        float chance = random.nextFloat();
        // Preserve the overall common/uncommon/rare odds, sharing each tier evenly.
        if (chance < .16f) return Fish.Species.SMALL;
        if (chance < .32f) return Fish.Species.SARDINE;
        if (chance < .48f) return Fish.Species.ANCHOVY;
        if (chance < .61f) return Fish.Species.MEDIUM;
        if (chance < .74f) return Fish.Species.MACKEREL;
        return chance < .87f ? Fish.Species.SNAPPER : Fish.Species.LARGE;
    }

    char nextChallengeKey() { return "FGHJKL".charAt(random.nextInt(6)); }

    float biteWait(FishingRod rod) {
        // Draw once per cast: an immediate bite is possible, and no wait exceeds ten seconds.
        // Keep upgraded rods' existing faster-bite benefit within that bound.
        return random.nextFloat() * 10f * rod.waitMultiplier();
    }

    float strikeWindow(Fish.Species species, FishingRod rod) {
        return species.hookWindowMultiplier() * rod.strikeWindow();
    }
}
