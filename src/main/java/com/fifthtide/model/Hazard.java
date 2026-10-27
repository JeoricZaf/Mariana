package com.fifthtide.model;

/** Inheritance + polymorphism: one update loop invokes different disaster behavior. */
public abstract class Hazard {
    public enum Type { LEAK, WAVE, CRATE, WIND, HEATWAVE, TYPHOON, SHARK }

    private final int id;
    private final Type type;
    private final float x;
    private final float z;
    private boolean resolved;

    protected Hazard(int id, Type type, float x, float z) {
        this.id = id;
        this.type = type;
        this.x = x;
        this.z = z;
    }

    public final int id() { return id; }
    public final Type type() { return type; }
    public final float x() { return x; }
    public final float z() { return z; }
    public final boolean resolved() { return resolved; }
    protected final void resolve() { resolved = true; }
    public abstract float severity();
    public abstract float progress();
    public abstract float timeRemaining();
    abstract void update(float dt, HazardContext context, boolean braced);
    public final HazardView view() {
        return new HazardView(id, type, x, z, severity(), progress(), timeRemaining());
    }
}
