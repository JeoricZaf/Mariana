package com.mariana.render;

import com.badlogic.gdx.math.Vector3;

/**
 * Sky light falling on the water (E / PI, the water shaders' linear units): atmosphere.glsl's sky
 * averaged over the upper hemisphere, so the water, foam, lip and spray take the sky's colour at
 * every time of day instead of a fixed blue. The hand-tuned clear-noon ambient (.28, .36, .5) is
 * this sky's average at 46% saturation, scaled: that rule holds at every hour. Storms keep their
 * tuned (.12, .17, .22) at noon, per channel.
 */
final class SkyLight {
    private static final int N = 96;
    private static final float[][] DIRS = new float[N][3];
    private static final float SAT = .46f;
    private static final float[] STORM = new float[3];
    private static final float CLEAR;

    static {
        // cosine-weighted hemisphere, stratified (Fibonacci spiral): fixed, so the estimate never flickers
        for (int i = 0; i < N; i++) {
            float r1 = (i + .5f) / N, r = (float) Math.sqrt(r1), ph = i * 2.3999632f;
            DIRS[i][0] = r * (float) Math.cos(ph);
            DIRS[i][1] = (float) Math.sqrt(1 - r1);
            DIRS[i][2] = r * (float) Math.sin(ph);
        }
        // the old fixed ambient over this sky's own average at noon, clear and in a storm
        Vector3 noon = new Vector3(0, 1, -.35f).nor(), e = new Vector3();
        raw(noon, 0, 0, 0, 0, e);
        CLEAR = lum(.28f, .36f, .5f) / lum(e.x, e.y, e.z);
        raw(noon, 1, 0, 0, 0, e);
        STORM[0] = .12f / e.x; STORM[1] = .17f / e.y; STORM[2] = .22f / e.z;
    }

    private SkyLight() {}

    /** {@code sun}: unit direction toward the sun; storm, fog and heat as the sky shader gets them (0..1). */
    static Vector3 irradiance(Vector3 sun, float storm, float fog, float heat, float time, Vector3 out) {
        raw(sun, storm, fog, heat, time, out);
        float y = lum(out.x, out.y, out.z);
        return out.set(mix(mix(y, out.x, SAT) * CLEAR, out.x * STORM[0], storm),
                mix(mix(y, out.y, SAT) * CLEAR, out.y * STORM[1], storm),
                mix(mix(y, out.z, SAT) * CLEAR, out.z * STORM[2], storm));
    }

    private static float lum(float r, float g, float b) { return .2126f * r + .7152f * g + .0722f * b; }

    private static void raw(Vector3 sun, float storm, float fog, float heat, float time, Vector3 out) {
        float r = 0, g = 0, b = 0;
        float[] c = new float[3];
        for (float[] d : DIRS) {
            atmosphere(d, sun, storm, fog, heat, time, c);
            r += lin(c[0]); g += lin(c[1]); b += lin(c[2]);
        }
        out.set(r / N, g / N, b / N);
    }

    private static float lin(float x) { return (float) Math.pow(Math.max(x, 0), 2.2) * 1.6f; }

    /** atmosphere.glsl without the sun disc and lightning (display space). */
    static void atmosphere(float[] rd, Vector3 sun, float storm, float fog, float heat, float time, float[] out) {
        float warmth = 1 - smooth(.08f, .65f, Math.max(sun.y, 0));
        float zr = mix(mix(.16f, .19f, warmth), .075f, storm), zg = mix(mix(.43f, .27f, warmth), .12f, storm), zb = mix(mix(.72f, .46f, warmth), .17f, storm);
        float hr = mix(mix(.72f, .98f, warmth), .34f, storm), hg = mix(mix(.84f, .59f, warmth), .42f, storm), hb = mix(mix(.91f, .33f, warmth), .46f, storm);
        float t = (float) Math.pow(Math.max(rd[1], 0), .45);
        float cr = mix(hr, zr, t), cg = mix(hg, zg, t), cb = mix(hb, zb, t);
        float s = Math.max(rd[0] * sun.x + rd[1] * sun.y + rd[2] * sun.z, 0);
        float glow = ((float) Math.pow(s, 24) * .14f + (float) Math.pow(s, 320) * .32f) * (1 - storm);
        cr += glow; cg += mix(.96f, .57f, warmth) * glow; cb += mix(.82f, .26f, warmth) * glow;

        float y = Math.max(rd[1], 0);
        float u = rd[0] / (y + .18f) * .85f + time * .005f, v = rd[2] / (y + .18f) * .85f + time * .002f;
        float w = noise(u * .6f, v * .6f) * .65f;
        u += w; v += w;
        float density = cloud(u, v);
        float cover = smooth(mix(.48f, .22f, storm), mix(.72f, .57f, storm), density) * smooth(0, .09f, rd[1]) * .97f;
        float edge = smooth(.30f, .72f, density), warm = warmth * (1 - storm) * .55f;
        float lr = mix(mix(.98f, .45f, storm), 1f, warm), lg = mix(mix(.97f, .49f, storm), .68f, warm), lb = mix(mix(.93f, .53f, storm), .45f, warm);
        float sr = mix(.64f, .14f, storm), sg = mix(.73f, .20f, storm), sb = mix(.81f, .26f, storm);
        cr = mix(cr, mix(sr, lr, edge), cover); cg = mix(cg, mix(sg, lg, edge), cover); cb = mix(cb, mix(sb, lb, edge), cover);
        float haze = (float) Math.exp(-Math.abs(rd[1]) * 22) * .30f;
        cr = mix(cr, hr, haze); cg = mix(cg, hg, haze); cb = mix(cb, hb, haze);
        float hh = heat * (1 - storm * .8f) * .58f;
        cr = mix(cr, cr * 1.10f + .018f, hh); cg = mix(cg, cg * 1.035f + .008f, hh); cb = mix(cb, cb * .88f, hh);
        float hz = (float) Math.exp(-Math.abs(rd[1]) * 13) * heat * (1 - storm * .8f) * .21f;
        cr = mix(cr, .89f, hz); cg = mix(cg, .78f, hz); cb = mix(cb, .59f, hz);
        float f = fog * (.42f + (float) Math.exp(-Math.abs(rd[1]) * 4) * .48f);
        out[0] = mix(cr, .43f, f); out[1] = mix(cg, .51f, f); out[2] = mix(cb, .53f, f);
    }

    private static float hash(float x, float y) {
        x = fract(x * .1031f); y = fract(y * .11369f);
        float d = x * (y + 19.19f) + y * (x + 19.19f);
        x += d; y += d;
        return fract(x * y * (x + y));
    }

    private static float noise(float x, float y) {
        float ix = (float) Math.floor(x), iy = (float) Math.floor(y), fx = x - ix, fy = y - iy;
        fx = fx * fx * fx * (fx * (fx * 6 - 15) + 10);
        fy = fy * fy * fy * (fy * (fy * 6 - 15) + 10);
        float a = hash(ix, iy), b = hash(ix + 1, iy), c = hash(ix, iy + 1), d = hash(ix + 1, iy + 1);
        return mix(mix(a, b, fx), mix(c, d, fx), fy);
    }

    private static float cloud(float x, float y) {
        float n = noise(x, y) * .55f;
        x = x * 2.03f + 17.4f; y = y * 2.03f + 17.4f; n += noise(x, y) * .27f;
        x = x * 2.01f - 8.2f; y = y * 2.01f - 8.2f; n += noise(x, y) * .12f;
        return n + noise(x * 2.04f + 13.1f, y * 2.04f + 13.1f) * .06f;
    }

    private static float fract(float x) { return x - (float) Math.floor(x); }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    private static float smooth(float a, float b, float x) {
        float t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }
}
