package com.fifthtide.model;

/** Direct sun adds a specific fatal heat status; roof shade removes it. */
public final class HeatwaveHazard extends Hazard {
    private final float duration = 36f;
    private float remaining = duration;

    HeatwaveHazard(int id) { super(id, Type.HEATWAVE, 0f, 2.5f); }
    @Override public float severity() { return Math.min(1f, (duration - remaining) / 8f); }
    @Override public float progress() { return 0f; }
    @Override public float timeRemaining() { return Math.max(0f, remaining); }

    @Override void update(float dt, HazardContext context, boolean ignoredBrace) {
        remaining -= dt;
        if (remaining < duration - 4f && !context.fisherman.inShade())
            context.fisherman.heatStatus().expose(4.5f * dt);
        if (remaining <= 0f) {
            context.announce("The intense heat is easing. Rest in shade if you still feel overheated.");
            resolve();
        }
    }
}
