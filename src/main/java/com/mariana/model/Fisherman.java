package com.mariana.model;

/** Encapsulated interaction context and heat status. There is no general health meter. */
public final class Fisherman {
    private float x;
    private float z = .4f;
    private boolean inShade;
    private final HeatStatus heat = new HeatStatus();

    public float x() { return x; }
    public float z() { return z; }
    public boolean inShade() { return inShade; }
    public HeatStatus heatStatus() { return heat; }

    void setPosition(float x, float z, boolean inShade) {
        if (!Float.isFinite(x) || !Float.isFinite(z)) return;
        this.x = x; this.z = z; this.inShade = inShade;
    }
    void reset() { x = 0f; z = .4f; inShade = false; heat.reset(); }
}
