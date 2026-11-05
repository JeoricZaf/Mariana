package com.fifthtide.model;

public final class FishingRod {
    private int level;
    public int level() { return level; }
    public float reelSpeed() { return 2.8f + level * .4f; }
    public float attractionRadius() { return 2.4f + level * .3f; }
    public float strikeWindow() { return 1.15f + level * .23f; }
    void restore(int level) {
        if (level < 0 || level > 2) throw new IllegalArgumentException("Invalid rod level");
        this.level = level;
    }
}
