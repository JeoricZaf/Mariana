package com.mariana.render;

import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;
import com.mariana.model.VillageLayout;
import java.util.Arrays;
import static org.lwjgl.opengl.GL43.*;

/**
 * Tidewater ShoreField (Eikonal FMM wave refraction) and Trintsera terrain/bathymetry heightfield.
 *
 * <p>Locks the visible foreshore ({@code d = x - shoreX(z) <= 5.5 m}) and village interior to
 * {@link VillageLayout} so swash matches {@code village.g3db} and buildings/walkArea remain dry,
 * transitioning offshore into a gentle surf shelf.</p>
 */
final class WaterCoast implements Disposable {
    static final int FIELD_W = 256, FIELD_H = 512;
    static final float FIELD_X0 = -16f, FIELD_Z0 = -112f, FIELD_SX = 128f, FIELD_SZ = 224f;
    static final float SEA_LEVEL = -0.13f;

    private static final float HX = FIELD_SX / FIELD_W; // 0.50 m
    private static final float HZ = FIELD_SZ / FIELD_H; // 0.4375 m
    private static final float GRAVITY = 9.81f;
    private static final float MIN_DEPTH = 0.25f;
    private static final float MAX_DEPTH = 25.0f;
    private static final float VARIATION = 0.55f;
    private static final float FORESHORE_LOCK_D = 5.5f;
    static final float END_FADE_Z = 66f;
    private static final float END_FADE_SPAN = 28f;
    private static final float[] FLOOR = {0f, .05f, .25f, .5f};

    // Incoming Sogod Bay swell direction from +X slightly angled toward Trintsera shore: normalize(-0.92, -0.39).
    private static final float SWELL_LEN = (float) Math.hypot(-0.92, -0.39);
    private static final float SWELL_DX = -0.92f / SWELL_LEN;
    private static final float SWELL_DZ = -0.39f / SWELL_LEN;

    private final float[] shoreFieldData = new float[FIELD_W * FIELD_H * 4];
    private final float[] terrainData = new float[FIELD_W * FIELD_H * 4];

    final int shoreFieldTex = glGenTextures();
    final int terrainTex = glGenTextures();
    private final int deepShoreFieldTex = glGenTextures();
    private final int deepTerrainTex = glGenTextures();

    boolean nearShore = true;
    private double surfCycles;
    private float surfTime;
    float dx, dy, dz;

    WaterCoast() {
        buildTerrainField();
        buildShoreField();

        upload(shoreFieldTex, GL_RGBA32F, FIELD_W, FIELD_H, shoreFieldData);
        upload(terrainTex, GL_RGBA16F, FIELD_W, FIELD_H, terrainData);
        upload(deepShoreFieldTex, GL_RGBA32F, 1, 1, new float[]{1e5f, 0f, 0f, 500f});
        upload(deepTerrainTex, GL_RGBA16F, 1, 1, new float[]{SEA_LEVEL - 500f, 0f, 0f, 0f});
    }

    /**
     * Populates {@link #terrainData} with {@code (groundH, normalX, normalZ, beachMask)}.
     *
     * <p>For {@code d <= 0}, matches {@link VillageLayout#ground(float, float)} with {@code beachMask = 0}.
     * For {@code 0 < d <= 5.5 m}, matches {@link VillageLayout#foreshoreHeight(float, float)} identically.
     * Beyond {@code d > 5.5 m}, smoothly transitions into a Tidewater plunging surf shelf (~0.068-0.075 grade)
     * out to 26+ m deep bay water, with smooth end-of-village depth fade beyond {@code |z| > 66 m}.</p>
     */
    private void buildTerrainField() {
        int n = FIELD_W * FIELD_H;
        float[] heights = new float[n];
        float[] masks = new float[n];

        for (int j = 0; j < FIELD_H; j++) {
            float z = FIELD_Z0 + (j + 0.5f) * HZ;
            float shore = VillageLayout.shoreX(z);
            float endFade = smooth(0f, END_FADE_SPAN, Math.max(-END_FADE_Z - z, z - END_FADE_Z));
            float h55 = VillageLayout.foreshoreHeight(FORESHORE_LOCK_D, z);
            // Reference plane at d = 5.5 m without cusps: ground[0] - foreshore[0] * 5.5 = 0.28 - 0.55 = -0.27 m.
            float h55Base = 0.28f - 0.10f * FORESHORE_LOCK_D;
            float cusp55 = h55 - h55Base;
            // Broad cay lobes bend the crest without curling the foam's shoreward texture frame.
            double a = z * (2 * Math.PI / FIELD_SZ);
            float shelfShift = (float) (2.8 * Math.sin(3 * a + 0.6)
                                      + 0.7 * Math.sin(5 * a - 1.3)
                                      + 0.16 * Math.sin(8 * a + 2.1));
            shelfShift *= 1f - smooth(50f, END_FADE_Z, Math.abs(z));

            for (int i = 0; i < FIELD_W; i++) {
                float x = FIELD_X0 + (i + 0.5f) * HX;
                float d = x - shore;
                float coastalH;
                float breakerDepthOffset = 0f;
                if (d <= 0f) {
                    coastalH = VillageLayout.ground(x, z);
                } else if (d <= FORESHORE_LOCK_D) {
                    coastalH = VillageLayout.foreshoreHeight(d, z);
                } else {
                    float s = d - FORESHORE_LOCK_D;
                    // C1 continuous at d = 5.5 m (slope = -0.10), easing into ~0.068 surf shelf then bay dropoff.
                    float shelfDrop = 0.068f * s + 0.032f * 4.0f * (1.0f - (float) Math.exp(-s / 4.0f));
                    float outer = Math.max(0f, s - 32.0f);
                    shelfDrop += 0.0048f * outer * outer;
                    float cuspFade = 1.0f - smooth(0f, 12.0f, s);
                    coastalH = h55Base + cusp55 * cuspFade - shelfDrop;
                    float innerShelf = smooth(6f, 15f, s) * (1f - smooth(24f, 37f, s));
                    breakerDepthOffset = 0.068f * shelfShift * innerShelf;
                }
                float deepH = SEA_LEVEL - 26.5f;
                float groundH = coastalH + (deepH - coastalH) * endFade;
                float beachMask = smooth(0f, 1.2f, d) * (1.0f - endFade);
                int k = j * FIELD_W + i;
                heights[k] = groundH;
                masks[k] = beachMask;
                shoreFieldData[k * 4 + 3] = SEA_LEVEL - groundH + breakerDepthOffset;
            }
        }

        // Compute unit terrain normals (-dh/dx, 1, -dh/dz) via central differences (one-sided at borders).
        for (int j = 0; j < FIELD_H; j++) {
            int jm = Math.max(0, j - 1), jp = Math.min(FIELD_H - 1, j + 1);
            float dzSpan = (jp - jm) * HZ;
            for (int i = 0; i < FIELD_W; i++) {
                int im = Math.max(0, i - 1), ip = Math.min(FIELD_W - 1, i + 1);
                float dxSpan = (ip - im) * HX;
                int k = j * FIELD_W + i;
                float dhdx = (heights[j * FIELD_W + ip] - heights[j * FIELD_W + im]) / dxSpan;
                float dhdz = (heights[jp * FIELD_W + i] - heights[jm * FIELD_W + i]) / dzSpan;
                float inv = 1.0f / (float) Math.sqrt(dhdx * dhdx + 1.0f + dhdz * dhdz);
                int p = k * 4;
                terrainData[p] = heights[k];
                terrainData[p + 1] = -dhdx * inv;
                terrainData[p + 2] = -dhdz * inv;
                terrainData[p + 3] = masks[k];
            }
        }
    }

    /**
     * 1:1 port of Tidewater {@code ShoreField.js} Eikonal Fast Marching Method on the rectangular
     * {@code 256 x 512} coastal grid, solving {@code |grad T| = 1 / sqrt(9.81 * clamp(depth, 0.25, 25))}.
     */
    private void buildShoreField() {
        int n = FIELD_W * FIELD_H;
        float[] speed = new float[n];
        for (int k = 0; k < n; k++) {
            float d = SEA_LEVEL - terrainData[k * 4];
            speed[k] = d > 0f ? (float) Math.sqrt(GRAVITY * Math.min(Math.max(d, MIN_DEPTH), MAX_DEPTH)) : 0f;
        }

        float[] T = new float[n];
        Arrays.fill(T, Float.POSITIVE_INFINITY);
        byte[] state = new byte[n]; // 0 = far, 1 = trial, 2 = known
        MinHeap heap = new MinHeap(n * 2);
        float c0 = (float) Math.sqrt(GRAVITY * MAX_DEPTH);

        // Plane-wave initial condition along the seaward/inflow water borders (+X east and +Z south).
        for (int j = 0; j < FIELD_H; j++) {
            float z = FIELD_Z0 + (j + 0.5f) * HZ;
            for (int i = 0; i < FIELD_W; i++) {
                if (i != FIELD_W - 1 && j != FIELD_H - 1) continue;
                int k = j * FIELD_W + i;
                if (speed[k] <= 0f) continue;
                float x = FIELD_X0 + (i + 0.5f) * HX;
                T[k] = (x * SWELL_DX + z * SWELL_DZ) / c0;
                state[k] = 1;
                heap.push(T[k], k);
            }
        }

        final int[] di = {-1, 1, 0, 0};
        final int[] dj = {0, 0, -1, 1};
        while (heap.size > 0) {
            int k = heap.pop();
            if (state[k] == 2) continue;
            state[k] = 2;
            int i = k % FIELD_W;
            int j = k / FIELD_W;
            for (int nIdx = 0; nIdx < 4; nIdx++) {
                int ni = i + di[nIdx];
                int nj = j + dj[nIdx];
                if (ni < 0 || nj < 0 || ni >= FIELD_W || nj >= FIELD_H) continue;
                int nk = nj * FIELD_W + ni;
                if (state[nk] == 2 || speed[nk] <= 0f) continue;
                float t = solveEikonal(ni, nj, nk, T, state, speed[nk]);
                if (t < T[nk]) {
                    T[nk] = t;
                    state[nk] = 1;
                    heap.push(t, nk);
                }
            }
        }

        // Extend T slowly up the beach (24 passes, inc = h / 1.5) for continuous swash-zone phase.
        float[] Tfilled = Arrays.copyOf(T, n);
        extend(Tfilled, 24, HX / 1.5f, HZ / 1.5f);

        // 3 smoothing passes to remove first-order FMM kinks while keeping phase monotonic.
        float[] Ts = Tfilled;
        float[] tmp = new float[n];
        for (int it = 0; it < 3; it++) {
            for (int j = 0; j < FIELD_H; j++) {
                for (int i = 0; i < FIELD_W; i++) {
                    int k = j * FIELD_W + i;
                    float tk = Ts[k];
                    if (!Float.isFinite(tk)) {
                        tmp[k] = tk;
                        continue;
                    }
                    float sum = tk * 4f;
                    int w = 4;
                    if (i > 0 && Float.isFinite(Ts[k - 1])) { sum += Ts[k - 1]; w++; }
                    if (i < FIELD_W - 1 && Float.isFinite(Ts[k + 1])) { sum += Ts[k + 1]; w++; }
                    if (j > 0 && Float.isFinite(Ts[k - FIELD_W])) { sum += Ts[k - FIELD_W]; w++; }
                    if (j < FIELD_H - 1 && Float.isFinite(Ts[k + FIELD_W])) { sum += Ts[k + FIELD_W]; w++; }
                    tmp[k] = sum / w;
                }
            }
            float[] swap = Ts;
            Ts = tmp;
            tmp = swap;
        }

        // Pack (T, dirX * exposure, dirZ * exposure, breakerDepth); depth is already populated.
        for (int j = 0; j < FIELD_H; j++) {
            for (int i = 0; i < FIELD_W; i++) {
                int k = j * FIELD_W + i;
                float t = Ts[k];
                float tl = i > 0 ? Ts[k - 1] : Float.POSITIVE_INFINITY;
                float tr = i < FIELD_W - 1 ? Ts[k + 1] : Float.POSITIVE_INFINITY;
                float td = j > 0 ? Ts[k - FIELD_W] : Float.POSITIVE_INFINITY;
                float tu = j < FIELD_H - 1 ? Ts[k + FIELD_W] : Float.POSITIVE_INFINITY;
                float gx = gradAxis(t, tl, tr, HX);
                float gz = gradAxis(t, td, tu, HZ);
                float len = (float) Math.hypot(gx, gz);
                float dirX = len > 1e-6f ? gx / len : 0f;
                float dirZ = len > 1e-6f ? gz / len : 0f;
                float align = dirX * SWELL_DX + dirZ * SWELL_DZ;
                float exposure = len > 1e-6f ? Math.max(0.15f, Math.min(1.0f, align)) : 0f;
                int p = k * 4;
                shoreFieldData[p] = Float.isFinite(t) ? t : 1e5f;
                shoreFieldData[p + 1] = dirX * exposure;
                shoreFieldData[p + 2] = dirZ * exposure;
            }
        }
    }

    /** Anisotropic 2D upwind Eikonal update for rectangular cells ({@code HX x HZ}). */
    private static float solveEikonal(int i, int j, int k, float[] T, byte[] state, float c) {
        if (c <= 0f) return Float.POSITIVE_INFINITY;
        float fx = HX / c;
        float fz = HZ / c;
        float tx = Float.POSITIVE_INFINITY;
        if (i > 0 && state[k - 1] == 2) tx = Math.min(tx, T[k - 1]);
        if (i < FIELD_W - 1 && state[k + 1] == 2) tx = Math.min(tx, T[k + 1]);
        float tz = Float.POSITIVE_INFINITY;
        if (j > 0 && state[k - FIELD_W] == 2) tz = Math.min(tz, T[k - FIELD_W]);
        if (j < FIELD_H - 1 && state[k + FIELD_W] == 2) tz = Math.min(tz, T[k + FIELD_W]);

        if (!Float.isFinite(tx)) return tz + fz;
        if (!Float.isFinite(tz)) return tx + fx;
        if (tx <= tz) {
            if (tz >= tx + fx) return tx + fx;
        } else {
            if (tx >= tz + fz) return tz + fz;
        }
        double fx2 = (double) fx * fx;
        double fz2 = (double) fz * fz;
        double diff = (double) tx - tz;
        double disc = Math.max(0.0, fx2 + fz2 - diff * diff);
        return (float) ((fz2 * tx + fx2 * tz + fx * fz * Math.sqrt(disc)) / (fx2 + fz2));
    }

    /** Extends finite arrival times onto land one ring per pass (reading previous pass only). */
    private static void extend(float[] F, int passes, float incX, float incZ) {
        int n = FIELD_W * FIELD_H;
        float[] prev = new float[n];
        for (int pass = 0; pass < passes; pass++) {
            System.arraycopy(F, 0, prev, 0, n);
            boolean changed = false;
            for (int j = 0; j < FIELD_H; j++) {
                for (int i = 0; i < FIELD_W; i++) {
                    int k = j * FIELD_W + i;
                    if (Float.isFinite(prev[k])) continue;
                    float sum = 0f;
                    int count = 0;
                    if (i > 0 && Float.isFinite(prev[k - 1])) { sum += prev[k - 1] + incX; count++; }
                    if (i < FIELD_W - 1 && Float.isFinite(prev[k + 1])) { sum += prev[k + 1] + incX; count++; }
                    if (j > 0 && Float.isFinite(prev[k - FIELD_W])) { sum += prev[k - FIELD_W] + incZ; count++; }
                    if (j < FIELD_H - 1 && Float.isFinite(prev[k + FIELD_W])) { sum += prev[k + FIELD_W] + incZ; count++; }
                    if (count > 0) {
                        F[k] = sum / count;
                        changed = true;
                    }
                }
            }
            if (!changed) break;
        }
    }

    private static float gradAxis(float t, float tNeg, float tPos, float h) {
        boolean fn = Float.isFinite(tNeg), fp = Float.isFinite(tPos), ft = Float.isFinite(t);
        if (fn && fp) return (tPos - tNeg) / (2f * h);
        if (fp && ft) return (tPos - t) / h;
        if (ft && fn) return (t - tNeg) / h;
        return 0f;
    }

    private static void upload(int tex, int internalFormat, int w, int h, float[] field) {
        glBindTexture(GL_TEXTURE_2D, tex);
        glTexStorage2D(GL_TEXTURE_2D, 1, internalFormat, w, h);
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, w, h, GL_RGBA, GL_FLOAT, field);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glBindTexture(GL_TEXTURE_2D, 0);
    }

    private static boolean inBounds(float x, float z) {
        return x >= FIELD_X0 && x <= FIELD_X0 + FIELD_SX && z >= FIELD_Z0 && z <= FIELD_Z0 + FIELD_SZ;
    }

    /** World Y ground height from {@link #terrainData}; returns {@code SEA_LEVEL - 500} when open sea/out of bounds. */
    float groundHeight(float x, float z) {
        if (!nearShore || !inBounds(x, z)) return SEA_LEVEL - 500f;
        return interpolate(terrainData, x, z, 0);
    }

    /** Water depth ({@code >= 0} offshore, {@code <= 0} on land, {@code 500} when open sea or outside coastal box). */
    float depth(float x, float z) {
        if (!nearShore || !inBounds(x, z)) return 500f;
        return SEA_LEVEL - interpolate(terrainData, x, z, 0);
    }

    private float breakerDepth(float x, float z) {
        if (!nearShore || !inBounds(x, z)) return 500f;
        return interpolate(shoreFieldData, x, z, 3);
    }

    private static float interpolate(float[] buf, float x, float z, int c) {
        float fx = Math.max(0f, Math.min(FIELD_W - 1.0001f, (x - FIELD_X0) / FIELD_SX * FIELD_W - 0.5f));
        float fz = Math.max(0f, Math.min(FIELD_H - 1.0001f, (z - FIELD_Z0) / FIELD_SZ * FIELD_H - 0.5f));
        int ix = (int) fx, iz = (int) fz;
        float tx = fx - ix, tz = fz - iz;
        int row0 = (iz * FIELD_W + ix) * 4 + c;
        int row1 = ((iz + 1) * FIELD_W + ix) * 4 + c;
        float a = buf[row0] + (buf[row0 + 4] - buf[row0]) * tx;
        float b = buf[row1] + (buf[row1 + 4] - buf[row1]) * tx;
        return a + (b - a) * tz;
    }

    static float attenuation(int c, float depth) {
        float a = smooth(0f, Math.min(40f, OceanSpectrum.SIZES[c] * .08f), depth);
        return FLOOR[c] * smooth(0f, .6f, depth) * (1f - a) + a;
    }

    static float surfPeriod(float roughness) {
        return 6.5f + 3f * smooth(.1f, .85f, roughness);
    }

    /**
     * Advances the surf clock. Surf phase is surfTime / period, so the clock counts cycles and
     * rescales them to the current period: a period change while the shore is on screen bends
     * the wave speed instead of sweeping every crest through many cycles at once.
     */
    void advanceSurf(float dt, float roughness) {
        float period = surfPeriod(roughness);
        surfCycles += dt / period;
        surfTime = (float) (surfCycles * period);
    }

    /** The time to pass as {@code time} to the surf and run-up functions (u_surfTime). */
    float surfTime() { return surfTime; }

    /** Temporarily overrides the bound surf clock, e.g. for ShoreSim's back-dated warm start. */
    void useSurfTime(float time) { surfTime = time; }

    /** CPU displacement for boat and interaction rendering. Mirrors waterSurf in owl_surf.glsl. */
    void sample(float x, float z, float time, float roughness) {
        dx = dy = dz = 0f;
        float endWeight = 1f - smooth(50f, 72f, Math.abs(z));
        if (endWeight <= 0f) return;
        float h = breakerDepth(x, z);
        float period = surfPeriod(roughness);
        float h0 = Math.max(3f, Math.min(14f, 1.5613f * period * period * .06f));
        if (h <= 0f || h >= h0 * 1.8f) return;

        float gx = (breakerDepth(x + 1.5f, z) - breakerDepth(x - 1.5f, z)) / 3f;
        float gz = (breakerDepth(x, z + 1.5f) - breakerDepth(x, z - 1.5f)) / 3f;
        float slope = (float) Math.hypot(gx, gz);
        if (slope < .001f) return;

        float tau = 2f * (float) Math.sqrt(h / GRAVITY) / .068f;
        float vary = .6f * (float) Math.sin(x * .031f - z * .024f) + .4f * (float) Math.sin(-x * .013f + z * .041f);
        float phase = 6.2831853f * (time + tau) / period + vary;
        float c = (float) (.5 + .5 * Math.cos(phase));
        float height = .16f + (2.4f - .16f) * smooth(.1f, .85f, roughness);
        float shoaled = height * (float) Math.pow(h0 / Math.max(h, .05f), .25)
                               * (1f - smooth(h0, h0 * 1.8f, h));
        float capped = .8f * h;
        float breaking = smooth(.75f, 1f, shoaled / Math.max(capped, .001f));
        float wave = Math.min(shoaled, capped);
        float shape = 1f + 4f * (1f - smooth(h0 * .25f, h0, h));
        float edge = smooth(0f, .35f, h) * endWeight;
        dy = wave * ((float) Math.pow(c, shape) - .55f / (float) Math.sqrt(shape + .2f)) * edge;
        float push = wave * (.3f * (float) Math.sin(phase) + .35f * breaking * smooth(.7f, 1f, c)) * edge;
        dx = -gx / slope * push;
        dz = -gz / slope * push;
    }

    private static float shoreHash1(float x) {
        int h = (int) Math.floor(x + 0.5f);
        h ^= h >>> 16;
        h *= 0x7feb352d;
        h ^= h >>> 15;
        h *= 0x846ca68b;
        h ^= h >>> 16;
        return (h & 0x00ffffff) * (1.0f / 16777216.0f);
    }

    private static float shoreBarRip(float along) {
        float w = (float) (Math.sin(along * 0.021 + 1.9) * 1.4 + Math.sin(along * 0.009 + 0.3) * 0.9);
        float r = (float) Math.sin(along * 0.059 + w);
        float width = 0.8f + (float) Math.sin(along * 0.017 + 4.1) * 0.08f;
        return smooth(width - 0.6f, 0.985f, r);
    }

    private static float shoreBarK(float along) {
        float rip = shoreBarRip(along);
        float bar = 0.9f + (float) (Math.sin(along * 0.031 + 7.3) * 0.6 + Math.sin(along * 0.083 + 1.1) * 0.4) * 0.14f;
        return bar * (1f - rip * 0.36f);
    }

    static float shoreWaveAmp(float m, float along, float roughness) {
        float baseAmp = 0.34f + roughness * 0.26f;
        float waveSet = Math.abs((float) Math.sin(m * Math.PI / 7.0)) * 0.6f + 0.55f;
        float rnd = (shoreHash1(m) - 0.5f) * 2.0f;
        float warp = (float) Math.sin(along * 0.016 + m * 0.9) * 1.6f;
        float a1 = (float) Math.sin(along * 0.062 + m * 1.7 + warp);
        float a2 = (float) Math.sin(along * 0.13 + m * 4.1 + 1.3 - warp * 0.7);
        float a3 = (float) (Math.sin(along * 0.29 + m * 2.3 + warp * 0.5) * 0.6
                + Math.sin(along * 0.47 + m * 5.9 + 0.8) * 0.4);
        float alongV = a1 * 0.6f + a2 * 0.3f + a3 * 0.07f;
        return Math.max(baseAmp * waveSet * (1f + rnd * VARIATION * 0.5f + alongV * VARIATION * 0.7f) * shoreBarK(along), 0.02f);
    }

    private static float smooth(float a, float b, float x) {
        float t = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
        return t * t * (3f - 2f * t);
    }

    /** Binds {@code u_shoreField} (unit 11), {@code u_terrainTex} (unit 13), and coastal uniforms. */
    void bind(ShaderProgram shader) {
        glActiveTexture(GL_TEXTURE0 + 11);
        glBindTexture(GL_TEXTURE_2D, nearShore ? shoreFieldTex : deepShoreFieldTex);
        if (shader.hasUniform("u_shoreField")) shader.setUniformi("u_shoreField", 11);
        if (shader.hasUniform("u_coast")) shader.setUniformi("u_coast", 11);

        glActiveTexture(GL_TEXTURE0 + 13);
        glBindTexture(GL_TEXTURE_2D, nearShore ? terrainTex : deepTerrainTex);
        if (shader.hasUniform("u_terrainTex")) shader.setUniformi("u_terrainTex", 13);

        if (shader.hasUniform("u_shoreFieldBounds")) {
            shader.setUniformf("u_shoreFieldBounds", FIELD_X0, FIELD_Z0, 1f / FIELD_SX, 1f / FIELD_SZ);
        }
        if (shader.hasUniform("u_seaLevel")) shader.setUniformf("u_seaLevel", SEA_LEVEL);
        if (shader.hasUniform("u_shoreEnabled")) shader.setUniformf("u_shoreEnabled", nearShore ? 1f : 0f);
        if (shader.hasUniform("u_surfTime")) shader.setUniformf("u_surfTime", surfTime);
        glActiveTexture(GL_TEXTURE0);
    }

    /** Binds {@code u_shoreField} (unit 11), {@code u_terrainTex} (unit 13), and uniforms to a compute program. */
    void bindCompute(int program) {
        glActiveTexture(GL_TEXTURE0 + 11);
        glBindTexture(GL_TEXTURE_2D, nearShore ? shoreFieldTex : deepShoreFieldTex);
        int loc = glGetUniformLocation(program, "u_shoreField");
        if (loc >= 0) glUniform1i(loc, 11);

        glActiveTexture(GL_TEXTURE0 + 13);
        glBindTexture(GL_TEXTURE_2D, nearShore ? terrainTex : deepTerrainTex);
        loc = glGetUniformLocation(program, "u_terrainTex");
        if (loc >= 0) glUniform1i(loc, 13);

        loc = glGetUniformLocation(program, "u_shoreFieldBounds");
        if (loc >= 0) glUniform4f(loc, FIELD_X0, FIELD_Z0, 1f / FIELD_SX, 1f / FIELD_SZ);
        loc = glGetUniformLocation(program, "u_seaLevel");
        if (loc >= 0) glUniform1f(loc, SEA_LEVEL);
        loc = glGetUniformLocation(program, "u_shoreEnabled");
        if (loc >= 0) glUniform1f(loc, nearShore ? 1f : 0f);
        loc = glGetUniformLocation(program, "u_surfTime");
        if (loc >= 0) glUniform1f(loc, surfTime);
        glActiveTexture(GL_TEXTURE0);
    }

    @Override
    public void dispose() {
        glDeleteTextures(shoreFieldTex);
        glDeleteTextures(terrainTex);
        glDeleteTextures(deepShoreFieldTex);
        glDeleteTextures(deepTerrainTex);
    }

    /** Auto-growing binary min-heap for the Fast Marching Method. */
    private static final class MinHeap {
        double[] keys;
        int[] vals;
        int size;

        MinHeap(int capacity) {
            keys = new double[capacity];
            vals = new int[capacity];
        }

        void push(double k, int v) {
            if (size == keys.length) {
                keys = Arrays.copyOf(keys, keys.length * 2);
                vals = Arrays.copyOf(vals, vals.length * 2);
            }
            int i = size++;
            while (i > 0) {
                int p = (i - 1) >>> 1;
                if (keys[p] <= k) break;
                keys[i] = keys[p];
                vals[i] = vals[p];
                i = p;
            }
            keys[i] = k;
            vals[i] = v;
        }

        int pop() {
            int top = vals[0];
            double k = keys[--size];
            int v = vals[size];
            int i = 0;
            while (true) {
                int c = (i << 1) + 1;
                if (c >= size) break;
                if (c + 1 < size && keys[c + 1] < keys[c]) c++;
                if (keys[c] >= k) break;
                keys[i] = keys[c];
                vals[i] = vals[c];
                i = c;
            }
            keys[i] = k;
            vals[i] = v;
            return top;
        }
    }
}
