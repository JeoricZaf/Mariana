package com.fifthtide.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;

/** Hidden-window regression: wind and storms alone do not submit weather geometry; rain does. */
public final class WeatherRenderingChecks extends ApplicationAdapter {
    private WorldRenderer renderer;
    private PerspectiveCamera camera;
    private final SceneState scene = new SceneState();
    private Mesh weatherMesh;
    private int frame;

    @Override public void create() {
        renderer = new WorldRenderer();
        renderer.resize(960, 540);
        camera = new PerspectiveCamera(70, 960, 540);
        camera.near = .08f; camera.far = 180;
        camera.position.set(0, 3, 3); camera.lookAt(0, 3, -5); camera.update();
        scene.cinematic = true; scene.rodVisible = false; scene.dayProgress = .45f;
        try {
            var field = WorldRenderer.class.getDeclaredField("rainMesh");
            field.setAccessible(true);
            weatherMesh = (Mesh) field.get(renderer);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    @Override public void render() {
        scene.time = frame / 60f;
        scene.wind = frame == 0 ? 1 : 0;
        scene.storm = frame == 1 ? 1 : 0;
        scene.rain = frame == 2 ? 1 : 0;
        renderer.render(camera, scene, 1 / 60f);
        int vertices = weatherMesh.getNumVertices();
        if (frame < 2 && vertices != 0) throw new AssertionError((frame == 0 ? "Wind" : "Storm") + " submitted weather geometry: " + vertices);
        if (frame == 2) {
            if (vertices == 0) throw new AssertionError("Rain did not submit weather geometry");
            System.out.println("Weather rendering checks passed: wind and storm submit no strokes; rain submits " + vertices + " vertices.");
            Gdx.app.exit();
        }
        frame++;
    }

    @Override public void dispose() { if (renderer != null) renderer.dispose(); }
    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(960, 540); config.setInitialVisible(false); config.disableAudio(true);
        config.useVsync(false); config.setForegroundFPS(0);
        new Lwjgl3Application(new WeatherRenderingChecks(), config);
    }
}
