package com.mariana.model;

import java.util.ArrayDeque;

import static com.mariana.model.HousePlan.*;

public final class StoryRunnerChecks {
    /** House films start on the front door or their corresponding story spot. */
    public static void ashoreOrder(int day, String... expected) {
        StoryRunner story = StoryRunner.load(day);
        AshoreDirector home = story.land(day);
        var actual = new java.util.ArrayList<String>();
        check(story.kind() == null, "Day " + day + " landing leaves Carlo free to walk");
        if (day == 1) check(home.walkingHome() && home.enterFirstHome(), "Front door starts Day 1 arrival");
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
        home.enterFirstHome();
        check(home.houseCast().cake() == NpcStaging.Cake.HELD, "Maria is holding the cake on arrival");
        check(pose(home, NpcStaging.Cast.AUGUSTIN).move() == NpcStaging.Move.WALK, "Augustin enters on foot");
        check(pose(home, NpcStaging.Cast.VINCENT).size() == .60f, "Day 1 keeps kid Vincent's scale");
        while (home.shot().equals("arrive-home")) home.advance(home.lineDuration() - home.lineTime() + .001f);
        home.advance(1.69f);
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

    static void firstMorning() throws java.io.IOException {
        var spotPositions = java.util.Map.of(
            "breakfast", AshoreDirector.toWorld(1.94f, -2.60f),
            "vincent", AshoreDirector.toWorld(1.25f, -1.83f),
            "bucket", AshoreDirector.toWorld(2.60f, -4.05f));
        var door = AshoreDirector.toWorld(ENTRY_X, ENTRY_Z);
        var wake = AshoreDirector.toWorld(WAKE_X, WAKE_Z);
        var shore = VillageLayout.LANDING;
        for (var order : java.util.List.of(
                java.util.List.of("breakfast", "vincent", "bucket"),
                java.util.List.of("breakfast", "bucket", "vincent"),
                java.util.List.of("vincent", "breakfast", "bucket"),
                java.util.List.of("vincent", "bucket", "breakfast"),
                java.util.List.of("bucket", "breakfast", "vincent"),
                java.util.List.of("bucket", "vincent", "breakfast"))) {
            var game = new GameSession(17);
            check(game.wakeForMorning(), "Campaign Day 1 starts its Morning");
            var morning = game.morning();
            check(!game.wakeForMorning() && morning.cutsceneActive(), "Wake starts once");
            check(NpcStaging.house(morning).people().size() == 3, "Tatay is in the doorway while Carlo wakes");
            check(game.story().speaker().equals("Augustin") &&
                game.story().line().equals("Bring the bucket from the kitchen, ha?"), "Tatay's first beat");
            game.startDay();
            check(game.phase() == GameSession.Phase.STORY, "An active Morning cannot start the Day early");
            morning.advance(7);
            check(game.story().line().equals("I'll get the bangka ready."), "Tatay's second beat");
            morning.advance(60);
            check(!morning.cutsceneActive() && NpcStaging.house(morning).people().size() == 2,
                "Carlo gets control after Tatay leaves");
            var pending = new java.util.ArrayList<>(java.util.List.of("breakfast", "vincent", "bucket"));
            for (String id : order) {
                check(!morning.meetAtShore(shore), "The Shore waits for all required Spots");
                check(morning.useFrontDoor(door) == null && game.story().sceneId().equals("door-" + pending.get(0)),
                    "The first missing Spot supplies the call-back");
                morning.advance(15);
                check(morning.useFrontDoor(door) == null && game.story().sceneId().equals("door-" + pending.get(0)),
                    "An early door attempt can repeat the call-back");
                morning.advance(15);
                var position = spotPositions.get(id);
                check(!game.houseRoute(wake, AshoreDirector.houseX(position), AshoreDirector.houseZ(position)).isEmpty(),
                    id + " is reachable on foot");
                check(game.houseDoors().nearby(AshoreDirector.houseX(position), AshoreDirector.houseZ(position)) == null,
                    "The " + id + " prompt is clear of the room doors");
                check(morning.useSpot(position) && game.story().sceneId().equals(id), id + " can start in any order");
                check(morning.useFrontDoor(door) == null && !morning.meetAtShore(shore), "An active Cutscene blocks travel");
                morning.advance(60);
                pending.remove(id);
            }
            check(!morning.bucketInKitchen() && morning.nearbySpot(AshoreDirector.toWorld(2.84f, -2.18f)).id()
                .equals("family-picture"), "The bucket is taken and the picture is still optional");
            check(morning.useFrontDoor(door).equals(AshoreDirector.toWorld(ENTRY_X, PORCH_Z)), "The front door opens");
            check(!morning.meetAtShore(door) && morning.meetAtShore(shore), "The Shore Cutscene starts only near Tatay");
            morning.advance(60);
            check(morning.readyForSea() && !morning.meetAtShore(shore), "The Shore Cutscene finishes once");
            game.startDay();
            check(game.phase() == GameSession.Phase.PLAYING && game.morning() == null, "The Day starts at sea");
            game.retryDay();
            game.startDay();
            check(game.phase() == GameSession.Phase.PLAYING && game.morning() == null, "Retry starts at sea");
        }
        var game = new GameSession(17);
        game.wakeForMorning();
        game.morning().advance(60);
        var picture = AshoreDirector.toWorld(2.84f, -2.18f);
        check(game.morning().useSpot(picture) && game.story().kind() == StoryRunner.Kind.MONOLOGUE
            && !game.morning().cutsceneActive(), "The picture is an optional Monologue");
        game.morning().advance(20);
        check(game.morning().useSpot(spotPositions.get("bucket")), "Carlo reaches the bucket before saving");
        game.morning().advance(30);
        var checkpoint = java.nio.file.Files.createTempFile("morning", ".properties");
        try {
            game.save(checkpoint);
            var loaded = GameSession.load(checkpoint);
            check(loaded.phase() == GameSession.Phase.STORY && loaded.morning() == null && loaded.wakeForMorning(),
                "Reload restarts the Morning");
            check(loaded.morning().bucketInKitchen() && loaded.story().sceneId().equals("morning-wake"),
                "Reload restores the bucket and wake Cutscene");
        } finally {
            java.nio.file.Files.deleteIfExists(checkpoint);
        }
        for (int day = 1; day <= 5; day++) {
            var practice = new GameSession(17);
            practice.startPracticeDay(day);
            check(!practice.wakeForMorning() && practice.morning() == null, "Practice Day " + day + " keeps its start");
        }
        var campaign = new GameSession(17);
        for (int day = 1; day <= 5; day++) {
            if (day > 1) check(!campaign.wakeForMorning() && campaign.morning() == null,
                "Campaign Day " + day + " keeps its existing Morning");
            campaign.startDay();
            campaign.finishDay();
            if (day < 5) check(campaign.beginNextDay(), "The campaign advances to Day " + (day + 1));
        }
    }

    static void bystanders() {
        for (int day = 0; day <= 6; day++) {
            check(NpcStaging.bystanders(day, false).isEmpty(), "Bystanders stay inside when it rains");
            check(NpcStaging.bystanders(day, true).size() == (day >= 1 && day <= 4 ? 2 : 0),
                "Two dry-weather bystanders only on Days 1–4");
        }
        var pair = NpcStaging.bystanders(1, true);
        var speaker = pair.get(0);
        var listener = pair.get(1);
        check(speaker.move() == NpcStaging.Move.TALK && listener.move() == NpcStaging.Move.IDLE,
            "One resident speaks and the other listens");
        var house = new VillageLayout.Point(AshoreDirector.FRONT_X, AshoreDirector.HOUSE_Z);
        var neighbours = StoryRunner.load(3).land(3).neighbours();
        for (var resident : pair) {
            check(resident.look() == NpcStaging.Look.AHEAD && resident.phase() < 0,
                "Bystanders loop the conversation without tracking Carlo");
            // Sample the space occupied around each mark as well as the mark itself.
            for (float dx : new float[]{-.4f, 0, .4f}) for (float dz : new float[]{-.4f, 0, .4f}) {
                float x = resident.x() + dx, z = resident.z() + dz;
                check(VillageLayout.walkable(x, z) && AshoreDirector.allowsWalking(x, z),
                    "Bystanders keep clear of village and house obstacles");
            }
            check(laneDistance(resident, VillageLayout.LANDING, VillageLayout.SHOP) > 2
                && laneDistance(resident, VillageLayout.SHOP, house) > 2
                && laneDistance(resident, VillageLayout.LANDING, house) > 2, "Bystanders leave Carlo's routes clear");
            for (var neighbour : neighbours)
                check(resident.z() < neighbour.position().z() - 10, "Bystanders stage well south of the Day 3 dialogue");
        }
        float dx = listener.x() - speaker.x(), dz = listener.z() - speaker.z();
        double distance = Math.hypot(dx, dz);
        check(Math.abs(distance - 1.4) < .05, "Bystanders converse at about 1.4 metres apart");
        check(facing(speaker, dx, dz) > distance * .99 && facing(listener, -dx, -dz) > distance * .99,
            "Both bystanders face their conversation partner");
    }

    private static double laneDistance(NpcStaging.Pose pose, VillageLayout.Point from, VillageLayout.Point to) {
        float dx = to.x() - from.x(), dz = to.z() - from.z();
        float along = ((pose.x() - from.x()) * dx + (pose.z() - from.z()) * dz) / (dx * dx + dz * dz);
        along = Math.max(0, Math.min(1, along));
        return Math.hypot(pose.x() - (from.x() + along * dx), pose.z() - (from.z() + along * dz));
    }

    private static double facing(NpcStaging.Pose pose, float dx, float dz) {
        double yaw = Math.toRadians(pose.yaw());
        return Math.sin(yaw) * dx + Math.cos(yaw) * dz;
    }

    private static NpcStaging.Pose pose(AshoreDirector home, NpcStaging.Cast cast) {
        return home.houseCast().people().stream().filter(person -> person.cast() == cast).findFirst().orElseThrow();
    }

    public static void housePlan() {
        check(RIGHT-LEFT == 6 && FRONT-BACK == 5, "House stays at the exported scale");
        check(Fixture.BOYS_BED.room == Room.BEDROOM && Fixture.TOILET.room == Room.BATHROOM
            && Fixture.PORCH_BENCH.room == Room.PORCH, "Bedroom, CR and porch have their authored furniture");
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
                    case "birthday-at-home" -> mark.person() == Person.AUGUSTIN ? Room.LIVING : Room.DINING;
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

    public static void houseDoorsAndArrivalSave() throws java.io.IOException {
        var game = new GameSession(31);
        for (var door : Door.values()) {
            var doors = game.houseDoors();
            float z = door == Door.BEDROOM ? -1.55f : -3.95f;
            var main = AshoreDirector.toWorld(3.06f,z);
            var privateRoom = AshoreDirector.toWorld(4.36f,z);
            check(!game.moveAshore(main,0,privateRoom.z()-main.z()).near(privateRoom,.1f),
                door + " blocks a walking player when closed");
            doors.toggle(door);
            float overlapZ = door.z + .18f;
            doors.update(.25f,4.05f,overlapZ);
            check(doors.angle(door)>0 && doors.angle(door)<Door.OPEN_ANGLE, door + " moves through an occupied swing");
            doors.update(1,4.05f,overlapZ);
            check(doors.angle(door)==Door.OPEN_ANGLE, door + " reaches fully open with Carlo still in the swing");
            var overlap = AshoreDirector.toWorld(4.05f,overlapZ);
            var clear = AshoreDirector.toWorld(4.05f,overlapZ+.14f);
            check(!game.allowsAshore(overlap) && game.moveAshore(overlap,clear.x()-overlap.x(),0).near(clear,.01f),
                door + " lets Carlo step clear if the leaf opens into him");
            check(game.moveAshore(main,0,privateRoom.z()-main.z()).near(privateRoom,.01f),
                door + " leaves a clear opening");
            doors.toggle(door);
            doors.update(1,4.15f,door.z+.49f);
            check(doors.angle(door)==Door.OPEN_ANGLE, door + " waits to close for an occupied swing");
            doors.update(1,3.06f,z);
            check(doors.angle(door)==0, door + " closes after Carlo steps clear");
        }

        game.startDay();
        game.finishDay();
        game.reachShore();
        var first = game.ashore();
        check(first.walkingHome() && !first.filming() && !first.bedReady(),
            "A fresh landing starts the escort and leaves the house films pending");
        var point = VillageLayout.LANDING;
        for (int i=0; i<40; i++) point = game.moveAshore(point,-.10f,0);
        var tatay = first.villageCast().get(0);
        check(tatay.move()==NpcStaging.Move.WALK && tatay.x()>point.x(), "Tatay follows Carlo along the route");
        game.moveAshore(point,0,0);
        var waiting = first.villageCast().get(0);
        check(waiting.move()==NpcStaging.Move.IDLE && tatay.x()==waiting.x() && tatay.z()==waiting.z(),
            "Tatay holds his position when Carlo stops");
        check(first.enterFirstHome() && !first.enterFirstHome(), "Only one front-door entry starts arrival");
        while (first.shot().equals("arrive-home")) first.advance(.2f);
        var save = java.nio.file.Files.createTempFile("arrival-checkpoint", ".properties");
        try {
            game.save(save);
            var reloaded = GameSession.load(save);
            reloaded.reachShore();
            check(!reloaded.ashore().walkingHome() && reloaded.ashore().shot().equals("birthday-at-home"),
                "An arrival checkpoint resumes birthday directly");
            reloaded.ashore().advance(60);
            reloaded.save(save);
            var complete = GameSession.load(save);
            complete.reachShore();
            check(complete.ashore().dayOneFinished() && !complete.ashore().filming()
                && !complete.ashore().walkingHome(), "A completed Day 1 is ready for the time skip");
        } finally {
            java.nio.file.Files.deleteIfExists(save);
        }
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
        var threshold = AshoreDirector.toWorld(ENTRY_X, ENTRY_Z);
        var porch = AshoreDirector.frontDoorDestination(threshold);
        check(reached.test(threshold) && porch.equals(AshoreDirector.toWorld(ENTRY_X,PORCH_Z)),
            "The bedroom leads to the inside front-door mark");
        check(!reached.test(porch) && !reached.test(VillageLayout.LANDING),
            "The closed front door separates house and village");
        check(AshoreDirector.frontDoorDestination(porch).equals(threshold) && free(porch.x(),porch.z()),
            "The porch mark leads back inside and is clear");
        check(reached.test(AshoreDirector.toWorld(4.15f, -3.95f)), "CR floor is reachable through its frame");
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
        var moved = game.moveAshore(wake, 0, -.20f);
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
        var behindPicture = beyondOpenRoom(picture.world(), AshoreDirector.SPOT_REACH);
        check(!behindPicture.isEmpty(), "The bedroom beside the family picture is walkable and within reach");
        check(behindPicture.stream().allMatch(p -> home.nearbySpot(p) == null),
            "The family picture cannot be inspected through the wall");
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
            check(beyond(wake, AshoreDirector.BED_REACH, p -> !Room.BEDROOM.area.contains(AshoreDirector.houseX(p), AshoreDirector.houseZ(p)))
                    .stream().allMatch(p -> !AshoreDirector.nearBed(p) && !resumed.sleep(p)),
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
        check(beyondOpenRoom(vincent.world(), AshoreDirector.SPOT_REACH).stream().allMatch(p -> evening.nearbySpot(p) == null),
            "Vincent cannot be reached through the wall");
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

    /** Walkable points within reach of a living/dining/kitchen spot but past that open room's walls. */
    private static java.util.List<VillageLayout.Point> beyondOpenRoom(VillageLayout.Point target, float reach) {
        return beyond(target, reach, p -> {
            float x = AshoreDirector.houseX(p), z = AshoreDirector.houseZ(p);
            return !Room.LIVING.area.contains(x, z) && !Room.DINING.area.contains(x, z) && !Room.KITCHEN.area.contains(x, z);
        });
    }

    private static java.util.List<VillageLayout.Point> beyond(VillageLayout.Point target, float reach,
                                                              java.util.function.Predicate<VillageLayout.Point> otherSide) {
        var found = new java.util.ArrayList<VillageLayout.Point>();
        for (float dx = -reach; dx <= reach; dx += .05f) {
            for (float dz = -reach; dz <= reach; dz += .05f) {
                var p = new VillageLayout.Point(target.x()+dx, target.z()+dz);
                if (free(p.x(), p.z()) && p.near(target, reach) && otherSide.test(p)) found.add(p);
            }
        }
        return found;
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
            "day.story", "A year after Tatay's death, twenty-four-year-old Carlo takes the bangka out from Barangay Trintsera. He brings along the notebook Vincent gave him.",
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
        var game = new GameSession(31);
        var benchFront = AshoreDirector.toWorld(NEWS_APPROACH_X, NEWS_SEAT_Z);
        for (int ix = 8; ix <= 34; ix++) for (int iz = -28; iz <= -4; iz++) {
            float x = ix*.1f, z = iz*.1f;
            var point = AshoreDirector.toWorld(x, z);
            if (!inside(x,z) || !open(x,z) || !point.near(tv.world(), AshoreDirector.SPOT_REACH)) continue;
            var route = game.houseRoute(point, NEWS_APPROACH_X, NEWS_SEAT_Z);
            check(!route.isEmpty(), "Carlo can walk to the bench from " + x + ", " + z);
            for (var target : route) point = game.moveAshore(point, target.x()-point.x(), target.z()-point.z());
            check(point.near(benchFront, .02f), "The route to the bench avoids furniture from " + x + ", " + z);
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
