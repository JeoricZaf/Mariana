package com.mariana.model.pose;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Simplified collision capsules for the major body segments, sized from the rig's bind proportions so a child's body
 * gets a child's capsules. Pairs list which limb capsule is checked against which obstacle; a bone and its direct
 * parent are never paired. The first capsule of a pair is the one pushed out, by rotating its push joint.
 */
final class BodyCapsules {
    final String[] names;
    final int[] from, to, pushJoint;
    final float[] radius, fromOffset, fromUp, toUp, forward;
    final int[] pairLimb, pairObstacle;
    final int iterations;
    final float slop;

    @SuppressWarnings("unchecked")
    BodyCapsules(HumanoidRig rig, Map<String, Object> config) {
        var skeleton = rig.skeleton;
        float unit = rig.torsoLength;
        var segments = HumanoidLimits.object(config, "segments");
        var push = HumanoidLimits.object(config, "pushJoints");
        var names = new ArrayList<String>();
        var rows = new ArrayList<float[]>();
        var bones = new ArrayList<int[]>();
        var index = new HashMap<String, Integer>();
        for (var entry : segments.entrySet()) {
            var segment = (Map<String, Object>) entry.getValue();
            String key = entry.getKey();
            for (String side : key.contains("*") ? List.of("l", "r") : List.of("")) {
                String name = side.isEmpty() ? key : key.replace("*", side);
                String bone = side.isEmpty() ? "_" : "_" + side;
                int a = skeleton.require(resolve(HumanoidLimits.string(segment, "from", null), bone));
                int b = skeleton.require(resolve(HumanoidLimits.string(segment, "to", null), bone));
                int joint = -1;
                if (push.containsKey(key)) joint = skeleton.require(resolve(HumanoidLimits.string(push, key, null), bone));
                index.put(name, names.size());
                names.add(name);
                bones.add(new int[] {a, b, joint});
                rows.add(new float[] {
                    HumanoidLimits.number(segment, "radius") * unit,
                    HumanoidLimits.number(segment, "fromOffset", 0),
                    HumanoidLimits.number(segment, "fromUp", 0) * unit,
                    HumanoidLimits.number(segment, "toUp", 0) * unit,
                    HumanoidLimits.number(segment, "forward", 0) * unit});
            }
        }
        int n = names.size();
        this.names = names.toArray(new String[0]);
        from = new int[n]; to = new int[n]; pushJoint = new int[n];
        radius = new float[n]; fromOffset = new float[n]; fromUp = new float[n]; toUp = new float[n]; forward = new float[n];
        for (int i = 0; i < n; i++) {
            from[i] = bones.get(i)[0]; to[i] = bones.get(i)[1]; pushJoint[i] = bones.get(i)[2];
            float[] r = rows.get(i);
            radius[i] = r[0]; fromOffset[i] = r[1]; fromUp[i] = r[2]; toUp[i] = r[3]; forward[i] = r[4];
        }
        var pairs = new ArrayList<int[]>();
        for (Object entry : HumanoidLimits.list(config, "pairs")) {
            var pair = (List<Object>) entry;
            String limb = HumanoidLimits.string(pair.get(0), "pairs"), obstacle = HumanoidLimits.string(pair.get(1), "pairs");
            for (String side : limb.contains("*") || obstacle.contains("*") ? List.of("l", "r") : List.of("")) {
                Integer a = index.get(side.isEmpty() ? limb : limb.replace("*", side));
                Integer b = index.get(side.isEmpty() ? obstacle : obstacle.replace("*", side));
                if (a == null || b == null) throw new IllegalArgumentException("humanoid limits: capsule pair " + pair + " names an unknown capsule");
                if (pushJoint[a] < 0) throw new IllegalArgumentException("humanoid limits: capsule " + this.names[a] + " has no push joint");
                if (skeleton.parent[from[a]] == from[b] || skeleton.parent[from[b]] == from[a])
                    throw new IllegalArgumentException("humanoid limits: capsules " + this.names[a] + " and " + this.names[b] + " are adjacent");
                pairs.add(new int[] {a, b});
            }
        }
        pairLimb = pairs.stream().mapToInt(p -> p[0]).toArray();
        pairObstacle = pairs.stream().mapToInt(p -> p[1]).toArray();
        iterations = (int) HumanoidLimits.number(config, "iterations");
        slop = HumanoidLimits.number(config, "slop");
    }

    private static String resolve(String pattern, String side) {
        return pattern.contains("*") ? pattern.replace("_*", side) : pattern;
    }

    int size() { return names.length; }

    /**
     * Endpoints of capsule c in model space (6 floats). Capsules that use {@code fromUp}/{@code toUp} run along the
     * from-bone's long axis; {@code forward} shifts the capsule toward the body's front so it covers flesh, not spine.
     */
    void endpoints(int c, HumanoidRig rig, float[] globalRotation, float[] globalPosition, float[] out, float[] scratch) {
        int a = from[c], b = to[c];
        for (int k = 0; k < 3; k++) {
            float pa = globalPosition[3 * a + k], pb = globalPosition[3 * b + k];
            out[k] = pa + (pb - pa) * fromOffset[c];
            out[3 + k] = pb;
        }
        if (fromUp[c] != 0 || toUp[c] != 0) {
            Q.rotate(globalRotation, 4 * a, rig.axis, 3 * a, scratch, 0);
            for (int k = 0; k < 3; k++) {
                out[k] = globalPosition[3 * a + k] + scratch[k] * fromUp[c];
                out[3 + k] = globalPosition[3 * a + k] + scratch[k] * toUp[c];
            }
        }
        if (forward[c] != 0) {
            // The pelvis carries the body's facing.
            int pelvis = rig.skeleton.find("pelvis");
            Q.mulConj(globalRotation, 4 * pelvis, rig.skeleton.bindGlobalRotation, 4 * pelvis, scratch, 0);
            Q.rotate(scratch, 0, rig.forward, 0, scratch, 0);
            for (int k = 0; k < 3; k++) { out[k] += scratch[k] * forward[c]; out[3 + k] += scratch[k] * forward[c]; }
        }
    }

    /**
     * Closest points between segments p0-p1 and q0-q1 (Ericson, Real-Time Collision Detection 5.1.9). Writes the point
     * on the first segment then the point on the second into {@code out} and returns the distance between them.
     */
    static float closest(float[] p, float[] q, float[] out) {
        float d1x = p[3] - p[0], d1y = p[4] - p[1], d1z = p[5] - p[2];
        float d2x = q[3] - q[0], d2y = q[4] - q[1], d2z = q[5] - q[2];
        float rx = p[0] - q[0], ry = p[1] - q[1], rz = p[2] - q[2];
        float a = d1x * d1x + d1y * d1y + d1z * d1z, e = d2x * d2x + d2y * d2y + d2z * d2z;
        float f = d2x * rx + d2y * ry + d2z * rz;
        float s, t;
        if (a <= 1e-12f && e <= 1e-12f) { s = 0; t = 0; }
        else if (a <= 1e-12f) { s = 0; t = clamp01(f / e); }
        else {
            float c = d1x * rx + d1y * ry + d1z * rz;
            if (e <= 1e-12f) { t = 0; s = clamp01(-c / a); }
            else {
                float b = d1x * d2x + d1y * d2y + d1z * d2z, denom = a * e - b * b;
                s = denom > 1e-12f ? clamp01((b * f - c * e) / denom) : 0;
                t = (b * s + f) / e;
                if (t < 0) { t = 0; s = clamp01(-c / a); }
                else if (t > 1) { t = 1; s = clamp01((b - c) / a); }
            }
        }
        out[0] = p[0] + d1x * s; out[1] = p[1] + d1y * s; out[2] = p[2] + d1z * s;
        out[3] = q[0] + d2x * t; out[4] = q[1] + d2y * t; out[5] = q[2] + d2z * t;
        float dx = out[0] - out[3], dy = out[1] - out[4], dz = out[2] - out[5];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static float clamp01(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
}
