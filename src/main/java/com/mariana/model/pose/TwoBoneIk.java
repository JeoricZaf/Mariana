package com.mariana.model.pose;

/**
 * Analytic two-bone IK (shoulder-elbow-wrist, hip-knee-ankle). Bones never stretch: the solve uses the bind lengths and
 * only ever writes rotations. Reach is softly capped below full extension so the limb never snaps straight, and the
 * middle joint bends toward the pole so knees and elbows cannot invert.
 */
final class TwoBoneIk {
    private TwoBoneIk() {}

    /**
     * The softly capped reach: the identity up to {@code start * length}, then an exponential approach to
     * {@code max * length}. Continuous with a continuous first derivative.
     */
    static float softReach(float distance, float length, float start, float max) {
        float knee = start * length, ceiling = max * length;
        if (distance <= knee) return distance;
        float room = ceiling - knee;
        if (room <= 0) return ceiling;
        return knee + room * (1 - (float) Math.exp(-(distance - knee) / room));
    }

    /**
     * Places the middle joint for a root at {@code root}, a target at {@code target} and a pole direction. Writes the
     * middle joint position and the reachable end position into {@code out} (6 floats). Returns the reach actually
     * used.
     */
    static float solve(float[] root, float[] target, float[] pole, float upper, float lower,
                       float start, float max, float[] out) {
        float dx = target[0] - root[0], dy = target[1] - root[1], dz = target[2] - root[2];
        float distance = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float length = upper + lower;
        float minimum = Math.abs(upper - lower) + 1e-4f * length;
        float reach = Math.max(minimum, softReach(distance, length, start, max));
        // Unit direction to the target; if the target sits on the root, reach along the pole instead.
        float ux, uy, uz;
        if (distance > 1e-6f) { ux = dx / distance; uy = dy / distance; uz = dz / distance; }
        else { ux = pole[0]; uy = pole[1]; uz = pole[2]; }
        // The pole's component perpendicular to the reach direction sets the bend plane.
        float pd = pole[0] * ux + pole[1] * uy + pole[2] * uz;
        float px = pole[0] - ux * pd, py = pole[1] - uy * pd, pz = pole[2] - uz * pd;
        float pl = (float) Math.sqrt(px * px + py * py + pz * pz);
        if (pl < 1e-5f) {
            // Pole along the reach: any perpendicular will do, chosen deterministically.
            px = -uz; py = 0; pz = ux;
            pl = (float) Math.sqrt(px * px + pz * pz);
            if (pl < 1e-5f) { px = 1; py = 0; pz = 0; pl = 1; }
        }
        px /= pl; py /= pl; pz /= pl;
        float along = (upper * upper - lower * lower + reach * reach) / (2 * reach);
        float height = (float) Math.sqrt(Math.max(0, upper * upper - along * along));
        out[0] = root[0] + ux * along + px * height;
        out[1] = root[1] + uy * along + py * height;
        out[2] = root[2] + uz * along + pz * height;
        out[3] = root[0] + ux * reach;
        out[4] = root[1] + uy * reach;
        out[5] = root[2] + uz * reach;
        return reach;
    }
}
