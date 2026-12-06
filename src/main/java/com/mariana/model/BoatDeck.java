package com.mariana.model;

/** Boat-local measured floor, excluding raised ends and side benches. */
public final class BoatDeck {
    private BoatDeck() { }
    public static final float FLOOR_Y=.688f, EYE_Y=2.15f, DRAFT=-.53f;
    public static final float CHILD_EYE_Y=1.90f;
    public static final float FATHER_X=0f, FATHER_EDGE_Z=-2.78f, FATHER_SEAT_Y=1.48f, FATHER_KEEP_Z=-2.15f;
    public static final float FATHER_EYE_Y=2.21f, FATHER_EYE_Z=-2.82f;
    public static final float SPAWN_X=0f, SPAWN_Z=.4f;
    public static final float MIN_X=-.40f, MAX_X=.40f, MIN_Z=-3f, MAX_Z=4.08f;
    /**
     * The engine sits low on its timber bed at the aft end of the cockpit, shaft end aft; it is the walk's end wall.
     * Bottom centre of the engine prop; must match assets/source/boat/drive-anchors.json (boat.blend).
     */
    public static final float ENGINE_X=.125f, ENGINE_Y=.748f, ENGINE_Z=3.75f;
    /** Engine footprint (.72 x .83 m) plus the player's margin. */
    public static final float ENGINE_HALF_X=.55f, ENGINE_HALF_Z=.61f;
    /** The crate rides on the raised stern deck right behind the engine, tilted with the deck. */
    public static final float CRATE_X=0f, CRATE_Y=1.31f, CRATE_Z=4.85f, CRATE_PITCH=-3.5f;
    /** The fuel jerrycan stands on the stern deck aft of the crate. */
    public static final float JERRYCAN_X=.05f, JERRYCAN_Y=1.37f, JERRYCAN_Z=5.60f;
    /** Propeller hub under the stern overhang; the shaft runs aft and down at this tilt from the engine. */
    public static final float PROPELLER_X=0f, PROPELLER_Y=.28f, PROPELLER_Z=6.15f, SHAFT_TILT=20.27f;
    public static final float CATCH_BUCKET_X=CRATE_X, CATCH_BUCKET_Y=CRATE_Y, CATCH_BUCKET_Z=CRATE_Z,
        CATCH_BUCKET_PITCH=CRATE_PITCH;
    public static final float REPAIR_REACH=1.9f;
    public static final float HULL_REPAIR_X=0f, HULL_REPAIR_Z=-3.55f;
    public static boolean hullRepairPoint(float x,float z) {
        return contains(x,z) && z<=-2.1f;
    }
    public static final float RADIO_HATCH_Z=2.55f, RADIO_HATCH_REACH=1.4f;
    /** Half extents of the hatch lid on the floor, centred on the keel line: three planks, sawn along their seams. */
    public static final float RADIO_HATCH_HALF_X=.174f, RADIO_HATCH_HALF_Z=.21f;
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
            && !(Math.abs(x-ENGINE_X)<ENGINE_HALF_X&&Math.abs(z-ENGINE_Z)<ENGINE_HALF_Z);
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
