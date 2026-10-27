package com.fifthtide.model;

/** A gust displaces the rod onto a reachable deck position until the player retrieves it. */
public final class WindHazard extends Hazard {
    private float warning = 4.5f;
    private boolean displaced;
    private float recovery;

    WindHazard(int id, float x, float z) { super(id, Type.WIND, x, z); }
    public boolean displaced() { return displaced; }
    @Override public float severity() { return displaced ? 1f : Math.max(0f, 1f - warning / 4.5f); }
    @Override public float progress() { return recovery; }
    @Override public float timeRemaining() { return displaced ? -1f : Math.max(0f, warning); }

    @Override void update(float dt, HazardContext context, boolean braced) {
        if (displaced) return;
        warning -= dt;
        if (warning <= 0f) {
            displaced = true;
            context.fisherman.displaceGear();
            context.announce("The gust blew your rod across the deck! Retrieve it before fishing again.");
            context.dog.warn("Your rod is loose on the deck!");
        }
    }

    void recover(float dt, HazardContext context) {
        if (!displaced) return;
        recovery = Math.min(1f, recovery + dt / 1.6f);
        if (recovery >= 1f) {
            context.fisherman.recoverGear();
            context.announce("Rod recovered. You can fish again.");
            resolve();
        }
    }
}
