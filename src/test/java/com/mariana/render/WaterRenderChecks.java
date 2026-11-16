package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import org.lwjgl.opengl.GL11;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.Arrays;

/** Hidden-window production renderer captures and synchronous frame timings; no input or campaign. */
public final class WaterRenderChecks extends ApplicationAdapter {
    private final Path output=Path.of(System.getProperty("water.output","build/verification/2026-11-01-tidewater-water/captures"));
    private final int count=Integer.getInteger("water.frames",900);
    private final boolean deck=Boolean.getBoolean("water.deck");
    private final double[] timings=new double[count];
    private WorldRenderer renderer;
    private PerspectiveCamera camera;
    private final SceneState scene=new SceneState();
    private int frame;
    @Override public void create() {
        try { Files.createDirectories(output); }catch(Exception e){throw new IllegalStateException(e);}
        if(System.getProperty("settings.tier")!=null)TextureSettings.quality(new com.mariana.model.GameSettings().preset(Integer.getInteger("settings.tier",2)).get(com.mariana.model.GameSettings.Key.TEXTURES));
        renderer=new WorldRenderer();renderer.resize(1280,720);
        if(System.getProperty("settings.tier")!=null)renderer.configure(new com.mariana.model.GameSettings().preset(Integer.getInteger("settings.tier",2)));

        camera=new PerspectiveCamera(Integer.getInteger("settings.fov",67),1280,720);camera.near=.08f;camera.far=700;
        scene.baitX=-7;scene.baitZ=0;scene.fishing=true;
        scene.fish=new com.mariana.model.GameSession(27).fish();
        System.out.println("GPU="+GL11.glGetString(GL11.GL_RENDERER)+" GL="+GL11.glGetString(GL11.GL_VERSION));
    }
    @Override public void render() {
        int phase=frame/(count/5);
        if(Boolean.getBoolean("water.testLod") && frame%(count/5)==0) {
            WaterLod detail=WaterLod.values()[phase%WaterLod.values().length];
            renderer.setWaterLod(detail);
            try {
                var field=WorldRenderer.class.getDeclaredField("oceanMesh");field.setAccessible(true);
                var mesh=(com.badlogic.gdx.graphics.Mesh)field.get(renderer);
                if(mesh.getNumVertices()!=(detail.segments+1)*(detail.segments+1))throw new AssertionError("Wrong mesh for "+detail);
            } catch(ReflectiveOperationException e) {throw new IllegalStateException(e);}
        }
        scene.time=frame/60f;scene.dayProgress=phase==3?.95f:phase==4?.05f:.45f;
        scene.storm=phase==1||phase==2?1:0;scene.rain=phase==2?1:0;scene.wind=scene.rain;
        scene.waveAge=phase==2?3.5f:0;scene.waveWarning=phase==2?.8f:0;scene.waveImpact=phase==2?.5f:0;
        scene.boatTilt=phase==2?.4f:0;scene.balanceSide=phase==2?1:0;
        scene.cinematic=!deck&&phase!=4;scene.rodVisible=deck||phase==4;scene.fishOnLine=phase==4;scene.castKick=0;
        scene.steadyCamera=phase==4;
        scene.flood=phase*.24f;scene.bailing=phase==3;scene.playerX=.35f;scene.playerZ=.4f;scene.lineTension=.65f;
        camera.up.set(0,1,0);
        if(deck||phase==4){camera.position.set(-.35f,com.mariana.model.BoatDeck.EYE_Y,.4f);camera.lookAt(-7,0,0);}
        else {camera.position.set(13,8,-15);camera.lookAt(-4,-.2f,5);}
        if(deck&&phase<4){camera.position.set(0,com.mariana.model.BoatDeck.EYE_Y,.4f);camera.lookAt(0,.8f,1.8f);}
        camera.update();
        long start=System.nanoTime();renderer.render(camera,scene,1/60f);GL11.glFinish();
        timings[frame]=(System.nanoTime()-start)/1e6;
        if(!scene.cinematic) {
            try {
                var eyeField=WorldRenderer.class.getDeclaredField("renderCamera");eyeField.setAccessible(true);
                var rendered=(PerspectiveCamera)eyeField.get(renderer);
                var height=WorldRenderer.class.getDeclaredMethod("seaHeight",float.class,float.class,float.class);height.setAccessible(true);
                float water=(float)height.invoke(renderer,-7f,0f,scene.time);
                var expected=new com.badlogic.gdx.math.Vector3(-7,water+.32f,0).sub(rendered.position).nor();
                var actual=new com.badlogic.gdx.math.Vector3();renderer.aimAtWater(camera,-7,0,.32f,actual);
                if(expected.dst(actual)>.00001f)throw new AssertionError("Aiming disagrees with the rendered water/camera");
            }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        }
        int error=GL11.glGetError();if(error!=GL11.GL_NO_ERROR)throw new AssertionError("OpenGL error "+error+" at frame "+frame);
        if(frame%(count/5)==count/5-1) {
            Pixmap pix=Pixmap.createFromFrameBuffer(0,0,1280,720);
            if(phase<4&&!deck) {
                int min=255,max=0;
                for(int y=280;y<520;y+=3)for(int x=480;x<850;x+=3){int rgba=pix.getPixel(x,y);int light=((rgba>>>24)&255)+((rgba>>>16)&255)+((rgba>>>8)&255);min=Math.min(min,light/3);max=Math.max(max,light/3);}
                if(max-min<40)throw new AssertionError("Boat scene lost contrast; possible stale depth at phase "+phase);
            }
            PixmapIO.writePNG(Gdx.files.absolute(output.resolve("water-"+phase+".png").toAbsolutePath().toString()),pix,-1,true);pix.dispose();
            double[] slice=Arrays.copyOfRange(timings,phase*(count/5)+Math.min(60,count/10),(phase+1)*(count/5));Arrays.sort(slice);
            System.out.printf(java.util.Locale.ROOT,"phase=%d frames=%d median=%.3fms p95=%.3fms max=%.3fms%n",phase,slice.length,slice[slice.length/2],slice[(int)(slice.length*.95)],slice[slice.length-1]);
        }
        if(++frame==count)Gdx.app.exit();
    }
    @Override public void dispose(){if(renderer!=null)renderer.dispose();}
    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Mariana water verification");
        c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,4,3);
        c.setWindowedMode(1280,720);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);
        c.setBackBufferConfig(8,8,8,8,24,8,Integer.getInteger("water.samples",0));new Lwjgl3Application(new WaterRenderChecks(),c);
    }
}
