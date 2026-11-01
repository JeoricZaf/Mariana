package com.fifthtide.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;
import java.nio.FloatBuffer;
import static org.lwjgl.opengl.GL43.*;

/** Four-cascade GPU ocean with asynchronously sampled rendered maps. */
final class SpectralOcean implements Disposable {
    private final int program, readbackProgram, initial, waves, temporary;
    final int displacement, derivatives;
    private final FloatBuffer surface=BufferUtils.createFloatBuffer(4*256*256*4);
    private final float[] cpuSurface=new float[4*256*256*4];
    private final int[] readbacks=new int[3];
    private final long[] fences=new long[3];
    private int readSlot,writeSlot;
    private boolean initialized;
    private float dx,dy,dz;
    float maximumHeight;
    private float lastTime=Float.NaN,lastRoughness=Float.NaN;
    private final WaterCoast coast;
    final float[] spectrumScales=new float[4];
    SpectralOcean() { this(null); }
    SpectralOcean(WaterCoast coast) {
        this.coast=coast;
        if(!GL.getCapabilities().OpenGL43)
            throw new IllegalStateException("The reconstructed spectral ocean requires OpenGL 4.3 compute shaders. Available: "+glGetString(GL_VERSION));
        OceanSpectrum spectrum=new OceanSpectrum();
        OceanSpectrum[] presets={new OceanSpectrum(3.5,40,.28),spectrum,new OceanSpectrum(12,300,.68),new OceanSpectrum(20,900,1)};
        float[] strengths={.55f,1,1.4f,1.8f},bank=new float[spectrum.initial.length*4];
        for(int i=0;i<4;i++) {
            // Retain upstream spectral shapes; calibrate total energy to the existing boat/hazard scale.
            float scale=i==1?1:(float)(spectrum.rms()*strengths[i]/presets[i].rms());
            spectrumScales[i]=scale;
            for(int j=0;j<spectrum.initial.length;j++)bank[i*spectrum.initial.length+j]=presets[i].initial[j]*scale;
        }
        initial=buffer(bank);waves=buffer(spectrum.waves);
        temporary=glGenBuffers();glBindBuffer(GL_SHADER_STORAGE_BUFFER,temporary);
        glBufferData(GL_SHADER_STORAGE_BUFFER,4L*256*256*8*4,GL_DYNAMIC_COPY);
        displacement=texture(GL_RGBA32F,true);derivatives=texture(GL_RGBA16F,false);
        for(int i=0;i<readbacks.length;i++) {
            readbacks[i]=glGenBuffers();glBindBuffer(GL_PIXEL_PACK_BUFFER,readbacks[i]);
            glBufferData(GL_PIXEL_PACK_BUFFER,(long)cpuSurface.length*4,GL_STREAM_READ);
        }
        glBindBuffer(GL_PIXEL_PACK_BUFFER,0);
        program=compute("fft.comp");
        readbackProgram=computeSource("#version 430\nlayout(local_size_x=8,local_size_y=8) in;layout(rgba32f,binding=0) readonly uniform image2DArray img;layout(std430,binding=3) writeonly buffer Output { vec4 pixels[]; };void main(){ivec3 p=ivec3(gl_GlobalInvocationID);pixels[(p.z*256+p.y)*256+p.x]=imageLoad(img,p);}");
        glBindBuffer(GL_SHADER_STORAGE_BUFFER,0);
    }
    static int compute(String name) {
        return computeSource(Gdx.files.internal("shaders/"+name).readString());
    }
    static int computeSource(String source) {
        int shader=glCreateShader(GL_COMPUTE_SHADER);
        glShaderSource(shader,source);glCompileShader(shader);
        if(glGetShaderi(shader,GL_COMPILE_STATUS)==GL_FALSE)throw new IllegalStateException(glGetShaderInfoLog(shader));
        int p=glCreateProgram();glAttachShader(p,shader);glLinkProgram(p);glDeleteShader(shader);
        if(glGetProgrami(p,GL_LINK_STATUS)==GL_FALSE)throw new IllegalStateException(glGetProgramInfoLog(p));
        return p;
    }
    private static int buffer(float[] data) {
        int b=glGenBuffers();glBindBuffer(GL_SHADER_STORAGE_BUFFER,b);glBufferData(GL_SHADER_STORAGE_BUFFER,data,GL_STATIC_DRAW);return b;
    }
    private static int texture(int format,boolean zero) {
        int t=glGenTextures();glBindTexture(GL_TEXTURE_2D_ARRAY,t);
        glTexStorage3D(GL_TEXTURE_2D_ARRAY,9,format,256,256,4);
        if(zero)glTexSubImage3D(GL_TEXTURE_2D_ARRAY,0,0,0,0,256,256,4,GL_RGBA,GL_FLOAT,BufferUtils.createFloatBuffer(256*256*4*4));
        glTexParameteri(GL_TEXTURE_2D_ARRAY,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
        glTexParameteri(GL_TEXTURE_2D_ARRAY,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D_ARRAY,GL_TEXTURE_WRAP_S,GL_REPEAT);glTexParameteri(GL_TEXTURE_2D_ARRAY,GL_TEXTURE_WRAP_T,GL_REPEAT);
        return t;
    }
    void update(float time,float dt,float roughness) {
        collectReadbacks();
        if(time==lastTime&&roughness==lastRoughness)return;
        lastTime=time;lastRoughness=roughness;
        int old=glGetInteger(GL_CURRENT_PROGRAM);
        glUseProgram(program);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER,0,initial);glBindBufferBase(GL_SHADER_STORAGE_BUFFER,1,waves);glBindBufferBase(GL_SHADER_STORAGE_BUFFER,2,temporary);
        glBindImageTexture(0,displacement,0,true,0,GL_READ_WRITE,GL_RGBA32F);
        glBindImageTexture(1,derivatives,0,true,0,GL_WRITE_ONLY,GL_RGBA16F);
        uniform("time",time);uniform("dt",Math.max(0,Math.min(dt,.1f)));
        // Preserve spectrum phases through weather transitions, changing energy continuously.
        uniform("seaState",Math.max(0,Math.min(3,roughness*3)));
        uniform("choppiness",.75f+roughness*.45f);
        float whitecaps=.2f+roughness*.8f,wind=OceanSpectrum.wind(roughness);
        uniform("foamBias",.5f+.16f*whitecaps+.01f*Math.max(-5,Math.min(12,wind-7)));
        uniform("foamDecay",.6f-.35f*whitecaps);
        glUniform1i(glGetUniformLocation(program,"columnPass"),0);glDispatchCompute(256,4,1);
        glMemoryBarrier(GL_SHADER_STORAGE_BARRIER_BIT);
        glUniform1i(glGetUniformLocation(program,"columnPass"),1);glDispatchCompute(256,4,1);
        glMemoryBarrier(GL_SHADER_IMAGE_ACCESS_BARRIER_BIT|GL_TEXTURE_FETCH_BARRIER_BIT|GL_TEXTURE_UPDATE_BARRIER_BIT);
        glBindTexture(GL_TEXTURE_2D_ARRAY,derivatives);glGenerateMipmap(GL_TEXTURE_2D_ARRAY);
        glBindTexture(GL_TEXTURE_2D_ARRAY,displacement);glGenerateMipmap(GL_TEXTURE_2D_ARRAY);
        // shortcut: samples can lag under sustained GPU load, use synchronized sampling if that becomes visible.
        if(!initialized) {
            surface.clear();glGetTexImage(GL_TEXTURE_2D_ARRAY,0,GL_RGBA,GL_FLOAT,surface);
            surface.get(cpuSurface);initialized=true;updateMaximumHeight();
        } else if(fences[writeSlot]==0) {
            glUseProgram(readbackProgram);glBindBufferBase(GL_SHADER_STORAGE_BUFFER,3,readbacks[writeSlot]);
            glDispatchCompute(32,32,4);glMemoryBarrier(GL_BUFFER_UPDATE_BARRIER_BIT);
            fences[writeSlot]=glFenceSync(GL_SYNC_GPU_COMMANDS_COMPLETE,0);
            writeSlot=(writeSlot+1)%readbacks.length;
        }
        glBindTexture(GL_TEXTURE_2D_ARRAY,0);glUseProgram(old);
    }
    private void collectReadbacks() {
        while(fences[readSlot]!=0) {
            int status=glClientWaitSync(fences[readSlot],0,0);
            if(status==GL_TIMEOUT_EXPIRED)break;
            if(status==GL_WAIT_FAILED)throw new IllegalStateException("Ocean readback fence failed");
            glDeleteSync(fences[readSlot]);fences[readSlot]=0;
            glBindBuffer(GL_PIXEL_PACK_BUFFER,readbacks[readSlot]);
            surface.clear();glGetBufferSubData(GL_PIXEL_PACK_BUFFER,0,surface);
            surface.get(cpuSurface);glBindBuffer(GL_PIXEL_PACK_BUFFER,0);
            readSlot=(readSlot+1)%readbacks.length;
            updateMaximumHeight();
        }
    }
    private void updateMaximumHeight() {
        maximumHeight=-.13f;
        for(int c=0;c<4;c++) {
            float max=0;for(int i=c*256*256*4+1;i<(c+1)*256*256*4;i+=4)max=Math.max(max,cpuSurface[i]);
            maximumHeight+=max;
        }
    }
    private void uniform(String name,float v) { glUniform1f(glGetUniformLocation(program,name),v); }
    void bind(ShaderProgram shader) {
        glActiveTexture(GL_TEXTURE0+4);glBindTexture(GL_TEXTURE_2D_ARRAY,displacement);shader.setUniformi("u_displacement",4);
        bindDerivatives(shader);
    }
    void bindDerivatives(ShaderProgram shader) {
        glActiveTexture(GL_TEXTURE0+5);glBindTexture(GL_TEXTURE_2D_ARRAY,derivatives);shader.setUniformi("u_derivatives",5);
        glActiveTexture(GL_TEXTURE0);
    }
    float sample(float x,float z,int component) {
        float value=0;
        for(int c=0;c<4;c++) {
            float u=x/OceanSpectrum.SIZES[c]*256-.5f,v=z/OceanSpectrum.SIZES[c]*256-.5f;
            int ix=(int)Math.floor(u),iz=(int)Math.floor(v);float fx=u-ix,fz=v-iz;
            float a=texel(c,ix,iz,component),b=texel(c,ix+1,iz,component);
            float d=texel(c,ix,iz+1,component),e=texel(c,ix+1,iz+1,component);
            value+=(a+(b-a)*fx)*(1-fz)+(d+(e-d)*fx)*fz;
        }
        return value;
    }
    float height(float x,float z) {
        float a=x,b=z;
        for(int i=0;i<2;i++) { sampleDisplacement(a,b);if(coast!=null){coast.sample(a,b,lastTime,lastRoughness);dx+=coast.dx;dz+=coast.dz;}a=x-dx;b=z-dz; }
        sampleDisplacement(a,b);
        if(coast!=null){coast.sample(a,b,lastTime,lastRoughness);dy+=coast.dy;}
        return -.13f+dy;
    }
    private void sampleDisplacement(float x,float z) {
        dx=dy=dz=0;
        float depth=coast==null?500:coast.depth(x,z);
        for(int c=0;c<4;c++) {
            float u=x/OceanSpectrum.SIZES[c]*256-.5f,v=z/OceanSpectrum.SIZES[c]*256-.5f;
            int ix=(int)Math.floor(u),iz=(int)Math.floor(v);float fx=u-ix,fz=v-iz;
            int a=((c*256+(iz&255))*256+(ix&255))*4,b=((c*256+(iz&255))*256+((ix+1)&255))*4;
            int d=((c*256+((iz+1)&255))*256+(ix&255))*4,e=((c*256+((iz+1)&255))*256+((ix+1)&255))*4;
            float aa=(1-fx)*(1-fz),bb=fx*(1-fz),dd=(1-fx)*fz,ee=fx*fz;
            float att=depth>=40?1:WaterCoast.attenuation(c,depth);aa*=att;bb*=att;dd*=att;ee*=att;
            dx+=cpuSurface[a]*aa+cpuSurface[b]*bb+cpuSurface[d]*dd+cpuSurface[e]*ee;
            dy+=cpuSurface[a+1]*aa+cpuSurface[b+1]*bb+cpuSurface[d+1]*dd+cpuSurface[e+1]*ee;
            dz+=cpuSurface[a+2]*aa+cpuSurface[b+2]*bb+cpuSurface[d+2]*dd+cpuSurface[e+2]*ee;
        }
    }
    private float texel(int c,int x,int z,int component) { return cpuSurface[((c*256+(z&255))*256+(x&255))*4+component]; }
    @Override public void dispose() {
        for(int i=0;i<readbacks.length;i++) { if(fences[i]!=0)glDeleteSync(fences[i]);glDeleteBuffers(readbacks[i]); }
        glDeleteProgram(program);glDeleteProgram(readbackProgram);glDeleteBuffers(initial);glDeleteBuffers(waves);glDeleteBuffers(temporary);
        glDeleteTextures(displacement);glDeleteTextures(derivatives);
    }
}
