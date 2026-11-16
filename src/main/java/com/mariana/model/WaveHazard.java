package com.mariana.model;

/** Boat-relative balance: incoming/raised side -1 = port (A), +1 = starboard (D).
 * All three impacts arrive from the chosen side, independent of camera yaw. */
public final class WaveHazard extends Hazard {
    public static final float DURATION = 32f, CAPSIZE_DEGREES = 90f;
    public static final float BRACE_X = 0f, BRACE_Z = 1.4f;
    private static final float WARNING = 3.5f, IMPACT_SPACING = 4f, RECOVERY_SECONDS = 10f;
    private final int initialSide, day;
    private float remaining = DURATION, danger, recovery;

    WaveHazard(int id, int day) { this(id, day, id % 2 == 0 ? -1 : 1); }
    WaveHazard(int id, int day, int side) {
        super(id, Type.WAVE, 0f, BRACE_Z);
        this.day = day;
        initialSide = side < 0 ? -1 : 1;
    }
    int initialSide() { return initialSide; }
    public int requiredSide() { return initialSide; }

    public float waveStrength() {
        float age=DURATION-remaining;
        float strength=0f;
        for (int crest=0;crest<3;crest++) {
            float distance=(age-WARNING-crest*IMPACT_SPACING)/.76f;
            strength=Math.max(strength,(float)Math.exp(-distance*distance));
        }
        return strength;
    }

    /** The hull banks away from the side receiving the three impacts. */
    public float signedTilt() {
        float strength=Math.max(waveStrength(),Math.max(0f,(danger-.90f)*10f));
        return -initialSide*strength*(.19f+danger*.81f);
    }
    @Override public float severity() { return danger; }
    @Override public float progress() { return Math.min(1f, recovery / RECOVERY_SECONDS); }
    @Override public float timeRemaining() { return Math.max(0f, remaining); }

    @Override void update(float dt, HazardContext context, boolean ignoredShade) {
        if (resolved()) return;
        // Match production substeps even when a test/tool advances the hazard directly.
        float left = dt;
        while (left > .00001f && !resolved()) {
            float step = Math.min(.05f, left);
            left -= step;
            remaining -= step;
            if (remaining > DURATION - WARNING) continue;
            boolean correct = context.waveBraced && context.balanceInput == requiredSide();
            if (correct) {
                recovery = Math.min(RECOVERY_SECONDS, recovery + step);
                danger = Math.max(0f, danger - step * .10f);
            } else {
                recovery = Math.max(0f, recovery - step * .25f);
                float wrong = context.waveBraced && context.balanceInput != 0 ? 1.5f : 1f;
                // The .90 factor is a 10% baseline stability assist.
                danger = Math.min(1f, danger + step * (.04f + day * .002f) * wrong * .90f);
            }
            if (recovery >= RECOVERY_SECONDS && danger <= .06f) {
                context.boat.addWater(2f);
                context.announce("The boat is level. Release E to free your hands.");
                resolve();
            } else if (danger >= 1f) {
                context.fatal("The boat capsized. Hold E to grip both inside rails, then hold the indicated A or D against the roll.");
                resolve();
            } else if (remaining <= 0f) {
                context.boat.addWater(9f);
                context.boat.damageHull(5f);
                context.announce("The wave passed. Release E; use the bucket to clear the water.");
                resolve();
            }
        }
    }
}
