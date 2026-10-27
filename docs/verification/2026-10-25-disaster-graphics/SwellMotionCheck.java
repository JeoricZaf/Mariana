import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.math.*;
import com.fifthtide.render.*;
import java.lang.reflect.*;
import java.util.Arrays;

public class SwellMotionCheck extends ApplicationAdapter {
    WorldRenderer world;PerspectiveCamera camera;SceneState scene;int frame;float calmRoll,roughRoll,calmHeave,roughHeave;
    Matrix4 boat()throws Exception{Field f=WorldRenderer.class.getDeclaredField("boatTransform");f.setAccessible(true);return new Matrix4((Matrix4)f.get(world));}
    void setup(int group){
        if(world!=null)world.dispose();world=new WorldRenderer();world.resize(960,540);
        scene=new SceneState();scene.dayProgress=.4f;scene.storm=group==0?.05f:1;scene.waveWarning=group==0?0:1;
    }
    public void create(){camera=new PerspectiveCamera(65,960,540);camera.near=.08f;camera.far=650;camera.position.set(0,2.65f,-5);camera.lookAt(0,1.5f,4);camera.update();}
    public void render(){try{
        int group=frame/300,index=frame%300;if(index==0)setup(group);
        scene.time=index/30f;
        Matrix4 source=new Matrix4(camera.combined);Vector3 position=new Vector3(camera.position),direction=new Vector3(camera.direction),up=new Vector3(camera.up);
        world.render(camera,scene,1f/30);
        Matrix4 transform=boat();float roll=Math.abs(MathUtils.atan2(transform.val[Matrix4.M10],transform.val[Matrix4.M00])*MathUtils.radiansToDegrees),heave=Math.abs(transform.val[Matrix4.M13]);
        if(group==0){calmRoll=Math.max(calmRoll,roll);calmHeave=Math.max(calmHeave,heave);}else{roughRoll=Math.max(roughRoll,roll);roughHeave=Math.max(roughHeave,heave);}
        if(!Arrays.equals(source.val,camera.combined.val)||!position.equals(camera.position)||!direction.equals(camera.direction)||!up.equals(camera.up))throw new AssertionError("Gameplay camera mutated by render effects");
        if(index==270){world.render(camera,scene,1f/30);if(!Arrays.equals(transform.val,boat().val))throw new AssertionError("Frozen visual time changed boat pose");}
        if(++frame==600){
            if(roughRoll<calmRoll*3||roughHeave<calmHeave*3)throw new AssertionError("Rough waves do not produce substantially stronger motion");
            System.out.println("calm maxRoll="+calmRoll+"deg maxHeave="+calmHeave+"m");
            System.out.println("rough maxRoll="+roughRoll+"deg maxHeave="+roughHeave+"m");
            System.out.println("PASS stronger motion over ten visual seconds per condition; frozen time stable; input camera unchanged across 600 frames");Gdx.app.exit();
        }
    }catch(Exception e){throw new RuntimeException(e);}}
    public void dispose(){world.dispose();}
    public static void main(String[] args){Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fifth Tide swell motion verification");c.setWindowedMode(960,540);c.disableAudio(true);c.useVsync(false);new Lwjgl3Application(new SwellMotionCheck(),c);}
}
