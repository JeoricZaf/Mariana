package com.fifthtide.render;

/**
 * Visual-only scoop/lift/throw timing and grip path; domain pumping stays continuous.
 * Overlapping ramps keep one continuous curve: a low bowl through the flood, a steep rise,
 * a rising diagonal carried over the gunwale as water launches off the rim.
 */
public final class BucketCycle {
    static final float PERIOD=1.25f;
    static final float POUR_START=.52f, POUR_END=.72f;
    private static final float APEX_Y=2.30f, POUR_X=1.65f;
    private float phase;
    public float phase() { return phase; }
    static float ramp(float phase,float start,float end) {
        float t=Math.max(0,Math.min(1,(phase-start)/(end-start)));
        return t*t*(3-2*t);
    }
    private static float softRamp(float phase,float start,float end) {
        float t=Math.max(0,Math.min(1,(phase-start)/(end-start)));
        return t*t*t*(10+t*(-15+6*t));
    }
    // Both axes brake together, then carry a few centimetres past the crest before settling.
    private static float followThrough(float p) {return softRamp(p,.54f,.64f)-softRamp(p,.64f,.76f);}
    public boolean advance(float dt,boolean active) {
        if(!active) {phase=0;return false;}
        if(!Float.isFinite(dt)||dt<=0)return false;
        float previous=phase, next=phase+dt/PERIOD;
        phase=next%1f;
        return (previous<.90f&&next>=.90f)||next>=1.90f;
    }
    /** 0 at the inboard grip, 1 over the side; negative is the inboard entry before the sweep. */
    static float reach(float p) {return -.20f+.24f*ramp(p,.02f,.38f)+.96f*softRamp(p,.36f,.62f)+.03f*followThrough(p)-1.2f*ramp(p,.82f,.97f);}
    private static float swing(float p) {return .60f*softRamp(p,.20f,.44f)+.40f*softRamp(p,.36f,.62f);}
    private static float lift(float p) {return .32f*(1-ramp(p,0,.16f))+swing(p)-.68f*ramp(p,.84f,1);}
    static float gripX(float p,float inboard,float side) {return inboard+(side*POUR_X-inboard)*reach(p);}
    // Default first-person forward is -Z; the old +Z arc disappeared behind the player.
    static float gripZ(float p,float playerZ) {return playerZ-1.6f-.4f*reach(p);}
    static float gripY(float p,float scoopY) {
        return scoopY+(APEX_Y-scoopY)*lift(p)+.015f*followThrough(p);
    }
    /** Grip height at the bottom of the bowl: deep enough to sink the mouth, never through the floor. */
    static float scoopY(float floodHeight) {return Math.max(1.20f,floodHeight+.33f);}
    /** Degrees the mouth leans outboard from upright; past 90 it faces downward. */
    static float tilt(float p) {
        return 115-35*ramp(p,0,.16f)-60*swing(p)-2*followThrough(p)+95*ramp(p,.90f,1);
    }
}
