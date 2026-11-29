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
    public record Ending(List<Pose> people, float carloX, float carloZ) {}

    public static String model(Cast cast, String id, int day) {
        return switch (cast) {
            case MARIA -> day == 1 ? "maria-day1" : "maria";
            case VINCENT -> day == 1 ? "vincent-child" : "vincent";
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
    public static final float WAKE_FATHER_X = Door.X - .14f, WAKE_FATHER_Z = WAKE_Z;

    private static final boolean STAGE_SLEEPING_VINCENT = false;
    // Set the origin height from bed contact before enabling the stock sleeping clip.
    public static final float SLEEPING_VINCENT_Y = .46f;
    private static final float CAKE_RELEASE_TIME = 2.286f;

    public static House house(MorningDirector morning) {
        var people = new ArrayList<Pose>();
        if (morning.day() == 1) {
            if (morning.home(Cast.MARIA))
                people.add(morningPerson(morning, Cast.MARIA, MORNING_MARIA_X, MORNING_MARIA_Z, 20, 0));
            if (morning.home(Cast.VINCENT))
                people.add(morningPerson(morning, Cast.VINCENT, MORNING_VINCENT_X, MORNING_VINCENT_Z, 180, -1));
            if (morning.withPapa() && morning.scene().equals("morning-wake")) {
                float t = morning.fatherExitProgress();
                float x = lerp(WAKE_FATHER_X, ENTRY_X, fraction(t / .48f));
                float z = lerp(WAKE_FATHER_Z, .08f, fraction((t - .48f) / .52f));
                boolean leaving = morning.fatherLeaving();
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
            if (morning.home(Cast.VINCENT))
                people.add(morningPerson(morning, Cast.VINCENT, EARLY_VINCENT_X, EARLY_VINCENT_Z, -20, 0));
            if (STAGE_SLEEPING_VINCENT && morning.day() == 5) {
                String id = "morning-VINCENT";
                people.add(new Pose(id, Cast.VINCENT, model(Cast.VINCENT, id, morning.day()),
                    Fixture.BOYS_BED.x, Fixture.BOYS_BED.z, -90, 0, Move.SLEEP, -1, Look.AHEAD));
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

    public static Pose shoreFather(MorningDirector morning) {
        VillageLayout.Point mark = MorningDirector.FATHER_AT_SHORE;
        Move move = morning.speaking(Cast.AUGUSTIN) ? Move.TALK : Move.IDLE;
        String id = "morning-shore-augustin";
        return new Pose(id, Cast.AUGUSTIN, model(Cast.AUGUSTIN, id, morning.day()),
            mark.x(), mark.z(), 255, 0, move, -1, Look.CARLO);
    }

    public static final float SHORE_X = -10, SHORE_Z = -8.8f, EVAC_X = -20.9f, EVAC_Z = -10.8f;
    private static final List<Pose> BYSTANDERS = List.of(
        bystander("salt-towel", -16.5f, -8.5f, 180, Move.TALK, 0),
        bystander("pandan-brim", -16.5f, -9.9f, 0, Move.IDLE, .13f));

    public static List<Pose> bystanders(int day, boolean dry, float seconds) {
        if (!dry || day < 1 || day > 4) return List.of();
        if (day == 1) return BYSTANDERS;
        var people = new ArrayList<>(BYSTANDERS);
        // The three face the centre of their group. The pair has room to sit or work on the ground.
        people.add(bystander("ecru-sando", -15.7f, -5.8f, -60, Move.GREET, .24f));
        people.add(bystander("ochre-tee", -17.1f, -5.8f, 60, Move.LISTEN, .36f));
        people.add(bystander("brick-jersey", -16.4f, -4.59f, 180, Move.NOD, .48f));
        people.add(bystander("indigo-blouse", -13.3f, -4f, 180,
            day == 3 ? Move.CROUCH : Move.FOLD_ARMS, .61f));
        people.add(bystander("sea-glass-dress", -13.3f, -5.4f, 0,
            day == 3 ? Move.KNEEL : Move.SIT_GROUND, .73f));
        people.add(walkingBystander(seconds));
        return List.copyOf(people);
    }

    private static Pose bystander(String id, float x, float z, float yaw, Move move, float start) {
        return new Pose(id, Cast.NEIGHBOUR, id, x, z, yaw, 0, move, -1 - start, Look.AHEAD);
    }

    private static Pose walkingBystander(float seconds) {
        // A two metre path with time to turn at each end.
        float walk = 2.4f, turnaround = .5f, halfCycle = walk + turnaround;
        float cycle = (seconds + 1.4f) % (2 * halfCycle);
        boolean returning = cycle >= halfCycle;
        float leg = cycle % halfCycle;
        float along = fraction(leg / walk);
        float z = lerp(-4.2f, -2.2f, returning ? 1 - along : along);
        float yaw = (returning ? 180 : 0) + 180 * ease((leg - walk) / turnaround);
        return bystander("silt-shirt", -22.4f, z, yaw, leg < walk ? Move.WALK_RELAXED : Move.LISTEN, .86f);
    }

    static House house(AshoreDirector director) {
        boolean filming = director.filming();
        String shot = filming ? director.shot() : director.idleShot();
        float time = filming ? director.shotTime() : 60;
        int line = director.lineIndex();
        var marks = new EnumMap<Person, Mark>(Person.class);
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
        Pose father = director.walkingFather();
        if (father != null) people.add(father);
        for (var neighbour : director.neighbours()) {
            boolean speaking = scene.equals("neighbour-" + neighbour.id()) || scene.equals("neighbour-" + neighbour.id() + "-tuna");
            int index = people.size();
            String id = neighbour.id();
            people.add(new Pose(id, Cast.NEIGHBOUR, model(Cast.NEIGHBOUR, id, director.day()),
                neighbour.position().x(), neighbour.position().z(), index == 0 ? 122 : 63, 0,
                speaking ? Move.TALK : Move.IDLE, -1, speaking ? Look.CARLO : Look.AHEAD));
        }
        return List.copyOf(people);
    }

    static Ending ending(EndingDirector.Beat beat, float progress) {
        if (beat == EndingDirector.Beat.REUNION) {
            float x = SHORE_X + 2.35f * (1 - ease(progress / .76f));
            return new Ending(List.of(waiting(Cast.MARIA, x, -1.55f, -.78f),
                waiting(Cast.VINCENT, x, -2.40f, .64f)), x, SHORE_Z);
        }
        float t = beat == EndingDirector.Beat.FADE ? 1 : progress;
        float x = lerp(SHORE_X, EVAC_X, t), z = lerp(SHORE_Z, EVAC_Z, t);
        float turn = ease(t / .19f);
        Move move = beat == EndingDirector.Beat.FADE ? Move.IDLE : Move.JOG;
        return new Ending(List.of(
            new Pose("VINCENT", Cast.VINCENT, model(Cast.VINCENT, "VINCENT", 5),
                x - 2.40f - .25f * t, z + .64f + .25f * t, lerp(105, 245, turn), 0, move, -1, Look.AHEAD),
            new Pose("MARIA", Cast.MARIA, model(Cast.MARIA, "MARIA", 5),
                x - 1.55f - .30f * t, z - .78f, lerp(63, -115, turn), 0, move, -1, Look.AHEAD)), x, z);
    }

    private static Pose waiting(Cast cast, float carloX, float dx, float dz) {
        float x = SHORE_X + dx;
        float yaw = (float)Math.toDegrees(Math.atan2(carloX - x, -dz));
        return new Pose(cast.name(), cast, model(cast, cast.name(), 5), x, SHORE_Z + dz, yaw, 0,
            Move.IDLE, -1, Look.CARLO);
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
