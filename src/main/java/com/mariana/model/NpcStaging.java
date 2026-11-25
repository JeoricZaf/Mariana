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
        JOG("jog"), HOLD("hold"), CARRY("walk-carry"), PLACE("place");

        public final String clip;
        Move(String clip) { this.clip = clip; }
    }

    /** A negative clip phase loops at normal speed. A phase from zero to one samples a timed action. */
    public record Pose(String id, Cast cast, float x, float z, float yaw, float size,
                       float seating, Move move, float phase, Look look) {}
    public record House(List<Pose> people, Cake cake) {}
    public record Ending(List<Pose> people, float carloX, float carloZ) {}

    public static final float SHORE_X = -10, SHORE_Z = -8.8f, EVAC_X = -20.9f, EVAC_Z = -10.8f;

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
            case "birthday-at-home" -> time < 2.43f ? Cake.HELD : Cake.ON_TABLE;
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
                        case AUGUSTIN -> {
                            float sitting = ease((time - 1.61f) / .60f);
                            seating = sitting;
                            x = lerp(from.x(), mark.x() + .07f, ease(time / .76f)) - .07f * sitting;
                            z = lerp(from.z(), mark.z(), ease((time - .48f) / 1.12f));
                            yaw = angle(from.yaw(), 238, ease(time / .28f));
                            yaw = angle(yaw, 180, ease((time - .40f) / .30f));
                            yaw = angle(yaw, mark.yaw(), ease((time - 1.25f) / .36f));
                            if (time < 1.61f) move = Move.WALK;
                            else if (time < 2.21f) {
                                move = Move.SIT_DOWN;
                                phase = fraction((time - 1.61f) / .60f);
                            }
                        }
                        case MARIA -> {
                            x = lerp(from.x(), mark.x(), ease((time - .6f) / 1.25f));
                            z = lerp(from.z(), mark.z(), ease(time / 1.25f));
                            yaw = angle(from.yaw(), mark.yaw(), ease((time - .4f) / 1.28f));
                            if (time < 1.85f) move = Move.CARRY;
                            else if (time < 2.83f) {
                                move = Move.PLACE;
                                phase = fraction((time - 1.85f) / .98f);
                            }
                            if (time < 2.43f) look = Look.CAKE;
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
            people.add(new Pose(cast.name(), cast, x, z, yaw, mark.size(), seating, move, phase, look));
        }
        return new House(List.copyOf(people), cake);
    }

    static List<Pose> village(AshoreDirector director, String scene) {
        var people = new ArrayList<Pose>();
        for (var neighbour : director.neighbours()) {
            boolean speaking = scene.equals("neighbour-" + neighbour.id()) || scene.equals("neighbour-" + neighbour.id() + "-tuna");
            int index = people.size();
            people.add(new Pose(neighbour.id(), index % 2 == 0 ? Cast.MARIA : Cast.NEIGHBOUR,
                neighbour.position().x(), neighbour.position().z(), index == 0 ? 122 : 63, .97f, 0,
                speaking ? Move.TALK : Move.IDLE, -1, speaking ? Look.CARLO : Look.AHEAD));
        }
        return List.copyOf(people);
    }

    static Ending ending(EndingDirector.Beat beat, float progress) {
        if (beat == EndingDirector.Beat.REUNION) {
            float x = SHORE_X + 2.35f * (1 - ease(progress / .76f));
            return new Ending(List.of(waiting(Cast.MARIA, x, -1.55f, -.78f, .98f),
                waiting(Cast.VINCENT, x, -2.40f, .64f, 1.08f)), x, SHORE_Z);
        }
        float t = beat == EndingDirector.Beat.FADE ? 1 : progress;
        float x = lerp(SHORE_X, EVAC_X, t), z = lerp(SHORE_Z, EVAC_Z, t);
        float turn = ease(t / .19f);
        Move move = beat == EndingDirector.Beat.FADE ? Move.IDLE : Move.JOG;
        return new Ending(List.of(
            new Pose("VINCENT", Cast.VINCENT, x - 2.40f - .25f * t, z + .64f + .25f * t,
                lerp(105, 245, turn), 1.08f, 0, move, -1, Look.AHEAD),
            new Pose("MARIA", Cast.MARIA, x - 1.55f - .30f * t, z - .78f,
                lerp(63, -115, turn), .98f, 0, move, -1, Look.AHEAD)), x, z);
    }

    private static Pose waiting(Cast cast, float carloX, float dx, float dz, float size) {
        float x = SHORE_X + dx;
        float yaw = (float)Math.toDegrees(Math.atan2(carloX - x, -dz));
        return new Pose(cast.name(), cast, x, SHORE_Z + dz, yaw, size, 0,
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
