package com.mariana.ui;

/** Day 1's ending: the father's last words, a fade to black, the "years later" card, then the next morning. Seconds. */
public final class TimeSkip {
    static final float MIN_WORDS = 4f, MAX_WORDS = 45f, FADE_OUT = 3.5f, HOLD = 1.5f,
        TEXT_IN = 1.8f, TEXT_STAY = 3.6f, TEXT_OUT = 1.6f, AFTER = 1.2f, FADE_IN = 2.4f;
    static final float END = FADE_OUT + HOLD + TEXT_IN + TEXT_STAY + TEXT_OUT + AFTER + FADE_IN;
    private boolean active, listening, crossed;
    private float time;

    /** {@code alreadyBlack} resumes a save made after Day 1 ended: skip the farewell and fade. */
    public void start(boolean alreadyBlack) {
        active = true; crossed = false; listening = !alreadyBlack;
        time = alreadyBlack ? FADE_OUT : 0;
    }

    /** True on the one frame the screen is fully black: the moment to move the story on. */
    public boolean advance(float dt, boolean speaking) {
        if (!active) return false;
        time += dt;
        if (listening) {
            if (time >= MAX_WORDS || time >= MIN_WORDS && !speaking) { listening = false; time = 0; }
            return false;
        }
        boolean cross = !crossed && time >= FADE_OUT;
        if (cross) crossed = true;
        if (time >= END) active = false;
        return cross;
    }

    public boolean active() { return active; }
    /** Still before black: the old day is on screen. */
    public boolean beforeBlack() { return active && !crossed; }

    public float black() {
        if (!active || listening) return 0;
        if (time < FADE_OUT) return smooth(time / FADE_OUT);
        float back = time - (END - FADE_IN);
        return back <= 0 ? 1 : 1 - smooth(back / FADE_IN);
    }

    public float text() {
        if (!active || listening) return 0;
        float t = time - FADE_OUT - HOLD;
        if (t < 0) return 0;
        if (t < TEXT_IN) return smooth(t / TEXT_IN);
        t -= TEXT_IN;
        if (t < TEXT_STAY) return 1;
        t -= TEXT_STAY;
        return t < TEXT_OUT ? 1 - smooth(t / TEXT_OUT) : 0;
    }

    static float smooth(float t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }
}
