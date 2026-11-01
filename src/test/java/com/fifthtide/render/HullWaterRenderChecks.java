package com.fifthtide.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import org.lwjgl.opengl.GL11;
import java.nio.file.Files;
import java.nio.file.Path;

/** Deterministic hidden-window hull/leak/bucket snapshots; does not use campaign saves. */
public final class HullWaterRenderChecks extends ApplicationAdapter {
    private WorldRenderer renderer;
    private PerspectiveCamera camera;
    private final SceneState scene=new SceneState();
    private int frame;
    private final Path output=Path.of(System.getProperty("hull.output","build/verification/hull-water"));
    @Override public void create() {
        try {Files.createDirectories(output);}catch(Exception e){throw new IllegalStateException(e);}
        renderer=new WorldRenderer();renderer.resize(1280,720);
        camera=new PerspectiveCamera(67,1280,720);camera.near=.08f;camera.far=700;
        camera.position.set(0,com.fifthtide.model.BoatDeck.EYE_Y,.4f);
        camera.lookAt(0,.8f,Boolean.getBoolean("hull.reverse")?-2:2);camera.update();
        scene.dayProgress=.45f;scene.equippedTool="BUCKET";scene.rodVisible=false;scene.playerX=.35f;scene.playerZ=.4f;
        scene.leaks.add(new SceneState.LeakVisual(.7f,2.5f,.8f));
        System.out.println("GPU="+GL11.glGetString(GL11.GL_RENDERER)+" GL="+GL11.glGetString(GL11.GL_VERSION));
    }
    @Override public void render() {
        scene.time=(Boolean.getBoolean("hull.dry")?14f:0f)+frame/60f;
        scene.flood=Boolean.getBoolean("hull.dry")?0:frame<30?.01f:frame<60?.25f:.75f;
        scene.bailing=!Boolean.getBoolean("hull.dry")&&frame>=60;
        scene.boatTilt=frame>=30&&frame<60?.4f:0;
        renderer.render(camera,scene,1f/60);
        GL11.glFinish();int error=GL11.glGetError();
        if(error!=GL11.GL_NO_ERROR)throw new AssertionError("GL error "+error+" frame "+frame);
        if(frame==135&&!Boolean.getBoolean("hull.dry")) {
            try {
                var field=WorldRenderer.class.getDeclaredField("wake");field.setAccessible(true);
                WaterWake wake=(WaterWake)field.get(renderer);
                float latest=-100;for(int i=2;i<wake.splashes.length;i+=3)latest=Math.max(latest,wake.splashes[i]);
                if(latest<1.9f)throw new AssertionError("Bucket throw did not reach ocean wake");
                System.out.println("bucket impact observed at t="+latest);
            } catch(ReflectiveOperationException e) {throw new IllegalStateException(e);}
        }
        if(frame==29||frame==59||frame==79||frame==109||frame==119||frame==135||frame==149) {
            Pixmap image=Pixmap.createFromFrameBuffer(0,0,1280,720);
            PixmapIO.writePNG(Gdx.files.absolute(output.resolve("hull-"+frame+".png").toAbsolutePath().toString()),image,-1,true);
            image.dispose();System.out.println("captured frame="+frame+" flood="+scene.flood+" bailing="+scene.bailing);
        }
        if(frame==79&&!Boolean.getBoolean("hull.dry")) {
            try {
                var field=WorldRenderer.class.getDeclaredField("floodPlane");field.setAccessible(true);
                var plane=(com.badlogic.gdx.graphics.g3d.ModelInstance)field.get(renderer);
                float min=Float.POSITIVE_INFINITY,max=Float.NEGATIVE_INFINITY;
                for(var mesh:plane.model.meshes) {
                    int stride=mesh.getVertexSize()/4;float[] vertices=new float[mesh.getNumVertices()*stride];mesh.getVertices(vertices);
                    for(int i=0;i<vertices.length;i+=stride) {min=Math.min(min,vertices[i+2]);max=Math.max(max,vertices[i+2]);}
                }
                if(min> -3.5f||max<4.5f)throw new AssertionError("75% flood leaves end gaps: z="+min+".."+max);
                System.out.println("75% flood reaches both hull ends: z="+min+".."+max);
            } catch(ReflectiveOperationException e) {throw new IllegalStateException(e);}
        }
        if(++frame==150)Gdx.app.exit();
    }
    @Override public void dispose(){if(renderer!=null)renderer.dispose();}
    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Hull water verification");
        c.setWindowedMode(1280,720);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);
        c.setBackBufferConfig(8,8,8,8,24,8,0);new Lwjgl3Application(new HullWaterRenderChecks(),c);
    }
}
