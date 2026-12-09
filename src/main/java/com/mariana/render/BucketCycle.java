package com.mariana.render;

/**
 * Visual-only scoop/lift/throw timing and grip path; domain pumping stays continuous.
 */
public final class BucketCycle {
    static final float PERIOD=1.25f;
    static final float POUR_START=.52f, POUR_END=.72f;
    private static final float APEX_Y=2.40f, POUR_X=1.65f;
    private float phase;
    private boolean scooping, scoopStarted, pourStarted;
    public float phase() { return phase; }
    public boolean scoopStarted() { return scoopStarted; }
    public boolean pourStarted() { return pourStarted; }
    static float ramp(float phase,float start,float end) {
        float t=Math.max(0,Math.min(1,(phase-start)/(end-start)));
        return t*t*(3-2*t);
    }
    private static float softRamp(float phase,float start,float end) {
        float t=Math.max(0,Math.min(1,(phase-start)/(end-start)));
        return t*t*t*(10+t*(-15+6*t));
    }
    private static float followThrough(float p) {return softRamp(p,.54f,.64f)-softRamp(p,.64f,.76f);}
    /** A scoop under way: it keeps going to the end of its throw even if bailing stops mid-stroke. */
    public boolean running() { return scooping; }
    /** Stops at once: the tool was put away, Carlo braced, or a film took over. */
    public void reset() { phase=0; scooping=false; scoopStarted=pourStarted=false; }
    /**
     * {@code active} is whether Carlo is bailing this frame. A stroke that has started always plays to
     * its end, so a short click, a frame without a fixed step, or the last water leaving the bilge never
     * cuts the scoop off; once it wraps, it rests until bailing resumes.
     */
    public boolean advance(float dt,boolean active) {
        scoopStarted=pourStarted=false;
        if(!active&&!scooping) {phase=0;return false;}
        if(!Float.isFinite(dt)||dt<=0)return false;
        float previous=phase, next=phase+dt/PERIOD;
        if(!active&&next>=1f) {
            pourStarted=crossed(previous,Math.min(next,.999f),POUR_START);
            boolean impact=previous<.90f;
            reset();
            return impact;
        }
        scoopStarted=!scooping||next>=1f;
        pourStarted=crossed(previous,next,POUR_START);
        scooping=true;
        phase=next%1f;
        return crossed(previous,next,.90f);
    }
    private static boolean crossed(float previous,float next,float threshold) {
        return (previous<threshold&&next>=threshold)||next>=1f+threshold;
    }
    /** 0 at the inboard grip, 1 over the side; negative is the inboard entry before the sweep. */
    static float reach(float p) {return -.20f+.24f*ramp(p,.02f,.38f)+.96f*softRamp(p,.36f,.62f)+.03f*followThrough(p)-1.2f*ramp(p,.82f,.97f);}
    private static float swing(float p) {return .60f*softRamp(p,.20f,.44f)+.40f*softRamp(p,.36f,.62f);}
    private static float lift(float p) {return .32f*(1-ramp(p,0,.16f))+swing(p)-.68f*ramp(p,.84f,1);}
    static float gripX(float p,float inboard,float side) {return inboard+(side*POUR_X-inboard)*reach(p);}
    // Default first-person forward is -Z.
    static float gripZ(float p,float playerZ) {return gripZ(p,playerZ,-1);}
    /** {@code along} is -1 when Carlo faces toward the bow, +1 toward the stern: the stroke stays in front of him. */
    /** Farthest the stroke runs along the boat from where Carlo stands. */
    static final float STROKE_LENGTH=.85f+.4f*1.03f;
    static float gripZ(float p,float playerZ,float along) {return playerZ+along*(.85f+.4f*reach(p));}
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
