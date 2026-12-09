package com.mariana.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.mariana.model.AshoreDirector.Neighbour;
import com.mariana.model.VillageLayout.Point;

/**
 * One day's Morning: Carlo wakes, does the house Tasks, walks the village and leaves for the bangka.
 * Its progress lasts until Carlo heads out to sea. Day 1 meets Papa at the shore; later days board alone.
 */
public final class MorningDirector {
    public static final Point AUGUSTIN_AT_SHORE = new Point(VillageLayout.LANDING.x() + .45f, VillageLayout.LANDING.z());
    /** Day 1's bucket waits in the kitchen; on later days Papa's bucket stands by the front door. */
    public static final float BUCKET_X = 2.31f, BUCKET_Z = -4.03f, DOOR_BUCKET_X = 1.15f, DOOR_BUCKET_Z = -.70f;
    /** Day 3: the printed tarpaulin banner lies flat on the back half of the dining table, clear of the breakfast plate. */
    public static final float BANNER_X = HousePlan.Fixture.TABLE.x, BANNER_Z = HousePlan.Fixture.TABLE.z - .12f;
    static final String WAKE = "morning-wake", SHORE = "morning-shore", LAUNCH = "morning-launch",
        NEIGHBOUR = "morning-neighbour";
    private static final float AUGUSTIN_EXIT_SECONDS = 3.6f, GREETING_REACH = 5f;
    private static final Point PORCH = AshoreDirector.toWorld(HousePlan.ENTRY_X, HousePlan.PORCH_Z);
    private static final float WALK = (float)Math.hypot(PORCH.x() - VillageLayout.LANDING.x(),
        PORCH.z() - VillageLayout.LANDING.z()) - VillageLayout.REACH;

    private final int day;
    private final StoryRunner story;
    private final List<Task> tasks;
    private final List<Artifact> artifacts;
    private final Neighbour neighbour;
    private final Set<NpcStaging.Cast> home;
    /** Tasks whose scenes Maria shares with Carlo: she does her pre-meal chores until they are done. */
    static final Set<String> MARIA_TASKS = Set.of("breakfast", "banner", "dinner", "talk-to-mama", "tv");
    private final HouseChores chores = new HouseChores();
    private Task activeTask;
    /** Extra triggers fired with a Task's own, such as the household's shortfall line after breakfast. */
    private final java.util.Map<String, String> alongside = new java.util.HashMap<>();
    private Point carlo, position;
    private float sceneTime, beatTime, augustinExitTime, daylight, clock;

    MorningDirector(int day, StoryRunner story, List<Task> tasks, List<Artifact> artifacts, Neighbour neighbour,
                    Set<NpcStaging.Cast> home) {
        this.day = day;
        this.story = story;
        this.tasks = tasks;
        this.artifacts = artifacts;
        this.neighbour = neighbour;
        this.home = home;
        story.fire(WAKE);
    }

    public int day() { return day; }
    /** Papa is alive only on Day 1: he wakes Carlo and waits at the shore. */
    public boolean withPapa() { return story.cutsceneFor(SHORE); }
    public List<Task> tasks() { return tasks; }
    public List<Artifact> artifacts() { return artifacts; }
    public Neighbour neighbour() { return neighbour; }
    /** Who is in the house this Morning. Papa is only staged while he wakes Carlo. */
    public boolean home(NpcStaging.Cast cast) { return home.contains(cast); }

    /** The Tasks and Artifacts not yet used this Morning, while nothing else plays. */
    List<Reach.Target> usable() {
        if (cutsceneActive() || story.kind() != null) return List.of();
        var usable = new ArrayList<Reach.Target>();
        for (Task task : tasks) if (story.hasUnfiredSceneFor(task.trigger())) usable.add(task);
        for (Artifact artifact : artifacts) if (story.hasUnfiredSceneFor(artifact.trigger())) usable.add(artifact);
        return usable;
    }

    /** What Carlo can use from here, and whether he is looking at it. Yaw/pitch are camera degrees; see {@link Reach}. */
    public Reach.Sight sight(Point position, float yaw, float pitch, float eyeY) {
        return Reach.sight(usable(), position, yaw, pitch, eyeY);
    }

    /** The closest usable Task or Artifact in reach, whatever Carlo is looking at. */
    public Reach.Target nearest(Point position) { return Reach.nearest(usable(), position); }

    /** Use the closest Task or Artifact in reach. */
    public boolean use(Point position) { return use(nearest(position)); }

    /** Use the Task or Artifact Carlo is looking at. */
    public boolean use(Point position, float yaw, float pitch, float eyeY) {
        var sight = sight(position, yaw, pitch, eyeY);
        return sight != null && sight.looking() && use(sight.target());
    }

    private boolean use(Reach.Target target) {
        if (target == null || !usable().contains(target)) return false;
        start(target.trigger());
        activeTask = story.cutsceneActive() && target instanceof Task task ? task : null;
        return true;
    }

    public Point useFrontDoor(Point position) {
        Point destination = AshoreDirector.frontDoorDestination(position);
        if (destination == null || cutsceneActive()) return null;
        Task missing = firstMissingTask();
        if (AshoreDirector.indoors(position) && missing != null) {
            story.repeatMonologue("door-" + missing.id());
            return null;
        }
        return destination;
    }

    private Task firstMissingTask() {
        for (Task task : tasks) {
            if (task.required() && !story.anyCompletedFor(task.trigger()))
                return task;
        }
        return null;
    }

    public boolean meetAtShore(Point position) {
        if (!withPapa() || cutsceneActive() || story.kind() != null || firstMissingTask() != null || story.completed(SHORE)
                || !position.near(AUGUSTIN_AT_SHORE, VillageLayout.REACH)) return false;
        start(SHORE);
        return true;
    }

    /** Days 2-5: Carlo clicks the moored bangka. A greeting still on screen gives way to his last line. */
    public boolean board(Point position) {
        if (withPapa() || cutsceneActive() || firstMissingTask() != null || story.completed(LAUNCH)
                || AshoreDirector.indoors(position) || !position.near(VillageLayout.LANDING, VillageLayout.REACH)) return false;
        while (story.kind() == StoryRunner.Kind.MONOLOGUE) story.advanceLine();
        start(LAUNCH);
        return true;
    }

    /** Skip: finish what is playing, then mark the wake, every required Task and the leaving scene done. */
    void skip() {
        finishScenes();
        story.fire(WAKE);
        finishScenes();
        for (Task task : tasks) {
            if (!task.required() || story.anyCompletedFor(task.trigger())) continue;
            fireWith(task.trigger());
            finishScenes();
        }
        story.fire(withPapa() ? SHORE : LAUNCH);
        finishScenes();
        augustinExitTime = AUGUSTIN_EXIT_SECONDS;
        activeTask = null;
        sceneTime = beatTime = 0;
    }

    private void finishScenes() { while (story.kind() != null) story.advanceLine(); }

    public boolean atBangka(Point position) {
        return !withPapa() && !AshoreDirector.indoors(position) && position.near(VillageLayout.LANDING, VillageLayout.REACH);
    }

    /** Carlo's footsteps: the sky brightens toward the bangka, and the day's Neighbour greets him on the way. */
    void follow(Point position) {
        this.position = position;
        if (AshoreDirector.indoors(position)) return;
        carlo = position;
        float left = (float)Math.hypot(position.x() - VillageLayout.LANDING.x(), position.z() - VillageLayout.LANDING.z())
            - VillageLayout.REACH;
        daylight = Math.max(daylight, 1 - Math.max(0, Math.min(1, left / WALK)));
        if (neighbour != null && !cutsceneActive() && position.near(neighbour.position(), GREETING_REACH))
            story.fire(NEIGHBOUR);
    }

    /** The day's Neighbour on the walk, turned toward Carlo. */
    public NpcStaging.Pose neighbourPose() {
        if (neighbour == null) return null;
        Point at = neighbour.position();
        String greeting = story.sceneFor(NEIGHBOUR);
        boolean playing = !greeting.isEmpty() && story.sceneId().equals(greeting);
        boolean speaking = playing && story.speaker().equalsIgnoreCase(neighbour.name());
        boolean greeted = playing || !greeting.isEmpty() && story.completed(greeting);
        String model = NpcStaging.model(NpcStaging.Cast.NEIGHBOUR, neighbour.id(), day);
        if (!greeted) {
            // While she waits, small chores in place at her mark.
            var chore = VillageRoutines.neighbourChores(neighbour.id(), at, 90, false)
                .sample(neighbour.id(), clock, NpcStaging.neighbourOffset(neighbour.id()), NpcStaging.Look.AHEAD);
            return new NpcStaging.Pose(neighbour.id(), NpcStaging.Cast.NEIGHBOUR, model, at.x(), at.z(), chore.yaw(), 0,
                chore.move(), chore.phase(), NpcStaging.Look.AHEAD);
        }
        float yaw = carlo == null ? 90 : (float)Math.toDegrees(Math.atan2(carlo.x() - at.x(), carlo.z() - at.z()));
        return new NpcStaging.Pose(neighbour.id(), NpcStaging.Cast.NEIGHBOUR, model, at.x(), at.z(), yaw, 0,
            speaking ? NpcStaging.Move.TALK : NpcStaging.Move.IDLE, -1, NpcStaging.Look.CARLO);
    }

    /** Free-roam time: Maria's chores and the village routines move on while Carlo has control. */
    public void tend(float dt) {
        if (!Float.isFinite(dt) || dt <= 0) return;
        clock += dt;
        var scripted = NpcStaging.scriptedHouse(this);
        var maria = NpcStaging.maria(scripted);
        if (maria == null) return;
        chores.update(dt, new HouseChores.Scene(maria, choresHeld(), !mariaWaiting(),
            story.kind() == StoryRunner.Kind.MONOLOGUE && speaking(NpcStaging.Cast.MARIA),
            carloInHouse(), calling(), floorMarks(), others(scripted)));
    }

    /** Seconds of free roam this Morning; the village routines run on it. */
    public float clock() { return clock; }
    HouseChores chores() { return chores; }
    /** Films hold Maria on her scripted mark. */
    boolean choresHeld() { return cutsceneActive(); }

    private boolean mariaWaiting() {
        return tasks.stream().anyMatch(task -> MARIA_TASKS.contains(task.id()) && !story.anyCompletedFor(task.trigger()));
    }

    private Point carloInHouse() {
        return position == null || !AshoreDirector.indoors(position) ? null
            : new Point(AshoreDirector.houseX(position), AshoreDirector.houseZ(position));
    }

    /** Pending Tasks whose scenes stage Maria: Carlo near one calls her back to her mark. */
    private List<Point> calling() {
        var points = new ArrayList<Point>();
        for (Task task : tasks)
            if (story.hasUnfiredSceneFor(task.trigger()) && (story.cutsceneFor(task.trigger()) || MARIA_TASKS.contains(task.id())))
                points.add(centre(task));
        return points;
    }

    /** Where a Task's object or person is, in house metres. */
    static Point centre(Task task) { return new Point(task.bounds().x(), task.bounds().z()); }

    private List<Point> floorMarks() {
        var points = new ArrayList<Point>();
        for (Task task : tasks) points.add(centre(task));
        if (bucketInKitchen()) points.add(new Point(BUCKET_X, BUCKET_Z));
        if (bucketByDoor()) points.add(new Point(DOOR_BUCKET_X, DOOR_BUCKET_Z));
        return points;
    }

    static List<Point> others(NpcStaging.House house) {
        return house.people().stream().filter(pose -> pose.cast() != NpcStaging.Cast.MARIA)
            .map(pose -> new Point(pose.x(), pose.z())).toList();
    }

    /** One before dawn (dark sky, lamps lit), zero once Carlo reaches the bangka and the 05:00 light at sea. */
    public float predawn() {
        return 1 - Math.max(0, Math.min(1, daylight));
    }

    public boolean played(String sceneId) { return story.completed(sceneId); }

    private void start(String trigger) {
        sceneTime = beatTime = 0;
        fireWith(trigger);
    }

    private void fireWith(String trigger) {
        String extra = alongside.get(trigger);
        if (extra == null) story.fire(trigger);
        else story.fire(trigger, extra);
    }

    /**
     * The household's Morning: Maria's line after breakfast when yesterday left the family short, and
     * Carlo's on waking when bills are still owed. Only scenes the Day's script defines play.
     */
    void household(boolean familyShort, boolean billsOwed) {
        if (familyShort) alongside.put(Task.TRIGGER + "breakfast", "morning-family-short");
        if (billsOwed) story.fire("morning-bills-owed");
    }

    public boolean cutsceneActive() { return !scene().isEmpty(); }
    public String scene() {
        if (story.cutsceneActive()) return story.sceneId();
        return augustinLeaving() ? WAKE : "";
    }
    /** The Task whose Cutscene is playing, for Carlo to turn toward. */
    public Task activeTask() { return story.cutsceneActive() ? activeTask : null; }

    /** What Carlo looks at during the active Task's Cutscene, in house metres: the object, not his own feet. */
    public Point focus() {
        Task task = activeTask();
        return task == null ? null : new Point(task.bounds().x(), task.bounds().z());
    }

    public boolean augustinLeaving() {
        return withPapa() && story.completed(WAKE) && augustinExitTime < AUGUSTIN_EXIT_SECONDS;
    }
    public float augustinExitProgress() { return augustinExitTime / AUGUSTIN_EXIT_SECONDS; }
    public float sceneTime() { return sceneTime; }
    public boolean readyForSea() { return story.completed(withPapa() ? SHORE : LAUNCH); }
    public boolean bucketInKitchen() { return withPapa() && !story.completed("bucket"); }
    public boolean bucketByDoor() { return !withPapa() && Artifact.present("bucket", day); }
    boolean speaking(NpcStaging.Cast cast) { return story.speaker().equalsIgnoreCase(cast.name()); }

    private float lineDuration() { return VoiceBlips.seconds(3.4f + story.line().length() * .09f, story.typing()); }
    /** Seconds the current cutscene line has been up. */
    public float lineTime() { return beatTime; }

    /**
     * After {@link StoryRunner#SKIP_GUARD} seconds a click finishes a line still typing,
     * or jumps to the next cutscene line once it has typed out.
     */
    public boolean skipLine() {
        if (!story.cutsceneActive() || beatTime < StoryRunner.SKIP_GUARD) return false;
        float typed = story.typing().duration();
        advance((beatTime < typed - 1e-3f ? typed : lineDuration()) - beatTime);
        return true;
    }

    public void advance(float seconds) {
        if (!Float.isFinite(seconds) || seconds <= 0) return;
        while (story.cutsceneActive()) {
            float duration = lineDuration();
            float step = Math.min(seconds, duration - beatTime);
            beatTime += step;
            sceneTime += step;
            seconds -= step;
            if (beatTime < duration) return;
            story.advanceLine();
            beatTime = 0;
        }
        if (augustinLeaving()) {
            float step = Math.min(seconds, AUGUSTIN_EXIT_SECONDS - augustinExitTime);
            augustinExitTime += step;
            seconds -= step;
        }
        story.update(seconds);
    }
}
