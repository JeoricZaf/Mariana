package com.fifthtide.render;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.fifthtide.model.GameSettings;
import java.nio.file.Path;
import java.util.Arrays;
import static com.fifthtide.model.GameSettings.Key.*;
import static org.lwjgl.opengl.GL43.*;

/** Fixed-camera production captures and basic synchronous timings, without saves or desktop input. */
public final class AoWorldChecks extends ApplicationAdapter {
    private WorldRenderer renderer;
    private PerspectiveCamera camera;
    private final SceneState scene=new SceneState();
    private final int frames=Integer.getInteger("ao.frames",40);
    private final double[] times=new double[frames/2];
    private final Path output=Path.of(System.getProperty("ao.output","build/verification/2026-11-05-ambient-occlusion/world"));
    private int frame;
    @Override public void create(){
        renderer=new WorldRenderer();renderer.resize(1280,720);
        camera=new PerspectiveCamera(75,1280,720);camera.near=.08f;camera.far=700;
        scene.time=4;scene.dayProgress=.45f;scene.steadyCamera=true;
        scene.playerX=0;scene.playerZ=.4f;
        System.out.println("AO world GPU="+glGetString(GL_RENDERER)+" GL="+glGetString(GL_VERSION)+" MSAA="+glGetInteger(GL_SAMPLES));
    }
    @Override public void render(){
        int stage=frame/frames,step=frame%frames,tier=stage%3,view=stage/3;
        if(step==0){
            renderer.configure(new GameSettings().with(AMBIENT_OCCLUSION,tier).with(FSR,Integer.getInteger("ao.fsr",0)).with(SCALE,Integer.getInteger("ao.scale",100)));
            scene.cinematic=false;scene.rodVisible=view==2;scene.equippedTool="ROD";
            scene.rain=view==2?1:0;scene.wind=scene.rain;scene.storm=scene.rain;scene.flood=view==2?.55f:0;
            camera.up.set(0,1,0);
            if(view==0){camera.position.set(0,2.15f,.4f);camera.lookAt(0,.85f,3.6f);}
            if(view==1){camera.position.set(.1f,1.7f,2);camera.lookAt(.65f,.94f,2.5f);}
            if(view==2){camera.position.set(0,2.15f,.4f);camera.lookAt(-4,.7f,-.5f);}
            camera.update();
        }
        long start=System.nanoTime();renderer.render(camera,scene,0);glFinish();
        if(step>=frames/2)times[step-frames/2]=(System.nanoTime()-start)/1e6;
        if(glGetError()!=GL_NO_ERROR)throw new AssertionError("Production render GL error at "+frame);
        try {
            var f=WorldRenderer.class.getDeclaredField("worldTarget");f.setAccessible(true);var target=(WorldTarget)f.get(renderer);
            var a=WorldTarget.class.getDeclaredField("ao");a.setAccessible(true);
            if(target.failed()||((AmbientOcclusion)a.get(target)).failed())throw new AssertionError("Production target/AO unexpectedly disabled");
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
        if(step==frames-1){
            var pix=Pixmap.createFromFrameBuffer(0,0,1280,720);
            PixmapIO.writePNG(Gdx.files.absolute(output.resolve("view-"+view+"-ao-"+tier+".png").toAbsolutePath().toString()),pix,-1,true);pix.dispose();
            Arrays.sort(times);System.out.printf(java.util.Locale.ROOT,"view=%d AO=%d frames=%d median=%.3fms p95=%.3fms%n",view,tier,times.length,times[times.length/2],times[(int)(times.length*.95)]);
        }
        if(++frame==frames*9){System.out.println("AO WORLD PASS: nine fixed-camera Off/Low/High captures, deck/crate/supports, water/rain/held tool");Gdx.app.exit();}
    }
    @Override public void dispose(){if(renderer!=null)renderer.dispose();}
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();c.setTitle("AO production verification");c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,4,3);
        c.setWindowedMode(1280,720);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);
        c.setBackBufferConfig(8,8,8,8,24,8,Integer.getInteger("ao.samples",4));new Lwjgl3Application(new AoWorldChecks(),c);
    }
}
