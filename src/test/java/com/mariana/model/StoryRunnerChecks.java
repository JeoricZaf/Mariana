package com.mariana.model;

import java.util.ArrayDeque;
import java.util.Set;

import static com.mariana.model.HousePlan.*;

public final class StoryRunnerChecks {
    /** Day 1 films on landing; later days film only when Carlo uses each house spot in order. */
    public static void ashoreOrder(int day, String... expected) {
        StoryRunner story = StoryRunner.load(day);
        AshoreDirector home = story.land(day);
        var actual = new java.util.ArrayList<String>();
        check(day == 1 || story.kind() == null, "Day " + day + " landing leaves Carlo free to walk");
        for (int i = -1; i < home.spots().size(); i++) {
            if (i >= 0) {
                var spot = home.spots().get(i);
                if (home.openingShot(spot).isEmpty()) continue;
                check(!home.bedReady(), "Bed waits for " + spot.id());
                check(home.use(spot), "Carlo can use " + spot.id());
            }
            while (story.kind() != null) {
                check(story.cutsceneActive(), "Day " + day + " house film uses cutscene dialogue");
                String id = story.sceneId();
                actual.add(id);
                while (story.sceneId().equals(id)) story.advanceLine();
            }
        }
        check(home.bedReady(), "Day " + day + " bed opens after the house scenes");
        check(actual.equals(java.util.List.of(expected)), "Day " + day + " ashore order: " + actual);
        if (day != 3 && day != 5) {
            for (String id : actual) check(STAGING.containsKey(id), "Missing house staging for " + id);
        }
    }

    static void npcCues() {
        AshoreDirector home = StoryRunner.load(1).land(1);
        check(home.houseCast().cake() == NpcStaging.Cake.HELD, "Maria is holding the cake on arrival");
        check(pose(home, NpcStaging.Cast.AUGUSTIN).move() == NpcStaging.Move.WALK, "Augustin enters on foot");
        check(pose(home, NpcStaging.Cast.VINCENT).size() == .60f, "Day 1 keeps kid Vincent's scale");
        while (home.shot().equals("arrive-home")) home.advance(home.lineDuration() - home.lineTime() + .001f);
        home.advance(1.69f);
        check(pose(home, NpcStaging.Cast.AUGUSTIN).move() == NpcStaging.Move.SIT_DOWN, "Augustin sits at his timed mark");
        check(pose(home, NpcStaging.Cast.MARIA).move() == NpcStaging.Move.CARRY, "Maria takes the cake to the table");
        home.advance(.30f);
        check(pose(home, NpcStaging.Cast.MARIA).move() == NpcStaging.Move.PLACE
            && home.houseCast().cake() == NpcStaging.Cake.HELD, "Maria reaches while holding the cake");
        home.advance(.50f);
        check(home.houseCast().cake() == NpcStaging.Cake.ON_TABLE, "Maria releases the cake");

        AshoreDirector village = StoryRunner.load(3).land(3);
        var neighbour = village.neighbours().get(0);
        check(village.talk(neighbour.position(), false), "A neighbour greets Carlo");
        var talking = village.villageCast().stream().filter(person -> person.move() == NpcStaging.Move.TALK).toList();
        check(talking.size() == 1 && talking.get(0).id().equals(neighbour.id())
                && talking.get(0).look() == NpcStaging.Look.CARLO,
            "Only the active neighbour speaks and looks at Carlo");

        AshoreDirector evening = StoryRunner.load(4).land(4);
        check(evening.use(evening.spots().get(0)), "Carlo starts the brothers' scene");
        check(pose(evening, NpcStaging.Cast.VINCENT).size() == 1.09f, "Adult Vincent keeps his scale");
        evening.advance(evening.lineDuration() + .1f);
        check(pose(evening, NpcStaging.Cast.VINCENT).look() == NpcStaging.Look.NOTEBOOK, "Vincent looks down at the sketch");
        while (evening.lineIndex() < 3) evening.advance(evening.lineDuration() - evening.lineTime() + .001f);
        evening.advance(1.35f);
        check(pose(evening, NpcStaging.Cast.VINCENT).move() == NpcStaging.Move.TURN
            && pose(evening, NpcStaging.Cast.VINCENT).look() == NpcStaging.Look.TELEVISION, "Vincent turns to the TV");
    }

    private static NpcStaging.Pose pose(AshoreDirector home, NpcStaging.Cast cast) {
        return home.houseCast().people().stream().filter(person -> person.cast() == cast).findFirst().orElseThrow();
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
        check(open(NEWS_APPROACH_X, NEWS_SEAT_Z), "Carlo can walk to the bench before sitting");
        check(Fixture.BENCH.contains(NEWS_SEAT_X, .43f, NEWS_SEAT_Z), "Carlo's seated mark is over the bench");
        for (String shot : java.util.List.of("weather-handoff", "evening-blackout")) {
            var maria = STAGING.get(shot).stream().filter(mark -> mark.person() == Person.MARIA).findFirst().orElseThrow();
            var vincent = STAGING.get(shot).stream().filter(mark -> mark.person() == Person.VINCENT).findFirst().orElseThrow();
            check(maria.seated() && Fixture.BENCH.contains(maria.x(), .43f, maria.z())
                && Math.abs(maria.z()-NEWS_SEAT_Z) > .60f && !vincent.seated(), "Nanay and Carlo share the bench while Vincent stands");
        }
        STAGING.forEach((shot, marks) -> {
            for (Mark mark : marks) {
                Room expected = switch (shot) {
                    case "weather-handoff", "evening-blackout" -> mark.person() == Person.MARIA ? Room.LIVING : Room.DINING;
                    case "arrive-home" -> switch (mark.person()) {
                        case AUGUSTIN -> Room.LIVING;
                        case MARIA -> Room.KITCHEN;
                        case VINCENT -> Room.DINING;
                    };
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

    public static void houseWalk() throws java.io.IOException {
        // Reachability on a 10 cm grid with the real collision: bed -> bedroom door -> front door -> moored boat.
        float x0 = -30, z0 = -10, cell = .1f;
        int nx = 300, nz = 360;
        boolean[][] seen = new boolean[nx][nz];
        var wake = AshoreDirector.toWorld(WAKE_X, WAKE_Z);
        var open = new ArrayDeque<int[]>();
        int sx = Math.round((wake.x() - x0) / cell), sz = Math.round((wake.z() - z0) / cell);
        check(free(x0 + sx * cell, z0 + sz * cell), "Carlo wakes on open floor");
        seen[sx][sz] = true;
        open.add(new int[]{sx, sz});
        while (!open.isEmpty()) {
            int[] c = open.poll();
            for (int[] d : new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
                int x = c[0] + d[0], z = c[1] + d[1];
                if (x < 0 || z < 0 || x >= nx || z >= nz || seen[x][z] || !free(x0 + x * cell, z0 + z * cell)) continue;
                seen[x][z] = true;
                open.add(new int[]{x, z});
            }
        }
        java.util.function.Predicate<VillageLayout.Point> reached = p ->
            seen[Math.round((p.x() - x0) / cell)][Math.round((p.z() - z0) / cell)];
        check(reached.test(AshoreDirector.toWorld(0, FRONT + .4f)), "Carlo can walk out the front door");
        check(reached.test(VillageLayout.LANDING), "Carlo can walk from his bed to the moored boat");
        var table = AshoreDirector.toWorld(Fixture.TABLE.x, Fixture.TABLE.z);
        check(!free(table.x(), table.z()), "The table blocks Carlo");
        var wall = AshoreDirector.toWorld(RIGHT, 0);
        check(!free(wall.x(), wall.z()), "Walls block Carlo");
        for (int day : new int[]{2, 4}) {
            for (var spot : StoryRunner.load(day).land(day).spots())
                check(reached.test(spot.world()), "Day " + day + " spot " + spot.id() + " is reachable");
        }

        // Morning walks don't end the day; the bed is the only way to tomorrow, after tonight's house scenes.
        GameSession game = new GameSession(31);
        game.startDay();
        check(game.finishDay() && game.beginNextDay(), "Reach Day 2");
        var moved = game.moveAshore(wake, 0, 2);
        check(game.dayNumber() == 2 && game.phase() == GameSession.Phase.STORY && !moved.equals(wake),
            "Carlo walks the house in the morning");
        game.startDay();
        game.finishDay();
        game.reachShore();
        AshoreDirector home = game.ashore();
        check(!home.filming() && home.resume().equals(VillageLayout.LANDING), "Stepping ashore stands Carlo beside the boat");
        check(!game.sleep(wake), "Bed waits for dinner");
        var dinner = home.spots().get(0);
        check(home.nearbySpot(VillageLayout.LANDING) == null, "House spots need Carlo nearby");
        check(home.nearbySpot(dinner.world()) == dinner && home.openingShot(dinner).equals("dinner-news"),
            "Sitting down for dinner opens on the pan");
        var picture = home.spots().get(1);
        var outsidePicture = AshoreDirector.toWorld(1.70f, .45f);
        check(free(outsidePicture.x(), outsidePicture.z()) && outsidePicture.near(picture.world(), AshoreDirector.SPOT_REACH),
            "The yard beside the family picture is walkable and within reach");
        check(home.nearbySpot(outsidePicture) == null, "The family picture cannot be inspected through the wall");
        check(home.nearbySpot(picture.world()) == picture && home.openingShot(picture).isEmpty(), "The picture is a lore prop");
        check(home.idleShot().equals("dinner-news"), "Maria waits on her dinner mark before the scene");
        check(home.use(dinner) && home.filming() && home.nearbySpot(dinner.world()) == null, "Dinner starts on interact");
        while (home.shot().equals("dinner-news")) home.advance(.1f);
        var save = java.nio.file.Files.createTempFile("house-walk", ".properties");
        try {
            game.save(save);
            GameSession resumed = GameSession.load(save);
            resumed.reachShore();
            var again = resumed.ashore();
            check(!again.filming() && again.resume().equals(dinner.world()), "Reload resumes at the finished scene's spot");
            check(again.nearbySpot(dinner.world()) != null && again.openingShot(dinner).equals("dinner-together"),
                "The unfinished dinner scene is still offered");
            check(again.use(dinner) && again.shot().equals("dinner-together"), "Finished scenes do not replay");
            again.advance(60f);
            check(!resumed.sleep(VillageLayout.LANDING), "Bed needs Carlo beside it");
            check(again.bedReady() && again.idleShot().equals("dinner-together"), "Bed opens after dinner");
            check(again.use(picture) && resumed.story().line().equals("Rest in peace, pa."), "The picture prompts the line");
            check(!resumed.sleep(wake), "Bed waits for the spoken line");
            resumed.story().update(10f);
            var hallway = AshoreDirector.toWorld(.8f, WAKE_Z);
            check(free(hallway.x(), hallway.z()) && hallway.near(wake, AshoreDirector.BED_REACH),
                "The hallway beside the bedroom is walkable and within reach");
            check(!AshoreDirector.nearBed(hallway) && !resumed.sleep(hallway),
                "The bedroom wall blocks the sleep prompt and action");
            check(resumed.sleep(wake) && resumed.dayNumber() == 3 && resumed.phase() == GameSession.Phase.STORY,
                "Sleeping starts the next morning");
        } finally {
            java.nio.file.Files.deleteIfExists(save);
        }

        // Day 4: Vincent first, then the TV; the blackout keeps the lights out afterwards.
        StoryRunner four = StoryRunner.load(4);
        AshoreDirector evening = four.land(4);
        var vincent = evening.spots().get(0);
        var outsideVincent = AshoreDirector.toWorld(-1.95f, .05f);
        check(free(outsideVincent.x(), outsideVincent.z()) && outsideVincent.near(vincent.world(), AshoreDirector.SPOT_REACH),
            "The yard beside Vincent is walkable and within reach");
        check(evening.nearbySpot(outsideVincent) == null, "Vincent cannot be reached through the wall");
        var tv = evening.spots().get(1);
        check(evening.nearbySpot(tv.world()) == null, "The TV waits for the brothers' talk");
        evening.use(vincent);
        evening.advance(60f);
        check(evening.nearbySpot(tv.world()) == tv && evening.idleShot().equals("weather-handoff"), "Then the TV unlocks");
        check(evening.houseShots().equals(java.util.List.of("brothers-catch-up", "weather-handoff", "evening-blackout")),
            "Day 4 stages the whole evening's cast");
        evening.use(tv);
        evening.advance(60f);
        check(evening.powerOut() && evening.bedReady(), "The blackout lasts until bed");
    }

    private static boolean free(float x, float z) {
        return VillageLayout.walkable(x, z) && AshoreDirector.allowsWalking(x, z);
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
        check(game.weatherLabel().equals("Calm and dry"), "Day 5 HUD starts with a dry dawn");
        var stormName = java.util.regex.Pattern.compile("\\b(?:typhoon|mariana)\\b",
            java.util.regex.Pattern.CASE_INSENSITIVE);
        var script = FatherVoice.loadScript(5);
        for (String key : script.stringPropertyNames()) {
            if (key.startsWith("scene.radio-found.")) continue;
            check(!stormName.matcher(script.getProperty(key)).find(), "Day 5 script reveals the storm in " + key);
        }
        game.tick(91f, true);
        for (String text : java.util.List.of(game.weatherLabel(), game.message(), game.day().forecast(),
            UpgradeId.ROOF.description())) {
            check(!stormName.matcher(text).find(), "Pre-radio text reveals the storm: " + text);
        }
        check(game.weatherLabel().equals("Heavy rain"), "The storm uses a generic heavy rain label");
    }

    public static void weatherHandoff() {
        var banned = java.util.regex.Pattern.compile("empty page|got away|typhoon|mariana", java.util.regex.Pattern.CASE_INSENSITIVE);
        StoryRunner story = StoryRunner.load(4);
        AshoreDirector film = story.land(4);
        var tv = film.spots().stream().filter(film::watchingNews).findFirst().orElseThrow();
        var benchFront = AshoreDirector.toWorld(NEWS_APPROACH_X, NEWS_SEAT_Z);
        for (int ix = -16; ix <= 14; ix++) for (int iz = 0; iz <= 28; iz++) {
            float x = ix*.1f, z = iz*.1f;
            var point = AshoreDirector.toWorld(x, z);
            if (!inside(x,z) || !open(x,z) || !point.near(tv.world(), AshoreDirector.SPOT_REACH)) continue;
            for (int i = 0; i < 80 && !point.near(benchFront, .012f); i++) {
                var target = AshoreDirector.newsApproach(point);
                float dx = target.x()-point.x(), dz = target.z()-point.z();
                float step = (float)Math.min(1, .04/Math.hypot(dx,dz));
                point = VillageLayout.move(point, dx*step, dz*step, AshoreDirector::allowsWalking);
            }
            check(point.near(benchFront, .012f), "Carlo can walk to the bench from " + x + ", " + z);
        }
        int broadcasts = 0;
        boolean showsUnknownFish = false;
        String lastScene = "";
        for (var spot : film.spots()) {
        film.use(spot);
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
        if (spot.id().equals("vincent")) check(film.tvText().equals("EVENING NEWS"), "The TV stays on while Carlo walks to the bench");
        if (spot.id().equals("tv")) check(film.tvText().isEmpty(), "The power stays out after the scene");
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
        film.use(film.spots().get(0));
        while (film.shot().equals("dinner-news")) film.advance(.1f);
        var save = java.nio.file.Files.createTempFile("shore-story", ".properties");
        try {
            game.save(save);
            GameSession resumed = GameSession.load(save);
            resumed.reachShore();
            resumed.ashore().use(resumed.ashore().spots().get(0));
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
        story.fire("spot-dinner");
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
