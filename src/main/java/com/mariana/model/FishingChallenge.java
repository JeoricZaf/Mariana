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
    private static final List<Float> RHYTHM_BEATS = List.of(.8f, 1.45f, 2.1f, 2.75f);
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

    FishingChallenge(Mode mode, int rodLevel, int reactionSeed) {
        this.mode = mode;
        reactionKey = REACTION_KEYS.get(Math.floorMod(reactionSeed, REACTION_KEYS.size()));
        duration = switch (mode) {
            case MASH, ALTERNATE -> 3f + rodLevel * .2f;
            case RANDOM_KEY, SINGLE_TAP -> 2f + rodLevel * .2f;
            case TIMING -> 2.8f + rodLevel * .2f;
            case RHYTHM -> 3.1f;
            default -> 0;
        };
        targetStart = switch (mode) {
            case TENSION -> .15f;
            case FINE_TENSION -> .30f;
            default -> .38f - rodLevel * .035f;
        };
        targetEnd = switch (mode) {
            case TENSION -> .85f;
            case FINE_TENSION -> .70f;
            default -> .65f + rodLevel * .035f;
        };
        beatTolerance = .16f + rodLevel * .035f;
    }

    static View inactive() { return INACTIVE; }

    Mode mode() { return mode; }

    View view() {
        return new View(mode, elapsed, duration, presses, requiredPresses(), nextInput(), marker(),
            targetStart, targetEnd, mode == Mode.RHYTHM ? RHYTHM_BEATS : List.of(), beatTolerance);
    }

    String instruction() {
        return switch (mode) {
            case TENSION, FINE_TENSION -> "Hold to reel and keep the tension in the band.";
            case MASH -> "Tap Space rapidly to tire the fish.";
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
        if (mode == Mode.RHYTHM && Math.abs(elapsed - RHYTHM_BEATS.get(presses)) > beatTolerance) return Outcome.MISSED;
        return ++presses == requiredPresses() ? Outcome.WON : Outcome.WAITING;
    }

    Outcome update(float dt) {
        elapsed += dt;
        if (mode == Mode.RHYTHM && elapsed > RHYTHM_BEATS.get(presses) + beatTolerance) return Outcome.MISSED;
        return elapsed >= duration ? Outcome.TIMEOUT : Outcome.WAITING;
    }

    private Control nextInput() {
        return switch (mode) {
            case NONE, TENSION, FINE_TENSION -> null;
            case MASH, SINGLE_TAP -> Control.SPACE;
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
        if (mode == Mode.RHYTHM) return Math.min(1, elapsed / duration);
        if (mode != Mode.TIMING) return 0;
        float cycle = elapsed % 2f;
        return cycle <= 1f ? cycle : 2f - cycle;
    }
}
