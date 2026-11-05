package com.fifthtide.model;

public final class CrateHazard extends Hazard {
    private final float warning;
    private float remaining;
    private float secureProgress;

    CrateHazard(int id, CatchCrate crate) {
        super(id, Type.CRATE, BoatDeck.CRATE_X, BoatDeck.CRATE_Z);
        warning = crate.warningSeconds();
        remaining = warning;
    }

    @Override public float severity() { return 1f - Math.max(0f, remaining) / warning; }
    @Override public float progress() { return secureProgress; }
    @Override public float timeRemaining() { return Math.max(0f, remaining); }

    @Override void update(float dt, HazardContext context, boolean braced) {
        remaining -= dt;
        if (remaining <= 0f) {
            int lost = context.loseCatch(context.boat.crate().lossFraction());
            context.announce(lost == 0 ? "The empty crate slipped, but you lost no fish."
                : "The crate slipped! " + lost + (lost == 1 ? " fish was" : " fish were") + " washed away.");
            resolve();
        }
    }

    void secure(float dt, HazardContext context) {
        secureProgress = Math.min(1f, secureProgress + dt / context.boat.crate().secureSeconds());
        if (secureProgress >= 1f) {
            resolve();
            context.announce("Catch crate secured. Your fish are safe.");
        }
    }
}
