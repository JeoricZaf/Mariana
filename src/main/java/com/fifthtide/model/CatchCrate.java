package com.fifthtide.model;

public final class CatchCrate {
    private int level;
    public int level() { return level; }
    public float warningSeconds() { return 12f + level * 3f; }
    public float secureSeconds() { return 2.5f - level * .45f; }
    public float lossFraction() { return .40f - level * .10f; }
    void restore(int level) {
        if (level < 0 || level > 2) throw new IllegalArgumentException("Invalid crate level");
        this.level = level;
    }
}
