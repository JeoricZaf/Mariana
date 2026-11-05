package com.fifthtide.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.fifthtide.model.GameSettings;
import static org.lwjgl.opengl.GL43.*;

/** Real scene capture dimensions across FSR and caustics settings. */
public final class FsrWorldGpuChecks extends ApplicationAdapter {
    private WorldRenderer renderer;
    private PerspectiveCamera camera;
    private final SceneState scene=new SceneState();
    private int frame, failures;
    @Override public void create() {
        renderer=new WorldRenderer();renderer.resize(960,540);
        camera=new PerspectiveCamera(70,960,540);camera.near=.08f;camera.far=180;
        camera.position.set(0,3,3);camera.lookAt(0,3,-5);camera.update();
        scene.cinematic=true;scene.rodVisible=false;scene.dayProgress=.45f;
        System.out.println("GL vendor="+glGetString(GL_VENDOR)+" renderer="+glGetString(GL_RENDERER)+" version="+glGetString(GL_VERSION));
    }
    @Override public void render() {
        int fsr=(frame/2)%5, caustics=frame%2==0?0:2;
        GameSettings settings=new GameSettings().with(GameSettings.Key.FSR,fsr).with(GameSettings.Key.CAUSTICS,caustics);
        renderer.configure(settings);scene.time=frame/60f;
        glViewport(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        renderer.render(camera,scene,1/60f);
        try {
            var materialField=WorldRenderer.class.getDeclaredField("waterMaterial");materialField.setAccessible(true);
            Object material=materialField.get(renderer);
            var wf=OceanMaterial.class.getDeclaredField("width");var hf=OceanMaterial.class.getDeclaredField("height");wf.setAccessible(true);hf.setAccessible(true);
            int w=wf.getInt(material),h=hf.getInt(material),expectedW=settings.worldPixels(Gdx.graphics.getBackBufferWidth()),expectedH=settings.worldPixels(Gdx.graphics.getBackBufferHeight());
            int error=glGetError();boolean ok=w==expectedW&&h==expectedH&&error==GL_NO_ERROR;
            System.out.println((ok?"PASS":"FAIL")+" FSR="+fsr+" caustics="+caustics+" scene="+w+"x"+h+" expected="+expectedW+"x"+expectedH+" GL error="+error);
            if(!ok)failures++;
        } catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        if(++frame==30){if(failures>0)throw new AssertionError(failures+" real world capture dimension failures");Gdx.app.exit();}
    }
    @Override public void dispose(){if(renderer!=null)renderer.dispose();}
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();
        c.setWindowedMode(Integer.getInteger("fsr.width",960),Integer.getInteger("fsr.height",540));c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);c.setBackBufferConfig(8,8,8,8,24,8,Integer.getInteger("fsr.samples",0));
        new Lwjgl3Application(new FsrWorldGpuChecks(),c);
    }
}
