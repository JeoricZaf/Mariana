package com.fifthtide.render;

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
    private final com.badlogic.gdx.math.Vector3 crest=new com.badlogic.gdx.math.Vector3(),crestDirection=new com.badlogic.gdx.math.Vector3();
    private boolean crestFound,coastCaptured;
    private int crestFrame,activeMax;
    @Override public void create(){renderer=new WorldRenderer();renderer.resize(1280,720);camera=new PerspectiveCamera(55,1280,720);camera.near=.05f;camera.far=500;scene.dayProgress=.35f;scene.cinematic=true;scene.spots.add(new SceneState.SpotVisual(7,-7,0,1));scene.targetSpotId=7;}
    @Override public void render() {
        int view=frame/90;scene.time=frame/60f;scene.storm=view==1?.7f:0;
        camera.up.set(0,1,0);
        if(view==0){camera.position.set(7,1.6f,-2);camera.lookAt(0,-.3f,0);}
        else if(view==1){
            if(crestFound){camera.position.set(crest).mulAdd(crestDirection,-4).add(-crestDirection.z*10,4,crestDirection.x*10);camera.lookAt(crest);}
            else {camera.position.set(-180,5,-230);camera.lookAt(-150,-.13f,-207);}
        }
        else {camera.position.set(-3.4f,2.65f,0);camera.lookAt(-7,0,0);scene.fishing=true;scene.cinematic=false;scene.steadyCamera=true;scene.castKick=frame<230?.6f:0;}
        camera.update();renderer.render(camera,scene,1/60f);
        if(view==1)checkCrests();
        boolean coastShot=view==1&&crestFound&&!coastCaptured&&frame>=crestFrame+2;
        if(frame==89||coastShot||frame==240) {
            Pixmap pix=Pixmap.createFromFrameBuffer(0,0,1280,720);Path out=Path.of("build/verification/2026-11-01-tidewater-water/details",view==0?"submerged-hull.png":view==1?"rocky-surf.png":"cast-splash.png");
            PixmapIO.writePNG(Gdx.files.absolute(out.toAbsolutePath().toString()),pix,-1,true);pix.dispose();System.out.println("CAPTURE "+out);
            if(view==1)coastCaptured=true;
        }
        int error=glGetError();if(error!=GL_NO_ERROR)throw new AssertionError("detail renderer OpenGL "+error);
        if(++frame==270){if(!coastCaptured||activeMax==0)throw new AssertionError("No active breaking curtain checked");System.out.println("PASS active breaking curtains="+activeMax);Gdx.app.exit();}
    }
    private void checkCrests() {
        try {
            var bf=WorldRenderer.class.getDeclaredField("breakers");bf.setAccessible(true);Object breakers=bf.get(renderer);
            var cf=WaterBreakers.class.getDeclaredField("crests");cf.setAccessible(true);var nf=WaterBreakers.class.getDeclaredField("count");nf.setAccessible(true);
            float[] data=new float[nf.getInt(breakers)*24];glBindBuffer(GL_SHADER_STORAGE_BUFFER,cf.getInt(breakers));glMemoryBarrier(GL_BUFFER_UPDATE_BARRIER_BIT);glGetBufferSubData(GL_SHADER_STORAGE_BUFFER,0,data);
            int active=0;
            for(int i=0;i<data.length;i+=12)if(data[i+11]>.5&&data[i+3]>.02&&data[i+3]<1.2) {
                active++;
                if(!crestFound&&data[i]<-140&&data[i+2]<-180){crest.set(data[i],data[i+1],data[i+2]);crestDirection.set(data[i+8],0,data[i+9]);crestFound=true;crestFrame=frame;}
            }
            activeMax=Math.max(activeMax,active);
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    @Override public void dispose(){renderer.dispose();}
    public static void main(String[] args){var c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fifth Tide water detail verification");c.setWindowedMode(1280,720);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);c.setBackBufferConfig(8,8,8,8,24,8,0);new Lwjgl3Application(new WaterDetailChecks(),c);}
}
