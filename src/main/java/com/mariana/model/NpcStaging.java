package com.mariana.model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static com.mariana.model.HousePlan.*;

/** Acting cues and blocking shared by the house, village and shore films. */
public final class NpcStaging {
    public enum Cast { MARIA, VINCENT, AUGUSTIN, NEIGHBOUR }
    public enum Look { AHEAD, CARLO, MARIA, VINCENT, AUGUSTIN, CAKE, NOTEBOOK, TELEVISION }
    public enum Cake { ABSENT, HELD, ON_TABLE }
    public enum Move {
        IDLE("idle-subtle"), TALK("idle-talking"), WALK("walk"), TURN("turn-right-90"),
        SIT("sitting-idle"), SIT_DOWN("sitting-enter"), SIT_TALK("sitting-talking"),
        JOG("jog"), HOLD("hold"), CARRY("walk-carry"), PLACE("place"),
        FOLD_ARMS("idle-foldarms"), LISTEN("idle-listening"), NOD("head-nod"), GREET("greeting"),
        CROUCH("crouch-idle"), SIT_GROUND("sit-ground-idle"), KNEEL("fixing-kneeling"),
        WALK_RELAXED("walk-relaxed"), SLEEP("sleeping"),
        /** A knee-bent squat to the ground and back up; a timed action like PLACE. */
        PICKUP("pick-up");

        public final String clip;
        Move(String clip) { this.clip = clip; }
    }

    /** Phases from -1 to -2 loop from offsets of 0 to 1. Nonnegative phases sample a timed action. */
    public record Pose(String id, Cast cast, String model, float x, float z, float yaw,
                       float seating, Move move, float phase, Look look) {}
    public record House(List<Pose> people, Cake cake) {}

    private static final Set<Move> FAMILY_MOVES = EnumSet.range(Move.IDLE, Move.PLACE);
    private static final Set<Move> BYSTANDER_MOVES = EnumSet.complementOf(EnumSet.of(Move.SLEEP, Move.PICKUP));

    /** The clips a character model carries. Maria, the Neighbours and Augustin have only the family set. */
    public static Set<Move> moves(String model) {
        return switch (model) {
            case "ecru-sando", "ochre-tee", "sea-glass-dress", "brick-jersey", "indigo-blouse" -> BYSTANDER_MOVES;
            // The shore crews and the boat mechanic set things down on the ground with a real squat.
            case "silt-shirt" -> union(BYSTANDER_MOVES, Move.PICKUP);
            case "pandan-brim", "salt-towel" -> union(FAMILY_MOVES, Move.PICKUP);
            case "vincent-child" -> union(FAMILY_MOVES, Move.SIT_GROUND);
            case "vincent", "vincent-shorts" -> union(FAMILY_MOVES, Move.SLEEP);
            default -> FAMILY_MOVES;
        };
    }

    public static boolean supports(String model, Move move) { return moves(model).contains(move); }

    private static Set<Move> union(Set<Move> base, Move extra) {
        var moves = EnumSet.copyOf(base);
        moves.add(extra);
        return moves;
    }

    public static String model(Cast cast, String id, int day) {
        return switch (cast) {
            case MARIA -> day == 1 ? "maria-day1" : "maria";
            case VINCENT -> switch (day) {
                case 1 -> "vincent-child";
                case 5 -> "vincent-shorts";
                default -> "vincent";
            };
            case AUGUSTIN -> {
                if (day != 1) throw new IllegalArgumentException("Augustin appears only on Day 1");
                yield "fisherman-ashore";
            }
            case NEIGHBOUR -> switch (id) {
                case "lina" -> "fish-seller";
                case "rosa" -> "madder-wrap";
                case "beto" -> "dock-worker";
                default -> id;
            };
        };
    }

    public static final float MORNING_MARIA_X = 1.53f, MORNING_MARIA_Z = -3.83f;
    public static final float MORNING_VINCENT_X = 1.36f, MORNING_VINCENT_Z = -1.20f;
    public static final float EARLY_VINCENT_X = 3.17f, EARLY_VINCENT_Z = -1.97f;
    public static final float WAKE_AUGUSTIN_X = Door.X - .14f, WAKE_AUGUSTIN_Z = WAKE_Z;

    // The fitted clip puts the hips .065 m and the heels .051 m below its origin.
    public static final float SLEEPING_VINCENT_Y = PARENTS_BED_MATTRESS_Y + .09f;
    private static final float CAKE_RELEASE_TIME = 2.286f;

    /** The Morning house: the scripted marks, with Maria at her chores while no film holds her. */
    public static House house(MorningDirector morning) {
        House scripted = scriptedHouse(morning);
        return morning.choresHeld() ? scripted : withChores(scripted, morning.chores());
    }

    static House withChores(House scripted, HouseChores chores) {
        var people = new ArrayList<Pose>(scripted.people().size());
        for (Pose pose : scripted.people()) people.add(pose.cast() == Cast.MARIA ? chores.pose(pose) : pose);
        return new House(List.copyOf(people), scripted.cake());
    }

    static Pose maria(House house) {
        return house.people().stream().filter(pose -> pose.cast() == Cast.MARIA).findFirst().orElse(null);
    }

    static House scriptedHouse(MorningDirector morning) {
        var people = new ArrayList<Pose>();
        if (morning.day() == 1) {
            if (morning.home(Cast.MARIA))
                people.add(morningPerson(morning, Cast.MARIA, MORNING_MARIA_X, MORNING_MARIA_Z, 20, 0));
            if (morning.home(Cast.VINCENT))
                people.add(morningPerson(morning, Cast.VINCENT, MORNING_VINCENT_X, MORNING_VINCENT_Z, 180, -1));
            if (morning.withPapa() && morning.scene().equals("morning-wake")) {
                float t = morning.augustinExitProgress();
                float x = lerp(WAKE_AUGUSTIN_X, ENTRY_X, fraction(t / .48f));
                float z = lerp(WAKE_AUGUSTIN_Z, .08f, fraction((t - .48f) / .52f));
                boolean leaving = morning.augustinLeaving();
                float yaw = leaving ? (t < .48f ? angle(90, 270, ease(t / .13f))
                    : angle(270, 0, ease((t - .48f) / .13f))) : 90;
                Move move = leaving ? Move.WALK : morning.speaking(Cast.AUGUSTIN) ? Move.TALK : Move.IDLE;
                String id = "morning-augustin";
                people.add(new Pose(id, Cast.AUGUSTIN, model(Cast.AUGUSTIN, id, morning.day()),
                    x, z, yaw, 0, move, -1,
                    leaving ? Look.AHEAD : Look.CARLO));
            }
        } else {
            if (morning.home(Cast.MARIA))
                people.add(morningPerson(morning, Cast.MARIA, Fixture.CHAIR_BACK.x, Fixture.CHAIR_BACK.z, 0, 1));
            if (morning.home(Cast.VINCENT) && morning.day() == 5) {
                String id = "morning-VINCENT";
                people.add(new Pose(id, Cast.VINCENT, model(Cast.VINCENT, id, morning.day()),
                    Fixture.PARENTS_BED.x + .06f, Fixture.PARENTS_BED.z, -90, 0, Move.SLEEP, -1, Look.AHEAD));
            } else if (morning.home(Cast.VINCENT)) {
                people.add(morningPerson(morning, Cast.VINCENT, EARLY_VINCENT_X, EARLY_VINCENT_Z, -20, 0));
            }
        }
        return new House(List.copyOf(people), Cake.ABSENT);
    }

    private static Pose morningPerson(MorningDirector morning, Cast cast, float x, float z,
                                      float yaw, float seating) {
        boolean speaking = morning.speaking(cast);
        Move move = seating < 0 ? Move.SIT_GROUND
            : seating == 0 ? speaking ? Move.TALK : Move.IDLE : speaking ? Move.SIT_TALK : Move.SIT;
        String scene = morning.scene();
        boolean withCarlo = speaking || (cast == Cast.MARIA
            ? "breakfast".equals(scene) || "banner".equals(scene)
            : "vincent".equals(scene));
        String id = "morning-" + cast.name();
        return new Pose(id, cast, model(cast, id, morning.day()), x, z, yaw, seating, move, -1,
            withCarlo ? Look.CARLO : Look.AHEAD);
    }

    public static Pose shoreAugustin(MorningDirector morning) {
        VillageLayout.Point mark = MorningDirector.AUGUSTIN_AT_SHORE;
        Move move = morning.speaking(Cast.AUGUSTIN) ? Move.TALK : Move.IDLE;
        String id = "morning-shore-augustin";
        return new Pose(id, Cast.AUGUSTIN, model(Cast.AUGUSTIN, id, morning.day()),
            mark.x(), mark.z(), 255, 0, move, -1, Look.CARLO);
    }

    /** The Ashore Bystanders as they stand when Carlo lands; everyone a day can show, for loading. */
    public static List<Pose> bystanders(int day, boolean dry) {
        return VillageRoutines.bystanders(day, dry, false, 0);
    }

    /** Bystanders for a day and phase at a clock in seconds; rain shelters a few under the boathouse roof. */
    public static List<Pose> bystanders(int day, boolean dry, boolean morning, float clock) {
        return VillageRoutines.bystanders(day, dry, morning, clock);
    }

    public static Pose boatMechanic(int day, VillageLayout.Point carlo) {
        return boatMechanic(day, carlo, 0);
    }

    /** The mechanic works at the upgrade trigger, and stands to face Carlo when he is in reach. */
    public static Pose boatMechanic(int day, VillageLayout.Point carlo, float clock) {
        return VillageRoutines.boatMechanic(day, carlo, clock);
    }

    /** The Ashore house: the scripted marks, with Maria at her chores while no film holds her. */
    static House house(AshoreDirector director) {
        House scripted = scriptedHouse(director);
        return director.choresHeld() ? scripted : withChores(scripted, director.chores());
    }

    static House scriptedHouse(AshoreDirector director) {
        boolean filming = director.filming();
        String shot = filming ? director.shot() : director.idleShot();
        float time = filming ? director.shotTime() : 60;
        int line = director.lineIndex();
        var marks = new EnumMap<Person, Mark>(Person.class);
        if (director.day() == 3) marks.put(Person.MARIA, DINNER_MARIA);
        for (String id : director.houseShots()) for (Mark mark : STAGING.get(id)) marks.putIfAbsent(mark.person(), mark);
        for (Mark mark : STAGING.getOrDefault(shot, List.of())) marks.put(mark.person(), mark);
        Cake cake = switch (shot) {
            case "arrive-home" -> Cake.HELD;
            case "birthday-at-home" -> time < CAKE_RELEASE_TIME ? Cake.HELD : Cake.ON_TABLE;
            default -> Cake.ABSENT;
        };
        var people = new ArrayList<Pose>(marks.size());
        for (Mark mark : marks.values()) {
            Cast cast = Cast.valueOf(mark.person().name());
            float x = mark.x(ease(time / 2.15f)), z = mark.z(ease(time / 2.15f)), yaw = mark.yaw();
            float phase = -1, seating = mark.seated() ? 1 : 0;
            boolean speaking = filming && director.speaker().equalsIgnoreCase(cast.name());
            Move move = mark.seated() ? speaking ? Move.SIT_TALK : Move.SIT : speaking ? Move.TALK : Move.IDLE;
            Look look = Look.CARLO;
            if (mark.startZ() != mark.z()) {
                yaw = angle(180, yaw, ease((time - 1.45f) / .70f));
                if (time < 2.15f) move = Move.WALK;
            }
            switch (shot) {
                case "arrive-home" -> {
                    if (cast == Cast.MARIA) move = Move.HOLD;
                    if (cast == Cast.AUGUSTIN && line == 0) look = Look.MARIA;
                }
                case "birthday-at-home" -> {
                    Mark from = STAGING.get("arrive-home").stream()
                        .filter(previous -> previous.person() == mark.person()).findFirst().orElseThrow();
                    switch (cast) {
                        case AUGUSTIN -> yaw = angle(from.yaw(), yaw, ease(time / .65f));
                        case MARIA -> {
                            x = lerp(from.x(), mark.x(), ease((time - .30f) / 1.25f));
                            z = lerp(from.z(), mark.z(), ease(time / 1.25f));
                            yaw = angle(from.yaw(), mark.yaw(), ease((time - .4f) / 1.28f));
                            if (time < 1.85f) move = Move.CARRY;
                            else if (time < 2.83f) {
                                move = Move.PLACE;
                                phase = fraction((time - 1.85f) / .98f);
                            }
                            if (time < CAKE_RELEASE_TIME) look = Look.CAKE;
                        }
                        case VINCENT -> yaw = angle(from.yaw(), yaw, ease(time / .70f));
                        default -> { }
                    }
                    if (cast != Cast.MARIA && line == 0) look = Look.MARIA;
                    if (cast != Cast.AUGUSTIN && line == 1) look = Look.AUGUSTIN;
                    if (cast != Cast.VINCENT && line == 2) look = Look.VINCENT;
                }
                case "brothers-catch-up" -> {
                    if (cast == Cast.MARIA) look = Look.TELEVISION;
                    if (cast == Cast.VINCENT && line == 1) look = Look.NOTEBOOK;
                    if (cast == Cast.VINCENT && line == 3 && director.lineTime() >= 1) {
                        float turning = fraction((director.lineTime() - 1) / .70f);
                        yaw = angle(yaw, STAGING.get("weather-handoff").get(0).yaw(), ease(turning));
                        if (turning < 1) {
                            move = Move.TURN;
                            phase = turning;
                        }
                        look = Look.TELEVISION;
                    }
                }
                case "weather-handoff" -> look = Look.TELEVISION;
                case "evening-blackout" -> {
                    if (cast == Cast.MARIA && (filming || director.powerOut())) yaw = angle(yaw, 140, ease(time / .85f));
                    if (cast == Cast.VINCENT && line < 2) look = Look.MARIA;
                    if (cast == Cast.MARIA && line == 2) look = Look.VINCENT;
                }
                default -> { }
            }
            people.add(new Pose(cast.name(), cast, model(cast, cast.name(), director.day()),
                x, z, yaw, seating, move, phase, look));
        }
        return new House(List.copyOf(people), cake);
    }

    static List<Pose> village(AshoreDirector director, String scene) {
        var people = new ArrayList<Pose>();
        Pose augustin = director.walkingAugustin();
        if (augustin != null) people.add(augustin);
        var carlo = director.carlo();
        for (var neighbour : director.neighbours()) {
            boolean speaking = scene.equals("neighbour-" + neighbour.id()) || scene.equals("neighbour-" + neighbour.id() + "-tuna");
            String id = neighbour.id();
            var at = neighbour.position();
            float yaw = (float)Math.toDegrees(Math.atan2(AshoreDirector.FRONT_X - at.x(),
                AshoreDirector.HOUSE_Z - ENTRY_X - at.z()));
            // Small chores at the mark; the clock stops while Carlo is near, so she pauses where she is.
            Pose chore = VillageRoutines.neighbourChores(id, at, yaw, true)
                .sample(id, director.neighbourClock(), neighbourOffset(id), Look.AHEAD);
            boolean near = carlo != null && carlo.near(at, AshoreDirector.NEIGHBOUR_NOTICE);
            Move move = speaking ? Move.TALK : near ? Move.IDLE : chore.move();
            float phase = speaking || near ? -1 : chore.phase();
            people.add(new Pose(id, Cast.NEIGHBOUR, model(Cast.NEIGHBOUR, id, director.day()),
                chore.x(), chore.z(), chore.yaw(), 0, move, phase, speaking || near ? Look.CARLO : Look.AHEAD));
        }
        return List.copyOf(people);
    }

    static float neighbourOffset(String id) {
        return switch (id) {
            case "lina" -> .15f;
            case "rosa" -> .55f;
            case "beto" -> .80f;
            default -> 0;
        };
    }

    private static float angle(float start, float end, float t) {
        return start + (((end - start + 540) % 360) - 180) * t;
    }

    private static float lerp(float start, float end, float t) { return start + (end - start) * t; }
    private static float fraction(float t) { return Math.max(0, Math.min(1, t)); }
    private static float ease(float t) {
        t = fraction(t);
        return t * t * (3 - 2 * t);
    }

    private NpcStaging() {}
}
