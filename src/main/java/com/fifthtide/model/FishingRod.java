package com.fifthtide.model;

public final class FishingRod {
    private int level;
    public int level() { return level; }
    public float waitMultiplier() { return 1f - level * .14f; }
    public float strikeWindow() { return .85f + level * .23f; }
    void restore(int level) {
        if (level < 0 || level > 2) throw new IllegalArgumentException("Invalid rod level");
        this.level = level;
    }
}
