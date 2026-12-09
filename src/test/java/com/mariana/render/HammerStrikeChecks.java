package com.mariana.render;

/** The hammer head lands on the leak or bow-plank spot at each strike and returns to Carlo's hand between (#31). */
public final class HammerStrikeChecks {
    private HammerStrikeChecks() {}

    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void verify() {
        check(HammerStrike.reach(0) == 1 && Math.abs(HammerStrike.reach(1) - 1) < 1e-6f, "Full reach at the strike, on both sides of the wrap");
        check(Math.abs(HammerStrike.reach(.5f)) < 1e-6f, "The raise is back at the hand");
        for (int i = 0; i < 100; i++) {
            float a = HammerStrike.reach(i / 100f), b = HammerStrike.reach((i + 1) / 100f);
            check(a >= 0 && a <= 1 && Math.abs(a - b) < .08f, "Reach is bounded and smooth through the loop");
        }
        float[] out = new float[3];
        float headX = .35f, headY = 1.80f, headZ = -.5f, targetX = .74f, targetY = .808f, targetZ = -1.9f;
        HammerStrike.offset(out, headX, headY, headZ, targetX, targetY, targetZ, 0, 1);
        check(Math.abs(headX + out[0] - targetX) < 1e-5f && Math.abs(headY + out[1] - targetY) < 1e-5f
            && Math.abs(headZ + out[2] - targetZ) < 1e-5f, "At the strike the head sits exactly on the target spot");
        HammerStrike.offset(out, headX, headY, headZ, targetX, targetY, targetZ, .5f, 1);
        check(Math.abs(out[0]) + Math.abs(out[1]) + Math.abs(out[2]) < 1e-5f, "At the top of the raise the hammer is in hand");
        HammerStrike.offset(out, headX, headY, headZ, targetX, targetY, targetZ, 0, 0);
        check(out[0] == 0 && out[1] == 0 && out[2] == 0, "Not engaged: the hammer stays in hand");
        HammerStrike.offset(out, headX, headY, headZ, targetX, targetY, targetZ, .25f, 1);
        float toTarget = (float)Math.hypot(Math.hypot(targetX - headX - out[0], targetY - headY - out[1]), targetZ - headZ - out[2]);
        float full = (float)Math.hypot(Math.hypot(targetX - headX, targetY - headY), targetZ - headZ);
        check(toTarget > 0 && toTarget < full, "Mid-swing the head travels between hand and spot");
        float engage = 0;
        for (int i = 0; i < 10; i++) engage = HammerStrike.engage(engage, true, .03f);
        check(engage == 1, "Engagement eases in within a fifth of a second");
        for (int i = 0; i < 10; i++) engage = HammerStrike.engage(engage, false, .03f);
        check(engage == 0, "And eases back out when the work stops");
    }
}
