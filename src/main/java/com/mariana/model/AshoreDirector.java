package com.mariana.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import static com.mariana.model.AugustinVoice.required;

/** Advances the home films, the evening's house interactions and the Day 3 neighbours. */
public final class AshoreDirector {
    public static final float FRONT_X = -20.10f, HOUSE_Z = 23.60f;

    public record Neighbour(String id, String name, VillageLayout.Point position) {}
    /** A house-local place Carlo can interact with; it fires the trigger {@code spot-<id>}. */
    public record Spot(String id, String prompt, float x, float z, boolean required) {
        public String trigger() { return "spot-" + id; }
        public VillageLayout.Point world() { return toWorld(x, z); }
    }
    public static final float SPOT_REACH = 1.1f, BED_REACH = 1.2f;
    /** A Neighbour stops her chores and looks at Carlo within this distance. */
    public static final float NEIGHBOUR_NOTICE = 3f;
    private static final float LOOK_COS = .82f;

    private final StoryRunner story;
    private final int day;
    private final List<Neighbour> neighbours;
    private final List<Spot> spots;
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

    AshoreDirector(int day, StoryRunner story, List<Neighbour> neighbours, List<Spot> spots, String banner) {
        this.day = day;
        this.story = story;
        this.neighbours = neighbours;
        this.spots = spots;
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

    static Spot spot(Properties script, String id, Set<String> requiredIds, boolean configured) {
        String[] fields = required(script, "spot." + id).split("\\|", -1);
        if (fields.length != 3) throw new IllegalArgumentException("Expected prompt | x | z for spot " + id);
        float x = Float.parseFloat(fields[1].trim()), z = Float.parseFloat(fields[2].trim());
        if (!Float.isFinite(x) || !Float.isFinite(z) || !HousePlan.inside(x, z) || !HousePlan.open(x, z))
            throw new IllegalArgumentException("Spot must stand on open house floor: " + id);
        boolean required = configured ? requiredIds.contains(id) : hasCutsceneFor(script, id);
        return new Spot(id, AugustinVoice.plain(fields[0]), x, z, required);
    }

    private static boolean hasCutsceneFor(Properties script, String id) {
        for (String scene : script.getProperty("scenes", "").split(",")) {
            String prefix = "scene." + scene.trim() + ".";
            if (script.getProperty(prefix + "trigger", "").equals("spot-" + id)
                    && script.getProperty(prefix + "kind", "").equals("CUTSCENE")) return true;
        }
        return false;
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

    public List<Spot> spots() { return spots; }

    /** The closest usable spot. House scenes unlock one at a time, in file order; lore props any time. */
    public Spot nearbySpot(VillageLayout.Point position) {
        return nearbySpot(position, 0, 0, 0, false);
    }

    /** Closest usable Spot within reach and the camera's 3D gaze cone. yaw/pitch use camera degrees; eyeY is house-local. */
    public Spot nearbySpot(VillageLayout.Point position, float yaw, float pitch, float eyeY) {
        return nearbySpot(position, yaw, pitch, eyeY, true);
    }

    private Spot nearbySpot(VillageLayout.Point position, float yaw, float pitch, float eyeY, boolean gaze) {
        if (story.kind() != null || !indoors(position) || houseX(position) > 3.60f) return null;
        Spot best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        boolean sceneOffered = false;
        for (Spot spot : spots) {
            boolean scene = story.cutsceneFor(spot.trigger());
            boolean pending = story.hasUnfiredSceneFor(spot.trigger());
            if (!pending || scene && sceneOffered) continue;
            if (scene) sceneOffered = true;
            double distance = dist(position, spot);
            if (distance <= SPOT_REACH && distance < bestDistance
                    && (!gaze || !requiresLook(spot) || lookingAt(position, spot, yaw, pitch, eyeY, day))) {
                best = spot;
                bestDistance = distance;
            }
        }
        return best;
    }

    static boolean lookingAt(VillageLayout.Point position, Spot spot, float yaw, float pitch, float eyeY, int day) {
        float[] anchor = lookAnchor(spot, day);
        float dx = anchor[0] - houseX(position), dz = anchor[2] - houseZ(position), dy = anchor[1] - eyeY;
        double distance = Math.sqrt(dx*dx + dy*dy + dz*dz);
        if (distance < .001) return true;
        double y = Math.toRadians(yaw + 90), p = Math.toRadians(pitch);
        double fx = Math.sin(y)*Math.cos(p), fy = Math.sin(p), fz = -Math.cos(y)*Math.cos(p);
        double dot = (fx * dx + fy * dy + fz * dz) / distance;
        return dot >= LOOK_COS;
    }

    private static float[] lookAnchor(Spot spot, int day) {
        return switch (spot.id()) {
            case "tv" -> new float[] {HousePlan.TV_X, HousePlan.TV_Y, HousePlan.TV_Z};
            case "exam-result" -> new float[] {HousePlan.EXAM_RESULT_X, HousePlan.EXAM_RESULT_Y + .10f, HousePlan.EXAM_RESULT_Z};
            case "banner" -> new float[] {MorningDirector.BANNER_X, HousePlan.TABLE_TOP, MorningDirector.BANNER_Z};
            case "notebook" -> day == 2 ? new float[] {5.442f, .66f, -1.665f}
                : day == 5 ? new float[] {HousePlan.Fixture.TABLE.x - .10f, HousePlan.TABLE_TOP, HousePlan.Fixture.TABLE.z + .16f}
                : new float[] {spot.x(), HousePlan.TABLE_TOP, spot.z()};
            case "bucket" -> day == 1 ? new float[] {MorningDirector.BUCKET_X, .36f, MorningDirector.BUCKET_Z}
                : new float[] {MorningDirector.DOOR_BUCKET_X, .36f, MorningDirector.DOOR_BUCKET_Z};
            case "vincent-bed" -> new float[] {HousePlan.Fixture.BOYS_BED.x, HousePlan.BOYS_BED_MATTRESS_Y, HousePlan.Fixture.BOYS_BED.z};
            case "family-picture" -> new float[] {spot.x(), 1.55f, spot.z()};
            default -> new float[] {spot.x(), spot.id().equals("breakfast") || spot.id().equals("dinner")
                ? HousePlan.TABLE_TOP : .72f, spot.z()};
        };
    }

    static boolean requiresLook(Spot spot) {
        return switch (spot.id()) {
            case "bucket", "notebook", "family-picture", "banner", "vincent-bed", "exam-result", "tv" -> true;
            default -> false;
        };
    }

    private static double dist(VillageLayout.Point p, Spot s) {
        var w = s.world();
        return Math.hypot(p.x() - w.x(), p.z() - w.z());
    }

    /** The first house shot a spot opens on, or "" for a monologue prop. */
    public String openingShot(Spot spot) { return story.nextCutscene(spot.trigger()); }

    public boolean use(Spot spot) {
        if (spot == null || story.kind() != null || !story.hasUnfiredSceneFor(spot.trigger())) return false;
        story.fire(spot.trigger());
        return true;
    }

    /** Sleep waits for every house scene of the evening. */
    public boolean bedReady() {
        return (day != 1 || dayOneFinished()) && story.kind() == null
            && spots.stream().noneMatch(s -> s.required() && story.hasUnfiredSceneFor(s.trigger()));
    }

    public static boolean nearBed(VillageLayout.Point position) {
        return indoors(position) && houseX(position) > HousePlan.Door.X + HousePlan.BODY
            && HousePlan.Room.BEDROOM.area.contains(houseX(position), houseZ(position))
            && position.near(toWorld(HousePlan.WAKE_X, HousePlan.WAKE_Z), BED_REACH);
    }

    /** Reload stands Carlo where his last finished house scene happened, else beside the moored boat. */
    public VillageLayout.Point resume() {
        Spot last = null;
        for (Spot spot : spots)
            if (story.cutsceneFor(spot.trigger()) && story.anyCompletedFor(spot.trigger())) last = spot;
        return last == null ? VillageLayout.LANDING : last.world();
    }

    /** Scenes staged in the house tonight, in script order: the cast stands on these marks between films. */
    public List<String> houseShots() {
        return story.cutscenesFor(day == 1 ? List.of("shore") : spots.stream().map(Spot::trigger).toList());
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
        for (Spot spot : spots) {
            var at = new VillageLayout.Point(spot.x(), spot.z());
            marks.add(at);
            boolean shared = MorningDirector.MARIA_SPOTS.contains(spot.id());
            if (story.hasUnfiredSceneFor(spot.trigger()) && (shared || story.cutsceneFor(spot.trigger()))) calling.add(at);
            if (shared && !story.anyCompletedFor(spot.trigger())) waiting = true;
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

    public boolean watchingNews(Spot spot) { return spot != null && day == 4 && spot.id().equals("tv"); }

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
