package com.mariana.render;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;

/**
 * The sky's cloud noise: one seamless 256x256 RGBA tile, generated once. R holds billowy low-frequency
 * Perlin-Worley cloud shapes, G mid-frequency detail, B stretched high-altitude cirrus streaks and A
 * high-frequency edge erosion. Every channel is normalised to mean .5, deviation .17, so the shaders'
 * cover thresholds read the same on any channel. {@link SkyLight} samples the same bytes on the CPU.
 */
final class CloudNoise {
    static final int SIZE = 256;
    /** atmosphere.glsl's {@code u_cloudNoise}: above ModelBatch's binder (1-13) and every fixed water/asset unit (0, 4-15). */
    static final int UNIT = 16;
    private static final int SEED = 0x5a17;
    private static byte[] rgba;

    private CloudNoise() {}

    /** RGBA bytes, row-major, generated on first use. */
    static synchronized byte[] rgba() {
        if (rgba == null) rgba = generate();
        return rgba;
    }

    /** Bilinear, wrapping sample of one channel (0 R .. 3 A) at texture coordinates (u, v), in 0..1. */
    static float sample(int channel, float u, float v) {
        byte[] data = rgba();
        float x = u * SIZE - .5f, y = v * SIZE - .5f;
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        float fx = x - x0, fy = y - y0;
        float a = at(data, x0, y0, channel), b = at(data, x0 + 1, y0, channel);
        float c = at(data, x0, y0 + 1, channel), d = at(data, x0 + 1, y0 + 1, channel);
        return ((a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy) / 255f;
    }

    private static float at(byte[] data, int x, int y, int channel) {
        return data[(((y & (SIZE - 1)) * SIZE) + (x & (SIZE - 1))) * 4 + channel] & 255;
    }

    /** Uploads the tile: repeat wrap, linear filtering (the sky samples it at under a texel per pixel). */
    static Texture texture() {
        Pixmap pixmap = new Pixmap(SIZE, SIZE, Pixmap.Format.RGBA8888);
        pixmap.getPixels().put(rgba()).flip();
        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        texture.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        return texture;
    }

    private static byte[] generate() {
        int n = SIZE * SIZE;
        float[][] channels = new float[4][n];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float u = x / (float) SIZE, v = y / (float) SIZE;
                int i = y * SIZE + x;
                // R: billows. Perlin fBm carved by inverted Worley cells (rounded heaps, soft gaps).
                float perlin = fbm(u, v, 4, 4, 5, 1);
                float cells = 1 - (worley(u, v, 4, 11) * .625f + worley(u, v, 8, 12) * .25f + worley(u, v, 16, 13) * .125f);
                channels[0][i] = Math.max(0, Math.min(1, remap(perlin * .5f + .5f, 1 - cells, 1)));
                // G: mid-frequency detail, three octaves above R's base.
                channels[1][i] = fbm(u, v, 16, 16, 3, 2) * .7f + (1 - worley(u, v, 16, 14)) * .3f;
                // B: cirrus. Stretched along u, gently warped so streaks hook and fray.
                float warp = fbm(u, v, 3, 3, 2, 3) * .10f;
                channels[2][i] = fbm(u + warp, v + warp * .5f, 3, 12, 4, 4);
                // A: high-frequency erosion for cloud edges.
                channels[3][i] = fbm(u, v, 32, 32, 2, 5) * .6f + (1 - worley(u, v, 32, 15)) * .4f;
            }
        }
        byte[] out = new byte[n * 4];
        for (int c = 0; c < 4; c++) {
            float[] values = channels[c];
            double mean = 0, square = 0;
            for (float value : values) { mean += value; square += value * value; }
            mean /= n;
            float deviation = (float) Math.sqrt(Math.max(square / n - mean * mean, 1e-9));
            for (int i = 0; i < n; i++) {
                float value = .5f + (values[i] - (float) mean) / deviation * .17f;
                out[i * 4 + c] = (byte) Math.round(Math.max(0, Math.min(1, value)) * 255);
            }
        }
        return out;
    }

    private static float remap(float value, float low, float high) {
        return (value - low) / Math.max(high - low, 1e-4f);
    }

    /** Periodic gradient-noise fBm in [-1, 1] at base lattice periods (px, py) cells per tile. */
    private static float fbm(float u, float v, int px, int py, int octaves, int salt) {
        float sum = 0, weight = .5f, total = 0;
        for (int o = 0; o < octaves; o++) {
            sum += perlin(u * px, v * py, px, py, salt * 31 + o) * weight;
            total += weight;
            weight *= .5f;
            px *= 2;
            py *= 2;
        }
        return sum / total;
    }

    private static float perlin(float x, float y, int px, int py, int salt) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        float fx = x - x0, fy = y - y0;
        float sx = fade(fx), sy = fade(fy);
        float a = gradient(x0, y0, px, py, salt, fx, fy), b = gradient(x0 + 1, y0, px, py, salt, fx - 1, fy);
        float c = gradient(x0, y0 + 1, px, py, salt, fx, fy - 1), d = gradient(x0 + 1, y0 + 1, px, py, salt, fx - 1, fy - 1);
        return ((a + (b - a) * sx) * (1 - sy) + (c + (d - c) * sx) * sy) * 1.41f;
    }

    private static float gradient(int x, int y, int px, int py, int salt, float dx, float dy) {
        double angle = hash(Math.floorMod(x, px), Math.floorMod(y, py), salt) * Math.PI * 2;
        return (float) (Math.cos(angle) * dx + Math.sin(angle) * dy);
    }

    /** Periodic Worley F1 distance, about 0 at a feature point and near 1 between them. */
    private static float worley(float u, float v, int period, int salt) {
        float x = u * period, y = v * period;
        int cx = (int) Math.floor(x), cy = (int) Math.floor(y);
        float best = 9;
        for (int j = -1; j <= 1; j++) {
            for (int i = -1; i <= 1; i++) {
                int gx = cx + i, gy = cy + j;
                int wx = Math.floorMod(gx, period), wy = Math.floorMod(gy, period);
                float fx = gx + hash(wx, wy, salt) - x, fy = gy + hash(wx, wy, salt + 101) - y;
                best = Math.min(best, fx * fx + fy * fy);
            }
        }
        return Math.min(1, (float) Math.sqrt(best));
    }

    private static float fade(float t) { return t * t * t * (t * (t * 6 - 15) + 10); }

    private static float hash(int x, int y, int salt) {
        int h = x * 0x27d4eb2d ^ y * 0x165667b1 ^ (salt + SEED) * 0x9e3779b9;
        h ^= h >>> 15; h *= 0x85ebca6b; h ^= h >>> 13; h *= 0xc2b2ae35; h ^= h >>> 16;
        return (h >>> 8) / 16777216f;
    }
}
