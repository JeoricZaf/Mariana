package com.mariana.render;

/**
 * Carries the hammer from Carlo's hand to the leak or bow planks he is repairing, so the head lands on
 * the spot at each strike of the held "hammer-work" loop. Pure math; the renderer supplies points.
 * The loop's strike is at its wrap (phase 0 and 1); its raise is at phase 0.5, back near the hand.
 */
final class HammerStrike {
    private HammerStrike() { }
    /** Seconds to bring the swing out to the target, or back to the hand, when work starts or stops. */
    static final float ENGAGE_SECONDS=.18f;

    /** 1 at the strike, 0 at the top of the raise; smooth and equal across the loop's wrap. */
    static float reach(float phase) {
        float c=(1+(float)Math.cos(phase*Math.PI*2))/2;
        return c*c*(3-2*c);
    }

    /**
     * World offset to add to the hammer so the head point (in hand, from the clip) moves toward the
     * target by {@code reach(phase)*engage}. At a strike with full engagement the head sits exactly on
     * the target. {@code out} receives x, y, z.
     */
    static void offset(float[] out,float headX,float headY,float headZ,float targetX,float targetY,float targetZ,
            float phase,float engage) {
        float w=reach(phase)*Math.max(0,Math.min(1,engage));
        out[0]=(targetX-headX)*w;
        out[1]=(targetY-headY)*w;
        out[2]=(targetZ-headZ)*w;
    }

    /** Eases engagement toward 1 while Carlo hammers a target and back to 0 otherwise. */
    static float engage(float engage,boolean striking,float dt) {
        float step=Math.max(0,dt)/ENGAGE_SECONDS;
        return striking?Math.min(1,engage+step):Math.max(0,engage-step);
    }
}
