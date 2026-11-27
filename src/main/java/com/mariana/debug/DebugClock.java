package com.mariana.debug;

/** One simulation decision per rendered frame; never accumulates wall time. */
public final class DebugClock {
    public static final float STEP = 1f / 60f;
    private boolean frozen = true;
    private int pending;
    private float speed=1; private double accumulator;
    public float speed(){return speed;}
    public void speed(float value){if(!Float.isFinite(value)||value<.05f||value>1)throw new IllegalArgumentException("speed requires .05..1");speed=value;accumulator=0;}
    private long steps;
    private double simulationSeconds;
    public boolean frozen() { return frozen; }
    public long steps() { return steps; }
    public double time() { return simulationSeconds; }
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
        if (!frozen) {accumulator+=speed;if(accumulator<1)return 0;accumulator-=1;}
        if (frozen) pending--;
        steps++;
        simulationSeconds+=STEP;
        return STEP;
    }
    /** Normal sandbox play keeps the game's wall-clock pacing; paused steps remain exactly 60 Hz. */
    public float liveDelta(float seconds,boolean allowed) {
        if(frozen)return nextDelta(allowed);
        if(!allowed||!Float.isFinite(seconds)||seconds<=0f)return 0;
        float delta=Math.min(seconds,.05f)*speed;
        steps++;simulationSeconds+=delta;
        return delta;
    }
    public void reset() { frozen = true; pending = 0; steps = 0; accumulator=0; simulationSeconds=0; }
}
