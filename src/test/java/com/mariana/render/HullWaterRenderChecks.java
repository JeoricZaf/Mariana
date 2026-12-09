package com.mariana.render;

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
    private int momentumReleases;
    private final int endFrame=Integer.getInteger("hull.frames",240);
    private final java.util.ArrayList<Double> frameTimes=new java.util.ArrayList<>();
    private final com.badlogic.gdx.math.Quaternion previousBucketRotation=new com.badlogic.gdx.math.Quaternion();
    private final Path output=Path.of(System.getProperty("hull.output","build/verification/hull-water"));
    @Override public void create() {
        try {Files.createDirectories(output);}catch(Exception e){throw new IllegalStateException(e);}
        renderer=new WorldRenderer();renderer.resize(1280,720);
        if(System.getProperty("settings.tier")!=null)renderer.configure(new com.mariana.model.GameSettings().preset(Integer.getInteger("settings.tier",2)));

        camera=new PerspectiveCamera(Integer.getInteger("settings.fov",67),1280,720);camera.near=.08f;camera.far=700;
        camera.position.set(0,com.mariana.model.BoatDeck.EYE_Y,.4f);
        camera.lookAt(0,.8f,Boolean.getBoolean("hull.reverse")?-2:2);camera.update();
        if(Boolean.getBoolean("hull.close")) {
            camera.position.set(.10f,1.7f,2f);camera.lookAt(.65f,.94f,2.5f);camera.update();
        }
        if(Boolean.getBoolean("hull.side")) {
            camera.position.set(.35f,com.mariana.model.BoatDeck.EYE_Y,.4f);camera.lookAt(2,0,.4f);camera.update();
        }
        if(Boolean.getBoolean("hull.pour")) {
            camera.position.set(3.3f,2.2f,2.7f);camera.lookAt(2.1f,.8f,.8f);camera.update();
        }
        if(Boolean.getBoolean("hull.firstPerson")) {
            float side=Boolean.getBoolean("hull.port")?-1:1;
            float pitch=Float.parseFloat(System.getProperty("hull.pitch","-8"));
            float yaw=Float.parseFloat(System.getProperty("hull.yaw","0"));
            camera.fieldOfView=Integer.getInteger("settings.fov",75);
            camera.position.set(side*.35f,com.mariana.model.BoatDeck.EYE_Y,.4f);
            camera.up.set(com.badlogic.gdx.math.Vector3.Y);
            camera.direction.set(com.badlogic.gdx.math.MathUtils.sinDeg(yaw)*com.badlogic.gdx.math.MathUtils.cosDeg(pitch),
                com.badlogic.gdx.math.MathUtils.sinDeg(pitch),-com.badlogic.gdx.math.MathUtils.cosDeg(yaw)*com.badlogic.gdx.math.MathUtils.cosDeg(pitch));camera.update();
        }
        scene.dayProgress=.45f;scene.equippedTool="BUCKET";scene.rodVisible=false;scene.playerX=.35f;scene.playerZ=.4f;
        if(Boolean.getBoolean("hull.port"))scene.playerX=-.35f;
        scene.leaks.add(new SceneState.LeakVisual(.7f,2.5f,.8f));
        System.out.println("GPU="+GL11.glGetString(GL11.GL_RENDERER)+" GL="+GL11.glGetString(GL11.GL_VERSION));
    }
    @Override public void render() {
        long started=System.nanoTime();
        scene.time=(Boolean.getBoolean("hull.dry")?14f:0f)+frame/60f;
        scene.flood=Boolean.getBoolean("hull.dry")?0:frame<30?.01f:frame<60?.25f:.75f;
        scene.bailing=!Boolean.getBoolean("hull.dry")&&frame>=60;
        scene.boatTilt=frame>=30&&frame<60?.4f:0;
        renderer.render(camera,scene,1f/60);
        try {
            var item=WorldRenderer.class.getDeclaredField("bucket");item.setAccessible(true);
            var bucket=(com.badlogic.gdx.graphics.g3d.ModelInstance)item.get(renderer);
            var cycleField=WorldRenderer.class.getDeclaredField("bucketCycle");cycleField.setAccessible(true);
            float phase=((BucketCycle)cycleField.get(renderer)).phase();
            var body=new com.badlogic.gdx.math.Matrix4(bucket.transform).mul(bucket.getNode("body").globalTransform);
            var rotation=body.getRotation(new com.badlogic.gdx.math.Quaternion(),true);
            if(scene.bailing&&frame>61&&phase>=.52f&&phase<=.82f
                    &&Math.abs(rotation.dot(previousBucketRotation))<.9659f)
                throw new AssertionError("Bucket snapped more than 30 degrees between pour frames");
            previousBucketRotation.set(rotation);
            if(scene.bailing&&phase>BucketCycle.POUR_START&&phase<BucketCycle.POUR_END) {
                float side=scene.playerX<0?-1:1;
                var axis=new com.badlogic.gdx.math.Vector3(0,1,0).rot(body);
                if(axis.y<.84f||axis.y>.97f||side*axis.x<.25f)
                    throw new AssertionError("Bucket release lost its modest outward lean");
                float[] history=flowHistory();
                for(int i=0;i<history.length;i+=10)if(history[i]>=scene.time-1f/60&&history[i]<=scene.time) {
                    if(history[i+5]<2||side*history[i+4]<1.5f)
                        throw new AssertionError("Bucket parcel did not launch upward and outboard at phase "+phase+": "+java.util.Arrays.toString(java.util.Arrays.copyOfRange(history,i,i+10)));
                    momentumReleases++;
                }
            }
        } catch(ReflectiveOperationException e) {throw new IllegalStateException(e);}
        if(frame==109) {
            float[] before=flowVertices();
            float[] history=flowHistory();
            if(before.length==0)throw new AssertionError("Active breach emitted no connected water");
            renderer.render(camera,scene,0);
            float[] after=flowVertices();
            if(before.length!=after.length)throw new AssertionError("Frozen frame emitted/retired water geometry");
            // Hull placement can settle as pending GPU ocean samples arrive; airborne release history cannot change.
            if(!java.util.Arrays.equals(history,flowHistory()))throw new AssertionError("Frozen frame advanced ballistic water");
            System.out.println("Frozen water retained "+before.length+" finite geometry values and unchanged release history");
        }
        GL11.glFinish();int error=GL11.glGetError();
        if(error!=GL11.GL_NO_ERROR)throw new AssertionError("GL error "+error+" frame "+frame);
        double renderMs=(System.nanoTime()-started)/1e6;
        if(frame==endFrame-1&&endFrame>=180&&!Boolean.getBoolean("hull.dry")) {
            if(momentumReleases==0)throw new AssertionError("No rising momentum releases observed");
            System.out.println("Upward/outboard leaning release samples="+momentumReleases);
            try {
                var field=WorldRenderer.class.getDeclaredField("wake");field.setAccessible(true);
                WaterWake wake=(WaterWake)field.get(renderer);
                float latest=-100;for(int i=2;i<wake.splashes.length;i+=3)latest=Math.max(latest,wake.splashes[i]);
                if(latest<1.9f) {
                    float[] history=flowHistory();
                    for(int i=0;i<history.length;i+=10)if(history[i]>1.70f&&history[i]<1.73f)
                        System.out.println("Unlanded bucket release "+java.util.Arrays.toString(java.util.Arrays.copyOfRange(history,i,i+10)));
                    throw new AssertionError("Bucket throw did not reach ocean wake");
                }
                System.out.println("bucket impact observed at t="+latest);
            } catch(ReflectiveOperationException e) {throw new IllegalStateException(e);}
            scene.flood=1;scene.waveImpact=1;scene.leaks.add(new SceneState.LeakVisual(-.74f,-2,.9f));
            renderer.render(camera,scene,0);flowVertices();
            if(GL11.glGetError()!=GL11.GL_NO_ERROR)throw new AssertionError("Full flood / wave flow GL error");
            scene.waveImpact=0;
            scene.leaks.clear();scene.bailing=false;
            // A released stroke finishes its throw (it never cuts off mid-scoop), then the bucket rests.
            for(int i=0;i<15;i++){scene.time+=.1f;renderer.render(camera,scene,0);}
            scene.time+=2;
            renderer.render(camera,scene,0);
            if(flowVertices().length!=0)throw new AssertionError("Patched leak or finished pour retained water geometry");
            System.out.println("Patched leak and completed bucket trail retired");
        }
        if(frame==29||frame==59||frame==79||frame==109||frame==119||frame==135||frame==149
                ||Boolean.getBoolean("hull.sequence")&&frame%3==0) {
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
        if(frame>=Math.min(30,endFrame/2)&&frame<endFrame-1)frameTimes.add(renderMs);
        if(++frame==endFrame) {
            frameTimes.sort(Double::compare);
            System.out.printf("Synchronous render median=%.2f ms p95=%.2f ms (%d samples)%n",frameTimes.get(frameTimes.size()/2),
                frameTimes.get((int)(frameTimes.size()*.95)),frameTimes.size());Gdx.app.exit();
        }
    }
    private float[] flowVertices() {
        try {
            var field=WorldRenderer.class.getDeclaredField("flows");field.setAccessible(true);var flows=field.get(renderer);
            var used=WaterFlows.class.getDeclaredField("used");used.setAccessible(true);
            var vertices=WaterFlows.class.getDeclaredField("vertices");vertices.setAccessible(true);
            float[] result=java.util.Arrays.copyOf((float[])vertices.get(flows),used.getInt(flows));
            try {
                var fluidField=WaterFlows.class.getDeclaredField("fluid");fluidField.setAccessible(true);var fluid=fluidField.get(flows);
                var fluidUsed=fluid.getClass().getDeclaredField("used");fluidUsed.setAccessible(true);
                var fluidVertices=fluid.getClass().getDeclaredField("vertices");fluidVertices.setAccessible(true);
                int count=fluidUsed.getInt(fluid),old=result.length;result=java.util.Arrays.copyOf(result,old+count);
                System.arraycopy((float[])fluidVertices.get(fluid),0,result,old,count);
            }catch(NoSuchFieldException baseline){/* Same fixture can measure the unchanged pre-port JAR. */}
            for(float v:result)if(!Float.isFinite(v))throw new AssertionError("Non-finite water geometry");
            return result;
        } catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private float[] flowHistory() {
        try {
            var field=WorldRenderer.class.getDeclaredField("flows");field.setAccessible(true);var flows=field.get(renderer);
            var parcels=WaterFlows.class.getDeclaredField("parcels");parcels.setAccessible(true);
            var history=(Object[])parcels.get(flows);float[] result=new float[history.length*10];int i=0;
            for(Object p:history) {
                var birth=p.getClass().getDeclaredField("birth");birth.setAccessible(true);result[i++]=birth.getFloat(p);
                for(String name:new String[]{"start","velocity","position"}) {
                    var value=p.getClass().getDeclaredField(name);value.setAccessible(true);
                    var v=(com.badlogic.gdx.math.Vector3)value.get(p);result[i++]=v.x;result[i++]=v.y;result[i++]=v.z;
                }
            }
            return result;
        } catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    @Override public void dispose(){if(renderer!=null)renderer.dispose();}
    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Hull water verification");
        c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,4,3);
        c.setWindowedMode(1280,720);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);
        c.setBackBufferConfig(8,8,8,8,24,8,Integer.getInteger("settings.samples",0));new Lwjgl3Application(new HullWaterRenderChecks(),c);
    }
}
