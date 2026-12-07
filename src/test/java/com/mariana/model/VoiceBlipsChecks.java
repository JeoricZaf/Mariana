package com.mariana.model;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import com.mariana.model.VoiceBlips.Typing;
import com.mariana.model.VoiceBlips.Voice;

final class VoiceBlipsChecks {
    private VoiceBlipsChecks() {}

    /** Every scene speaker and Papa map to a voice, and every voice's samples are in the game's assets. */
    static void everySpeakerVoiced() throws Exception {
        for (int day = 1; day <= 5; day++) {
            Properties script = AugustinVoice.loadScript(day);
            for (String key : script.stringPropertyNames()) {
                if (!key.matches("scene\\.[a-z0-9-]+\\.line\\.\\d+")) continue;
                String speaker = AugustinVoice.plain(script.getProperty(key).split("\\|", 2)[0]);
                check(VoiceBlips.voice(speaker, day) != null, "Day " + day + " speaker has no voice: " + speaker);
            }
        }
        check(VoiceBlips.voice(AugustinVoice.load().speaker(), 1) == Voice.PAPA, "Papa at sea uses his own voice");
        for (Voice voice : Voice.values())
            for (int variant = 0; variant < VoiceBlips.VARIANTS; variant++) {
                Path sample = Path.of("src/main/resources/assets", voice.sample(variant) + ".wav");
                check(Files.isRegularFile(sample) && Files.size(sample) > 1000, "Missing voice blip sample " + sample);
            }
    }

    static void typingRules() {
        String text = "Hello there, Carlo... Ready?";
        Typing typing = new Typing(text, Voice.CARLO);
        check(typing.shown(-1) == 0 && typing.shown(0) == 1 && typing.shown(typing.duration()) == text.length(),
            "A line starts on its first letter and ends fully typed");
        for (float age = 0, last = 0; age < typing.duration(); age += .01f) {
            check(typing.shown(age) >= last, "Typing never takes letters back");
            last = typing.shown(age);
        }
        // Every second letter of a phrase blips; a pause opens the next phrase on a blip.
        int letters = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') check(!typing.blips(i), "Spaces never blip");
            else if (!Character.isLetter(c)) {
                check(!typing.blips(i), "Punctuation never blips: " + c);
                if (c == ',' || c == '.' && i + 1 < text.length() && text.charAt(i + 1) == ' ') letters = 0;
            } else check(typing.blips(i) == (letters++ % 2 == 0), "Blip on every second letter at " + i);
        }
        float letter = 1 / Voice.CARLO.rate;
        float comma = gapAfter(typing, text, ","), ellipsis = gapAfter(typing, text, "...");
        float word = typing.appearsAt(text.indexOf("there")) - typing.appearsAt(text.indexOf("there") - 1);
        check(word < letter, "Spaces are skipped quickly");
        check(comma > 3 * letter && ellipsis > comma, "Commas pause, ellipses pause longer");

        Typing longLine = new Typing("Signal No. 4 is now in effect for Sogod, Bontoc, and Barangay Trintsera, "
            + "and every bangka should stay ashore until the wind drops.", Voice.REPORTER);
        String previous = "";
        int blips = 0;
        for (int i = 0; i < longLine.text().length(); i++) {
            if (!longLine.blips(i)) continue;
            blips++;
            check(!longLine.sample(i).equals(previous), "Consecutive blips switch samples");
            check(longLine.pitch(i) > .9f && longLine.pitch(i) < 1.1f, "Pitch stays a slight shift");
            previous = longLine.sample(i);
        }
        check(blips > 30, "A long line keeps blipping");
        Typing again = new Typing(longLine.text(), Voice.REPORTER);
        for (int i = 0; i < longLine.text().length(); i++)
            check(again.blips(i) == longLine.blips(i) && (!again.blips(i) || again.sample(i).equals(longLine.sample(i))
                && again.pitch(i) == longLine.pitch(i)), "The same line always sounds the same");

        check(typing.lastBlip(0, 5) == 4 && typing.lastBlip(5, 6) == -1, "One blip per frame: the latest one revealed");
        Typing silent = new Typing("Who is this?", null);
        check(silent.duration() > 0 && silent.lastBlip(0, silent.text().length()) == -1, "A voiceless name still types");
        check(Typing.NONE.duration() == 0 && Typing.NONE.shown(1) == 0, "No line has nothing to type");
    }

    private static float gapAfter(Typing typing, String text, String mark) {
        int end = text.indexOf(mark) + mark.length() - 1;
        return typing.appearsAt(end + 1) - typing.appearsAt(end);
    }

    static void cadence() {
        check(VoiceBlips.voice("Vincent", 1) == Voice.VINCENT_CHILD && VoiceBlips.voice("Vincent", 4) == Voice.VINCENT,
            "Vincent is a small boy on Day 1 and a young man later");
        check(VoiceBlips.voice("Carlo", 1) == Voice.CARLO_CHILD && VoiceBlips.voice("Carlo", 2) == Voice.CARLO,
            "Carlo is 8 on Day 1 and 24 from Day 2");
        check(VoiceBlips.voice("Maria", 1) == Voice.MARIA_YOUNG && VoiceBlips.voice("Maria", 5) == Voice.MARIA,
            "Maria ages sixteen years after Day 1");
        String text = "Early today, Carlo. Chasing something special?";
        float child = new Typing(text, Voice.VINCENT_CHILD).duration(), lina = new Typing(text, Voice.LINA).duration();
        float carlo = new Typing(text, Voice.CARLO).duration(), papa = new Typing(text, Voice.PAPA).duration();
        float beto = new Typing(text, Voice.BETO).duration();
        check(child < lina && lina < carlo && carlo < papa && papa < beto, "Rapid-fire Vincent to slow Beto");
    }

    /** Every director keeps a line up until it has typed out, then holds it to be read. */
    static void linesOutlastTyping() {
        StoryRunner village = StoryRunner.load(3);
        village.land(3);
        village.fire("neighbour-beto");
        String line = village.line();
        Typing typing = village.typing();
        check(typing.voice() == Voice.BETO, "Beto speaks in his own voice");
        village.update(typing.duration() + VoiceBlips.HOLD - .05f);
        check(village.line().equals(line), "Slow Beto's Monologue line waits for his typing and a reading hold");

        StoryRunner radio = StoryRunner.load(5);
        radio.fire("radio-found");
        EndingDirector good = new EndingDirector(GameSession.Ending.GOOD, radio);
        List<String> heard = new ArrayList<>();
        while (good.beat() == EndingDirector.Beat.REPORT) {
            check(good.duration() >= radio.typing().duration() + VoiceBlips.HOLD - 1e-4f, "Report line outlasts its typing: " + radio.line());
            heard.add(radio.speaker());
            good.advance(good.duration() + .001f);
        }
        check(heard.contains("Weather Reporter"), "The radio report is heard");

        StoryRunner storm = StoryRunner.load(5);
        storm.fire("bad-ending");
        EndingDirector bad = new EndingDirector(GameSession.Ending.BAD, storm);
        int spoken = 0;
        while (bad.beat() != EndingDirector.Beat.END) {
            EndingDirector.Beat beat = bad.beat();
            if (beat == EndingDirector.Beat.ENGINE_FAIL || beat == EndingDirector.Beat.PRAYER) {
                check(bad.duration() >= storm.typing().duration() + VoiceBlips.HOLD, "The " + beat + " line types out in its beat");
                spoken++;
            }
            bad.advance(bad.duration() + .001f);
        }
        check(spoken == 2, "Both bad-ending lines are heard");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
