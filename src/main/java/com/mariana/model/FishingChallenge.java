package com.mariana.model;

import java.util.List;

/** Post-hook rules for the fishing challenges. A press is one input edge. */
public final class FishingChallenge {
    public enum Mode {
        NONE(""), TENSION("Line tension"), MASH("Rapid taps"), RANDOM_KEY("Reaction key"),
        TIMING("Timing band"), ALTERNATE("Side-to-side"), RHYTHM("Rhythm");

        private final String label;

        Mode(String label) { this.label = label; }

        public String label() { return label; }

        public static Mode featured(int day) {
            return switch (day) {
                case 1 -> MASH;
                case 2 -> RANDOM_KEY;
                case 3 -> TIMING;
                case 4 -> ALTERNATE;
                case 5 -> RHYTHM;
                default -> throw new IllegalArgumentException("Invalid fishing day: " + day);
            };
        }

        static Mode forCatch(int day, Fish.Species species, boolean firstCatch) {
            if (firstCatch) return featured(day);
            return switch (species) {
                case SARDINE -> MASH;
                case FLYING_FISH -> day >= 2 ? RANDOM_KEY : TENSION;
                case TREVALLY -> day >= 3 ? TIMING : TENSION;
                case MACKEREL -> day >= 4 ? ALTERNATE : TENSION;
                case TUNA -> day >= 5 ? RHYTHM : TENSION;
                default -> TENSION;
            };
        }
    }

    public enum Control { USE, LEFT, RIGHT, F, G, H, J, K, L }

    public static final List<Control> REACTION_KEYS = List.of(Control.F, Control.G, Control.H, Control.J, Control.K, Control.L);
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
            case RANDOM_KEY -> 2f + rodLevel * .2f;
            case TIMING -> 2.8f + rodLevel * .2f;
            case RHYTHM -> 3.1f;
            default -> 0;
        };
        targetStart = .38f - rodLevel * .035f;
        targetEnd = .65f + rodLevel * .035f;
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
            case TENSION -> "Hold to reel; release when the line strains. Keep some tension.";
            case MASH -> "Tap the hook control rapidly to tire the fish.";
            case RANDOM_KEY -> "Press the shown key before the fish escapes.";
            case TIMING -> "Press the hook control when the marker enters the band.";
            case ALTERNATE -> "Alternate the indicated left and right controls.";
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
            case NONE, TENSION -> null;
            case MASH, TIMING, RHYTHM -> Control.USE;
            case RANDOM_KEY -> reactionKey;
            case ALTERNATE -> presses % 2 == 0 ? Control.LEFT : Control.RIGHT;
        };
    }

    private int requiredPresses() {
        return switch (mode) {
            case MASH -> 6;
            case ALTERNATE -> 8;
            case RHYTHM -> RHYTHM_BEATS.size();
            case RANDOM_KEY, TIMING -> 1;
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
