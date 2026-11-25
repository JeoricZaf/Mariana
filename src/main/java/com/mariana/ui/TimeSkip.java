package com.mariana.ui;

/** After Day 1's home scene, the "years later" card holds over black before the next morning fades in. */
public final class TimeSkip {
    static final float HOLD = 1.5f,
        TEXT_IN = 1.8f, TEXT_STAY = 3.6f, TEXT_OUT = 1.6f, AFTER = 1.2f, FADE_IN = 2.4f;
    static final float END = HOLD + TEXT_IN + TEXT_STAY + TEXT_OUT + AFTER + FADE_IN;
    private boolean active, crossed;
    private float time;

    public void start() {
        active = true; crossed = false; time = 0;
    }

    /** True on the one frame the screen is fully black: the moment to move the story on. */
    public boolean advance(float dt) {
        if (!active) return false;
        time += dt;
        boolean cross = !crossed;
        if (cross) crossed = true;
        if (time >= END) active = false;
        return cross;
    }

    public boolean active() { return active; }
    public float black() {
        if (!active) return 0;
        float back = time - (END - FADE_IN);
        return back <= 0 ? 1 : 1 - smooth(back / FADE_IN);
    }

    public float text() {
        if (!active) return 0;
        float t = time - HOLD;
        if (t < 0) return 0;
        if (t < TEXT_IN) return smooth(t / TEXT_IN);
        t -= TEXT_IN;
        if (t < TEXT_STAY) return 1;
        t -= TEXT_STAY;
        return t < TEXT_OUT ? 1 - smooth(t / TEXT_OUT) : 0;
    }

    static float smooth(float t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }
}
