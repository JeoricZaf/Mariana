package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.VillageLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;
import static org.lwjgl.opengl.GL43.*;

/**
 * Production sky captures across the five days: pre-dawn, dawn toward and away from the sun, clear noon,
 * dusk, heatwave, two Day 5 storm bolts, the sea from below and the village at dusk. Writes PNGs to
 * {@code sky.output} (default build/sky-verify), native-resolution crops beside it with a -crops suffix,
 * and the GPU time of each whole frame (GL_TIME_ELAPSED). Never touches a save.
 */
public final class SkyGpuChecks extends ApplicationAdapter {
    private static final int W=1280,H=720,WARM=24,TIMED=Integer.getInteger("sky.frames",200);
    private static Throwable failure;
    private static final class View {
        final String name;final float day,storm;final float dx,dy,dz;
        float predawn,fog,lightning;boolean heatwave,bolt,under,shore;int seed;
        int[] crop;
        View(String name,float day,float storm,float dx,float dy,float dz){this.name=name;this.day=day;this.storm=storm;this.dx=dx;this.dy=dy;this.dz=dz;}
        View predawn(){predawn=1;return this;}
        View heatwave(){heatwave=true;return this;}
        View bolt(int seed){bolt=true;lightning=.85f;fog=.35f;this.seed=seed;return this;}
        View under(){under=true;return this;}
        View shore(){shore=true;return this;}
        View crop(int x,int y,int w,int h){crop=new int[]{x,y,w,h};return this;}
    }
    private static final View[] VIEWS={
        new View("1-predawn-east",0,0,1,.32f,-.15f).predawn().crop(440,40,400,220),
        new View("2a-dawn-toward-sun",.04f,.12f,1,.12f,-.35f),
        new View("2b-dawn-away-from-sun",.04f,.12f,-1,.12f,.35f),
        new View("3-noon-clear-sea",.48f,.12f,.15f,.10f,-1),
        new View("4-dusk-toward-sunset",.95f,.28f,-1,.10f,-.35f),
        new View("5-heatwave",.55f,0,.3f,.16f,-1).heatwave(),
        new View("6-typhoon-lightning-bolt",.65f,.90f,.42f,.16f,-.9075f).bolt(0).crop(480,120,320,360),
        new View("6b-typhoon-bolt-seed-5",.65f,.90f,.42f,.16f,-.9075f).bolt(5).crop(480,120,320,360),
        // Below the surface the sky only shows through the water: no depth seams where the sea meets it.
        new View("7-underwater-noon",.48f,.12f,.2f,.55f,-1).under(),
        // Ashore at dusk: foliage, roofs and far islands against the slate and the warm side of the sky.
        new View("8-village-dusk-away-from-sun",.92f,.15f,1,.10f,.2f).shore(),
        new View("8b-village-dusk-toward-sun",.92f,.15f,-1,.08f,-.45f).shore(),
    };
    private final Path output=Path.of(System.getProperty("sky.output","build/sky-verify"));
    private final Path crops=Path.of(output+"-crops");
    private WorldRenderer renderer;
    private PerspectiveCamera camera;
    private final SceneState scene=new SceneState();
    private int frame,query;
    /** Absent before the sky upgrade: the harness also times the previous renderer. */
    private java.lang.reflect.Field boltSeed;
    private final double[] times=new double[TIMED];
    private final double[] medians=new double[VIEWS.length];

    private static void check(boolean v,String m){if(!v)throw new AssertionError(m);}

    private static void clean(Path dir) throws IOException {
        if(Files.exists(dir))try(var walk=Files.walk(dir)){
            for(Path p:walk.sorted(Comparator.reverseOrder()).toList())if(!p.equals(dir))Files.delete(p);
        }
        Files.createDirectories(dir);
    }

    @Override public void create(){
        try {
            clean(output);clean(crops);
            renderer=new WorldRenderer();renderer.resize(W,H);
            camera=new PerspectiveCamera(70,W,H);camera.near=.08f;camera.far=700;
            scene.cinematic=true;scene.rodVisible=false;scene.steadyCamera=true;scene.playerX=0;scene.playerZ=.4f;
            query=glGenQueries();
            try{boltSeed=SceneState.class.getField("boltSeed");}catch(NoSuchFieldException e){boltSeed=null;}
            System.out.println("Sky GPU="+glGetString(GL_RENDERER)+" GL="+glGetString(GL_VERSION));
            for(float[] c:new float[][]{{.48f,0},{.48f,1},{.04f,0},{.95f,.28f}}){
                float a=.055f+c[0]*((float)Math.PI-.11f);
                Vector3 sun=new Vector3((float)Math.cos(a),(float)Math.sin(a),-.35f).nor(),e=new Vector3();
                SkyLight.irradiance(sun,c[1],0,0,0,e);
                System.out.printf(Locale.ROOT,"SkyLight day=%.2f storm=%.2f -> %.4f %.4f %.4f%n",c[0],c[1],e.x,e.y,e.z);
            }
        } catch(Throwable e){failure=e;Gdx.app.exit();}
    }

    @Override public void render(){
        if(failure!=null)return;
        try {
            int index=frame/(WARM+TIMED),step=frame%(WARM+TIMED);
            View v=VIEWS[index];
            scene.predawn=v.predawn;scene.dayProgress=v.day;scene.storm=v.storm;scene.fogAmount=v.fog;
            scene.heatwave=v.heatwave;scene.heat=v.heatwave?1:0;scene.lightning=v.lightning;scene.stormBolt=v.bolt;
            if(boltSeed!=null)boltSeed.setInt(scene,v.seed);
            scene.rain=0;scene.wind=v.storm;scene.time=8+frame/60f;
            scene.deathPose=v.under;scene.deathSubmersion=v.under?1:0;
            scene.shore=v.shore;
            scene.boatX=v.shore?VillageLayout.MOORING.x():0;scene.boatZ=v.shore?VillageLayout.MOORING.z():0;
            camera.up.set(0,1,0);
            // At sea from the bow, clear of the canopy, so the low sun and the zenith are both in frame.
            if(v.shore)camera.position.set(2.5f,3.0f,-1.5f);
            else camera.position.set(0,v.under?-1.6f:2.05f,-3.6f);
            camera.direction.set(v.dx,v.dy,v.dz).nor();camera.update();
            glBeginQuery(GL_TIME_ELAPSED,query);
            renderer.render(camera,scene,1/60f);
            glEndQuery(GL_TIME_ELAPSED);
            long nanos=glGetQueryObjectui64(query,GL_QUERY_RESULT);
            if(step>=WARM)times[step-WARM]=nanos/1e6;
            int error=glGetError();
            check(error==GL_NO_ERROR,"GL error 0x"+Integer.toHexString(error)+" in "+v.name);
            if(step==WARM+TIMED-1){
                var pixels=Pixmap.createFromFrameBuffer(0,0,W,H);
                PixmapIO.writePNG(Gdx.files.absolute(output.resolve(v.name+".png").toAbsolutePath().toString()),pixels,-1,true);
                if(v.crop!=null){
                    var crop=new Pixmap(v.crop[2],v.crop[3],Pixmap.Format.RGBA8888);
                    // Crop rows are from the top of the screen; the framebuffer pixmap is bottom-up.
                    crop.drawPixmap(pixels,0,0,v.crop[0],H-v.crop[1]-v.crop[3],v.crop[2],v.crop[3]);
                    PixmapIO.writePNG(Gdx.files.absolute(crops.resolve(v.name+"-crop.png").toAbsolutePath().toString()),crop,-1,true);crop.dispose();
                }
                pixels.dispose();
                double[] sorted=times.clone();Arrays.sort(sorted);medians[index]=sorted[sorted.length/2];
                System.out.printf(Locale.ROOT,"%-30s gpu min=%.3fms median=%.3fms%n",v.name,sorted[0],medians[index]);
            }
            if(++frame==VIEWS.length*(WARM+TIMED)){
                System.out.printf(Locale.ROOT,"PASS sky GPU: %d views in %s, mean of GPU medians %.3fms%n",VIEWS.length,output,Arrays.stream(medians).average().orElse(0));
                Gdx.app.exit();
            }
        } catch(Throwable e){failure=e;Gdx.app.exit();}
    }

    @Override public void dispose(){if(query!=0)glDeleteQueries(query);if(renderer!=null)renderer.dispose();}

    public static void main(String[] args) throws IOException {
        var c=new Lwjgl3ApplicationConfiguration();c.setTitle("Sky GPU verification");
        c.setWindowedMode(W,H);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);
        c.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new SkyGpuChecks(),c);
        if(failure!=null){failure.printStackTrace();System.exit(1);}
    }
}
