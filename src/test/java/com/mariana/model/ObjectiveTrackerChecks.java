package com.mariana.model;

import java.lang.reflect.Method;

/** The objective tracker (#33): Morning, at sea and Ashore lines, and the Day 2-only bangka upgrades waypoint. */
public final class ObjectiveTrackerChecks {
    private ObjectiveTrackerChecks() {}

    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void verify() throws Exception {
        morning();
        atSea();
        strangeFish();
        dayTwoUpgrades();
        for (int day = 3; day <= 4; day++) laterDaysHideUpgrades(day);
        dayOneWalkHome();
        offScreenParts();
    }

    private static boolean has(ObjectiveTracker.Snapshot snapshot, String text) {
        return snapshot.objectives().stream().anyMatch(o -> o.text().equals(text));
    }

    private static ObjectiveTracker.Objective line(ObjectiveTracker.Snapshot snapshot, String text) {
        return snapshot.objectives().stream().filter(o -> o.text().equals(text)).findFirst()
            .orElseThrow(() -> new AssertionError("Missing tracker line: " + text + " in " + snapshot.objectives()));
    }

    private static void land(GameSession game, Fish.Species species, int count) throws ReflectiveOperationException {
        Method landCatch = GameSession.class.getDeclaredMethod("landCatch", Fish.class);
        landCatch.setAccessible(true);
        for (int i = 0; i < count; i++) landCatch.invoke(game, new Fish(9000 + game.catchCount(), species));
    }

    private static void morning() {
        GameSession game = GameSession.startStory(301, 2);
        check(game.wakeForMorning(), "Day 2 wakes into its Morning");
        var inside = AshoreDirector.toWorld(HousePlan.WAKE_X, HousePlan.WAKE_Z);
        var snapshot = ObjectiveTracker.of(game, inside, false);
        check(snapshot.part() == ObjectiveTracker.Part.MORNING && snapshot.heading().equals("Morning"), "Morning part");
        check(!line(snapshot, "Eat breakfast with Mama").done() && !line(snapshot, "Take Vincent's notebook").done(),
            "Required Morning Spots start open");
        check(!has(snapshot, "Look at Papa's bucket"), "Optional Morning Spots stay off the tracker");
        check(!has(snapshot, "Walk down to the bangka"), "The bangka waits for the required Spots");
        check(snapshot.waypoint() == null, "Mandatory objectives carry no world waypoint");

        StoryRunner story = game.story();
        while (story.kind() != null) story.advanceLine();
        for (var spot : game.morning().spots()) {
            if (!spot.required()) continue;
            story.fire(spot.trigger());
            while (story.kind() != null) story.advanceLine();
        }
        snapshot = ObjectiveTracker.of(game, inside, false);
        check(line(snapshot, "Eat breakfast with Mama").done() && line(snapshot, "Take Vincent's notebook").done(),
            "Used Spots tick off");
        check(!line(snapshot, "Walk down to the bangka").done() && snapshot.waypoint() == null,
            "Then the tracker points Carlo to the bangka, with no marker");

        GameSession first = GameSession.startStory(302, 1);
        first.wakeForMorning();
        StoryRunner firstStory = first.story();
        while (firstStory.kind() != null) firstStory.advanceLine();
        for (var spot : first.morning().spots()) {
            if (!spot.required()) continue;
            firstStory.fire(spot.trigger());
            while (firstStory.kind() != null) firstStory.advanceLine();
        }
        check(has(ObjectiveTracker.of(first, inside, false), "Meet Papa at the shore"), "Day 1 Carlo meets Papa at the shore");
    }

    private static void atSea() throws Exception {
        GameSession game = GameSession.startStory(303, 2);
        game.skipMorning();
        var snapshot = ObjectiveTracker.of(game, null, false);
        check(snapshot.part() == ObjectiveTracker.Part.AT_SEA && snapshot.heading().equals("At sea"), "At sea part");
        check(snapshot.objectives().get(0).text().equals("Family provision  0 g / 600 g") && !snapshot.objectives().get(0).done(),
            "The family provision leads the at sea tracker");
        check(has(snapshot, "Catch worth PHP 0   /   bills PHP 110"), "The bills show beside the catch's worth");
        check(!has(snapshot, "Head home when you're ready"), "No heading home before the goal");
        check(snapshot.waypoint() == null, "At sea has no waypoint");
        land(game, Fish.Species.SARDINE, 7);
        snapshot = ObjectiveTracker.of(game, null, false);
        check(line(snapshot, "Family provision  600 g / 600 g").done(), "The provision ticks off once covered");
        check(has(snapshot, "Head home when you're ready"), "Then the tracker says Carlo may head home");

        GameSession three = GameSession.startStory(304, 3);
        three.skipMorning();
        check(line(ObjectiveTracker.of(three, null, false), "Tuna for Vincent").optional(), "The Day 3 tuna stays optional");

        GameSession practice = new GameSession(305);
        practice.startPracticeDay(2);
        practice.startDay();
        var practiceSnapshot = ObjectiveTracker.of(practice, null, false);
        check(practiceSnapshot.part() == ObjectiveTracker.Part.AT_SEA && has(practiceSnapshot, "Family provision  0 g / 600 g"), "Practice keeps the family provision");

        GameSession endless = GameSession.startEndless(306, EndlessDifficulty.EASY);
        endless.startDay();
        var endlessSnapshot = ObjectiveTracker.of(endless, null, false);
        check(endlessSnapshot.objectives().size() == 1 && endlessSnapshot.objectives().get(0).status(), "Endless shows a status line only");
    }

    private static void strangeFish() throws Exception {
        GameSession four = GameSession.startStory(307, 4);
        four.skipMorning();
        land(four, Fish.Species.SARDINE, (four.need().foodGrams() + Fish.Species.SARDINE.typicalGrams() - 1) / Fish.Species.SARDINE.typicalGrams());
        var snapshot = ObjectiveTracker.of(four, null, false);
        check(!line(snapshot, "Catch the strange fish").done() && !has(snapshot, "Head home when you're ready"),
            "Day 4 waits for the fish without a name, as Finish Day does");
        land(four, Fish.Species.UNIDENTIFIED, 1);
        snapshot = ObjectiveTracker.of(four, null, false);
        check(line(snapshot, "Catch the strange fish").done() && has(snapshot, "Head home when you're ready"),
            "With the strange fish aboard Carlo may head home");
    }

    private static GameSession evening(long seed, int day) {
        GameSession game = GameSession.startStory(seed, day);
        game.skipMorning();
        check(game.forceFinishDay() && (game.phase() == GameSession.Phase.SHOP || game.awaitingShoreChoice()), "Day " + day + " ends");
        if (game.awaitingShoreChoice()) game.settle();
        check(game.phase() == GameSession.Phase.SHOP, "Day " + day + " settles");
        game.reachShore();
        check(game.ashore() != null, "Day " + day + " lands ashore");
        return game;
    }

    private static void dayTwoUpgrades() {
        GameSession game = evening(308, 2);
        var outside = VillageLayout.LANDING;
        var snapshot = ObjectiveTracker.of(game, outside, false);
        check(snapshot.part() == ObjectiveTracker.Part.ASHORE && snapshot.heading().equals("Ashore"), "Ashore part");
        check(has(snapshot, "Go home to your family") && !line(snapshot, "Sit down for dinner").done(), "Dinner still waits at home");
        var upgrades = line(snapshot, ObjectiveTracker.UPGRADES);
        check(upgrades.optional() && !upgrades.done(), "Day 2 lists the bangka upgrades as optional");
        check(snapshot.waypoint() != null && snapshot.waypoint().at().equals(VillageLayout.SHOP),
            "Day 2 marks the boathouse in the world");

        var inside = AshoreDirector.toWorld(HousePlan.WAKE_X, HousePlan.WAKE_Z);
        check(ObjectiveTracker.of(game, inside, false).waypoint() == null, "No marker indoors");
        var seen = ObjectiveTracker.of(game, outside, true);
        check(line(seen, ObjectiveTracker.UPGRADES).done() && seen.waypoint() == null,
            "Once the upgrades are open the entry ticks off and the marker goes");
    }

    private static void laterDaysHideUpgrades(int day) {
        GameSession game = evening(310 + day, day);
        var snapshot = ObjectiveTracker.of(game, VillageLayout.LANDING, false);
        check(snapshot.part() == ObjectiveTracker.Part.ASHORE && !snapshot.empty(), "Day " + day + " Ashore has objectives");
        check(!has(snapshot, ObjectiveTracker.UPGRADES) && snapshot.waypoint() == null,
            "Day " + day + " has no upgrades entry and no waypoint");
        check(!ObjectiveTracker.upgradesOffered(game), "Day " + day + " is past the Day 2 hint");
        if (day == 3) {
            check(has(snapshot, "Go home to the house with Vincent's banner"), "Day 3 outdoors points to the banner house");
            var inside = AshoreDirector.toWorld(HousePlan.WAKE_X, HousePlan.WAKE_Z);
            check(has(ObjectiveTracker.of(game, inside, false), "Get some sleep"), "Day 3 indoors the bed is next");
        }
        if (day == 4) check(has(snapshot, "Talk to Vincent") && has(snapshot, "Watch the news with Mama"), "Day 4 lists its evening Spots");
    }

    private static void dayOneWalkHome() {
        GameSession game = evening(320, 1);
        var snapshot = ObjectiveTracker.of(game, VillageLayout.LANDING, false);
        check(has(snapshot, "Walk home with Papa") && snapshot.waypoint() == null, "Day 1 walks home with Papa");
    }

    private static void offScreenParts() {
        check(ObjectiveTracker.of(null, null, false).empty(), "No session, no tracker");
        GameSession card = GameSession.startStory(321, 2);
        check(ObjectiveTracker.part(card) == null, "The morning card shows no tracker");
    }
}
