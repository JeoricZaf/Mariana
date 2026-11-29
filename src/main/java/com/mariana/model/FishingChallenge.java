package com.mariana.model;

import java.util.List;
import java.util.Random;

/** Post-hook rules for the fishing challenges. A press is one input edge. */
public final class FishingChallenge {
    public enum Mode {
        NONE(""), TENSION("Line tension"), MASH("Rapid taps"), RANDOM_KEY("Reaction key"),
        TIMING("Timing band"), ALTERNATE("Side-to-side"), RHYTHM("Rhythm"),
        SINGLE_TAP("Single tap"), FINE_TENSION("Fine line tension");

        private final String label;
        private static final List<Mode> COMMON = List.of(TENSION, MASH, SINGLE_TAP, TIMING);
        private static final List<Mode> UNCOMMON = List.of(RHYTHM, RANDOM_KEY, FINE_TENSION, ALTERNATE);

        Mode(String label) { this.label = label; }

        public String label() { return label; }

        public boolean usesTension() { return this == TENSION || this == FINE_TENSION; }

        static Mode roll(Random random) {
            List<Mode> tier = random.nextInt(4) == 0 ? UNCOMMON : COMMON;
            return tier.get(random.nextInt(tier.size()));
        }
    }

    public enum Control {
        USE, SPACE, LEFT, RIGHT, A, S, D, F, G, H, J, K, L,
        SEMICOLON(";"), APOSTROPHE("'"), BACKSLASH("\\");

        private final String label;
        Control() { label = name(); }
        Control(String label) { this.label = label; }
        public String label() { return label; }
    }

    public static final List<Control> REACTION_KEYS = List.of(Control.A, Control.S, Control.D, Control.F,
        Control.G, Control.H, Control.J, Control.K, Control.L, Control.SEMICOLON, Control.APOSTROPHE, Control.BACKSLASH);
    private static final List<Float> RHYTHM_BEATS = List.of(.2f, .4f, .6f, .8f);
    private static final float RHYTHM_SWEEP_SECONDS = 1.15f;
    private static final View INACTIVE = new View(Mode.NONE, 0, 0, 0, 0, null, 0, 0, 0, List.of(), 0);

    public record View(Mode mode, float elapsed, float duration, int presses, int requiredPresses,
                       Control nextInput, float marker, float targetStart, float targetEnd,
                       List<Float> beats, float beatTolerance) { }

    enum Outcome { WAITING, WON, WRONG_KEY, MISSED, TIMEOUT }

    private final Mode mode;
    private final Control reactionKey;
    private final float duration, targetStart, targetEnd, beatTolerance;
    private float elapsed;
    private int presses;
    private final boolean[] completedBeats = new boolean[RHYTHM_BEATS.size()];

    FishingChallenge(Mode mode, int rodLevel, int reactionSeed) {
        this.mode = mode;
        reactionKey = REACTION_KEYS.get(Math.floorMod(reactionSeed, REACTION_KEYS.size()));
        duration = switch (mode) {
            case MASH, ALTERNATE -> 3f + rodLevel * .2f;
            case RANDOM_KEY, SINGLE_TAP -> 2f + rodLevel * .2f;
            case TIMING -> 2.8f + rodLevel * .2f;
            case RHYTHM -> 4.2f;
            default -> 0;
        };
        targetStart = switch (mode) {
            case TENSION -> .325f;
            case FINE_TENSION -> .4125f;
            default -> .38f - rodLevel * .035f;
        };
        targetEnd = switch (mode) {
            case TENSION -> .675f;
            case FINE_TENSION -> .5875f;
            default -> .65f + rodLevel * .035f;
        };
        beatTolerance = mode == Mode.RHYTHM ? .055f + rodLevel * .0125f : .16f + rodLevel * .035f;
    }

    static View inactive() { return INACTIVE; }

    Mode mode() { return mode; }
    float targetStart() { return targetStart + movingBandOffset(); }
    float targetEnd() { return targetEnd + movingBandOffset(); }

    private float movingBandOffset() {
        return mode == Mode.FINE_TENSION ? .18f * (float)Math.sin(elapsed * .65f - .9f) : 0f;
    }

    View view() {
        return new View(mode, elapsed, duration, presses, requiredPresses(), nextInput(), marker(),
            targetStart(), targetEnd(), remainingBeats(), beatTolerance);
    }

    private List<Float> remainingBeats() {
        if (mode != Mode.RHYTHM) return List.of();
        var remaining = new java.util.ArrayList<Float>();
        for (int i = 0; i < RHYTHM_BEATS.size(); i++)
            if (!completedBeats[i]) remaining.add(RHYTHM_BEATS.get(i));
        return List.copyOf(remaining);
    }

    String instruction() {
        return switch (mode) {
            case TENSION, FINE_TENSION -> "Hold to reel and keep the tension in the band.";
            case MASH -> "Left-click rapidly to tire the fish.";
            case SINGLE_TAP -> "Tap Space once before the fish escapes.";
            case RANDOM_KEY -> "Press the shown key before the fish escapes.";
            case TIMING -> "Press the hook control when the marker enters the band.";
            case ALTERNATE -> "Alternate A and D to tire the fish.";
            case RHYTHM -> "Tap the hook control as the marker crosses each beat.";
            case NONE -> "";
        };
    }

    Outcome press(Control control) {
        Control expected = nextInput();
        if (expected == null || control == null) return Outcome.WAITING;
        if (control != expected)
            return mode == Mode.RANDOM_KEY || mode == Mode.ALTERNATE ? Outcome.WRONG_KEY : Outcome.WAITING;
        if (mode == Mode.TIMING && (marker() < targetStart || marker() > targetEnd)) return Outcome.MISSED;
        if (mode == Mode.RHYTHM) {
            int beat = -1;
            for (int i = 0; i < RHYTHM_BEATS.size(); i++)
                if (!completedBeats[i] && Math.abs(marker() - RHYTHM_BEATS.get(i)) <= beatTolerance) beat = i;
            if (beat < 0) return Outcome.MISSED;
            completedBeats[beat] = true;
        }
        return ++presses == requiredPresses() ? Outcome.WON : Outcome.WAITING;
    }

    Outcome update(float dt) {
        elapsed += dt;
        if (mode.usesTension()) return Outcome.WAITING;
        return elapsed >= duration ? Outcome.TIMEOUT : Outcome.WAITING;
    }

    private Control nextInput() {
        return switch (mode) {
            case NONE, TENSION, FINE_TENSION -> null;
            case SINGLE_TAP -> Control.SPACE;
            case MASH -> Control.USE;
            case TIMING, RHYTHM -> Control.USE;
            case RANDOM_KEY -> reactionKey;
            case ALTERNATE -> presses % 2 == 0 ? Control.LEFT : Control.RIGHT;
        };
    }

    private int requiredPresses() {
        return switch (mode) {
            case MASH -> 6;
            case ALTERNATE -> 8;
            case RHYTHM -> RHYTHM_BEATS.size();
            case RANDOM_KEY, TIMING, SINGLE_TAP -> 1;
            default -> 0;
        };
    }

    private float marker() {
        if (mode != Mode.TIMING && mode != Mode.RHYTHM) return 0;
        float cycle = mode == Mode.RHYTHM ? elapsed / RHYTHM_SWEEP_SECONDS % 2f : elapsed % 2f;
        return cycle <= 1f ? cycle : 2f - cycle;
    }
}
