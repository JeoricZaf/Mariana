package com.fifthtide.model;

/** The fabric roof supplies shade; stronger cloth also limits typhoon rain ingress. */
public final class BoatRoof {
    private int level;
    public int level() { return level; }
    public float coolingPerSecond() { return 8f + level * 3f; }
    public float rainMultiplier() { return 1f - level * .15f; }
    void restore(int level) {
        if (level < 0 || level > 2) throw new IllegalArgumentException("Invalid roof level");
        this.level = level;
    }
}
