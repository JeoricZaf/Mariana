package com.fifthtide.debug;

/** One simulation decision per rendered frame; never accumulates wall time. */
public final class DebugClock {
    public static final float STEP = 1f / 60f;
    private boolean frozen = true;
    private int pending;
    private long steps;
    public boolean frozen() { return frozen; }
    public long steps() { return steps; }
    public double time() { return steps / 60.0; }
    public void setFrozen(boolean frozen) { this.frozen = frozen; if (!frozen) pending = 0; }
    public void toggleFrozen() { setFrozen(!frozen); }
    public void requestSteps(int count) {
        if (!frozen || count < 1 || count > 600 || pending != 0) throw new IllegalArgumentException("Steps require a frozen clock and count 1..600");
        pending = count;
    }
    public void cancelSteps() { frozen = true; pending = 0; }
    public int pending() { return pending; }
    public float nextDelta(boolean allowed) {
        if (!allowed || (frozen && pending == 0)) return 0f;
        if (frozen) pending--;
        steps++;
        return STEP;
    }
    public void reset() { frozen = true; pending = 0; steps = 0; }
}
