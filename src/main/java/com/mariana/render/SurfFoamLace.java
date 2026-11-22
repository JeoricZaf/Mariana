package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.Disposable;
import static org.lwjgl.opengl.GL43.*;

/**
 * Tidewater's surf-foam lace texture (SurfFoam.js makeLaceTexture(512)), made once on the GPU by lace.comp.
 * Channels: R distance to bubble strands (rounded holes), G strand bubbles, B mottling, A per-cell random id.
 */
final class SurfFoamLace implements Disposable {
    private static final int SIZE=512, LEVELS=10, TEXTURE_MAX_ANISOTROPY=0x84FE;
    private final int texture;

    SurfFoamLace() {
        int oldProgram=glGetInteger(GL_CURRENT_PROGRAM),oldUnit=glGetInteger(GL_ACTIVE_TEXTURE);
        glActiveTexture(GL_TEXTURE0);int oldTexture=glGetInteger(GL_TEXTURE_BINDING_2D);

        texture=glGenTextures();glBindTexture(GL_TEXTURE_2D,texture);glTexStorage2D(GL_TEXTURE_2D,LEVELS,GL_RGBA8,SIZE,SIZE);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_REPEAT);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_REPEAT);
        if(Gdx.graphics.supportsExtension("GL_EXT_texture_filter_anisotropic"))glTexParameterf(GL_TEXTURE_2D,TEXTURE_MAX_ANISOTROPY,4f);

        // scratch buffers for the multi-pass build; freed below
        int warp=scratch(),base=scratch(),blurA=scratch(),blurB=scratch();
        int program=SpectralOcean.compute("lace.comp");
        glUseProgram(program);int stage=glGetUniformLocation(program,"u_stage");
        // stage, input a, input b, scratch output; the final stage writes the lace texture itself
        run(stage,0,warp,warp,warp);
        run(stage,1,warp,warp,base);
        run(stage,2,base,base,blurA);
        run(stage,3,blurA,blurA,blurB);
        run(stage,4,blurB,blurB,blurA);
        run(stage,5,blurA,blurA,blurB);
        run(stage,6,base,blurB,blurA);
        glMemoryBarrier(GL_SHADER_IMAGE_ACCESS_BARRIER_BIT|GL_TEXTURE_UPDATE_BARRIER_BIT);
        glBindTexture(GL_TEXTURE_2D,texture);glGenerateMipmap(GL_TEXTURE_2D);

        for(int unit=0;unit<4;unit++)glBindImageTexture(unit,0,0,false,0,GL_READ_WRITE,GL_RGBA8);
        glDeleteProgram(program);glDeleteTextures(warp);glDeleteTextures(base);glDeleteTextures(blurA);glDeleteTextures(blurB);
        glUseProgram(oldProgram);glBindTexture(GL_TEXTURE_2D,oldTexture);glActiveTexture(oldUnit);
    }

    private void run(int stageLocation,int stage,int in,int inB,int scratchOut) {
        glUniform1i(stageLocation,stage);
        glBindImageTexture(0,texture,0,false,0,GL_WRITE_ONLY,GL_RGBA8);
        glBindImageTexture(1,in,0,false,0,GL_READ_ONLY,GL_RGBA32F);
        glBindImageTexture(2,inB,0,false,0,GL_READ_ONLY,GL_RGBA32F);
        glBindImageTexture(3,scratchOut,0,false,0,GL_WRITE_ONLY,GL_RGBA32F);
        glDispatchCompute(SIZE/8,SIZE/8,1);
        glMemoryBarrier(GL_SHADER_IMAGE_ACCESS_BARRIER_BIT);
    }

    private static int scratch() {
        int t=glGenTextures();glBindTexture(GL_TEXTURE_2D,t);glTexStorage2D(GL_TEXTURE_2D,1,GL_RGBA32F,SIZE,SIZE);return t;
    }

    int texture() { return texture; }
    @Override public void dispose() { glDeleteTextures(texture); }
}
