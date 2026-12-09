package com.mariana.model;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import static com.mariana.model.AugustinVoice.required;

/**
 * An object placed in the world that shows something from the family's past. It never starts a Cutscene and is
 * never required. Some give Carlo one Monologue line when he looks at them (trigger {@code artifact-<id>});
 * others are just there to be noticed. Settings live in {@code story/artifacts.properties}.
 */
public record Artifact(String id, String prompt, Reach.Place place, Reach.Box bounds, Reach.Facing facing,
                       VillageLayout.Point standing) implements Reach.Target {
    public static final String TRIGGER = "artifact-";
    static final String PATH = "/story/artifacts.properties";

    @Override public String trigger() { return TRIGGER + id; }
    /** An Artifact is only ever used by looking at it. */
    @Override public boolean look() { return true; }

    /** One Artifact as configured: where it is, the Days it is in the world and its line on each Day. */
    record Entry(String id, String prompt, Reach.Place place, Reach.Box bounds, Reach.Facing facing, Set<Integer> days,
                 Map<Integer, String> lines) {}

    private static List<Entry> catalog;

    static synchronized List<Entry> catalog() {
        if (catalog == null) {
            Properties script = new Properties();
            try (InputStream in = Artifact.class.getResourceAsStream(PATH)) {
                if (in == null) throw new IOException("Missing " + PATH);
                script.load(new InputStreamReader(in, StandardCharsets.UTF_8));
                catalog = List.copyOf(parse(script));
            } catch (IOException | IllegalArgumentException e) {
                throw new IllegalStateException("Invalid story/artifacts.properties: " + e.getMessage(), e);
            }
        }
        return catalog;
    }

    static List<Entry> parse(Properties script) {
        var entries = new ArrayList<Entry>();
        var ids = new HashSet<String>();
        for (String raw : required(script, "artifacts").split(",", -1)) {
            String id = raw.trim();
            if (!id.matches("[a-z0-9-]+") || !ids.add(id)) throw new IllegalArgumentException("Invalid or repeated Artifact id: " + id);
            String key = "artifact." + id;
            String[] fields = required(script, key).split("\\|", -1);
            if (fields.length != 4)
                throw new IllegalArgumentException("Expected prompt | place | x y z | width height depth at " + key);
            Reach.Place place = Reach.Place.parse(fields[1], key);
            Reach.Box box = Task.box(fields[2], fields[3], key);
            Reach.place(place, box, key);
            String faces = script.getProperty(key + ".faces");
            Reach.Facing facing = faces == null ? null : Reach.Facing.parse(faces, key + ".faces");
            Set<Integer> days = days(script.getProperty(key + ".days", "1-5"), key);
            var lines = new LinkedHashMap<Integer, String>();
            String every = script.getProperty(key + ".line", "").trim();
            for (int day : days) {
                String line = script.getProperty(key + ".line." + day, every).trim();
                if (!line.isEmpty()) lines.put(day, line);
            }
            for (int day = 1; day <= 5; day++)
                if (script.containsKey(key + ".line." + day) && !days.contains(day))
                    throw new IllegalArgumentException(key + ".line." + day + " is for a Day the Artifact is not there");
            String prompt = AugustinVoice.plain(fields[0]);
            if (prompt.isEmpty() != lines.isEmpty())
                throw new IllegalArgumentException("An Artifact with a prompt needs a line, and one without needs none: " + id);
            entries.add(new Entry(id, prompt, place, box, facing, days, Map.copyOf(lines)));
        }
        return entries;
    }

    private static Set<Integer> days(String value, String key) {
        var days = new java.util.TreeSet<Integer>();
        for (String part : value.split(",")) {
            String[] range = part.trim().split("-", -1);
            int from = Integer.parseInt(range[0].trim()), to = range.length == 2 ? Integer.parseInt(range[1].trim()) : from;
            if (range.length > 2 || from < 1 || to > 5 || from > to) throw new IllegalArgumentException("Expected Days 1-5 at " + key + ".days");
            for (int day = from; day <= to; day++) days.add(day);
        }
        return java.util.Collections.unmodifiableSet(days);
    }

    /** Whether the Artifact is in the world on this Day, for the renderer. */
    public static boolean present(String id, int day) {
        return catalog().stream().anyMatch(entry -> entry.id().equals(id) && entry.days().contains(day));
    }

    /** Where the Artifact sits (house coordinates indoors, world coordinates in the village), for the renderer. */
    public static Reach.Box bounds(String id) {
        return catalog().stream().filter(entry -> entry.id().equals(id)).findFirst().map(Entry::bounds)
            .orElseThrow(() -> new IllegalArgumentException("Unknown Artifact " + id));
    }

    /** Which way the Artifact's face points, for the renderer; null when it has none. */
    public static Reach.Facing facing(String id) {
        return catalog().stream().filter(entry -> entry.id().equals(id)).findFirst().map(Entry::facing)
            .orElseThrow(() -> new IllegalArgumentException("Unknown Artifact " + id));
    }

    /** The room or village the Artifact is in. */
    public static Reach.Place place(String id) {
        return catalog().stream().filter(entry -> entry.id().equals(id)).findFirst().map(Entry::place)
            .orElseThrow(() -> new IllegalArgumentException("Unknown Artifact " + id));
    }

    /** The Artifacts Carlo can look at on a Day: those with a line that Day. */
    static List<Artifact> forDay(int day) {
        var artifacts = new ArrayList<Artifact>();
        for (Entry entry : catalog()) {
            if (!entry.lines().containsKey(day)) continue;
            artifacts.add(new Artifact(entry.id(), entry.prompt(), entry.place(), entry.bounds(), entry.facing(),
                Reach.standing(entry.place(), entry.bounds(), entry.facing(), Reach.eye(day), floor(entry.place()))));
        }
        return List.copyOf(artifacts);
    }

    /** Each Artifact line for a Day, keyed by Artifact id. */
    static Map<String, String> lines(int day) {
        var lines = new LinkedHashMap<String, String>();
        for (Entry entry : catalog()) if (entry.lines().containsKey(day)) lines.put(entry.id(), entry.lines().get(day));
        return lines;
    }

    static java.util.function.BiPredicate<Float, Float> floor(Reach.Place place) {
        if (place.indoors()) return Task.houseFloor(place);
        return (x, z) -> VillageLayout.walkable(x, z) && AshoreDirector.allowsWalking(x, z)
            && !AshoreDirector.indoors(new VillageLayout.Point(x, z));
    }

    /** Every configured Artifact id, in file order. */
    public static List<String> ids() { return catalog().stream().map(Entry::id).toList(); }

    static List<Integer> daysOf(String id) {
        return catalog().stream().filter(entry -> entry.id().equals(id)).findFirst()
            .map(entry -> List.copyOf(entry.days())).orElse(List.of());
    }
}
