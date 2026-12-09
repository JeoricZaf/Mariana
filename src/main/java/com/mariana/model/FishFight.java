package com.mariana.model;

import java.util.List;
import java.util.Random;

/**
 * How a species fights once hooked: its usual challenge, the rarer ones it sometimes gives,
 * and how hard it runs on a tension line (0 never runs, 1 a tuna's long runs).
 */
public record FishFight(FishingChallenge.Mode usual, List<FishingChallenge.Mode> sometimes, float runs) {
    /** Chance in 10 that a fish gives its usual fight. */
    static final int USUAL_IN_TEN = 7;

    public FishFight {
        if (usual == null || usual == FishingChallenge.Mode.NONE) throw new IllegalArgumentException("A fight needs a usual mode");
        sometimes = List.copyOf(sometimes);
        if (sometimes.contains(FishingChallenge.Mode.NONE) || sometimes.contains(usual))
            throw new IllegalArgumentException("Rarer modes must differ from the usual one");
        if (!Float.isFinite(runs) || runs < 0f || runs > 1f) throw new IllegalArgumentException("Run strength is 0..1");
    }

    static FishFight of(FishingChallenge.Mode usual, float runs, FishingChallenge.Mode... sometimes) {
        return new FishFight(usual, List.of(sometimes), runs);
    }

    public List<FishingChallenge.Mode> modes() {
        var all = new java.util.ArrayList<FishingChallenge.Mode>();
        all.add(usual);
        all.addAll(sometimes);
        return List.copyOf(all);
    }

    FishingChallenge.Mode pick(Random random) {
        if (sometimes.isEmpty() || random.nextInt(10) < USUAL_IN_TEN) return usual;
        return sometimes.get(random.nextInt(sometimes.size()));
    }
}
