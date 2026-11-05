package com.fifthtide.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;
import static org.lwjgl.opengl.GL43.*;

/** Spatial AO of opaque geometry only. WorldTarget owns its lifetime and prepares it before drawing. */
final class AmbientOcclusion implements Disposable {
    private int sceneFbo,sceneColor,sceneDepth,aoFbo,aoTexture,shadedFbo,shadedColor;
    private int width,height,aoWidth,aoHeight,quality;
    private ShaderProgram sample,composite,copy;
    private Mesh mesh;
    private final Matrix4 inverseProjection=new Matrix4();
    private boolean failed;

    boolean failed(){return failed;}

    void prepare(int w,int h,int tier){
        if(failed)return;
        try {
            if(mesh==null){
                String vertex="#version 430\nin vec2 a_position;out vec2 uv;void main(){uv=a_position*.5+.5;gl_Position=vec4(a_position,0,1);}";
                sample=program(vertex,"sample.glsl");composite=program(vertex,"composite.glsl");copy=program(vertex,"copy.glsl");
                mesh=new Mesh(true,4,6,new VertexAttribute(VertexAttributes.Usage.Position,2,"a_position"));
                mesh.setVertices(new float[]{-1,-1,1,-1,1,1,-1,1});mesh.setIndices(new short[]{0,1,2,2,3,0});
                mesh.bind(copy);mesh.unbind(copy);
            }
            if(width!=w||height!=h||quality!=tier){
                deleteTargets();width=w;height=h;quality=tier;
                aoWidth=tier==1?(w+1)/2:w;aoHeight=tier==1?(h+1)/2:h;
                sceneFbo=glGenFramebuffers();glBindFramebuffer(GL_FRAMEBUFFER,sceneFbo);
                sceneColor=texture(w,h,GL_RGBA8,GL_RGBA,GL_UNSIGNED_BYTE);
                glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,sceneColor,0);
                sceneDepth=texture(w,h,GL_DEPTH24_STENCIL8,GL_DEPTH_STENCIL,GL_UNSIGNED_INT_24_8);
                glFramebufferTexture2D(GL_FRAMEBUFFER,GL_DEPTH_STENCIL_ATTACHMENT,GL_TEXTURE_2D,sceneDepth,0);checkTarget();
                aoFbo=glGenFramebuffers();glBindFramebuffer(GL_FRAMEBUFFER,aoFbo);
                aoTexture=texture(aoWidth,aoHeight,GL_R16F,GL_RED,GL_FLOAT);
                glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,aoTexture,0);checkTarget();
                shadedFbo=glGenFramebuffers();glBindFramebuffer(GL_FRAMEBUFFER,shadedFbo);
                shadedColor=texture(w,h,GL_RGBA8,GL_RGBA,GL_UNSIGNED_BYTE);
                glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,shadedColor,0);checkTarget();
            }
            checkError("AO preparation");
        } catch(RuntimeException e){disable(e);}
    }

    void apply(PerspectiveCamera camera,int world){
        if(failed||sceneFbo==0)return;
        // Errors from opaque rendering must remain visible to the world renderer.
        checkError("opaque rendering before AO");
        int read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING),draw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        int[] viewport=new int[4];glGetIntegerv(GL_VIEWPORT,viewport);
        WorldTarget.FullscreenState state=new WorldTarget.FullscreenState();
        boolean committing=false;
        try {
            state.prepare();
            glBindFramebuffer(GL_READ_FRAMEBUFFER,world);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,sceneFbo);
            glBlitFramebuffer(0,0,width,height,0,0,width,height,GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT,GL_NEAREST);
            checkError("AO opaque resolve");
            inverseProjection.set(camera.projection).inv();
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,aoFbo);glViewport(0,0,aoWidth,aoHeight);
            sample.bind();sample.setUniformMatrix("inverseProjection",inverseProjection);sample.setUniformMatrix("projection",camera.projection);
            sample.setUniformi("samples",quality==1?16:32);bind(sample,"depthImage",sceneDepth,0);mesh.render(sample,GL_TRIANGLES);
            checkError("AO sampling");
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,shadedFbo);glViewport(0,0,width,height);
            composite.bind();composite.setUniformMatrix("inverseProjection",inverseProjection);
            bind(composite,"image",sceneColor,0);bind(composite,"depthImage",sceneDepth,1);bind(composite,"occlusion",aoTexture,2);
            mesh.render(composite,GL_TRIANGLES);checkError("AO filtering/composite");
            // Only color is committed; the original multisample opaque depth stays untouched.
            committing=true;copyTo(world,shadedColor);checkError("AO color commit");
        } catch(RuntimeException e){
            clearErrors();
            if(committing){copyTo(world,sceneColor);checkError("AO original-color fallback");}
            disable(e);
        } finally {
            state.restore();glBindFramebuffer(GL_READ_FRAMEBUFFER,read);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);
            glViewport(viewport[0],viewport[1],viewport[2],viewport[3]);
        }
    }

    private void copyTo(int destination,int color){
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,destination);glViewport(0,0,width,height);
        copy.bind();bind(copy,"image",color,0);mesh.render(copy,GL_TRIANGLES);
    }
    private static void bind(ShaderProgram shader,String name,int texture,int unit){
        glActiveTexture(GL_TEXTURE0+unit);glBindTexture(GL_TEXTURE_2D,texture);shader.setUniformi(name,unit);
    }
    private static ShaderProgram program(String vertex,String file){
        ShaderProgram shader=new ShaderProgram(vertex,Gdx.files.internal("shaders/ao/"+file).readString("UTF-8"));
        if(!shader.isCompiled()){String log=shader.getLog();shader.dispose();throw new IllegalStateException(log);}return shader;
    }
    private static int texture(int w,int h,int internal,int format,int type){
        int id=glGenTextures();glBindTexture(GL_TEXTURE_2D,id);glTexImage2D(GL_TEXTURE_2D,0,internal,w,h,0,format,type,0L);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);return id;
    }
    private static void checkTarget(){if(glCheckFramebufferStatus(GL_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("AO framebuffer incomplete");}
    private static void clearErrors(){while(glGetError()!=GL_NO_ERROR){}}
    private static void checkError(String stage){int error=glGetError();if(error!=GL_NO_ERROR){clearErrors();throw new IllegalStateException(stage+": GL 0x"+Integer.toHexString(error));}}
    private void disable(RuntimeException e){
        if(!failed){failed=true;Gdx.app.error("Ambient occlusion","AO disabled until renderer recreation.",e);}
        clearErrors();dispose();
    }
    private void deleteTargets(){
        glDeleteFramebuffers(sceneFbo);glDeleteFramebuffers(aoFbo);glDeleteFramebuffers(shadedFbo);
        glDeleteTextures(sceneColor);glDeleteTextures(sceneDepth);glDeleteTextures(aoTexture);glDeleteTextures(shadedColor);
        sceneFbo=sceneColor=sceneDepth=aoFbo=aoTexture=shadedFbo=shadedColor=0;width=height=aoWidth=aoHeight=quality=0;
    }
    @Override public void dispose(){
        deleteTargets();if(mesh!=null){mesh.dispose();mesh=null;}
        if(sample!=null){sample.dispose();sample=null;}if(composite!=null){composite.dispose();composite=null;}if(copy!=null){copy.dispose();copy=null;}
    }
}
