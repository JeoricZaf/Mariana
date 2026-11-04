package com.fifthtide.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL43.*;

/** Refracted photon area ratios at Tidewater's two fine and two broad focal depths. */
final class WaterCaustics implements Disposable {
    private final ShaderProgram shader=new ShaderProgram(Gdx.files.internal("shaders/caustics.vert"),Gdx.files.internal("shaders/caustics.frag"));
    private final int texture=glGenTextures(),fbo=glGenFramebuffers(),vao=glGenVertexArrays();
    private final int[] indices={glGenBuffers(),glGenBuffers()},counts=new int[2];
    private final int[] viewport=new int[4];
    private final int[] grids;
    WaterCaustics() { this(320,160); }
    WaterCaustics(int fineGrid,int broadGrid) {
        grids=new int[]{fineGrid,broadGrid};
        if(!shader.isCompiled())throw new IllegalStateException(shader.getLog());
        glBindTexture(GL_TEXTURE_2D_ARRAY,texture);glTexStorage3D(GL_TEXTURE_2D_ARRAY,10,GL_RGBA16F,512,512,2);
        glTexParameteri(GL_TEXTURE_2D_ARRAY,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);glTexParameteri(GL_TEXTURE_2D_ARRAY,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D_ARRAY,GL_TEXTURE_WRAP_S,GL_REPEAT);glTexParameteri(GL_TEXTURE_2D_ARRAY,GL_TEXTURE_WRAP_T,GL_REPEAT);
        glBindVertexArray(vao);
        for(int layer=0;layer<2;layer++) {
            int grid=grids[layer];counts[layer]=grid*grid*6;
            var data=BufferUtils.createIntBuffer(counts[layer]);
            for(int z=0;z<grid;z++)for(int x=0;x<grid;x++) { int a=z*(grid+1)+x;data.put(a).put(a+1).put(a+grid+1).put(a+grid+1).put(a+1).put(a+grid+2); }
            data.flip();glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,indices[layer]);glBufferData(GL_ELEMENT_ARRAY_BUFFER,data,GL_STATIC_DRAW);
        }
        glBindVertexArray(0);glBindTexture(GL_TEXTURE_2D_ARRAY,0);
    }
    void update(SpectralOcean ocean,Vector3 sun) {
        boolean oldDepthMask=glGetBoolean(GL_DEPTH_WRITEMASK);
        int oldProgram=glGetInteger(GL_CURRENT_PROGRAM),oldDraw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING),oldRead=glGetInteger(GL_READ_FRAMEBUFFER_BINDING),oldVao=glGetInteger(GL_VERTEX_ARRAY_BINDING);
        glGetIntegerv(GL_VIEWPORT,viewport);
        try {
            glBindFramebuffer(GL_FRAMEBUFFER,fbo);glViewport(0,0,512,512);glDisable(GL_DEPTH_TEST);glDisable(GL_CULL_FACE);glDepthMask(false);
            glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE);glBindVertexArray(vao);
            shader.bind();shader.setUniformf("u_sunDirection",sun);shader.setUniformi("u_derivatives",5);
            glActiveTexture(GL_TEXTURE0+5);glBindTexture(GL_TEXTURE_2D_ARRAY,ocean.derivatives);
            for(int layer=0;layer<2;layer++) {
                glFramebufferTextureLayer(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,texture,0,layer);
                if(glCheckFramebufferStatus(GL_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("Caustics framebuffer incomplete");
                glClearColor(0,0,0,0);glClear(GL_COLOR_BUFFER_BIT);
                shader.setUniformi("u_grid",grids[layer]);shader.setUniformi("u_cascade",3-layer);
                shader.setUniformf("u_tile",OceanSpectrum.SIZES[3-layer]);shader.setUniformf("u_slopeLevel",layer==0?1:.5f);
                glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,indices[layer]);
                for(int plane=0;plane<2;plane++) {
                    shader.setUniformf("u_depth",layer==0?(plane==0?1.2f:4):(plane==0?3:9));shader.setUniformi("u_channel",plane);
                    glDrawElements(GL_TRIANGLES,counts[layer],GL_UNSIGNED_INT,0L);
                }
            }
            glBindTexture(GL_TEXTURE_2D_ARRAY,texture);glGenerateMipmap(GL_TEXTURE_2D_ARRAY);
        } finally {
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,oldDraw);glBindFramebuffer(GL_READ_FRAMEBUFFER,oldRead);glBindVertexArray(oldVao);
            glViewport(viewport[0],viewport[1],viewport[2],viewport[3]);
            glDisable(GL_BLEND);glActiveTexture(GL_TEXTURE0);glUseProgram(oldProgram);
            glDepthMask(oldDepthMask);
        }
    }
    void bind(ShaderProgram material) { glActiveTexture(GL_TEXTURE0+10);glBindTexture(GL_TEXTURE_2D_ARRAY,texture);material.setUniformi("u_caustics",10);glActiveTexture(GL_TEXTURE0); }
    @Override public void dispose() { shader.dispose();glDeleteTextures(texture);glDeleteFramebuffers(fbo);glDeleteVertexArrays(vao);for(int b:indices)glDeleteBuffers(b); }
}
