package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import com.mariana.model.GameSettings;
import static org.lwjgl.opengl.GL43.*;

/** World-only MSAA resolve and spatial presentation; the caller draws the native HUD afterwards. */
final class WorldTarget implements Disposable {
    private int fbo,color,depth,resolve,texture,easuFbo,easuTexture,width,height,samples,outputWidth,outputHeight;
    private int outputRead,outputDraw,pixelSize;
    private boolean boldPixels;
    private final int[] viewport=new int[4];
    private ShaderProgram blit,easu,rcas,lens;
    private UnderwaterLight underLight;
    private float underAmount,underSurfaceY,underTime;
    private int underDepth;
    private final Matrix4 underInverse=new Matrix4();
    private final Vector3 underEye=new Vector3(),shaftColor=new Vector3();
    private Mesh mesh;
    private boolean fsr,failed,active;
    private final AmbientOcclusion ao=new AmbientOcclusion();
    private final CelOutline celOutline=new CelOutline();

    /** All fallible setup completes before the world advances. Failure latches until renderer recreation. */
    boolean begin(GameSettings settings){return begin(settings,false);}

    boolean begin(GameSettings settings,boolean celShading){return begin(settings,celShading,false);}

    boolean begin(GameSettings settings,boolean celShading,boolean wetLens){
        active=false;
        int nextPixelSize=settings.pixelScale();
        // An explicit switch to pixelation may recover from an unsupported FSR shader.
        if(pixelSize==0&&nextPixelSize>0)failed=false;
        pixelSize=nextPixelSize;
        boldPixels=settings.boldPixels();
        boolean useAo=settings.on(GameSettings.Key.AMBIENT_OCCLUSION)&&!ao.failed();
        if(!useAo)ao.dispose();
        boolean useCel=celShading&&!celOutline.failed();
        if(!useCel)celOutline.dispose();
        int ow=Gdx.graphics.getBackBufferWidth(),oh=Gdx.graphics.getBackBufferHeight();
        if(ow<=0||oh<=0)return false;
        if(failed||(pixelSize==0&&!useAo&&!useCel&&!wetLens&&!settings.on(GameSettings.Key.FSR)&&settings.get(GameSettings.Key.SCALE)==100)){
            if(fbo!=0)disposeResources();
            glViewport(0,0,ow,oh);return false;
        }
        checkError("before world target setup");
        glGetIntegerv(GL_VIEWPORT,viewport);
        outputRead=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);outputDraw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        int w=settings.worldPixels(ow),h=settings.worldPixels(oh),n=glGetInteger(GL_SAMPLES);
        boolean useFsr=settings.on(GameSettings.Key.FSR)&&pixelSize==0;
        int renderbuffer=glGetInteger(GL_RENDERBUFFER_BINDING);
        FullscreenState setupState=new FullscreenState();
        try {
            preparePrograms(useFsr,wetLens);
            if(w!=width||h!=height||n!=samples||ow!=outputWidth||oh!=outputHeight||useFsr!=fsr){
                deleteTargets();width=w;height=h;samples=n;outputWidth=ow;outputHeight=oh;fsr=useFsr;
                fbo=glGenFramebuffers();glBindFramebuffer(GL_FRAMEBUFFER,fbo);
                color=renderbuffer(GL_RGBA8);glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_RENDERBUFFER,color);
                depth=renderbuffer(GL_DEPTH24_STENCIL8);glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_DEPTH_STENCIL_ATTACHMENT,GL_RENDERBUFFER,depth);check();
                resolve=glGenFramebuffers();glBindFramebuffer(GL_FRAMEBUFFER,resolve);
                texture=texture(w,h,pixelSize>0);glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,texture,0);check();
                if(useFsr){
                    easuFbo=glGenFramebuffers();glBindFramebuffer(GL_FRAMEBUFFER,easuFbo);
                    easuTexture=texture(ow,oh,false);glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,easuTexture,0);check();
                }
            }
            checkError("world target setup");
            if(useAo)ao.prepare(w,h,settings.get(GameSettings.Key.AMBIENT_OCCLUSION));
            if(useCel)celOutline.prepare(w,h);
        } catch(RuntimeException e){
            clearErrors();
            disable(e);restoreFramebuffers();glViewport(0,0,ow,oh);return false;
        } finally {
            glBindRenderbuffer(GL_RENDERBUFFER,renderbuffer);setupState.restore();
        }
        glBindFramebuffer(GL_FRAMEBUFFER,fbo);glViewport(0,0,w,h);active=true;return true;
    }

    /** Opaque depth is still intact here; water must capture the shaded color afterwards. */
    void occlude(PerspectiveCamera camera){if(active)ao.apply(camera,fbo);}

    /** Ink outlines run on intact opaque depth (before water) and again on held-tool depth (after clear). */
    void outline(PerspectiveCamera camera,float fogDensity,boolean foreground){if(active)celOutline.apply(camera,fbo,fogDensity,foreground);}

    private int renderbuffer(int format){
        int id=glGenRenderbuffers();glBindRenderbuffer(GL_RENDERBUFFER,id);
        if(samples>0)glRenderbufferStorageMultisample(GL_RENDERBUFFER,samples,format,width,height);
        else glRenderbufferStorage(GL_RENDERBUFFER,format,width,height);
        return id;
    }
    private static int texture(int w,int h,boolean nearest){
        int id=glGenTextures();glBindTexture(GL_TEXTURE_2D,id);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,w,h,0,GL_RGBA,GL_UNSIGNED_BYTE,0L);
        int filter=nearest?GL_NEAREST:GL_LINEAR;
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,filter);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,filter);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        return id;
    }
    private static void check(){
        int status=glCheckFramebufferStatus(GL_FRAMEBUFFER);
        if(status!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("World framebuffer incomplete: 0x"+Integer.toHexString(status));
    }
    private static void checkError(String stage){
        int error=glGetError();if(error!=GL_NO_ERROR){clearErrors();throw new IllegalStateException(stage+": GL 0x"+Integer.toHexString(error));}
    }
    private static void clearErrors(){while(glGetError()!=GL_NO_ERROR){}}
    private static String source(String file){return Gdx.files.internal("shaders/fsr/"+file).readString("UTF-8");}
    private static ShaderProgram program(String vertex,String fragment){
        ShaderProgram shader=new ShaderProgram(vertex,fragment);
        if(!shader.isCompiled()){String log=shader.getLog();shader.dispose();throw new IllegalStateException(log);}
        return shader;
    }
    private void preparePrograms(boolean useFsr,boolean wetLens){
        String vertex="#version 430\nin vec2 a_position;out vec2 uv;void main(){uv=a_position*.5+.5;gl_Position=vec4(a_position,0,1);}";
        if(blit==null)blit=program(vertex,"""
            #version 430
            in vec2 uv;
            uniform sampler2D image;
            uniform int pixelSize;
            uniform int boldPixels;
            out vec4 color;
            const int bayer[16]=int[16](0,8,2,10,12,4,14,6,3,11,1,9,15,7,13,5);
            void main(){
                if(pixelSize>0){
                    // Integer scaling keeps full blocks square; the last edge block may be partial.
                    ivec2 texel=min(ivec2(gl_FragCoord.xy)/pixelSize,textureSize(image,0)-ivec2(1));
                    color=texelFetch(image,texel,0);
                    // Dither at the world resolution so each enlarged pixel has one color.
                    int index=(texel.y%4)*4+texel.x%4;
                    float threshold=(float(bayer[index])+.5)/16.0;
                    // Bold already uses material color ramps and sky-only dithering.
                    if(boldPixels==0)color.rgb=floor(clamp(color.rgb,0.0,1.0)*31.0+threshold)/31.0;
                }else color=texture(image,uv);
            }
            """);
        // Compiled with the target so the first underwater frame of a sink or capsize does not hitch.
        if(lens==null)
            lens=program(vertex,Gdx.files.internal("shaders/underwater-lens.frag").readString("UTF-8"));
        if(mesh==null){
            mesh=new Mesh(true,4,6,new VertexAttribute(VertexAttributes.Usage.Position,2,"a_position"));
            mesh.setVertices(new float[]{-1,-1,1,-1,1,1,-1,1});mesh.setIndices(new short[]{0,1,2,2,3,0});
        }
        if(useFsr&&easu==null){
            String common="#version 430\n#define A_GPU 1\n#define A_GLSL 1\n"+source("ffx_a.h")+"\n";
            String fsrSource=source("ffx_fsr1.h");
            easu=program(vertex,common+"#define FSR_EASU_F 1\n"+fsrSource+"\n"+source("easu.glsl"));
            rcas=program(vertex,common+"#define FSR_RCAS_F 1\n"+fsrSource+"\n"+source("rcas.glsl"));
        }
    }

    void end(){end(0,0,0,null);}

    /**
     * Carlo's eyes are under the sea this frame: haze-lit light shafts and a soft underwater lens.
     * Amount 0 (the normal case) keeps the plain presentation. Cleared after every frame.
     */
    void underwater(float amount,UnderwaterLight light,PerspectiveCamera camera,float surfaceY,int depthTexture,float time){
        underAmount=amount;underLight=light;underSurfaceY=surfaceY;underDepth=depthTexture;underTime=time;
        underInverse.set(camera.invProjectionView);underEye.set(camera.position);
    }

    void end(float submerged,float wetness,float progress,GameSettings settings){
        // A world error belongs to the world, not to FSR's recoverable presentation path.
        try {checkError("world rendering before presentation");}catch(RuntimeException e){abort();throw e;}
        FullscreenState state=new FullscreenState();
        boolean disableAfter=false;
        try {
            state.prepare();
            glBindFramebuffer(GL_READ_FRAMEBUFFER,fbo);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,resolve);
            glBlitFramebuffer(0,0,width,height,0,0,width,height,GL_COLOR_BUFFER_BIT,GL_NEAREST);
            checkError("world color resolve");
            if(fsr){
                try {
                    glBindFramebuffer(GL_DRAW_FRAMEBUFFER,easuFbo);glViewport(0,0,outputWidth,outputHeight);
                    easu.bind();easu.setUniformf("inputSize",width,height);easu.setUniformf("outputSize",outputWidth,outputHeight);draw(easu,texture);
                    glBindFramebuffer(GL_DRAW_FRAMEBUFFER,outputDraw);
                    present(rcas,easuTexture,submerged,wetness,progress,settings);
                    checkError("FSR presentation");
                } catch(RuntimeException e){
                    logFailure(e);disableAfter=true;
                    glBindFramebuffer(GL_DRAW_FRAMEBUFFER,outputDraw);glViewport(0,0,outputWidth,outputHeight);draw(blit,texture);
                    checkError("fallback world presentation");
                }
            } else {
                glBindFramebuffer(GL_DRAW_FRAMEBUFFER,outputDraw);glViewport(0,0,outputWidth,outputHeight);
                present(blit,texture,submerged,wetness,progress,settings);
                checkError("world scale presentation");
            }
        } catch(RuntimeException e){
            logFailure(e);disableAfter=true;throw e;
        } finally {
            underAmount=0;state.restore();abort();if(disableAfter)disposeResources();
        }
    }
    private void present(ShaderProgram normal,int image,float submerged,float wetness,float progress,GameSettings settings){
        float under=Math.max(submerged,underAmount);
        if(wetness<=0&&under<=0){draw(normal,image);return;}
        lens.bind();
        float effects=settings.get(GameSettings.Key.EFFECTS)*.5f;
        lens.setUniformf("submerged",under);
        lens.setUniformf("wetness",wetness);
        lens.setUniformf("progress",progress);
        lens.setUniformf("effects",effects);
        lens.setUniformf("flicker",settings.on(GameSettings.Key.FLASHING)?0:effects);
        lens.setUniformf("aspect",(float)outputWidth/outputHeight);
        lens.setUniformf("time",underTime);
        lens.setUniformi("pixelSize",normal==blit?pixelSize:0);
        lens.setUniformi("boldPixels",boldPixels?1:0);
        UnderwaterLight light=underLight;
        boolean shafts=underAmount>0&&light!=null&&light.shafts>.001f;
        // Fewer shaft samples at lower decorative effects settings.
        lens.setUniformi("shaftSteps",shafts?new int[]{6,10,14}[settings.get(GameSettings.Key.EFFECTS)]:0);
        lens.setUniformi("hasDepth",underDepth!=0?1:0);
        if(light!=null) {
            lens.setUniformMatrix("invProjectionView",underInverse);
            lens.setUniformf("eye",underEye);
            lens.setUniformf("surfaceY",underSurfaceY);
            lens.setUniformf("murk",light.murk);
            lens.setUniformf("underSun",light.towardSun.x,light.towardSun.y,light.towardSun.z,shafts?light.shafts:0);
            lens.setUniformf("shaftColor",shaftColor.set(light.haze).scl(2.1f).add(.10f,.12f,.11f));
        } else lens.setUniformf("underSun",0,1,0,0);
        glActiveTexture(GL_TEXTURE1);glBindTexture(GL_TEXTURE_2D,underDepth);lens.setUniformi("sceneDepth",1);
        draw(lens,image);
    }
    private void draw(ShaderProgram shader,int image){
        glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,image);shader.bind();shader.setUniformi("image",0);
        if(shader==blit){
            shader.setUniformi("pixelSize",pixelSize);
            shader.setUniformi("boldPixels",boldPixels?1:0);
        }
        mesh.render(shader,GL_TRIANGLES);
    }
    void abort(){active=false;restoreFramebuffers();glViewport(viewport[0],viewport[1],viewport[2],viewport[3]);}
    private void restoreFramebuffers(){glBindFramebuffer(GL_READ_FRAMEBUFFER,outputRead);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,outputDraw);}
    boolean failed(){return failed;}
    private void logFailure(RuntimeException e){if(!failed){failed=true;Gdx.app.error("World rendering","World upscaling disabled; using native rendering until restart.",e);}}
    private void disable(RuntimeException e){logFailure(e);disposeResources();}
    private void deleteTargets(){
        glDeleteFramebuffers(fbo);glDeleteFramebuffers(resolve);glDeleteFramebuffers(easuFbo);
        glDeleteRenderbuffers(color);glDeleteRenderbuffers(depth);glDeleteTextures(texture);glDeleteTextures(easuTexture);
        fbo=color=depth=resolve=texture=easuFbo=easuTexture=0;width=height=outputWidth=outputHeight=0;
    }
    private void disposeResources(){
        ao.dispose();
        celOutline.dispose();
        deleteTargets();if(mesh!=null){mesh.dispose();mesh=null;}
        if(blit!=null){blit.dispose();blit=null;}if(easu!=null){easu.dispose();easu=null;}if(rcas!=null){rcas.dispose();rcas=null;}
        if(lens!=null){lens.dispose();lens=null;}
    }
    @Override public void dispose(){disposeResources();}

    /** Presentation must not inherit a world scissor/stencil/color mask, nor leak fullscreen draw state. */
    static final class FullscreenState {
        private static final int[] CAPS={GL_DEPTH_TEST,GL_BLEND,GL_CULL_FACE,GL_SCISSOR_TEST,GL_STENCIL_TEST,GL_RASTERIZER_DISCARD};
        final boolean[] enabled=new boolean[CAPS.length];
        final boolean depthMask=glGetBoolean(GL_DEPTH_WRITEMASK);
        final java.nio.ByteBuffer colorMask=org.lwjgl.BufferUtils.createByteBuffer(4);
        final int program=glGetInteger(GL_CURRENT_PROGRAM),vao=glGetInteger(GL_VERTEX_ARRAY_BINDING);
        final int arrayBuffer=glGetInteger(GL_ARRAY_BUFFER_BINDING);
        final int elementBuffer=glGetInteger(GL_ELEMENT_ARRAY_BUFFER_BINDING);
        final int active=glGetInteger(GL_ACTIVE_TEXTURE);
        final int blendSrcRgb=glGetInteger(GL_BLEND_SRC_RGB),blendDstRgb=glGetInteger(GL_BLEND_DST_RGB);
        final int blendSrcAlpha=glGetInteger(GL_BLEND_SRC_ALPHA),blendDstAlpha=glGetInteger(GL_BLEND_DST_ALPHA);
        final int blendEqRgb=glGetInteger(GL_BLEND_EQUATION_RGB),blendEqAlpha=glGetInteger(GL_BLEND_EQUATION_ALPHA);
        final int[] textures=new int[3],samplers=new int[3];
        final int[] polygon=new int[2];
        FullscreenState(){
            for(int i=0;i<CAPS.length;i++)enabled[i]=glIsEnabled(CAPS[i]);
            glGetBooleanv(GL_COLOR_WRITEMASK,colorMask);glGetIntegerv(GL_POLYGON_MODE,polygon);
            for(int i=0;i<textures.length;i++){glActiveTexture(GL_TEXTURE0+i);textures[i]=glGetInteger(GL_TEXTURE_BINDING_2D);samplers[i]=glGetIntegeri(GL_SAMPLER_BINDING,i);}
            glActiveTexture(GL_TEXTURE0);
        }
        void prepare(){for(int cap:CAPS)glDisable(cap);glDepthMask(false);glColorMask(true,true,true,true);glPolygonMode(GL_FRONT_AND_BACK,GL_FILL);for(int i=0;i<samplers.length;i++)glBindSampler(i,0);}
        void restore(){
            for(int i=0;i<CAPS.length;i++){if(enabled[i])glEnable(CAPS[i]);else glDisable(CAPS[i]);}
            glBlendEquationSeparate(blendEqRgb,blendEqAlpha);
            glBlendFuncSeparate(blendSrcRgb,blendDstRgb,blendSrcAlpha,blendDstAlpha);
            glDepthMask(depthMask);glColorMask(colorMask.get(0)!=0,colorMask.get(1)!=0,colorMask.get(2)!=0,colorMask.get(3)!=0);
            glPolygonMode(GL_FRONT_AND_BACK,polygon[0]);glUseProgram(program);glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER,arrayBuffer);
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,elementBuffer);
            for(int i=0;i<textures.length;i++){glActiveTexture(GL_TEXTURE0+i);glBindTexture(GL_TEXTURE_2D,textures[i]);glBindSampler(i,samplers[i]);}glActiveTexture(active);
        }
    }
}
