package com.fifthtide.model;

/** A circling shark warns before biting the hull; two deliberate spear strikes repel it. */
public final class SharkHazard extends Hazard {
    private static final float FIRST_BITE = 5f;
    private static final float BITE_INTERVAL = 4f;
    private static final float STRIKE_COOLDOWN = .65f;
    private float nextBite = FIRST_BITE;
    private float cooldown;
    private float biteFlash;
    private int strikes;
    private boolean warned, bitten;

    SharkHazard(int id, float x, float z) { super(id, Type.SHARK, x, z); }

    @Override public float severity() {
        return Math.max(biteFlash, Math.max(0f, 1f - nextBite / (bitten ? BITE_INTERVAL : FIRST_BITE)));
    }
    @Override public float progress() { return strikes / 2f; }
    @Override public float timeRemaining() { return Math.max(0f, nextBite); }

    @Override void update(float dt, HazardContext context, boolean braced) {
        if (resolved()) return;
        if (!warned) {
            warned = true;
            context.announce("Shark alongside! Put your line away, approach its rail, and spear it twice.");
            context.dog.warn("Shark beside the boat! Use your spear!");
        }
        cooldown = Math.max(0f, cooldown - dt);
        biteFlash = Math.max(0f, biteFlash - dt * 2f);
        nextBite -= dt;
        if (nextBite <= 0f) {
            context.boat.damageHull(8f);
            context.announce("The shark bit the hull! Spear it twice before the next bite.");
            context.dog.warn("The shark is biting the hull!");
            nextBite += BITE_INTERVAL;
            bitten = true;
            biteFlash = 1f;
        }
    }

    /** Session validates reach and free hands; cooldown prevents rapid repeated input. */
    boolean spear() {
        if (resolved() || cooldown > 0f) return false;
        strikes++;
        cooldown = STRIKE_COOLDOWN;
        if (strikes >= 2) resolve();
        return true;
    }
}
