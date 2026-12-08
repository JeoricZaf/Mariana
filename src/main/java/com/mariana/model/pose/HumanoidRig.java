package com.mariana.model.pose;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * A skeleton calibrated against the limits config. Calibration measures everything it relies on from the bind data and
 * refuses a rig that disagrees: the body frame, each bone's long (twist) axis, left/right mirror symmetry, the
 * anatomical zero of every joint and the swing basis each limit is measured in.
 *
 * <p>Joint coordinates use one convention everywhere: the delta {@code d = conj(zero) * local}, in the bone's own zero
 * frame, split as {@code d = swing * twist} about the bone's long axis. Swing is the 2D tip displacement
 * {@code (swing × axis)} expressed in the basis (e1, e2); twist is the signed angle about the axis.
 */
public final class HumanoidRig {
    public enum Kind { FREE, LOCKED, BALL, HINGE, HELPER }

    public final Skeleton skeleton;
    public final HumanoidLimits limits;
    final Kind[] kind;
    final int[] side;
    /** Long (twist) axis in each bone's local frame, 3 per bone. */
    final float[] axis;
    /** Anatomical zero local rotation, 4 per bone. */
    final float[] zero;
    /** Swing basis in the zero frame, 3 per bone each. */
    final float[] e1, e2;
    /** Swing and twist limits in radians. For a ball joint min/max are the ellipse's semi-axes on each side. */
    final float[] min1, max1, min2, max2, twistMin, twistMax;
    /**
     * The exponent of a ball joint's swing boundary per quadrant (4 per bone, index {@code (x<0) + 2*(y<0)}): 2 is an
     * ellipse; above 2 squares that corner off (a superellipse) where the joint's combined range really is wider than
     * an ellipse through the axis limits; below 2 cuts it in toward a straight line (1) where the combination is
     * narrower. From 1 up the region stays convex, so interpolating between valid poses stays valid.
     */
    final float[] shape;
    /** Caps in radians per second and per second squared. */
    final float[] maxSpeed, maxAccel;
    final int[] helperDriver;
    final float[] helperFraction;
    /** The helper's long axis in its driver's local frame, 3 per bone. */
    final float[] helperAxis;
    final int[][] chains;
    final float[][] chainWeights;
    final int[] chainOf;
    /** Model-space body frame measured on the bind pose. */
    final float[] forward = new float[3], left = new float[3], up = new float[3];
    /** Bind distance from pelvis to neck_01, the unit capsule radii are measured in. */
    final float torsoLength;
    final float angleTolerance, translationTolerance, stretchReport;
    final String[] keyNames;
    /** Body direction keys of the positive swing axes, for muscle names. */
    final String[] swingKey1, swingKey2;
    /** Hinges whose off-axis swing is moved into the parent's twist, keeping the limb's direction. */
    final boolean[] offAxisToParent;
    /** The child that takes twist beyond this bone's range (a forearm's excess roll goes to the wrist), or -1. */
    final int[] twistToChild;

    private final float[] t4 = new float[4], s4 = new float[4], d4 = new float[4], v3 = new float[3], w3 = new float[3];

    public HumanoidRig(Skeleton skeleton, HumanoidLimits limits) {
        this.skeleton = skeleton;
        this.limits = limits;
        int n = skeleton.size();
        kind = new Kind[n];
        side = new int[n];
        axis = new float[3 * n];
        zero = new float[4 * n];
        e1 = new float[3 * n];
        e2 = new float[3 * n];
        min1 = new float[n]; max1 = new float[n]; min2 = new float[n]; max2 = new float[n];
        shape = new float[4 * n];
        Arrays.fill(shape, 2);
        twistMin = new float[n]; twistMax = new float[n];
        maxSpeed = new float[n]; maxAccel = new float[n];
        helperDriver = new int[n];
        helperFraction = new float[n];
        helperAxis = new float[3 * n];
        chainOf = new int[n];
        keyNames = new String[n];
        swingKey1 = new String[n];
        swingKey2 = new String[n];
        offAxisToParent = new boolean[n];
        twistToChild = new int[n];
        Arrays.fill(twistToChild, -1);
        Arrays.fill(helperDriver, -1);
        Arrays.fill(chainOf, -1);
        var root = limits.root;
        var tolerance = HumanoidLimits.object(root, "tolerance");
        angleTolerance = (float) Math.toRadians(HumanoidLimits.number(tolerance, "angleDegrees"));
        translationTolerance = HumanoidLimits.number(tolerance, "translation");
        stretchReport = HumanoidLimits.number(tolerance, "stretchReport");
        bodyFrame(HumanoidLimits.object(root, "bodyFrame"));
        torsoLength = distance(skeleton.require("pelvis"), skeleton.require("neck_01"));
        float[] longAxis = HumanoidLimits.numbers(root, "longAxis", 3);
        if (!Q.normalize3(longAxis, 0)) throw new IllegalArgumentException("humanoid limits: longAxis has no direction");
        for (int i = 0; i < n; i++) {
            side[i] = HumanoidLimits.side(skeleton.names[i]);
            System.arraycopy(longAxis, 0, axis, 3 * i, 3);
            Q.copy(skeleton.bindRotation, 4 * i, zero, 4 * i);
        }
        classify(root);
        verifyAxes(HumanoidLimits.number(root, "axisCheckDegrees"));
        verifyMirror(HumanoidLimits.number(root, "mirrorCheckDegrees"));
        var defaults = HumanoidLimits.object(root, "defaults");
        float defaultSpeed = HumanoidLimits.number(defaults, "maxSpeed"), defaultAccel = HumanoidLimits.number(defaults, "maxAccel");
        for (int i = 0; i < n; i++) {
            maxSpeed[i] = (float) Math.toRadians(defaultSpeed);
            maxAccel[i] = (float) Math.toRadians(defaultAccel);
        }
        joints(HumanoidLimits.list(root, "joints"));
        helpers(HumanoidLimits.list(root, "twistHelpers"));
        var chainList = HumanoidLimits.list(root, "chains");
        chains = new int[chainList.size()][];
        chainWeights = new float[chainList.size()][];
        chains(chainList);
    }

    public int size() { return skeleton.size(); }
    public Kind kind(int bone) { return kind[bone]; }
    public String name(int bone) { return skeleton.names[bone]; }

    // ---- calibration ----

    private void bodyFrame(Map<String, Object> frame) {
        direction(frame, "up", up);
        direction(frame, "left", left);
        direction(frame, "forward", v3);
        // The hip line is symmetric on every rig, so it sets the sagittal plane; feet may toe in or out a little.
        orthogonalize(left, up);
        Q.cross3(left, 0, up, 0, forward, 0);
        Q.normalize3(forward, 0);
        orthogonalize(v3, up);
        if (Q.dot3(v3, 0, forward, 0) < .9f)
            throw new IllegalArgumentException("Rig body frame is not consistent: left x up should point where the feet do");
    }

    private void direction(Map<String, Object> frame, String key, float[] out) {
        var bones = HumanoidLimits.strings(frame, key);
        if (bones.size() != 2) throw new IllegalArgumentException("humanoid limits: bodyFrame." + key + " needs two bones");
        int a = skeleton.require(bones.get(0)), b = skeleton.require(bones.get(1));
        for (int k = 0; k < 3; k++) out[k] = skeleton.bindGlobalPosition[3 * b + k] - skeleton.bindGlobalPosition[3 * a + k];
        if (!Q.normalize3(out, 0)) throw new IllegalArgumentException("Rig body frame: " + key + " bones coincide");
    }

    private static void orthogonalize(float[] v, float[] against) {
        float d = Q.dot3(v, 0, against, 0);
        for (int k = 0; k < 3; k++) v[k] -= against[k] * d;
        if (!Q.normalize3(v, 0)) throw new IllegalArgumentException("Rig body frame axes are parallel");
    }

    private float distance(int a, int b) {
        float[] p = skeleton.bindGlobalPosition;
        float dx = p[3 * a] - p[3 * b], dy = p[3 * a + 1] - p[3 * b + 1], dz = p[3 * a + 2] - p[3 * b + 2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private void classify(Map<String, Object> root) {
        int n = skeleton.size();
        String[] owner = new String[n];
        assign(owner, HumanoidLimits.strings(root, "free"), Kind.FREE, "free");
        assign(owner, HumanoidLimits.strings(root, "locked"), Kind.LOCKED, "locked");
        for (Object entry : HumanoidLimits.list(root, "joints")) {
            @SuppressWarnings("unchecked") var joint = (Map<String, Object>) entry;
            Kind type = switch (HumanoidLimits.string(joint, "type", "")) {
                case "ball" -> Kind.BALL;
                case "hinge" -> Kind.HINGE;
                default -> throw new IllegalArgumentException("humanoid limits: joint type must be ball or hinge");
            };
            assign(owner, HumanoidLimits.strings(joint, "bones"), type, "joint");
        }
        for (Object entry : HumanoidLimits.list(root, "twistHelpers")) {
            @SuppressWarnings("unchecked") var helper = (Map<String, Object>) entry;
            assign(owner, List.of(HumanoidLimits.string(helper, "bone", null)), Kind.HELPER, "twistHelpers");
        }
        var missing = new ArrayList<String>();
        for (int i = 0; i < n; i++) if (kind[i] == null) missing.add(skeleton.names[i]);
        if (!missing.isEmpty()) throw new IllegalArgumentException("humanoid limits cover no rule for bones " + missing);
    }

    private void assign(String[] owner, List<String> patterns, Kind type, String section) {
        for (String pattern : patterns) {
            Pattern glob = HumanoidLimits.glob(pattern);
            boolean any = false;
            for (int i = 0; i < skeleton.size(); i++) {
                if (!glob.matcher(skeleton.names[i]).matches()) continue;
                if (owner[i] != null)
                    throw new IllegalArgumentException("Bone " + skeleton.names[i] + " matches both " + owner[i] + " and " + section + " '" + pattern + "'");
                owner[i] = section + " '" + pattern + "'";
                keyNames[i] = pattern;
                kind[i] = type;
                any = true;
            }
            if (!any && !pattern.contains("*")) throw new IllegalArgumentException("humanoid limits name bone " + pattern + ", which this rig lacks");
        }
    }

    private void verifyAxes(float degrees) {
        float cos = (float) Math.cos(Math.toRadians(degrees));
        for (int i = 0; i < skeleton.size(); i++) {
            if (kind[i] == Kind.LOCKED) continue;
            int chainChild = -1, count = 0;
            for (int c : skeleton.children(i)) {
                if (kind[c] == Kind.HELPER || kind[c] == Kind.LOCKED) continue;
                chainChild = c;
                count++;
            }
            if (count != 1) continue;
            System.arraycopy(skeleton.bindTranslation, 3 * chainChild, v3, 0, 3);
            if (Q.length3(v3, 0) < 1e-3f) continue;
            Q.normalize3(v3, 0);
            if (Q.dot3(v3, 0, axis, 3 * i) < cos)
                throw new IllegalArgumentException(String.format(Locale.ROOT,
                    "Bone %s: child %s lies %.1f deg off the configured long axis", skeleton.names[i], skeleton.names[chainChild],
                    Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, Q.dot3(v3, 0, axis, 3 * i)))))));
        }
    }

    /** Right bones must be the left bones reflected across the sagittal plane, with local X flipped. */
    private void verifyMirror(float degrees) {
        float cos = (float) Math.cos(Math.toRadians(degrees));
        for (int i = 0; i < skeleton.size(); i++) {
            if (side[i] != 1 || kind[i] == Kind.LOCKED) continue;
            String name = skeleton.names[i];
            int r = skeleton.find(name.substring(0, name.length() - 2) + "_r");
            if (r < 0) throw new IllegalArgumentException("Bone " + name + " has no right-side partner");
            for (int k = 0; k < 3; k++) {
                float sign = k == 0 ? -1 : 1;
                Q.rotate(skeleton.bindGlobalRotation, 4 * i, k == 0 ? 1 : 0, k == 1 ? 1 : 0, k == 2 ? 1 : 0, v3, 0);
                reflect(v3);
                Q.rotate(skeleton.bindGlobalRotation, 4 * r, k == 0 ? 1 : 0, k == 1 ? 1 : 0, k == 2 ? 1 : 0, w3, 0);
                if (sign * Q.dot3(v3, 0, w3, 0) < cos)
                    throw new IllegalArgumentException("Bones " + name + " and its right partner are not mirror images (axis " + "XYZ".charAt(k) + ")");
            }
        }
    }

    private void reflect(float[] v) {
        float d = 2 * Q.dot3(v, 0, left, 0);
        for (int k = 0; k < 3; k++) v[k] -= left[k] * d;
    }

    /** Model-space unit vector for a body direction key on a bone's side. */
    void bodyDirection(String key, int boneSide, float[] out, int oi) {
        float[] base;
        float sign = 1;
        switch (key) {
            case "forward" -> base = forward;
            case "back" -> { base = forward; sign = -1; }
            case "up" -> base = up;
            case "down" -> { base = up; sign = -1; }
            case "left" -> base = left;
            case "right" -> { base = left; sign = -1; }
            case "out", "in" -> {
                if (boneSide == 0) throw new IllegalArgumentException("humanoid limits: '" + key + "' needs a left or right bone");
                base = left;
                sign = key.equals("out") ? boneSide : -boneSide;
            }
            default -> throw new IllegalArgumentException("humanoid limits: unknown direction '" + key + "'");
        }
        out[oi] = base[0] * sign; out[oi + 1] = base[1] * sign; out[oi + 2] = base[2] * sign;
    }

    static String opposite(String key) {
        return switch (key) {
            case "forward" -> "back"; case "back" -> "forward";
            case "up" -> "down"; case "down" -> "up";
            case "left" -> "right"; case "right" -> "left";
            case "out" -> "in"; case "in" -> "out";
            default -> throw new IllegalArgumentException("humanoid limits: unknown direction '" + key + "'");
        };
    }

    private void parentBindGlobal(int bone, float[] out) {
        int p = skeleton.parent[bone];
        if (p < 0) Q.identity(out, 0);
        else Q.copy(skeleton.bindGlobalRotation, 4 * p, out, 0);
    }

    @SuppressWarnings("unchecked")
    private void joints(List<Object> entries) {
        for (Object entry : entries) {
            var joint = (Map<String, Object>) entry;
            for (String pattern : HumanoidLimits.strings(joint, "bones")) {
                Pattern glob = HumanoidLimits.glob(pattern);
                for (int i = 0; i < skeleton.size(); i++) if (glob.matcher(skeleton.names[i]).matches()) joint(i, joint);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void joint(int i, Map<String, Object> joint) {
        String name = skeleton.names[i];
        boolean hinge = kind[i] == Kind.HINGE;
        String zeroMode = HumanoidLimits.string(joint, "zero", hinge ? "straight" : "bind");
        float[] pg = new float[4], target = new float[3], bindDir = new float[3], arc = new float[4];
        parentBindGlobal(i, pg);
        Q.rotate(skeleton.bindRotation, 4 * i, axis, 3 * i, bindDir, 0);
        switch (zeroMode) {
            case "bind" -> { }
            case "straight" -> {
                int p = skeleton.parent[i];
                if (p < 0) throw new IllegalArgumentException("Bone " + name + " has no parent to straighten against");
                System.arraycopy(axis, 3 * p, target, 0, 3);
                Q.fromTo(bindDir, 0, target, 0, arc, 0);
                Q.mul(arc, 0, skeleton.bindRotation, 4 * i, zero, 4 * i);
            }
            case "center" -> {
                var center = HumanoidLimits.object(joint, "center");
                float[] sum = new float[3], d = new float[3];
                for (var e : center.entrySet()) {
                    bodyDirection(e.getKey(), side[i], d, 0);
                    float w = HumanoidLimits.number(center, e.getKey());
                    for (int k = 0; k < 3; k++) sum[k] += d[k] * w;
                }
                if (!Q.normalize3(sum, 0)) throw new IllegalArgumentException("Bone " + name + " has a zero-length center");
                Q.inverseRotate(pg, 0, sum, 0, target, 0);
                Q.fromTo(bindDir, 0, target, 0, arc, 0);
                Q.mul(arc, 0, skeleton.bindRotation, 4 * i, zero, 4 * i);
            }
            default -> throw new IllegalArgumentException("Bone " + name + ": zero must be bind, straight or center");
        }
        if (hinge) {
            swingKey1[i] = HumanoidLimits.string(joint, "flexToward", null);
            localDirection(i, swingKey1[i], pg, e1, 3 * i);
            Q.cross3(axis, 3 * i, e1, 3 * i, e2, 3 * i);
            switch (HumanoidLimits.string(joint, "offAxis", "drop")) {
                case "drop" -> { }
                case "parent" -> {
                    int p = skeleton.parent[i];
                    if (!zeroMode.equals("straight") || p < 0 || (kind[p] != Kind.BALL && kind[p] != Kind.HINGE))
                        throw new IllegalArgumentException("Bone " + name + ": offAxis parent needs a straight zero and a jointed parent");
                    offAxisToParent[i] = true;
                }
                default -> throw new IllegalArgumentException("Bone " + name + ": offAxis must be drop or parent");
            }
            float[] flex = HumanoidLimits.numbers(joint, "flex", 2);
            if (flex[0] > flex[1]) throw new IllegalArgumentException("Bone " + name + ": flex range is reversed");
            min1[i] = rad(flex[0]); max1[i] = rad(flex[1]);
        } else {
            var swing = HumanoidLimits.object(joint, "swing");
            if (swing.size() != 4) throw new IllegalArgumentException("Bone " + name + ": swing needs four directions");
            var keys = new ArrayList<>(swing.keySet());
            String a = keys.get(0), b = null;
            for (String k : keys) if (!k.equals(a) && !k.equals(opposite(a))) { b = k; break; }
            if (b == null || !swing.containsKey(opposite(a)) || !swing.containsKey(opposite(b)))
                throw new IllegalArgumentException("Bone " + name + ": swing needs two opposite pairs");
            swingKey1[i] = a;
            swingKey2[i] = b;
            localDirection(i, a, pg, e1, 3 * i);
            localDirection(i, b, pg, e2, 3 * i);
            float d = Q.dot3(e2, 3 * i, e1, 3 * i);
            for (int k = 0; k < 3; k++) e2[3 * i + k] -= e1[3 * i + k] * d;
            if (!Q.normalize3(e2, 3 * i)) throw new IllegalArgumentException("Bone " + name + ": swing directions are parallel");
            max1[i] = rad(HumanoidLimits.number(swing, a)); min1[i] = -rad(HumanoidLimits.number(swing, opposite(a)));
            max2[i] = rad(HumanoidLimits.number(swing, b)); min2[i] = -rad(HumanoidLimits.number(swing, opposite(b)));
            if (max1[i] < 0 || min1[i] > 0 || max2[i] < 0 || min2[i] > 0)
                throw new IllegalArgumentException("Bone " + name + ": swing limits must not be negative");
            if (joint.containsKey("shape")) {
                for (var corner : HumanoidLimits.object(joint, "shape").entrySet()) {
                    String[] pair = corner.getKey().split("/");
                    int quadrant = pair.length != 2 ? -1
                        : pair[0].equals(a) ? 0 : pair[0].equals(opposite(a)) ? 1 : -1;
                    int second = pair.length != 2 ? -1 : pair[1].equals(b) ? 0 : pair[1].equals(opposite(b)) ? 2 : -1;
                    if (quadrant < 0 || second < 0)
                        throw new IllegalArgumentException("Bone " + name + ": shape corner " + corner.getKey() + " must be " + a + "|" + opposite(a) + "/" + b + "|" + opposite(b));
                    float p = HumanoidLimits.number(HumanoidLimits.object(joint, "shape"), corner.getKey());
                    if (!(p >= 1 && p <= 8)) throw new IllegalArgumentException("Bone " + name + ": shape must be from 1 to 8");
                    shape[4 * i + quadrant + second] = p;
                }
            }
        }
        String excess = HumanoidLimits.string(joint, "twistExcess", "clamp");
        if (excess.startsWith("child:")) {
            int child = skeleton.require(HumanoidLimits.forSide(excess.substring(6), name));
            if (skeleton.parent[child] != i) throw new IllegalArgumentException("Bone " + name + ": twistExcess child must be its child");
            System.arraycopy(skeleton.bindTranslation, 3 * child, v3, 0, 3);
            Q.normalize3(v3, 0);
            if (Q.dot3(v3, 0, axis, 3 * i) < .999f)
                throw new IllegalArgumentException("Bone " + name + ": twistExcess child must sit on its long axis");
            twistToChild[i] = child;
        } else if (!excess.equals("clamp")) {
            throw new IllegalArgumentException("Bone " + name + ": twistExcess must be clamp or child:<bone>");
        }
        float[] twist = HumanoidLimits.numbers(joint, "twist", 2);
        if (twist[0] > twist[1]) throw new IllegalArgumentException("Bone " + name + ": twist range is reversed");
        twistMin[i] = rad(side[i] < 0 ? -twist[1] : twist[0]);
        twistMax[i] = rad(side[i] < 0 ? -twist[0] : twist[1]);
        if (joint.containsKey("maxSpeed")) maxSpeed[i] = rad(HumanoidLimits.number(joint, "maxSpeed"));
        if (joint.containsKey("maxAccel")) maxAccel[i] = rad(HumanoidLimits.number(joint, "maxAccel"));
    }

    /** A body direction as a unit tip displacement in the bone's zero frame, perpendicular to its long axis. */
    private void localDirection(int i, String key, float[] parentGlobal, float[] out, int oi) {
        if (key == null) throw new IllegalArgumentException("Bone " + skeleton.names[i] + " needs flexToward");
        float[] zeroGlobal = new float[4], d = new float[3];
        Q.mul(parentGlobal, 0, zero, 4 * i, zeroGlobal, 0);
        bodyDirection(key, side[i], d, 0);
        Q.inverseRotate(zeroGlobal, 0, d, 0, out, oi);
        float along = Q.dot3(out, oi, axis, 3 * i);
        for (int k = 0; k < 3; k++) out[oi + k] -= axis[3 * i + k] * along;
        if (Q.length3(out, oi) < .25f)
            throw new IllegalArgumentException("Bone " + skeleton.names[i] + ": direction '" + key + "' runs along the bone");
        Q.normalize3(out, oi);
    }

    @SuppressWarnings("unchecked")
    private void helpers(List<Object> entries) {
        for (Object entry : entries) {
            var helper = (Map<String, Object>) entry;
            Pattern glob = HumanoidLimits.glob(HumanoidLimits.string(helper, "bone", null));
            String driverPattern = HumanoidLimits.string(helper, "driver", null);
            float fraction = HumanoidLimits.number(helper, "fraction");
            for (int i = 0; i < skeleton.size(); i++) {
                if (!glob.matcher(skeleton.names[i]).matches()) continue;
                int driver = skeleton.require(HumanoidLimits.forSide(driverPattern, skeleton.names[i]));
                if (kind[driver] != Kind.BALL && kind[driver] != Kind.HINGE)
                    throw new IllegalArgumentException("Twist helper " + skeleton.names[i] + " needs a jointed driver");
                helperDriver[i] = driver;
                helperFraction[i] = fraction;
                // The helper's long axis in the driver's local frame, as the retargeter measures roll.
                float[] rel = new float[4];
                Q.conjMul(skeleton.bindGlobalRotation, 4 * driver, skeleton.bindGlobalRotation, 4 * i, rel, 0);
                Q.rotate(rel, 0, axis, 3 * i, helperAxis, 3 * i);
                Q.normalize3(helperAxis, 3 * i);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void chains(List<Object> entries) {
        for (int c = 0; c < entries.size(); c++) {
            var chain = (Map<String, Object>) entries.get(c);
            var bones = HumanoidLimits.strings(chain, "bones");
            float[] weights = HumanoidLimits.numbers(chain, "weights", bones.size());
            chains[c] = new int[bones.size()];
            float total = 0;
            for (float w : weights) {
                if (!(w > 0)) throw new IllegalArgumentException("humanoid limits: chain weights must be positive");
                total += w;
            }
            chainWeights[c] = new float[bones.size()];
            for (int k = 0; k < bones.size(); k++) {
                int bone = skeleton.require(bones.get(k));
                if (kind[bone] != Kind.BALL) throw new IllegalArgumentException("Chain bone " + bones.get(k) + " must be a ball joint");
                if (chainOf[bone] >= 0) throw new IllegalArgumentException("Bone " + bones.get(k) + " is in two chains");
                chains[c][k] = bone;
                chainOf[bone] = c;
                chainWeights[c][k] = weights[k] / total;
            }
        }
    }

    static float rad(float degrees) { return (float) Math.toRadians(degrees); }

    // ---- joint coordinates ----

    /**
     * Writes (swing along e1, swing along e2, twist) in radians for a local rotation of a BALL or HINGE bone.
     * The rotation must be unit length.
     */
    public void coordinates(int bone, float[] q, int qi, float[] out, int oi) {
        Q.conjMul(zero, 4 * bone, q, qi, d4, 0);
        if (d4[3] < 0) Q.negate(d4, 0);
        int a = 3 * bone;
        float p = d4[0] * axis[a] + d4[1] * axis[a + 1] + d4[2] * axis[a + 2];
        Q.set(t4, 0, axis[a] * p, axis[a + 1] * p, axis[a + 2] * p, d4[3]);
        if (!Q.normalize(t4, 0)) Q.identity(t4, 0);
        float twist = (float) (2 * Math.atan2(t4[0] * axis[a] + t4[1] * axis[a + 1] + t4[2] * axis[a + 2], t4[3]));
        if (twist > Math.PI) twist -= (float) (2 * Math.PI);
        if (twist < -Math.PI) twist += (float) (2 * Math.PI);
        Q.mulConj(d4, 0, t4, 0, s4, 0);
        Q.log(s4, 0, v3, 0);
        Q.cross3(v3, 0, axis, a, w3, 0);
        out[oi] = Q.dot3(w3, 0, e1, a);
        out[oi + 1] = Q.dot3(w3, 0, e2, a);
        out[oi + 2] = twist;
    }

    /** Builds the local rotation of a BALL or HINGE bone from joint coordinates. */
    public void rotation(int bone, float x, float y, float twist, float[] out, int oi) {
        int a = 3 * bone;
        for (int k = 0; k < 3; k++) w3[k] = e1[a + k] * x + e2[a + k] * y;
        Q.cross3(axis, a, w3, 0, v3, 0);
        Q.exp(v3, 0, s4, 0);
        Q.axisAngle(t4, 0, axis[a], axis[a + 1], axis[a + 2], twist);
        Q.mul(s4, 0, t4, 0, d4, 0);
        Q.mul(zero, 4 * bone, d4, 0, out, oi);
        Q.normalize(out, oi);
    }

    /** True when joint coordinates lie inside the limits, within the angle tolerance. */
    public boolean inside(int bone, float x, float y, float twist) {
        float tol = angleTolerance;
        if (twist < twistMin[bone] - tol || twist > twistMax[bone] + tol) return false;
        if (kind[bone] == Kind.HINGE) return x >= min1[bone] - tol && x <= max1[bone] + tol && Math.abs(y) <= tol;
        return ellipse(bone, x, y) <= 1 + tol / Math.max(1e-3f, Math.min(semi(max1[bone], min1[bone], x), semi(max2[bone], min2[bone], y)));
    }

    /**
     * The norm of a swing against its quadrant's boundary, {@code (|x/a|^p + |y/b|^p)^(1/p)}: 1 on the limit. The norm
     * scales linearly with the swing, so dividing by it projects radially onto the boundary.
     */
    float ellipse(int bone, float x, float y) {
        float ax = semi(max1[bone], min1[bone], x), ay = semi(max2[bone], min2[bone], y);
        float ex = ax <= 0 ? (Math.abs(x) <= 1e-6f ? 0 : Float.POSITIVE_INFINITY) : Math.abs(x / ax);
        float ey = ay <= 0 ? (Math.abs(y) <= 1e-6f ? 0 : Float.POSITIVE_INFINITY) : Math.abs(y / ay);
        float p = shape[4 * bone + (x < 0 ? 1 : 0) + (y < 0 ? 2 : 0)];
        if (p == 2) return (float) Math.sqrt(ex * ex + ey * ey);
        float m = Math.max(ex, ey);
        if (m == 0 || m == Float.POSITIVE_INFINITY) return m;
        // Scaled by the larger term so the powers stay in [0, 1].
        return m * (float) Math.pow(Math.pow(ex / m, p) + Math.pow(ey / m, p), 1 / p);
    }

    private static float semi(float max, float min, float value) { return value >= 0 ? max : -min; }

    /**
     * Projects joint coordinates into the limits in place: hinge swing is clamped to its interval and its off-axis swing
     * removed; ball swing is scaled radially onto the elliptical cone (never clamped per axis); twist is clamped.
     * Returns true when anything changed.
     */
    public boolean project(int bone, float[] c, int ci) {
        float x = c[ci], y = c[ci + 1], twist = c[ci + 2];
        if (kind[bone] == Kind.HINGE) {
            x = Math.max(min1[bone], Math.min(max1[bone], x));
            y = 0;
        } else {
            float ax = semi(max1[bone], min1[bone], x), ay = semi(max2[bone], min2[bone], y);
            if (ax <= 0) x = 0;
            if (ay <= 0) y = 0;
            float norm = ellipse(bone, x, y);
            if (norm > 1) { x /= norm; y /= norm; }
        }
        twist = Math.max(twistMin[bone], Math.min(twistMax[bone], twist));
        boolean changed = x != c[ci] || y != c[ci + 1] || twist != c[ci + 2];
        c[ci] = x; c[ci + 1] = y; c[ci + 2] = twist;
        return changed;
    }

    /** Muscle-space value in [-1, 1] for a coordinate, with 0 at the joint's zero whenever the range contains it. */
    static float toMuscle(float value, float min, float max) {
        if (max <= min) return 0;
        if (min <= 0 && max >= 0) return value >= 0 ? (max == 0 ? 0 : value / max) : (min == 0 ? 0 : -value / min);
        return 2 * (value - min) / (max - min) - 1;
    }

    static float fromMuscle(float m, float min, float max) {
        if (min <= 0 && max >= 0) return m >= 0 ? m * max : -m * min;
        return min + (m + 1) * .5f * (max - min);
    }
}
