import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g3d.*;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.ScreenUtils;
import com.fifthtide.render.*;
import java.lang.reflect.*;
import java.util.*;

public class RodTensionCheck extends ApplicationAdapter {
    WorldRenderer world;PerspectiveCamera camera;SceneState scene;int frame;
    Object field(Object owner,String name)throws Exception{Field f=owner.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(owner);}
    public void create(){
        world=new WorldRenderer();world.resize(1280,720);
        camera=new PerspectiveCamera(75,1280,720);camera.near=.08f;camera.far=650;
        camera.position.set(-2.7f,2.65f,-2);camera.direction.set(-.93f,-.29f,-.36f).nor();camera.update();
        scene=new SceneState();scene.dayProgress=.4f;scene.fishing=true;scene.targetSpotId=1;
        scene.spots.add(new SceneState.SpotVisual(1,-7.2f,-3.5f,1));
        System.out.println("GPU: "+Gdx.gl.glGetString(GL20.GL_RENDERER));
    }
    void capture(String name){Pixmap p=ScreenUtils.getFrameBufferPixmap(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());PixmapIO.writePNG(Gdx.files.local("build/rod-tension-check/"+name+".png"),p,-1,true);p.dispose();}
    public void render(){try{
        int pose=frame%180,level=frame/180;
        scene.time=frame/60f;scene.rodLevel=level;scene.hookedSpecies=level;
        scene.fishOnLine=pose>=30&&pose<100;scene.reelEffort=scene.fishOnLine?.6f:0;
        scene.fishing=pose<100;
        scene.reelKick=pose>=100&&pose<130?1-(pose-100)/30f:0;
        Vector3 sourcePosition=new Vector3(camera.position),sourceDirection=new Vector3(camera.direction);
        world.render(camera,scene,1f/60);
        float bend=(float)field(world,"rodBend");
        if(!sourcePosition.equals(camera.position)||!sourceDirection.equals(camera.direction))throw new AssertionError("Source camera mutated");
        if(pose==20||pose==90||pose==112||pose==179){
            if(pose==90&&bend<.25f)throw new AssertionError("No visible bend during catch");
            if(pose==179&&bend>.01f)throw new AssertionError("Rod did not relax after catch");
            String stage=pose==20?"waiting":pose==90?"tension":pose==112?"landing":"relaxed";
            capture("rod-"+level+"-"+stage);
            System.out.println("rod="+level+" stage="+stage+" bend="+bend);
            ModelInstance rod=((ModelInstance[])field(world,"rods"))[level];
            for(Mesh mesh:rod.model.meshes){float[] v=new float[mesh.getNumVertices()*mesh.getVertexSize()/4];mesh.getVertices(v);for(float f:v)if(!Float.isFinite(f))throw new AssertionError("Non-finite rod vertex/normal");}
            Matrix4 frozen=new Matrix4((Matrix4)field(world,"rodTransform"));
            world.render(camera,scene,1f/60);
            if((float)field(world,"rodBend")!=bend||!Arrays.equals(frozen.val,((Matrix4)field(world,"rodTransform")).val))throw new AssertionError("Frozen visual time moved rod");
        }
        if(++frame==540){System.out.println("PASS three rod levels: waiting, pull/bend, landing and relaxation; finite meshes; pause-stable; source camera unchanged");Gdx.app.exit();}
    }catch(Exception|AssertionError e){throw new RuntimeException(e);}}
    public void dispose(){world.dispose();}
    public static void main(String[] args){Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fifth Tide rod tension verification");c.setWindowedMode(1280,720);c.disableAudio(true);c.useVsync(false);new Lwjgl3Application(new RodTensionCheck(),c);}
}
