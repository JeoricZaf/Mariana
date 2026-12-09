package com.mariana.model;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import static com.mariana.model.AugustinVoice.required;

/** One dawn's story state. Matching scenes queue once in file order for each event. */
public final class StoryRunner {
    public enum Kind { MONOLOGUE, CUTSCENE }

    private record Line(String speaker, String text, VoiceBlips.Typing typing) {}
    private record Scene(String id, Kind kind, String trigger, List<Line> lines) {}

    private final List<Scene> scenes;
    private final List<AshoreDirector.Neighbour> neighbours;
    private final List<Task> tasks;
    private final List<Task> morningTasks;
    private final List<Artifact> artifacts;
    private final AshoreDirector.Neighbour morningNeighbour;
    private final Set<NpcStaging.Cast> morningHome;
    private final int day;
    private final String banner;
    private final Set<String> fired = new HashSet<>();
    private final ArrayDeque<Scene> queue = new ArrayDeque<>();
    private int lineIndex;
    private float lineAge;

    private StoryRunner(int day, List<Scene> scenes, List<AshoreDirector.Neighbour> neighbours,
                        List<Task> tasks, List<Task> morningTasks, List<Artifact> artifacts,
                        AshoreDirector.Neighbour morningNeighbour, Set<NpcStaging.Cast> morningHome, String banner) {
        this.day = day;
        this.scenes = scenes;
        this.neighbours = neighbours;
        this.tasks = tasks;
        this.morningTasks = morningTasks;
        this.artifacts = artifacts;
        this.morningNeighbour = morningNeighbour;
        this.morningHome = morningHome;
        this.banner = banner;
    }

    public static StoryRunner load(int day) {
        try {
            Properties script = AugustinVoice.loadScript(day);
            List<Scene> scenes = new ArrayList<>();
            Set<String> ids = new HashSet<>();
            for (String id : required(script, "scenes").split(",", -1)) {
                id = id.trim();
                if (!id.matches("[a-z0-9-]+") || !ids.add(id))
                    throw new IllegalArgumentException("Invalid or repeated scene id: " + id);
                String prefix = "scene." + id + ".";
                Kind kind = Kind.valueOf(required(script, prefix + "kind"));
                String trigger = required(script, prefix + "trigger");
                List<Line> lines = new ArrayList<>();
                for (int i = 1; script.containsKey(prefix + "line." + i); i++) {
                    String key = prefix + "line." + i;
                    lines.addAll(lines(required(script, key), key, day));
                }
                if (lines.isEmpty()) throw new IllegalArgumentException("Missing " + prefix + "line.1");
                scenes.add(new Scene(id, kind, trigger, List.copyOf(lines)));
            }
            // Each Artifact with a line today plays it once as a Monologue, Morning or evening.
            for (var line : Artifact.lines(day).entrySet()) {
                if (!ids.add(line.getKey()))
                    throw new IllegalArgumentException("Artifact id is also a scene id: " + line.getKey());
                String key = "artifact." + line.getKey() + ".line";
                scenes.add(new Scene(line.getKey(), Kind.MONOLOGUE, Artifact.TRIGGER + line.getKey(),
                    List.copyOf(lines(line.getValue(), key, day))));
            }
            var neighbours = Arrays.stream(script.getProperty("shore.neighbours", "").split(","))
                .map(String::trim).filter(id -> !id.isEmpty()).map(id -> AshoreDirector.neighbour(script, id)).toList();
            // Add IDs to house.tasks / morning.tasks and matching task.<id> lines. Required lists define exit gates.
            String greeter = script.getProperty("morning.neighbour", "").trim();
            var home = java.util.EnumSet.of(NpcStaging.Cast.MARIA);
            for (String name : script.getProperty("morning.home", "maria").split(","))
                if (!name.isBlank()) home.add(NpcStaging.Cast.valueOf(name.trim().toUpperCase(java.util.Locale.ROOT)));
            var evening = tasks(script, "house.tasks", "house.required", day);
            var morning = tasks(script, "morning.tasks", "morning.required", day);
            for (Task task : morning)
                if (evening.stream().anyMatch(other -> other.id().equals(task.id())))
                    throw new IllegalArgumentException("A Morning Task id must not reuse an evening Task id: " + task.id());
            return new StoryRunner(day, List.copyOf(scenes), neighbours, evening, morning, Artifact.forDay(day),
                greeter.isEmpty() ? null : morningNeighbour(script, greeter),
                java.util.Collections.unmodifiableSet(home), script.getProperty("shore.banner", ""));
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Invalid story/day" + day + ".properties: " + e.getMessage(), e);
        }
    }

    static StoryRunner empty() {
        return new StoryRunner(0, List.of(), List.of(), List.of(), List.of(), List.of(), null, Set.of(), "");
    }

    /** The Morning greeter: their neighbour.<id> line, standing on the lane at morning.neighbour.at = x | z if given. */
    private static AshoreDirector.Neighbour morningNeighbour(Properties script, String id) {
        var neighbour = AshoreDirector.neighbour(script, id);
        String at = script.getProperty("morning.neighbour.at", "").trim();
        if (at.isEmpty()) return neighbour;
        String[] fields = at.split("\\|", -1);
        if (fields.length != 2) throw new IllegalArgumentException("Expected x | z for morning.neighbour.at");
        float x = Float.parseFloat(fields[0].trim()), z = Float.parseFloat(fields[1].trim());
        if (!VillageLayout.walkable(x, z) || !AshoreDirector.allowsWalking(x, z))
            throw new IllegalArgumentException("morning.neighbour.at must stand on a walkable path");
        return new AshoreDirector.Neighbour(id, neighbour.name(), new VillageLayout.Point(x, z));
    }

    /** One speech: "Speaker | text", whose text splits into beats on further bars. */
    private static List<Line> lines(String value, String key, int day) {
        String[] parts = value.split("\\|", 2);
        String speaker = AugustinVoice.plain(parts[0]);
        String text = parts.length == 2 ? AugustinVoice.plain(parts[1]) : "";
        if (speaker.isEmpty() || text.isEmpty())
            throw new IllegalArgumentException("Expected speaker | text at " + key);
        List<Line> lines = new ArrayList<>();
        for (String beat : text.split("\\|", -1)) {
            beat = beat.trim();
            if (beat.isEmpty()) throw new IllegalArgumentException("Empty beat at " + key);
            lines.add(new Line(speaker, beat, VoiceBlips.type(speaker, day, beat)));
        }
        return lines;
    }

    private static List<Task> tasks(Properties script, String key, String requiredKey, int day) {
        boolean configured = script.containsKey(requiredKey);
        Set<String> required = Arrays.stream(script.getProperty(requiredKey, "").split(","))
            .map(String::trim).filter(id -> !id.isEmpty()).collect(java.util.stream.Collectors.toUnmodifiableSet());
        return Arrays.stream(script.getProperty(key, "").split(","))
            .map(String::trim).filter(id -> !id.isEmpty())
            .map(id -> Task.parse(script, id, required, configured, day)).toList();
    }

    MorningDirector morning() { return new MorningDirector(day, this, morningTasks, artifacts, morningNeighbour, morningHome); }

    void repeatMonologue(String trigger) {
        for (Scene scene : scenes) {
            if (scene.kind() == Kind.MONOLOGUE && scene.trigger().equals(trigger) && !queue.contains(scene)) {
                fired.remove(scene.id());
                fire(trigger);
                return;
            }
        }
    }

    List<String> completedScenes() {
        return scenes.stream().filter(scene -> fired.contains(scene.id()) && !queue.contains(scene))
            .map(Scene::id).toList();
    }

    void restoreCompletedScenes(List<String> ids) {
        for (Scene scene : scenes)
            if (ids.contains(scene.id())) fired.add(scene.id());
    }

    boolean hasUnfiredSceneFor(String trigger) {
        return scenes.stream().anyMatch(scene -> scene.trigger().equals(trigger) && !fired.contains(scene.id()));
    }

    boolean completed(String id) { return fired.contains(id) && queue.stream().noneMatch(s -> s.id().equals(id)); }

    boolean cutsceneFor(String trigger) {
        return scenes.stream().anyMatch(s -> s.trigger().equals(trigger) && s.kind() == Kind.CUTSCENE);
    }

    boolean anyCompletedFor(String trigger) {
        return scenes.stream().anyMatch(s -> s.trigger().equals(trigger) && completed(s.id()));
    }

    String sceneFor(String trigger) {
        return scenes.stream().filter(s -> s.trigger().equals(trigger)).map(Scene::id).findFirst().orElse("");
    }

    String nextCutscene(String trigger) {
        return scenes.stream().filter(s -> s.trigger().equals(trigger) && s.kind() == Kind.CUTSCENE
            && !fired.contains(s.id())).map(Scene::id).findFirst().orElse("");
    }

    List<String> cutscenesFor(List<String> triggers) {
        return scenes.stream().filter(s -> s.kind() == Kind.CUTSCENE && triggers.contains(s.trigger()))
            .map(Scene::id).toList();
    }

    /** Cast visible when Carlo first steps ashore, without advancing the active story. */
    public List<NpcStaging.Pose> landingCast() {
        return new AshoreDirector(day, this, neighbours, tasks, artifacts, banner).villageCast();
    }

    /** Clear offshore dialogue before handing control to ashore interactions. */
    AshoreDirector land(int day) {
        while (kind() != null) advanceLine();
        if (day == 1 && completed("arrive-home")) fire("shore");
        return new AshoreDirector(day, this, neighbours, tasks, artifacts, banner);
    }

    public void fire(String... triggers) {
        List<String> event = List.of(triggers);
        for (Scene scene : scenes)
            if (event.contains(scene.trigger()) && fired.add(scene.id())) queue.addLast(scene);
    }

    public String sceneId() { return queue.isEmpty() ? "" : queue.element().id(); }
    public Kind kind() { return queue.isEmpty() ? null : queue.element().kind(); }
    public boolean cutsceneActive() { return kind() == Kind.CUTSCENE; }
    public String speaker() { return queue.isEmpty() ? "" : currentLine().speaker(); }
    public String line() { return queue.isEmpty() ? "" : currentLine().text(); }
    public int lineIndex() { return lineIndex; }
    /** The current line's typing and voice blips. */
    public VoiceBlips.Typing typing() { return queue.isEmpty() ? VoiceBlips.Typing.NONE : currentLine().typing(); }
    /** Seconds the current Monologue line has been up; cutscene lines are timed by their director. */
    public float lineAge() { return lineAge; }
    private Line currentLine() { return queue.element().lines().get(lineIndex); }

    /** Seconds a cutscene line stays on screen before a click may skip it. */
    public static final float SKIP_GUARD = .3f;

    /**
     * On foot, after {@link #SKIP_GUARD} seconds a click finishes a Monologue line still typing,
     * or moves to the next line once it has typed out.
     */
    public boolean skipMonologueLine() {
        if (kind() != Kind.MONOLOGUE || lineAge < SKIP_GUARD) return false;
        float typed = typing().duration();
        if (lineAge < typed - 1e-3f) lineAge = typed;
        else advanceLine();
        return true;
    }

    public void advanceLine() {
        if (queue.isEmpty()) return;
        lineAge = 0;
        if (++lineIndex == queue.element().lines().size()) {
            queue.removeFirst();
            lineIndex = 0;
        }
    }

    /** Monologues advance on a reading timer. Other scenes advance when their caller is ready. */
    public void update(float dt) {
        if (!Float.isFinite(dt) || dt <= 0) return;
        while (kind() == Kind.MONOLOGUE) {
            float remaining = VoiceBlips.seconds(Math.max(3f, 1.6f + line().length() * .065f), typing()) - lineAge;
            if (dt < remaining) {
                lineAge += dt;
                return;
            }
            dt -= remaining;
            advanceLine();
        }
    }
}
