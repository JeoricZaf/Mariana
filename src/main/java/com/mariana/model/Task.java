package com.mariana.model;

import java.util.Properties;
import java.util.Set;

/**
 * Something Carlo does in the house, such as eating with Mama or talking to Vincent. A required Task must be done
 * before he can leave in the morning or go to bed; it can start a Cutscene or a Monologue through the trigger
 * {@code task-<id>}. Its bounds are the object or person it is about, in house-local metres.
 */
public record Task(String id, String prompt, Reach.Place place, Reach.Box bounds, boolean required, boolean look,
                   VillageLayout.Point standing) implements Reach.Target {
    public static final String TRIGGER = "task-";

    public Task {
        if (!place.indoors()) throw new IllegalArgumentException("A Task happens in the house: " + id);
    }

    @Override public String trigger() { return TRIGGER + id; }

    /**
     * task.&lt;id&gt; = prompt | place | x y z | width height depth (the object's centre and size, house metres);
     * task.&lt;id&gt;.look = false lets Carlo use it from anywhere in reach, for people and meals.
     */
    static Task parse(Properties script, String id, Set<String> requiredIds, boolean configured, int day) {
        String key = "task." + id;
        String[] fields = AugustinVoice.required(script, key).split("\\|", -1);
        if (fields.length != 4) throw new IllegalArgumentException("Expected prompt | place | x y z | width height depth at " + key);
        Reach.Place place = Reach.Place.parse(fields[1], key);
        Reach.Box box = box(fields[2], fields[3], key);
        if (!place.indoors()) throw new IllegalArgumentException("A Task happens in the house: " + id);
        Reach.place(place, box, key);
        boolean required = configured ? requiredIds.contains(id) : hasCutsceneFor(script, id);
        String look = script.getProperty(key + ".look", "true").trim();
        if (!look.equals("true") && !look.equals("false")) throw new IllegalArgumentException("Expected true or false at " + key + ".look");
        return new Task(id, AugustinVoice.plain(fields[0]), place, box, required, Boolean.parseBoolean(look),
            Reach.standing(place, box, null, Reach.eye(day), houseFloor(place)));
    }

    static Reach.Box box(String centre, String size, String key) {
        float[] c = numbers(centre, key), s = numbers(size, key);
        for (int i = 0; i < 3; i++)
            if (!Float.isFinite(c[i]) || !Float.isFinite(s[i]) || s[i] <= 0)
                throw new IllegalArgumentException("Expected a finite centre and positive size at " + key);
        return Reach.Box.centred(c[0], c[1], c[2], s[0], s[1], s[2]);
    }

    private static float[] numbers(String field, String key) {
        String[] parts = field.trim().split("\\s+");
        if (parts.length != 3) throw new IllegalArgumentException("Expected three numbers at " + key);
        return new float[] {Float.parseFloat(parts[0]), Float.parseFloat(parts[1]), Float.parseFloat(parts[2])};
    }

    private static final HousePlan.Doors DOORS = new HousePlan.Doors();

    /** Open house floor in the same zone as the object, clear of the doors, whose prompts come first. */
    static java.util.function.BiPredicate<Float, Float> houseFloor(Reach.Place place) {
        return (x, z) -> {
            if (!HousePlan.inside(x, z) || !HousePlan.open(x, z)) return false;
            var world = AshoreDirector.toWorld(x, z);
            return Reach.Zone.of(world) == place.zone() && AshoreDirector.frontDoorDestination(world) == null
                && DOORS.nearby(x, z) == null;
        };
    }

    private static boolean hasCutsceneFor(Properties script, String id) {
        for (String scene : script.getProperty("scenes", "").split(",")) {
            String prefix = "scene." + scene.trim() + ".";
            if (script.getProperty(prefix + "trigger", "").equals(TRIGGER + id)
                    && script.getProperty(prefix + "kind", "").equals("CUTSCENE")) return true;
        }
        return false;
    }
}
