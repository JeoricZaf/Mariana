package com.fifthtide.model;

/** Sustained rain ingress and hull wear require real water-bailing responses. */
public final class TyphoonHazard extends Hazard {
    private final float duration;
    private float remaining;

    TyphoonHazard(int id, int day) {
        super(id, Type.TYPHOON, 0f, 0f);
        duration = day >= 5 ? 55f : 42f;
        remaining = duration;
    }
    @Override public float severity() { return Math.min(1f, (duration - remaining) / 9f); }
    @Override public float progress() { return 0f; }
    @Override public float timeRemaining() { return Math.max(0f, remaining); }

    @Override void update(float dt, HazardContext context, boolean braced) {
        float previous=remaining;
        remaining = Math.max(0,remaining-dt);
        float active=Math.max(0,Math.min(previous,duration-5f)-remaining);
        if (active>0) {
            context.boat.addRain(2.1f * active);
            context.boat.damageHull(.10f * active);
        }
        if (remaining <= 0f) {
            context.announce("The squall is moving past. Clear remaining water and check the hull.");
            resolve();
        }
    }
}
