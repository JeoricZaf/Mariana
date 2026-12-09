package com.mariana;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.mariana.model.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * First-person captures of every Artifact from where Carlo uses it, on Day 1 (child eye height) and Day 2,
 * plus the Day 4 exam result.
 * Each capture first checks that Carlo's sight picks that Artifact, so its prompt is on screen.
 * Captures land in build/artifacts-shots/; each run first deletes the PNGs already there.
 * Run: java -cp build/dev/build/test-classes;build/dev/build/classes;lib/* com.mariana.ArtifactsGpuChecks
 */
public final class ArtifactsGpuChecks extends ApplicationAdapter {
    /** One capture: an Artifact on a Day, in the Morning or the evening. */
    private record Shot(String name, int day, boolean evening, String artifact) { }

    private static final List<Shot> SHOTS = List.of(
        new Shot("01-day1-height-marks", 1, false, "height-marks"),
        new Shot("02-day1-brownout-notice", 1, false, "brownout-notice"),
        new Shot("03-day1-flood-line", 1, false, "flood-line"),
        new Shot("04-day2-medicine-tin", 2, true, "medicine-tin"),
        new Shot("05-day2-acceptance-letter", 2, true, "acceptance-letter"),
        new Shot("06-day2-tuition-receipts", 2, true, "tuition-receipts"),
        new Shot("07-day2-height-marks", 2, true, "height-marks"),
        new Shot("08-day2-papa-hat", 2, true, "papa-hat"),
        new Shot("09-day2-old-calendar", 2, true, "old-calendar"),
        new Shot("10-day2-brownout-notice", 2, true, "brownout-notice"),
        new Shot("11-day2-flood-line", 2, true, "flood-line"),
        new Shot("12-day4-exam-result", 4, true, "exam-result"));
    private static final int SETTLE_FRAMES = 12;

    private MarianaGame game;
    private Path out;
    private String loaded = "";
    private int index, frame;

    private Object get(String name) {
        try {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);return f.get(game);}
        catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private void set(String name,Object value) {
        try {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);f.set(game,value);}
        catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private void call(String name) {
        try {var m=MarianaGame.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(game);}
        catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }

    /** A fresh session on the Shot's Day, past the opening lines, with Carlo free to walk. */
    private void load(Shot shot) {
        String key = shot.day() + (shot.evening() ? "e" : "m");
        if (key.equals(loaded)) return;
        loaded = key;
        var session = new GameSession(17);
        for (int d = 1; d < shot.day(); d++) { session.startDay(); session.finishDay(); session.beginNextDay(); }
        set("session", session); set("previousPhase", GameSession.Phase.STORY); set("title", false);
        set("homecoming", MarianaGame.HomecomingView.NONE);
        if (shot.evening()) {
            session.startDay(); session.finishDay(); session.settle();
            set("previousPhase", session.phase());
            call("arriveAshore");
            while (session.story().kind() != null) session.story().advanceLine();
            session.ashore().advance(60);
        } else {
            call("wakeUp");
            while (session.story().kind() != null) session.story().advanceLine();
            session.morning().advance(30);
            set("wakeTime", 0f);
        }
        set("homecoming", MarianaGame.HomecomingView.VILLAGE);
        set("ashoreReveal", 0f);
    }

    private GameSession session() { return (GameSession) get("session"); }

    /** Stands Carlo where he uses the Artifact (or, for one he only notices, a step back from it) and aims at it. */
    private void aim(Shot shot) {
        var session = session();
        var artifacts = shot.evening() ? session.ashore().artifacts() : session.morning().artifacts();
        var target = artifacts.stream().filter(a -> a.id().equals(shot.artifact())).findFirst().orElse(null);
        Reach.Box box = Artifact.bounds(shot.artifact());
        Reach.Place place = Artifact.place(shot.artifact());
        VillageLayout.Point at = target != null ? target.standing() : new VillageLayout.Point(box.x(), box.z() - .95f);
        float eye = Reach.eye(shot.day()) + (place.indoors() ? HousePlan.SLAB : VillageLayout.ground(at.x(), at.z()));
        float[] angles = Reach.aim(place, at.x(), eye, at.z(), box);
        set("villagePosition", place.indoors() ? AshoreDirector.toWorld(at.x(), at.z()) : at);
        set("yaw", angles[0]); set("pitch", angles[1]);
        set("fadeAction", null); set("ashoreReveal", 0f);
        if (target == null) {
            check(Artifact.present(shot.artifact(), shot.day()), shot.artifact() + " is in the house on Day " + shot.day());
            return;
        }
        var position = (VillageLayout.Point) get("villagePosition");
        var sight = shot.evening() ? session.ashore().sight(position, angles[0], angles[1], eye)
            : session.morning().sight(position, angles[0], angles[1], eye);
        check(sight != null && sight.looking() && sight.target().id().equals(shot.artifact()),
            shot.name() + ": Carlo's sight picks " + shot.artifact() + " (got " + (sight == null ? "nothing" : sight.target().id()) + ")");
    }

    @Override public void create() {
        try {
            out = Files.createDirectories(Path.of("build/artifacts-shots"));
            try (var old = Files.list(out)) {
                for (Path png : old.filter(p -> p.toString().endsWith(".png")).toList()) Files.delete(png);
            }
            Path run = Files.createTempDirectory(Files.createDirectories(out.resolve("run")), "save-");
            game = new MarianaGame(run.resolve("save.properties"), run, false, true, false, null,
                new SettingsStore(run.resolve("settings.properties")), new GameSettings().with(GameSettings.Key.MSAA, 0));
            game.create();
            call("newGame");
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    @Override public void resize(int width, int height) { if (game != null) game.resize(width, height); }

    @Override public void render() {
        if (index >= SHOTS.size()) { Gdx.app.exit(); return; }
        Shot shot = SHOTS.get(index);
        if (frame == 0) load(shot);
        aim(shot);
        game.render();
        if (++frame < SETTLE_FRAMES) return;
        var pixels = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        try {
            PixmapIO.writePNG(Gdx.files.absolute(out.resolve(shot.name() + ".png").toAbsolutePath().toString()), pixels, -1, true);
        } finally { pixels.dispose(); }
        System.out.println("CAPTURE " + out.resolve(shot.name() + ".png").toAbsolutePath());
        index++;
        frame = 0;
        if (index == SHOTS.size()) System.out.println("PASS artifact captures in " + out.toAbsolutePath());
    }

    @Override public void dispose() { if (game != null) game.dispose(); }

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(1280, 720); config.setInitialVisible(false);
        config.disableAudio(true); config.useVsync(false); config.setForegroundFPS(60);
        config.setBackBufferConfig(8, 8, 8, 8, 24, 8, 0);
        new Lwjgl3Application(new ArtifactsGpuChecks(), config);
    }
}
