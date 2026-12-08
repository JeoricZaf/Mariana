package com.mariana.model;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.mariana.model.HouseChores.Station;
import com.mariana.model.NpcStaging.Look;
import com.mariana.model.NpcStaging.Move;
import com.mariana.model.NpcStaging.Pose;
import com.mariana.model.VillageLayout.Point;

/** Maria's house chores and the village routines: varied, responsive, and clear of every obstacle. */
final class NpcRoutineChecks {
    private static final float FRAME = 1 / 30f;
    private static final Point OUTDOORS = AshoreDirector.toWorld(HousePlan.ENTRY_X, HousePlan.PORCH_Z + 1.2f);

    /** Morning: chores before breakfast, back to her mark when Carlo comes, the film's mark, then tidying. */
    static void mariaMorningChores() {
        for (int day = 1; day <= 5; day++) {
            var game = StoryRunnerChecks.campaignDay(day);
            check(game.wakeForMorning(), "Day " + day + " starts its Morning");
            var morning = game.morning();
            for (int i = 0; i < 40 && (morning.cutsceneActive() || game.story().kind() != null); i++) morning.advance(15);
            check(!morning.cutsceneActive() && game.story().kind() == null, "Day " + day + ": the wake-up ends");
            var scripted = NpcStaging.maria(NpcStaging.scriptedHouse(morning));
            check(NpcStaging.maria(NpcStaging.house(morning)).equals(scripted),
                "Day " + day + ": Maria starts the Morning on her scripted mark");

            morning.follow(OUTDOORS);
            var before = run(morning::tend, () -> NpcStaging.house(morning), morning.chores(), 110, morning.spots(), day);
            check(before.stations.containsAll(EnumSet.of(Station.COUNTER, Station.FRIDGE, Station.TABLE)),
                "Day " + day + ": before breakfast Maria cooks, checks the fridge and lays the table " + before.stations);
            check(Set.copyOf(HouseChores.BEFORE.stream().map(HouseChores.Task::station).filter(s -> s != null).toList())
                .containsAll(before.stations), "Day " + day + ": only pre-meal stations before breakfast");
            check(before.moves.containsAll(EnumSet.of(Move.WALK, Move.HOLD, Move.PLACE)),
                "Day " + day + ": the pre-meal chores vary her clips " + before.moves);

            // Carlo comes to the table: she returns to her mark and turns to him.
            var breakfast = spot(morning.spots(), "breakfast");
            awayFromMark(morning::tend, morning.chores());
            morning.follow(breakfast.world());
            for (int i = 0; i < 30 * 12 && !morning.chores().atAnchor(); i++) morning.tend(FRAME);
            morning.tend(FRAME);
            var waiting = NpcStaging.maria(NpcStaging.house(morning));
            check(morning.chores().atAnchor() && waiting.x() == scripted.x() && waiting.z() == scripted.z()
                && waiting.look() == Look.CARLO, "Day " + day + ": Maria waits at her mark and looks at Carlo");
            check(morning.nearbySpot(breakfast.world()) == breakfast, "Day " + day + ": the breakfast Spot stays usable");

            check(morning.useSpot(breakfast.world()) && morning.cutsceneActive(), "Day " + day + ": breakfast starts");
            check(NpcStaging.maria(NpcStaging.house(morning)).equals(NpcStaging.maria(NpcStaging.scriptedHouse(morning))),
                "Day " + day + ": the breakfast film holds Maria's scripted pose");
            morning.tend(FRAME);
            check(NpcStaging.maria(NpcStaging.house(morning)).equals(NpcStaging.maria(NpcStaging.scriptedHouse(morning))),
                "Day " + day + ": a tick during the film keeps her scripted");
            for (int i = 0; i < 40 && (morning.cutsceneActive() || game.story().kind() != null); i++) morning.advance(15);

            morning.follow(OUTDOORS);
            if (day == 3) {
                var banner = spot(morning.spots(), "banner");
                check(morning.useSpot(banner.world()), "Day 3: the banner film starts");
                for (int i = 0; i < 40 && (morning.cutsceneActive() || game.story().kind() != null); i++) morning.advance(15);
                morning.follow(OUTDOORS);
            }
            var after = run(morning::tend, () -> NpcStaging.house(morning), morning.chores(), 150, morning.spots(), day);
            check(after.stations.size() >= 3 && after.stations.contains(Station.COUNTER)
                && after.stations.contains(Station.FRIDGE), "Day " + day + ": after breakfast she clears and tidies " + after.stations);
            check(after.moves.contains(Move.CARRY) && after.moves.contains(Move.PLACE),
                "Day " + day + ": she carries dishes and puts things away " + after.moves);
            check(!after.stations.equals(before.stations) || !after.moves.equals(before.moves),
                "Day " + day + ": tidying differs from the pre-meal chores");
        }

        // Carlo stepping into her path stops her; she turns to him and resumes once he moves on.
        var game = StoryRunnerChecks.campaignDay(2);
        game.wakeForMorning();
        var morning = game.morning();
        for (int i = 0; i < 40 && (morning.cutsceneActive() || game.story().kind() != null); i++) morning.advance(15);
        check(morning.useSpot(spot(morning.spots(), "breakfast").world()), "Day 2: breakfast first");
        for (int i = 0; i < 40 && (morning.cutsceneActive() || game.story().kind() != null); i++) morning.advance(15);
        morning.follow(OUTDOORS);
        var chores = morning.chores();
        for (int i = 0; i < 30 * 60 && !(chores.station() != null && walking(morning)
                && !chores.station().at().near(new Point(chores.x(), chores.z()), .3f)); i++) morning.tend(FRAME);
        check(walking(morning), "Maria walks between chores");
        float x = chores.x(), z = chores.z();
        var close = new Point(x + .9f, z);
        if (!HousePlan.inside(close.x(), close.z())) close = new Point(x - .9f, z);
        morning.follow(AshoreDirector.toWorld(close.x(), close.z()));
        for (int i = 0; i < 60; i++) morning.tend(FRAME);
        var paused = NpcStaging.maria(NpcStaging.house(morning));
        check(paused.x() == x && paused.z() == z && paused.move() == Move.IDLE && paused.look() == Look.CARLO,
            "Maria stops and looks at Carlo when he comes close: " + paused + " from " + x + "," + z);
        double facing = Math.sin(Math.toRadians(paused.yaw())) * (close.x() - x) + Math.cos(Math.toRadians(paused.yaw())) * (close.z() - z);
        check(facing > .85 * Math.hypot(close.x() - x, close.z() - z), "Maria turns toward Carlo");
        morning.follow(OUTDOORS);
        for (int i = 0; i < 30 * 4; i++) morning.tend(FRAME);
        check(chores.x() != x || chores.z() != z, "Maria goes back to her chores when Carlo moves on");
    }

    /** Ashore: Day 2 cooking and clearing around dinner, Day 3 talking where she stands, Day 4 near Vincent, Day 1 held. */
    static void mariaAshoreChores() {
        var story = StoryRunner.load(2);
        var home = story.land(2);
        home.follow(VillageLayout.LANDING, OUTDOORS);
        var scripted = NpcStaging.maria(NpcStaging.scriptedHouse(home));
        check(NpcStaging.maria(home.houseCast()).equals(scripted), "Day 2: Maria starts at her dinner chair");
        var before = run(home::tend, home::houseCast, home.chores(), 110, home.spots(), 2);
        check(before.stations.contains(Station.COUNTER) && before.moves.contains(Move.HOLD),
            "Day 2: Maria cooks before dinner " + before.stations);
        var dinner = spot(home.spots(), "dinner");
        home.follow(OUTDOORS, dinner.world());
        for (int i = 0; i < 30 * 12 && !home.chores().atAnchor(); i++) home.tend(FRAME);
        check(home.chores().atAnchor() && NpcStaging.maria(home.houseCast()).seating() > 0,
            "Day 2: Maria sits back down when Carlo comes to the table");
        check(home.use(dinner) && home.filming(), "Day 2: dinner starts");
        home.tend(FRAME);
        check(NpcStaging.maria(home.houseCast()).equals(NpcStaging.maria(NpcStaging.scriptedHouse(home))),
            "Day 2: the dinner film holds her scripted pose");
        while (home.filming()) home.advance(home.lineDuration() + .01f);
        home.follow(dinner.world(), OUTDOORS);
        var after = run(home::tend, home::houseCast, home.chores(), 150, home.spots(), 2);
        check(after.stations.contains(Station.TABLE) && after.moves.contains(Move.CARRY),
            "Day 2: Maria clears the table after dinner " + after.stations);

        var three = StoryRunner.load(3);
        var evening = three.land(3);
        evening.follow(VillageLayout.LANDING, OUTDOORS);
        awayFromMark(evening::tend, evening.chores());
        var talk = spot(evening.spots(), "talk-to-mama");
        check(evening.use(talk) && three.speaker().equals("Maria"), "Day 3: Mama starts talking");
        var at = new Point(evening.chores().x(), evening.chores().z());
        evening.follow(OUTDOORS, talk.world());
        for (int i = 0; i < 30; i++) evening.tend(FRAME);
        var talking = NpcStaging.maria(evening.houseCast());
        check(talking.x() == at.x() && talking.z() == at.z() && talking.look() == Look.CARLO
            && (talking.move() == Move.TALK || talking.move() == Move.SIT_TALK), "Day 3: Mama talks from where she works");
        while (three.kind() != null) three.advanceLine();
        evening.follow(talk.world(), OUTDOORS);
        var tidy = run(evening::tend, evening::houseCast, evening.chores(), 120, evening.spots(), 3);
        check(tidy.stations.size() >= 3, "Day 3: after the talk Maria tidies " + tidy.stations);

        var four = StoryRunner.load(4).land(4);
        four.follow(VillageLayout.LANDING, OUTDOORS);
        var waiting = run(four::tend, four::houseCast, four.chores(), 120, four.spots(), 4);
        check(waiting.stations.size() >= 2 && !waiting.stations.contains(Station.COUNTER),
            "Day 4: Maria works around Vincent and his Spot " + waiting.stations);
        four.use(spot(four.spots(), "vincent"));
        while (four.filming()) four.advance(four.lineDuration() + .01f);
        four.use(spot(four.spots(), "tv"));
        while (four.filming()) four.advance(four.lineDuration() + .01f);
        check(four.powerOut(), "Day 4: the blackout follows the news");
        for (int i = 0; i < 30 * 20; i++) four.tend(FRAME);
        check(NpcStaging.maria(four.houseCast()).equals(NpcStaging.maria(NpcStaging.scriptedHouse(four))),
            "Day 4: in the blackout Maria stays on the bench");

        var first = StoryRunner.load(1).land(1);
        first.enterFirstHome();
        while (first.filming()) first.advance(first.lineDuration() + .01f);
        first.follow(VillageLayout.LANDING, OUTDOORS);
        for (int i = 0; i < 30 * 30; i++) first.tend(FRAME);
        check(NpcStaging.maria(first.houseCast()).equals(NpcStaging.maria(NpcStaging.scriptedHouse(first))),
            "Day 1: the birthday keeps Maria with the cake");
    }

    /** Bystanders vary by day, phase, weather and time; every sampled mark stays clear. */
    static void villageVariety() {
        var neighbours = new ArrayList<>(StoryRunner.load(3).land(3).neighbours());
        for (float[] mark : new float[][]{{-16, 11}, {-16, 9}, {-16.85f, 14.65f}})
            neighbours.add(new AshoreDirector.Neighbour("morning", "Morning", new Point(mark[0], mark[1])));
        var layouts = new HashSet<String>();
        for (int day = 1; day <= 5; day++) {
            for (boolean morning : new boolean[]{false, true}) {
                for (boolean dry : new boolean[]{true, false}) {
                    var ids = ids(NpcStaging.bystanders(day, dry, morning, 0));
                    var moves = EnumSet.noneOf(Move.class);
                    var start = new HashMap<String, Point>();
                    var moved = new HashSet<String>();
                    for (float clock = 0; clock < 150; clock += .5f) {
                        var people = NpcStaging.bystanders(day, dry, morning, clock);
                        check(ids(people).equals(ids), "Day " + day + ": the same Bystanders stay out all " + phase(morning));
                        for (var person : people) {
                            check(NpcStaging.supports(person.model(), person.move()),
                                person.id() + " has the " + person.move() + " clip");
                            StoryRunnerChecks.checkBystanderMark(person, neighbours);
                            moves.add(person.move());
                            var first = start.putIfAbsent(person.id(), new Point(person.x(), person.z()));
                            if (first != null && !first.near(new Point(person.x(), person.z()), .01f)) moved.add(person.id());
                        }
                    }
                    if (ids.isEmpty()) continue;
                    check(moves.size() >= 2, "Day " + day + " " + phase(morning) + ": Bystanders change what they do " + moves);
                    if (dry && !morning && day >= 2) {
                        check(moves.size() >= 6 && moved.size() >= 2,
                            "Day " + day + ": several Bystanders walk and many clips play " + moves + " " + moved);
                        layouts.add(NpcStaging.bystanders(day, true, false, 0).stream()
                            .map(p -> p.id() + Math.round(p.x()) + "," + Math.round(p.z())).sorted().toList().toString());
                    }
                    if (!dry) for (var person : NpcStaging.bystanders(day, false, morning, 0))
                        check(person.x() > -31.6f && person.x() < -20.6f && Math.abs(person.z()) < 9,
                            person.id() + " shelters under the boathouse roof in the rain");
                    if (!dry && !morning) check(ids(NpcStaging.bystanders(day, true)).containsAll(ids),
                        "Day " + day + ": the rain shelter uses Bystanders already loaded for the day");
                }
            }
            check(!NpcStaging.bystanders(day, true, true, 0).isEmpty(), "Day " + day + ": the shore crews work before dawn");
        }
        check(layouts.size() == 3, "Days 2-4 each place their Bystanders differently");

        var shop = VillageLayout.SHOP;
        for (int day = 1; day <= 4; day++) {
            var moves = EnumSet.noneOf(Move.class);
            for (float clock = 0; clock < 60; clock += .5f) {
                var mechanic = NpcStaging.boatMechanic(day, VillageLayout.LANDING, clock);
                check(mechanic.x() == shop.x() && mechanic.z() == shop.z() && mechanic.look() == Look.AHEAD
                    && NpcStaging.supports(mechanic.model(), mechanic.move()), "The mechanic works at the upgrade trigger");
                moves.add(mechanic.move());
                var near = NpcStaging.boatMechanic(day, new Point(shop.x() + 1.5f, shop.z()), clock);
                check(near.move() == Move.IDLE && near.look() == Look.CARLO && Math.abs(near.yaw() - 90) < .01f,
                    "The mechanic stands and faces Carlo at the upgrade trigger");
            }
            check(moves.containsAll(EnumSet.of(Move.KNEEL, Move.HOLD, Move.IDLE)), "The mechanic kneels, inspects and holds tools " + moves);
        }
    }

    /** Neighbours do small chores, keep their trigger marks, and stop for Carlo. */
    static void neighbourChores() {
        var story = StoryRunner.load(3);
        var home = story.land(3);
        home.follow(VillageLayout.LANDING, VillageLayout.LANDING);
        var moves = EnumSet.noneOf(Move.class);
        var rosaSteps = new HashSet<Point>();
        for (int i = 0; i < 30 * 40; i++) {
            home.tend(FRAME);
            for (var pose : home.villageCast()) {
                var neighbour = home.neighbours().stream().filter(n -> n.id().equals(pose.id())).findFirst().orElseThrow();
                check(pose.move() != Move.TALK && NpcStaging.supports(pose.model(), pose.move()),
                    pose.id() + " keeps quiet and uses her own clips");
                check(new Point(pose.x(), pose.z()).near(neighbour.position(), VillageRoutines.ROSA_PACE + .01f)
                    && VillageLayout.walkable(pose.x(), pose.z()) && AshoreDirector.allowsWalking(pose.x(), pose.z()),
                    pose.id() + " stays on walkable ground by her mark");
                moves.add(pose.move());
                if (pose.id().equals("rosa")) rosaSteps.add(new Point(Math.round(pose.x() * 10), Math.round(pose.z() * 10)));
            }
        }
        check(moves.containsAll(EnumSet.of(Move.IDLE, Move.PLACE, Move.HOLD, Move.WALK)), "Neighbours keep busy " + moves);
        check(rosaSteps.size() > 2, "Rosa paces a step from her mark");
        var lina = home.neighbours().stream().filter(n -> n.id().equals("lina")).findFirst().orElseThrow();
        var visitor = new Point(lina.position().x() + 1.2f, lina.position().z());
        home.follow(VillageLayout.LANDING, visitor);
        home.tend(FRAME);
        var stopped = home.villageCast().stream().filter(p -> p.id().equals("lina")).findFirst().orElseThrow();
        for (int i = 0; i < 90; i++) home.tend(FRAME);
        var still = home.villageCast().stream().filter(p -> p.id().equals("lina")).findFirst().orElseThrow();
        check(still.move() == Move.IDLE && still.look() == Look.CARLO && still.x() == stopped.x() && still.z() == stopped.z(),
            "Lina stops and looks at Carlo while he is close");
        check(home.nearby(visitor, false) == lina, "Lina's trigger still answers at her mark");
        check(home.talk(visitor, false), "Carlo can still talk to Lina");
        var speaking = home.villageCast().stream().filter(p -> p.move() == Move.TALK).toList();
        check(speaking.size() == 1 && speaking.get(0).id().equals("lina") && speaking.get(0).look() == Look.CARLO,
            "Only the Neighbour Carlo talks to speaks");

        for (int day = 2; day <= 5; day++) {
            var game = StoryRunnerChecks.campaignDay(day);
            game.wakeForMorning();
            var morning = game.morning();
            var seen = EnumSet.noneOf(Move.class);
            for (int i = 0; i < 30 * 30; i++) {
                morning.tend(FRAME);
                var pose = morning.neighbourPose();
                check(pose.x() == morning.neighbour().position().x() && pose.z() == morning.neighbour().position().z()
                    && pose.move() != Move.TALK && NpcStaging.supports(pose.model(), pose.move()),
                    "Day " + day + ": the Morning Neighbour works in place until she greets Carlo");
                seen.add(pose.move());
            }
            check(seen.size() >= 2, "Day " + day + ": the Morning Neighbour changes what she does " + seen);
        }
    }

    private record Sample(Set<Station> stations, Set<Move> moves) {}

    /** Tick a house for some seconds; every frame Maria must stand on open floor clear of doors and family. */
    private static Sample run(java.util.function.Consumer<Float> tend, java.util.function.Supplier<NpcStaging.House> house,
                              HouseChores chores, float seconds, List<AshoreDirector.Spot> spots, int day) {
        var stations = EnumSet.noneOf(Station.class);
        var moves = EnumSet.noneOf(Move.class);
        for (int i = 0; i < seconds / FRAME; i++) {
            tend.accept(FRAME);
            var cast = house.get();
            var maria = NpcStaging.maria(cast);
            check(NpcStaging.supports(maria.model(), maria.move()), "Day " + day + ": Maria has the " + maria.move() + " clip");
            moves.add(maria.move());
            if (chores.station() != null) stations.add(chores.station());
            if (maria.seating() > 0) continue;
            check(HousePlan.inside(maria.x(), maria.z()) && HousePlan.open(maria.x(), maria.z()) && maria.x() < 3.46f,
                "Day " + day + ": Maria stays on open floor in the main room at " + maria.x() + "," + maria.z());
            check(!HouseChores.doorway(maria.x(), maria.z()), "Day " + day + ": Maria keeps the front door clear");
            for (var door : HousePlan.Door.values())
                check(door.blocks(maria.x(), maria.z(), 0) == false && door.blocks(maria.x(), maria.z(), HousePlan.Door.OPEN_ANGLE) == false,
                    "Day " + day + ": Maria keeps clear of the " + door.label);
            for (var other : cast.people()) if (other.cast() != NpcStaging.Cast.MARIA)
                check(Math.hypot(other.x() - maria.x(), other.z() - maria.z()) >= .49, "Day " + day + ": Maria walks around " + other.id());
            var station = chores.station();
            if (station != null && station.at().near(new Point(maria.x(), maria.z()), .01f))
                for (var spot : spots)
                    check(Math.hypot(spot.x() - maria.x(), spot.z() - maria.z()) >= .44,
                        "Day " + day + ": Maria does not work on top of the " + spot.id() + " Spot");
        }
        return new Sample(stations, moves);
    }

    private static void awayFromMark(java.util.function.Consumer<Float> tend, HouseChores chores) {
        for (int i = 0; i < 30 * 30 && (chores.atAnchor() || chores.station() == null); i++) tend.accept(FRAME);
        check(!chores.atAnchor(), "Maria leaves her mark for her chores");
    }

    private static boolean walking(MorningDirector morning) {
        var move = NpcStaging.maria(NpcStaging.house(morning)).move();
        return move == Move.WALK || move == Move.CARRY;
    }

    private static AshoreDirector.Spot spot(List<AshoreDirector.Spot> spots, String id) {
        return spots.stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
    }

    private static Set<String> ids(List<Pose> people) {
        var ids = people.stream().map(Pose::id).collect(Collectors.toSet());
        check(ids.size() == people.size(), "Each Bystander appears once");
        return ids;
    }

    private static String phase(boolean morning) { return morning ? "Morning" : "Ashore"; }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private NpcRoutineChecks() {}
}
