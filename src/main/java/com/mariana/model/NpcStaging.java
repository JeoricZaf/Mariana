package com.mariana.model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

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
        WALK_RELAXED("walk-relaxed"), SLEEP("sleeping");

        public final String clip;
        Move(String clip) { this.clip = clip; }
    }

    /** Phases from -1 to -2 loop from offsets of 0 to 1. Nonnegative phases sample a timed action. */
    public record Pose(String id, Cast cast, String model, float x, float z, float yaw,
                       float seating, Move move, float phase, Look look) {}
    public record House(List<Pose> people, Cake cake) {}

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
    public static final float EARLY_VINCENT_X = 2.85f, EARLY_VINCENT_Z = -3.82f;
    public static final float WAKE_AUGUSTIN_X = Door.X - .14f, WAKE_AUGUSTIN_Z = WAKE_Z;

    // The fitted clip puts the hips .065 m and the heels .051 m below its origin.
    public static final float SLEEPING_VINCENT_Y = PARENTS_BED_MATTRESS_Y + .09f;
    private static final float CAKE_RELEASE_TIME = 2.286f;

    public static House house(MorningDirector morning) {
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

    private static final List<Pose> SHORE_BYSTANDERS = List.of(
        bystander("salt-towel", -8.5f, -9.5f, 180, Move.TALK, 0),
        bystander("pandan-brim", -8.5f, -10.9f, 0, Move.IDLE, .13f));

    public static List<Pose> bystanders(int day, boolean dry) {
        if (!dry || day < 1 || day > 4) return List.of();
        if (day == 1) return SHORE_BYSTANDERS;
        var people = new ArrayList<>(SHORE_BYSTANDERS);
        // Leave the shopfront and the middle of the lane clear.
        people.add(bystander("ecru-sando", -18.7f, -11.55f, -60, Move.GREET, .24f));
        people.add(bystander("ochre-tee", -20.1f, -11.55f, 60, Move.LISTEN, .36f));
        people.add(bystander("brick-jersey", -19.4f, -10.34f, 180, Move.NOD, .48f));
        people.add(bystander("indigo-blouse", -19.7f, 12.8f, 180,
            day == 3 ? Move.CROUCH : Move.FOLD_ARMS, .61f));
        people.add(bystander("sea-glass-dress", -19.7f, 11.4f, 0,
            day == 3 ? Move.KNEEL : Move.SIT_GROUND, .73f));
        return List.copyOf(people);
    }

    private static Pose bystander(String id, float x, float z, float yaw, Move move, float start) {
        return new Pose(id, Cast.NEIGHBOUR, id, x, z, yaw, 0, move, -1 - start, Look.AHEAD);
    }

    public static Pose boatMechanic(int day, VillageLayout.Point carlo) {
        if (day < 1 || day > 4) return null;
        var shop = VillageLayout.SHOP;
        Look look = carlo.near(shop, VillageLayout.REACH) ? Look.CARLO : Look.AHEAD;
        return new Pose("silt-shirt", Cast.NEIGHBOUR, "silt-shirt", shop.x(), shop.z(), 90, 0,
            Move.IDLE, -1.86f, look);
    }

    static House house(AshoreDirector director) {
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
        for (var neighbour : director.neighbours()) {
            boolean speaking = scene.equals("neighbour-" + neighbour.id()) || scene.equals("neighbour-" + neighbour.id() + "-tuna");
            String id = neighbour.id();
            var at = neighbour.position();
            float yaw = (float)Math.toDegrees(Math.atan2(AshoreDirector.FRONT_X - at.x(),
                AshoreDirector.HOUSE_Z - ENTRY_X - at.z()));
            people.add(new Pose(id, Cast.NEIGHBOUR, model(Cast.NEIGHBOUR, id, director.day()),
                at.x(), at.z(), yaw, 0,
                speaking ? Move.TALK : Move.IDLE, -1, speaking ? Look.CARLO : Look.AHEAD));
        }
        return List.copyOf(people);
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
