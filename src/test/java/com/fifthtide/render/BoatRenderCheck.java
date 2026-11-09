package com.fifthtide.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import java.nio.file.Path;

/** Isolated real renderer check: no input, campaign or save files. */
public final class BoatRenderCheck extends ApplicationAdapter {
    private WorldRenderer renderer;
    private PerspectiveCamera camera;
    private SceneState scene;
    private int frame;
    @Override public void create() {
        renderer = new WorldRenderer();
        try {
            var field = WorldRenderer.class.getDeclaredField("boat");
            field.setAccessible(true);
            var boat = (ModelInstance) field.get(renderer);
            if (boat.nodes.size != 158) throw new AssertionError("Expected the edited boat in renderer, got " + boat.nodes.size + " nodes");
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        camera = new PerspectiveCamera(67, 1280, 720); camera.near=.08f; camera.far=180;
        scene = new SceneState(); scene.cinematic=true; scene.rodVisible=false; scene.dayProgress=.45f;
        renderer.resize(1280,720);
    }
    @Override public void render() {
        boolean deck = frame >= 2 && frame < 4;
        if (deck) { camera.position.set(0,2.65f,.4f); camera.lookAt(0,1.7f,-5); }
        else if (frame >= 4) { camera.position.set(7,5,-8); camera.lookAt(0,1.5f,0); }
        else { camera.position.set(13,8,-15); camera.lookAt(0,1.4f,0); }
        camera.up.set(0,1,0); camera.update();
        scene.time=.1f; renderer.render(camera,scene,1/60f);
        if (frame==1 || frame==3 || frame==5) {
            Pixmap image=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
            Path out=Path.of(System.getProperty("boat.output","build/verification/2026-11-09-boat-review/render"),deck ? "deck.png" : frame==5 ? "close.png" : "overview.png").toAbsolutePath();
            PixmapIO.writePNG(Gdx.files.absolute(out.toString()),image,-1,true); image.dispose();
            System.out.println("Captured real WorldRenderer framebuffer: " + out);
        }
        if (++frame==6) Gdx.app.exit();
    }
    @Override public void dispose() { if(renderer!=null) renderer.dispose(); }
    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Fifth Tide isolated boat render check"); config.setWindowedMode(1280,720);
        config.setInitialVisible(false); config.disableAudio(true); config.setForegroundFPS(30);
        new Lwjgl3Application(new BoatRenderCheck(),config);
    }
}
