package com.mariana.model;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Tasks and Artifacts (#41): reach is measured to the object, a look counts anywhere on it, a faint prompt shows
 * in reach, and every Task and Artifact on every Day can be used from a real patch of floor at an easy angle.
 */
public final class ReachChecks {
    private ReachChecks() {}

    /** Square metres of floor each Task and Artifact must be usable from, looking at its centre. */
    static final double MIN_AREA = .12;
    private static final float GRID = .05f;

    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void verify() throws Exception {
        boxes();
        for (int day = 1; day <= 5; day++) {
            usableFromEnoughFloor(day, true);
            usableFromEnoughFloor(day, false);
        }
        gazeAnywhereOnTheObject();
        faintWhenNotLooking();
        wallsSeparateRooms();
        nearestAlongTheGazeWins();
        bedroomInTheEvening();
        artifactsNeverGateOrFilm();
        artifactLinesPlayOncePerDay();
        catalogueRules();
        noCalendarYears();
    }

    private static void boxes() {
        var box = Reach.Box.centred(1, 1, 1, .4f, .2f, .6f);
        check(box.reach(1, 1) == 0, "Standing over the footprint is no reach at all");
        check(Math.abs(box.reach(1.5f, 1) - .3) < 1e-6, "Reach is measured to the nearest edge, not the centre");
        check(Math.abs(box.hit(0, 1, 1, 1, 0, 0, 0) - .8) < 1e-6, "A gaze enters the box at its near face");
        check(Double.isNaN(box.hit(0, 2, 1, 1, 0, 0, 0)), "A gaze over the box misses it");
        check(!Double.isNaN(box.hit(0, 1.15, 1, 1, 0, 0, .08)), "The margin forgives a near miss");
        check(Reach.eye(1) == Reach.CHILD_EYE && Reach.eye(2) == Reach.ADULT_EYE, "Carlo is a child only on Day 1");
    }

    /** The Morning (wake finished) or the evening of a Day, ready for Carlo to walk around. */
    private record Phase(StoryRunner story, List<Task> tasks, List<Artifact> artifacts,
                         Supplier<List<Reach.Target>> usable, Sighting sight) {}

    private interface Sighting { Reach.Sight at(VillageLayout.Point position, float yaw, float pitch, float eyeY); }

    private static Phase phase(int day, boolean morning) {
        StoryRunner story = StoryRunner.load(day);
        if (morning) {
            MorningDirector director = story.morning();
            while (story.kind() != null) story.advanceLine();
            director.advance(10);
            return new Phase(story, director.tasks(), director.artifacts(), director::usable, director::sight);
        }
        AshoreDirector director = story.land(day);
        while (story.kind() != null) story.advanceLine();
        if (day == 1) {
            story.fire("shore");
            while (story.kind() != null) story.advanceLine();
        }
        return new Phase(story, director.tasks(), director.artifacts(), director::usable, director::sight);
    }

    private static void usableFromEnoughFloor(int day, boolean morning) {
        Phase phase = phase(day, morning);
        String when = "Day " + day + (morning ? " Morning" : " evening");
        var targets = new ArrayList<Reach.Target>(phase.artifacts());
        targets.addAll(phase.tasks());
        for (Reach.Target target : targets) {
            // House Cutscenes unlock one at a time: play the Tasks before this one first.
            if (target instanceof Task) {
                for (Task before : phase.tasks()) {
                    if (before == target) break;
                    phase.story().fire(before.trigger());
                    while (phase.story().kind() != null) phase.story().advanceLine();
                }
            }
            check(phase.usable().get().contains(target), when + ": " + target.id() + " is offered");
            String name = when + " " + target.id();
            check(usable(phase, target, target.standing(), day), name + " is usable from its own standing place");
            int points = 0;
            var box = target.bounds();
            for (float x = box.minX() - Reach.ARM; x <= box.maxX() + Reach.ARM; x += GRID)
                for (float z = box.minZ() - Reach.ARM; z <= box.maxZ() + Reach.ARM; z += GRID)
                    if (usable(phase, target, new VillageLayout.Point(x, z), day)) points++;
            double area = points * GRID * GRID;
            check(area >= MIN_AREA, name + " is usable from only " + String.format("%.2f", area) + " m2 of floor");
        }
    }

    /** Standing here (target metres) Carlo's prompt is this target, looking at its centre without straining. */
    private static boolean usable(Phase phase, Reach.Target target, VillageLayout.Point at, int day) {
        boolean house = target.place().indoors();
        if (!Artifact.floor(target.place()).test(at.x(), at.z())) return false;
        float eye = Reach.eye(day) + (house ? HousePlan.SLAB : VillageLayout.ground(at.x(), at.z()));
        float[] aim = Reach.aim(target.place(), at.x(), eye, at.z(), target.bounds());
        if (aim[1] < Reach.COMFORT_DOWN || aim[1] > Reach.COMFORT_UP) return false;
        var world = house ? AshoreDirector.toWorld(at.x(), at.z()) : at;
        var sight = phase.sight().at(world, aim[0], aim[1], house ? eye : eye);
        return sight != null && sight.looking() && sight.target() == target;
    }

    private static Reach.Target target(List<? extends Reach.Target> targets, String id) {
        return targets.stream().filter(target -> target.id().equals(id)).findFirst()
            .orElseThrow(() -> new AssertionError("Missing " + id));
    }

    /** Eye position and camera angles that look from a target's standing place at a point (target metres). */
    private static float[] look(Reach.Target target, int day, float x, float y, float z) {
        var at = target.standing();
        float eye = Reach.eye(day) + (target.place().indoors() ? HousePlan.SLAB : VillageLayout.ground(at.x(), at.z()));
        float[] aim = Reach.aim(target.place(), at.x(), eye, at.z(), Reach.Box.centred(x, y, z, .001f, .001f, .001f));
        return new float[] {aim[0], aim[1], eye};
    }

    private static void gazeAnywhereOnTheObject() {
        Phase phase = phase(3, false);
        var bed = target(phase.artifacts(), "vincent-bed");
        var box = bed.bounds();
        float[] corner = look(bed, 3, box.minX() + .05f, box.maxY(), box.maxZ() - .05f);
        var sight = phase.sight().at(bed.world(), corner[0], corner[1], corner[2]);
        check(sight != null && sight.looking() && sight.target() == bed, "Looking at a corner of the bed counts");
    }

    private static void faintWhenNotLooking() {
        Phase phase = phase(2, true);
        var bucket = target(phase.artifacts(), "bucket");
        var at = bucket.world();
        float[] centre = look(bucket, 2, bucket.bounds().x(), bucket.bounds().y(), bucket.bounds().z());
        var away = phase.sight().at(at, centre[0] + 180, 0, centre[2]);
        check(away != null && !away.looking() && away.target() == bucket,
            "In reach but looking away, the bucket still offers its faint prompt");
        var far = AshoreDirector.toWorld(.5f, -3.9f);
        var none = phase.sight().at(far, centre[0], centre[1], centre[2]);
        check(none == null || none.target() != bucket, "Out of reach, the bucket offers nothing");
    }

    private static void wallsSeparateRooms() {
        Phase phase = phase(2, true);
        var marks = target(phase.artifacts(), "height-marks");
        // Just through the doorway, inside the bedroom: within arm's reach, but on the other side of the wall.
        var bedroom = AshoreDirector.toWorld(3.80f, -1.40f);
        check(!Reach.inReach(marks, bedroom), "The door-frame marks face the living room, not the bedroom");
        var letter = target(phase.artifacts(), "acceptance-letter");
        check(!Reach.inReach(letter, AshoreDirector.toWorld(3.45f, -.70f)), "The bedroom letter is out of reach from the living room");
        // A face only works from its own side: the notice faces +z, so the far side of its pole sees bare concrete.
        var notice = target(phase.artifacts(), "brownout-notice");
        var box = notice.bounds();
        check(Reach.inReach(notice, new VillageLayout.Point(box.x(), box.maxZ() + .60f)), "The notice is in reach from in front");
        check(!Reach.inReach(notice, new VillageLayout.Point(box.x(), box.minZ() - .40f)), "The notice can't be read from behind its pole");
        check(notice.facing() == Reach.Facing.PLUS_Z && Reach.Facing.PLUS_Z.yaw() == 0 && Reach.Facing.MINUS_X.yaw() == -90,
            "Faces turn a model's front toward the reader");
    }

    private static void nearestAlongTheGazeWins() {
        Phase phase = phase(2, true);
        var notebook = target(phase.tasks(), "notebook");
        var tin = target(phase.artifacts(), "medicine-tin");
        for (var aimed : List.of(notebook, tin)) {
            var b = aimed.bounds();
            float[] view = look(notebook, 2, b.x(), b.y(), b.z());
            var sight = phase.sight().at(notebook.world(), view[0], view[1], view[2]);
            check(sight != null && sight.looking() && sight.target() == aimed,
                "On the nightstand, the " + aimed.id() + " Carlo looks at is the one he uses");
        }
    }

    private static void bedroomInTheEvening() {
        Phase phase = phase(3, false);
        var letter = target(phase.artifacts(), "acceptance-letter");
        check(AshoreDirector.houseX(letter.world()) > HousePlan.Room.BEDROOM.area.left(), "The letter is in the bedroom");
        var b = letter.bounds();
        float[] view = look(letter, 3, b.x(), b.y(), b.z());
        var sight = phase.sight().at(letter.world(), view[0], view[1], view[2]);
        check(sight != null && sight.looking() && sight.target() == letter, "Evening Artifacts are usable in the bedroom too");
    }

    private static void artifactsNeverGateOrFilm() {
        for (int day = 1; day <= 5; day++) {
            StoryRunner story = StoryRunner.load(day);
            for (Artifact artifact : Artifact.forDay(day)) {
                check(!story.cutsceneFor(artifact.trigger()), "Day " + day + ": " + artifact.id() + " never starts a Cutscene");
                check(story.hasUnfiredSceneFor(artifact.trigger()), "Day " + day + ": " + artifact.id() + " has its line");
            }
            var morning = story.morning();
            while (story.kind() != null) story.advanceLine();
            morning.advance(10);
            // Every required Task done and no Artifact looked at: the front door opens.
            for (Task task : morning.tasks()) {
                if (!task.required()) continue;
                story.fire(task.trigger());
                while (story.kind() != null) story.advanceLine();
            }
            var inside = AshoreDirector.toWorld(HousePlan.ENTRY_X, HousePlan.ENTRY_Z);
            check(morning.useFrontDoor(inside) != null, "Day " + day + ": unseen Artifacts never hold the front door");
        }
    }

    private static void artifactLinesPlayOncePerDay() {
        StoryRunner story = StoryRunner.load(2);
        MorningDirector morning = story.morning();
        while (story.kind() != null) story.advanceLine();
        var picture = target(morning.artifacts(), "family-picture");
        check(morning.use(picture.world()), "The family picture can be looked at");
        check("Rest in peace, Pa.".equals(story.line()), "Day 2's picture line plays: " + story.line());
        while (story.kind() != null) story.advanceLine();
        AshoreDirector evening = story.land(2);
        check(!evening.usable().contains(evening.artifacts().stream()
            .filter(artifact -> artifact.id().equals("family-picture")).findFirst().orElseThrow()),
            "Seen in the Morning, the picture's line does not play again that evening");
        check(story.completedScenes().contains("family-picture"), "The Artifact line is saved with the Day's scenes");
    }

    private static void catalogueRules() throws IOException {
        var ids = Artifact.ids();
        for (String id : List.of("medicine-tin", "acceptance-letter", "tuition-receipts", "height-marks", "papa-hat",
                "old-calendar", "brownout-notice", "flood-line"))
            check(ids.contains(id), "The catalogue has the " + id);
        check(!Artifact.present("papa-hat", 1) && Artifact.present("papa-hat", 2), "Papa wears his hat on Day 1");
        check(Artifact.present("height-marks", 1) && Artifact.present("height-marks", 5), "The height marks are there every Day");
        check(Artifact.present("brownout-notice", 1) && Artifact.present("flood-line", 3), "The Village Artifacts are there every Day");
        check(Artifact.forDay(2).stream().noneMatch(artifact -> artifact.id().equals("papa-hat")),
            "An Artifact without a line is only there to be noticed");
        Properties script = load("/story/artifacts.properties");
        Properties broken = (Properties) script.clone();
        broken.setProperty("artifact.bucket.line", "");
        expectInvalid(broken, "a prompt without a line");
        broken = (Properties) script.clone();
        broken.setProperty("artifact.bucket", "Look | bedroom | 1.15 .28 -.70 | .36 .36 .36");
        expectInvalid(broken, "a bedroom Artifact standing in the living room");
        broken = (Properties) script.clone();
        broken.setProperty("artifact.bucket.line.4", "Carlo | Not here.");
        expectInvalid(broken, "a line for a Day the Artifact is absent");
        broken = (Properties) script.clone();
        broken.setProperty("artifact.bucket.faces", "up");
        expectInvalid(broken, "a face that is not +x, -x, +z or -z");
    }

    private static void expectInvalid(Properties script, String what) {
        try {
            Artifact.parse(script);
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Artifacts reject " + what);
    }

    private static Properties load(String path) throws IOException {
        Properties script = new Properties();
        try (InputStream in = ReachChecks.class.getResourceAsStream(path)) {
            if (in == null) throw new IOException("Missing " + path);
            script.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return script;
    }

    /** Ages and months only: no calendar year in any story text or setting. */
    private static void noCalendarYears() throws IOException {
        Pattern year = Pattern.compile("(?<![\\d.])(1[89]|20)\\d\\d(?![\\d.])");
        var files = new ArrayList<String>(List.of("/story/artifacts.properties"));
        for (int day = 1; day <= 5; day++) files.add("/story/day" + day + ".properties");
        for (String file : files) {
            Properties script = load(file);
            for (String key : script.stringPropertyNames())
                check(!year.matcher(script.getProperty(key)).find(), file + " " + key + " names a calendar year");
        }
        check(Set.copyOf(Artifact.ids()).size() == Artifact.ids().size(), "Artifact ids are unique");
    }
}
