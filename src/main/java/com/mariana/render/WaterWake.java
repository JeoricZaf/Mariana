package com.mariana.render;

import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;
import org.lwjgl.BufferUtils;
import java.nio.FloatBuffer;
import static org.lwjgl.opengl.GL43.*;

/** Pressure-driven dispersive wake shared by the rendered surface and water queries. */
final class WaterWake implements Disposable {
    private final int program=SpectralOcean.compute("wake.comp"),state=glGenBuffers(),tmp=glGenBuffers(),texture=glGenTextures();
    private final float[] height=new float[512*512],impulses=new float[32];
    private final FloatBuffer readback=BufferUtils.createFloatBuffer(height.length);
    // Heights trail the drawn wake by one frame, like SpectralOcean, instead of stalling the GPU every frame.
    private final FrameReadback samples=new FrameReadback(4L*height.length);
    private boolean fishing,fishOnLine;
    private float castFlight,spearKick,catchAmount,lastTime=Float.NaN;
    private int impulseCount;
    final float[] splashes=new float[24];
    private int splashCount;
    private boolean pendingBucket;
    private float bucketX,bucketZ;
    void bucketImpact(float x,float z) { pendingBucket=true;bucketX=x;bucketZ=z; }
    WaterWake() {
        for(int i=2;i<splashes.length;i+=3)splashes[i]=-100;
        FloatBuffer zero=BufferUtils.createFloatBuffer(512*512*4);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER,state);glBufferData(GL_SHADER_STORAGE_BUFFER,zero,GL_DYNAMIC_COPY);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER,tmp);glBufferData(GL_SHADER_STORAGE_BUFFER,512L*512*8,GL_DYNAMIC_COPY);
        glBindTexture(GL_TEXTURE_2D,texture);glTexStorage2D(GL_TEXTURE_2D,10,GL_RGBA32F,512,512);
        // Start from zero: ocean.vert samples the wake even while update() is skipped ashore, and
        // recycled VRAM (e.g. after a renderer is disposed and rebuilt) holds old texels, not zeros.
        glTexSubImage2D(GL_TEXTURE_2D,0,0,0,512,512,GL_RGBA,GL_FLOAT,zero);
        glGenerateMipmap(GL_TEXTURE_2D);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        glBindTexture(GL_TEXTURE_2D,0);glBindBuffer(GL_SHADER_STORAGE_BUFFER,0);
    }
    private void impulse(float x,float z,float strength,float radius) {
        if(impulseCount==8)return;int i=impulseCount++*4;impulses[i]=x;impulses[i+1]=z;impulses[i+2]=strength;impulses[i+3]=radius;
    }
    void update(SceneState scene,float dt,float seaHeight) {
        if(samples.collect(readback))readback.get(height);
        if(scene.time==lastTime)return;lastTime=scene.time;
        java.util.Arrays.fill(impulses,0);impulseCount=0;
        if(pendingBucket) {impulse(bucketX,bucketZ,1.2f,.35f);pendingBucket=false;}
        if(scene.fishing) {
            if(scene.castFlight>=1&&(!fishing||castFlight<1))impulse(scene.baitX,scene.baitZ,3,.45f);
            if(scene.fishOnLine&&!fishOnLine)impulse(scene.baitX,scene.baitZ,4,.7f);
        }
        if(scene.spearKick>spearKick+.05f&&scene.sharks!=null&&!scene.sharks.isEmpty()) {
            SceneState.SharkVisual shark=scene.sharks.get(0);impulse(shark.x,shark.z,5,.8f);
        }
        if(scene.catchAmount>catchAmount+.05f)impulse(scene.baitX,scene.baitZ,4,.6f);
        for(int i=0;i<impulseCount;i++) {
            int s=(splashCount++%8)*3;splashes[s]=impulses[i*4];splashes[s+1]=impulses[i*4+1];splashes[s+2]=scene.time;
        }
        fishing=scene.fishing;fishOnLine=scene.fishOnLine;castFlight=scene.castFlight;spearKick=scene.spearKick;catchAmount=scene.catchAmount;
        int old=glGetInteger(GL_CURRENT_PROGRAM);glUseProgram(program);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER,0,state);glBindBufferBase(GL_SHADER_STORAGE_BUFFER,1,tmp);
        glBindImageTexture(0,texture,0,false,0,GL_WRITE_ONLY,GL_RGBA32F);
        glUniform4fv(glGetUniformLocation(program,"impulses"),impulses);
        glUniform1f(glGetUniformLocation(program,"hullPressure"),Math.max(.05f,Math.min(.65f,.2f+seaHeight)));
        glUniform1f(glGetUniformLocation(program,"startup"),Math.min(1,Math.max(0,scene.time*.5f)));
        // Float frame deltas land a hair above 1/60 s; tolerate 5% so a 60 Hz frame runs one step, not two.
        int steps=Math.max(1,(int)Math.ceil(Math.min(.1f,dt)*60-.05f));
        float stepDt=Math.min(.1f,Math.max(0,dt))/steps;
        glUniform1f(glGetUniformLocation(program,"dt"),stepDt);
        for(int i=2;i<impulses.length;i+=4)impulses[i]*=stepDt>0?(1/60f)/stepDt:0;
        for(int step=0;step<steps;step++) {
            if(step==1)for(int i=2;i<impulses.length;i+=4)impulses[i]=0;
            glUniform4fv(glGetUniformLocation(program,"impulses"),impulses);
            for(int pass=0;pass<3;pass++) {
                glUniform1i(glGetUniformLocation(program,"pass"),pass);glDispatchCompute(512,1,1);
                glMemoryBarrier(GL_SHADER_STORAGE_BARRIER_BIT|GL_SHADER_IMAGE_ACCESS_BARRIER_BIT|GL_TEXTURE_UPDATE_BARRIER_BIT|GL_TEXTURE_FETCH_BARRIER_BIT);
            }
        }
        glBindTexture(GL_TEXTURE_2D,texture);glGenerateMipmap(GL_TEXTURE_2D);
        int target=samples.begin();
        if(target!=0){glBindBuffer(GL_PIXEL_PACK_BUFFER,target);glGetTexImage(GL_TEXTURE_2D,0,GL_RED,GL_FLOAT,0L);samples.end();}
        glBindTexture(GL_TEXTURE_2D,0);glUseProgram(old);
    }
    void bind(ShaderProgram shader) { glActiveTexture(GL_TEXTURE0+9);glBindTexture(GL_TEXTURE_2D,texture);shader.setUniformi("u_wake",9);glActiveTexture(GL_TEXTURE0); }
    float height(float x,float z) {
        float u=x/.4f+255.5f,v=z/.4f+255.5f;
        if(u<0||v<0||u>=511||v>=511)return 0;
        int a=(int)u,b=(int)v;float fx=u-a,fz=v-b;
        return (height[b*512+a]*(1-fx)+height[b*512+a+1]*fx)*(1-fz)+(height[(b+1)*512+a]*(1-fx)+height[(b+1)*512+a+1]*fx)*fz;
    }
    @Override public void dispose(){samples.dispose();glDeleteProgram(program);glDeleteBuffers(state);glDeleteBuffers(tmp);glDeleteTextures(texture);}
}
