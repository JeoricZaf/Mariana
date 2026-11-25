package com.mariana.model;

import java.util.List;
import java.util.Properties;

import static com.mariana.model.FatherVoice.required;

/** Advances the home films and supplies the interactive Day 3 checkpoint. */
public final class AshoreDirector {
    public static final float FRONT_X = -18.65f, HOUSE_Z = 16.25f;

    public record Neighbour(String id, String name, VillageLayout.Point position) {}

    private final StoryRunner story;
    private final int day;
    private final List<Neighbour> neighbours;
    private final String banner;
    private float lineTime, shotTime;

    AshoreDirector(int day, StoryRunner story, List<Neighbour> neighbours, String banner) {
        this.day = day;
        this.story = story;
        this.neighbours = neighbours;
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

    public boolean filming() { return story.cutsceneActive(); }
    public String shot() { return filming() ? story.sceneId() : ""; }
    public float shotTime() { return shotTime; }
    public float lineTime() { return lineTime; }
    public float lineDuration() { return Math.max(2.8f, 1.2f + story.line().length() * .044f); }
    public int lineIndex() { return story.lineIndex(); }
    public boolean village() { return day == 3; }
    public List<Neighbour> neighbours() { return neighbours; }
    public String banner() { return banner; }
    public String tvText() {
        return switch (shot()) {
            case "brothers-catch-up" -> "EVENING NEWS";
            case "weather-handoff" -> "VISAYAS WEATHER";
            default -> "";
        };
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
        float localX = HOUSE_Z - z, localZ = HousePlan.FRONT + x - FRONT_X;
        return localZ <= HousePlan.BACK || localZ >= HousePlan.FRONT
            || localX <= HousePlan.LEFT || localX >= HousePlan.RIGHT
            || x >= FRONT_X - .5f && Math.abs(localX) < HousePlan.DOOR / 2 - .15f;
    }

    static boolean insideDoor(VillageLayout.Point point) {
        return point.x() < FRONT_X - .25f && point.x() >= FRONT_X - .5f
            && Math.abs(point.z() - HOUSE_Z) < HousePlan.DOOR / 2 - .15f;
    }
}
