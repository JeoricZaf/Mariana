package com.fifthtide.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import org.lwjgl.BufferUtils;
import java.nio.FloatBuffer;
import java.util.Random;
import static org.lwjgl.opengl.GL43.*;

/** CPU water queries must describe the current rendered wake, independent of its readback implementation. */
public final class WakeHeightGpuChecks extends ApplicationAdapter {
    @Override public void create() {
        WaterWake wake=new WaterWake();
        try {
            var textureField=WaterWake.class.getDeclaredField("texture");textureField.setAccessible(true);
            int texture=textureField.getInt(wake);
            FloatBuffer pixels=BufferUtils.createFloatBuffer(512*512);
            Random random=new Random(72831);
            SceneState scene=new SceneState();scene.fishing=true;scene.baitX=-7;scene.baitZ=0;
            float time=0,peak=0,maxError=0;int samples=0;
            for(int frame=0;frame<90;frame++) {
                float dt=switch(frame%5) {case 0->0;case 1->.001f;case 2->1/60f;case 3->.05f;default->.1f;};
                time+=dt+.00001f;scene.time=time;scene.castFlight=frame<3?0:1;
                scene.fishOnLine=frame>=20;scene.catchAmount=frame>=50?1:0;
                if(frame==40)wake.bucketImpact(2,-3);
                wake.update(scene,dt,.3f);
                glBindTexture(GL_TEXTURE_2D,texture);pixels.clear();glGetTexImage(GL_TEXTURE_2D,0,GL_RED,GL_FLOAT,pixels);
                for(int sample=0;sample<1024;sample++) {
                    float x=sample<512?(sample-255.5f)*.4f:random.nextFloat()*204-102;
                    float z=sample<512?(255.5f-sample)*.4f:random.nextFloat()*204-102;
                    float actual=wake.height(x,z),expected=height(pixels,x,z);
                    if(!Float.isFinite(actual))throw new AssertionError("nonfinite CPU wake height");
                    maxError=Math.max(maxError,Math.abs(actual-expected));peak=Math.max(peak,Math.abs(actual));samples++;
                    if(Math.abs(actual-expected)>1e-7f)
                        throw new AssertionError("stale or mismatched wake height at frame "+frame+": "+actual+" != "+expected);
                }
                if(wake.height(-103,0)!=0||wake.height(0,103)!=0)throw new AssertionError("out-of-grid wake is not zero");
                float prior=wake.height(-7,0);wake.update(scene,.1f,.8f);
                if(Float.floatToIntBits(prior)!=Float.floatToIntBits(wake.height(-7,0)))
                    throw new AssertionError("same-time update advanced the wake");
            }
            if(peak<.002f)throw new AssertionError("test did not exercise nonzero wake heights");
            if(glGetError()!=GL_NO_ERROR)throw new AssertionError("wake sampling OpenGL error");
            System.out.println("PASS current-frame wake samples="+samples+" maxError="+maxError+" peak="+peak);
        } catch(ReflectiveOperationException e) {throw new IllegalStateException(e);}
        finally {wake.dispose();}
        Gdx.app.exit();
    }
    private static float height(FloatBuffer pixels,float x,float z) {
        float u=x/.4f+255.5f,v=z/.4f+255.5f;
        if(u<0||v<0||u>=511||v>=511)return 0;
        int a=(int)u,b=(int)v;float fx=u-a,fz=v-b;
        return (pixels.get(b*512+a)*(1-fx)+pixels.get(b*512+a+1)*fx)*(1-fz)
            +(pixels.get((b+1)*512+a)*(1-fx)+pixels.get((b+1)*512+a+1)*fx)*fz;
    }
    public static void main(String[] args) {
        var c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fifth Tide wake sampling verification");
        c.setWindowedMode(64,64);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);
        new Lwjgl3Application(new WakeHeightGpuChecks(),c);
    }
}
