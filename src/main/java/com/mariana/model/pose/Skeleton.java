package com.mariana.model.pose;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * A character's bind skeleton in model space: bone names, parents listed before children, and each bone's rest local
 * rotation and translation (the node transform the model file ships). Scale is always 1 on Mariana's rigs.
 */
public final class Skeleton {
    public final String[] names;
    public final int[] parent;
    /** Rest local rotations, 4 per bone. */
    public final float[] bindRotation;
    /** Rest local translations, 3 per bone. */
    public final float[] bindTranslation;
    /** Rest model-space rotations, 4 per bone. */
    public final float[] bindGlobalRotation;
    /** Rest model-space positions, 3 per bone. */
    public final float[] bindGlobalPosition;
    private final Map<String, Integer> index = new HashMap<>();

    public Skeleton(String[] names, int[] parent, float[] bindRotation, float[] bindTranslation) {
        int n = names.length;
        if (parent.length != n || bindRotation.length != 4 * n || bindTranslation.length != 3 * n)
            throw new IllegalArgumentException("Skeleton arrays disagree on bone count");
        this.names = names.clone();
        this.parent = parent.clone();
        this.bindRotation = bindRotation.clone();
        this.bindTranslation = bindTranslation.clone();
        bindGlobalRotation = new float[4 * n];
        bindGlobalPosition = new float[3 * n];
        for (int i = 0; i < n; i++) {
            if (index.put(names[i], i) != null) throw new IllegalArgumentException("Duplicate bone " + names[i]);
            if (parent[i] >= i) throw new IllegalArgumentException("Bone " + names[i] + " is listed before its parent");
            if (!Q.normalize(this.bindRotation, 4 * i)) throw new IllegalArgumentException("Bone " + names[i] + " has no rest rotation");
        }
        globals(this.bindRotation, this.bindTranslation, bindGlobalRotation, bindGlobalPosition);
    }

    public int size() { return names.length; }

    /** Bone index, or -1. */
    public int find(String name) { return index.getOrDefault(name, -1); }

    public int require(String name) {
        int i = find(name);
        if (i < 0) throw new IllegalArgumentException("Rig is missing bone " + name);
        return i;
    }

    /** Forward kinematics: model-space rotations and positions from local ones. */
    public void globals(float[] localRotation, float[] localTranslation, float[] globalRotation, float[] globalPosition) {
        for (int i = 0; i < names.length; i++) {
            int p = parent[i];
            if (p < 0) {
                Q.copy(localRotation, 4 * i, globalRotation, 4 * i);
                System.arraycopy(localTranslation, 3 * i, globalPosition, 3 * i, 3);
            } else {
                Q.mul(globalRotation, 4 * p, localRotation, 4 * i, globalRotation, 4 * i);
                Q.rotate(globalRotation, 4 * p, localTranslation, 3 * i, globalPosition, 3 * i);
                globalPosition[3 * i] += globalPosition[3 * p];
                globalPosition[3 * i + 1] += globalPosition[3 * p + 1];
                globalPosition[3 * i + 2] += globalPosition[3 * p + 2];
            }
        }
    }

    /** Children of a bone, in order. */
    public int[] children(int bone) {
        int count = 0;
        for (int p : parent) if (p == bone) count++;
        int[] out = new int[count];
        count = 0;
        for (int i = 0; i < parent.length; i++) if (parent[i] == bone) out[count++] = i;
        return out;
    }

    @Override public String toString() { return "Skeleton" + Arrays.toString(names); }
}
