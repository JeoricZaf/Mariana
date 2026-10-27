package com.fifthtide.model;

/** Sustained rain ingress and hull wear require real water-bailing responses. */
public final class TyphoonHazard extends Hazard {
    private final float duration;
    private float remaining;

    TyphoonHazard(int id, int day) {
        super(id, Type.TYPHOON, -2.7f, 3.6f);
        duration = day >= 5 ? 55f : 42f;
        remaining = duration;
    }
    @Override public float severity() { return Math.min(1f, (duration - remaining) / 9f); }
    @Override public float progress() { return 0f; }
    @Override public float timeRemaining() { return Math.max(0f, remaining); }

    @Override void update(float dt, HazardContext context, boolean braced) {
        remaining -= dt;
        if (remaining < duration - 5f) {
            context.boat.addRain(2.1f * dt);
            context.boat.damageHull(.10f * dt);
        }
        if (remaining <= 0f) {
            context.announce("The squall is moving past. Clear remaining water and check the hull.");
            resolve();
        }
    }
}
