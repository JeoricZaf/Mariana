package com.mariana.model;

/** Boat-local measured floor, excluding raised ends and side benches. */
public final class BoatDeck {
    private BoatDeck() { }
    public static final float FLOOR_Y=.688f, EYE_Y=2.15f, DRAFT=-.53f;
    public static final float CHILD_EYE_Y=1.90f;
    public static final float FATHER_X=0f, FATHER_EDGE_Z=-2.78f, FATHER_SEAT_Y=1.48f, FATHER_KEEP_Z=-2.15f;
    public static final float FATHER_EYE_Y=2.21f, FATHER_EYE_Z=-2.82f;
    public static final float SPAWN_X=0f, SPAWN_Z=.4f, CATCH_BUCKET_X=0f, CATCH_BUCKET_Z=3.80f,
        CRATE_X=0f, CRATE_Z=3.80f, RADIO_HATCH_Z=2.55f;
    public static final float MIN_X=-.40f, MAX_X=.40f, MIN_Z=-3f, MAX_Z=4.08f;
    public static final float CATCH_BUCKET_HALF_X=.49f, CATCH_BUCKET_HALF_Z=.52f;
    public static final float CRATE_HALF_X=.49f, CRATE_HALF_Z=.52f, CRATE_REACH=1.8f, RADIO_HATCH_REACH=1.4f;
    public static final float REPAIR_REACH=1.9f;
    public static final float HULL_REPAIR_X=0f, HULL_REPAIR_Z=-3.55f;
    public static boolean hullRepairPoint(float x,float z) {
        return contains(x,z) && z<=-2.1f;
    }
    public static final float LEAK_X=.74f;
    /** Extra draft as water loads the hull past half capacity. */
    public static float floodDraft(float fraction) {
        return .70f * Math.max(0f, Math.min(1f, (fraction - .50f) * 2f));
    }
    public static boolean contains(float x, float z) {
        return Float.isFinite(x)&&Float.isFinite(z)&&x>=MIN_X&&x<=MAX_X&&z>=MIN_Z&&z<=MAX_Z
            && !(Math.abs(x-CATCH_BUCKET_X)<CATCH_BUCKET_HALF_X&&Math.abs(z-CATCH_BUCKET_Z)<CATCH_BUCKET_HALF_Z);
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
