package com.mariana.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import static com.mariana.model.AugustinVoice.required;

/** Advances the home films, the evening's Tasks and Artifacts and the Day 3 neighbours. */
public final class AshoreDirector {
    public static final float FRONT_X = -20.10f, HOUSE_Z = 23.60f;

    public record Neighbour(String id, String name, VillageLayout.Point position) {}
    public static final float BED_REACH = 1.2f;
    /** A Neighbour stops her chores and looks at Carlo within this distance. */
    public static final float NEIGHBOUR_NOTICE = 3f;

    private final StoryRunner story;
    private final int day;
    private final List<Neighbour> neighbours;
    private final List<Task> tasks;
    private final List<Artifact> artifacts;
    private final String banner;
    private float lineTime, shotTime;
    private record Footstep(VillageLayout.Point at, double distance) {}
    private final ArrayDeque<Footstep> augustinTrail = new ArrayDeque<>();
    private double walkedDistance;
    private VillageLayout.Point augustin;
    private float augustinYaw = VillageLayout.LANDING_YAW;
    private boolean augustinMoving;
    private final HouseChores chores = new HouseChores();
    private VillageLayout.Point carlo;
    private float clock, neighbourClock;

    AshoreDirector(int day, StoryRunner story, List<Neighbour> neighbours, List<Task> tasks, List<Artifact> artifacts,
                   String banner) {
        this.day = day;
        this.story = story;
        this.neighbours = neighbours;
        this.tasks = tasks;
        this.artifacts = artifacts;
        this.banner = banner;
        if (walkingHome()) {
            augustin = new VillageLayout.Point(VillageLayout.LANDING.x()+.52f, VillageLayout.LANDING.z());
            augustinTrail.add(new Footstep(augustin, -.52));
        }

    }

    static Neighbour neighbour(Properties script, String id) {
        String[] fields = required(script, "neighbour." + id).split("\\|", -1);
        if (fields.length != 3) throw new IllegalArgumentException("Expected name | x | z for " + id);
        float x = Float.parseFloat(fields[1].trim()), z = Float.parseFloat(fields[2].trim());
        if (!Float.isFinite(x) || !Float.isFinite(z) || !VillageLayout.walkable(x, z) || !allowsWalking(x, z))
            throw new IllegalArgumentException("Neighbour must stand on a walkable path: " + id);
        return new Neighbour(id, AugustinVoice.plain(fields[0]), new VillageLayout.Point(x, z));
    }

    public static VillageLayout.Point toWorld(float houseX, float houseZ) {
        return new VillageLayout.Point(FRONT_X + houseZ - HousePlan.FRONT, HOUSE_Z - houseX);
    }
    public static float houseX(VillageLayout.Point p) { return houseX(p.z()); }
    public static float houseZ(VillageLayout.Point p) { return houseZ(p.x()); }
    static float houseX(float worldZ) { return HOUSE_Z - worldZ; }
    static float houseZ(float worldX) { return HousePlan.FRONT + worldX - FRONT_X; }
    public static boolean indoors(VillageLayout.Point p) { return HousePlan.inside(houseX(p), houseZ(p)); }

    public static float houseBase() { return VillageLayout.ground(FRONT_X, HOUSE_Z-HousePlan.ENTRY_X)-.008f; }

    public static float outdoorFloor(VillageLayout.Point position) {
        float ground = VillageLayout.ground(position.x(), position.z());
        float x = houseX(position), z = houseZ(position);
        // Ease the eye up to the cap as the leading foot reaches the low step.
        float edge = Math.min(Math.min(x-1.38f, 2.62f-x), .52f-z);
        if (z <= 0 || edge <= -.09f) return ground;
        float t = Math.min(1, (edge+.09f)/.17f);
        return ground + Math.max(0, houseBase()+.095f-ground)*t*t*(3-2*t);
    }

    public static VillageLayout.Point frontDoorDestination(VillageLayout.Point from) {
        float x = houseX(from), z = houseZ(from);
        if (Math.abs(x-HousePlan.ENTRY_X) > .66f || Math.abs(z) > .95f) return null;
        return toWorld(HousePlan.ENTRY_X, indoors(from) ? HousePlan.PORCH_Z : HousePlan.ENTRY_Z);
    }

    public boolean walkingHome() { return day == 1 && !played("arrive-home") && !filming(); }
    public boolean dayOneFinished() { return day == 1 && played("birthday-at-home"); }

    public boolean enterFirstHome() {
        if (day != 1 || dayOneFinished() || filming()) return false;
        story.fire("shore");
        return filming();
    }

    void follow(VillageLayout.Point from, VillageLayout.Point to) {
        carlo = to;
        augustinMoving = false;
        if (augustin == null || !walkingHome() || from.equals(to)) return;
        augustinTrail.addLast(new Footstep(from, walkedDistance));
        walkedDistance += Math.hypot(to.x()-from.x(), to.z()-from.z());
        double behind = walkedDistance - 1.35;
        if (behind <= augustinTrail.getFirst().distance()) return;
        while (augustinTrail.size() > 1) {
            var first = augustinTrail.removeFirst();
            var next = augustinTrail.getFirst();
            if (next.distance() > behind) {
                augustinTrail.addFirst(first);
                break;
            }
        }
        var first = augustinTrail.removeFirst();
        var next = augustinTrail.isEmpty() ? new Footstep(to, walkedDistance) : augustinTrail.getFirst();
        augustinTrail.addFirst(first);
        float t = (float)((behind-first.distance())/(next.distance()-first.distance()));
        float x = first.at().x() + (next.at().x()-first.at().x())*t;
        float z = first.at().z() + (next.at().z()-first.at().z())*t;
        augustinYaw = (float)Math.toDegrees(Math.atan2(x-augustin.x(), z-augustin.z()));
        augustin = new VillageLayout.Point(x, z);
        augustinMoving = true;
    }

    NpcStaging.Pose walkingAugustin() {
        if (augustin == null || !walkingHome()) return null;
        return new NpcStaging.Pose("home-augustin", NpcStaging.Cast.AUGUSTIN,
            NpcStaging.model(NpcStaging.Cast.AUGUSTIN, "home-augustin", day), augustin.x(), augustin.z(),
            augustinYaw, 0, augustinMoving ? NpcStaging.Move.WALK : NpcStaging.Move.IDLE, -1, NpcStaging.Look.AHEAD);
    }

    int day() { return day; }

    public List<Task> tasks() { return tasks; }
    public List<Artifact> artifacts() { return artifacts; }

    /**
     * The Tasks and Artifacts Carlo can use now. House Cutscenes unlock one at a time, in file order; Monologue
     * Tasks and Artifacts any time, once each.
     */
    List<Reach.Target> usable() {
        if (story.kind() != null) return List.of();
        var usable = new ArrayList<Reach.Target>();
        boolean sceneOffered = false;
        for (Task task : tasks) {
            boolean scene = story.cutsceneFor(task.trigger());
            if (!story.hasUnfiredSceneFor(task.trigger()) || scene && sceneOffered) continue;
            if (scene) sceneOffered = true;
            usable.add(task);
        }
        for (Artifact artifact : artifacts) if (story.hasUnfiredSceneFor(artifact.trigger())) usable.add(artifact);
        return usable;
    }

    /** What Carlo can use from here, and whether he is looking at it. Yaw/pitch are camera degrees; see {@link Reach}. */
    public Reach.Sight sight(VillageLayout.Point position, float yaw, float pitch, float eyeY) {
        return Reach.sight(usable(), position, yaw, pitch, eyeY);
    }

    /** The closest usable Task or Artifact in reach, whatever Carlo is looking at. */
    public Reach.Target nearest(VillageLayout.Point position) { return Reach.nearest(usable(), position); }

    /** The first house shot a Task opens on, or "" for a Monologue. */
    public String openingShot(Reach.Target target) { return story.nextCutscene(target.trigger()); }

    public boolean use(Reach.Target target) {
        if (target == null || story.kind() != null || !story.hasUnfiredSceneFor(target.trigger())) return false;
        story.fire(target.trigger());
        return true;
    }

    /** Sleep waits for every house scene of the evening. */
    public boolean bedReady() {
        return (day != 1 || dayOneFinished()) && story.kind() == null
            && tasks.stream().noneMatch(task -> task.required() && story.hasUnfiredSceneFor(task.trigger()));
    }

    public static boolean nearBed(VillageLayout.Point position) {
        return indoors(position) && houseX(position) > HousePlan.Door.X + HousePlan.BODY
            && HousePlan.Room.BEDROOM.area.contains(houseX(position), houseZ(position))
            && position.near(toWorld(HousePlan.WAKE_X, HousePlan.WAKE_Z), BED_REACH);
    }

    /** Reload stands Carlo by the Task of his last finished house scene, else beside the moored boat. */
    public VillageLayout.Point resume() {
        Task last = null;
        for (Task task : tasks)
            if (story.cutsceneFor(task.trigger()) && story.anyCompletedFor(task.trigger())) last = task;
        return last == null ? VillageLayout.LANDING : last.world();
    }

    /** Scenes staged in the house tonight, in script order: the cast stands on these marks between films. */
    public List<String> houseShots() {
        return story.cutscenesFor(day == 1 ? List.of("shore") : tasks.stream().map(Task::trigger).toList());
    }
    /** The shot whose marks the family holds while Carlo walks around: the next one due, else the last one played. */
    public String idleShot() {
        String last = "";
        for (String shot : houseShots()) {
            if (!story.completed(shot)) return shot;
            last = shot;
        }
        return last;
    }
    public boolean powerOut() { return story.completed("evening-blackout"); }

    public boolean filming() { return story.cutsceneActive(); }
    public String shot() { return filming() ? story.sceneId() : ""; }
    public float shotTime() { return shotTime; }
    public float lineTime() { return lineTime; }
    public float lineDuration() { return VoiceBlips.seconds(Math.max(2.8f, 1.2f + story.line().length() * .044f), story.typing()); }
    public int lineIndex() { return story.lineIndex(); }
    String speaker() { return story.speaker(); }
    public NpcStaging.House houseCast() { return NpcStaging.house(this); }

    /** Free-roam time: Maria's chores and the Neighbours' small tasks move on while Carlo has control. */
    public void tend(float seconds) {
        if (!Float.isFinite(seconds) || seconds <= 0) return;
        clock += seconds;
        boolean visiting = carlo != null && neighbours.stream()
            .anyMatch(neighbour -> carlo.near(neighbour.position(), NEIGHBOUR_NOTICE));
        if (!visiting) neighbourClock += seconds;
        var scripted = NpcStaging.scriptedHouse(this);
        var maria = NpcStaging.maria(scripted);
        if (maria == null) return;
        var calling = new ArrayList<VillageLayout.Point>();
        var marks = new ArrayList<VillageLayout.Point>();
        boolean waiting = false;
        for (Task task : tasks) {
            var at = MorningDirector.centre(task);
            marks.add(at);
            boolean shared = MorningDirector.MARIA_TASKS.contains(task.id());
            if (story.hasUnfiredSceneFor(task.trigger()) && (shared || story.cutsceneFor(task.trigger()))) calling.add(at);
            if (shared && !story.anyCompletedFor(task.trigger())) waiting = true;
        }
        var inside = carlo == null || !indoors(carlo) ? null : new VillageLayout.Point(houseX(carlo), houseZ(carlo));
        chores.update(seconds, new HouseChores.Scene(maria, choresHeld(), !waiting,
            story.kind() == StoryRunner.Kind.MONOLOGUE && story.speaker().equalsIgnoreCase("Maria"),
            inside, calling, marks, MorningDirector.others(scripted)));
    }

    /** Films, Day 1's cake and the Day 4 blackout hold Maria on her scripted mark. */
    boolean choresHeld() { return filming() || day == 1 || day >= 5 || powerOut(); }
    HouseChores chores() { return chores; }
    /** Seconds of free roam this evening. */
    public float clock() { return clock; }
    float neighbourClock() { return neighbourClock; }
    VillageLayout.Point carlo() { return carlo; }
    public List<NpcStaging.Pose> villageCast() { return NpcStaging.village(this, story.sceneId()); }
    public boolean village() { return day == 3; }
    public List<Neighbour> neighbours() { return neighbours; }
    public String banner() { return banner; }
    public boolean played(String shot) { return story.completed(shot); }
    public String tvText() {
        if (powerOut() || shot().equals("evening-blackout")) return "";
        if (shot().equals("weather-handoff") || played("weather-handoff")) return "VISAYAS WEATHER";
        return shot().equals("brothers-catch-up") || played("brothers-catch-up") ? "EVENING NEWS" : "";
    }

    public boolean watchingNews(Reach.Target target) { return target instanceof Task && day == 4 && target.id().equals("tv"); }

    public Neighbour nearby(VillageLayout.Point position, boolean tuna) {
        if (story.kind() != null) return null;
        Neighbour closest = null;
        for (Neighbour neighbour : neighbours) {
            if (!position.near(neighbour.position(), 1.85f)) continue;
            String trigger = "neighbour-" + neighbour.id();
            if ((story.hasUnfiredSceneFor(trigger) || tuna && story.hasUnfiredSceneFor(trigger + "-tuna"))
                    && (closest == null || distance(position, neighbour) < distance(position, closest))) {
                closest = neighbour;
            }
        }
        return closest;
    }

    private static double distance(VillageLayout.Point point, Neighbour neighbour) {
        return Math.hypot(point.x() - neighbour.position().x(), point.z() - neighbour.position().z());
    }

    boolean talk(VillageLayout.Point position, boolean tuna) {
        Neighbour neighbour = nearby(position, tuna);
        if (neighbour == null) return false;
        String trigger = "neighbour-" + neighbour.id();
        if (tuna) story.fire(trigger, trigger + "-tuna");
        else story.fire(trigger);
        return true;
    }

    /**
     * After {@link StoryRunner#SKIP_GUARD} seconds a click finishes a line still typing,
     * or jumps to the next cutscene line once it has typed out.
     */
    public boolean skipLine() {
        if (!filming() || lineTime < StoryRunner.SKIP_GUARD) return false;
        float typed = story.typing().duration();
        advance((lineTime < typed - 1e-3f ? typed : lineDuration()) - lineTime);
        return true;
    }

    public void advance(float seconds) {
        if (!Float.isFinite(seconds) || seconds <= 0) return;
        while (filming()) {
            float remaining = lineDuration() - lineTime;
            if (seconds < remaining) {
                lineTime += seconds;
                shotTime += seconds;
                return;
            }
            String shot = shot();
            seconds -= remaining;
            shotTime += remaining;
            story.advanceLine();
            lineTime = 0;
            if (!shot.equals(shot())) shotTime = 0;
        }
        story.update(seconds);
    }

    static boolean allowsWalking(float x, float z) {
        return HousePlan.open(HOUSE_Z - z, HousePlan.FRONT + x - FRONT_X);
    }
}
