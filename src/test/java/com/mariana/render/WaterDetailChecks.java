package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import java.nio.file.Path;
import static org.lwjgl.opengl.GL43.*;

/** Test-owned close views of submerged hull lighting, rocky surf and cast splash. */
public final class WaterDetailChecks extends ApplicationAdapter {
    private WorldRenderer renderer;private PerspectiveCamera camera;private final SceneState scene=new SceneState();private int frame;
    @Override public void create(){renderer=new WorldRenderer();renderer.resize(1280,720);camera=new PerspectiveCamera(55,1280,720);camera.near=.05f;camera.far=500;scene.dayProgress=.35f;scene.cinematic=true;scene.baitX=-7;scene.baitZ=0;}
    @Override public void render() {
        int view=frame/90;scene.time=frame/60f;scene.storm=view==1?.7f:0;scene.shore=view==1;
        camera.up.set(0,1,0);
        if(view==0){camera.position.set(7,1.6f,-2);camera.lookAt(0,-.3f,0);}
        else if(view==1){camera.position.set(18,5,0);camera.lookAt(2,-.13f,0);}
        else {camera.position.set(-3.4f,2.65f,0);camera.lookAt(-7,0,0);scene.fishing=true;scene.cinematic=false;scene.steadyCamera=true;scene.castKick=frame<230?.6f:0;}
        camera.update();renderer.render(camera,scene,1/60f);
        if(frame==89||frame==179||frame==240) {
            Pixmap pix=Pixmap.createFromFrameBuffer(0,0,1280,720);Path out=Path.of("build/verification/2026-11-01-tidewater-water/details",view==0?"submerged-hull.png":view==1?"rocky-surf.png":"cast-splash.png");
            PixmapIO.writePNG(Gdx.files.absolute(out.toAbsolutePath().toString()),pix,-1,true);pix.dispose();System.out.println("CAPTURE "+out);
        }
        int error=glGetError();if(error!=GL_NO_ERROR)throw new AssertionError("detail renderer OpenGL "+error);
        if(++frame==270)Gdx.app.exit();
    }
    @Override public void dispose(){renderer.dispose();}
    public static void main(String[] args){var c=new Lwjgl3ApplicationConfiguration();c.setTitle("Mariana water detail verification");c.setWindowedMode(1280,720);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);c.setBackBufferConfig(8,8,8,8,24,8,0);new Lwjgl3Application(new WaterDetailChecks(),c);}
}
