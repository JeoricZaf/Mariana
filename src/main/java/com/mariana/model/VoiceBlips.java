package com.mariana.model;

import java.util.Locale;

/**
 * Voice blips: a line types out letter by letter, and its speaker's short synthesized blip sounds on
 * every second letter. Spaces never blip; commas, stops, dashes and ellipses pause the typing.
 * Each voice is set only by gender and age, with its own cadence. All timing here is deterministic.
 */
public final class VoiceBlips {
    /** Seconds a line stays up after it finishes typing, when the line's own timing would end sooner. */
    public static final float HOLD = 1f;
    /** Recorded variants of each voice's blip; consecutive blips never repeat a variant. */
    public static final int VARIANTS = 3;
    private static final float SPACE = .5f, SOFT = .5f, COMMA = .22f, STOP = .38f, DASH = .28f, ELLIPSIS = .55f;

    public enum Voice {
        PAPA("papa", 15, 1.15f),
        MARIA_YOUNG("maria-young", 19, 1f),
        MARIA("maria", 16, 1.1f),
        VINCENT_CHILD("vincent-child", 30, .7f),
        VINCENT("vincent", 24, .85f),
        CARLO_CHILD("carlo-child", 22, .9f),
        CARLO("carlo", 18, 1f),
        LINA("lina", 26, .8f),
        BETO("beto", 11, 1.5f),
        ROSA("rosa", 18, 1f),
        ANCHOR("anchor", 23, .75f),
        REPORTER("reporter", 23, .75f);

        /** Sound names are {@code voice-<sound>-<1..VARIANTS>}. */
        public final String sound;
        /** Letters typed per second, and how long this voice dwells on punctuation. */
        public final float rate, pauses;

        Voice(String sound, float rate, float pauses) {
            this.sound = sound;
            this.rate = rate;
            this.pauses = pauses;
        }

        public String sample(int variant) { return "voice-" + sound + "-" + (variant + 1); }
    }

    private VoiceBlips() {}

    /** The voice for a speaker on a Day, or null for a name with no voice. Day 1 is sixteen years earlier. */
    public static Voice voice(String speaker, int day) {
        boolean young = day == 1;
        return switch (speaker.trim().toLowerCase(Locale.ROOT)) {
            case "augustin", "papa", "pa", "dad" -> Voice.PAPA;
            case "maria", "mama", "ma" -> young ? Voice.MARIA_YOUNG : Voice.MARIA;
            case "vincent" -> young ? Voice.VINCENT_CHILD : Voice.VINCENT;
            case "carlo" -> young ? Voice.CARLO_CHILD : Voice.CARLO;
            case "lina" -> Voice.LINA;
            case "beto" -> Voice.BETO;
            case "rosa" -> Voice.ROSA;
            case "tv anchor" -> Voice.ANCHOR;
            case "weather reporter" -> Voice.REPORTER;
            default -> null;
        };
    }

    public static Typing type(String speaker, int day, String text) { return new Typing(text, voice(speaker, day)); }

    /** A line's own on-screen time, lengthened only when typing plus {@link #HOLD} needs longer. */
    public static float seconds(float lineSeconds, Typing typing) {
        return Math.max(lineSeconds, typing.duration() + HOLD);
    }

    /** One line's typing: when each character appears, and which ones blip at what pitch. */
    public static final class Typing {
        public static final Typing NONE = new Typing("", null);

        private final String text;
        private final Voice voice;
        private final float[] at;
        private final int[] variant;
        private final float[] pitch;
        private final float duration;

        public Typing(String text, Voice voice) {
            this.text = text;
            this.voice = voice;
            int n = text.length();
            at = new float[n];
            variant = new int[n];
            pitch = new float[n];
            java.util.Arrays.fill(variant, -1);
            float rate = voice == null ? Voice.CARLO.rate : voice.rate, pauses = voice == null ? 1 : voice.pauses;
            float letter = 1 / rate, time = 0;
            int letters = 0, last = -1, blips = 0;
            long seed = 0x9E3779B97F4A7C15L ^ text.hashCode();
            for (int i = 0; i < n; i++) {
                char c = text.charAt(i);
                at[i] = time;
                if (Character.isLetterOrDigit(c)) {
                    if (voice != null && letters % 2 == 0) {
                        seed = seed * 6364136223846793005L + 1442695040888963407L;
                        int step = 1 + (int)((seed >>> 33) & 1);
                        variant[i] = last < 0 ? (int)((seed >>> 40) % VARIANTS) : (last + step) % VARIANTS;
                        last = variant[i];
                        float wobble = ((seed >>> 20) & 0xFFFF) / 65535f - .5f;
                        pitch[i] = 1 + .08f * wobble;
                        blips++;
                    }
                    letters++;
                    time += letter;
                } else if (Character.isWhitespace(c)) {
                    time += SPACE * letter;
                } else {
                    time += SOFT * letter;
                    float pause = pause(text, i);
                    if (pause > 0 && i + 1 < n) {
                        time += pause * pauses;
                        letters = 0; // a new phrase opens on a blip
                        inflect(text, i, blips);
                    }
                }
            }
            duration = n == 0 ? 0 : time;
        }

        /** The phrase's last blip falls on a statement and rises on a question. */
        private void inflect(String text, int stop, int blips) {
            if (blips == 0) return;
            char c = text.charAt(stop);
            float shift = c == '?' ? 1.07f : c == ',' || c == ';' || c == ':' ? 1.02f : .95f;
            for (int i = stop; i >= 0; i--) {
                if (variant[i] >= 0) {
                    pitch[i] *= shift;
                    return;
                }
            }
        }

        public String text() { return text; }
        public Voice voice() { return voice; }
        /** Seconds until the last character shows. */
        public float duration() { return duration; }

        /** Characters visible {@code age} seconds into the line. */
        public int shown(float age) {
            if (!(age >= 0)) return 0;
            if (age >= duration) return text.length();
            int count = 0;
            while (count < at.length && at[count] <= age) count++;
            return count;
        }

        /** The last blip among characters {@code [from, to)}, or -1. One per frame keeps a hitch from bursting. */
        public int lastBlip(int from, int to) {
            for (int i = Math.min(to, text.length()) - 1; i >= Math.max(0, from); i--)
                if (variant[i] >= 0) return i;
            return -1;
        }

        public boolean blips(int index) { return variant[index] >= 0; }
        public String sample(int index) { return voice.sample(variant[index]); }
        public float pitch(int index) { return pitch[index]; }
        public float appearsAt(int index) { return at[index]; }
    }

    /** Pause after the punctuation at {@code i}, or 0 when it is mid-run, mid-number or not a pause mark. */
    private static float pause(String text, int i) {
        char c = text.charAt(i);
        char next = i + 1 < text.length() ? text.charAt(i + 1) : ' ';
        return switch (c) {
            case '…' -> ELLIPSIS;
            case '.' -> {
                if (next == '.' || Character.isDigit(next)) yield 0;
                yield i > 0 && text.charAt(i - 1) == '.' ? ELLIPSIS : STOP;
            }
            case '!', '?' -> next == '!' || next == '?' ? 0 : STOP;
            case ',', ';', ':' -> Character.isDigit(next) ? 0 : COMMA;
            case '—', '–' -> DASH;
            case '-' -> next == '-' || next == ' ' ? DASH : 0;
            default -> 0;
        };
    }
}
