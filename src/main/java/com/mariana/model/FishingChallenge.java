package com.mariana.model;

import java.util.List;

/**
 * Post-hook rules for one fish fight. Each {@link Mode} is its own subclass; a press is one input edge.
 * Effort scales the fight with the hooked fish's size: 1 is a typical fish, bigger fish fight longer.
 */
public abstract class FishingChallenge {
    public enum Mode {
        NONE(""), TENSION("Line tension"), MASH("Rapid taps"), RANDOM_KEY("Reaction key"),
        TIMING("Timing band"), ALTERNATE("Side-to-side"), RHYTHM("Rhythm"),
        SINGLE_TAP("Single tap"), FINE_TENSION("Fine line tension");

        private final String label;

        Mode(String label) { this.label = label; }

        public String label() { return label; }

        public boolean usesTension() { return this == TENSION || this == FINE_TENSION; }
    }

    public enum Control {
        USE, SPACE, LEFT, RIGHT, A, S, D, F, G, H, J, K, L;

        public String label() { return name(); }
    }

    /** Letter keys only, so the prompt means the same key on every keyboard layout's home row. */
    public static final List<Control> REACTION_KEYS = List.of(Control.A, Control.S, Control.D, Control.F,
        Control.G, Control.H, Control.J, Control.K, Control.L);
    public static final float MIN_EFFORT = .7f, MAX_EFFORT = 1.3f;
    private static final View INACTIVE = new View(Mode.NONE, 0, 0, 0, 0, null, 0, 0, 0, List.of(), 0, false);

    /** running is true while a strong fish makes a run and the player should ease off. */
    public record View(Mode mode, float elapsed, float duration, int presses, int requiredPresses,
                       Control nextInput, float marker, float targetStart, float targetEnd,
                       List<Float> beats, float beatTolerance, boolean running) { }

    enum Outcome { WAITING, WON, WRONG_KEY, MISSED, TIMEOUT, SNAPPED, SLACKED }

    private final Mode mode;
    protected final int rodLevel;
    protected final float effort;
    protected float elapsed;
    protected int presses;

    protected FishingChallenge(Mode mode, int rodLevel, float effort) {
        if (!Float.isFinite(effort) || effort < MIN_EFFORT || effort > MAX_EFFORT)
            throw new IllegalArgumentException("Fight effort out of range");
        this.mode = mode;
        this.rodLevel = rodLevel;
        this.effort = effort;
    }

    /** A typical-size fish with no runs. */
    static FishingChallenge of(Mode mode, int rodLevel, int reactionSeed) {
        return of(mode, rodLevel, reactionSeed, 1f, 0f);
    }

    static FishingChallenge of(Mode mode, int rodLevel, int reactionSeed, float effort, float runs) {
        return switch (mode) {
            case TENSION, FINE_TENSION -> new TensionChallenge(mode, rodLevel, effort, runs);
            case MASH, SINGLE_TAP -> new TapChallenge(mode, rodLevel, effort);
            case RANDOM_KEY -> new ReactionChallenge(rodLevel, effort, reactionSeed);
            case ALTERNATE -> new AlternateChallenge(rodLevel, effort);
            case TIMING -> new TimingChallenge(rodLevel, effort);
            case RHYTHM -> new RhythmChallenge(rodLevel, effort);
            case NONE -> throw new IllegalArgumentException("No challenge for NONE");
        };
    }

    static View inactive() { return INACTIVE; }

    final Mode mode() { return mode; }
    final float effort() { return effort; }

    final View view() {
        return new View(mode, elapsed, duration(), presses, requiredPresses(), nextInput(), marker(),
            targetStart(), targetEnd(), beats(), beatTolerance(), running());
    }

    boolean running() { return false; }

    /** Called once the fish is hooked, with the line out in metres. */
    void hooked(float lineOut) { }

    /** Line tension 0..1; only tension fights load the line. */
    float tension() { return 0; }

    /** Metres of line out; most fights leave the fish where it bit. */
    float lineOut(float castDistance) { return castDistance; }

    /** One fight step. Timed fights only count down; tension fights also reel and strain the line. */
    Outcome step(float dt, float fightSeconds, float pull, boolean reeling, FishingRod rod) {
        return update(dt);
    }

    abstract String instruction();

    /** Seconds before an unfinished fight times out; 0 when the fight has no timer. */
    abstract float duration();

    abstract Control nextInput();

    int requiredPresses() { return 1; }
    float marker() { return 0; }
    float targetStart() { return 0; }
    float targetEnd() { return 0; }
    List<Float> beats() { return List.of(); }
    float beatTolerance() { return 0; }

    /** The fish's pull on the line, 0..1. Tension fights use it; other fights only animate with it. */
    float pull(float fightSeconds, int fishId) {
        return .5f + .5f * (float) Math.sin(fightSeconds * 2.1f + fishId * .83f);
    }

    /** Metres per second the fish strips off the reel during a run; 0 outside runs. */
    float runSpeed(float fightSeconds) { return 0; }

    final Outcome press(Control control) {
        Control expected = nextInput();
        if (expected == null || control == null) return Outcome.WAITING;
        if (control != expected) return wrongInput();
        return accept();
    }

    /** A control that is not the expected one. Most fights ignore it. */
    Outcome wrongInput() { return Outcome.WAITING; }

    /** The expected control was pressed. */
    Outcome accept() {
        return ++presses == requiredPresses() ? Outcome.WON : Outcome.WAITING;
    }

    Outcome update(float dt) {
        elapsed += dt;
        return elapsed >= duration() ? Outcome.TIMEOUT : Outcome.WAITING;
    }

    /** Scales a count by effort, never below {@code min}. */
    protected static int scaled(int typical, float effort, int min) {
        return Math.max(min, Math.round(typical * effort));
    }
}
