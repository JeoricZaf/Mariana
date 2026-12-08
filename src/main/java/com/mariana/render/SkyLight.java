package com.mariana.render;

import com.badlogic.gdx.math.Vector3;

/**
 * Sky light falling on the water (E / PI, the water shaders' linear units): atmosphere.glsl's sky
 * averaged over the upper hemisphere, so the water, foam, lip and spray take the sky's colour at
 * every time of day instead of a fixed blue. The hand-tuned clear-noon ambient (.28, .36, .5) is
 * this sky's average at 72% saturation, scaled: that rule holds at every hour. Storms keep their
 * tuned (.12, .17, .22) at noon, per channel. Clouds count as their average over the CloudNoise
 * tile, so drifting clouds never pulse the light on the water.
 */
final class SkyLight {
    private static final int N = 96, K = 8;
    private static final float[][] DIRS = new float[N][3];
    /** atmosphere.glsl's cloudDensity for each direction at K fixed offsets across the tile. */
    private static final float[][] DENSITY = new float[N][K];
    private static final float SAT = .72f;
    private static final float[] STORM = new float[3];
    private static final float CLEAR;

    static {
        // cosine-weighted hemisphere, stratified (Fibonacci spiral): fixed, so the estimate never flickers
        for (int i = 0; i < N; i++) {
            float r1 = (i + .5f) / N, r = (float) Math.sqrt(r1), ph = i * 2.3999632f;
            DIRS[i][0] = r * (float) Math.cos(ph);
            DIRS[i][1] = (float) Math.sqrt(1 - r1);
            DIRS[i][2] = r * (float) Math.sin(ph);
            for (int k = 0; k < K; k++) DENSITY[i][k] = density(DIRS[i], (k + .5f) / K, fract(k * .618034f + .31f));
        }
        // the old fixed ambient over this sky's own average at noon, clear and in a storm
        Vector3 noon = new Vector3(0, 1, -.35f).nor(), e = new Vector3();
        raw(noon, 0, 0, 0, e);
        CLEAR = lum(.28f, .36f, .5f) / lum(e.x, e.y, e.z);
        raw(noon, 1, 0, 0, e);
        STORM[0] = .12f / e.x; STORM[1] = .17f / e.y; STORM[2] = .22f / e.z;
    }

    private SkyLight() {}

    /**
     * {@code sun}: unit direction toward the sun; storm, fog and heat as the sky shader gets them (0..1).
     * {@code time} is unused: the clouds are averaged over the whole tile.
     */
    static Vector3 irradiance(Vector3 sun, float storm, float fog, float heat, float time, Vector3 out) {
        raw(sun, storm, fog, heat, out);
        float y = lum(out.x, out.y, out.z);
        return out.set(mix(mix(y, out.x, SAT) * CLEAR, out.x * STORM[0], storm),
                mix(mix(y, out.y, SAT) * CLEAR, out.y * STORM[1], storm),
                mix(mix(y, out.z, SAT) * CLEAR, out.z * STORM[2], storm));
    }

    private static float lum(float r, float g, float b) { return .2126f * r + .7152f * g + .0722f * b; }

    private static void raw(Vector3 sun, float storm, float fog, float heat, Vector3 out) {
        float r = 0, g = 0, b = 0;
        float[] sky = new float[11], c = new float[3];
        for (int i = 0; i < N; i++) {
            clearSky(DIRS[i], sun, storm, sky);
            for (int k = 0; k < K; k++) {
                withCloud(DIRS[i], sky, DENSITY[i][k], storm, fog, heat, c);
                r += lin(c[0]); g += lin(c[1]); b += lin(c[2]);
            }
        }
        out.set(r / (N * K), g / (N * K), b / (N * K));
    }

    private static float lin(float x) { return (float) Math.pow(Math.max(x, 0), 2.2) * 1.6f; }

    /** atmosphere.glsl's cloudUv and cloudDensity, with the wind offset (u, v) in tiles. */
    private static float density(float[] rd, float u, float v) {
        float y = Math.max(rd[1], 0), shell = (float) Math.sqrt(144 * y * y + 25) - 12 * y;
        u += rd[0] * shell * .21f; v += rd[2] * shell * .21f;
        return CloudNoise.sample(0, u, v) * .74f + CloudNoise.sample(1, u, v) * .26f + .03f;
    }

    /**
     * atmosphere.glsl's atmosphereDirection(rd, true) without the sun disc, pre-dawn and lightning (display
     * space), in two parts: skyGradient into sky[0..2], skyHorizon into sky[3..5], warmth and sun side into sky[6..7],
     * and skyAir's per-direction haze falloffs into sky[8..10].
     */
    private static void clearSky(float[] rd, Vector3 sun, float storm, float[] sky) {
        float warmth = 1 - smooth(.08f, .65f, Math.max(sun.y, 0));
        // skySunSide: 1 toward the sun's azimuth, 0 opposite
        float sl = (float) Math.sqrt(sun.x * sun.x + sun.z * sun.z) + 1e-6f, rl = Math.max((float) Math.sqrt(rd[0] * rd[0] + rd[2] * rd[2]), 1e-4f);
        float side = ((rd[0] * sun.x + rd[2] * sun.z) / (sl * rl)) * .5f + .5f;
        side = side * side * (3 - 2 * side);
        // skyHorizon: warm Mie side, Earth's-shadow slate opposite
        float hr = mix(mix(mix(.70f, .56f, warmth), mix(.72f, 1f, warmth), side), .34f, storm);
        float hg = mix(mix(mix(.82f, .58f, warmth), mix(.84f, .60f, warmth), side), .42f, storm);
        float hb = mix(mix(mix(.90f, .70f, warmth), mix(.91f, .32f, warmth), side), .46f, storm);
        float zr = mix(mix(.16f, .19f, warmth), .075f, storm), zg = mix(mix(.43f, .27f, warmth), .12f, storm), zb = mix(mix(.72f, .46f, warmth), .17f, storm);
        float y = Math.max(rd[1], 0);
        float t = (float) Math.pow(y, .45);
        float cr = mix(hr, zr, t), cg = mix(hg, zg, t), cb = mix(hb, zb, t);
        float band = (y - .15f) / .09f, belt = warmth * (1 - side) * (1 - storm) * (float) Math.exp(-band * band) * .40f;
        cr = mix(cr, .80f, belt); cg = mix(cg, .62f, belt); cb = mix(cb, .66f, belt);
        float s = Math.max(rd[0] * sun.x + rd[1] * sun.y + rd[2] * sun.z, 0);
        float glow = ((float) Math.pow(s, 24) * .14f + (float) Math.pow(s, 320) * .32f) * (1 - storm)
            + (float) Math.pow(s, 5) * (float) Math.exp(-y * 3) * warmth * .16f * (1 - storm);
        sky[0] = cr + glow; sky[1] = cg + mix(.96f, .57f, warmth) * glow; sky[2] = cb + mix(.82f, .26f, warmth) * glow;
        sky[3] = hr; sky[4] = hg; sky[5] = hb; sky[6] = warmth; sky[7] = side;
        float a = Math.abs(rd[1]);
        sky[8] = (float) Math.exp(-a * 22); sky[9] = (float) Math.exp(-a * 13); sky[10] = (float) Math.exp(-a * 4);
    }

    /** The cumulus mix and skyAir over a clear sky from {@link #clearSky}. */
    private static void withCloud(float[] rd, float[] sky, float density, float storm, float fog, float heat, float[] out) {
        float warmth = sky[6], side = sky[7], hr = sky[3], hg = sky[4], hb = sky[5];
        float cover = smooth(mix(.48f, .22f, storm), mix(.72f, .57f, storm), density) * smooth(0, .09f, rd[1]) * .97f;
        float edge = smooth(.30f, .72f, density), low = warmth * (1 - storm);
        float warm = low * mix(.25f, .70f, side), cool = low * (1 - side) * .45f;
        float lr = mix(mix(.98f, .45f, storm), 1f, warm), lg = mix(mix(.97f, .49f, storm), .68f, warm), lb = mix(mix(.93f, .53f, storm), .45f, warm);
        float sr = mix(mix(.64f, .14f, storm), .52f, cool), sg = mix(mix(.73f, .20f, storm), .50f, cool), sb = mix(mix(.81f, .26f, storm), .62f, cool);
        float cr = mix(sky[0], mix(sr, lr, edge), cover), cg = mix(sky[1], mix(sg, lg, edge), cover), cb = mix(sky[2], mix(sb, lb, edge), cover);
        // skyAir
        float haze = sky[8] * .30f;
        cr = mix(cr, hr, haze); cg = mix(cg, hg, haze); cb = mix(cb, hb, haze);
        float hh = heat * (1 - storm * .8f) * .58f;
        cr = mix(cr, cr * 1.10f + .018f, hh); cg = mix(cg, cg * 1.035f + .008f, hh); cb = mix(cb, cb * .88f, hh);
        float hz = sky[9] * heat * (1 - storm * .8f) * .21f;
        cr = mix(cr, .89f, hz); cg = mix(cg, .78f, hz); cb = mix(cb, .59f, hz);
        float f = fog * (.42f + sky[10] * .48f);
        out[0] = mix(cr, .43f, f); out[1] = mix(cg, .51f, f); out[2] = mix(cb, .53f, f);
    }

    private static float fract(float x) { return x - (float) Math.floor(x); }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    private static float smooth(float a, float b, float x) {
        float t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }
}
