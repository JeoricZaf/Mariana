package com.mariana;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.mariana.model.*;
import com.mariana.ui.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Draws the fight HUD for each size-scaled fight and a tuna run, one PNG each, over a sea-blue clear. Run by hand. */
public final class FishFightHudGpuChecks extends ApplicationAdapter {
    private GameHud hud;
    private Path root;
    private int frame;

    private record Shot(String name, FishingChallenge.View challenge, float tension) { }

    private static FishingChallenge.View view(FishingChallenge.Mode mode, int presses, int required, FishingChallenge.Control next,
                                              float marker, float start, float end, List<Float> beats, float tolerance, boolean running,
                                              float duration) {
        return new FishingChallenge.View(mode, .8f, duration, presses, required, next, marker, start, end, beats, tolerance, running);
    }

    private static final List<Shot> SHOTS = List.of(
        new Shot("rhythm-3-marks-small", view(FishingChallenge.Mode.RHYTHM, 1, 3, FishingChallenge.Control.USE, .4f, 0, 0,
            List.of(.5f, .75f), .055f, false, 3.15f), 0),
        new Shot("rhythm-5-marks-big", view(FishingChallenge.Mode.RHYTHM, 2, 5, FishingChallenge.Control.USE, .3f, 0, 0,
            List.of(3 / 6f, 4 / 6f, 5 / 6f), .055f, false, 5.25f), 0),
        new Shot("alternate-10-nodes-big", view(FishingChallenge.Mode.ALTERNATE, 4, 10, FishingChallenge.Control.LEFT, 0, 0, 0,
            List.of(), 0, false, 3.75f), 0),
        new Shot("timing-two-hits-big", view(FishingChallenge.Mode.TIMING, 1, 2, FishingChallenge.Control.USE, .2f, .41f, .62f,
            List.of(), .16f, false, 5.6f), 0),
        new Shot("tension-tuna-run", view(FishingChallenge.Mode.TENSION, 0, 0, null, 0, .325f, .675f,
            List.of(), 0, true, 0), .72f),
        new Shot("tension-tuna-between-runs", view(FishingChallenge.Mode.TENSION, 0, 0, null, 0, .325f, .675f,
            List.of(), 0, false, 0), .5f),
        new Shot("reaction-letter", view(FishingChallenge.Mode.RANDOM_KEY, 0, 1, FishingChallenge.Control.J, 0, 0, 0,
            List.of(), 0, false, 1.6f), 0));

    @Override public void create() {
        try {
            root = Files.createTempDirectory(Files.createDirectories(Path.of("build/verification/fish-fight-hud")), "run-");
            System.out.println("FIGHT_HUD_CAPTURES " + root.toAbsolutePath());
            hud = new GameHud();
            hud.resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    @Override public void resize(int w, int h) { if (hud != null) hud.resize(w, h); }

    @Override public void render() {
        Gdx.gl.glClearColor(.12f, .32f, .40f, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        // Two frames per shot: the first settles fonts and ripples, the second is captured.
        int index = frame / 2;
        if (index >= SHOTS.size()) { System.out.println("PASS fight HUD captures"); Gdx.app.exit(); return; }
        Shot shot = SHOTS.get(index);
        FishingView fish = new FishingView(FishingState.HOOKED, 0, 1, 6, -4, 7, Fish.Species.TUNA, 0, shot.tension(), .5f, 6f,
            "", shot.challenge(), 2f, FishingView.Outcome.NONE, 0, 2500);
        hud.begin();
        FishingChallengeHud.draw(hud, fish, new GameSettings());
        hud.end();
        if (frame % 2 == 1) {
            var pixels = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
            try { PixmapIO.writePNG(Gdx.files.absolute(root.resolve(shot.name() + ".png").toString()), pixels, -1, true); }
            finally { pixels.dispose(); }
        }
        if (Gdx.gl.glGetError() != GL20.GL_NO_ERROR) throw new AssertionError("GPU error on " + shot.name());
        frame++;
    }

    @Override public void dispose() { if (hud != null) hud.dispose(); }

    public static void main(String[] args) {
        var c = new Lwjgl3ApplicationConfiguration(); c.setWindowedMode(1280, 720); c.setInitialVisible(false);
        c.disableAudio(true); c.useVsync(false); c.setForegroundFPS(0); c.setBackBufferConfig(8, 8, 8, 8, 24, 8, 0);
        new Lwjgl3Application(new FishFightHudGpuChecks(), c);
    }
}
