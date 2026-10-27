package com.fifthtide.model;

/** A lateral emergency: reach the raised side and repeatedly jump to drive it down. */
public final class WaveHazard extends Hazard {
    public static final float DURATION = 52f;
    public static final float CAPSIZE_DEGREES = 90f;
    private static final float WARNING = 3.5f;
    private static final int RECOVERY_JUMPS = 10;
    public static final float ZONE_MIN_X = 2.4f, ZONE_MAX_X = 3.65f;
    public static final float ZONE_MIN_Z = -6.9f, ZONE_MAX_Z = 6.9f;
    /** Same long rail strip is used by the rule, world indicator and HUD. */
    public static boolean inJumpZone(float x,float z,int side) {
        return (side==-1||side==1)&&x*side>=ZONE_MIN_X&&x*side<=ZONE_MAX_X
            &&z>=ZONE_MIN_Z&&z<=ZONE_MAX_Z;
    }
    private final int side;
    private final int day;
    private float remaining = DURATION;
    private float tilt;
    private float jumpCooldown;
    private int recoveryJumps;

    WaveHazard(int id, int day) { this(id, day, id % 2 == 0 ? -1 : 1); }
    WaveHazard(int id, int day, int requiredSide) {
        super(id, Type.WAVE, requiredSide < 0 ? -2.4f : 2.4f, -.5f);
        this.day = day;
        side = requiredSide < 0 ? -1 : 1;
    }

    public int requiredSide() { return side; }
    /** Normalized roll: a magnitude of one represents the 90-degree capsize limit. */
    public float signedTilt() { return -side * tilt; }
    @Override public float severity() { return tilt; }
    @Override public float progress() { return Math.min(1f, (float) recoveryJumps / RECOVERY_JUMPS); }
    @Override public float timeRemaining() { return Math.max(0f, remaining); }

    /** One grounded jump edge. Holding Space or rapid duplicate calls cannot repeat an impulse. */
    boolean jump(HazardContext context) {
        if (resolved() || remaining > DURATION - WARNING || jumpCooldown > 0f
            || !inJumpZone(context.fisherman.x(),context.fisherman.z(),side)) return false;
        jumpCooldown = .18f;
        recoveryJumps++;
        tilt = Math.max(0f, tilt - .045f);
        return true;
    }

    @Override void update(float dt, HazardContext context, boolean ignoredBrace) {
        if (resolved()) return;
        remaining -= dt;
        jumpCooldown = Math.max(0f, jumpCooldown - dt);
        if (remaining > DURATION - WARNING) return;
        boolean counterweight = inJumpZone(context.fisherman.x(),context.fisherman.z(),side);
        float rate = (.0325f + day * .0015f) * (1f - context.dog.balanceAssist());
        // Standing on the raised side buys time; only deliberate repeated jumps reduce roll.
        tilt = Math.min(1f, tilt + dt * rate * (counterweight ? .78f : 1f));
        if (recoveryJumps >= RECOVERY_JUMPS && tilt <= .06f) {
            context.boat.addWater(2f);
            context.announce("The boat is level. You and Bantay rode out the wave.");
            resolve();
        } else if (tilt >= 1f) {
            context.fatal("The boat rolled vertical at 90 degrees. Reach the indicated side and repeatedly jump to push it down.");
            resolve();
        } else if (remaining <= 0f) {
            context.boat.addWater(9f);
            context.boat.damageHull(5f);
            context.announce("The wave passed, but water came aboard. Select the bucket and hold LEFT CLICK to bail.");
            resolve();
        }
    }
}
