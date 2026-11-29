package com.mariana.model;

/** Boat-local measured floor, excluding raised ends and side benches. */
public final class BoatDeck {
    private BoatDeck() { }
    public static final float FLOOR_Y=.688f, EYE_Y=2.15f, DRAFT=-.53f;
    /** Day 1 is played as a child: eyes about a third lower above the floor. */
    public static final float CHILD_EYE_Y=1.90f;
    /** Day 1's father sits on the raised bow deck, legs over its edge; the child keeps aft of his feet. */
    public static final float FATHER_X=0f, FATHER_EDGE_Z=-2.78f, FATHER_SEAT_Y=1.48f, FATHER_KEEP_Z=-2.15f;
    /** His eyes while sitting up; where the farewell walks the child (his reach clip aims at that left shoulder). */
    public static final float FATHER_EYE_Y=2.21f, FATHER_EYE_Z=-2.82f;
    public static final float SPAWN_X=0f, SPAWN_Z=.4f, CRATE_X=0f, CRATE_Z=3.80f;
    public static final float MIN_X=-.40f, MAX_X=.40f, MIN_Z=-3f, MAX_Z=4.08f;
    public static final float CRATE_HALF_X=.49f, CRATE_HALF_Z=.52f;
    public static final float CRATE_REACH=1.8f, REPAIR_REACH=1.9f;
    public static final float RADIO_HATCH_Z=2.55f, RADIO_HATCH_REACH=1.4f;
    /** Half extents of the flush hatch lid on the floor, centred on the keel line. */
    public static final float RADIO_HATCH_HALF_X=.23f, RADIO_HATCH_HALF_Z=.21f;
    /** The deck-local view ray from the eye hits the hatch lid: the crosshair is on it. */
    public static boolean radioHatchInSight(float eyeX,float eyeY,float eyeZ,float dirX,float dirY,float dirZ) {
        if(!(dirY<-1e-4f)||!Float.isFinite(eyeX+eyeY+eyeZ+dirX+dirZ)||eyeY<=FLOOR_Y)return false;
        float t=(FLOOR_Y-eyeY)/dirY;
        float x=eyeX+dirX*t, z=eyeZ+dirZ*t;
        return Math.abs(x)<=RADIO_HATCH_HALF_X&&Math.abs(z-RADIO_HATCH_Z)<=RADIO_HATCH_HALF_Z;
    }
    public static final float LEAK_X=.74f;
    /** Extra draft as water loads the hull past half capacity. */
    public static float floodDraft(float fraction) {
        return .70f * Math.max(0f, Math.min(1f, (fraction - .50f) * 2f));
    }
    public static boolean contains(float x, float z) {
        return Float.isFinite(x)&&Float.isFinite(z)&&x>=MIN_X&&x<=MAX_X&&z>=MIN_Z&&z<=MAX_Z
            && !(Math.abs(x-CRATE_X)<CRATE_HALF_X&&Math.abs(z-CRATE_Z)<CRATE_HALF_Z);
    }
    public record Position(float x,float z) { }
    public static Position move(float x,float z,float dx,float dz) {
        if(!contains(x,z)||!Float.isFinite(dx)||!Float.isFinite(dz)) return new Position(x,z);
        // Bound untrusted displacement before substeps; normal input is at most .175 m/frame.
        dx=Math.max(-20,Math.min(20,dx));dz=Math.max(-20,Math.min(20,dz));
        int steps=Math.max(1,(int)Math.ceil(Math.max(Math.abs(dx),Math.abs(dz))/.04f));
        for(int i=0;i<steps;i++) {
            if(contains(x+dx/steps,z))x+=dx/steps;
            if(contains(x,z+dz/steps))z+=dz/steps;
        }
        return new Position(x,z);
    }
    public static boolean shade(float x,float z) { return Math.abs(x)<1.05f&&z>.22f&&z<3.95f; }
    public static boolean bailingPoint(float x,float z) { return contains(x,z)&&(Math.abs(x)>=.28f||z< -2.65f); }
}
