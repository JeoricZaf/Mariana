package com.mariana.model;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Day 1's father. Watches the session and speaks the line written for each moment.
 * Text lives in resources/story/day1.properties. Each moment's numbered lines are used once, in order,
 * so he teaches less as the child learns. A blank line is a silent turn; " | " splits one speech into beats.
 * Also tells his body what to do: where he looks, which gesture a speech starts with, and how open his mouth is.
 */
public final class FatherVoice {
    private static final float GAP = .35f, QUIET_AFTER = 16f, SPEECH_RATE = 14f;
    /** What his eyes and head follow. */
    public enum Gaze { CHILD, FLOAT, LEAK, SEA }
    private final Properties script;
    private final Map<String, Integer> used = new HashMap<>();
    private final ArrayDeque<String> beats = new ArrayDeque<>();
    private String line = "", moment = "";
    private float shown, length;
    private int priority = -1, speeches, beat;
    private Gaze gaze = Gaze.CHILD;

    private GameSession seen;
    private GameSession.Phase lastPhase;
    private FishingState lastState = FishingState.NONE;
    private int lastOutcomes, lastCatches, lastLeaks;
    private float playing, quiet, slack;
    private boolean started, rodTried, tight, loose, fed, dusk, rising;

    public FatherVoice(Properties script) { this.script = script; }

    public static FatherVoice load() {
        Properties script = new Properties();
        try (InputStream in = FatherVoice.class.getResourceAsStream("/story/day1.properties")) {
            if (in != null) script.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Day 1 script unreadable; the father stays silent: " + e.getMessage());
        }
        return new FatherVoice(script);
    }

    public String speaker() { return text("speaker", "Dad"); }
    /** The beat on screen now; empty between beats. */
    public String line() { return shown < 0 ? "" : line; }
    public boolean speaking() { return !line.isEmpty(); }
    /** The moment of the speech in progress, or "" when he is quiet. */
    public String moment() { return moment; }
    /** Counts speeches started, so the body can tell a new one from the same one. */
    public int speeches() { return speeches; }
    public Gaze gaze() { return gaze; }
    /** The gesture that opens the current speech, or "" for none. */
    public String gesture() { return gesture(moment); }
    public static String gesture(String moment) {
        return switch (moment) {
            case "first_cast", "weak_cast", "bad_aim", "nothing_bit", "bite", "leak" -> "point";
            default -> "";
        };
    }
    /** 0 closed .. 1 open, mouthing the beat at speaking pace: vowels open, consonants half, gaps closed. */
    public float mouth() {
        if (shown < 0 || line.isEmpty()) return 0;
        int i = (int) (shown * SPEECH_RATE);
        if (i >= line.length()) return 0;
        char c = Character.toLowerCase(line.charAt(i));
        return "aeiou".indexOf(c) >= 0 ? 1f : Character.isLetter(c) ? .35f : 0f;
    }
    public float alpha() {
        if (shown < 0 || line.isEmpty()) return 0;
        return Math.max(0, Math.min(1, Math.min(shown / .3f, (length - shown) / .45f)));
    }
    public String text(String key, String fallback) {
        String value = plain(script.getProperty(key, ""));
        return value.isEmpty() ? fallback : value;
    }
    /** {@code prefix.1}, {@code prefix.2}... up to the first missing number. */
    public List<String> lines(String prefix) {
        List<String> result = new ArrayList<>();
        for (int i = 1; script.containsKey(prefix + "." + i); i++) result.add(plain(script.getProperty(prefix + "." + i)));
        return result;
    }

    /** Speaks this moment's next line. False only when a more important speech is playing. */
    public boolean say(String moment) {
        int rank = rank(moment);
        if (speaking() && rank < priority) return false;
        int next = used.getOrDefault(moment, 0) + 1;
        String text = script.getProperty(moment + "." + next);
        if (text == null) return true;
        used.put(moment, next);
        if (text.isBlank()) return true;
        beats.clear();
        for (String beat : plain(text).split("\\|")) if (!beat.isBlank()) beats.add(beat.trim());
        priority = rank;
        this.moment = moment;
        speeches++;
        beat = -1;
        nextBeat(0);
        return true;
    }

    public void update(float dt, GameSession session) {
        GameSession.Phase phase = session.phase();
        if (session != seen || phase == GameSession.Phase.STORY && lastPhase != GameSession.Phase.STORY) reset(session);
        lastPhase = phase;
        gaze = Gaze.CHILD;
        if (session.dayNumber() != 1 || session.practiceMode()) { silence(); return; }
        if (speaking()) { shown += dt; if (shown >= length) nextBeat(GAP); }
        if (phase == GameSession.Phase.PLAYING) { listen(dt, session); gaze = look(session.fishing().state()); }
    }

    private void listen(float dt, GameSession s) {
        FishingView f = s.fishing();
        FishingState state = f.state();
        playing += dt;
        if (!started && playing > 1.8f && !speaking()) started = say("start");
        if (state == FishingState.CHARGING && !rodTried) rodTried = say("first_cast");
        if (state != lastState) switch (state) {
            case WAITING -> { if (lastState == FishingState.CASTING) say("waiting"); }
            case APPROACH -> say("approach");
            case BITE -> say("bite");
            case HOOKED -> { say("hooked"); tight = loose = false; slack = 0; }
            default -> { }
        }
        if (state == FishingState.HOOKED) {
            if (!tight && f.tension() > .85f) tight = say("too_tight");
            slack = f.tension() < .15f ? slack + dt : 0;
            if (!loose && slack > .6f) loose = say("too_loose");
        }
        if (f.outcomes() != lastOutcomes) switch (f.outcome()) {
            case BAD_AIM -> say("bad_aim");
            case SHORT -> say("weak_cast");
            case NO_BITE -> say("nothing_bit");
            case MISSED -> say("missed_bite");
            case BROKE -> say("line_broke");
            case SLACK -> say("got_away");
            default -> { }
        }
        if (s.catchCount() > lastCatches) say(lastCatches == 0 ? "first_catch" : "catch");
        if (!fed && s.foodUnits() >= s.foodTarget()) fed = say("all_caught");
        int leaks = leaks(s);
        if (leaks > lastLeaks) say("leak");
        else if (leaks < lastLeaks) say("leak_fixed");
        if (!rising && s.flood() > 35f) rising = say("water_rising");
        if (s.flood() < 10f) rising = false;
        if (!dusk && s.timeRemaining() <= 25f) dusk = say("last_light");
        boolean calm = (state == FishingState.NONE || state == FishingState.WAITING) && s.hazards().isEmpty();
        quiet = speaking() || !calm ? 0 : quiet + dt;
        if (quiet > QUIET_AFTER) { quiet = 0; say("quiet"); }
        lastState = state; lastOutcomes = f.outcomes(); lastCatches = s.catchCount(); lastLeaks = leaks;
    }

    private Gaze look(FishingState state) {
        boolean line = state == FishingState.WAITING || state == FishingState.APPROACH || state == FishingState.BITE
            || state == FishingState.HOOKED;
        boolean leak = lastLeaks > 0;
        if (speaking()) return switch (moment) {
            // Stories start out at the sea, then he turns to the child for the point of them.
            case "quiet", "last_light" -> beat == 0 ? Gaze.SEA : Gaze.CHILD;
            case "leak", "leak_fixed", "water_rising" -> leak ? Gaze.LEAK : Gaze.CHILD;
            case "first_cast", "waiting", "approach", "bite", "hooked", "too_tight", "too_loose" -> line ? Gaze.FLOAT : Gaze.CHILD;
            default -> Gaze.CHILD;
        };
        if (state == FishingState.APPROACH || state == FishingState.BITE || state == FishingState.HOOKED) return Gaze.FLOAT;
        if (playing % 7f > 5.4f) return Gaze.CHILD; // a glance now and then
        if (leak) return Gaze.LEAK;
        return line ? Gaze.FLOAT : Gaze.SEA;
    }

    private void reset(GameSession session) {
        seen = session;
        used.clear();
        silence();
        lastState = session.fishing().state();
        lastOutcomes = session.fishing().outcomes();
        lastCatches = session.catchCount();
        lastLeaks = leaks(session);
        playing = quiet = slack = 0;
        started = rodTried = tight = loose = fed = dusk = rising = false;
    }

    private void nextBeat(float gap) {
        line = beats.isEmpty() ? "" : beats.poll();
        if (line.isEmpty()) { priority = -1; moment = ""; } else beat++;
        shown = -gap;
        length = Math.max(2.4f, Math.min(9f, 1.6f + line.length() * .065f));
    }

    /** The game font is plain ASCII: turn Word's curly quotes, dashes and accents into plain letters. */
    static String plain(String text) {
        String swapped = text.replace('\u2018', '\'').replace('\u2019', '\'').replace('\u201C', '"').replace('\u201D', '"')
            .replace('\u2013', '-').replace('\u2014', '-').replace("\u2026", "...").replace('\u00A0', ' ');
        return Normalizer.normalize(swapped, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^\\x20-\\x7E]", "").trim();
    }

    private void silence() { beats.clear(); line = ""; moment = ""; priority = -1; }
    private static int leaks(GameSession s) { return (int) s.hazards().stream().filter(h -> h.type() == Hazard.Type.LEAK).count(); }

    /** Every moment the father listens for; the script's other keys are speaker, card.* and later.*. */
    public static final java.util.Set<String> MOMENTS = java.util.Set.of("opening", "start", "first_cast", "weak_cast", "bad_aim",
        "waiting", "approach", "bite", "hooked", "too_tight", "too_loose", "missed_bite", "line_broke", "got_away",
        "nothing_bit", "first_catch", "catch", "all_caught", "leak", "leak_fixed", "water_rising", "quiet", "last_light", "day_end");
    java.util.Set<String> keys() { return script.stringPropertyNames(); }

    private static int rank(String moment) {
        return switch (moment) {
            case "opening", "start", "first_catch", "all_caught", "last_light", "day_end" -> 2;
            case "waiting", "approach" -> 0;
            default -> 1;
        };
    }
}
