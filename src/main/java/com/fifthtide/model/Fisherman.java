package com.fifthtide.model;

/** Encapsulated interaction context and heat status. There is no general health meter. */
public final class Fisherman {
    private float x;
    private float z = .4f;
    private boolean inShade;
    private boolean gearAvailable = true;
    private final HeatStatus heat = new HeatStatus();

    public float x() { return x; }
    public float z() { return z; }
    public boolean inShade() { return inShade; }
    public boolean gearAvailable() { return gearAvailable; }
    public HeatStatus heatStatus() { return heat; }

    void setPosition(float x, float z, boolean inShade) {
        if (!Float.isFinite(x) || !Float.isFinite(z)) return;
        this.x = x; this.z = z; this.inShade = inShade;
    }
    void displaceGear() { gearAvailable = false; }
    void recoverGear() { gearAvailable = true; }
    void reset() { x = 0f; z = .4f; inShade = false; gearAvailable = true; heat.reset(); }
}
