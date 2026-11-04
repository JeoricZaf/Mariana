package com.fifthtide.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import static org.lwjgl.opengl.GL43.*;

/** Babylon.js fluid-rendering port (Apache-2.0): sphere depth/thickness, bilateral smoothing, optical composite. */
final class ScreenSpaceFluid implements Disposable {
    private static final int LIMIT=16000, STRIDE=7;
    private static final int[] CORNERS={0,1,2,2,3,0};
    private final float[] vertices=new float[LIMIT*6*STRIDE];
    private final Mesh particles=new Mesh(false,LIMIT*6,0,VertexAttribute.Position(),VertexAttribute.TexCoords(0),
        new VertexAttribute(VertexAttributes.Usage.Generic,2,"a_fluid"));
    private final Mesh screen=new Mesh(true,4,6,new VertexAttribute(VertexAttributes.Usage.Position,2,"a_position"));
    private final ShaderProgram splat=shader("fluid-particle","fluid-particle"),blur=shader("fluid-screen","fluid-blur"),composite=shader("fluid-screen","fluid-compose");
    private final Matrix4 inverseProjection=new Matrix4(),inverseView=new Matrix4();
    private final Vector3 point=new Vector3();
    private final int[] textures=new int[3],targets=new int[3];
    private final int[] region=new int[4],oldScissor=new int[4];
    private int used,width,height,depthBuffer;
    private float scale=1;private int passes=4,reflectionSteps=16;
    void configure(com.fifthtide.model.GameSettings s){int level=s.get(com.fifthtide.model.GameSettings.Key.FLUID);scale=new float[]{.5f,.75f,1}[level];passes=level==0?2:4;reflectionSteps=new int[]{0,8,16}[s.get(com.fifthtide.model.GameSettings.Key.REFLECTIONS)];}

    ScreenSpaceFluid() {
        screen.setVertices(new float[]{-1,-1,1,-1,1,1,-1,1});screen.setIndices(new short[]{0,1,2,2,3,0});
    }
    private static ShaderProgram shader(String vert,String frag) {
        ShaderProgram shader=new ShaderProgram(Gdx.files.internal("shaders/"+vert+".vert"),Gdx.files.internal("shaders/"+frag+".frag"));
        if(!shader.isCompiled())throw new IllegalStateException(shader.getLog());return shader;
    }
    void clear(){used=0;}
    int count(){return used/(STRIDE*6);}
    void particle(Vector3 p,float radius,float weight) {
        if(radius<.0008f||weight<=0)return;
        if(used+STRIDE*6>vertices.length)throw new IllegalStateException("Fluid particle budget exceeded");
        for(int corner:CORNERS) {
            vertices[used++]=p.x;vertices[used++]=p.y;vertices[used++]=p.z;
            vertices[used++]=corner==1||corner==2?1:0;vertices[used++]=corner>=2?1:0;
            vertices[used++]=radius;vertices[used++]=weight;
        }
    }
    void segment(Vector3 start,Vector3 end,float radius,float endRadius) {
        float distance=start.dst(end);
        int steps=Math.max(1,(int)Math.ceil(distance/Math.max(.002f,Math.min(radius,endRadius)*.65f)));
        for(int i=0;i<steps;i++) {
            float t=i/(float)steps,r=radius+(endRadius-radius)*t;
            point.set(start).lerp(end,t);particle(point,r,.32f);
        }
    }
    private void resize(int w,int h) {
        if(w==width&&h==height)return;
        release();width=w;height=h;
        depthBuffer=glGenRenderbuffers();glBindRenderbuffer(GL_RENDERBUFFER,depthBuffer);
        glRenderbufferStorage(GL_RENDERBUFFER,GL_DEPTH_COMPONENT24,width,height);
        for(int i=0;i<3;i++) {
            textures[i]=glGenTextures();glBindTexture(GL_TEXTURE_2D,textures[i]);
            glTexImage2D(GL_TEXTURE_2D,0,GL_R32F,width,height,0,GL_RED,GL_FLOAT,0L);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
            targets[i]=glGenFramebuffers();glBindFramebuffer(GL_DRAW_FRAMEBUFFER,targets[i]);
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,textures[i],0);
            if(i==0)glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_RENDERBUFFER,depthBuffer);
            if(glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("Fluid framebuffer incomplete");
        }
        glBindRenderbuffer(GL_RENDERBUFFER,0);
    }
    void draw(PerspectiveCamera camera,SceneState scene,Vector3 sun,OceanMaterial material) {
        if(used==0)return;
        int[] viewport=new int[4];glGetIntegerv(GL_VIEWPORT,viewport);int outputWidth=viewport[2],outputHeight=viewport[3];int w=Math.max(1,(int)(outputWidth*scale)),h=Math.max(1,(int)(outputHeight*scale));
        if(!visibleRegion(camera,w,h))return;
        int draw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING),read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        boolean scissored=glIsEnabled(GL_SCISSOR_TEST);glGetIntegerv(GL_SCISSOR_BOX,oldScissor);glDisable(GL_SCISSOR_TEST);
        resize(w,h);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
        material.capture(composite);
        particles.setVertices(vertices,0,used);
        splat.bind();splat.setUniformMatrix("u_view",camera.view);splat.setUniformMatrix("u_projection",camera.projection);
        splat.setUniformf("u_resolution",(float)width,(float)height);splat.setUniformi("u_sceneDepth",7);
        glViewport(0,0,width,height);glDisable(GL_CULL_FACE);glDisable(GL_BLEND);glEnable(GL_DEPTH_TEST);glDepthMask(true);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,targets[0]);glClearColor(10000,0,0,0);glClearDepth(1);
        glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);splat.setUniformi("u_thickness",0);
        glEnable(GL_SCISSOR_TEST);glScissor(region[0],region[1],region[2],region[3]);
        particles.render(splat,GL_TRIANGLES,0,used/STRIDE);
        glDisable(GL_SCISSOR_TEST);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,targets[1]);glClear(GL_COLOR_BUFFER_BIT);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,targets[2]);glClearColor(0,0,0,0);glClear(GL_COLOR_BUFFER_BIT);glEnable(GL_SCISSOR_TEST);
        glDisable(GL_DEPTH_TEST);glDepthMask(false);glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE);
        splat.setUniformi("u_thickness",1);particles.render(splat,GL_TRIANGLES,0,used/STRIDE);glDisable(GL_BLEND);
        blur.bind();blur.setUniformi("u_depth",9);blur.setUniformf("u_projectedRadius",height*.012f/(2*(float)Math.tan(Math.toRadians(camera.fieldOfView*.5))));
        for(int i=0;i<passes;i++) {
            int source=i%2,destination=1-source;
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,targets[destination]);bind(textures[source],9);
            blur.setUniformf("u_direction",i%2==0?1f/width:0,i%2==1?1f/height:0);
            screen.render(blur,GL_TRIANGLES);
        }
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
        glViewport(0,0,outputWidth,outputHeight);glScissor((int)(region[0]/scale),(int)(region[1]/scale),(int)Math.ceil(region[2]/scale),(int)Math.ceil(region[3]/scale));
        composite.bind();composite.setUniformf("u_fluidResolution",(float)width,(float)height);composite.setUniformi("u_reflectionSteps",reflectionSteps);bind(textures[0],9);bind(textures[2],10);
        composite.setUniformi("u_fluidDepth",9);composite.setUniformi("u_thickness",10);
        composite.setUniformMatrix("u_projection",camera.projection);
        composite.setUniformMatrix("u_inverseProjection",inverseProjection.set(camera.projection).inv());
        composite.setUniformMatrix("u_inverseView",inverseView.set(camera.view).inv());
        composite.setUniformMatrix("u_projectionView",camera.combined);composite.setUniformMatrix("u_invProjectionView",camera.invProjectionView);
        composite.setUniformf("u_cameraPosition",camera.position);composite.setUniformf("u_sunDirection",sun);
        composite.setUniformf("u_storm",scene.storm);composite.setUniformf("u_dayProgress",scene.dayProgress);
        composite.setUniformf("u_lightning",scene.lightning);
        composite.setUniformf("u_time",scene.time);
        composite.setUniformi("u_debug",Integer.getInteger("hull.fluidDebug",0));
        glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL);glDepthMask(true);
        screen.render(composite,GL_TRIANGLES);glActiveTexture(GL_TEXTURE0);
        glScissor(oldScissor[0],oldScissor[1],oldScissor[2],oldScissor[3]);if(!scissored)glDisable(GL_SCISSOR_TEST);
    }
    private boolean visibleRegion(PerspectiveCamera camera,int w,int h) {
        float minX=w,minY=h,maxX=0,maxY=0;
        for(int i=0;i<used;i+=STRIDE*6) {
            float r=vertices[i+5];point.set(vertices[i],vertices[i+1],vertices[i+2]).mul(camera.view);
            float z=-point.z;if(z+r<camera.near)continue;
            if(z-r<=camera.near){minX=minY=0;maxX=w;maxY=h;break;}
            float rx=camera.projection.val[Matrix4.M00]*r/(z-r)*w*.5f,ry=camera.projection.val[Matrix4.M11]*r/(z-r)*h*.5f;
            point.prj(camera.projection);float x=(point.x*.5f+.5f)*w,y=(point.y*.5f+.5f)*h;
            minX=Math.min(minX,x-rx);maxX=Math.max(maxX,x+rx);minY=Math.min(minY,y-ry);maxY=Math.max(maxY,y+ry);
        }
        int x=Math.max(0,(int)Math.floor(minX)-20),y=Math.max(0,(int)Math.floor(minY)-20);
        int right=Math.min(w,(int)Math.ceil(maxX)+20),top=Math.min(h,(int)Math.ceil(maxY)+20);
        region[0]=x;region[1]=y;region[2]=right-x;region[3]=top-y;return right>x&&top>y;
    }
    private static void bind(int texture,int unit){glActiveTexture(GL_TEXTURE0+unit);glBindTexture(GL_TEXTURE_2D,texture);}
    private void release(){for(int i=0;i<3;i++){glDeleteTextures(textures[i]);glDeleteFramebuffers(targets[i]);}glDeleteRenderbuffers(depthBuffer);}
    @Override public void dispose(){release();particles.dispose();screen.dispose();splat.dispose();blur.dispose();composite.dispose();}
}
