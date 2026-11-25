package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;
import static org.lwjgl.opengl.GL43.*;

/** Post-process ink outlines for opaque geometry and held tools. WorldTarget owns its lifetime. */
final class CelOutline implements Disposable {
    private int sceneFbo,sceneColor,sceneDepth,width,height;
    private ShaderProgram outline;
    private Mesh mesh;
    private final Matrix4 inverseProjection=new Matrix4();
    private boolean failed;

    boolean failed(){return failed;}

    void prepare(int w,int h){
        if(failed)return;
        try {
            if(mesh==null){
                String vertex="#version 430\nin vec2 a_position;out vec2 uv;void main(){uv=a_position*.5+.5;gl_Position=vec4(a_position,0,1);}";
                outline=program(vertex,"outline.glsl");
                mesh=new Mesh(true,4,6,new VertexAttribute(VertexAttributes.Usage.Position,2,"a_position"));
                mesh.setVertices(new float[]{-1,-1,1,-1,1,1,-1,1});mesh.setIndices(new short[]{0,1,2,2,3,0});
                mesh.bind(outline);mesh.unbind(outline);
            }
            if(width!=w||height!=h){
                deleteTargets();width=w;height=h;
                sceneFbo=glGenFramebuffers();glBindFramebuffer(GL_FRAMEBUFFER,sceneFbo);
                sceneColor=texture(w,h,GL_RGBA8,GL_RGBA,GL_UNSIGNED_BYTE);
                glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,sceneColor,0);
                sceneDepth=texture(w,h,GL_DEPTH24_STENCIL8,GL_DEPTH_STENCIL,GL_UNSIGNED_INT_24_8);
                glFramebufferTexture2D(GL_FRAMEBUFFER,GL_DEPTH_STENCIL_ATTACHMENT,GL_TEXTURE_2D,sceneDepth,0);checkTarget();
            }
            checkError("cel outline preparation");
        } catch(RuntimeException e){disable(e);}
    }

    void apply(PerspectiveCamera camera,int world,float fogDensity,boolean foreground){
        if(failed||sceneFbo==0)return;
        checkError("world rendering before cel outlines");
        int read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING),draw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        int[] viewport=new int[4];glGetIntegerv(GL_VIEWPORT,viewport);
        WorldTarget.FullscreenState state=new WorldTarget.FullscreenState();
        try {
            state.prepare();
            glBindFramebuffer(GL_READ_FRAMEBUFFER,world);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,sceneFbo);
            glBlitFramebuffer(0,0,width,height,0,0,width,height,GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT,GL_NEAREST);
            checkError("cel outline resolve");
            inverseProjection.set(camera.projection).inv();
            // Blend ink directly onto world color while leaving non-edge pixels discarded and MSAA depth untouched.
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,world);glViewport(0,0,width,height);
            glEnable(GL_BLEND);glBlendEquationSeparate(GL_FUNC_ADD,GL_FUNC_ADD);
            glBlendFuncSeparate(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA,GL_ZERO,GL_ONE);
            outline.bind();
            outline.setUniformMatrix("inverseProjection",inverseProjection);
            outline.setUniformf("fogDensity",Math.max(0f,fogDensity));
            outline.setUniformi("foreground",foreground?1:0);
            bind(outline,"image",sceneColor,0);bind(outline,"depthImage",sceneDepth,1);
            mesh.render(outline,GL_TRIANGLES);
            checkError("cel outline pass");
        } catch(RuntimeException e){
            disable(e);
        } finally {
            state.restore();glBindFramebuffer(GL_READ_FRAMEBUFFER,read);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);
            glViewport(viewport[0],viewport[1],viewport[2],viewport[3]);
        }
    }

    private static void bind(ShaderProgram shader,String name,int texture,int unit){
        glActiveTexture(GL_TEXTURE0+unit);glBindTexture(GL_TEXTURE_2D,texture);shader.setUniformi(name,unit);
    }
    private static ShaderProgram program(String vertex,String file){
        ShaderProgram shader=new ShaderProgram(vertex,Gdx.files.internal("shaders/cel/"+file).readString("UTF-8"));
        if(!shader.isCompiled()){String log=shader.getLog();shader.dispose();throw new IllegalStateException(log);}return shader;
    }
    private static int texture(int w,int h,int internal,int format,int type){
        int id=glGenTextures();glBindTexture(GL_TEXTURE_2D,id);glTexImage2D(GL_TEXTURE_2D,0,internal,w,h,0,format,type,0L);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);return id;
    }
    private static void checkTarget(){if(glCheckFramebufferStatus(GL_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("Cel outline framebuffer incomplete");}
    private static void clearErrors(){while(glGetError()!=GL_NO_ERROR){}}
    private static void checkError(String stage){int error=glGetError();if(error!=GL_NO_ERROR){clearErrors();throw new IllegalStateException(stage+": GL 0x"+Integer.toHexString(error));}}
    private void disable(RuntimeException e){
        if(!failed){failed=true;Gdx.app.error("Cel outline","Cel outlines disabled until renderer recreation.",e);}
        clearErrors();dispose();
    }
    private void deleteTargets(){
        glDeleteFramebuffers(sceneFbo);glDeleteTextures(sceneColor);glDeleteTextures(sceneDepth);
        sceneFbo=sceneColor=sceneDepth=0;width=height=0;
    }
    @Override public void dispose(){
        deleteTargets();if(mesh!=null){mesh.dispose();mesh=null;}
        if(outline!=null){outline.dispose();outline=null;}
    }
}
