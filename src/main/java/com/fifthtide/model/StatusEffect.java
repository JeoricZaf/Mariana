package com.fifthtide.model;

/** A specific temporary condition, deliberately separate from general health. */
public abstract class StatusEffect {
    private float intensity;
    public final float intensity() { return intensity; }
    public final boolean fatal() { return intensity >= 100f; }
    protected final void increase(float amount) { intensity = Math.min(100f, intensity + Math.max(0f, amount)); }
    protected final void decrease(float amount) { intensity = Math.max(0f, intensity - Math.max(0f, amount)); }
    final void reset() { intensity = 0f; }
    public abstract String name();
}
