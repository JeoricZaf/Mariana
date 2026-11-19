package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;
import static org.lwjgl.opengl.GL43.*;

/** Opaque-scene resolve for depth-aware water, including multisampled game windows. */
final class OceanMaterial implements Disposable {
    private int width,height,color,depth,framebuffer;
    private final int foam;
    OceanMaterial() {
        foam=glGenTextures();glBindTexture(GL_TEXTURE_2D,foam);glTexStorage2D(GL_TEXTURE_2D,11,GL_RGBA16F,1024,1024);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_REPEAT);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_REPEAT);
        int old=glGetInteger(GL_CURRENT_PROGRAM),p=SpectralOcean.compute("foam.comp");
        glUseProgram(p);glBindImageTexture(0,foam,0,false,0,GL_WRITE_ONLY,GL_RGBA16F);glDispatchCompute(128,128,1);
        glMemoryBarrier(GL_SHADER_IMAGE_ACCESS_BARRIER_BIT|GL_TEXTURE_UPDATE_BARRIER_BIT);glGenerateMipmap(GL_TEXTURE_2D);
        glUseProgram(old);glDeleteProgram(p);glBindTexture(GL_TEXTURE_2D,0);
    }
    void capture(ShaderProgram shader) {
        int[] viewport=new int[4];glGetIntegerv(GL_VIEWPORT,viewport);int w=viewport[2],h=viewport[3];
        int read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING),draw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        if(w!=width||h!=height) {
            releaseScene();width=w;height=h;
            color=sceneTexture(GL_RGBA8,GL_RGBA,GL_UNSIGNED_BYTE);
            depth=sceneTexture(GL_DEPTH24_STENCIL8,GL_DEPTH_STENCIL,GL_UNSIGNED_INT_24_8);
            framebuffer=glGenFramebuffers();glBindFramebuffer(GL_DRAW_FRAMEBUFFER,framebuffer);
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,color,0);
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_DEPTH_STENCIL_ATTACHMENT,GL_TEXTURE_2D,depth,0);
            int status=glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER);
            if(status!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("Water scene resolve framebuffer incomplete: status=0x"
                +Integer.toHexString(status)+", size="+w+"x"+h+", source read="+read+", draw="+draw
                +", GL error=0x"+Integer.toHexString(glGetError()));
        }
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,framebuffer);glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
        glBlitFramebuffer(0,0,w,h,0,0,w,h,GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT,GL_NEAREST);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
        bindScene(shader);
    }
    /** Binds the last capture without resolving again. */
    void bindScene(ShaderProgram shader) {
        shader.bind();if(shader.hasUniform("u_resolution"))shader.setUniformf("u_resolution",(float)width,(float)height);
        bind(shader,"u_sceneColor",color,6);if(shader.hasUniform("u_sceneDepth"))bind(shader,"u_sceneDepth",depth,7);if(shader.hasUniform("u_foamPattern"))bind(shader,"u_foamPattern",foam,8);
        glActiveTexture(GL_TEXTURE0);
    }
    private int sceneTexture(int internal,int format,int type) {
        int tex=glGenTextures();glBindTexture(GL_TEXTURE_2D,tex);glTexImage2D(GL_TEXTURE_2D,0,internal,width,height,0,format,type,0L);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);return tex;
    }
    private static void bind(ShaderProgram shader,String name,int tex,int unit) { glActiveTexture(GL_TEXTURE0+unit);glBindTexture(GL_TEXTURE_2D,tex);shader.setUniformi(name,unit); }
    int foamTexture() { return foam; }
    private void releaseScene() { glDeleteTextures(color);glDeleteTextures(depth);glDeleteFramebuffers(framebuffer); }
    @Override public void dispose() { releaseScene();glDeleteTextures(foam); }
}
