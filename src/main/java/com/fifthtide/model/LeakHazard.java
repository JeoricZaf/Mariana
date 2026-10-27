package com.fifthtide.model;

public final class LeakHazard extends Hazard {
    private final float rate;
    private float age;
    private float repairProgress;

    LeakHazard(int id, float x, float z, int day) {
        super(id, Type.LEAK, x, z);
        rate = .50f + day * .075f;
    }

    @Override public float severity() { return Math.min(1f, .35f + age / 55f); }
    @Override public float progress() { return repairProgress; }
    @Override public float timeRemaining() { return -1f; }

    @Override void update(float dt, HazardContext context, boolean braced) {
        age += dt;
        context.boat.addWater(rate * (.65f + severity() * .55f) * dt);
    }

    void patch(float dt, HazardContext context) {
        repairProgress = Math.min(1f, repairProgress + dt / context.boat.pump().patchSeconds());
        if (repairProgress >= 1f) {
            resolve();
            context.announce("Hull seam patched. The leak has stopped.");
        }
    }
}
