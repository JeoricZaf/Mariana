package com.fifthtide.model;

/** Composition: a boat owns independently upgradable hull, bilge kit, and crate. */
public final class Boat {
    private final Hull hull = new Hull();
    private final BilgePump pump = new BilgePump();
    private final CatchCrate crate = new CatchCrate();
    private final BoatRoof roof = new BoatRoof();
    private float flood;

    public Hull hull() { return hull; }
    public BilgePump pump() { return pump; }
    public CatchCrate crate() { return crate; }
    public BoatRoof roof() { return roof; }
    public float flood() { return flood; }
    public float durability() { return hull.durability(); }

    void addWater(float amount) {
        if (amount < 0 || !Float.isFinite(amount)) throw new IllegalArgumentException("Invalid water amount");
        flood = Math.min(100f, flood + amount * hull.waterMultiplier());
    }

    void pump(float seconds) { flood = Math.max(0f, flood - pump.waterPerSecond() * seconds); }
    void addRain(float amount) { addWater(amount * roof.rainMultiplier()); }
    void damageHull(float amount) { hull.damage(amount); }
    void repairOvernight() { hull.repairOvernight(); flood = 0f; }
    void resetWater() { flood = 0f; }
}
