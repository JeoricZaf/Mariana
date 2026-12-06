package com.mariana.model;

public final class Hull {
    private int level;
    private float durability = 100f;
    public int level() { return level; }
    public float durability() { return durability; }
    public float waterMultiplier() { return 1f - .20f * level; }
    void damage(float amount) {
        if (!Float.isFinite(amount) || amount < 0f) throw new IllegalArgumentException("Invalid hull damage");
        durability = Math.max(0f, durability - amount * (1f - level * .15f));
    }
    void repair(float amount) {
        if (!Float.isFinite(amount) || amount < 0f) throw new IllegalArgumentException("Invalid hull repair");
        durability = Math.min(100f, durability + amount);
    }
    void repairOvernight() { durability = 100f; }
    void restore(int level) {
        if (level < 0 || level > 2) throw new IllegalArgumentException("Invalid hull level");
        this.level = level;
    }
}
