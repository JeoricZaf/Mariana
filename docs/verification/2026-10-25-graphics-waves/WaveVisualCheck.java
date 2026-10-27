import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.ScreenUtils;
import com.fifthtide.render.*;
import java.lang.reflect.*;

public class WaveVisualCheck extends ApplicationAdapter {
    WorldRenderer world;
    PerspectiveCamera camera;
    SceneState scene;
    int frame;
    Matrix4 getTransform(String name) throws Exception {
        Field f=WorldRenderer.class.getDeclaredField(name);f.setAccessible(true);
        return new Matrix4((Matrix4)f.get(world));
    }
    public void create() {
        camera=new PerspectiveCamera(65,1280,720);camera.near=.08f;camera.far=650;
        world=new WorldRenderer();world.resize(1280,720);
        scene=new SceneState();scene.dayProgress=.4f;
        System.out.println("GPU: "+Gdx.gl.glGetString(GL20.GL_RENDERER));
    }
    public void render() {
        try {
            int group=frame/4,pose=frame%4;
            if(pose==0&&frame>0){world.dispose();world=new WorldRenderer();world.resize(1280,720);}
            scene.storm=group==0?.08f:1;
            scene.cinematic=group<2;
            scene.steadyCamera=group==3;
            scene.rodVisible=!scene.cinematic;
            scene.time=2+pose*2;
            if(scene.cinematic){camera.position.set(18,5,-21);camera.up.set(Vector3.Y);camera.lookAt(0,1,0);}
            else{camera.position.set(-2.7f,2.65f,-2);camera.direction.set(.93f,-.29f,-.36f).nor();camera.up.set(Vector3.Y);}
            camera.update();
            Vector3 position=new Vector3(camera.position),direction=new Vector3(camera.direction),up=new Vector3(camera.up);
            Matrix4 combined=new Matrix4(camera.combined);
            world.render(camera,scene,1f/60);
            if(!position.equals(camera.position)||!direction.equals(camera.direction)||!up.equals(camera.up)||!java.util.Arrays.equals(combined.val,camera.combined.val))throw new AssertionError("Gameplay camera was mutated");
            Matrix4 boat=getTransform("boatTransform");
            if(group==3&&!java.util.Arrays.equals(boat.val,new Matrix4().val))throw new AssertionError("Steady option moves boat");
            System.out.println("group="+group+" t="+scene.time+" boat="+boat.getTranslation(new Vector3())+" rotation="+boat.getRotation(new Quaternion()));
            world.render(camera,scene,1f/60);
            if(!java.util.Arrays.equals(boat.val,getTransform("boatTransform").val))throw new AssertionError("Frozen visual time changes motion");
            if(group<3){Pixmap p=ScreenUtils.getFrameBufferPixmap(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());PixmapIO.writePNG(Gdx.files.local("build/graphics-wave-review/g"+group+"-pose"+pose+".png"),p,-1,true);p.dispose();}
            if(++frame==16){System.out.println("PASS: 16 render poses; source camera unchanged; frozen motion stable; steady option suppresses onboard motion");Gdx.app.exit();}
        }catch(Exception|AssertionError e){e.printStackTrace();Gdx.app.exit();throw new RuntimeException(e);}
    }
    public void dispose(){world.dispose();}
    public static void main(String[] args){Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fifth Tide wave visual verification");c.setWindowedMode(1280,720);c.disableAudio(true);c.useVsync(false);new Lwjgl3Application(new WaveVisualCheck(),c);}
}
