package com.mariana.model.pose;

import com.mariana.model.pose.HumanoidRig.Kind;
import com.mariana.model.pose.ViolationReport.Severity;
import com.mariana.model.pose.ViolationReport.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * The one gate every humanoid pose passes before it reaches a skeleton, the renderer or an exported clip. Whatever the
 * input (clip samples, procedural acting, muscle values or IK targets), {@link #enforce} returns a pose that is finite,
 * unit-length, unstretched and inside every joint limit, plus a {@link ViolationReport} of what it had to change.
 *
 * <p>Stages run in a fixed order:
 * <ol>
 * <li>Input sanitization and the bounded muscle space.</li>
 * <li>Temporal continuity: hemisphere unrolling, offset-decay inertialization of target jumps, and angular speed and
 * acceleration caps.</li>
 * <li>Two-bone IK with bind bone lengths, soft reach, pole vectors and a stiff, weighted spine assist.</li>
 * <li>Swing-twist joint limits on elliptical cones and hinge intervals, with hinge off-axis rotation moved into the
 * parent's twist and spine/neck overflow shared along the chain. The result is then held to the Stage 2 speed caps by
 * interpolating in joint coordinates, which stay inside the limits.</li>
 * <li>Self-collision push-out between body capsules (re-clamped to the limits), plus ground and balance checks.</li>
 * <li>Twist helper bones computed from their drivers.</li>
 * </ol>
 * One harness belongs to one character instance: it remembers the last pose for the temporal stage. It is deterministic
 * and allocates nothing per call.
 */
public final class PoseHarness {
    public final HumanoidRig rig;
    public final MuscleSpace muscles;
    public final ViolationReport report = new ViolationReport();

    /** Input local rotations (4 per bone) and translations (3 per bone). Callers write these before {@link #enforce}. */
    public final float[] rotation, translation;
    /** Enforced local rotations and translations, and their model-space results. */
    public final float[] outRotation, outTranslation, globalRotation, globalPosition;

    private final int n;
    private final float[] muscleValue;
    private final boolean[] muscleSet, boneHasMuscle;
    private final int[][] ikBones;
    private final float[][] ikPole;
    private final int[] ikPoleFrame;
    private final String[] ikNames;
    private final float[] effector, effectorSmoothed;
    private final boolean[] effectorSet, effectorHistory;
    private final float softReachStart, maxReach, targetBox;
    private final int[] assistBones;
    private final float[] assistWeight;
    private final float assistMax;
    private final BodyCapsules capsules;
    private final int[] soleBones;
    private final float[] soleHeight;
    private final float sinkTolerance, floatTolerance, supportMargin;
    private final int[] massBones;
    private final float[] massWeight;
    private final int pelvis;
    private final float pelvisMaxOffset, pelvisMaxSpeed, effectorMaxSpeed;
    private final float halfLife;
    final float maxDt, nominalDt;

    // Temporal state.
    private boolean history;
    private final float[] prevOut, prevTarget, offset, offsetVel;
    /**
     * The temporal stage's own previous result and velocity. Its caps run on the incoming stream before the limits,
     * so they are judged against this, not against the corrected output: a steady correction (a forearm roll moved
     * into the upper arm) is not a jump. The governor caps the corrected output's speed against {@code prevOut}.
     */
    private final float[] u3 = new float[3], f3 = new float[3], d3 = new float[3];
    private final float[] prevPre, prevPreVel;
    private final float[] prevPelvis = new float[3];

    // Scratch.
    private final float[] q = new float[4], r = new float[4], s = new float[4], v = new float[3], w = new float[3];
    private final float[] c = new float[3], c0 = new float[3], c1 = new float[3];
    private final float[] seg1 = new float[6], seg2 = new float[6], hit = new float[6], ik = new float[6];
    private final float[] p3 = new float[3], t3 = new float[3], pole3 = new float[3];
    private final float[] chainCoord;
    private final boolean[] saturated;
    private final float[] hull = new float[8], ordered = new float[20];
    private final float[] com = new float[3];

    public PoseHarness(HumanoidRig rig) {
        this.rig = rig;
        n = rig.size();
        muscles = new MuscleSpace(rig);
        report.bind(rig.skeleton.names);
        rotation = new float[4 * n]; translation = new float[3 * n];
        outRotation = new float[4 * n]; outTranslation = new float[3 * n];
        globalRotation = new float[4 * n]; globalPosition = new float[3 * n];
        prevOut = new float[4 * n]; prevTarget = new float[4 * n];
        offset = new float[3 * n]; offsetVel = new float[3 * n];
        prevPre = new float[4 * n]; prevPreVel = new float[3 * n];
        muscleValue = new float[muscles.size()];
        muscleSet = new boolean[muscles.size()];
        boneHasMuscle = new boolean[n];
        pelvis = rig.skeleton.require("pelvis");
        var root = rig.limits.root;

        var temporal = HumanoidLimits.object(root, "temporal");
        halfLife = HumanoidLimits.number(temporal, "inertializationHalfLife");
        maxDt = HumanoidLimits.number(temporal, "maxDt");
        nominalDt = HumanoidLimits.number(temporal, "nominalDt");
        pelvisMaxSpeed = HumanoidLimits.number(temporal, "pelvisMaxSpeed");
        effectorMaxSpeed = HumanoidLimits.number(temporal, "effectorMaxSpeed");
        pelvisMaxOffset = HumanoidLimits.number(HumanoidLimits.object(root, "root"), "maxOffsetTorsos") * rig.torsoLength;

        var ikConfig = HumanoidLimits.object(root, "ik");
        softReachStart = HumanoidLimits.number(ikConfig, "softReachStart");
        maxReach = HumanoidLimits.number(ikConfig, "maxReach");
        targetBox = HumanoidLimits.number(ikConfig, "targetBoxHalfHeights") * rig.torsoLength * 2;
        var chainBones = new ArrayList<int[]>();
        var chainPoles = new ArrayList<float[]>();
        var chainNames = new ArrayList<String>();
        var chainFrames = new ArrayList<Integer>();
        for (var entry : HumanoidLimits.object(ikConfig, "chains").entrySet()) {
            @SuppressWarnings("unchecked") var chain = (Map<String, Object>) entry.getValue();
            for (String side : entry.getKey().contains("*") ? List.of("l", "r") : List.of("")) {
                var names = HumanoidLimits.strings(chain, "bones");
                if (names.size() != 3) throw new IllegalArgumentException("humanoid limits: IK chains need three bones");
                int[] bones = new int[3];
                for (int k = 0; k < 3; k++) bones[k] = rig.skeleton.require(side.isEmpty() ? names.get(k) : names.get(k).replace("*", side));
                if (rig.skeleton.parent[bones[1]] != bones[0] || rig.skeleton.parent[bones[2]] != bones[1])
                    throw new IllegalArgumentException("humanoid limits: IK chain " + entry.getKey() + " is not a parent-child run");
                float[] pole = new float[3], d = new float[3];
                var weights = HumanoidLimits.object(chain, "pole");
                int boneSide = side.equals("l") ? 1 : side.equals("r") ? -1 : 0;
                for (var key : weights.keySet()) {
                    rig.bodyDirection(key, boneSide, d, 0);
                    float weight = HumanoidLimits.number(weights, key);
                    for (int k = 0; k < 3; k++) pole[k] += d[k] * weight;
                }
                if (!Q.normalize3(pole, 0)) throw new IllegalArgumentException("humanoid limits: IK pole has no direction");
                chainBones.add(bones);
                chainPoles.add(pole);
                chainNames.add(side.isEmpty() ? entry.getKey() : entry.getKey().replace("*", side));
                chainFrames.add(rig.skeleton.parent[bones[0]]);
            }
        }
        ikBones = chainBones.toArray(new int[0][]);
        ikPole = chainPoles.toArray(new float[0][]);
        ikNames = chainNames.toArray(new String[0]);
        ikPoleFrame = chainFrames.stream().mapToInt(Integer::intValue).toArray();
        effector = new float[3 * ikBones.length];
        effectorSmoothed = new float[3 * ikBones.length];
        effectorSet = new boolean[ikBones.length];
        effectorHistory = new boolean[ikBones.length];
        var assist = HumanoidLimits.object(ikConfig, "spineAssist");
        var assistNames = HumanoidLimits.strings(assist, "bones");
        float[] stiffness = HumanoidLimits.numbers(assist, "stiffness", assistNames.size());
        assistBones = new int[assistNames.size()];
        assistWeight = new float[assistNames.size()];
        float total = 0;
        for (int k = 0; k < assistBones.length; k++) {
            assistBones[k] = rig.skeleton.require(assistNames.get(k));
            if (!(stiffness[k] > 0)) throw new IllegalArgumentException("humanoid limits: spine stiffness must be positive");
            assistWeight[k] = 1 / stiffness[k];
            total += assistWeight[k];
        }
        for (int k = 0; k < assistWeight.length; k++) assistWeight[k] /= total;
        assistMax = HumanoidRig.rad(HumanoidLimits.number(assist, "maxDegrees"));

        capsules = new BodyCapsules(rig, HumanoidLimits.object(root, "capsules"));

        var ground = HumanoidLimits.object(root, "ground");
        var soles = new ArrayList<Integer>();
        for (String pattern : HumanoidLimits.strings(ground, "soleBones"))
            for (String side : List.of("l", "r")) soles.add(rig.skeleton.require(pattern.replace("*", side)));
        soleBones = soles.stream().mapToInt(Integer::intValue).toArray();
        soleHeight = new float[soleBones.length];
        // On the bind pose the soles rest on the ground plane, so each sole bone's bind height is its sole thickness.
        float groundY = Float.POSITIVE_INFINITY;
        for (int b : soleBones) groundY = Math.min(groundY, Q.dot3(rig.skeleton.bindGlobalPosition, 3 * b, rig.up, 0));
        for (int k = 0; k < soleBones.length; k++)
            soleHeight[k] = Q.dot3(rig.skeleton.bindGlobalPosition, 3 * soleBones[k], rig.up, 0) - groundY;
        sinkTolerance = HumanoidLimits.number(ground, "sinkTolerance");
        floatTolerance = HumanoidLimits.number(ground, "floatTolerance");
        supportMargin = HumanoidLimits.number(ground, "supportMargin");
        var mass = HumanoidLimits.object(root, "mass");
        var massList = new ArrayList<int[]>();
        var weightList = new ArrayList<Float>();
        for (var key : mass.keySet()) {
            for (String side : key.contains("*") ? List.of("l", "r") : List.of("")) {
                massList.add(new int[] {rig.skeleton.require(side.isEmpty() ? key : key.replace("*", side))});
                weightList.add(HumanoidLimits.number(mass, key));
            }
        }
        massBones = massList.stream().mapToInt(a -> a[0]).toArray();
        massWeight = new float[weightList.size()];
        for (int k = 0; k < massWeight.length; k++) massWeight[k] = weightList.get(k);

        int longest = 0;
        for (int[] chain : rig.chains) longest = Math.max(longest, chain.length);
        chainCoord = new float[3 * Math.max(1, longest)];
        saturated = new boolean[Math.max(1, longest)];
        System.arraycopy(rig.skeleton.bindRotation, 0, rotation, 0, 4 * n);
        System.arraycopy(rig.skeleton.bindTranslation, 0, translation, 0, 3 * n);
        reset();
    }

    /** Forgets the previous pose: the next {@link #enforce} snaps instead of easing. For spawns and scene cuts only. */
    public void reset() {
        history = false;
        Arrays.fill(effectorHistory, false);
    }

    /** Clears muscle values and IK targets so the next pose comes from {@link #rotation} alone. */
    public void clearControls() {
        Arrays.fill(muscleSet, false);
        Arrays.fill(effectorSet, false);
    }

    /** Sets one bounded degree of freedom. Values outside [-1, 1] are clamped and reported; non-finite ones are ignored. */
    public void setMuscle(int dof, float value) {
        muscleValue[dof] = value;
        muscleSet[dof] = true;
    }

    public int ikChain(String name) {
        for (int k = 0; k < ikNames.length; k++) if (ikNames[k].equals(name)) return k;
        return -1;
    }

    /** Sets a model-space target for an IK chain's end (hand or ankle). */
    public void setEffector(int chain, float x, float y, float z) {
        effector[3 * chain] = x; effector[3 * chain + 1] = y; effector[3 * chain + 2] = z;
        effectorSet[chain] = true;
    }

    /**
     * Enforces the current inputs. {@code grounded} says the pose should stand on {@code floorY} (model space), which
     * turns on the ground and balance checks.
     */
    public ViolationReport enforce(float dt, boolean grounded, float floorY) {
        report.clear();
        if (!(dt > 0) || !Float.isFinite(dt)) dt = nominalDt;
        dt = Math.min(dt, maxDt);
        sanitize();
        temporal(dt);
        rig.skeleton.globals(outRotation, outTranslation, globalRotation, globalPosition);
        inverseKinematics();
        limits();
        govern(dt);
        rig.skeleton.globals(outRotation, outTranslation, globalRotation, globalPosition);
        collide();
        helpers();
        rig.skeleton.globals(outRotation, outTranslation, globalRotation, globalPosition);
        if (grounded) ground(floorY);
        remember();
        return report;
    }

    // ---- Stage 1: sanitization and muscle space ----

    private void sanitize() {
        var bind = rig.skeleton.bindRotation;
        var bindT = rig.skeleton.bindTranslation;
        Arrays.fill(boneHasMuscle, false);
        for (int k = 0; k < muscleSet.length; k++) if (muscleSet[k]) boneHasMuscle[muscles.bone(k)] = true;
        for (int i = 0; i < n; i++) {
            int o = 4 * i;
            Q.copy(rotation, o, outRotation, o);
            if (!Q.normalize(outRotation, o)) {
                report.add(i, Type.NON_FINITE, 0, Severity.ERROR);
                Q.copy(history ? prevOut : rig.zero, o, outRotation, o);
            }
            Kind kind = rig.kind[i];
            if (kind == Kind.LOCKED) {
                float off = Q.angleBetween(outRotation, o, bind, o);
                if (off > rig.angleTolerance) report.angle(i, Type.LOCKED_AXIS, deg(off));
                Q.copy(bind, o, outRotation, o);
            }
            if ((kind == Kind.BALL || kind == Kind.HINGE) && boneHasMuscle[i]) fromMuscles(i);
            // Translation: only the pelvis moves; every other bone keeps its bind length and offset.
            int t = 3 * i;
            if (i == pelvis) {
                if (!Q.finite3(translation, t)) {
                    report.add(i, Type.NON_FINITE, 0, Severity.ERROR);
                    System.arraycopy(history ? prevPelvis : bindT, history ? 0 : t, outTranslation, t, 3);
                } else {
                    System.arraycopy(translation, t, outTranslation, t, 3);
                }
                float dx = outTranslation[t] - bindT[t], dy = outTranslation[t + 1] - bindT[t + 1], dz = outTranslation[t + 2] - bindT[t + 2];
                float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (d > pelvisMaxOffset) {
                    float k = pelvisMaxOffset / d;
                    outTranslation[t] = bindT[t] + dx * k; outTranslation[t + 1] = bindT[t + 1] + dy * k; outTranslation[t + 2] = bindT[t + 2] + dz * k;
                    report.distance(i, Type.INPUT_RANGE, d - pelvisMaxOffset);
                }
            } else {
                float dx = translation[t] - bindT[t], dy = translation[t + 1] - bindT[t + 1], dz = translation[t + 2] - bindT[t + 2];
                float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (!Float.isFinite(d)) report.add(i, Type.NON_FINITE, 0, Severity.ERROR);
                else if (d > rig.stretchReport) report.distance(i, Type.STRETCH, d);
                System.arraycopy(bindT, t, outTranslation, t, 3);
            }
        }
        for (int k = 0; k < effectorSet.length; k++) {
            if (!effectorSet[k]) continue;
            int e = 3 * k;
            if (!Q.finite3(effector, e)) {
                report.add(ikBones[k][2], Type.NON_FINITE, 0, Severity.ERROR);
                effectorSet[k] = false;
                continue;
            }
            // Targets live in a box around the bind pelvis, so no agent can ask for a limb a kilometre away.
            for (int a = 0; a < 3; a++) {
                float centre = rig.skeleton.bindGlobalPosition[3 * pelvis + a];
                float clamped = Math.max(centre - targetBox, Math.min(centre + targetBox, effector[e + a]));
                if (clamped != effector[e + a]) {
                    report.distance(ikBones[k][2], Type.INPUT_RANGE, Math.abs(clamped - effector[e + a]));
                    effector[e + a] = clamped;
                }
            }
        }
    }

    private void fromMuscles(int bone) {
        int o = 4 * bone;
        rig.coordinates(bone, outRotation, o, c, 0);
        rig.project(bone, c, 0);
        float m1 = Float.NaN, m2 = Float.NaN;
        for (int k = 0; k < muscleSet.length; k++) {
            if (!muscleSet[k] || muscles.bone(k) != bone) continue;
            float m = muscleValue[k];
            if (!Float.isFinite(m)) { report.add(bone, Type.NON_FINITE, 0, Severity.ERROR); continue; }
            if (m < -1 || m > 1) { report.add(bone, Type.INPUT_RANGE, Math.abs(m) - 1, Severity.WARNING); m = Math.max(-1, Math.min(1, m)); }
            switch (muscles.axis(k)) {
                case SWING1 -> m1 = m;
                case SWING2 -> m2 = m;
                case TWIST -> c[2] = HumanoidRig.fromMuscle(m, rig.twistMin[bone], rig.twistMax[bone]);
            }
        }
        if (Float.isNaN(m1)) m1 = HumanoidRig.toMuscle(c[0], rig.min1[bone], rig.max1[bone]);
        if (rig.kind[bone] == Kind.BALL) {
            if (Float.isNaN(m2)) m2 = HumanoidRig.toMuscle(c[1], rig.min2[bone], rig.max2[bone]);
            // A ball joint's two swings are a point in the unit disc: the corners map onto the ellipse, not past it.
            float length = (float) Math.sqrt(m1 * m1 + m2 * m2);
            if (length > 1) { m1 /= length; m2 /= length; }
            c[1] = HumanoidRig.fromMuscle(m2, rig.min2[bone], rig.max2[bone]);
        } else {
            c[1] = 0;
        }
        c[0] = HumanoidRig.fromMuscle(m1, rig.min1[bone], rig.max1[bone]);
        rig.rotation(bone, c[0], c[1], c[2], outRotation, o);
    }

    // ---- Stage 2: temporal continuity ----

    private void temporal(float dt) {
        float omega = (float) (Math.log(2) * 2 / halfLife);
        float decay = (float) Math.exp(-omega * dt);
        for (int i = 0; i < n; i++) {
            Kind kind = rig.kind[i];
            if (kind == Kind.LOCKED || kind == Kind.HELPER) continue;
            int o = 4 * i, a = 3 * i;
            if (!history) {
                Q.copy(outRotation, o, prevTarget, o);
                Q.copy(outRotation, o, prevPre, o);
                Arrays.fill(offset, a, a + 3, 0);
                Arrays.fill(offsetVel, a, a + 3, 0);
                Arrays.fill(prevPreVel, a, a + 3, 0);
                continue;
            }
            // Hemisphere unrolling: q and -q are the same rotation; keep the one on the short path from last frame.
            Q.alignHemisphere(outRotation, o, prevTarget, o);
            Q.mulConj(outRotation, o, prevTarget, o, q, 0);
            Q.log(q, 0, v, 0);
            float targetSpeed = Q.length3(v, 0) / dt;
            if (targetSpeed > rig.maxSpeed[i]) {
                // A cut or teleport: absorb the jump into an offset that decays, carrying the current velocity.
                report.angle(i, Type.VELOCITY_CAP, deg(targetSpeed));
                Q.mulConj(prevPre, o, outRotation, o, q, 0);
                Q.log(q, 0, offset, a);
                System.arraycopy(prevPreVel, a, offsetVel, a, 3);
            }
            // Critically damped decay of the offset (exact solution of x'' = -w^2 x - 2w x').
            for (int k = 0; k < 3; k++) {
                float x0 = offset[a + k], v0 = offsetVel[a + k], j = v0 + omega * x0;
                offset[a + k] = (x0 + j * dt) * decay;
                offsetVel[a + k] = (v0 - omega * j * dt) * decay;
            }
            Q.copy(outRotation, o, prevTarget, o);
            Q.exp(offset, a, q, 0);
            Q.mul(q, 0, outRotation, o, outRotation, o);
            capVelocity(i, dt);
            Q.alignHemisphere(outRotation, o, prevPre, o);
            Q.mulConj(outRotation, o, prevPre, o, q, 0);
            Q.log(q, 0, v, 0);
            for (int k = 0; k < 3; k++) prevPreVel[a + k] = v[k] / dt;
            Q.copy(outRotation, o, prevPre, o);
        }
        if (history) {
            int t = 3 * pelvis;
            float dx = outTranslation[t] - prevPelvis[0], dy = outTranslation[t + 1] - prevPelvis[1], dz = outTranslation[t + 2] - prevPelvis[2];
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz), cap = pelvisMaxSpeed * dt;
            if (d > cap) {
                report.distance(pelvis, Type.VELOCITY_CAP, d / dt);
                float k = cap / d;
                outTranslation[t] = prevPelvis[0] + dx * k; outTranslation[t + 1] = prevPelvis[1] + dy * k; outTranslation[t + 2] = prevPelvis[2] + dz * k;
            }
        }
        for (int k = 0; k < effectorSet.length; k++) {
            if (!effectorSet[k]) { effectorHistory[k] = false; continue; }
            int e = 3 * k;
            if (!effectorHistory[k] || !history) {
                System.arraycopy(effector, e, effectorSmoothed, e, 3);
                effectorHistory[k] = true;
                continue;
            }
            float dx = effector[e] - effectorSmoothed[e], dy = effector[e + 1] - effectorSmoothed[e + 1], dz = effector[e + 2] - effectorSmoothed[e + 2];
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz), cap = effectorMaxSpeed * dt;
            float k2 = d > cap ? cap / d : 1;
            if (d > cap) report.distance(ikBones[k][2], Type.VELOCITY_CAP, d / dt);
            effectorSmoothed[e] += dx * k2; effectorSmoothed[e + 1] += dy * k2; effectorSmoothed[e + 2] += dz * k2;
        }
    }

    /** Holds bone i's change from the temporal stage's previous result to the speed and acceleration caps. */
    private void capVelocity(int i, float dt) {
        int o = 4 * i, a = 3 * i;
        Q.alignHemisphere(outRotation, o, prevPre, o);
        Q.mulConj(outRotation, o, prevPre, o, q, 0);
        Q.log(q, 0, v, 0);
        for (int k = 0; k < 3; k++) v[k] /= dt;
        boolean capped = false;
        // Clips are keyed at 30 fps, so acceleration is judged over at least one nominal frame.
        float accelWindow = Math.max(dt, nominalDt);
        for (int k = 0; k < 3; k++) w[k] = v[k] - prevPreVel[a + k];
        float dv = Q.length3(w, 0), dvMax = rig.maxAccel[i] * accelWindow;
        if (dv > dvMax) {
            report.angle(i, Type.ACCEL_CAP, deg(dv / accelWindow));
            for (int k = 0; k < 3; k++) v[k] = prevPreVel[a + k] + w[k] * dvMax / dv;
            capped = true;
        }
        float speed = Q.length3(v, 0);
        if (speed > rig.maxSpeed[i]) {
            report.angle(i, Type.VELOCITY_CAP, deg(speed));
            for (int k = 0; k < 3; k++) v[k] *= rig.maxSpeed[i] / speed;
            capped = true;
        }
        if (!capped) return;
        Q.exp(v[0] * dt, v[1] * dt, v[2] * dt, q, 0);
        Q.mul(q, 0, prevPre, o, outRotation, o);
        Q.normalize(outRotation, o);
        // Keep the offset honest so it decays from where the bone really is.
        Q.mulConj(outRotation, o, prevTarget, o, q, 0);
        Q.log(q, 0, offset, a);
    }

    // ---- Stage 3: IK ----

    private void inverseKinematics() {
        boolean any = false;
        for (boolean set : effectorSet) any |= set;
        if (!any) return;
        for (int k = 0; k < ikBones.length; k++) {
            if (!effectorSet[k]) continue;
            int[] bones = ikBones[k];
            System.arraycopy(effectorSmoothed, 3 * k, t3, 0, 3);
            float upper = Q.length3(rig.skeleton.bindTranslation, 3 * bones[1]);
            float lower = Q.length3(rig.skeleton.bindTranslation, 3 * bones[2]);
            System.arraycopy(globalPosition, 3 * bones[0], p3, 0, 3);
            float distance = dist(p3, t3);
            if (distance > maxReach * (upper + lower) && isArm(bones[0])) {
                assistSpine(t3, distance - maxReach * (upper + lower));
                rig.skeleton.globals(outRotation, outTranslation, globalRotation, globalPosition);
                System.arraycopy(globalPosition, 3 * bones[0], p3, 0, 3);
                distance = dist(p3, t3);
            }
            // The pole follows the body: the pelvis for legs, the clavicle for arms.
            int frame = ikPoleFrame[k];
            Q.mulConj(globalRotation, 4 * frame, rig.skeleton.bindGlobalRotation, 4 * frame, q, 0);
            Q.rotate(q, 0, ikPole[k], 0, pole3, 0);
            float reach = TwoBoneIk.solve(p3, t3, pole3, upper, lower, softReachStart, maxReach, ik);
            if (distance - reach > 1e-3f) report.distance(bones[2], Type.REACH_CLAMP, distance - reach);
            aim(bones[0], bones[1], ik, 0);
            rig.skeleton.globals(outRotation, outTranslation, globalRotation, globalPosition);
            if (rig.kind[bones[1]] == Kind.HINGE) {
                rollToHinge(bones[0], bones[1], ik, 3);
                rig.skeleton.globals(outRotation, outTranslation, globalRotation, globalPosition);
            }
            aim(bones[1], bones[2], ik, 3);
            rig.skeleton.globals(outRotation, outTranslation, globalRotation, globalPosition);
        }
    }

    private boolean isArm(int bone) { return rig.name(bone).startsWith("upperarm"); }

    /** Turns bone so its child lands on the point at {@code ik[at..at+2]}, by the minimal arc. */
    private void aim(int bone, int child, float[] point, int at) {
        for (int k = 0; k < 3; k++) {
            v[k] = globalPosition[3 * child + k] - globalPosition[3 * bone + k];
            w[k] = point[at + k] - globalPosition[3 * bone + k];
        }
        if (!Q.normalize3(v, 0) || !Q.normalize3(w, 0)) return;
        Q.fromTo(v, 0, w, 0, q, 0);
        Q.mul(q, 0, globalRotation, 4 * bone, r, 0);
        setGlobal(bone, r);
    }

    /**
     * Rolls bone {@code top} about its own long axis so its hinge child's flexing direction faces the point at
     * {@code ik[at..]}: the minimal-arc aim leaves the roll arbitrary, and a hinge facing away could only reach the
     * point by bending backward.
     */
    private void rollToHinge(int top, int hinge, float[] point, int at) {
        Q.rotate(globalRotation, 4 * top, rig.axis, 3 * top, u3, 0);
        Q.mul(globalRotation, 4 * top, rig.zero, 4 * hinge, q, 0);
        Q.rotate(q, 0, rig.e1, 3 * hinge, f3, 0);
        for (int k = 0; k < 3; k++) d3[k] = point[at + k] - globalPosition[3 * hinge + k];
        float fu = Q.dot3(f3, 0, u3, 0), du = Q.dot3(d3, 0, u3, 0);
        for (int k = 0; k < 3; k++) { f3[k] -= u3[k] * fu; d3[k] -= u3[k] * du; }
        if (!Q.normalize3(f3, 0) || !Q.normalize3(d3, 0)) return;
        Q.cross3(f3, 0, d3, 0, v, 0);
        float angle = (float) Math.atan2(Q.dot3(v, 0, u3, 0), Q.dot3(f3, 0, d3, 0));
        Q.axisAngle(q, 0, u3[0], u3[1], u3[2], angle);
        Q.mul(q, 0, globalRotation, 4 * top, r, 0);
        setGlobal(top, r);
    }

    /** Writes a bone's local rotation from a desired model-space rotation. */
    private void setGlobal(int bone, float[] global) {
        int p = rig.skeleton.parent[bone];
        if (p < 0) Q.copy(global, 0, outRotation, 4 * bone);
        else Q.conjMul(globalRotation, 4 * p, global, 0, outRotation, 4 * bone);
        Q.normalize(outRotation, 4 * bone);
    }

    /** Leans the spine toward an out-of-reach arm target. The pelvis never moves; upper segments move most. */
    private void assistSpine(float[] target, float shortfall) {
        int top = assistBones[assistBones.length - 1];
        for (int k = 0; k < 3; k++) {
            v[k] = globalPosition[3 * top + k] - globalPosition[3 * assistBones[0] + k];
            w[k] = target[k] - globalPosition[3 * assistBones[0] + k];
        }
        float lever = Q.length3(v, 0);
        if (!Q.normalize3(v, 0) || !Q.normalize3(w, 0) || lever < 1e-4f) return;
        Q.cross3(v, 0, w, 0, c, 0);
        if (!Q.normalize3(c, 0)) return;
        float angle = Math.min(assistMax, (float) Math.atan2(shortfall, lever));
        for (int k = 0; k < assistBones.length; k++) {
            int bone = assistBones[k];
            Q.axisAngle(q, 0, c[0], c[1], c[2], angle * assistWeight[k]);
            Q.mul(q, 0, globalRotation, 4 * bone, r, 0);
            setGlobal(bone, r);
            rig.skeleton.globals(outRotation, outTranslation, globalRotation, globalPosition);
        }
    }

    // ---- Stage 4: joint limits ----

    private void limits() {
        for (int ch = 0; ch < rig.chains.length; ch++) chain(ch);
        for (int i = 0; i < n; i++) {
            Kind kind = rig.kind[i];
            if (kind != Kind.BALL && kind != Kind.HINGE) continue;
            if (rig.chainOf[i] >= 0) continue;
            limit(i);
        }
    }

    private void limit(int i) {
        int o = 4 * i;
        rig.coordinates(i, outRotation, o, c, 0);
        boolean moved = rig.offAxisToParent[i] && reattribute(i);
        moved |= rig.twistToChild[i] >= 0 && passTwist(i);
        float x = c[0], y = c[1], t = c[2];
        boolean projected = rig.project(i, c, 0);
        if (projected) {
            if (rig.kind[i] == Kind.HINGE && Math.abs(y) > rig.angleTolerance) report.angle(i, Type.LOCKED_AXIS, deg(Math.abs(y)));
            float swing = rig.kind[i] == Kind.HINGE ? Math.abs(c[0] - x) : (float) Math.hypot(c[0] - x, c[1] - y);
            if (swing > rig.angleTolerance) report.angle(i, Type.SWING_LIMIT, deg(swing));
            if (Math.abs(c[2] - t) > rig.angleTolerance) report.angle(i, Type.TWIST_LIMIT, deg(Math.abs(c[2] - t)));
        }
        if (projected || moved) rig.rotation(i, c[0], c[1], c[2], outRotation, o);
    }

    /**
     * A hinge cannot swing sideways, but a sideways bend at the elbow or knee is the same limb direction as a twist of
     * the upper arm or thigh plus a clean bend. Moves that much into the parent's twist (inside its limits), so the
     * limb keeps pointing where the input pointed it. Works on {@link #c}; returns true when it changed anything.
     */
    private boolean reattribute(int i) {
        float x = c[0], y = c[1], radius = (float) Math.hypot(x, y);
        float lo = HumanoidRig.rad(3), hi = HumanoidRig.rad(10);
        if (radius <= lo || Math.abs(y) <= rig.angleTolerance) return false;
        float weight = radius >= hi ? 1 : smooth((radius - lo) / (hi - lo));
        // The turn that brings the bend into the hinge's flexing direction. Its only discontinuity is a bend straight
        // against the hinge (a reversed knee or elbow), where the transfer fades to nothing (full up to 120 deg of
        // turn, none from 160 deg) so the parent never flips; that bend is clamped by the hinge limit instead.
        float flex = rig.max1[i] >= -rig.min1[i] ? 1 : -1;
        float phi = (float) Math.atan2(flex * y, flex * x);
        weight *= smooth(Math.max(0, Math.min(1, (HumanoidRig.rad(160) - Math.abs(phi)) / HumanoidRig.rad(40))));
        if (weight <= 0) return false;
        phi *= weight;
        int p = rig.skeleton.parent[i];
        rig.coordinates(p, outRotation, 4 * p, c0, 0);
        float twist = Math.max(rig.twistMin[p], Math.min(rig.twistMax[p], c0[2] + phi));
        phi = twist - c0[2];
        if (Math.abs(phi) <= 1e-6f) return false;
        rig.rotation(p, c0[0], c0[1], twist, outRotation, 4 * p);
        // The child turns back by the same amount about its own axis, so its world pose is unchanged.
        float cos = (float) Math.cos(-phi), sin = (float) Math.sin(-phi);
        c[0] = x * cos - y * sin;
        c[1] = x * sin + y * cos;
        c[2] -= phi;
        report.add(i, Type.HINGE_REATTRIBUTED, deg(Math.abs(phi)), Severity.INFO);
        return true;
    }

    /**
     * Twist past this bone's range is moved into its child about the shared long axis (a forearm's excess roll into
     * the wrist), so the child keeps its world pose and only the impossible roll of this bone goes away.
     */
    private boolean passTwist(int i) {
        float clamped = Math.max(rig.twistMin[i], Math.min(rig.twistMax[i], c[2]));
        float excess = c[2] - clamped;
        if (Math.abs(excess) <= rig.angleTolerance) return false;
        c[2] = clamped;
        int child = rig.twistToChild[i], a = 3 * i;
        Q.axisAngle(q, 0, rig.axis[a], rig.axis[a + 1], rig.axis[a + 2], excess);
        Q.mul(q, 0, outRotation, 4 * child, outRotation, 4 * child);
        Q.normalize(outRotation, 4 * child);
        report.add(i, Type.TWIST_REATTRIBUTED, deg(Math.abs(excess)), Severity.INFO);
        return true;
    }

    private static float smooth(float t) { return t * t * (3 - 2 * t); }

    /** Projects a spine or neck chain, sharing each segment's overflow with the segments that have room. */
    private void chain(int ch) {
        int[] bones = rig.chains[ch];
        float[] weights = rig.chainWeights[ch];
        int m = bones.length;
        for (int k = 0; k < m; k++) rig.coordinates(bones[k], outRotation, 4 * bones[k], chainCoord, 3 * k);
        boolean any = false;
        for (int pass = 0; pass < 3; pass++) {
            float ex = 0, ey = 0, et = 0, room = 0;
            for (int k = 0; k < m; k++) {
                int b = 3 * k;
                c[0] = chainCoord[b]; c[1] = chainCoord[b + 1]; c[2] = chainCoord[b + 2];
                saturated[k] = rig.project(bones[k], c, 0);
                if (saturated[k]) {
                    ex += chainCoord[b] - c[0]; ey += chainCoord[b + 1] - c[1]; et += chainCoord[b + 2] - c[2];
                    chainCoord[b] = c[0]; chainCoord[b + 1] = c[1]; chainCoord[b + 2] = c[2];
                    any = true;
                } else {
                    room += weights[k];
                }
            }
            float overflow = (float) Math.sqrt(ex * ex + ey * ey + et * et);
            if (overflow <= 1e-6f) break;
            if (room <= 0 || pass == 2) {
                // No segment has room left: the overflow is cut at the stops.
                report.angle(bones[m - 1], Type.SWING_LIMIT, deg(overflow));
                break;
            }
            report.add(bones[m - 1], Type.CHAIN_REDISTRIBUTED, deg(overflow), Severity.INFO);
            for (int k = 0; k < m; k++) {
                if (saturated[k]) continue;
                int b = 3 * k;
                float share = weights[k] / room;
                chainCoord[b] += ex * share; chainCoord[b + 1] += ey * share; chainCoord[b + 2] += et * share;
            }
        }
        if (!any) return;
        for (int k = 0; k < m; k++) rig.rotation(bones[k], chainCoord[3 * k], chainCoord[3 * k + 1], chainCoord[3 * k + 2], outRotation, 4 * bones[k]);
    }

    /**
     * Holds every joint to its speed cap after IK and limits changed it. Interpolates in joint coordinates, where the
     * limits are convex, so the held pose stays inside them.
     */
    private void govern(float dt) {
        if (!history) return;
        for (int i = 0; i < n; i++) {
            Kind kind = rig.kind[i];
            if (kind == Kind.LOCKED || kind == Kind.HELPER) continue;
            int o = 4 * i;
            float step = Q.angleBetween(outRotation, o, prevOut, o), cap = rig.maxSpeed[i] * dt;
            if (step <= cap * 1.0001f) continue;
            report.angle(i, Type.VELOCITY_CAP, deg(step / dt));
            if (kind == Kind.FREE) {
                Q.slerp(prevOut, o, outRotation, o, cap / step, outRotation, o);
                continue;
            }
            rig.coordinates(i, prevOut, o, c0, 0);
            rig.coordinates(i, outRotation, o, c1, 0);
            float lo = 0, hi = 1;
            for (int it = 0; it < 24; it++) {
                float mid = (lo + hi) * .5f;
                rig.rotation(i, lerp(c0[0], c1[0], mid), lerp(c0[1], c1[1], mid), lerp(c0[2], c1[2], mid), r, 0);
                if (Q.angleBetween(r, 0, prevOut, o) <= cap) lo = mid; else hi = mid;
            }
            rig.rotation(i, lerp(c0[0], c1[0], lo), lerp(c0[1], c1[1], lo), lerp(c0[2], c1[2], lo), outRotation, o);
        }
    }

    // ---- Stage 5: self-collision, ground and balance ----

    private void collide() {
        var caps = capsules;
        for (int iteration = 0; iteration < caps.iterations; iteration++) {
            boolean pushed = false;
            for (int k = 0; k < caps.pairLimb.length; k++) {
                int a = caps.pairLimb[k], b = caps.pairObstacle[k];
                caps.endpoints(a, rig, globalRotation, globalPosition, seg1, v);
                caps.endpoints(b, rig, globalRotation, globalPosition, seg2, v);
                float distance = BodyCapsules.closest(seg1, seg2, hit);
                float depth = caps.radius[a] + caps.radius[b] - distance;
                if (depth <= caps.slop) continue;
                int joint = caps.pushJoint[a];
                if (iteration == 0) report.distance(caps.from[a], Type.SELF_COLLISION, depth);
                // Push direction: away from the obstacle's closest point, or out along the body's side if they touch.
                if (distance > 1e-5f) for (int j = 0; j < 3; j++) w[j] = (hit[j] - hit[3 + j]) / distance;
                else { int s1 = rig.side[caps.from[a]]; rig.bodyDirection(s1 == 0 ? "forward" : "out", s1, w, 0); }
                for (int j = 0; j < 3; j++) {
                    v[j] = hit[j] - globalPosition[3 * joint + j];
                    w[j] *= depth + caps.slop;
                }
                Q.cross3(v, 0, w, 0, c, 0);
                float lever = Q.length3(v, 0);
                if (!Q.normalize3(c, 0) || lever < 1e-4f) continue;
                float push = Q.length3(w, 0);
                Q.axisAngle(q, 0, c[0], c[1], c[2], (float) Math.atan2(push, lever));
                Q.mul(q, 0, globalRotation, 4 * joint, r, 0);
                setGlobal(joint, r);
                limit(joint);
                rig.skeleton.globals(outRotation, outTranslation, globalRotation, globalPosition);
                pushed = true;
            }
            if (!pushed) return;
        }
        // Report anything the limits would not let the push clear.
        for (int k = 0; k < caps.pairLimb.length; k++) {
            int a = caps.pairLimb[k], b = caps.pairObstacle[k];
            caps.endpoints(a, rig, globalRotation, globalPosition, seg1, v);
            caps.endpoints(b, rig, globalRotation, globalPosition, seg2, v);
            float depth = caps.radius[a] + caps.radius[b] - BodyCapsules.closest(seg1, seg2, hit);
            if (depth > caps.slop * 2) report.add(caps.from[a], Type.SELF_COLLISION, depth, Severity.ERROR);
        }
    }

    /** Checks only: the soles against the ground plane and the centre of mass against the feet. */
    private void ground(float floorY) {
        float lowestLeft = Float.POSITIVE_INFINITY, lowestRight = Float.POSITIVE_INFINITY;
        for (int k = 0; k < soleBones.length; k++) {
            int b = soleBones[k];
            float clearance = Q.dot3(globalPosition, 3 * b, rig.up, 0) - soleHeight[k] - floorY;
            if (rig.side[b] > 0) lowestLeft = Math.min(lowestLeft, clearance);
            else lowestRight = Math.min(lowestRight, clearance);
        }
        float lowest = Math.min(lowestLeft, lowestRight);
        if (lowest < -sinkTolerance) report.distance(lowestLeft < lowestRight ? soleBones[0] : soleBones[1], Type.GROUND_SINK, -lowest);
        if (lowest > floatTolerance) report.distance(pelvis, Type.GROUND_FLOAT, lowest);
        // Centre of mass over the support polygon of the feet that touch the ground.
        float total = 0;
        com[0] = com[1] = com[2] = 0;
        for (int k = 0; k < massBones.length; k++) {
            for (int j = 0; j < 3; j++) com[j] += globalPosition[3 * massBones[k] + j] * massWeight[k];
            total += massWeight[k];
        }
        for (int j = 0; j < 3; j++) com[j] /= total;
        int points = 0;
        for (int k = 0; k < soleBones.length; k++) {
            int b = soleBones[k];
            float clearance = Q.dot3(globalPosition, 3 * b, rig.up, 0) - soleHeight[k] - floorY;
            if (clearance > floatTolerance) continue;
            hull[2 * points] = Q.dot3(globalPosition, 3 * b, rig.left, 0);
            hull[2 * points + 1] = Q.dot3(globalPosition, 3 * b, rig.forward, 0);
            points++;
        }
        if (points == 0) return;
        float outside = outsideHull(points, Q.dot3(com, 0, rig.left, 0), Q.dot3(com, 0, rig.forward, 0));
        if (outside > supportMargin) report.add(pelvis, Type.SUPPORT, outside, Severity.INFO);
    }

    /** Distance from (x, y) to the convex hull of the first {@code points} (at most four) 2D points in {@link #hull}; 0 inside. */
    private float outsideHull(int points, float x, float y) {
        // Andrew's monotone chain on at most four points, sorted by insertion.
        for (int i = 1; i < points; i++)
            for (int j = i; j > 0 && (hull[2 * j] < hull[2 * j - 2] || hull[2 * j] == hull[2 * j - 2] && hull[2 * j + 1] < hull[2 * j - 1]); j--) {
                float tx = hull[2 * j], ty = hull[2 * j + 1];
                hull[2 * j] = hull[2 * j - 2]; hull[2 * j + 1] = hull[2 * j - 1];
                hull[2 * j - 2] = tx; hull[2 * j - 1] = ty;
            }
        int size = 0;
        for (int pass = 0; pass < 2; pass++) {
            int start = size;
            for (int k = 0; k < points; k++) {
                int i = pass == 0 ? k : points - 1 - k;
                while (size >= start + 2 && turn(ordered, size - 2, size - 1, hull[2 * i], hull[2 * i + 1]) <= 0) size--;
                ordered[2 * size] = hull[2 * i]; ordered[2 * size + 1] = hull[2 * i + 1];
                size++;
            }
            size--;
        }
        if (size < 1) size = 1;
        boolean inside = size >= 3;
        float best = Float.POSITIVE_INFINITY;
        for (int k = 0; k < size; k++) {
            int next = (k + 1) % size;
            float ax = ordered[2 * k], ay = ordered[2 * k + 1], ex = ordered[2 * next] - ax, ey = ordered[2 * next + 1] - ay;
            float len2 = ex * ex + ey * ey;
            float t = len2 < 1e-12f ? 0 : Math.max(0, Math.min(1, ((x - ax) * ex + (y - ay) * ey) / len2));
            best = Math.min(best, (float) Math.hypot(x - ax - ex * t, y - ay - ey * t));
            if (ex * (y - ay) - ey * (x - ax) < 0) inside = false;
        }
        return inside ? 0 : best;
    }

    private static float turn(float[] p, int a, int b, float x, float y) {
        return (p[2 * b] - p[2 * a]) * (y - p[2 * a + 1]) - (p[2 * b + 1] - p[2 * a + 1]) * (x - p[2 * a]);
    }

    // ---- Stage 6: twist helpers ----

    private void helpers() {
        for (int i = 0; i < n; i++) {
            if (rig.kind[i] != Kind.HELPER) continue;
            int driver = rig.helperDriver[i], o = 4 * i, a = 3 * i;
            // Roll of the driver from its rest pose about the helper's axis, as the retargeter measures it.
            Q.conjMul(rig.skeleton.bindRotation, 4 * driver, outRotation, 4 * driver, q, 0);
            float p = q[0] * rig.helperAxis[a] + q[1] * rig.helperAxis[a + 1] + q[2] * rig.helperAxis[a + 2];
            float roll = (float) (2 * Math.atan2(p, q[3]));
            if (roll > Math.PI) roll -= (float) (2 * Math.PI);
            if (roll < -Math.PI) roll += (float) (2 * Math.PI);
            Q.axisAngle(r, 0, rig.axis[a], rig.axis[a + 1], rig.axis[a + 2], roll * rig.helperFraction[i]);
            Q.mul(rig.skeleton.bindRotation, o, r, 0, s, 0);
            Q.copy(rotation, o, q, 0);
            if (Q.normalize(q, 0)) {
                float off = Q.angleBetween(q, 0, s, 0);
                if (off > HumanoidRig.rad(1)) report.add(i, Type.TWIST_HELPER, deg(off), Severity.INFO);
            }
            Q.copy(s, 0, outRotation, o);
        }
    }

    private void remember() {
        System.arraycopy(outRotation, 0, prevOut, 0, 4 * n);
        System.arraycopy(outTranslation, 3 * pelvis, prevPelvis, 0, 3);
        history = true;
    }

    private static float deg(float radians) { return (float) Math.toDegrees(radians); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    private static float sq(float x) { return x * x; }

    private static float dist(float[] a, float[] b) {
        float dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
