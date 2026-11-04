package com.fifthtide.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.Disposable;
import static org.lwjgl.opengl.GL43.*;

/** Scales world color/depth only. HUD is drawn afterwards in native backbuffer pixels. */
final class WorldTarget implements Disposable {
    private int fbo,color,depth,resolve,texture,width,height,samples,output;
    private final int[] viewport=new int[4];
    void begin(int percent){
        glGetIntegerv(GL_VIEWPORT,viewport);output=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        int w=Math.max(1,Gdx.graphics.getBackBufferWidth()*percent/100),h=Math.max(1,Gdx.graphics.getBackBufferHeight()*percent/100);
        int n=glGetInteger(GL_SAMPLES);
        if(w!=width||h!=height||n!=samples){dispose();width=w;height=h;samples=n;
            fbo=glGenFramebuffers();glBindFramebuffer(GL_FRAMEBUFFER,fbo);
            color=glGenRenderbuffers();glBindRenderbuffer(GL_RENDERBUFFER,color);
            if(n>0)glRenderbufferStorageMultisample(GL_RENDERBUFFER,n,GL_RGBA8,w,h);else glRenderbufferStorage(GL_RENDERBUFFER,GL_RGBA8,w,h);
            glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_RENDERBUFFER,color);
            depth=glGenRenderbuffers();glBindRenderbuffer(GL_RENDERBUFFER,depth);
            if(n>0)glRenderbufferStorageMultisample(GL_RENDERBUFFER,n,GL_DEPTH24_STENCIL8,w,h);else glRenderbufferStorage(GL_RENDERBUFFER,GL_DEPTH24_STENCIL8,w,h);
            glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_DEPTH_STENCIL_ATTACHMENT,GL_RENDERBUFFER,depth);
            check();resolve=glGenFramebuffers();glBindFramebuffer(GL_FRAMEBUFFER,resolve);
            texture=glGenTextures();glBindTexture(GL_TEXTURE_2D,texture);glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,w,h,0,GL_RGBA,GL_UNSIGNED_BYTE,0L);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
            glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,texture,0);check();
        }
        glBindRenderbuffer(GL_RENDERBUFFER,0);glBindTexture(GL_TEXTURE_2D,0);glBindFramebuffer(GL_FRAMEBUFFER,fbo);glViewport(0,0,w,h);
    }
    private static void check(){if(glCheckFramebufferStatus(GL_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("World scale framebuffer incomplete");}
    void end(){
        glBindFramebuffer(GL_READ_FRAMEBUFFER,fbo);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,resolve);
        glBlitFramebuffer(0,0,width,height,0,0,width,height,GL_COLOR_BUFFER_BIT,GL_NEAREST);
        // A single-sample source cannot blit to a multisampled default framebuffer.
        // Draw the resolved texture instead; fixed-function multisampling remains valid.
        glBindFramebuffer(GL_FRAMEBUFFER,output);glViewport(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        if(blit==null)blit=new Blit();blit.draw(texture);
        glViewport(viewport[0],viewport[1],viewport[2],viewport[3]);
    }
    private Blit blit;
    private static final class Blit implements Disposable {
        final com.badlogic.gdx.graphics.glutils.ShaderProgram shader=new com.badlogic.gdx.graphics.glutils.ShaderProgram("attribute vec2 a_position; varying vec2 uv; void main(){uv=a_position*.5+.5;gl_Position=vec4(a_position,0,1);}","#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying vec2 uv;uniform sampler2D image;void main(){gl_FragColor=texture2D(image,uv);}");
        final com.badlogic.gdx.graphics.Mesh mesh=new com.badlogic.gdx.graphics.Mesh(true,4,6,new com.badlogic.gdx.graphics.VertexAttribute(com.badlogic.gdx.graphics.VertexAttributes.Usage.Position,2,"a_position"));
        Blit(){if(!shader.isCompiled())throw new IllegalStateException(shader.getLog());mesh.setVertices(new float[]{-1,-1,1,-1,1,1,-1,1});mesh.setIndices(new short[]{0,1,2,2,3,0});}
        void draw(int texture){glDisable(GL_DEPTH_TEST);glDepthMask(false);glDisable(GL_BLEND);glDisable(GL_CULL_FACE);glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,texture);shader.bind();shader.setUniformi("image",0);mesh.render(shader,GL_TRIANGLES);glDepthMask(true);}
        public void dispose(){mesh.dispose();shader.dispose();}
    }
    public void dispose(){glDeleteFramebuffers(fbo);glDeleteFramebuffers(resolve);glDeleteRenderbuffers(color);glDeleteRenderbuffers(depth);glDeleteTextures(texture);fbo=color=depth=resolve=texture=0;width=height=0;if(blit!=null){blit.dispose();blit=null;}}
}
