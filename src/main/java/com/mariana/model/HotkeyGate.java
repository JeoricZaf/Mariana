package com.mariana.model;

import java.util.Map;

/**
 * Which keys the active fishing challenge reads, and when the global shortcuts (performance reader,
 * Finish Day, steady camera, fullscreen, help, developer keys) may fire. A shortcut never fires while
 * a challenge or a hands-on job owns the keyboard, or while a menu, dialog or the console is open, so
 * one key press never does two things. Key codes are plain ints (LibGDX codes in the game).
 */
public final class HotkeyGate {
    private HotkeyGate() { }

    public enum Hotkey { PERFORMANCE_READER, FINISH_DAY, STEADY_CAMERA, FULLSCREEN, HELP, DEVELOPER }

    /**
     * What has hold of input this frame.
     * @param challenge a fishing challenge mode other than NONE: the fish is hooked and keys answer it
     * @param busy Carlo is charging a cast, braced against a wave, or hammering or bailing
     * @param modal a menu, dialog, notebook, shop, film or the developer console is open
     */
    public record Context(FishingChallenge.Mode challenge, boolean busy, boolean modal) {
        public Context {
            if (challenge == null) challenge = FishingChallenge.Mode.NONE;
        }
        public boolean minigame() { return challenge != FishingChallenge.Mode.NONE || busy; }
    }

    /** Global shortcuts are extras: none of them may fire over a minigame or a modal screen. */
    public static boolean allows(Hotkey hotkey, Context context) {
        if (hotkey == null || context == null) return false;
        return !context.minigame() && !context.modal();
    }

    /** True while a cast is charging, a fish is hooked, Carlo is braced, or he is hammering or bailing. */
    public static boolean minigame(FishingState fishing, boolean waveBraced, boolean working) {
        return fishing == FishingState.CHARGING || fishing == FishingState.HOOKED || waveBraced || working;
    }

    /**
     * Whether the challenge reads {@code binding}, so the bound game action must ignore it.
     * {@code binding} is a key code, or a negative mouse binding (-1 is the left button).
     * {@code keys} maps each reaction key and the named keys (SPACE, A, D) to their key codes.
     */
    public static boolean challengeOwns(FishingChallenge.Mode mode, int binding, Map<FishingChallenge.Control, Integer> keys,
            int space, int left, int right) {
        if (mode == null) return false;
        return switch (mode) {
            case SINGLE_TAP -> binding == space;
            case MASH -> binding == -1;
            case ALTERNATE -> binding == left || binding == right;
            case RANDOM_KEY -> FishingChallenge.REACTION_KEYS.stream().anyMatch(key -> keyCode(keys, key) == binding);
            default -> false;
        };
    }

    private static int keyCode(Map<FishingChallenge.Control, Integer> keys, FishingChallenge.Control key) {
        Integer code = keys.get(key);
        return code == null ? Integer.MIN_VALUE : code;
    }
}
