package com.mariana.model;

import java.util.List;
import java.util.Properties;

import static com.mariana.model.FatherVoice.required;

/** Advances the home films, the evening's house interactions and the Day 3 neighbours. */
public final class AshoreDirector {
    public static final float FRONT_X = -18.65f, HOUSE_Z = 21f;

    public record Neighbour(String id, String name, VillageLayout.Point position) {}
    /** A house-local place Carlo can interact with; it fires the trigger {@code spot-<id>}. */
    public record Spot(String id, String prompt, float x, float z) {
        public String trigger() { return "spot-" + id; }
        public VillageLayout.Point world() { return toWorld(x, z); }
    }
    public static final float SPOT_REACH = 1.1f, BED_REACH = 1.2f;

    private final StoryRunner story;
    private final int day;
    private final List<Neighbour> neighbours;
    private final List<Spot> spots;
    private final String banner;
    private float lineTime, shotTime;

    AshoreDirector(int day, StoryRunner story, List<Neighbour> neighbours, List<Spot> spots, String banner) {
        this.day = day;
        this.story = story;
        this.neighbours = neighbours;
        this.spots = spots;
        this.banner = banner;
    }

    static Neighbour neighbour(Properties script, String id) {
        String[] fields = required(script, "neighbour." + id).split("\\|", -1);
        if (fields.length != 3) throw new IllegalArgumentException("Expected name | x | z for " + id);
        float x = Float.parseFloat(fields[1].trim()), z = Float.parseFloat(fields[2].trim());
        if (!Float.isFinite(x) || !Float.isFinite(z) || !VillageLayout.walkable(x, z) || !allowsWalking(x, z))
            throw new IllegalArgumentException("Neighbour must stand on a walkable path: " + id);
        return new Neighbour(id, FatherVoice.plain(fields[0]), new VillageLayout.Point(x, z));
    }

    static Spot spot(Properties script, String id) {
        String[] fields = required(script, "spot." + id).split("\\|", -1);
        if (fields.length != 3) throw new IllegalArgumentException("Expected prompt | x | z for spot " + id);
        float x = Float.parseFloat(fields[1].trim()), z = Float.parseFloat(fields[2].trim());
        if (!Float.isFinite(x) || !Float.isFinite(z) || !HousePlan.inside(x, z) || !HousePlan.open(x, z))
            throw new IllegalArgumentException("Spot must stand on open house floor: " + id);
        return new Spot(id, FatherVoice.plain(fields[0]), x, z);
    }

    public static VillageLayout.Point toWorld(float houseX, float houseZ) {
        return new VillageLayout.Point(FRONT_X + houseZ - HousePlan.FRONT, HOUSE_Z - houseX);
    }
    public static float houseX(VillageLayout.Point p) { return HOUSE_Z - p.z(); }
    public static float houseZ(VillageLayout.Point p) { return HousePlan.FRONT + p.x() - FRONT_X; }
    public static boolean indoors(VillageLayout.Point p) { return HousePlan.inside(houseX(p), houseZ(p)); }

    public List<Spot> spots() { return spots; }

    /** The closest usable spot. House scenes unlock one at a time, in file order; lore props any time. */
    public Spot nearbySpot(VillageLayout.Point position) {
        if (story.kind() != null || !indoors(position)) return null;
        Spot best = null;
        boolean sceneOffered = false;
        for (Spot spot : spots) {
            boolean scene = story.cutsceneFor(spot.trigger());
            boolean pending = story.hasUnfiredSceneFor(spot.trigger());
            if (!pending || scene && sceneOffered) { continue; }
            if (scene) sceneOffered = true;
            if (position.near(spot.world(), SPOT_REACH)
                && (best == null || dist(position, spot) < dist(position, best))) best = spot;
        }
        return best;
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
        return story.kind() == null && spots.stream().noneMatch(s -> story.cutsceneFor(s.trigger())
            && story.hasUnfiredSceneFor(s.trigger()));
    }

    public static boolean nearBed(VillageLayout.Point position) {
        return HousePlan.Room.BEDROOM.area.contains(houseX(position), houseZ(position))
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
    public List<String> houseShots() { return story.cutscenesFor(spots.stream().map(Spot::trigger).toList()); }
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
    public float lineDuration() { return Math.max(2.8f, 1.2f + story.line().length() * .044f); }
    public int lineIndex() { return story.lineIndex(); }
    String speaker() { return story.speaker(); }
    public NpcStaging.House houseCast() { return NpcStaging.house(this); }
    public List<NpcStaging.Pose> villageCast() { return NpcStaging.village(this, story.sceneId()); }
    public boolean village() { return day == 3; }
    public List<Neighbour> neighbours() { return neighbours; }
    public String banner() { return banner; }
    public boolean played(String shot) { return story.completed(shot); }
    public String tvText() {
        if (powerOut() || shot().equals("evening-blackout")) return "";
        if (shot().equals("weather-handoff")) return "VISAYAS WEATHER";
        return shot().equals("brothers-catch-up") || played("brothers-catch-up") ? "EVENING NEWS" : "";
    }

    public boolean watchingNews(Spot spot) { return spot != null && day == 4 && spot.id().equals("tv"); }

    public static VillageLayout.Point newsApproach(VillageLayout.Point from) {
        // Clear the cabinet before crossing the living room to the bench.
        return houseX(from) > .70f ? toWorld(.68f, houseZ(from))
            : toWorld(HousePlan.NEWS_APPROACH_X, HousePlan.NEWS_SEAT_Z);
    }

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
