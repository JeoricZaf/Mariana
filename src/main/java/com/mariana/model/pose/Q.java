package com.mariana.model.pose;

/**
 * Allocation-free quaternion and vector maths on float arrays. Quaternions are stored (x, y, z, w), the same order as
 * LibGDX. {@code mul(a, b)} is {@code a * b}: rotating a vector by the product applies {@code b} first. All results are
 * computed into locals before they are written, so an output may alias an input.
 */
public final class Q {
    private Q() {}

    static final float EPSILON = 1e-7f;

    public static void set(float[] o, int oi, float x, float y, float z, float w) {
        o[oi] = x; o[oi + 1] = y; o[oi + 2] = z; o[oi + 3] = w;
    }

    public static void identity(float[] o, int oi) { set(o, oi, 0, 0, 0, 1); }

    public static void copy(float[] a, int ai, float[] o, int oi) {
        o[oi] = a[ai]; o[oi + 1] = a[ai + 1]; o[oi + 2] = a[ai + 2]; o[oi + 3] = a[ai + 3];
    }

    /** o = a * b */
    public static void mul(float[] a, int ai, float[] b, int bi, float[] o, int oi) {
        float ax = a[ai], ay = a[ai + 1], az = a[ai + 2], aw = a[ai + 3];
        float bx = b[bi], by = b[bi + 1], bz = b[bi + 2], bw = b[bi + 3];
        o[oi] = aw * bx + ax * bw + ay * bz - az * by;
        o[oi + 1] = aw * by + ay * bw + az * bx - ax * bz;
        o[oi + 2] = aw * bz + az * bw + ax * by - ay * bx;
        o[oi + 3] = aw * bw - ax * bx - ay * by - az * bz;
    }

    /** o = conj(a) * b */
    public static void conjMul(float[] a, int ai, float[] b, int bi, float[] o, int oi) {
        float ax = -a[ai], ay = -a[ai + 1], az = -a[ai + 2], aw = a[ai + 3];
        float bx = b[bi], by = b[bi + 1], bz = b[bi + 2], bw = b[bi + 3];
        o[oi] = aw * bx + ax * bw + ay * bz - az * by;
        o[oi + 1] = aw * by + ay * bw + az * bx - ax * bz;
        o[oi + 2] = aw * bz + az * bw + ax * by - ay * bx;
        o[oi + 3] = aw * bw - ax * bx - ay * by - az * bz;
    }

    /** o = a * conj(b) */
    public static void mulConj(float[] a, int ai, float[] b, int bi, float[] o, int oi) {
        float ax = a[ai], ay = a[ai + 1], az = a[ai + 2], aw = a[ai + 3];
        float bx = -b[bi], by = -b[bi + 1], bz = -b[bi + 2], bw = b[bi + 3];
        o[oi] = aw * bx + ax * bw + ay * bz - az * by;
        o[oi + 1] = aw * by + ay * bw + az * bx - ax * bz;
        o[oi + 2] = aw * bz + az * bw + ax * by - ay * bx;
        o[oi + 3] = aw * bw - ax * bx - ay * by - az * bz;
    }

    public static float dot(float[] a, int ai, float[] b, int bi) {
        return a[ai] * b[bi] + a[ai + 1] * b[bi + 1] + a[ai + 2] * b[bi + 2] + a[ai + 3] * b[bi + 3];
    }

    public static void negate(float[] o, int oi) {
        o[oi] = -o[oi]; o[oi + 1] = -o[oi + 1]; o[oi + 2] = -o[oi + 2]; o[oi + 3] = -o[oi + 3];
    }

    /** True when all four components are finite. */
    public static boolean finite(float[] a, int ai) {
        return Float.isFinite(a[ai]) && Float.isFinite(a[ai + 1]) && Float.isFinite(a[ai + 2]) && Float.isFinite(a[ai + 3]);
    }

    /** Normalizes in place. Returns false, leaving the value untouched, when it is non-finite or too short to have a direction. */
    public static boolean normalize(float[] o, int oi) {
        if (!finite(o, oi)) return false;
        double length = Math.sqrt((double) o[oi] * o[oi] + (double) o[oi + 1] * o[oi + 1]
            + (double) o[oi + 2] * o[oi + 2] + (double) o[oi + 3] * o[oi + 3]);
        if (!(length > 1e-6) || !Double.isFinite(length)) return false;
        float inverse = (float) (1 / length);
        o[oi] *= inverse; o[oi + 1] *= inverse; o[oi + 2] *= inverse; o[oi + 3] *= inverse;
        return true;
    }

    /** Puts {@code o} in the same 4D hemisphere as {@code reference}, so the two are joined by the short arc. */
    public static boolean alignHemisphere(float[] o, int oi, float[] reference, int ri) {
        if (dot(o, oi, reference, ri) >= 0) return false;
        negate(o, oi);
        return true;
    }

    /** o = q v conj(q) */
    public static void rotate(float[] q, int qi, float[] v, int vi, float[] o, int oi) {
        rotate(q, qi, v[vi], v[vi + 1], v[vi + 2], o, oi);
    }

    public static void rotate(float[] q, int qi, float vx, float vy, float vz, float[] o, int oi) {
        float x = q[qi], y = q[qi + 1], z = q[qi + 2], w = q[qi + 3];
        // t = 2 * cross(q.xyz, v); v' = v + w t + cross(q.xyz, t)
        float tx = 2 * (y * vz - z * vy), ty = 2 * (z * vx - x * vz), tz = 2 * (x * vy - y * vx);
        o[oi] = vx + w * tx + (y * tz - z * ty);
        o[oi + 1] = vy + w * ty + (z * tx - x * tz);
        o[oi + 2] = vz + w * tz + (x * ty - y * tx);
    }

    /** o = conj(q) v q */
    public static void inverseRotate(float[] q, int qi, float[] v, int vi, float[] o, int oi) {
        float x = -q[qi], y = -q[qi + 1], z = -q[qi + 2], w = q[qi + 3];
        float vx = v[vi], vy = v[vi + 1], vz = v[vi + 2];
        float tx = 2 * (y * vz - z * vy), ty = 2 * (z * vx - x * vz), tz = 2 * (x * vy - y * vx);
        o[oi] = vx + w * tx + (y * tz - z * ty);
        o[oi + 1] = vy + w * ty + (z * tx - x * tz);
        o[oi + 2] = vz + w * tz + (x * ty - y * tx);
    }

    /** Rotation of {@code angle} radians about the unit axis. */
    public static void axisAngle(float[] o, int oi, float ax, float ay, float az, float angle) {
        float s = (float) Math.sin(angle * .5), c = (float) Math.cos(angle * .5);
        set(o, oi, ax * s, ay * s, az * s, c);
    }

    /** Rotation vector (unit axis times angle in radians) of the short arc, angle in [0, pi]. */
    public static void log(float[] q, int qi, float[] o, int oi) {
        float x = q[qi], y = q[qi + 1], z = q[qi + 2], w = q[qi + 3];
        if (w < 0) { x = -x; y = -y; z = -z; w = -w; }
        double s = Math.sqrt((double) x * x + (double) y * y + (double) z * z);
        if (s < 1e-9) { o[oi] = 2 * x; o[oi + 1] = 2 * y; o[oi + 2] = 2 * z; return; }
        double scale = 2 * Math.atan2(s, w) / s;
        o[oi] = (float) (x * scale); o[oi + 1] = (float) (y * scale); o[oi + 2] = (float) (z * scale);
    }

    /** Quaternion of a rotation vector. */
    public static void exp(float[] v, int vi, float[] o, int oi) { exp(v[vi], v[vi + 1], v[vi + 2], o, oi); }

    public static void exp(float vx, float vy, float vz, float[] o, int oi) {
        double angle = Math.sqrt((double) vx * vx + (double) vy * vy + (double) vz * vz);
        if (angle < 1e-9) { set(o, oi, vx * .5f, vy * .5f, vz * .5f, 1); normalize(o, oi); return; }
        double s = Math.sin(angle * .5) / angle;
        set(o, oi, (float) (vx * s), (float) (vy * s), (float) (vz * s), (float) Math.cos(angle * .5));
    }

    /** Short-arc angle of a rotation in radians, in [0, pi]. */
    public static float angle(float[] q, int qi) {
        double s = Math.sqrt((double) q[qi] * q[qi] + (double) q[qi + 1] * q[qi + 1] + (double) q[qi + 2] * q[qi + 2]);
        return (float) (2 * Math.atan2(s, Math.abs(q[qi + 3])));
    }

    /** Short-arc angle between two rotations in radians. */
    public static float angleBetween(float[] a, int ai, float[] b, int bi) {
        float d = Math.min(1, Math.abs(dot(a, ai, b, bi)));
        return (float) (2 * Math.acos(d));
    }

    /** Minimal-arc rotation taking unit vector u to unit vector v. */
    public static void fromTo(float[] u, int ui, float[] v, int vi, float[] o, int oi) {
        float ux = u[ui], uy = u[ui + 1], uz = u[ui + 2], vx = v[vi], vy = v[vi + 1], vz = v[vi + 2];
        float d = ux * vx + uy * vy + uz * vz;
        if (d < -0.999999f) {
            // Opposite: any perpendicular axis; pick a stable one.
            float px = 0, py = -uz, pz = uy;
            if (px * px + py * py + pz * pz < 1e-6f) { px = uz; py = 0; pz = -ux; }
            float l = (float) Math.sqrt(px * px + py * py + pz * pz);
            set(o, oi, px / l, py / l, pz / l, 0);
            return;
        }
        set(o, oi, uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx, 1 + d);
        normalize(o, oi);
    }

    /** Spherical interpolation along the short arc. */
    public static void slerp(float[] a, int ai, float[] b, int bi, float t, float[] o, int oi) {
        float bx = b[bi], by = b[bi + 1], bz = b[bi + 2], bw = b[bi + 3];
        float d = dot(a, ai, b, bi);
        if (d < 0) { d = -d; bx = -bx; by = -by; bz = -bz; bw = -bw; }
        float wa, wb;
        if (d > 0.9995f) { wa = 1 - t; wb = t; }
        else {
            double theta = Math.acos(d), s = Math.sin(theta);
            wa = (float) (Math.sin((1 - t) * theta) / s);
            wb = (float) (Math.sin(t * theta) / s);
        }
        set(o, oi, wa * a[ai] + wb * bx, wa * a[ai + 1] + wb * by, wa * a[ai + 2] + wb * bz, wa * a[ai + 3] + wb * bw);
        normalize(o, oi);
    }

    // ---- 3D vectors ----

    public static float dot3(float[] a, int ai, float[] b, int bi) {
        return a[ai] * b[bi] + a[ai + 1] * b[bi + 1] + a[ai + 2] * b[bi + 2];
    }

    public static float length3(float[] a, int ai) { return (float) Math.sqrt(dot3(a, ai, a, ai)); }

    public static void cross3(float[] a, int ai, float[] b, int bi, float[] o, int oi) {
        float x = a[ai + 1] * b[bi + 2] - a[ai + 2] * b[bi + 1];
        float y = a[ai + 2] * b[bi] - a[ai] * b[bi + 2];
        float z = a[ai] * b[bi + 1] - a[ai + 1] * b[bi];
        o[oi] = x; o[oi + 1] = y; o[oi + 2] = z;
    }

    public static boolean normalize3(float[] o, int oi) {
        float l = length3(o, oi);
        if (!(l > 1e-9f) || !Float.isFinite(l)) return false;
        o[oi] /= l; o[oi + 1] /= l; o[oi + 2] /= l;
        return true;
    }

    public static boolean finite3(float[] a, int ai) {
        return Float.isFinite(a[ai]) && Float.isFinite(a[ai + 1]) && Float.isFinite(a[ai + 2]);
    }
}
