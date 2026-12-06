package com.mariana.model;

/** Boat-relative balance against a seeded set of two to five crests. Each set bit marks a port-side crest. */
public final class WaveHazard extends Hazard {
    public static final float DURATION = 32f, CAPSIZE_DEGREES = 90f;
    public static final float BRACE_X = 0f, BRACE_Z = 1.4f;
    public static final int CREST_COUNT = 5;
    public static final float FIRST_IMPACT = 3.5f, IMPACT_SPACING = 3f;
    private static final float CUE_LEAD = 1.35f, FAILED_BRACE_TILT = .20f, FATAL_TILT = .50f;
    private final int portMask, crestCount;
    private float remaining = DURATION, braceSeconds;
    private int capsizeSide, impacts, failedBraces;

    WaveHazard(int id, int day, int portMask) {
        this(id, day, portMask, CREST_COUNT);
    }

    WaveHazard(int id, int day, int portMask, int crestCount) {
        super(id, Type.WAVE, 0f, BRACE_Z);
        if (crestCount < 2 || crestCount > CREST_COUNT) throw new IllegalArgumentException("Wave count must be 2..5");
        this.portMask = portMask;
        this.crestCount = crestCount;
    }

    public static float impactTime(int crest) { return FIRST_IMPACT + crest * IMPACT_SPACING; }
    public static int crestSide(int portMask, int crest) { return (portMask & (1 << crest)) == 0 ? 1 : -1; }
    public int crestCount() { return crestCount; }
    static int rollCrestCount(java.util.Random random) {
        int count = 2;
        if (random.nextFloat() < .75f) {
            count++;
            while (count < CREST_COUNT && random.nextFloat() < .33f) count++;
        }
        return count;
    }
    int portMask() { return portMask; }
    float elapsed() { return DURATION - remaining; }

    public int requiredSide() {
        int nextCue = (int)Math.floor((elapsed() - FIRST_IMPACT + CUE_LEAD) / IMPACT_SPACING);
        return crestSide(portMask, Math.max(0, Math.min(crestCount - 1, nextCue)));
    }

    private int nearestCrest() {
        return Math.max(0, Math.min(crestCount - 1, Math.round((elapsed() - FIRST_IMPACT) / IMPACT_SPACING)));
    }
    int impactSide() { return crestSide(portMask, nearestCrest()); }
    public float waveStrength() { return strength(nearestCrest()); }

    private float strength(int crest) {
        float distance = (elapsed() - impactTime(crest)) / .76f;
        return (float)Math.exp(-distance * distance);
    }

    /** Opposite-side crests change the visible roll without erasing accumulated instability. */
    public float signedTilt() {
        if(capsizeSide!=0)return -capsizeSide*severity();
        float pressure = 0f;
        for (int crest = 0; crest < crestCount; crest++) pressure -= crestSide(portMask, crest) * strength(crest);
        return pressure*Math.max(.19f,severity());
    }
    @Override public float severity() { return failedBraces*FAILED_BRACE_TILT; }
    @Override public float progress() { return (impacts-failedBraces)/(float)crestCount; }
    @Override public float timeRemaining() { return Math.max(0f, remaining); }

    @Override void update(float dt, HazardContext context, boolean ignoredShade) {
        if (resolved()) return;
        // Match production substeps even when a test/tool advances the hazard directly.
        float left = dt;
        while (left > .00001f && !resolved()) {
            float step = Math.min(.05f, left);
            left -= step;
            remaining -= step;
            if (impacts < crestCount) {
                float peak=impactTime(impacts);
                if (elapsed() >= peak-.6f && context.waveBraced && context.balanceInput==crestSide(portMask,impacts))
                    braceSeconds+=step;
                if (elapsed() >= peak) {
                    boolean properlyBraced=braceSeconds>=.4f;
                    context.boat.addWaveWater(properlyBraced);
                    if (!properlyBraced) {
                        failedBraces++;
                        context.damageHull(10f,GameSession.FailureCause.WAVE);
                    }
                    braceSeconds=0f;
                    impacts++;
                }
            }
            if (severity() > FATAL_TILT) {
                capsizeSide=crestSide(portMask,impacts-1);
                context.fatal("The boat capsized. Hold E to brace and hold the indicated A or D against the roll.");
                resolve();
            } else if (elapsed() >= impactTime(crestCount - 1) + 1.5f) {
                context.announce(failedBraces==0?"The boat is level. You can move freely again."
                    :"The wave passed. Use the bucket to clear the water.");
                resolve();
            }
        }
    }
}
