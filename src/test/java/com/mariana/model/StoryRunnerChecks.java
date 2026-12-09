package com.mariana.model;

import java.util.ArrayDeque;

import static com.mariana.model.HousePlan.*;

public final class StoryRunnerChecks {
    /** House films start on the front door or their corresponding Task. */
    public static void ashoreOrder(int day, String... expected) {
        StoryRunner story = StoryRunner.load(day);
        AshoreDirector home = story.land(day);
        var actual = new java.util.ArrayList<String>();
        check(story.kind() == null, "Day " + day + " landing leaves Carlo free to walk");
        if (day == 1) check(home.walkingHome() && home.enterFirstHome(), "Front door starts Day 1 arrival");
        for (int i = -1; i < home.tasks().size(); i++) {
            if (i >= 0) {
                var task = home.tasks().get(i);
                if (home.openingShot(task).isEmpty()) continue;
                check(!home.bedReady(), "Bed waits for " + task.id());
                check(home.use(task), "Carlo can use " + task.id());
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

    /** After the guard a click finishes a typing line, the next click lands on the next line's start. */
    static void skipLine() {
        var game = new GameSession(17);
        game.wakeForMorning();
        var morning = game.morning();
        String first = game.story().line();
        check(!morning.skipLine() && game.story().line().equals(first), "A click in the guard keeps the Morning line");
        morning.advance(StoryRunner.SKIP_GUARD);
        check(morning.lineTime() < game.story().typing().duration(), "Papa's first line is still typing");
        check(morning.skipLine() && game.story().line().equals(first)
            && Math.abs(morning.lineTime() - game.story().typing().duration()) < 1e-4f, "The first click finishes typing the line");
        check(morning.skipLine() && game.story().line().equals("I'll get the bangka ready."), "The next click skips to Papa's next line");
        check(!morning.skipLine(), "The guard restarts on the new line");

        StoryRunner story = StoryRunner.load(1);
        AshoreDirector home = story.land(1);
        home.enterFirstHome();
        check(home.filming(), "Day 1 arrival films");
        String shot = home.shot(), line = story.line();
        int index = story.lineIndex();
        check(!home.skipLine() && story.line().equals(line), "A click in the guard keeps the Ashore line");
        home.advance(StoryRunner.SKIP_GUARD);
        check(home.skipLine() && story.lineIndex() == index && shot.equals(home.shot())
            && Math.abs(home.lineTime() - story.typing().duration()) < 1e-4f, "The first click finishes typing the Ashore line");
        check(home.skipLine() && (story.lineIndex() == index + 1 || !shot.equals(home.shot())), "A click skips the Ashore line");
        check(home.lineTime() == 0, "The next Ashore line starts from its beginning");

        StoryRunner thoughts = StoryRunner.load(2);
        thoughts.fire(Artifact.TRIGGER + "bucket");
        check(thoughts.kind() == StoryRunner.Kind.MONOLOGUE, "Papa's bucket starts a Monologue");
        String thought = thoughts.line();
        int at = thoughts.lineIndex();
        check(!thoughts.skipMonologueLine() && thoughts.line().equals(thought), "A click in the guard keeps the Monologue line");
        thoughts.update(StoryRunner.SKIP_GUARD);
        check(thoughts.skipMonologueLine() && thoughts.lineIndex() == at
            && Math.abs(thoughts.lineAge() - thoughts.typing().duration()) < 1e-4f, "The first click finishes typing the Monologue line");
        check(thoughts.skipMonologueLine() && (thoughts.lineIndex() == at + 1 || thoughts.kind() == null),
            "The next click skips the Monologue line");
        check(thoughts.lineAge() == 0 && !thoughts.skipMonologueLine(), "The guard restarts on the next Monologue line");

        StoryRunner radio = StoryRunner.load(5);
        radio.fire("radio-found");
        var report = new EndingDirector(GameSession.Ending.GOOD, radio);
        String alert = radio.line();
        check(!report.skipLine() && radio.line().equals(alert), "A click in the guard keeps the radio line");
        report.advance(StoryRunner.SKIP_GUARD);
        check(report.skipLine() && radio.line().equals(alert)
            && Math.abs(report.elapsed() - radio.typing().duration()) < 1e-4f, "The first click finishes typing the radio line");
        check(report.skipLine() && !radio.line().equals(alert) && report.elapsed() == 0, "The next click skips to the next radio line");
        while (report.beat() == EndingDirector.Beat.REPORT) report.advance(report.duration() + .001f);
        check(report.beat() == EndingDirector.Beat.TITLE && !report.skipLine(), "The title card keeps its pace");
        var bad = StoryRunner.load(5);
        bad.fire("bad-ending");
        var capsize = new EndingDirector(GameSession.Ending.BAD, bad);
        capsize.advance(1);
        check(!capsize.skipLine() && capsize.elapsed() == 1, "A click leaves the bad ending's film beats alone");
    }

    static void npcCues() {
        AshoreDirector home = StoryRunner.load(1).land(1);
        home.enterFirstHome();
        check(home.houseCast().cake() == NpcStaging.Cake.HELD, "Maria is holding the cake on arrival");
        check(pose(home, NpcStaging.Cast.AUGUSTIN).move() == NpcStaging.Move.WALK, "Augustin enters on foot");
        var child = pose(home, NpcStaging.Cast.VINCENT);
        check(child.model().equals("vincent-child") && child.seating() > 0, "Small Vincent sits on the chair on Day 1");
        check(pose(home, NpcStaging.Cast.MARIA).model().equals("maria-day1"), "Day 1 ashore uses the younger Maria");
        check(pose(StoryRunner.load(2).land(2), NpcStaging.Cast.MARIA).model().equals("maria"),
            "Day 2 dinner uses Maria's later model");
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
        check(evening.use(evening.tasks().get(0)), "Carlo starts the brothers' scene");
        check(pose(evening, NpcStaging.Cast.VINCENT).model().equals("vincent"), "Day 4 ashore uses adult Vincent");
        evening.advance(evening.lineDuration() + .1f);
        check(pose(evening, NpcStaging.Cast.VINCENT).look() == NpcStaging.Look.NOTEBOOK, "Vincent looks down at the sketch");
        while (evening.lineIndex() < 3) evening.advance(evening.lineDuration() - evening.lineTime() + .001f);
        evening.advance(1.35f);
        check(pose(evening, NpcStaging.Cast.VINCENT).move() == NpcStaging.Move.TURN
            && pose(evening, NpcStaging.Cast.VINCENT).look() == NpcStaging.Look.TELEVISION, "Vincent turns to the TV");
    }

    static void firstMorning() throws java.io.IOException {
        var dayOne = StoryRunner.load(1).morning();
        var bucketTask = task(dayOne.tasks(), "bucket");
        check(bucketTask.bounds().reach(MorningDirector.BUCKET_X, MorningDirector.BUCKET_Z) == 0
                && HousePlan.open(bucketTask.standing().x(), bucketTask.standing().z())
                && Reach.inReach(bucketTask, bucketTask.world()),
            "Day 1 bucket can be reached from open floor beside the kitchen");
        var crDoors = new HousePlan.Doors();
        crDoors.toggle(HousePlan.Door.CR);
        crDoors.update(1, 2.53f, -3.66f);
        for (int i = 0; i <= 20; i++) {
            float x = 3.015f + i * .05f;
            check(HousePlan.open(x, -3.96f) && crDoors.allows(x, -3.96f),
                "The kitchen fridge leaves the approach through the open CR doorway clear");
        }
        var door = AshoreDirector.toWorld(ENTRY_X, ENTRY_Z);
        var wake = AshoreDirector.toWorld(WAKE_X, WAKE_Z);
        var shore = VillageLayout.LANDING;
        var pictureArtifact = task(dayOne.artifacts(), "family-picture");
        var gazeOrigin = AshoreDirector.toWorld(2.40f, -2.48f);
        float childEye = SLAB + Reach.CHILD_EYE;
        float[] gaze = Reach.aim(pictureArtifact.place(), 2.40f, childEye, -2.48f, pictureArtifact.bounds());
        check(Reach.sight(java.util.List.of(pictureArtifact), gazeOrigin, gaze[0], gaze[1], childEye).looking()
            && !Reach.sight(java.util.List.of(pictureArtifact), gazeOrigin, gaze[0], 89, childEye).looking(),
            "Full 3D gaze selects the picture, while a straight-up look does not");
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
            check(NpcStaging.house(morning).people().size() == 3, "Papa is in the doorway while Carlo wakes");
            for (var person : NpcStaging.house(morning).people())
                check(person.model().equals(switch (person.cast()) {
                    case AUGUSTIN -> "fisherman-ashore";
                    case MARIA -> "maria-day1";
                    case VINCENT -> "vincent-child";
                    case NEIGHBOUR -> throw new AssertionError("A Neighbour is in Carlo's house");
                }) && (person.cast() != NpcStaging.Cast.VINCENT
                    || (person.seating() < 0 && person.move() == NpcStaging.Move.SIT_GROUND)),
                    "Day 1 Morning uses the Day 1 cast, with Small Vincent on the floor");
            check(game.story().speaker().equals("Augustin") &&
                game.story().line().equals("Bring the bucket from the kitchen, ha?"), "Papa's first beat");
            game.startDay();
            check(game.phase() == GameSession.Phase.STORY, "An active Morning cannot start the Day early");
            morning.advance(7);
            check(game.story().line().equals("I'll get the bangka ready."), "Papa's second beat");
            morning.advance(60);
            check(!morning.cutsceneActive() && NpcStaging.house(morning).people().size() == 2,
                "Carlo gets control after Papa leaves");
            var pending = new java.util.ArrayList<>(java.util.List.of("breakfast", "vincent", "bucket"));
            for (String id : order) {
                check(!morning.meetAtShore(shore), "The Shore waits for all required Tasks");
                check(morning.useFrontDoor(door) == null && game.story().sceneId().equals("door-" + pending.get(0)),
                    "The first missing Task supplies the call-back");
                morning.advance(15);
                check(morning.useFrontDoor(door) == null && game.story().sceneId().equals("door-" + pending.get(0)),
                    "An early door attempt can repeat the call-back");
                morning.advance(15);
                var task = task(morning.tasks(), id);
                check(!game.houseRoute(wake, task.standing().x(), task.standing().z()).isEmpty(), id + " is reachable on foot");
                check(game.houseDoors().nearby(task.standing().x(), task.standing().z()) == null,
                    "The " + id + " prompt is clear of the room doors");
                check(use(morning, task) && game.story().sceneId().equals(id), id + " can start in any order");
                check(game.story().kind() == (id.equals("bucket") ? StoryRunner.Kind.MONOLOGUE : StoryRunner.Kind.CUTSCENE)
                    && morning.useFrontDoor(door) == null
                    && !morning.meetAtShore(shore), "An active required Task's scene blocks travel");
                morning.advance(60);
                pending.remove(id);
            }
            check(!morning.bucketInKitchen() && sees(morning, task(morning.artifacts(), "family-picture")),
                "The bucket is taken and the picture is still optional");
            check(morning.useFrontDoor(door).equals(AshoreDirector.toWorld(ENTRY_X, PORCH_Z)), "The front door opens");
            check(!morning.meetAtShore(door) && morning.meetAtShore(shore), "The Shore Cutscene starts only near Papa");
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
        check(use(game.morning(), task(game.morning().artifacts(), "family-picture"))
            && game.story().kind() == StoryRunner.Kind.MONOLOGUE
            && !game.morning().cutsceneActive(), "The picture is an optional Monologue");
        game.morning().advance(20);
        check(use(game.morning(), task(game.morning().tasks(), "bucket")), "Carlo reaches the bucket before saving");
        game.morning().advance(30);
        var checkpoint = java.nio.file.Files.createTempFile("morning", ".properties");
        try {
            game.save(checkpoint);
            var loaded = GameSession.load(checkpoint);
            check(loaded.phase() == GameSession.Phase.STORY && loaded.morningPlayed()
                && loaded.morning() == null && !loaded.wakeForMorning(),
                "Mid-Morning reload skips the Morning and starts on the boat");
        } finally {
            java.nio.file.Files.deleteIfExists(checkpoint);
        }
        for (int day = 1; day <= 5; day++) {
            var practice = new GameSession(17);
            practice.startPracticeDay(day);
            check(!practice.wakeForMorning() && practice.morning() == null, "Practice Day " + day + " keeps its start");
        }
        var played = new GameSession(17);
        check(played.wakeForMorning(), "Day 1 Morning starts");
        finishMorning(played);
        played.startDay();
        check(played.morningPlayed() && !played.wakeForMorning(), "Day 1 Morning plays once");
        played.retryDay();
        check(played.phase() == GameSession.Phase.STORY && !played.wakeForMorning(), "A Day 1 retry skips the Morning");
        var saved = java.nio.file.Files.createTempFile("morning-played", ".properties");
        try {
            played.save(saved);
            var loaded = GameSession.load(saved);
            check(loaded.morningPlayed() && !loaded.wakeForMorning() && loaded.morning() == null,
                "A Day 1 reload after the Morning starts on the boat");
        } finally {
            java.nio.file.Files.deleteIfExists(saved);
        }
    }

    /** Plays any day's Morning to the boat, its Tasks in file order. */
    static void finishMorning(GameSession game) {
        var morning = game.morning();
        morning.advance(60);
        for (var task : morning.tasks()) {
            if (!use(morning, task)) continue;
            morning.advance(60);
        }
        if (morning.withPapa()) check(morning.meetAtShore(VillageLayout.LANDING), "Papa meets Carlo at the shore");
        else check(morning.board(VillageLayout.LANDING), "Carlo boards the bangka");
        morning.advance(60);
        check(morning.readyForSea(), "Day " + morning.day() + " Morning is ready for sea");
    }

    static GameSession campaignDay(int day) {
        var campaign = new GameSession(17);
        for (int d = 1; d < day; d++) {
            campaign.startDay();
            campaign.finishDay();
            check(campaign.beginNextDay(), "The campaign advances to Day " + (d + 1));
        }
        check(campaign.dayNumber() == day && !campaign.morningPlayed(), "Day " + day + " starts with its Morning unplayed");
        return campaign;
    }

    /** Days 2-5: wake alone, house Tasks, call-backs, one Neighbour on the walk, the bangka, then sea. */
    static void laterMornings() throws java.io.IOException {
        var greetings = java.util.Map.of(
            2, java.util.List.of("Out early, Carlo. Just like your papa."),
            3, java.util.List.of("Early today! Chasing something special?", "Tuna. For Vincent."),
            4, java.util.List.of("Is it true Vincent's an engineer now? Bring him by the stall!"),
            5, java.util.List.of("Have you heard the weather, Carlo?",
                "We didn't hear anything about it when the power got cut out.",
                "Everyone's saying it was a tropical storm. Should be a clear day today though!"));
        var door = AshoreDirector.toWorld(ENTRY_X, ENTRY_Z);
        var porch = AshoreDirector.toWorld(ENTRY_X, PORCH_Z);
        var wake = AshoreDirector.toWorld(WAKE_X, WAKE_Z);
        for (int day = 2; day <= 5; day++) {
            var game = campaignDay(day);
            check(game.wakeForMorning(), "Campaign Day " + day + " starts its Morning");
            var morning = game.morning();
            check(morning.day() == day && !morning.withPapa() && !morning.home(NpcStaging.Cast.AUGUSTIN),
                "Day " + day + ": Papa is gone");
            check(morning.home(NpcStaging.Cast.MARIA) && morning.home(NpcStaging.Cast.VINCENT) == (day >= 4),
                "Day " + day + ": Mama is home; Vincent is up only on Day 4");
            var people = NpcStaging.house(morning).people();
            var mama = people.get(0);
            check(mama.model().equals("maria") && mama.x() == Fixture.CHAIR_BACK.x && mama.z() == Fixture.CHAIR_BACK.z
                && mama.seating() > 0 && mama.move() == NpcStaging.Move.SIT,
                "Day " + day + ": Mama sits in the dining chair");
            if (day == 4) {
                var vincent = people.get(1);
                check(vincent.model().equals("vincent") && vincent.x() == NpcStaging.EARLY_VINCENT_X
                    && vincent.z() == NpcStaging.EARLY_VINCENT_Z, "Day 4: Vincent is at his Morning mark");
            }
            if (day == 5) {
                var sleeping = people.get(1);
                check(people.size() == 2 && sleeping.model().equals("vincent-shorts") && sleeping.move() == NpcStaging.Move.SLEEP
                    && sleeping.look() == NpcStaging.Look.AHEAD && Fixture.PARENTS_BED.contains(sleeping.x(), 0, sleeping.z()),
                    "Day 5 stages Vincent asleep on the parents' bed");
                check(!game.story().hasUnfiredSceneFor(Task.TRIGGER + "sleeping-vincent"), "Sleeping Vincent has no scene trigger");
            }
            check(game.houseDoors().angle(HousePlan.Door.BEDROOM) == 0, "Day " + day + ": Carlo wakes with the door shut");
            check(game.story().kind() == StoryRunner.Kind.MONOLOGUE && game.story().speaker().equals("Carlo")
                && !morning.cutsceneActive(), "Day " + day + ": the wake line keeps control with the player");
            if (day == 2) check(game.story().line().equals("A year already. ...Get up, Carlo."), "Day 2 wake line");
            check(morning.predawn() == 1, "Day " + day + " starts before dawn");
            morning.advance(20);
            check(game.story().kind() == null, "The wake line ends");
            game.houseDoors().toggle(HousePlan.Door.BEDROOM); // Carlo opens his own door
            for (int i = 0; i < 20; i++) game.houseDoors().update(.1f, WAKE_X, WAKE_Z);

            for (var task : morning.tasks())
                check(AshoreDirector.frontDoorDestination(task.world()) == null
                    && game.houseDoors().nearby(task.standing().x(), task.standing().z()) == null,
                    "Day " + day + ": the " + task.id() + " prompt is clear of the doors");
            var required = morning.tasks().stream().filter(Task::required).toList();
            check(required.size() == 2 && morning.tasks().size() == 2, "Day " + day + ": two required Tasks");
            for (var task : required) {
                check(morning.useFrontDoor(door) == null && game.story().sceneId().equals("door-" + task.id())
                    && game.story().kind() == StoryRunner.Kind.MONOLOGUE, "Day " + day + ": " + task.id() + " calls Carlo back");
                morning.advance(20);
                check(!game.houseRoute(wake, task.standing().x(), task.standing().z()).isEmpty(), task.id() + " is reachable on foot");
                check(sees(morning, task), "Day " + day + ": " + task.id() + " prompts where Carlo stands for it");
                check(use(morning, task) && game.story().kind() != null, task.id() + " starts its scene");
                if (day == 2 && task.id().equals("notebook"))
                    check(game.story().kind() == StoryRunner.Kind.MONOLOGUE, "Day 2 notebook is a required monologue");
                if (day == 5 && task.id().equals("notebook"))
                    check(game.story().kind() == StoryRunner.Kind.MONOLOGUE, "Day 5 notebook is a required monologue");
                check(morning.useFrontDoor(door) == null && !morning.board(VillageLayout.LANDING), "A required Task's scene blocks travel");
                morning.advance(60);
                check(!morning.cutsceneActive(), task.id() + " ends");
            }
            if (day < 5) {
                var optional = task(morning.artifacts(), switch (day) {
                    case 2 -> "bucket";
                    case 3 -> "vincent-bed";
                    default -> "exam-result";
                });
                check(!game.houseRoute(wake, optional.standing().x(), optional.standing().z()).isEmpty(),
                    optional.id() + " is reachable on foot");
                if (day == 4) check(Math.abs(optional.bounds().z() - EXAM_RESULT_Z) < .01f
                    && Math.abs(optional.bounds().y() - EXAM_RESULT_Y) < .01f
                    && Math.abs(optional.bounds().x() - EXAM_RESULT_X) < .02f,
                    "The board exam result Artifact is aligned with the wall sheet");
                check(morning.useFrontDoor(door) != null, "Day " + day + ": the unseen " + optional.id() + " does not block leaving");
                check(use(morning, optional) && game.story().kind() == StoryRunner.Kind.MONOLOGUE
                    && !morning.cutsceneActive(), "Day " + day + ": " + optional.id() + " is an optional Monologue");
                morning.advance(20);
            }
            check(morning.useFrontDoor(door) != null, "Day " + day + ": the front door opens");
            check(!morning.board(porch), "The bangka is at the landing");

            morning.follow(porch);
            check(morning.predawn() > .9f, "The porch is still before dawn");
            check(game.story().kind() == null, "Day " + day + ": nobody greets Carlo on his own doorstep");
            var neighbour = morning.neighbour();
            check(Math.abs(neighbour.position().x() + 16) < 1, "Day " + day + ": " + neighbour.name() + " stands by the lane Carlo walks");
            var lane = new VillageLayout.Point(-16, neighbour.position().z());
            morning.follow(new VillageLayout.Point(-16, lane.z() + 6));
            check(game.story().kind() == null, "The greeting waits until Carlo is close");
            morning.follow(lane);
            check(game.story().kind() == StoryRunner.Kind.MONOLOGUE, "Walking the lane past " + neighbour.name() + " starts the greeting");
            morning.follow(neighbour.position());
            check(game.story().kind() == StoryRunner.Kind.MONOLOGUE && !morning.cutsceneActive(),
                "Day " + day + ": " + neighbour.name() + " greets Carlo while he keeps walking");
            check(morning.neighbourPose().move() == NpcStaging.Move.TALK, neighbour.name() + " talks");
            var heard = new java.util.ArrayList<String>();
            while (game.story().kind() != null) {
                heard.add(game.story().line());
                game.story().advanceLine();
            }
            check(heard.equals(greetings.get(day)), "Day " + day + " greeting: " + heard);
            morning.follow(porch);
            check(game.story().kind() == null, "The greeting plays once");

            morning.follow(neighbour.position());
            float midway = morning.predawn();
            check(midway < .9f && midway > 0, "The sky brightens on the walk: " + midway);
            check(morning.atBangka(VillageLayout.LANDING) && morning.board(VillageLayout.LANDING)
                && morning.cutsceneActive() && game.story().line().equals("Okay. Let's go."), "Day " + day + ": Carlo boards");
            morning.follow(VillageLayout.LANDING);
            check(morning.predawn() == 0, "The 05:00 light at the bangka");
            game.startDay();
            check(game.phase() == GameSession.Phase.STORY, "The boarding line plays before sea");
            morning.advance(20);
            check(morning.readyForSea(), "Day " + day + " is ready for sea");
            game.startDay();
            check(game.phase() == GameSession.Phase.PLAYING && game.morning() == null && game.morningPlayed(),
                "Day " + day + " starts at sea");

            game.retryDay();
            check(!game.wakeForMorning(), "Day " + day + ": a retry skips the Morning");
            var checkpoint = java.nio.file.Files.createTempFile("morning-day" + day, ".properties");
            try {
                game.save(checkpoint);
                var loaded = GameSession.load(checkpoint);
                check(loaded.dayNumber() == day && loaded.phase() == GameSession.Phase.STORY && !loaded.wakeForMorning(),
                    "Day " + day + ": a reload after the Morning starts on the boat");
            } finally {
                java.nio.file.Files.deleteIfExists(checkpoint);
            }
        }

        // A reload in the middle of a later Morning skips it and lands on the boat at dawn.
        var midway = campaignDay(3);
        midway.wakeForMorning();
        midway.morning().advance(20);
        check(use(midway.morning(), midway.morning().tasks().get(0)), "Day 3 breakfast starts");
        var checkpoint = java.nio.file.Files.createTempFile("morning-midway", ".properties");
        try {
            midway.save(checkpoint);
            var loaded = GameSession.load(checkpoint);
            check(loaded.morningPlayed() && !loaded.wakeForMorning() && loaded.morning() == null,
                "A mid-Morning reload skips the Morning and starts on the boat");
        } finally {
            java.nio.file.Files.deleteIfExists(checkpoint);
        }

        // The next day gets its own Morning, and a greeting still playing never follows Carlo out to sea.
        var next = campaignDay(4);
        next.wakeForMorning();
        finishMorning(next);
        next.startDay();
        next.finishDay();
        check(next.beginNextDay() && !next.morningPlayed() && next.wakeForMorning(), "Day 5 has its own Morning");
        var last = next.morning();
        last.advance(20);
        for (var task : last.tasks()) if (use(last, task)) last.advance(60);
        last.follow(last.neighbour().position());
        check(next.story().kind() == StoryRunner.Kind.MONOLOGUE && last.board(VillageLayout.LANDING)
            && next.story().sceneId().equals("morning-launch"), "Boarding cuts a greeting short");
        last.advance(20);
        next.startDay();
        check(next.phase() == GameSession.Phase.PLAYING && next.story().kind() == null, "Nothing from the Morning plays at sea");
    }

    /** One StoryRunner serves a day's Morning and evening: their Tasks and triggers must not collide. */
    static void morningTriggersStayInTheMorning() throws java.io.IOException {
        for (int day = 1; day <= 5; day++) {
            var script = AugustinVoice.loadScript(day);
            var morning = java.util.Arrays.stream(script.getProperty("morning.tasks", "").split(","))
                .map(String::trim).filter(id -> !id.isEmpty()).toList();
            var evening = java.util.Arrays.stream(script.getProperty("house.tasks", "").split(","))
                .map(String::trim).filter(id -> !id.isEmpty()).toList();
            check(!morning.isEmpty(), "Day " + day + " has a Morning");
            for (String id : morning) check(!evening.contains(id), "Day " + day + ": Morning Task " + id + " reuses an evening Task");
            var story = StoryRunner.load(day);
            for (String id : morning) {
                if (!story.cutsceneFor(Task.TRIGGER + id)) continue;
                boolean callBack = script.stringPropertyNames().stream().anyMatch(key -> key.endsWith(".trigger")
                    && script.getProperty(key).equals("door-" + id)
                    && script.getProperty(key.replace(".trigger", ".kind")).equals("MONOLOGUE"));
                check(callBack, "Day " + day + ": required Task " + id + " has a door-" + id + " call-back");
            }
            boolean shore = story.cutsceneFor("morning-shore"), launch = story.cutsceneFor("morning-launch");
            check(shore == (day == 1) && launch == (day > 1), "Day " + day + " leaves for sea the right way");
            if (day > 1) check(script.getProperty("scene.morning-launch.line.1").equals("Carlo | Okay. Let's go."),
                "Day " + day + " boarding line");
            // Morning lines (wake, Tasks, Artifacts, call-backs, greeting): no storm before the Day 5 radio, no Day 1 birthday.
            var forbidden = java.util.regex.Pattern.compile(day == 1 ? "\\bbirthday\\b"
                : "\\b(?:storm|typhoon|signal|bagyo)\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
            for (String key : script.stringPropertyNames()) {
                if (!key.startsWith("scene.") || !key.contains(".line.")) continue;
                String scene = key.substring("scene.".length(), key.indexOf(".line."));
                String trigger = script.getProperty("scene." + scene + ".trigger");
                boolean inMorning = trigger.startsWith("morning-") || trigger.startsWith("door-")
                    || morning.stream().anyMatch(id -> trigger.equals(Task.TRIGGER + id));
                // Day 5 Beto talks about last night's storm and expects a clear day: the surprise holds.
                boolean pastStorm = day == 5 && scene.equals("morning-beto");
                if (inMorning && !pastStorm) check(!forbidden.matcher(script.getProperty(key)).find(),
                    "Day " + day + " Morning line " + key + " gives away too much");
            }
            for (var line : Artifact.lines(day).entrySet())
                check(!forbidden.matcher(line.getValue()).find(), "Day " + day + " Artifact line " + line.getKey() + " gives away too much");
        }
    }

    static void bystanders() {
        var shop = VillageLayout.SHOP;
        for (int day = 0; day <= 6; day++) {
            int sheltered = day == 1 ? 2 : day >= 2 && day <= 4 ? 5 : 0;
            check(NpcStaging.bystanders(day, false).size() == sheltered, "A few Bystanders shelter from the rain on Day " + day);
            int count = day == 1 ? 2 : day >= 2 && day <= 4 ? 7 : 0;
            check(NpcStaging.bystanders(day, true).size() == count, "Dry-weather Bystander count on Day " + day);
            var mechanic = NpcStaging.boatMechanic(day, shop);
            check((mechanic != null) == (day >= 1 && day <= 4), "Mechanic coverage on Day " + day);
            if (mechanic != null) {
                check(mechanic.id().equals("silt-shirt") && mechanic.x() == shop.x() && mechanic.z() == shop.z()
                    && mechanic.move() == NpcStaging.Move.IDLE && mechanic.look() == NpcStaging.Look.CARLO,
                    "The mechanic stays at the upgrade trigger and looks at Carlo at interaction range");
                var distant = NpcStaging.boatMechanic(day, VillageLayout.LANDING);
                check(distant.x() == mechanic.x() && distant.z() == mechanic.z() && distant.look() == NpcStaging.Look.AHEAD,
                    "The mechanic stays put at his work and looks ahead when Carlo is away");
            }
        }
        check(VillageLayout.walkable(shop.x(), shop.z()) && shop.x() < -20.6f && Math.abs(shop.z()) < 9
            && !new VillageLayout.Point(-19.7f, -14.5f).near(shop, VillageLayout.REACH),
            "Boat upgrades are in the open boathouse and out of range from the tindahan");
        var carlo = VillageLayout.LANDING;
        for (var waypoint : java.util.List.of(new VillageLayout.Point(-16.5f, carlo.z()),
            new VillageLayout.Point(-16.5f, shop.z()), shop)) {
            carlo = VillageLayout.move(carlo, waypoint.x() - carlo.x(), waypoint.z() - carlo.z());
            check(carlo.near(waypoint, .05f), "Carlo can walk from the landing to the boat mechanic");
        }
        var pair = NpcStaging.bystanders(1, true);
        check(pair.get(0).move() == NpcStaging.Move.TALK && pair.get(1).move() == NpcStaging.Move.IDLE,
            "The Day 1 pair talks and listens");
        var neighbours = StoryRunner.load(3).land(3).neighbours();
        for (var resident : pair) checkBystanderMark(resident, neighbours);
        checkGroup(pair);
        for (int day = 2; day <= 4; day++) {
            for (float clock : new float[]{0, 17.5f, 61}) {
                var people = NpcStaging.bystanders(day, true, false, clock);
                check(people.stream().map(NpcStaging.Pose::phase).distinct().count() == people.size(),
                    "Each Bystander plays at a different clip phase");
                checkGroup(members(people, "ecru-sando", "ochre-tee", "brick-jersey"));
                if (day == 3) checkGroup(members(people, "salt-towel", "pandan-brim"));
                for (var resident : people) checkBystanderMark(resident, neighbours);
            }
            var sheltered = NpcStaging.bystanders(day, false);
            checkGroup(members(sheltered, "salt-towel", "pandan-brim"));
            checkGroup(members(sheltered, "ecru-sando", "ochre-tee", "brick-jersey"));
        }
    }

    private static java.util.List<NpcStaging.Pose> members(java.util.List<NpcStaging.Pose> people, String... ids) {
        var wanted = java.util.List.of(ids);
        var group = people.stream().filter(person -> wanted.contains(person.id())).toList();
        check(group.size() == ids.length, "The group " + wanted + " is out together");
        return group;
    }

    static void checkBystanderMark(NpcStaging.Pose resident, java.util.List<AshoreDirector.Neighbour> neighbours) {
        boolean looping = resident.phase() <= -1 && resident.phase() > -2;
        boolean placing = (resident.move() == NpcStaging.Move.PLACE || resident.move() == NpcStaging.Move.PICKUP)
            && resident.phase() >= 0 && resident.phase() < 1;
        check(resident.look() == NpcStaging.Look.AHEAD && (looping || placing),
            "Bystanders loop their clips, or play one reach, without tracking Carlo");
        // Sample the space occupied around each mark as well as the mark itself.
        for (float dx : new float[]{-.4f, 0, .4f}) for (float dz : new float[]{-.4f, 0, .4f}) {
            float x = resident.x() + dx, z = resident.z() + dz;
            check(VillageLayout.walkable(x, z) && AshoreDirector.allowsWalking(x, z),
                resident.id() + " keeps clear of village and house obstacles");
            check(Math.abs(VillageLayout.ground(x, z) - VillageLayout.ground(resident.x(), resident.z())) < .12f,
                resident.id() + " stands on even ground");
        }
        var shoreLane = new VillageLayout.Point(-16.5f, VillageLayout.LANDING.z());
        var houseLane = new VillageLayout.Point(-16.5f, AshoreDirector.HOUSE_Z - ENTRY_X);
        check(laneDistance(resident, VillageLayout.LANDING, shoreLane) > 2
            && laneDistance(resident, shoreLane, houseLane) > 2
            && laneDistance(resident, houseLane, AshoreDirector.toWorld(ENTRY_X, PORCH_Z)) > 2,
            resident.id() + " leaves Carlo's routes clear");
        for (var neighbour : neighbours)
            check(!new VillageLayout.Point(resident.x(), resident.z()).near(neighbour.position(), 3),
                resident.id() + " stages well away from the Day 3 Neighbours");
    }

    static void dayThreeHome() {
        var game = campaignDay(3);
        game.startDay();
        game.finishDay();
        game.reachShore();
        check(game.sleep(AshoreDirector.toWorld(WAKE_X, WAKE_Z)) && game.dayNumber() == 4,
            "Carlo can skip talking to Mama and sleep until Day 4");

        StoryRunner story = StoryRunner.load(3);
        AshoreDirector home = story.land(3);
        for (var neighbour : home.villageCast()) {
            float dx = AshoreDirector.FRONT_X - neighbour.x(), dz = AshoreDirector.HOUSE_Z - ENTRY_X - neighbour.z();
            check(facing(neighbour, dx, dz) > Math.hypot(dx, dz) * .999, neighbour.id() + " faces the banner");
        }
        var maria = pose(home, NpcStaging.Cast.MARIA);
        check(maria.x() == Fixture.CHAIR_BACK.x && maria.z() == Fixture.CHAIR_BACK.z
            && maria.move() == NpcStaging.Move.SIT && maria.look() == NpcStaging.Look.CARLO,
            "Maria sits at the dining table and looks at Carlo");
        var talk = task(home.tasks(), "talk-to-mama");
        check(sees(home, talk) && talk.prompt().equals("Talk to Mama") && !talk.required() && home.openingShot(talk).isEmpty()
            && home.use(talk) && story.kind() == StoryRunner.Kind.MONOLOGUE, "Talk to Mama is an optional Task");
        check(story.speaker().equals("Maria") && story.line().contains("banner's up")
            && story.line().contains("Vincent will be home soon"), "Maria tells Carlo the banner is up");
        story.advanceLine();
        check(story.speaker().equals("Carlo"), "Carlo replies");
        story.advanceLine();
        check(story.kind() == null && home.bedReady() && !home.usable().contains(talk),
            "The two-line exchange ends and bed remains available");
    }

    private static void checkGroup(java.util.List<NpcStaging.Pose> people) {
        double x = people.stream().mapToDouble(NpcStaging.Pose::x).average().orElseThrow();
        double z = people.stream().mapToDouble(NpcStaging.Pose::z).average().orElseThrow();
        for (var first : people) {
            float dx = (float)x - first.x(), dz = (float)z - first.z();
            check(facing(first, dx, dz) > Math.hypot(dx, dz) * .99, "Bystanders face the centre of their group");
            for (var second : people) if (first != second)
                check(Math.abs(Math.hypot(first.x() - second.x(), first.z() - second.z()) - 1.4) < .05,
                    "Bystanders stand about 1.4 metres apart");
        }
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
                && Math.abs(maria.z()-NEWS_SEAT_Z) > .60f && !vincent.seated(), "Mama and Carlo share the bench while Vincent stands");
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
                    float x = mark.x(i/20f), z = mark.z(i/20f);
                    boolean child = mark.person() == Person.VINCENT && (shot.equals("arrive-home") || shot.equals("birthday-at-home"));
                    float radius = child ? .15f : .25f;
                    check(expected.area.contains(x, z), shot + " position for " + mark.person() + " stays in " + expected);
                    for (Wall wall : WALLS) {
                        var a = wall.area();
                        if (wall.base() < (child ? 1.05f : 1.73f)) {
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
        var papa = first.villageCast().get(0);
        check(papa.move()==NpcStaging.Move.WALK && papa.x()>point.x(), "Papa follows Carlo along the route");
        game.moveAshore(point,0,0);
        var waiting = first.villageCast().get(0);
        check(waiting.move()==NpcStaging.Move.IDLE && papa.x()==waiting.x() && papa.z()==waiting.z(),
            "Papa holds his position when Carlo stops");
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
            for (var task : StoryRunner.load(day).land(day).tasks())
                check(reached.test(task.world()), "Day " + day + " Task " + task.id() + " is reachable");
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
        var dinner = home.tasks().get(0);
        check(home.nearest(VillageLayout.LANDING) == null, "House Tasks need Carlo nearby");
        check(sees(home, dinner) && home.openingShot(dinner).equals("dinner-news"),
            "Sitting down for dinner opens on the pan");
        var picture = task(home.artifacts(), "family-picture");
        var behindPicture = beyondOpenRoom(centre(picture), Reach.ARM);
        check(!behindPicture.isEmpty(), "The bedroom beside the family picture is walkable and within reach");
        check(behindPicture.stream().allMatch(p -> home.nearest(p) != picture),
            "The family picture cannot be inspected through the wall");
        check(sees(home, picture) && home.openingShot(picture).isEmpty(), "The picture is an Artifact");
        check(home.idleShot().equals("dinner-news"), "Maria waits on her dinner mark before the scene");
        check(home.use(dinner) && home.filming() && !home.usable().contains(dinner), "Dinner starts on interact");
        while (home.shot().equals("dinner-news")) home.advance(.1f);
        var save = java.nio.file.Files.createTempFile("house-walk", ".properties");
        try {
            game.save(save);
            GameSession resumed = GameSession.load(save);
            resumed.reachShore();
            var again = resumed.ashore();
            check(!again.filming() && again.resume().equals(dinner.world()), "Reload resumes by the finished scene's Task");
            check(again.usable().contains(dinner) && again.openingShot(dinner).equals("dinner-together"),
                "The unfinished dinner scene is still offered");
            check(again.use(dinner) && again.shot().equals("dinner-together"), "Finished scenes do not replay");
            again.advance(60f);
            check(!resumed.sleep(VillageLayout.LANDING), "Bed needs Carlo beside it");
            check(again.bedReady() && again.idleShot().equals("dinner-together"), "Bed opens after dinner");
            check(again.use(picture) && resumed.story().line().equals("Rest in peace, Pa."), "The picture prompts the line");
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
        var vincent = evening.tasks().get(0);
        check(beyondOpenRoom(centre(vincent), Reach.ARM).stream().allMatch(p -> evening.nearest(p) != vincent),
            "Vincent cannot be reached through the wall");
        var tv = evening.tasks().get(1);
        check(!evening.usable().contains(tv), "The TV waits for the brothers' talk");
        evening.use(vincent);
        evening.advance(60f);
        check(sees(evening, tv) && evening.idleShot().equals("weather-handoff"), "Then the TV unlocks");
        check(evening.houseShots().equals(java.util.List.of("brothers-catch-up", "weather-handoff", "evening-blackout")),
            "Day 4 stages the whole evening's cast");
        evening.use(tv);
        evening.advance(60f);
        check(evening.powerOut() && evening.bedReady(), "The blackout lasts until bed");
    }

    static <T extends Reach.Target> T task(java.util.List<T> targets, String id) {
        return targets.stream().filter(target -> target.id().equals(id)).findFirst()
            .orElseThrow(() -> new AssertionError("Missing " + id));
    }

    /** The centre of a house object's footprint, in village metres. */
    static VillageLayout.Point centre(Reach.Target target) {
        return AshoreDirector.toWorld(target.bounds().x(), target.bounds().z());
    }

    /** Camera yaw, pitch and eye height that look from a Task or Artifact's standing place at its centre. */
    static float[] view(Reach.Target target, int day) {
        var at = target.standing();
        float eye = Reach.eye(day) + (target.place().indoors() ? SLAB : VillageLayout.ground(at.x(), at.z()));
        float[] aim = Reach.aim(target.place(), at.x(), eye, at.z(), target.bounds());
        return new float[] {aim[0], aim[1], eye};
    }

    /** Carlo stands at a Task or Artifact's place, looks at it and interacts. */
    static boolean use(MorningDirector morning, Reach.Target target) {
        float[] view = view(target, morning.day());
        return morning.use(target.world(), view[0], view[1], view[2]);
    }

    static boolean sees(MorningDirector morning, Reach.Target target) {
        float[] view = view(target, morning.day());
        var sight = morning.sight(target.world(), view[0], view[1], view[2]);
        return sight != null && sight.looking() && sight.target().equals(target);
    }

    static boolean sees(AshoreDirector home, Reach.Target target) {
        float[] view = view(target, home.day());
        var sight = home.sight(target.world(), view[0], view[1], view[2]);
        return sight != null && sight.looking() && sight.target().equals(target);
    }

    private static boolean free(float x, float z) {
        return VillageLayout.walkable(x, z) && AshoreDirector.allowsWalking(x, z);
    }

    /** Walkable points within reach of a living/dining/kitchen object but past that open room's walls. */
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

    /** Augustin is Papa (or Pa) and Maria is Mama (or Ma) in every line; he speaks only on Day 1. */
    public static void papaAndMamaNames() throws java.io.IOException {
        var oldNames = java.util.regex.Pattern.compile("\\b(?:tatay|tay|nanay|nay)\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
        var living = java.util.regex.Pattern.compile("\\b(?:augustin|father|dad)\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
        for (int day = 1; day <= 5; day++) {
            var script = AugustinVoice.loadScript(day);
            for (String key : script.stringPropertyNames()) {
                String value = script.getProperty(key);
                check(!oldNames.matcher(value).find(), "Day " + day + " " + key + " still says Tatay or Nanay: " + value);
                if (day > 1) check(!living.matcher(value).find(), "Papa speaks or is named after Day 1: " + key + "=" + value);
            }
        }
        var day2 = AugustinVoice.loadScript(2);
        check(day2.getProperty("day.story").startsWith("A year after Papa's death"), "Day 2 marks Papa's death");
    }

    public static void weatherBeforeRadio() throws java.io.IOException {
        GameSession game = new GameSession(31);
        game.startPracticeDay(5);
        game.startDay();
        check(game.weatherLabel().equals("Calm and dry"), "Day 5 HUD starts with a dry dawn");
        var stormName = java.util.regex.Pattern.compile("\\b(?:typhoon|mariana)\\b",
            java.util.regex.Pattern.CASE_INSENSITIVE);
        var script = AugustinVoice.loadScript(5);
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
        var tv = film.tasks().stream().filter(film::watchingNews).findFirst().orElseThrow();
        var game = new GameSession(31);
        var benchFront = AshoreDirector.toWorld(NEWS_APPROACH_X, NEWS_SEAT_Z);
        for (int ix = 8; ix <= 34; ix++) for (int iz = -28; iz <= -4; iz++) {
            float x = ix*.1f, z = iz*.1f;
            var point = AshoreDirector.toWorld(x, z);
            if (!inside(x,z) || !open(x,z) || !Reach.inReach(tv, point)) continue;
            var route = game.houseRoute(point, NEWS_APPROACH_X, NEWS_SEAT_Z);
            check(!route.isEmpty(), "Carlo can walk to the bench from " + x + ", " + z);
            for (var target : route) point = game.moveAshore(point, target.x()-point.x(), target.z()-point.z());
            check(point.near(benchFront, .02f), "The route to the bench avoids furniture from " + x + ", " + z);
        }
        int broadcasts = 0;
        boolean showsUnknownFish = false;
        String lastScene = "";
        for (var task : film.tasks()) {
        film.use(task);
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
        if (task.id().equals("vincent")) check(film.tvText().equals("EVENING NEWS"), "The TV stays on while Carlo walks to the bench");
        if (task.id().equals("tv")) check(film.tvText().isEmpty(), "The power stays out after the scene");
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
        film.use(film.tasks().get(0));
        while (film.shot().equals("dinner-news")) film.advance(.1f);
        var save = java.nio.file.Files.createTempFile("shore-story", ".properties");
        try {
            game.save(save);
            GameSession resumed = GameSession.load(save);
            resumed.reachShore();
            resumed.ashore().use(resumed.ashore().tasks().get(0));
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
        story.fire(Task.TRIGGER + "dinner");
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
