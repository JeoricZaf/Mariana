package com.fifthtide.render;

/** Visual-only scoop/lift/throw timing; domain pumping stays continuous. */
public final class BucketCycle {
    private static final float PERIOD=1.25f;
    private float phase;
    public float phase() { return phase; }
    public boolean advance(float dt,boolean active) {
        if(!active) {phase=0;return false;}
        if(!Float.isFinite(dt)||dt<=0)return false;
        float previous=phase, next=phase+dt/PERIOD;
        phase=next%1f;
        return (previous<.90f&&next>=.90f)||next>=1.90f;
    }
}
