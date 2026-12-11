package com.mariana.model;

/** Boat-local measured floor, excluding raised ends and side benches. */
public final class BoatDeck {
    private BoatDeck() { }
    public static final float FLOOR_Y=.688f, EYE_Y=2.15f, DRAFT=-.53f;
    public static final float CHILD_EYE_Y=1.90f;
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
    /** Carlo can bail anywhere on the walkable deck: the bangka is narrow enough to throw over a side. */
    public static boolean bailingPoint(float x,float z) { return contains(x,z); }
    /** At a side rail only that side counts as out; at the bow tip only the bow counts. */
    static final float RAIL_X=.28f, BOW_RAIL_Z=-2.65f, STERN_RAIL_Z=3.0f;
    /**
     * How far past parallel to the rail Carlo may face and still throw over it: about 15 degrees. The
     * outward cone is therefore wide (about 105 degrees either side of straight out), so looking along
     * the rail toward the bow or stern still works, while facing back into the bangka does not.
     */
    public static final float BAIL_TOLERANCE=.26f;
    /**
     * Carlo faces the water: his view, flattened onto the deck, points out over the nearest rail rather
     * than back across the bangka's centre line. yaw uses the camera convention (0 looks toward the bow,
     * -Z; 90 looks to starboard, +X).
     */
    public static boolean facingWater(float x,float z,float yawDegrees) {
        if(!Float.isFinite(x)||!Float.isFinite(z)||!Float.isFinite(yawDegrees))return false;
        // Mid-deck both rails are within a step, so turning to either side counts as out; looking along
        // the bangka (within about 15 degrees of the bow or stern) does not.
        if(Math.abs(x)<RAIL_X&&z>BOW_RAIL_Z&&z<STERN_RAIL_Z)
            return Math.abs((float)Math.sin(Math.toRadians(yawDegrees)))>=BAIL_TOLERANCE;
        return outwardFacing(x,z,yawDegrees)>=-BAIL_TOLERANCE;
    }
    /** 1 looking straight out over the nearest rail, 0 along it, -1 straight back into the bangka. */
    static float outwardFacing(float x,float z,float yawDegrees) {
        double yaw=Math.toRadians(yawDegrees);
        float fx=(float)Math.sin(yaw), fz=(float)-Math.cos(yaw);
        float lateral=Math.abs(x)>=RAIL_X?Math.signum(x)*fx:-1;
        float end=z<=BOW_RAIL_Z?-fz:z>=STERN_RAIL_Z?fz:-1;
        return Math.max(lateral,end);
    }
}
