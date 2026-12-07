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
 * Augustin on Day 1. Watches the session and speaks the line written for each moment.
 * Text lives in resources/story/day1.properties. Each moment's numbered lines are used once, in order,
 * so he teaches less as the child learns. A blank line is a silent turn; " | " splits one speech into beats.
 * Also directs his gaze and the acting clip for each moment.
 */
public final class AugustinVoice {
    private static final float GAP = .35f, QUIET_AFTER = 16f;
    /** A gesture may not be cut off before this; a newer one waits at most ACT_WAIT, then is dropped. */
    private static final float ACT_HOLD = 1f, ACT_WAIT = 1.5f, PLAYFUL_EVERY = 30f, WINK_EVERY = 45f;
    /** What his eyes and head follow. */
    public enum Gaze { CHILD, FLOAT, LEAK, SEA }
    private final Properties script;
    private final Map<String, Integer> used = new HashMap<>();
    private final ArrayDeque<String> beats = new ArrayDeque<>();
    private String line = "", moment = "", act = "", pending = "", blocked = "";
    private float shown, length, actAge = 99, pendingAge;
    private int priority = -1, speeches, beat, number, acts, winks;
    private Gaze gaze = Gaze.CHILD;
    private VoiceBlips.Typing typing = VoiceBlips.Typing.NONE;

    private GameSession seen;
    private GameSession.Phase lastPhase;
    private FishingState lastState = FishingState.NONE;
    private int lastOutcomes, lastCatches, lastLeaks;
    private float playing, quiet, slack, playfulAt = -PLAYFUL_EVERY, winkAt = -WINK_EVERY / 2;
    private boolean started, rodTried, tight, loose, fed, dusk, rising, calm;

    public AugustinVoice(Properties script) { this.script = script; }

    public static AugustinVoice load() {
        try {
            return new AugustinVoice(loadScript(1));
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Day 1 script unreadable; Augustin stays silent: " + e.getMessage());
            return new AugustinVoice(new Properties());
        }
    }

    static Properties loadScript(int day) throws IOException {
        String path = "/story/day" + day + ".properties";
        Properties script = new Properties();
        try (InputStream in = AugustinVoice.class.getResourceAsStream(path)) {
            if (in == null) throw new IOException("Missing " + path);
            script.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return script;
    }

    static String required(Properties script, String key) {
        String value = script.getProperty(key, "").trim();
        if (value.isEmpty()) throw new IllegalArgumentException("Missing " + key);
        return value;
    }

    public String speaker() { return text("speaker", "Dad"); }
    /** The beat on screen now; empty between beats. */
    public String line() { return shown < 0 ? "" : line; }
    public boolean speaking() { return !line.isEmpty(); }
    /** The beat's typing and voice blips, and seconds since it began typing. */
    public VoiceBlips.Typing typing() { return typing; }
    public float lineAge() { return Math.max(0, shown); }
    /** The moment of the speech in progress, or "" when he is quiet. */
    public String moment() { return moment; }
    /** Counts speeches started. */
    public int speeches() { return speeches; }
    public Gaze gaze() { return gaze; }
    /** The acting clip playing now (or last), how many have started, and seconds since this one began. */
    public String act() { return act; }
    public int acts() { return acts; }
    public float actTime() { return actAge; }
    /** Counts the winks he has given the child. */
    public int winks() { return winks; }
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

    /** The child is hopping about: now and then that makes him nod along. */
    public void playful() {
        if (calm && playing - playfulAt >= PLAYFUL_EVERY && !speaking()) { playfulAt = playing; cue(NOD); }
    }
    /** The child has been looking right at him: once in a while he winks back. */
    public void noticed() {
        if (calm && playing - winkAt >= WINK_EVERY && !speaking()) { winkAt = playing; winks++; }
    }

    public void update(float dt, GameSession session) {
        GameSession.Phase phase = session.phase();
        if (session != seen || phase == GameSession.Phase.STORY && lastPhase != GameSession.Phase.STORY) reset(session);
        lastPhase = phase;
        gaze = Gaze.CHILD;
        if (session.dayNumber() != 1 || session.practiceMode()) { silence(); return; }
        if (speaking()) { shown += dt; if (shown >= length) nextBeat(GAP); }
        acting(dt);
        if (phase == GameSession.Phase.PLAYING) {
            listen(dt, session);
            gaze = look(session.fishing().state());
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
        if (actAge < 2.2f && TO_CHILD.contains(act)) return Gaze.CHILD; // a nod or a clap is for the child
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
    /** Every clip name this class can ask the body for. */
    public static java.util.Set<String> clips() {
        java.util.Set<String> all = new java.util.TreeSet<>(ACTS.values());
        all.add(NOD);
        all.remove("");
        return all;
    }

    private static final String NOD = "head-nod", EASY = "reject", SHRUG = "confused", CLAP = "clapping",
        THUMBS = "yes", CAST = "fishing-cast", REEL = "fishing-reel";
    /** Keys: moment, moment.line or moment.line.beat, matching the numbered lines in day1.properties. */
    private static final Map<String, String> ACTS = Map.ofEntries(
        Map.entry("first_cast", CAST), Map.entry("weak_cast", CAST), Map.entry("weak_cast.2", ""),
        Map.entry("bad_aim", EASY), Map.entry("bad_aim.2", ""), Map.entry("waiting", NOD), Map.entry("waiting.2", ""),
        Map.entry("waiting.3", EASY), Map.entry("approach", EASY),
        Map.entry("hooked", REEL), Map.entry("hooked.1.1", EASY), Map.entry("hooked.2", EASY), Map.entry("hooked.3", NOD),
        Map.entry("too_tight", EASY), Map.entry("too_loose", REEL),
        Map.entry("missed_bite", SHRUG), Map.entry("missed_bite.2", NOD),
        Map.entry("line_broke", SHRUG), Map.entry("line_broke.2", ""),
        Map.entry("got_away", SHRUG), Map.entry("got_away.2", ""),
        Map.entry("first_catch", CLAP), Map.entry("first_catch.1.3", THUMBS),
        Map.entry("catch", NOD), Map.entry("catch.1", THUMBS), Map.entry("catch.3", NOD), Map.entry("catch.4", CLAP),
        Map.entry("all_caught", CLAP), Map.entry("all_caught.1.1", NOD),
        Map.entry("leak_fixed", NOD));

    private static final java.util.Set<String> TO_CHILD = java.util.Set.of(NOD, CLAP, THUMBS, SHRUG);

    private void cue(String clip) { if (!clip.isEmpty()) { pending = clip; pendingAge = 0; } }

    /** Bursts (bite, hooked, too tight within a second) don't cut each other off: the newest waits for the hold. */
    private void acting(float dt) {
        actAge += dt;
        if (pending.isEmpty()) return;
        pendingAge += dt;
        if (actAge >= ACT_HOLD) {
            act = pending; pending = ""; acts++; actAge = 0;
        } else if (pendingAge > ACT_WAIT) pending = "";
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
        started = rodTried = tight = loose = fed = dusk = rising = calm = false;
        act = pending = "";
        actAge = 99;
        playfulAt = -PLAYFUL_EVERY; winkAt = -WINK_EVERY / 2;
    }

    private void nextBeat(float gap) {
        line = beats.isEmpty() ? "" : beats.poll();
        shown = -gap;
        typing = VoiceBlips.type(speaker(), 1, line);
        length = VoiceBlips.seconds(Math.max(2.4f, Math.min(9f, 1.6f + line.length() * .065f)), typing);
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

    /** Every moment Augustin listens for; the script's other keys are speaker, card.* and later.*. */
    public static final java.util.Set<String> MOMENTS = java.util.Set.of("opening", "start", "first_cast", "weak_cast", "bad_aim",
        "waiting", "approach", "bite", "hooked", "too_tight", "too_loose", "missed_bite", "line_broke", "got_away",
        "nothing_bit", "first_catch", "catch", "all_caught", "leak", "leak_fixed", "water_rising", "quiet", "last_light");
    java.util.Set<String> keys() { return script.stringPropertyNames(); }

    private static int rank(String moment) {
        return switch (moment) {
            case "opening", "start", "first_catch", "all_caught", "last_light" -> 2;
            case "waiting", "approach" -> 0;
            default -> 1;
        };
    }
}
