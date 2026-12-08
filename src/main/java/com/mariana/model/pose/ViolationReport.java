package com.mariana.model.pose;

import java.util.Locale;

/**
 * What the harness changed on one enforced pose, so the code or agent that produced the pose can correct itself.
 * Preallocated: recording a violation never allocates. Magnitudes are degrees for angles, degrees per second for
 * speeds and metres for distances.
 */
public final class ViolationReport {
    public enum Type {
        /** A NaN, infinity or zero-length rotation, or a non-finite position, replaced by a safe fallback. */
        NON_FINITE,
        /** A muscle value outside [-1, 1] or an IK target outside the reachable box, clamped. */
        INPUT_RANGE,
        /** A bone translation that would stretch or shrink a bone, reset to its bind length. */
        STRETCH,
        /** Rotation on an axis the joint does not have: a locked bone, or a hinge's off-axis swing. */
        LOCKED_AXIS,
        /** A target that jumped faster than the joint can move, or an output held to the speed cap. */
        VELOCITY_CAP,
        /** An output whose change in angular velocity was held to the acceleration cap. */
        ACCEL_CAP,
        /** An IK target beyond the limb's soft reach. */
        REACH_CLAMP,
        /** Swing projected onto the joint's elliptical cone or hinge interval. */
        SWING_LIMIT,
        /** Twist clamped to the joint's twist interval. */
        TWIST_LIMIT,
        /** Off-axis hinge rotation moved into the parent's twist instead of being dropped. */
        HINGE_REATTRIBUTED,
        /** Twist beyond a bone's range moved into its child (a forearm's roll into the wrist), keeping the child's pose. */
        TWIST_REATTRIBUTED,
        /** Overflow from one spine or neck segment shared along its chain. */
        CHAIN_REDISTRIBUTED,
        /** A limb capsule pushed out of another body capsule. */
        SELF_COLLISION,
        /** A sole below the ground plane. */
        GROUND_SINK,
        /** A grounded pose with both soles above the ground plane. */
        GROUND_FLOAT,
        /** The centre of mass outside the feet's support polygon. */
        SUPPORT,
        /** An input rotation on a procedural twist helper, replaced by the computed one. */
        TWIST_HELPER
    }

    /**
     * INFO: a change that keeps the pose (re-attributed hinge bend or twist, chain sharing, a computed twist helper)
     * or a correction under 2 deg / 1 cm. WARNING and ERROR: the drawn pose differs from the input by more.
     */
    public enum Severity { INFO, WARNING, ERROR }

    private static final int CAPACITY = 1024;
    private final int[] bone = new int[CAPACITY];
    private final Type[] type = new Type[CAPACITY];
    private final Severity[] severity = new Severity[CAPACITY];
    private final float[] magnitude = new float[CAPACITY];
    private int size, dropped;
    private String[] names;

    void bind(String[] names) { this.names = names; }

    public void clear() { size = 0; dropped = 0; }
    public int size() { return size; }
    /** Violations beyond capacity, counted but not stored. */
    public int dropped() { return dropped; }
    public int bone(int i) { return bone[i]; }
    public String boneName(int i) { return bone[i] < 0 || names == null ? "-" : names[bone[i]]; }
    public Type type(int i) { return type[i]; }
    public Severity severity(int i) { return severity[i]; }
    public float magnitude(int i) { return magnitude[i]; }

    void add(int bone, Type type, float magnitude, Severity severity) {
        if (size == CAPACITY) { dropped++; return; }
        this.bone[size] = bone;
        this.type[size] = type;
        this.magnitude[size] = magnitude;
        this.severity[size] = severity;
        size++;
    }

    /** Records an angle correction in degrees, graded INFO below 2 deg, WARNING below 10 deg, else ERROR. */
    void angle(int bone, Type type, float degrees) {
        add(bone, type, degrees, degrees < 2 ? Severity.INFO : degrees < 10 ? Severity.WARNING : Severity.ERROR);
    }

    /** Records a distance correction in metres, graded INFO below 1 cm, WARNING below 5 cm, else ERROR. */
    void distance(int bone, Type type, float metres) {
        add(bone, type, metres, metres < .01f ? Severity.INFO : metres < .05f ? Severity.WARNING : Severity.ERROR);
    }

    public int count(Severity atLeast) {
        int n = 0;
        for (int i = 0; i < size; i++) if (severity[i].ordinal() >= atLeast.ordinal()) n++;
        return n + (atLeast == Severity.INFO ? dropped : 0);
    }

    public int count(Type of) {
        int n = 0;
        for (int i = 0; i < size; i++) if (type[i] == of) n++;
        return n;
    }

    /** The largest magnitude recorded for a type, or 0. */
    public float worst(Type of) {
        float w = 0;
        for (int i = 0; i < size; i++) if (type[i] == of) w = Math.max(w, magnitude[i]);
        return w;
    }

    /** JSON for logs and agent tool responses. */
    public String toJson() {
        var out = new StringBuilder("{\"violations\":[");
        for (int i = 0; i < size; i++) {
            if (i > 0) out.append(',');
            out.append(String.format(Locale.ROOT, "{\"bone\":\"%s\",\"type\":\"%s\",\"magnitude\":%.4f,\"severity\":\"%s\"}",
                boneName(i), type[i], magnitude[i], severity[i]));
        }
        return out.append("],\"dropped\":").append(dropped).append('}').toString();
    }

    @Override public String toString() {
        var out = new StringBuilder();
        for (int i = 0; i < size; i++)
            out.append(String.format(Locale.ROOT, "%s %s %s %.3f%n", severity[i], type[i], boneName(i), magnitude[i]));
        if (dropped > 0) out.append(dropped).append(" more not stored\n");
        return out.toString();
    }
}
