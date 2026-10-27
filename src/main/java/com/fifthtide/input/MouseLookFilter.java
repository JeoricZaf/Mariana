package com.fifthtide.input;

/** Drops stale cursor-warp deltas when menus release or recapture the pointer. */
public final class MouseLookFilter {
    private float quietSeconds;
    public void captureChanged() { quietSeconds = .20f; }
    public void advance(float dt) { quietSeconds = Math.max(0f, quietSeconds - dt); }
    public boolean accepts(int dx, int dy, int width, int height) {
        return quietSeconds == 0f && Math.abs((long) dx) <= Math.max(80, width / 3)
            && Math.abs((long) dy) <= Math.max(80, height / 3);
    }
}
