package com.mariana.model;

/** Boat-relative balance against five crests. Each set bit marks a port-side crest. */
public final class WaveHazard extends Hazard {
    public static final float DURATION = 32f, CAPSIZE_DEGREES = 90f;
    public static final float BRACE_X = 0f, BRACE_Z = 1.4f;
    public static final int CREST_COUNT = 5;
    public static final float FIRST_IMPACT = 3.5f, IMPACT_SPACING = 3f;
    private static final float CUE_LEAD = 1.35f, RECOVERY_SECONDS = 10f;
    private static final float LAST_IMPACT_END = impactTime(CREST_COUNT - 1) + 1.5f;
    private final int portMask, day;
    private float remaining = DURATION, danger, recovery;
    private int capsizeSide;

    WaveHazard(int id, int day, int portMask) {
        super(id, Type.WAVE, 0f, BRACE_Z);
        this.day = day;
        this.portMask = portMask;
    }

    public static float impactTime(int crest) { return FIRST_IMPACT + crest * IMPACT_SPACING; }
    public static int crestSide(int portMask, int crest) { return (portMask & (1 << crest)) == 0 ? 1 : -1; }
    int portMask() { return portMask; }
    float elapsed() { return DURATION - remaining; }

    public int requiredSide() {
        int nextCue = (int)Math.floor((elapsed() - FIRST_IMPACT + CUE_LEAD) / IMPACT_SPACING);
        return crestSide(portMask, Math.max(0, Math.min(CREST_COUNT - 1, nextCue)));
    }

    private int nearestCrest() {
        return Math.max(0, Math.min(CREST_COUNT - 1, Math.round((elapsed() - FIRST_IMPACT) / IMPACT_SPACING)));
    }
    int impactSide() { return crestSide(portMask, nearestCrest()); }
    public float waveStrength() { return strength(nearestCrest()); }

    private float strength(int crest) {
        float distance = (elapsed() - impactTime(crest)) / .76f;
        return (float)Math.exp(-distance * distance);
    }

    /** Blend the pressure from passing crests and keep the capsize roll on the failing side. */
    public float signedTilt() {
        float pressure = 0f;
        for (int crest = 0; crest < CREST_COUNT; crest++) pressure -= crestSide(portMask, crest) * strength(crest);
        float capsize = Math.max(0f, (danger - .90f) / (1f - .90f));
        return pressure * (.19f + danger * .81f) * (1f - capsize) - capsizeSide * capsize;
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
            if (elapsed() < FIRST_IMPACT) continue;
            int required = requiredSide();
            boolean correct = context.waveBraced && context.balanceInput == required;
            if (correct) {
                recovery = Math.min(RECOVERY_SECONDS, recovery + step);
                danger = Math.max(0f, danger - step * .10f);
            } else {
                recovery = Math.max(0f, recovery - step * .25f);
                float wrong = context.waveBraced && context.balanceInput != 0 ? 1.5f : 1f;
                // The .90 factor is a 10% baseline stability assist.
                float nextDanger = Math.min(1f, danger + step * (.04f + day * .002f) * wrong * .90f);
                if (danger <= .90f && nextDanger > .90f) capsizeSide = required;
                danger = nextDanger;
            }
            if (elapsed() >= LAST_IMPACT_END && recovery >= RECOVERY_SECONDS && danger <= .06f) {
                context.boat.addWater(2f);
                context.announce("The boat is level. You can move freely again.");
                resolve();
            } else if (danger >= 1f) {
                context.fatal("The boat capsized. Press E to brace, then hold the indicated A or D against the roll.");
                resolve();
            } else if (remaining <= 0f) {
                context.boat.addWater(9f);
                context.boat.damageHull(5f);
                context.announce("The wave passed. Use the bucket to clear the water.");
                resolve();
            }
        }
    }
}
