package com.mariana.model;

/** Carlo's on-boat motion in the Day 5 bad ending, in boat axes. Angles are in degrees. */
public record CapsizeMotion(float x, float z, float footY, float eyeHeight, float bodyYaw, float headYaw,
                            float pitch, float headRoll, float roll, float wave, float crestAge, float crestStrength) {
    public static final float SEATED = 1.15f, STANDING = 1.66f;
    /** Hydrodynamic roll pivot near the port bilge so the port katig submerges as the hull turns over. */
    public static final float PIVOT_X = -.60f, PIVOT_Y = .75f;
    private static final float WAVE_STRENGTH = 1.25f;
    private static final float IMPACT_AT_CAPSIZE = .25f;

    /** Boat tilt relative to Carlo's stabilized head; positive means the boat rolls visibly ahead of his eyes. */
    public float relativeRoll() {
        return roll - headRoll;
    }

    public static CapsizeMotion at(EndingDirector ending) {
        float t = ending.progress();
        float duration = ending.duration();
        float pauseDuration = 2.2f;
        float impactAge = WaveHazard.FIRST_IMPACT;
        float pauseStartAge = impactAge - pauseDuration - IMPACT_AT_CAPSIZE;
        float capsizeStartAge = impactAge - IMPACT_AT_CAPSIZE;
        return switch (ending.beat()) {
            case ENGINE_FAIL -> {
                // Camera stays still while he pulls the starter; only the engine shakes.
                float stand = ease(t, .62f, .88f);
                float turn = ease(t, .66f, 1);
                yield new CapsizeMotion(
                    .12f - .04f * turn,
                    2.49f - .31f * turn,
                    BoatDeck.FLOOR_Y,
                    SEATED + (STANDING - SEATED) * stand,
                    180 + 82 * turn,
                    18 * ease(t, .72f, 1),
                    -23 + 21 * ease(t, .68f, 1),
                    0,
                    0,
                    0,
                    pauseStartAge - (1 - t) * duration,
                    WAVE_STRENGTH * ease(t, .72f, .96f));
            }
            case QUIET_PAUSE -> {
                float brace = ease(t, .50f, 1);
                float turn = ease(t, .15f, 1);
                yield new CapsizeMotion(
                    .08f + .08f * brace,
                    2.18f,
                    BoatDeck.FLOOR_Y,
                    STANDING - .34f * brace,
                    262 + 68 * turn,
                    18 - 60 * turn,
                    -2 + 11 * ease(t, 0, .65f) - 3 * ease(t, .72f, 1),
                    0,
                    10 * ease(t, .68f, 1),
                    .70f * ease(t, .55f, 1),
                    pauseStartAge + t * duration,
                    WAVE_STRENGTH);
            }
            case CAPSIZE -> {
                float boatRoll = 10 + 48 * ease(t, 0, .28f) + 74 * ease(t, .22f, .58f) + 46 * ease(t, .54f, .84f);
                // Head resists early heel to keep the horizon steady while the boat tilts, then tips over with gravity.
                float headRoll = 14 * ease(t, .06f, .30f) + 64 * ease(t, .24f, .62f) - 14 * ease(t, .66f, .94f);
                yield new CapsizeMotion(
                    .16f - .62f * ease(t, .08f, .44f) - .04f * ease(t, .44f, .72f),
                    2.18f - .08f * ease(t, .10f, .50f),
                    BoatDeck.FLOOR_Y,
                    1.32f - .22f * ease(t, 0, .38f) + .08f * ease(t, .52f, .80f),
                    330 + 30 * ease(t, 0, .32f) + 8 * ease(t, .46f, .80f),
                    -42 + 46 * ease(t, 0, .34f) + 12 * ease(t, .48f, .82f),
                    6 - 14 * ease(t, .05f, .38f) + 32 * ease(t, .46f, .82f),
                    headRoll,
                    boatRoll,
                    (.70f + .30f * ease(t, 0, .12f)) * (1 - ease(t, .18f, .42f)),
                    capsizeStartAge + t * duration,
                    WAVE_STRENGTH * (1 - ease(t, .05f, .24f)));
            }
            default -> throw new IllegalArgumentException(ending.beat().name());
        };
    }

    private static float ease(float t, float start, float end) {
        float u = Math.max(0, Math.min(1, (t - start) / (end - start)));
        return u * u * (3 - 2 * u);
    }
}
