package com.mariana.model;

import com.mariana.ui.TimeSkipChecks;
import java.util.Properties;

/** Augustin's Day 1 script rules, the shipped script's spelling, and the time-skip timeline. */
public final class AugustinVoiceChecks {
    public static void verify() {
        plainText();
        lineRules();
        listensToTheSession();
        shippedScript();
        acting();
        TimeSkipChecks.verify();
    }

    private static void acting() {
        AugustinVoice dad = new AugustinVoice(script("bad_aim.1=Out there.", "quiet.1=Your Lolo built this. | Every board.",
            "catch.1=Maayo!", "first_catch.1=Hala! | I dropped mine. | Lolo laughed all the way home."));
        GameSession game = new GameSession(7);
        game.startDay();
        dad.update(.01f, game);
        check(dad.gaze() == AugustinVoice.Gaze.SEA, "Quiet and idle, he watches the sea");
        int before = dad.speeches(), acts = dad.acts();
        dad.say("bad_aim");
        dad.update(.01f, game);
        check(dad.speeches() == before + 1 && dad.moment().equals("bad_aim") && dad.acts() == acts + 1 && dad.act().equals("reject"),
            "A wave-off tip starts a new speech and waves it off");
        dad.update(2.5f / 14, game);
        dad.update(1 / 14f, game);
        dad.update(1.2f, game);
        check(dad.speaking(), "The subtitle stays on screen for its full beat");
        play(dad, game, 6);
        check(!dad.speaking() && dad.moment().isEmpty(), "Silence clears the moment");
        dad.say("quiet");
        dad.update(.01f, game);
        check(dad.gaze() == AugustinVoice.Gaze.SEA, "A story starts out at the sea");
        play(dad, game, 3.4f);
        check(dad.line().equals("Every board.") && dad.gaze() == AugustinVoice.Gaze.CHILD, "...and turns to the child for its point");
        play(dad, game, 6);

        dad.say("catch");
        play(dad, game, 4);
        acts = dad.acts();
        dad.say("catch");
        dad.update(.01f, game);
        check(!dad.speaking() && dad.acts() == acts + 1 && dad.act().equals("head-nod"), "Out of lines, he still reacts to a catch");
        play(dad, game, 4);
        dad.say("first_catch");
        dad.update(.01f, game);
        check(dad.act().equals("clapping"), "The first fish gets a round of applause");
        acts = dad.acts();
        play(dad, game, 3.4f);
        play(dad, game, 3.6f);
        check(dad.line().startsWith("Lolo laughed") && dad.acts() == acts, "The story beats of the first catch are told, not acted");

        AugustinVoice burst = new AugustinVoice(script("missed_bite.1=Too slow.", "hooked.1=Slowly."));
        burst.update(.01f, game);
        burst.say("missed_bite");
        burst.update(.2f, game);
        burst.say("hooked");
        burst.update(.2f, game);
        check(burst.act().equals("confused"), "A gesture is not cut off the moment it starts");
        burst.update(.9f, game);
        check(burst.act().equals("fishing-reel"), "...the newer one follows once it has had its second");
        AugustinVoice talking = new AugustinVoice(script("start.1=A long morning greeting.", "first_cast.1=Draw it back."));
        talking.update(.01f, game);
        talking.say("start");
        talking.say("first_cast");
        talking.update(.01f, game);
        int once = talking.acts();
        for (int i = 0; i < 30; i++) { talking.say("first_cast"); talking.update(.1f, game); }
        check(talking.acts() == once && talking.act().equals("fishing-cast"), "Waiting to speak a tip, he coaches with his hands once, not over and over");
                check(AugustinVoice.act("catch", 0, 0).equals("head-nod") && AugustinVoice.act("first_catch", 1, 3).equals("yes")
            && AugustinVoice.act("quiet", 1, 0).isEmpty(), "Acts by moment, line and beat");

        AugustinVoice resting = new AugustinVoice(script("start.1=Morning."));
        GameSession day = new GameSession(7);
        day.startDay();
        play(resting, day, 78);
        check(resting.acts() == 0, "After his greeting Dad keeps his hands still on a quiet day");
    }

    private static void plainText() {
        check(AugustinVoice.plain("\u201CAy\u201D \u2014 it\u2019s Se\u00F1or\u2026").equals("\"Ay\" - it's Senor..."), "Word punctuation and accents become plain text");
    }

    private static void lineRules() {
        AugustinVoice dad = new AugustinVoice(script("bite.1=Now! | Pull!", "bite.2=", "bite.3=He's on it!",
            "waiting.1=Wait.", "all_caught.1=Enough for dinner."));
        GameSession dawn = new GameSession(1);
        dad.update(.01f, dawn);
        check(dad.say("bite") && dad.line().equals("Now!") && dad.speaking(), "First beat shows at once");
        dad.say("waiting");
        check(dad.line().equals("Now!"), "A tip cannot be cut off by background talk");
        play(dad, dawn, 20);
        check(!dad.speaking(), "Speech ends after its beats");
        dad.say("bite");
        check(!dad.speaking(), "A blank line is a silent turn");
        dad.say("bite");
        check(dad.line().equals("He's on it!"), "Lines are used in order");
        dad.say("all_caught");
        check(dad.line().equals("Enough for dinner."), "A story moment interrupts a tip");
        play(dad, dawn, 20);
        check(dad.say("bite") && !dad.speaking(), "A used-up moment stays quiet");
    }

    private static void listensToTheSession() {
        AugustinVoice dad = new AugustinVoice(script("start.1=Morning.", "bad_aim.1=Not at the boat!", "opening.1=Wake up."));
        GameSession game = new GameSession(7);
        dad.update(.1f, game);
        game.startDay();
        dad.update(1f, game);
        check(!dad.speaking(), "Dad lets the picture fade in first");
        dad.update(1f, game);
        check(dad.line().equals("Morning."), "Dad greets the morning");
        play(dad, game, 10);
        check(game.beginCast(0, BoatDeck.SPAWN_Z, false), "Cast starts");
        game.tick(.3f, false);
        game.releaseCast(1, -.3f, 0, false);
        dad.update(.05f, game);
        check(dad.line().equals("Not at the boat!"), "A bad cast gets its own line");
        game.retryDay();
        dad.update(.05f, game);
        check(!dad.speaking() && dad.say("opening") && dad.line().equals("Wake up."), "Retrying Day 1 starts the script fresh");

        GameSession later = new GameSession(7);
        later.startPracticeDay(2);
        later.startDay();
        dad.update(5f, later);
        check(!dad.speaking(), "Dad only speaks on Day 1");
        GameSession practice = new GameSession(7);
        practice.startPracticeDay(1);
        practice.startDay();
        dad.update(5f, practice);
        check(!dad.speaking(), "Practice Day 1 stays a plain stage");
    }

    private static void shippedScript() {
        AugustinVoice dad = AugustinVoice.load();
        check(!dad.lines("later").isEmpty(), "Shipped script loads from the JAR resources");
        check(dad.lines("day_end").isEmpty() && dad.say("day_end") && !dad.speaking(),
            "The shipped Day 1 script has no farewell to play");
        for (String key : dad.keys()) {
            if (key.equals("scenes") || key.startsWith("scene.") || key.startsWith("day.")) continue;
            if (key.startsWith("morning.") || key.startsWith("spot.")) continue;
            String moment = key.contains(".") ? key.substring(0, key.lastIndexOf('.')) : key;
            boolean known = key.equals("speaker") || moment.equals("card") || moment.equals("later") || AugustinVoice.MOMENTS.contains(moment);
            check(known, "story/day1.properties: unknown moment '" + key + "' (spelling?)");
        }
    }

    private static void play(AugustinVoice dad, GameSession game, float seconds) {
        for (float t = 0; t < seconds; t += .1f) dad.update(.1f, game);
    }

    private static Properties script(String... lines) {
        Properties result = new Properties();
        for (String line : lines) {
            int split = line.indexOf('=');
            result.setProperty(line.substring(0, split), line.substring(split + 1));
        }
        return result;
    }

    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
