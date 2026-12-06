package com.mariana.model;

/** Bucket/repair upgrade statistics; there is no mounted pump. */
public final class BilgePump {
    private int level;
    public int level() { return level; }
    public float waterPerSecond() { return 18f + level * 8f; }
    public float patchSeconds() { return 2.7f - level * .55f; }
    void restore(int level) {
        if (level < 0 || level > 2) throw new IllegalArgumentException("Invalid pump level");
        this.level = level;
    }
}
