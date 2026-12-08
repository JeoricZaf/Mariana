package com.mariana.model.pose;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The bounded action space agents pose a body in: one scalar in [-1, 1] per anatomical degree of freedom. 0 is the
 * joint's anatomical zero whenever its range includes it, and ±1 are the limits. A degree of freedom exists only where
 * the joint has range: a knee has {@code flex} and nothing else, so a sideways knee or an elbow yaw cannot be expressed.
 * Two swing values of one ball joint are read together as a point in the unit disc, so their corner reaches the
 * elliptical cone, never a rectangular Euler corner.
 */
public final class MuscleSpace {
    public enum Axis { SWING1, SWING2, TWIST }

    private final int[] bone;
    private final Axis[] axis;
    private final String[] name;
    private final Map<String, Integer> index = new HashMap<>();

    MuscleSpace(HumanoidRig rig) {
        var bones = new ArrayList<Integer>();
        var axes = new ArrayList<Axis>();
        var names = new ArrayList<String>();
        for (int i = 0; i < rig.size(); i++) {
            var kind = rig.kind(i);
            if (kind != HumanoidRig.Kind.BALL && kind != HumanoidRig.Kind.HINGE) continue;
            String bone = rig.name(i);
            if (rig.max1[i] > rig.min1[i]) add(bones, axes, names, i, Axis.SWING1,
                bone + (kind == HumanoidRig.Kind.HINGE ? ".flex" : "." + rig.swingKey1[i] + "/" + HumanoidRig.opposite(rig.swingKey1[i])));
            if (kind == HumanoidRig.Kind.BALL && rig.max2[i] > rig.min2[i])
                add(bones, axes, names, i, Axis.SWING2, bone + "." + rig.swingKey2[i] + "/" + HumanoidRig.opposite(rig.swingKey2[i]));
            if (rig.twistMax[i] > rig.twistMin[i]) add(bones, axes, names, i, Axis.TWIST, bone + ".twist");
        }
        bone = bones.stream().mapToInt(Integer::intValue).toArray();
        axis = axes.toArray(new Axis[0]);
        name = names.toArray(new String[0]);
        for (int k = 0; k < name.length; k++) index.put(name[k], k);
    }

    private static void add(List<Integer> bones, List<Axis> axes, List<String> names, int bone, Axis axis, String name) {
        bones.add(bone);
        axes.add(axis);
        names.add(name);
    }

    public int size() { return name.length; }
    public String name(int dof) { return name[dof]; }
    public int bone(int dof) { return bone[dof]; }
    public Axis axis(int dof) { return axis[dof]; }

    /** Degree of freedom by name, such as {@code calf_l.flex} or {@code upperarm_r.forward/back}; -1 if the body has none. */
    public int find(String name) { return index.getOrDefault(name, -1); }

    /** All degree-of-freedom names, for agent tool schemas. */
    public List<String> names() { return List.of(name); }
}
