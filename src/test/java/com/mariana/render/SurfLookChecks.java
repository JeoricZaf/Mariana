package com.mariana.render;

import com.badlogic.gdx.math.Vector3;

/** Pure checks on the surf's look: sky light on the water and how fast a breaker changes along its crest. */
public final class SurfLookChecks {
    private SurfLookChecks() {}

    public static void verify() {
        Vector3 e = new Vector3();
        SkyLight.irradiance(sun(.5f), 0, 0, 0, 0, e);
        near(e, .28f, .36f, .5f, "clear noon keeps the tuned water ambient");
        SkyLight.irradiance(sun(.5f), 1, 0, 0, 0, e);
        near(e, .12f, .17f, .22f, "storm keeps the tuned water ambient");
        SkyLight.irradiance(sun(1f), .13f, 0, 0, 40, e);
        if (!(e.x > e.z && e.x + e.y + e.z < 1.14f)) throw new AssertionError("dusk sky light should be warm and dimmer than noon: " + e);

        // Breaking onset follows ln(amplitude) (b ~ 0.8 ln A / BREAK_SPAN): a steep along-crest change cuts
        // the crest into separate barrels with wall-like ends. The Tidewater constants reached 0.38 / m.
        float worst = 0;
        for (int m = 0; m < 60; m++) {
            float prev = Float.NaN;
            for (int i = 0; i < 3000; i++) {
                float v = (float) Math.log(WaterCoast.shoreWaveAmp(m, -150 + i * .1f, 0));
                if (!Float.isNaN(prev)) worst = Math.max(worst, Math.abs(v - prev) / .1f);
                prev = v;
            }
        }
        if (worst > .12f) throw new AssertionError("crest height changes too fast along the crest: " + worst + " / m");
    }

    private static Vector3 sun(float dayProgress) {
        float a = .055f + dayProgress * ((float) Math.PI - .11f);
        return new Vector3((float) Math.cos(a), (float) Math.sin(a), -.35f).nor();
    }

    private static void near(Vector3 v, float r, float g, float b, String what) {
        if (Math.abs(v.x - r) > .03f * r || Math.abs(v.y - g) > .03f * g || Math.abs(v.z - b) > .03f * b)
            throw new AssertionError(what + ": " + v);
    }
}
