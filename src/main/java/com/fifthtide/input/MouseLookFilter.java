package com.fifthtide.input;

/** Measures GLFW's virtual cursor position while ignoring capture-transition warps. */
public final class MouseLookFilter {
    public record Motion(double dx, double dy) {}
    private static final Motion ZERO = new Motion(0, 0);
    private float quietSeconds;
    private boolean hasPosition;
    private double previousX, previousY;

    public void captureChanged() {
        quietSeconds = .20f;
        hasPosition = false;
    }

    public void advance(float dt) { quietSeconds = Math.max(0f, quietSeconds - dt); }

    /** GLFW's disabled cursor is virtual and unbounded; differences include every event since the last sample. */
    public Motion sample(double x, double y) {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            hasPosition = false;
            return ZERO;
        }
        double dx = hasPosition ? x - previousX : 0;
        double dy = hasPosition ? y - previousY : 0;
        previousX = x;
        previousY = y;
        boolean ready = hasPosition && quietSeconds == 0f;
        hasPosition = true;
        return ready ? new Motion(dx, dy) : ZERO;
    }
}