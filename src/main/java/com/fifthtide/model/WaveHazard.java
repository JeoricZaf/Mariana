package com.fifthtide.model;

/** Boat-relative balance: incoming/raised side -1 = port (A), +1 = starboard (D).
 * The downhill rocking direction is the opposite side, independent of camera yaw. */
public final class WaveHazard extends Hazard {
    public static final float DURATION = 32f, CAPSIZE_DEGREES = 90f;
    public static final float BRACE_X = 0f, BRACE_Z = 1.4f;
    private static final float WARNING = 3.5f, HALF_CYCLE = 4.5f, RECOVERY_SECONDS = 10f;
    private final int initialSide, day;
    private float remaining = DURATION, danger, recovery;

    WaveHazard(int id, int day) { this(id, day, id % 2 == 0 ? -1 : 1); }
    WaveHazard(int id, int day, int side) {
        super(id, Type.WAVE, 0f, BRACE_Z);
        this.day = day;
        initialSide = side < 0 ? -1 : 1;
    }
    private float rocking() {
        return initialSide * (float)Math.cos(Math.max(0f, DURATION - remaining - WARNING) * Math.PI / HALF_CYCLE);
    }
    public int requiredSide() { return rocking() < 0 ? -1 : 1; }
    public float waveStrength() { return Math.abs(rocking()); }
    /** Renderer rotates by minus this value: the required side is raised. */
    public float signedTilt() { return -rocking() * (.10f + danger * .90f) * Math.min(1f,(DURATION-remaining)/WARNING); }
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
                // Retain the former 10% assistance as the boat's baseline stability.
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
