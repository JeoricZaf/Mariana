package com.fifthtide.model;

/** A lateral balance challenge. Standing under the roof does not solve it. */
public final class WaveHazard extends Hazard {
    private static final float DURATION = 13f;
    private static final float WARNING = 3.5f;
    private final int side;
    private final int day;
    private float remaining = DURATION;
    private float tilt;
    private float balancedFor;

    WaveHazard(int id, int day) { this(id, day, id % 2 == 0 ? -1 : 1); }
    WaveHazard(int id, int day, int requiredSide) {
        super(id, Type.WAVE, requiredSide < 0 ? -2.4f : 2.4f, -.5f);
        this.day = day;
        side = requiredSide < 0 ? -1 : 1;
    }

    public int requiredSide() { return side; }
    public float signedTilt() { return -side * tilt; }
    @Override public float severity() { return tilt; }
    @Override public float progress() { return Math.min(1f, balancedFor / 2.6f); }
    @Override public float timeRemaining() { return Math.max(0f, remaining); }

    @Override void update(float dt, HazardContext context, boolean ignoredBrace) {
        remaining -= dt;
        if (remaining > DURATION - WARNING) return;
        boolean counterweight = context.fisherman.x() * side >= 1.25f;
        if (counterweight) {
            balancedFor += dt;
            tilt = Math.max(0f, tilt - dt * .32f);
        } else {
            balancedFor = Math.max(0f, balancedFor - dt * .5f);
            tilt = Math.min(1f, tilt + dt * (.12f + day * .009f) * (1f - context.dog.balanceAssist()));
        }
        if (balancedFor >= 2.6f) {
            context.boat.addWater(2f);
            context.announce("The boat is level. You and Bantay rode out the wave.");
            resolve();
        } else if (tilt >= 1f || (remaining <= 0f && tilt > .78f)) {
            context.fatal("The boat capsized. Move to the indicated side to counterbalance the next wave.");
            resolve();
        } else if (remaining <= 0f) {
            context.boat.addWater(9f);
            context.boat.damageHull(5f);
            context.announce("The wave passed, but water came aboard. Bail it out.");
            resolve();
        }
    }
}
