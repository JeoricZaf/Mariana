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
 * Also directs his body: where he looks, which acting clip a moment or beat plays, his mouth and his smile.
 */
public final class FatherVoice {
    private static final float GAP = .35f, QUIET_AFTER = 16f, SPEECH_RATE = 14f;
    /** A gesture may not be cut off before this; a newer one waits at most ACT_WAIT, then is dropped. */
    private static final float ACT_HOLD = 1f, ACT_WAIT = 1.5f, ACT_LONGEST = 3.3f, PLAYFUL_EVERY = 30f, WINK_EVERY = 45f;
    /** What his eyes and head follow. */
    public enum Gaze { CHILD, FLOAT, LEAK, SEA }
    private final Properties script;
    private final Map<String, Integer> used = new HashMap<>();
    private final ArrayDeque<String> beats = new ArrayDeque<>();
    private String line = "", moment = "", act = "", pending = "", blocked = "";
    private float shown, length, actAge = 99, pendingAge;
    private int priority = -1, speeches, beat, number, acts;
    private Gaze gaze = Gaze.CHILD;
    private boolean farewell, lean;

    private GameSession seen;
    private GameSession.Phase lastPhase;
    private FishingState lastState = FishingState.NONE;
    private int lastOutcomes, lastCatches, lastLeaks;
    private float playing, quiet, slack, playfulAt = -PLAYFUL_EVERY, winkAt = -WINK_EVERY / 2;
    private boolean started, rodTried, tight, loose, fed, dusk, rising, calm;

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
    /** Counts speeches started. */
    public int speeches() { return speeches; }
    public Gaze gaze() { return gaze; }
    /** The acting clip playing now (or last), how many have started, and seconds since this one began. */
    public String act() { return act; }
    public int acts() { return acts; }
    public float actTime() { return actAge; }
    /** The loop he settles back into between clips. */
    public String base() {
        if (farewell) return "shoulder-hold";
        return lean ? "lean" : "sit-idle";
    }
    /** 0..1 warmth in his face while he speaks happy lines (clips add their own on top). */
    public float smile() {
        if (!speaking() || actAge < ACT_LONGEST && TO_CHILD.contains(act)) return 0; // a laughing clip brings its own
        return switch (moment) {
            case "first_catch", "catch", "all_caught", "leak_fixed", "start" -> .7f;
            case "waiting" -> .3f;
            case "day_end" -> beat >= 2 ? .45f : .15f;
            default -> 0;
        };
    }
    /** 0..1: his hand is on the child's shoulder (the farewell). */
    public float touch() { return farewell && act.equals("shoulder") ? clamp((actAge - 1.15f) / .3f) : farewell ? 1 : 0; }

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

    /** Speaks this moment's next line. False only when a more important speech is playing. The body reacts either way. */
    public boolean say(String moment) {
        int rank = rank(moment);
        if (speaking() && rank < priority) {
            // Some moments are retried every frame until he can speak them: react once, not every frame.
            if (!moment.equals(blocked)) { blocked = moment; cue(act(moment, 0, 0)); }
            return false;
        }
        blocked = "";
        int next = used.getOrDefault(moment, 0) + 1;
        String text = script.getProperty(moment + "." + next);
        if (text == null) { cue(act(moment, 0, 0)); return true; }
        used.put(moment, next);
        if (text.isBlank()) { cue(act(moment, next, 0)); return true; }
        beats.clear();
        for (String beat : plain(text).split("\\|")) if (!beat.isBlank()) beats.add(beat.trim());
        priority = rank;
        this.moment = moment;
        number = next;
        speeches++;
        beat = -1;
        nextBeat(0);
        return true;
    }

    /** The child is hopping about: now and then that makes him chuckle. */
    public void playful() {
        if (calm && playing - playfulAt >= PLAYFUL_EVERY && !speaking()) { playfulAt = playing; cue("chuckle"); }
    }
    /** The child has been looking right at him: once in a while he winks back. */
    public void noticed() {
        if (calm && playing - winkAt >= WINK_EVERY && !speaking()) { winkAt = playing; cue("wink"); }
    }

    public void update(float dt, GameSession session) {
        GameSession.Phase phase = session.phase();
        if (session != seen || phase == GameSession.Phase.STORY && lastPhase != GameSession.Phase.STORY) reset(session);
        lastPhase = phase;
        gaze = Gaze.CHILD;
        lean = false;
        if (session.dayNumber() != 1 || session.practiceMode()) { silence(); return; }
        if (speaking()) { shown += dt; if (shown >= length) nextBeat(GAP); }
        acting(dt);
        if (phase == GameSession.Phase.PLAYING) {
            listen(dt, session);
            FishingState state = session.fishing().state();
            lean = state == FishingState.APPROACH || state == FishingState.BITE || state == FishingState.HOOKED;
            gaze = look(state);
        }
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
        calm = (state == FishingState.NONE || state == FishingState.WAITING) && s.hazards().isEmpty();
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
        if (actAge < 2.2f && TO_CHILD.contains(act)) return Gaze.CHILD; // a wink or a laugh is for the child
        if (playing % 7f > 5.4f) return Gaze.CHILD; // a glance now and then
        if (leak) return Gaze.LEAK;
        if (line) return Gaze.FLOAT;
        return Gaze.SEA;
    }

    // ---------------------------------------------------------------- acting
    /** The clip for a moment, its line number (0 = no line left, use the moment's default) and beat. */
    public static String act(String moment, int number, int beat) {
        String exact = ACTS.get(moment + "." + number + "." + beat);
        if (exact != null) return exact;
        if (beat > 0) return "";
        String byLine = ACTS.get(moment + "." + number);
        return byLine != null ? byLine : ACTS.getOrDefault(moment, "");
    }
    /** Every clip name this class can ask the body for (bases and reactions). */
    public static java.util.Set<String> clips() {
        java.util.Set<String> all = new java.util.TreeSet<>(ACTS.values());
        all.addAll(List.of("sit-idle", "lean", "shoulder-hold", "chuckle", "wink", "point-left"));
        return all;
    }

    /** Keys: moment, moment.line or moment.line.beat, matching the numbered lines in day1.properties. */
    private static final Map<String, String> ACTS = Map.ofEntries(
        Map.entry("first_cast", "cast"), Map.entry("weak_cast", "cast"), Map.entry("weak_cast.2", "point"),
        Map.entry("bad_aim", "point"), Map.entry("waiting", "nod"), Map.entry("waiting.2", "easy"), Map.entry("waiting.3", "easy"),
        Map.entry("approach", "shh"), Map.entry("bite", "point"),
        Map.entry("hooked", "reel"), Map.entry("hooked.1.1", "easy"), Map.entry("hooked.2", "easy"), Map.entry("hooked.3", "nod"),
        Map.entry("too_tight", "easy"), Map.entry("too_loose", "reel"),
        Map.entry("missed_bite", "shrug"), Map.entry("missed_bite.2", "chuckle"),
        Map.entry("line_broke", "aww"), Map.entry("line_broke.2", "tease"),
        Map.entry("got_away", "shrug"), Map.entry("got_away.2", "laugh"),
        Map.entry("nothing_bit", "point"),
        Map.entry("first_catch", "cheer"), Map.entry("first_catch.1.2", "laugh"), Map.entry("first_catch.1.3", "thumbs"),
        Map.entry("catch", "nod"), Map.entry("catch.1", "thumbs"), Map.entry("catch.3", "chuckle"), Map.entry("catch.4", "clap"),
        Map.entry("all_caught", "clap"), Map.entry("all_caught.1.1", "nod"),
        Map.entry("leak", "point"), Map.entry("leak.1.1", "knock"),
        Map.entry("leak_fixed", "nod"), Map.entry("leak_fixed.1", "bail"), Map.entry("water_rising", "bail"),
        Map.entry("quiet.5.1", "chuckle"),
        Map.entry("day_end.1.1", "shoulder"));

    private static final java.util.Set<String> TO_CHILD = java.util.Set.of("wink", "chuckle", "laugh", "thumbs", "clap", "cheer",
        "tease", "shrug", "nod");

    private void cue(String clip) { if (!clip.isEmpty()) { pending = clip; pendingAge = 0; } }

    /** Bursts (bite, hooked, too tight within a second) don't cut each other off: the newest waits for the hold. */
    private void acting(float dt) {
        actAge += dt;
        if (pending.isEmpty()) return;
        pendingAge += dt;
        if (actAge >= ACT_HOLD && !farewell) {
            act = pending; pending = ""; acts++; actAge = 0;
            farewell = act.equals("shoulder"); // holds through the fade
        } else if (pendingAge > ACT_WAIT && !pending.equals("shoulder")) pending = ""; // the goodbye always happens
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
        started = rodTried = tight = loose = fed = dusk = rising = calm = farewell = lean = false;
        act = pending = "";
        actAge = 99;
        playfulAt = -PLAYFUL_EVERY; winkAt = -WINK_EVERY / 2;
    }

    private void nextBeat(float gap) {
        line = beats.isEmpty() ? "" : beats.poll();
        shown = -gap;
        length = Math.max(2.4f, Math.min(9f, 1.6f + line.length() * .065f));
        if (line.isEmpty()) { priority = -1; moment = ""; return; }
        beat++;
        String clip = act(moment, number, beat);
        if (!(beat == 0 && clip.equals(act) && actAge < 6)) cue(clip); // already acted it out while waiting to speak
    }

    /** The game font is plain ASCII: turn Word's curly quotes, dashes and accents into plain letters. */
    static String plain(String text) {
        String swapped = text.replace('‘', '\'').replace('’', '\'').replace('“', '"').replace('”', '"')
            .replace('–', '-').replace('—', '-').replace("…", "...").replace(' ', ' ');
        return Normalizer.normalize(swapped, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^\\x20-\\x7E]", "").trim();
    }

    private void silence() { beats.clear(); line = ""; moment = ""; priority = -1; }
    private static int leaks(GameSession s) { return (int) s.hazards().stream().filter(h -> h.type() == Hazard.Type.LEAK).count(); }
    private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }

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
