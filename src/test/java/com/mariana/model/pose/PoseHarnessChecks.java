package com.mariana.model.pose;

import com.mariana.model.pose.HumanoidRig.Kind;
import com.mariana.model.pose.ViolationReport.Type;
import com.mariana.render.CharacterRigs;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * The humanoid pose harness against hostile input. Geometric checks measure the output from bone positions (bend
 * sides, bone lengths, directions in the body frame), not from the harness's own joint coordinates, wherever they can.
 */
public final class PoseHarnessChecks {
    /** An adult woman, a child and the bangka fisherman: three proportions and two clip retargets. */
    private static final String[] MODELS = {"maria", "vincent-child", "fisherman-bangka"};
    private static final float DT = 1 / 60f;
    private static final Map<String, Skeleton> SKELETONS = new HashMap<>();

    private PoseHarnessChecks() {}

    private static HumanoidRig rig(String model) {
        return new HumanoidRig(SKELETONS.computeIfAbsent(model, CharacterRigs::skeleton), HumanoidLimits.shipped());
    }

    /** The calibration every rule depends on: body frame, long axes and left/right mirroring, on every model. */
    public static void rigAxes() {
        for (String model : CharacterRigs.names()) {
            var rig = rig(model);
            check(rig.forward[2] > .99f, model + ": the body faces model +Z");
            check(rig.left[0] > .99f, model + ": the body's left is model +X");
            check(rig.up[1] > .99f, model + ": the body's up is model +Y");
            var sk = rig.skeleton;
            for (String bone : new String[] {"spine_01", "spine_02", "neck_01", "upperarm_l", "lowerarm_l",
                    "thigh_l", "calf_l", "upperarm_r", "lowerarm_r", "thigh_r", "calf_r"}) {
                int i = sk.require(bone);
                check(Math.abs(rig.axis[3 * i + 2] + 1) < 1e-5f, model + ": " + bone + "'s long axis is local -Z");
                int child = -1;
                for (int c = 0; c < sk.size(); c++)
                    if (sk.parent[c] == i && !sk.names[c].contains("twist") && !sk.names[c].startsWith("clavicle")
                        && !sk.names[c].startsWith("thigh")) child = c;
                float[] d = {sk.bindTranslation[3 * child], sk.bindTranslation[3 * child + 1], sk.bindTranslation[3 * child + 2]};
                Q.normalize3(d, 0);
                check(-d[2] > Math.cos(Math.toRadians(3)), model + ": " + bone + "'s child lies on its long axis");
            }
            for (int i = 0; i < sk.size(); i++) {
                String name = sk.names[i];
                if (!name.endsWith("_l") || (rig.kind[i] != Kind.BALL && rig.kind[i] != Kind.HINGE)) continue;
                int r = sk.require(name.substring(0, name.length() - 2) + "_r");
                check(rig.kind[r] == rig.kind[i] && rig.max1[r] == rig.max1[i] && rig.min1[r] == rig.min1[i]
                    && rig.max2[r] == rig.max2[i] && rig.min2[r] == rig.min2[i], model + ": " + name + " swing limits mirror");
                check(rig.twistMin[r] == -rig.twistMax[i] && rig.twistMax[r] == -rig.twistMin[i],
                    model + ": " + name + " twist limits mirror by sign");
            }
        }
    }

    /**
     * At least 5,000 seeded hostile inputs: random and garbage rotations, stretched translations, out-of-range
     * muscles, wild IK targets and bad time steps. Every output must be finite and normalized, inside every joint
     * limit, at bind bone lengths, within the speed caps, and with locked bones at bind.
     */
    public static void fuzz() {
        var random = new Random(20261208L);
        int inputs = 0, limitFailures = 0, stretchFailures = 0, nonFinite = 0, speedFailures = 0, lockFailures = 0,
            muscleFailures = 0;
        String firstFailure = null;
        float[] c = new float[3];
        for (String model : MODELS) {
            var rig = rig(model);
            var h = new PoseHarness(rig);
            var sk = rig.skeleton;
            int n = sk.size();
            float[] bindLength = new float[n], previous = new float[4 * n];
            for (int i = 0; i < n; i++) {
                int p = sk.parent[i];
                if (p >= 0) bindLength[i] = distance(sk.bindGlobalPosition, i, sk.bindGlobalPosition, p);
            }
            int[] arms = {h.ikChain("arm_l"), h.ikChain("arm_r"), h.ikChain("leg_l"), h.ikChain("leg_r")};
            boolean history = false;
            for (int k = 0; k < 2000; k++) {
                if (random.nextInt(60) == 0) { h.reset(); history = false; }
                h.clearControls();
                for (int i = 0; i < n; i++) randomRotation(random, sk, i, h.rotation);
                for (int i = 0; i < n; i++) {
                    for (int a = 0; a < 3; a++) {
                        float bind = sk.bindTranslation[3 * i + a];
                        int mode = random.nextInt(40);
                        h.translation[3 * i + a] = mode == 0 ? Float.NaN : mode == 1 ? Float.POSITIVE_INFINITY
                            : mode < 20 ? bind : bind + (random.nextFloat() - .5f) * (sk.names[i].equals("pelvis") ? 6 : 1);
                    }
                }
                for (int m = 0; m < h.muscles.size(); m++) {
                    if (random.nextInt(5) != 0) continue;
                    int mode = random.nextInt(20);
                    h.setMuscle(m, mode == 0 ? Float.NaN : (random.nextFloat() - .5f) * 6);
                }
                int pelvis = sk.require("pelvis");
                for (int chain : arms) {
                    if (random.nextInt(4) != 0) continue;
                    float x = sk.bindGlobalPosition[3 * pelvis] + (random.nextFloat() - .5f) * 4;
                    float y = sk.bindGlobalPosition[3 * pelvis + 1] + (random.nextFloat() - .5f) * 4;
                    float z = sk.bindGlobalPosition[3 * pelvis + 2] + (random.nextFloat() - .5f) * 4;
                    h.setEffector(chain, random.nextInt(30) == 0 ? Float.NaN : x, y, z);
                }
                float[] steps = {DT, 1 / 30f, 0, -1, Float.NaN, 1e-6f, .5f, random.nextFloat() * .2f};
                float dt = steps[random.nextInt(steps.length)];
                var report = h.enforce(dt, random.nextBoolean(), 0);
                inputs++;
                float used = !(dt > 0) || !Float.isFinite(dt) ? h.nominalDt : Math.min(dt, h.maxDt);
                boolean pushed = report.count(Type.SELF_COLLISION) > 0;
                for (int i = 0; i < n; i++) {
                    int o = 4 * i, t = 3 * i;
                    float length = (float) Math.sqrt(Q.dot(h.outRotation, o, h.outRotation, o));
                    if (!Q.finite(h.outRotation, o) || Math.abs(length - 1) > 1e-3f || !Q.finite3(h.outTranslation, t)
                        || !Q.finite3(h.globalPosition, t) || !Q.finite(h.globalRotation, o)) {
                        nonFinite++;
                        if (firstFailure == null) firstFailure = model + " non-finite " + sk.names[i];
                        continue;
                    }
                    Kind kind = rig.kind[i];
                    if (kind == Kind.LOCKED && Q.angleBetween(h.outRotation, o, sk.bindRotation, o) > 1e-3f) {
                        lockFailures++;
                        if (firstFailure == null) firstFailure = model + " locked bone moved " + sk.names[i];
                    }
                    if (kind == Kind.BALL || kind == Kind.HINGE) {
                        rig.coordinates(i, h.outRotation, o, c, 0);
                        if (!rig.inside(i, c[0], c[1], c[2])) {
                            limitFailures++;
                            if (firstFailure == null) firstFailure = String.format(Locale.ROOT, "%s limit %s %.2f %.2f %.2f",
                                model, sk.names[i], Math.toDegrees(c[0]), Math.toDegrees(c[1]), Math.toDegrees(c[2]));
                        }
                        float[] muscle = {HumanoidRig.toMuscle(c[0], rig.min1[i], rig.max1[i]),
                            HumanoidRig.toMuscle(c[1], rig.min2[i], rig.max2[i]),
                            HumanoidRig.toMuscle(c[2], rig.twistMin[i], rig.twistMax[i])};
                        for (float m : muscle) if (!(Math.abs(m) <= 1.001f)) {
                            muscleFailures++;
                            if (firstFailure == null) firstFailure = model + " muscle out of [-1, 1] " + sk.names[i];
                        }
                    }
                    if (i != pelvis) {
                        boolean bindOffset = h.outTranslation[t] == sk.bindTranslation[t]
                            && h.outTranslation[t + 1] == sk.bindTranslation[t + 1] && h.outTranslation[t + 2] == sk.bindTranslation[t + 2];
                        int p = sk.parent[i];
                        boolean bindLengthKept = p < 0
                            || Math.abs(distance(h.globalPosition, i, h.globalPosition, p) - bindLength[i]) < 1e-4f;
                        if (!bindOffset || !bindLengthKept) {
                            stretchFailures++;
                            if (firstFailure == null) firstFailure = model + " stretched " + sk.names[i];
                        }
                    }
                    // The speed cap holds on every bone the collision pass did not just push.
                    boolean pushJoint = sk.names[i].startsWith("upperarm_") || sk.names[i].startsWith("thigh_");
                    if (history && kind != Kind.LOCKED && kind != Kind.HELPER && !(pushed && pushJoint)) {
                        float step = Q.angleBetween(h.outRotation, o, previous, o);
                        if (step > rig.maxSpeed[i] * used * 1.001f + 2e-3f) { // 2e-3 rad: float quaternion resolution
                            speedFailures++;
                            if (firstFailure == null) firstFailure = String.format(Locale.ROOT, "%s speed %s %.1f deg/s > %.1f",
                                model, sk.names[i], Math.toDegrees(step / used), Math.toDegrees(rig.maxSpeed[i]));
                        }
                    }
                }
                System.arraycopy(h.outRotation, 0, previous, 0, 4 * n);
                history = true;
            }
        }
        System.out.printf(Locale.ROOT, "  pose fuzz: %d inputs, %d limit, %d stretch, %d non-finite, %d speed, %d lock, %d muscle failures%n",
            inputs, limitFailures, stretchFailures, nonFinite, speedFailures, lockFailures, muscleFailures);
        check(inputs >= 5000, "the fuzz runs at least 5,000 inputs");
        check(limitFailures + stretchFailures + nonFinite + speedFailures + lockFailures + muscleFailures == 0,
            "every fuzzed output is valid; first failure: " + firstFailure);
    }

    private static void randomRotation(Random random, Skeleton sk, int i, float[] out) {
        int o = 4 * i, mode = random.nextInt(100);
        if (mode < 3) {
            float[] garbage = {Float.NaN, Float.POSITIVE_INFINITY, 0, 1e30f};
            float g = garbage[random.nextInt(garbage.length)];
            Q.set(out, o, g, mode == 2 ? 0 : g, 0, g);
        } else if (mode < 40) {
            // Uniform random rotation (Shoemake), at a random non-unit length.
            float u1 = random.nextFloat(), u2 = random.nextFloat() * 6.2831855f, u3 = random.nextFloat() * 6.2831855f;
            float a = (float) Math.sqrt(1 - u1), b = (float) Math.sqrt(u1), s = .1f + random.nextFloat() * 10;
            Q.set(out, o, a * (float) Math.sin(u2) * s, a * (float) Math.cos(u2) * s, b * (float) Math.sin(u3) * s,
                b * (float) Math.cos(u3) * s);
        } else {
            float[] axis = {random.nextFloat() - .5f, random.nextFloat() - .5f, random.nextFloat() - .5f};
            if (!Q.normalize3(axis, 0)) axis[0] = 1;
            float angle = (float) Math.toRadians(random.nextFloat() * (mode < 70 ? 40 : 180));
            float[] q = new float[4];
            Q.axisAngle(q, 0, axis[0], axis[1], axis[2], angle);
            Q.mul(sk.bindRotation, o, q, 0, out, o);
            if (random.nextBoolean()) Q.negate(out, o);
        }
    }

    /**
     * Knees and elbows driven backward, straight and with a sideways component, never bend the wrong way. The bend
     * side is measured from positions: the limb's bend normal, in the parent's frame, keeps the side of the hinge.
     */
    public static void hingeInversion() {
        for (String model : MODELS) {
            var rig = rig(model);
            var h = new PoseHarness(rig);
            var sk = rig.skeleton;
            for (String limb : new String[] {"calf_l", "calf_r", "lowerarm_l", "lowerarm_r"}) {
                int mid = sk.require(limb), top = sk.parent[mid], end = -1;
                for (int c = 0; c < sk.size(); c++)
                    if (sk.parent[c] == mid && !sk.names[c].contains("twist")) end = c;
                // The hinge's bend normal in the parent's frame: the knee bends toward the body's back (normal points
                // to the body's left), the elbow keeps its bind bend.
                float[] hinge = new float[3];
                if (limb.startsWith("calf")) hinge = rig.left.clone();
                else bendNormal(sk.bindGlobalPosition, top, mid, end, hinge);
                Q.inverseRotate(sk.bindGlobalRotation, 4 * top, hinge, 0, hinge, 0);
                Q.normalize3(hinge, 0);
                for (float degrees : new float[] {-20, -60, -120, -170}) {
                    for (float sideways : new float[] {0, 25, -25}) {
                        h.reset();
                        h.clearControls();
                        System.arraycopy(sk.bindRotation, 0, h.rotation, 0, h.rotation.length);
                        System.arraycopy(sk.bindTranslation, 0, h.translation, 0, h.translation.length);
                        float r = (float) Math.toRadians(degrees), s = (float) Math.toRadians(sideways);
                        rig.rotation(mid, r * (float) Math.cos(s), -r * (float) Math.sin(s), 0, h.rotation, 4 * mid);
                        h.enforce(DT, false, 0);
                        float[] normal = new float[3];
                        float bend = bendNormal(h.globalPosition, top, mid, end, normal);
                        Q.inverseRotate(h.globalRotation, 4 * top, normal, 0, normal, 0);
                        String what = String.format(Locale.ROOT, "%s %s driven %.0f deg with %.0f deg sideways", model, limb, degrees, sideways);
                        check(bend < Math.toRadians(1) || Q.dot3(normal, 0, hinge, 0) > 0, what + " does not bend backward");
                        float[] c = new float[3];
                        rig.coordinates(mid, h.outRotation, 4 * mid, c, 0);
                        check(rig.inside(mid, c[0], c[1], c[2]), what + " stays inside its hinge");
                    }
                }
            }
        }
    }

    /**
     * Ball joints driven along the diagonals between their limits. The output direction is judged by anatomy in the
     * body frame (the thigh never swings up behind the body, the arm never crosses behind the back, the foot never
     * folds past 60 deg from its rest direction), and the input must break that rule for the case to count.
     */
    public static void diagonalDislocation() {
        record Case(String bone, String a, String b, float degrees) {}
        var cases = new Case[] {
            new Case("upperarm_l", "back", "up", 135), new Case("upperarm_r", "back", "up", 135),
            new Case("upperarm_l", "back", "down", 135),
            new Case("thigh_l", "back", "in", 120), new Case("thigh_r", "back", "out", 120),
            new Case("thigh_l", "forward", "in", 150),
            new Case("foot_l", "up", "out", 120), new Case("foot_r", "down", "in", 120),
        };
        for (String model : MODELS) {
            var rig = rig(model);
            var h = new PoseHarness(rig);
            var sk = rig.skeleton;
            for (Case test : cases) {
                int bone = sk.require(test.bone), child = -1;
                for (int c = 0; c < sk.size(); c++)
                    if (sk.parent[c] == bone && !sk.names[c].contains("twist") && rig.kind[c] != Kind.LOCKED) child = c;
                int side = HumanoidLimits.side(test.bone);
                float[] a = new float[3], b = new float[3], diagonal = new float[3];
                rig.bodyDirection(test.a, side, a, 0);
                rig.bodyDirection(test.b, side, b, 0);
                for (int k = 0; k < 3; k++) diagonal[k] = a[k] + b[k];
                Q.normalize3(diagonal, 0);
                h.reset();
                h.clearControls();
                System.arraycopy(sk.bindRotation, 0, h.rotation, 0, h.rotation.length);
                System.arraycopy(sk.bindTranslation, 0, h.translation, 0, h.translation.length);
                // Swing the bone's tip from its bind direction toward the diagonal by the given angle (model space).
                float[] rest = new float[3], axis = new float[3], q = new float[4], target = new float[4];
                for (int k = 0; k < 3; k++) rest[k] = sk.bindGlobalPosition[3 * child + k] - sk.bindGlobalPosition[3 * bone + k];
                Q.normalize3(rest, 0);
                Q.cross3(rest, 0, diagonal, 0, axis, 0);
                Q.normalize3(axis, 0);
                Q.axisAngle(q, 0, axis[0], axis[1], axis[2], (float) Math.toRadians(test.degrees));
                Q.mul(q, 0, sk.bindGlobalRotation, 4 * bone, target, 0);
                Q.conjMul(sk.bindGlobalRotation, 4 * sk.parent[bone], target, 0, h.rotation, 4 * bone);
                float[] input = new float[3];
                Q.rotate(q, 0, rest, 0, input, 0);
                String what = String.format(Locale.ROOT, "%s %s driven %.0f deg toward %s/%s", model, test.bone, test.degrees, test.a, test.b);
                check(!anatomical(test.bone, input, rest, rig, side), what + ": the input itself must be impossible");
                h.enforce(DT, false, 0);
                float[] out = new float[3];
                for (int k = 0; k < 3; k++) out[k] = h.globalPosition[3 * child + k] - h.globalPosition[3 * bone + k];
                Q.normalize3(out, 0);
                check(anatomical(test.bone, out, rest, rig, side), what + " ends in an anatomically possible direction");
                float[] c = new float[3];
                rig.coordinates(bone, h.outRotation, 4 * bone, c, 0);
                check(rig.inside(bone, c[0], c[1], c[2]), what + " ends inside its limits");
            }
        }
    }

    /** Anatomical direction rules in the body frame, independent of the configured limits. */
    private static boolean anatomical(String bone, float[] d, float[] rest, HumanoidRig rig, int side) {
        float[] out = new float[3], down = {-rig.up[0], -rig.up[1], -rig.up[2]};
        rig.bodyDirection("out", side, out, 0);
        if (bone.startsWith("upperarm")) return Q.dot3(d, 0, out, 0) > -.2f; // never across the midline
        if (bone.startsWith("thigh")) {
            float back = -Q.dot3(d, 0, rig.forward, 0);
            // Behind the body the thigh rises at most 50 deg; across the midline at most 50 deg; forward it can flex high.
            return Q.dot3(d, 0, down, 0) > (back > 0 ? Math.cos(Math.toRadians(50)) : -.35f)
                && Q.dot3(d, 0, out, 0) > -Math.sin(Math.toRadians(50));
        }
        return Q.dot3(d, 0, rest, 0) > Math.cos(Math.toRadians(60));
    }

    /**
     * q and -q on alternate frames are the same pose: no caps fire and the output stays put and on one hemisphere.
     * A teleport between two poses is eased in at the speed cap and lands on the target.
     */
    public static void hemisphereAndTeleport() {
        for (String model : MODELS) {
            var rig = rig(model);
            var sk = rig.skeleton;
            int n = sk.size(), arm = sk.require("upperarm_l"), elbow = sk.require("lowerarm_l"), thigh = sk.require("thigh_r");
            float[] a = sk.bindRotation.clone(), b = sk.bindRotation.clone();
            rig.rotation(arm, (float) Math.toRadians(60), (float) Math.toRadians(-20), (float) Math.toRadians(20), a, 4 * arm);
            rig.rotation(arm, (float) Math.toRadians(-30), (float) Math.toRadians(-70), (float) Math.toRadians(-50), b, 4 * arm);
            rig.rotation(elbow, (float) Math.toRadians(110), 0, 0, b, 4 * elbow);
            rig.rotation(thigh, (float) Math.toRadians(80), (float) Math.toRadians(10), 0, b, 4 * thigh);
            var h = new PoseHarness(rig);
            float[] first = new float[4 * n], previous = new float[4 * n];
            for (int frame = 0; frame < 40; frame++) {
                System.arraycopy(a, 0, h.rotation, 0, a.length);
                if (frame % 2 == 1) for (int i = 0; i < n; i++) Q.negate(h.rotation, 4 * i);
                System.arraycopy(sk.bindTranslation, 0, h.translation, 0, h.translation.length);
                var report = h.enforce(DT, false, 0);
                check(report.count(Type.VELOCITY_CAP) == 0 && report.count(Type.ACCEL_CAP) == 0,
                    model + ": a hemisphere flip is not motion (frame " + frame + ")");
                if (frame == 0) System.arraycopy(h.outRotation, 0, first, 0, first.length);
                for (int i = 0; frame > 0 && i < n; i++) {
                    check(Q.angleBetween(h.outRotation, 4 * i, first, 4 * i) < 1e-3f, model + ": the flipped pose holds still at " + sk.names[i]);
                    check(Q.dot(h.outRotation, 4 * i, previous, 4 * i) > 0, model + ": the output stays on one hemisphere at " + sk.names[i]);
                }
                System.arraycopy(h.outRotation, 0, previous, 0, previous.length);
            }
            // The target pose on its own, for reference.
            var reference = new PoseHarness(rig);
            System.arraycopy(b, 0, reference.rotation, 0, b.length);
            System.arraycopy(sk.bindTranslation, 0, reference.translation, 0, reference.translation.length);
            reference.enforce(DT, false, 0);
            float start = Q.angleBetween(previous, 4 * arm, reference.outRotation, 4 * arm);
            boolean capped = false;
            for (int frame = 0; frame < 60; frame++) {
                System.arraycopy(b, 0, h.rotation, 0, b.length);
                var report = h.enforce(DT, false, 0);
                capped |= report.count(Type.VELOCITY_CAP) > 0;
                for (int i = 0; i < n; i++) {
                    if (rig.kind[i] == Kind.LOCKED || rig.kind[i] == Kind.HELPER) continue;
                    float step = Q.angleBetween(h.outRotation, 4 * i, previous, 4 * i);
                    check(step <= rig.maxSpeed[i] * DT * 1.001f + 1e-4f, model + ": the teleport is eased at " + sk.names[i]);
                }
                check(Q.angleBetween(h.outRotation, 4 * arm, reference.outRotation, 4 * arm) <= start + 1e-3f,
                    model + ": the eased arm never overshoots the target");
                System.arraycopy(h.outRotation, 0, previous, 0, previous.length);
            }
            check(capped, model + ": the teleport was reported");
            for (int i = 0; i < n; i++)
                check(Q.angleBetween(h.outRotation, 4 * i, reference.outRotation, 4 * i) < Math.toRadians(.5),
                    model + ": one second after the teleport " + sk.names[i] + " has landed");
        }
    }

    /**
     * A hand driven by IK into the chest and into the head is pushed back out of the body. Clearance is measured by
     * sampling the forearm and hand bones against the chest and head bones, not with the harness's capsule routine.
     */
    public static void selfCollision() {
        for (String model : MODELS) {
            var rig = rig(model);
            var sk = rig.skeleton;
            float unit = rig.torsoLength;
            int spine = sk.require("spine_03"), neck = sk.require("neck_01"), head = sk.require("head"), pelvis = sk.require("pelvis");
            for (String arm : new String[] {"l", "r"}) {
                for (String into : new String[] {"chest", "head"}) {
                    var h = new PoseHarness(rig);
                    float[] target = new float[3];
                    for (int k = 0; k < 3; k++) {
                        float p = into.equals("chest")
                            ? (sk.bindGlobalPosition[3 * spine + k] + sk.bindGlobalPosition[3 * neck + k]) / 2
                            : sk.bindGlobalPosition[3 * head + k] + rig.up[k] * .2f * unit + rig.forward[k] * .1f * unit; // the face
                        target[k] = p;
                    }
                    var report = (ViolationReport) null;
                    for (int frame = 0; frame < 90; frame++) {
                        h.clearControls();
                        System.arraycopy(sk.bindRotation, 0, h.rotation, 0, h.rotation.length);
                        System.arraycopy(sk.bindTranslation, 0, h.translation, 0, h.translation.length);
                        h.setEffector(h.ikChain("arm_" + arm), target[0], target[1], target[2]);
                        report = h.enforce(DT, false, 0);
                    }
                    String what = model + ": a " + (arm.equals("l") ? "left" : "right") + " hand driven into the " + into;
                    check(report.count(Type.SELF_COLLISION) > 0, what + " is reported");
                    float[] g = h.globalPosition;
                    int lower = sk.require("lowerarm_" + arm), hand = sk.require("hand_" + arm), finger = sk.require("middle_01_" + arm);
                    float clearance;
                    if (into.equals("chest")) {
                        // Chest capsule: from a quarter up spine_03→neck_01 to neck_01, radius 0.20 torso; limb radius 0.06.
                        float[] from = lerp(g, spine, neck, .25f), to = point(g, neck);
                        clearance = Math.min(sampled(point(g, lower), point(g, hand), from, to),
                            sampled(point(g, hand), point(g, finger), from, to)) - (.20f + .06f) * unit;
                        float[] torso0 = point(g, pelvis), torso1 = point(g, spine);
                        clearance = Math.min(clearance, Math.min(sampled(point(g, lower), point(g, hand), torso0, torso1),
                            sampled(point(g, hand), point(g, finger), torso0, torso1)) - (.22f + .06f) * unit);
                    } else {
                        float[] axis = new float[3];
                        Q.rotate(h.globalRotation, 4 * head, rig.axis, 3 * head, axis, 0);
                        float[] from = new float[3], to = new float[3];
                        for (int k = 0; k < 3; k++) { from[k] = g[3 * head + k] + axis[k] * .10f * unit; to[k] = g[3 * head + k] + axis[k] * .32f * unit; }
                        clearance = Math.min(sampled(point(g, lower), point(g, hand), from, to),
                            sampled(point(g, hand), point(g, finger), from, to)) - (.17f + .06f) * unit;
                    }
                    check(clearance > -.01f, String.format(Locale.ROOT, "%s ends outside it (clearance %.1f cm)", what, clearance * 100));
                }
            }
        }
    }

    private static float bendNormal(float[] g, int top, int mid, int end, float[] out) {
        float[] a = new float[3], b = new float[3];
        for (int k = 0; k < 3; k++) { a[k] = g[3 * mid + k] - g[3 * top + k]; b[k] = g[3 * end + k] - g[3 * mid + k]; }
        Q.normalize3(a, 0);
        Q.normalize3(b, 0);
        Q.cross3(a, 0, b, 0, out, 0);
        float sin = Q.length3(out, 0);
        Q.normalize3(out, 0);
        return (float) Math.atan2(sin, Q.dot3(a, 0, b, 0));
    }

    /** Closest distance between two segments by dense sampling: slow, simple and independent of the harness. */
    private static float sampled(float[] p0, float[] p1, float[] q0, float[] q1) {
        float best = Float.MAX_VALUE;
        for (int i = 0; i <= 60; i++) {
            float s = i / 60f;
            for (int j = 0; j <= 60; j++) {
                float t = j / 60f, d = 0;
                for (int k = 0; k < 3; k++) {
                    float e = p0[k] + (p1[k] - p0[k]) * s - q0[k] - (q1[k] - q0[k]) * t;
                    d += e * e;
                }
                best = Math.min(best, d);
            }
        }
        return (float) Math.sqrt(best);
    }

    private static float[] point(float[] g, int bone) { return new float[] {g[3 * bone], g[3 * bone + 1], g[3 * bone + 2]}; }

    private static float[] lerp(float[] g, int a, int b, float t) {
        return new float[] {g[3 * a] + (g[3 * b] - g[3 * a]) * t, g[3 * a + 1] + (g[3 * b + 1] - g[3 * a + 1]) * t,
            g[3 * a + 2] + (g[3 * b + 2] - g[3 * a + 2]) * t};
    }

    private static float distance(float[] a, int i, float[] b, int j) {
        float dx = a[3 * i] - b[3 * j], dy = a[3 * i + 1] - b[3 * j + 1], dz = a[3 * i + 2] - b[3 * j + 2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
