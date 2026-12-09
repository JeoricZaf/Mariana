package com.mariana.model;

/** Carlo's on-foot speeds in metres per second, on the bangka's deck and ashore. */
public final class Stride {
    private Stride() { }
    public static final float WALK = 2.6f;
    /** Before the sprint boost: kept so the 25% step stays visible in one place. */
    static final float BASE_SPRINT = 3.5f;
    public static final float SPRINT = BASE_SPRINT * 1.25f;

    public static float speed(boolean sprinting) { return sprinting ? SPRINT : WALK; }
}
