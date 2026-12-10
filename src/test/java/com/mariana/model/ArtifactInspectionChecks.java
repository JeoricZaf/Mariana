package com.mariana.model;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;

/**
 * Close-up Artifact inspection: which Artifacts Carlo picks up and turns over, and how the held Artifact turns,
 * tips, zooms and settles.
 */
public final class ArtifactInspectionChecks {
    private ArtifactInspectionChecks() {}

    static final List<String> INSPECTED = List.of("family-picture", "exam-result", "medicine-tin",
        "acceptance-letter", "tuition-receipts", "old-calendar", "brownout-notice", "bucket");
    static final List<String> LOOKED_AT = List.of("height-marks", "flood-line", "vincent-bed", "papa-hat");

    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    private static boolean near(float a, float b, float within) { return Math.abs(a - b) <= within; }

    public static void verify() throws Exception {
        whichArtifactsAreInspected();
        configRules();
        openAndClose();
        turnAllTheWayRound();
        pitchStops();
        zoomStops();
        keysTurnLikeDragging();
        resetTakesTheShortWay();
        settlesSmoothly();
        badInputIsIgnored();
    }

    private static void whichArtifactsAreInspected() {
        for (String id : INSPECTED) {
            check(Artifact.ids().contains(id), "The catalogue has the " + id);
            check(Artifact.inspectable(id), id + " is picked up and inspected");
            check(!Artifact.title(id).isBlank(), id + " has a title while held");
        }
        for (String id : LOOKED_AT) {
            check(Artifact.ids().contains(id), "The catalogue has the " + id);
            check(!Artifact.inspectable(id), id + " is only looked at where it is");
            check(Artifact.title(id).isEmpty(), id + " has no inspection title");
        }
        check(Artifact.ids().stream().filter(Artifact::inspectable).count() == INSPECTED.size(),
            "Exactly the eight chosen Artifacts are inspected");
        check(Artifact.title("family-picture").equals("Family picture"), "The family picture's title");
        check(Artifact.title("exam-result").equals("Board exam result"), "The exam result's title");
        check(Artifact.title("medicine-tin").equals("Biscuit tin"), "The tin's title");
        check(Artifact.title("acceptance-letter").equals("College acceptance letter"), "The letter's title");
        check(Artifact.title("tuition-receipts").equals("Tuition receipts"), "The receipts' title");
        check(Artifact.title("old-calendar").equals("Old wall calendar"), "The calendar's title");
        check(Artifact.title("brownout-notice").equals("Brownout notice"), "The notice's title");
        check(Artifact.title("bucket").equals("Papa's bucket"), "The bucket's title");
        // The record's own accessors agree with the catalogue on every Day it is there.
        for (int day = 1; day <= 5; day++)
            for (Artifact artifact : Artifact.forDay(day)) {
                check(artifact.inspectable() == Artifact.inspectable(artifact.id()), "inspectable() reads the catalogue");
                check(artifact.title().equals(Artifact.title(artifact.id())), "title() reads the catalogue");
            }
    }

    private static void configRules() throws IOException {
        Properties script = new Properties();
        try (InputStream in = Artifact.class.getResourceAsStream(Artifact.PATH)) {
            if (in == null) throw new IOException("Missing " + Artifact.PATH);
            script.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        Properties plain = (Properties) script.clone();
        plain.remove("artifact.bucket.inspect");
        plain.remove("artifact.bucket.title");
        check(Artifact.parse(plain).stream().filter(entry -> entry.id().equals("bucket")).noneMatch(Artifact.Entry::inspect),
            "An Artifact is not inspected unless it says so");
        Properties broken = (Properties) script.clone();
        broken.setProperty("artifact.bucket.inspect", "yes");
        expectInvalid(broken, "an inspect flag that is not true or false");
        broken = (Properties) script.clone();
        broken.remove("artifact.bucket.title");
        expectInvalid(broken, "an inspected Artifact without a title");
        broken = (Properties) script.clone();
        broken.setProperty("artifact.flood-line.title", "Flood line");
        expectInvalid(broken, "a title on an Artifact that is not inspected");
    }

    private static void expectInvalid(Properties script, String what) {
        try {
            Artifact.parse(script);
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Artifacts reject " + what);
    }

    private static Artifact artifact(String id) {
        for (int day = 1; day <= 5; day++)
            for (Artifact artifact : Artifact.forDay(day)) if (artifact.id().equals(id)) return artifact;
        throw new AssertionError("No Day has " + id + " to look at");
    }

    private static ArtifactInspection held() {
        var inspection = new ArtifactInspection();
        check(inspection.open(artifact("exam-result")), "The exam result can be picked up");
        return inspection;
    }

    private static void openAndClose() {
        var inspection = new ArtifactInspection();
        check(!inspection.active() && inspection.backdrop() == 0, "Nothing is held at first");
        check(!inspection.open(artifact("height-marks")), "The height marks are not picked up");
        check(!inspection.open(artifact("flood-line")), "The flood line is not picked up");
        check(!inspection.open(artifact("vincent-bed")), "Vincent's bed is not picked up");
        check(!inspection.open((Artifact) null), "No Artifact, nothing held");
        check(!inspection.open(" ", "Nothing"), "A blank id is not held");
        check(!inspection.open(null, "Nothing"), "No id is not held");
        check(!inspection.open("height-marks", "Marks"), "The height marks are not held by id either");
        check(!inspection.open("papa-hat", "Hat"), "Papa's hat is not held by id");
        check(!inspection.open("breakfast", "Breakfast"), "A Task id is not held");
        check(!inspection.active(), "Refusing an Artifact leaves nothing held");
        check(inspection.open("old-calendar", "") && inspection.title().equals("Old wall calendar"),
            "Held by id with no title, it shows its configured title");
        inspection.close();

        check(inspection.open(artifact("medicine-tin")), "The tin can be picked up");
        check(inspection.active() && inspection.artifactId().equals("medicine-tin"), "The tin is held");
        check(inspection.title().equals("Biscuit tin"), "The held tin shows its title");
        check(inspection.yaw() == 0 && inspection.pitch() == 0 && inspection.zoom() == 1, "It faces Carlo at first");
        check(inspection.openProgress() == 0, "It starts down, then comes up");
        inspection.update(ArtifactInspection.OPEN_SECONDS / 2);
        float half = inspection.openProgress();
        check(half > .4f && half < .6f, "Halfway through the pick-up it is about halfway up: " + half);
        inspection.update(ArtifactInspection.OPEN_SECONDS);
        check(inspection.openProgress() == 1, "After the pick-up it is fully up");
        check(near(inspection.backdrop(), ArtifactInspection.BACKDROP, 1e-6f), "The world behind is dimmed once it is up");

        inspection.drag(300, 40);
        inspection.zoomBy(.5f);
        check(inspection.open("bucket", "Papa's bucket"), "Picking up another Artifact replaces the first");
        check(inspection.artifactId().equals("bucket") && inspection.openProgress() == 0, "The new one comes up afresh");
        check(inspection.targetYaw() == 0 && inspection.targetPitch() == 0 && inspection.targetZoom() == 1,
            "The new one faces Carlo at the usual distance");

        inspection.close();
        check(!inspection.active() && inspection.artifactId().isEmpty() && inspection.title().isEmpty(), "Put down");
        check(inspection.backdrop() == 0, "Nothing dims the world once it is put down");
        inspection.drag(100, 100);
        inspection.zoomBy(1);
        inspection.rotateKeys(1, 1, .1f);
        inspection.update(1);
        check(inspection.targetYaw() == 0 && inspection.targetPitch() == 0 && inspection.targetZoom() == 1,
            "Input does nothing while nothing is held");
    }

    private static void turnAllTheWayRound() {
        var inspection = held();
        float pixels = 360f / ArtifactInspection.DEGREES_PER_PIXEL;
        inspection.drag(pixels, 0);
        check(near(inspection.targetYaw(), 360f, 1e-3f), "One drag across turns it all the way round");
        inspection.drag(pixels / 2, 0);
        check(near(inspection.targetYaw(), 540f, 1e-3f), "Yaw keeps going past a full turn");
        inspection.drag(-pixels * 3, 0);
        check(near(inspection.targetYaw(), -540f, 1e-3f), "Yaw turns back the other way without a stop");
        check(inspection.targetPitch() == 0, "A level drag does not tip it");
        var fresh = held();
        fresh.drag(10, 0);
        check(fresh.targetYaw() > 0, "Dragging right turns its front to the right");
        fresh.drag(0, 10);
        check(fresh.targetPitch() > 0, "Dragging down tips its top toward Carlo");
    }

    private static void pitchStops() {
        var inspection = held();
        inspection.drag(0, 10_000);
        check(inspection.targetPitch() == ArtifactInspection.MAX_PITCH, "Tipping toward Carlo stops at 75 degrees");
        inspection.drag(0, -50_000);
        check(inspection.targetPitch() == ArtifactInspection.MIN_PITCH, "Tipping away stops at -75 degrees");
        for (int i = 0; i < 120; i++) inspection.update(1 / 60f);
        check(inspection.pitch() >= ArtifactInspection.MIN_PITCH - 1e-3f, "The shown tip never passes the stop");
    }

    private static void zoomStops() {
        var inspection = held();
        inspection.zoomBy(.15f);
        check(inspection.targetZoom() > 1.15f && inspection.targetZoom() < 1.17f, "One wheel notch brings it about 16% closer");
        inspection.zoomBy(-.15f);
        check(near(inspection.targetZoom(), 1f, 1e-5f), "The opposite notch undoes it exactly");
        for (int i = 0; i < 100; i++) inspection.zoomBy(.3f);
        check(inspection.targetZoom() == ArtifactInspection.MAX_ZOOM, "Zooming in stops at 2.75");
        for (int i = 0; i < 100; i++) inspection.zoomBy(-.3f);
        check(inspection.targetZoom() == ArtifactInspection.MIN_ZOOM, "Zooming out stops at .65");
        inspection.zoomBy(Float.POSITIVE_INFINITY);
        check(inspection.targetZoom() == ArtifactInspection.MIN_ZOOM, "A broken wheel value is ignored");
    }

    private static void keysTurnLikeDragging() {
        var inspection = held();
        inspection.rotateKeys(1, 0, .5f);
        check(near(inspection.targetYaw(), ArtifactInspection.KEY_DEGREES_PER_SECOND * .1f, 1e-3f),
            "A long frame turns no more than a tenth of a second's worth");
        inspection = held();
        inspection.rotateKeys(1, 0, .05f);
        check(near(inspection.targetYaw(), ArtifactInspection.KEY_DEGREES_PER_SECOND * .05f, 1e-3f), "Right turns it right");
        inspection.rotateKeys(-3, 0, .05f);
        check(near(inspection.targetYaw(), 0, 1e-3f), "Left turns it back, and input past full is full");
        inspection.rotateKeys(0, 1, .05f);
        check(inspection.targetPitch() > 0, "Pitch +1 tips its top toward Carlo, like dragging down");
        for (int i = 0; i < 100; i++) inspection.rotateKeys(0, -1, .1f);
        check(inspection.targetPitch() == ArtifactInspection.MIN_PITCH, "Keys stop at the same tip as dragging");
        for (int i = 0; i < 40; i++) inspection.rotateKeys(1, 0, .1f);
        check(inspection.targetYaw() > 360f, "Keys turn it all the way round too");
        inspection.rotateKeys(1, 1, 0);
        inspection.rotateKeys(1, 1, -1);
        inspection.rotateKeys(Float.NaN, 0, .1f);
        check(inspection.targetPitch() == ArtifactInspection.MIN_PITCH, "No time or a broken input turns nothing");
    }

    private static void resetTakesTheShortWay() {
        var inspection = held();
        float pixels = 360f / ArtifactInspection.DEGREES_PER_PIXEL;
        inspection.drag(pixels * 2 + 10 / ArtifactInspection.DEGREES_PER_PIXEL, 30);
        inspection.zoomBy(.6f);
        for (int i = 0; i < 300; i++) inspection.update(1 / 60f);
        check(near(inspection.yaw(), 730f, .01f), "It has turned twice round and a little more");
        inspection.resetView();
        check(inspection.targetYaw() == 0 && inspection.targetPitch() == 0 && inspection.targetZoom() == 1,
            "Reset aims it back at Carlo at the usual distance");
        check(near(inspection.yaw(), 10f, .01f), "Reset drops whole turns, so the shown Artifact does not jump");
        float before = inspection.yaw();
        inspection.update(1 / 60f);
        check(inspection.yaw() < before && inspection.yaw() > 0, "It turns back the short way, not two whole turns");
        for (int i = 0; i < 300; i++) inspection.update(1 / 60f);
        check(inspection.yaw() == 0 && inspection.pitch() == 0 && inspection.zoom() == 1, "Reset settles exactly");
    }

    private static void settlesSmoothly() {
        var inspection = held();
        inspection.drag(100, 50);
        inspection.zoomBy(.4f);
        float targetYaw = inspection.targetYaw(), targetPitch = inspection.targetPitch(), targetZoom = inspection.targetZoom();
        inspection.update(1 / 60f);
        check(inspection.yaw() > 0 && inspection.yaw() < targetYaw * .5f, "It starts to turn, with some weight");
        check(inspection.zoom() > 1 && inspection.zoom() < targetZoom, "It starts to come closer");
        float last = inspection.yaw();
        for (int i = 0; i < 20; i++) {
            inspection.update(1 / 60f);
            check(inspection.yaw() >= last && inspection.yaw() <= targetYaw, "It turns steadily, never past the target");
            last = inspection.yaw();
        }
        for (int i = 0; i < 120; i++) inspection.update(1 / 60f);
        check(inspection.yaw() == targetYaw && inspection.pitch() == targetPitch && inspection.zoom() == targetZoom,
            "Two seconds later it has settled exactly");

        // The same look over the same time settles the same way at any frame rate.
        var fast = held();
        var slow = held();
        fast.drag(200, 0);
        slow.drag(200, 0);
        for (int i = 0; i < 12; i++) fast.update(1 / 120f);
        for (int i = 0; i < 3; i++) slow.update(1 / 30f);
        check(near(fast.yaw(), slow.yaw(), .01f), "Easing does not depend on the frame rate");
    }

    private static void badInputIsIgnored() {
        var inspection = held();
        inspection.drag(Float.NaN, 10);
        inspection.drag(10, Float.POSITIVE_INFINITY);
        check(inspection.targetYaw() == 0 && inspection.targetPitch() == 0, "A broken drag is ignored");
        inspection.update(Float.NaN);
        inspection.update(-1);
        check(inspection.openProgress() == 0, "No time, no pick-up");
        inspection.update(10);
        check(inspection.openProgress() == 1, "A long hitch still finishes the pick-up");
    }
}
