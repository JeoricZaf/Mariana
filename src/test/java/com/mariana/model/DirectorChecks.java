package com.mariana.model;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** The Director builds, peaks and relieves; difficulty changes its rhythm; it stays out of Day 1 and scripted Day 5. */
public final class DirectorChecks {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void verify() throws Exception {
        profilesClimbWithTheDays();
        rhythmCyclesThroughPhases();
        stressStopsTheBuildUp();
        reliefWaitsForCalm();
        stressReadsTheBoat();
        blockedWaveRetries();
        sessionWiring();
    }

    private static void profilesClimbWithTheDays() {
        Director.Profile previous = null;
        for (int day = 2; day <= 5; day++) {
            Director.Profile p = Director.forDay(day);
            check(p.group() == day - 1, "Day " + day + " waves hold up to " + (day - 1) + " disasters");
            if (previous != null) {
                check(p.ceiling() > previous.ceiling(), "Day " + day + " has a higher stress ceiling");
                check(p.relief() < previous.relief(), "Day " + day + " has shorter relief");
                check(p.buildGap() < previous.buildGap(), "Day " + day + " builds faster");
            }
            previous = p;
        }
        check(Director.forDay(2).wavesPerBuild() == 1, "Day 2 sends one disaster at a time");
        try { Director.forDay(1); throw new AssertionError("Day 1 has no Director"); }
        catch (IllegalArgumentException expected) { }
        check(Director.forEndless(EndlessDifficulty.EASY).ceiling() < Director.forEndless(EndlessDifficulty.MEDIUM).ceiling()
            && Director.forEndless(EndlessDifficulty.MEDIUM).ceiling() < Director.forEndless(EndlessDifficulty.HARD).ceiling(),
            "Endless difficulty raises the ceiling");
    }

    private static void rhythmCyclesThroughPhases() {
        Director d = new Director(Director.forDay(3), 10f);
        List<String> events = new ArrayList<>();
        Director.Phase last = d.view().phase();
        events.add(last.name());
        for (int i = 0; i < 1200; i++) {
            int wave = d.update(.1f, Director.Reading.CALM, true);
            if (wave > 0) events.add("wave" + wave);
            if (d.view().phase() != last) { last = d.view().phase(); events.add(last.name()); }
        }
        String joined = String.join(" ", events);
        check(joined.startsWith("CALM BUILD_UP wave2 wave2 PEAK RELIEF BUILD_UP wave2 wave2 PEAK RELIEF"),
            "A calm sea cycles build-up, peak and relief: " + joined);
    }

    private static void stressStopsTheBuildUp() {
        Director d = new Director(Director.forDay(4), 0f);
        Director.Reading swamped = new Director.Reading(90, 40, 80, 3, 1, 0, 1, 5);
        int waves = 0;
        for (int i = 0; i < 50; i++) waves += d.update(.1f, swamped, true);
        check(waves == 0 && d.view().phase() == Director.Phase.PEAK, "Already at the ceiling: no new disasters, straight to the peak");
        // Standing damage (a battered hull, high heat) cannot hold the Director off forever.
        for (int i = 0; i < 2000 && waves == 0; i++) waves += d.update(.1f, swamped, true);
        check(waves > 0, "After sparing one build-up, the next one sends a wave anyway");
    }

    private static void reliefWaitsForCalm() {
        Director.Profile p = Director.forDay(3);
        Director d = new Director(p, 0f);
        Director.Reading busy = new Director.Reading(40, 80, 30, 1, 0, 0, 0, 3);
        check(Director.stressOf(busy) >= p.ceiling() * Director.CALM_SHARE, "Fixture stays above calm");
        float relief = 0;
        while (d.view().phase() != Director.Phase.RELIEF) d.update(.1f, busy, true);
        while (d.view().phase() == Director.Phase.RELIEF) { d.update(.1f, busy, true); relief += .1f; }
        check(relief > p.relief() * 2.2f && relief < p.relief() * 2.6f, "Unresolved trouble stretches relief, but not forever (" + relief + " s)");

        Director calm = new Director(p, 0f);
        while (calm.view().phase() != Director.Phase.RELIEF) calm.update(.1f, Director.Reading.CALM, true);
        float quiet = 0;
        while (calm.view().phase() == Director.Phase.RELIEF) { calm.update(.1f, Director.Reading.CALM, true); quiet += .1f; }
        check(Math.abs(quiet - p.relief()) < .25f, "A calm boat gets the plain relief time (" + quiet + " s)");
    }

    private static void stressReadsTheBoat() {
        check(Director.stressOf(Director.Reading.CALM) == 0f, "A dry, whole boat in the shade is calm");
        float leak = Director.stressOf(new Director.Reading(0, 100, 0, 1, 0, 0, 0, 0));
        float flooded = Director.stressOf(new Director.Reading(60, 100, 0, 1, 0, 0, 0, 0));
        float hot = Director.stressOf(new Director.Reading(0, 100, 90, 0, 0, 0, 0, 0));
        float shark = Director.stressOf(new Director.Reading(0, 100, 0, 0, 1, 0, 0, 0));
        check(leak > 0 && flooded > leak && hot > 0 && shark > 0, "Leaks, flooding, heat and sharks all add stress");
        Director d = new Director(Director.forDay(2), 999f);
        d.update(.1f, new Director.Reading(0, 100, 0, 0, 0, 0, 0, 6), true);
        d.update(.1f, new Director.Reading(0, 100, 0, 0, 0, 0, 0, 4), true);
        float afterLoss = d.view().stress();
        check(afterLoss > .15f, "Losing two fish adds stress");
        for (int i = 0; i < 20; i++) d.update(.1f, new Director.Reading(0, 100, 0, 0, 0, 0, 0, 4), true);
        check(d.view().stress() < afterLoss && d.view().stress() > afterLoss - .1f, "Stress fades slowly, not at once");
    }

    private static void blockedWaveRetries() {
        Director d = new Director(Director.forDay(3), 0f);
        d.update(.1f, Director.Reading.CALM, true);
        int blocked = 0;
        for (int i = 0; i < 30; i++) blocked += d.update(.1f, Director.Reading.CALM, false);
        check(blocked == 0, "No wave while the session cannot start one");
    }

    private static Field field(String name) throws Exception {
        Field f = GameSession.class.getDeclaredField(name); f.setAccessible(true); return f;
    }

    private static void sessionWiring() throws Exception {
        GameSession dayOne = new GameSession(5); dayOne.startPracticeDay(1); dayOne.startDay();
        check(dayOne.director() == null, "The Director stays out of Day 1");

        // Day 5: before the storm only the scripted leak at 68 s; the Director waits for the storm.
        for (int seed = 1; seed <= 20; seed++) {
            GameSession game = new GameSession(seed * 31L); game.startPracticeDay(5); game.startDay();
            var arrivals = new ArrayList<String>();
            var seen = new HashSet<Integer>();
            for (float t = 0; t < DayConfig.DAY_FIVE_STORM - .2f; t += .05f) {
                game.boat().pump(10f);
                game.tick(.05f, 0, 1.4f, true, game.balanceSide());
                for (var h : game.hazards()) if (seen.add(h.id())) arrivals.add(h.type().name());
                if (game.phase() != GameSession.Phase.PLAYING) break;
            }
            check(arrivals.equals(List.of("LEAK")), "Day 5 keeps its scripted pre-storm leak only: " + arrivals);
            check(game.director().phase() == Director.Phase.CALM, "The Director has not started before the storm");
        }

        // Days 2-5 and Endless: the Director runs, waves respect their group, and a dawn retry repeats them.
        for (int day = 2; day <= 5; day++) {
            for (int seed = 1; seed <= 12; seed++) {
                List<String> first = null;
                for (int run = 0; run < 2; run++) {
                    GameSession game = new GameSession(seed * 0x9E3779B97F4A7C15L); game.startPracticeDay(day); game.startDay();
                    var arrivals = playOut(game);
                    if (first == null) first = arrivals; else check(first.equals(arrivals), "The same seed repeats the Director's rhythm");
                    check(!arrivals.isEmpty(), "Day " + day + " still has disasters");
                }
            }
        }
        for (EndlessDifficulty difficulty : EndlessDifficulty.values()) {
            GameSession endless = GameSession.startEndless(77, difficulty);
            check(endless.director() != null && endless.director().ceiling() == Director.forEndless(difficulty).ceiling(),
                "Endless " + difficulty + " runs the Director");
            check(!playOut(endless).isEmpty(), "Endless " + difficulty + " still has disasters");
        }
    }

    /** Bails and braces like an attentive player, recording arrival times until sunset or failure. */
    private static List<String> playOut(GameSession game) {
        var arrivals = new ArrayList<String>();
        var seen = new HashSet<Integer>();
        int step = 0;
        while (game.phase() == GameSession.Phase.PLAYING && step < 3600) {
            game.boat().pump(10f);
            game.fisherman().heatStatus().cool(1f, true, game.boat().roof());
            for (var h : game.hazards())
                if (h.type() == Hazard.Type.LEAK) game.patchLeak(h.id(), .05f);
            game.tick(.05f, 0, 1.4f, true, game.balanceSide());
            for (var h : game.hazards()) if (seen.add(h.id())) arrivals.add(step + "/" + h.type());
            check(game.hazards().size() <= game.day().maxHazards(), "The active cap holds");
            step++;
        }
        return arrivals;
    }
}
