package com.mariana.model;

import java.util.Set;

import static com.mariana.model.HousePlan.*;

public final class StoryRunnerChecks {
    public static void ashoreOrder(int day, String... expected) {
        StoryRunner story = StoryRunner.load(day);
        story.fire("shore");
        var actual = new java.util.ArrayList<String>();
        while (story.kind() != null) {
            check(story.cutsceneActive(), "Day " + day + " shore film uses cutscene dialogue");
            String id = story.sceneId();
            actual.add(id);
            while (story.sceneId().equals(id)) story.advanceLine();
        }
        check(actual.equals(java.util.List.of(expected)), "Day " + day + " ashore order: " + actual);
        if (day != 3 && day != 5) {
            for (String id : actual) check(STAGING.containsKey(id), "Missing house staging for " + id);
        }
    }

    public static void housePlan() {
        check(Set.of(Room.values()).equals(Set.of(Room.LIVING, Room.DINING, Room.KITCHEN, Room.BEDROOM, Room.BATHROOM)),
            "The living, dining and kitchen areas share an open room; bedroom and CR have their own space");
        check(Set.of(Fixture.values()).containsAll(Set.of(Fixture.TABLE, Fixture.CHAIR_LEFT, Fixture.CHAIR_RIGHT,
            Fixture.CHAIR_BACK, Fixture.CHAIR_FRONT, Fixture.COUNTER, Fixture.GAS_STOVE, Fixture.SINK,
            Fixture.SHELVES, Fixture.BENCH, Fixture.TV_CABINET,
            Fixture.PARENTS_BED, Fixture.FLOOR_MATTRESS, Fixture.TOILET, Fixture.WATER_DRUM)), "Required furniture");
        for (Fixture item : Fixture.values()) {
            check(item.room.area.contains(item.x-item.width/2, item.z-item.depth/2)
                && item.room.area.contains(item.x+item.width/2, item.z+item.depth/2), item + " fits its room");
        }
        STAGING.forEach((shot, marks) -> {
            for (Mark mark : marks) {
                Room expected = switch (shot) {
                    case "weather-handoff", "evening-blackout" -> mark.person() == Person.MARIA ? Room.LIVING : Room.DINING;
                    case "arrive-home" -> mark.person() == Person.AUGUSTIN ? Room.LIVING : Room.DINING;
                    default -> Room.DINING;
                };
                check(mark.room() == expected, shot + " stages " + mark.person() + " in " + expected);
                for (int i = 0; i <= 20; i++) {
                    float x = mark.x(i/20f), z = mark.z(i/20f), radius = .22f * mark.size();
                    check(expected.area.contains(x, z), shot + " position for " + mark.person() + " stays in " + expected);
                    for (Wall wall : WALLS) {
                        var a = wall.area();
                        if (wall.base() < 1.55f * mark.size()) {
                            check(x+radius <= a.left() || x-radius >= a.right() || z+radius <= a.back()
                                || z-radius >= a.front(), shot + " gives " + mark.person() + " wall clearance");
                        }
                    }
                }
            }
        });
    }

    public static void houseEntry() {
        GameSession game = new GameSession(31);
        for (int day = 1; day < 3; day++) {
            game.startDay();
            check(game.finishDay() && game.beginNextDay(), "Reach Day 3");
        }
        game.startDay();
        game.finishDay();
        game.reachShore();
        VillageLayout.Point outside = new VillageLayout.Point(-18.1f, 16.25f);
        game.moveAshore(outside, 0, 0);
        check(game.dayNumber() == 3, "Standing outside leaves Day 3 running");
        game.moveAshore(new VillageLayout.Point(-18.1f, 17.05f), -.9f, 0);
        check(game.dayNumber() == 3, "Walking into a wall cannot end the day");
        game.moveAshore(outside, -.9f, 0);
        check(game.dayNumber() == 4 && game.phase() == GameSession.Phase.STORY,
            "Crossing the doorway starts Day 4");
    }

    public static void neighbours() {
        StoryRunner story = StoryRunner.load(3);
        story.fire("shore");
        check(story.kind() == null, "Landing leaves Carlo free to walk");
        for (String id : new String[]{"lina", "beto", "rosa"}) {
            story.fire("neighbour-" + id);
            int count = 0;
            while (story.kind() != null) {
                check(story.kind() == StoryRunner.Kind.MONOLOGUE, "Talking leaves Carlo free to move");
                check(story.line().contains("Vincent") || count > 0, "The neighbour talks about Vincent");
                story.advanceLine();
                count++;
            }
            check(count >= 1 && count <= 3, "A neighbour has one to three lines");
            story.fire("neighbour-" + id);
            check(story.kind() == null, "The greeting only plays once per visit");
        }
    }

    public static void tunaReaction() {
        StoryRunner story = StoryRunner.load(3);
        story.fire("neighbour-rosa-tuna", "neighbour-rosa");
        StringBuilder dialogue = new StringBuilder();
        while (story.kind() != null) {
            dialogue.append(story.line()).append(' ');
            story.advanceLine();
        }
        check(dialogue.toString().contains("tuna"), "Rosa reacts to the tuna Carlo brought home");
        story = StoryRunner.load(3);
        story.fire("neighbour-rosa");
        while (story.kind() != null) {
            check(!story.line().contains("tuna"), "Rosa only mentions tuna if Carlo lands one");
            story.advanceLine();
        }
    }

    public static void presentDayTatayReferences() throws java.io.IOException {
        var reference = java.util.regex.Pattern.compile("\\b(?:tatay|tay|augustin|father|dad)\\b",
            java.util.regex.Pattern.CASE_INSENSITIVE);
        var expected = java.util.Map.of(
            "day.story", "A year after Tatay's death, eighteen-year-old Carlo takes the bangka out from Barangay Trintsera. He brings along the notebook Vincent gave him.",
            "scene.dinner-news.line.1", "Maria | Come eat while it's hot. I fried the fish in Tatay's old pan.");
        for (int day = 2; day <= 5; day++) {
            var script = FatherVoice.loadScript(day);
            var references = new java.util.HashMap<String, String>();
            for (String key : script.stringPropertyNames()) {
                String value = script.getProperty(key);
                if (reference.matcher(value).find()) references.put(key, value);
            }
            check(references.equals(day == 2 ? expected : java.util.Map.of()),
                "Unexpected present-day Tatay references in Day " + day + ": " + references);
        }
    }

    public static void weatherBeforeRadio() throws java.io.IOException {
        GameSession game = new GameSession(31);
        game.startPracticeDay(5);
        game.startDay();
        check(game.weatherLabel().equals("Heavy rain"), "Day 5 HUD labels the weather Heavy rain");
        var stormName = java.util.regex.Pattern.compile("\\b(?:typhoon|mariana)\\b",
            java.util.regex.Pattern.CASE_INSENSITIVE);
        var script = FatherVoice.loadScript(5);
        for (String key : script.stringPropertyNames()) {
            if (key.startsWith("scene.radio-found.")) continue;
            check(!stormName.matcher(script.getProperty(key)).find(), "Day 5 script reveals the storm in " + key);
        }
        game.developerPreviewHazard(Hazard.Type.TYPHOON);
        for (String text : java.util.List.of(game.weatherLabel(), game.message(), game.day().forecast(),
            UpgradeId.ROOF.description())) {
            check(!stormName.matcher(text).find(), "Pre-radio text reveals the storm: " + text);
        }
        check(game.weatherLabel().equals("Heavy rain"), "The flood event keeps the same weather label");
    }

    public static void weatherHandoff() {
        var banned = java.util.regex.Pattern.compile("empty page|got away|typhoon|mariana", java.util.regex.Pattern.CASE_INSENSITIVE);
        StoryRunner story = StoryRunner.load(4);
        AshoreDirector film = story.land(4);
        int broadcasts = 0;
        boolean showsUnknownFish = false;
        String lastScene = "";
        while (film.filming()) {
            check(!banned.matcher(story.line()).find(), "Day 4 dialogue contains stale story text");
            if (film.shot().equals("brothers-catch-up") && story.line().contains("???")) showsUnknownFish = true;
            String screen = film.tvText().toLowerCase(java.util.Locale.ROOT);
            check(!screen.contains("typhoon") && !screen.contains("mariana"), "The on-screen text never reveals the storm");
            if (film.shot().equals("evening-blackout")) check(screen.isEmpty(), "The screen goes dark at the cut");
            if (story.speaker().equals("TV Anchor")) {
                String text = story.line().toLowerCase(java.util.Locale.ROOT);
                check(!text.contains("typhoon") && !text.contains("mariana"), "The TV never delivers the warning");
                check(story.sceneId().equals("weather-handoff"), "The TV speaks during the weather handoff");
                broadcasts++;
            }
            lastScene = story.sceneId();
            film.advance(1);
        }
        check(showsUnknownFish, "Carlo shows Vincent the unidentified fish");
        check(broadcasts > 0 && lastScene.equals("evening-blackout"), "The weather handoff is cut off by the outage");
    }

    public static void resumeShoreDialogue() throws java.io.IOException {
        GameSession game = new GameSession(31);
        game.startDay();
        check(game.finishDay() && game.beginNextDay(), "Reach Day 2");
        game.startDay();
        game.finishDay();
        game.reachShore();
        AshoreDirector film = game.ashore();
        while (film.shot().equals("dinner-news")) film.advance(.1f);
        var save = java.nio.file.Files.createTempFile("shore-story", ".properties");
        try {
            game.save(save);
            GameSession resumed = GameSession.load(save);
            resumed.reachShore();
            check(resumed.ashore().shot().equals("dinner-together"),
                "Resume the unfinished dinner scene without replaying Maria's first scene");
            resumed.ashore().advance(60f);
            resumed.save(save);
            resumed = GameSession.load(save);
            resumed.reachShore();
            check(!resumed.ashore().filming(), "Reaching shore again leaves completed dialogue finished");
        } finally {
            java.nio.file.Files.deleteIfExists(save);
        }
    }

    public static void verify() {
        StoryRunner story = StoryRunner.load(2);
        check(story.sceneId().isEmpty(), "The script waits for a trigger");
        story.fire("first-catch", "new-species");
        check(story.kind() == StoryRunner.Kind.MONOLOGUE && story.speaker().equals("Carlo")
            && !story.line().isEmpty() && !story.cutsceneActive(), "A first catch starts Carlo's monologue");
        String firstLine = story.line();
        story.fire("shore");
        story.fire("first-catch");
        check(story.line().equals(firstLine), "A later trigger queues behind the current line");
        story.advanceLine();
        check(!story.line().equals(firstLine) && story.speaker().equals("Carlo"), "Advancing reveals the next line");
        story.update(10f);
        check(story.cutsceneActive() && story.speaker().equals("Maria"), "Shore starts Maria's scene");
        while (story.cutsceneActive()) story.advanceLine();
        check(story.sceneId().isEmpty() && story.line().isEmpty(), "The repeated catch did not replay the scene");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
