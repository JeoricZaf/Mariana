package com.fifthtide.render;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g3d.*;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.fifthtide.model.GameSettings;
import org.lwjgl.BufferUtils;
import java.nio.file.Path;
import static com.fifthtide.model.GameSettings.Key.*;
import static org.lwjgl.opengl.GL43.*;

/** Real-driver opaque AO checks, including hostile GL state and recoverable failures. No campaign. */
public final class AoGpuChecks extends ApplicationAdapter {
    private final WorldTarget target=new WorldTarget();
    private PerspectiveCamera camera;
    private Model floor,box;
    private ModelBatch batch;
    private final Environment light=new Environment();
    private int frame;
    private final Path output=Path.of(System.getProperty("ao.output","build/verification/2026-11-05-ambient-occlusion/gpu"));
    private record Image(byte[] color,float[] depth,int width,int height){}
    private static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
    private static Object field(Object object,String name){try{var f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);}catch(Exception e){throw new AssertionError(e);}}
    @Override public void create(){
        camera=new PerspectiveCamera(60,641,359);
        var builder=new ModelBuilder();var material=new Material(ColorAttribute.createDiffuse(Color.WHITE));
        long attributes=VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal;
        floor=builder.createBox(6,.1f,6,material,attributes);box=builder.createBox(.8f,.8f,.8f,material,attributes);
        batch=new ModelBatch();light.set(new ColorAttribute(ColorAttribute.AmbientLight,.8f,.8f,.8f,1));
        camera.near=.08f;camera.far=30;camera.position.set(2,2.4f,3);camera.lookAt(0,0,0);camera.update();
        System.out.println("AO GPU="+glGetString(GL_RENDERER)+" GL="+glGetString(GL_VERSION)+" MSAA="+glGetInteger(GL_SAMPLES));
    }
    @Override public void render(){
        int w=Gdx.graphics.getBackBufferWidth(),h=Gdx.graphics.getBackBufferHeight();camera.viewportWidth=w;camera.viewportHeight=h;camera.update();
        for(int fsr=0;fsr<=4;fsr++)for(int tier=1;tier<=2;tier++){
            var settings=new GameSettings().with(AMBIENT_OCCLUSION,tier).with(FSR,fsr).with(SCALE,fsr==0&&frame==1?67:100);
            check(target.begin(settings),"AO activates native world target");
            int world=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING),rw=settings.worldPixels(w),rh=settings.worldPixels(h);
            draw(false);Image flat=snapshot(rw,rh);target.occlude(camera);Image flatAo=snapshot(rw,rh);
            System.out.println("Checking AO tier="+tier+" FSR="+fsr+" frame="+frame);
            if(frame==0){save(flat,"flat-before-"+fsr+"-"+tier);save(flatAo,"flat-after-"+fsr+"-"+tier);}
            compare(flat,flatAo,false);
            draw(true);Image before=snapshot(rw,rh);
            hostileState();WorldTarget.FullscreenState expected=new WorldTarget.FullscreenState();expected.restore();
            int read=glGenFramebuffers();glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
            target.occlude(camera);
            check(glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING)==world&&glGetInteger(GL_READ_FRAMEBUFFER_BINDING)==read,"AO restores separate framebuffers");
            int[] vp=new int[4];glGetIntegerv(GL_VIEWPORT,vp);check(vp[0]==0&&vp[1]==0&&vp[2]==rw&&vp[3]==rh,"AO restores viewport");
            WorldTarget.FullscreenState actual=new WorldTarget.FullscreenState();actual.restore();
            check(java.util.Arrays.equals(expected.enabled,actual.enabled)&&expected.depthMask==actual.depthMask&&expected.colorMask.equals(actual.colorMask),"AO restores enable/depth/color masks");
            check(expected.program==actual.program&&expected.vao==actual.vao&&expected.arrayBuffer==actual.arrayBuffer&&expected.elementBuffer==actual.elementBuffer&&expected.active==actual.active&&java.util.Arrays.equals(expected.polygon,actual.polygon),"AO restores program/mesh/polygon/active texture");
            check(java.util.Arrays.equals(expected.textures,actual.textures)&&java.util.Arrays.equals(expected.samplers,actual.samplers),"AO restores three texture/sampler units");
            glBindVertexArray(0);glBindBuffer(GL_ARRAY_BUFFER,0);glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,0);
            glDeleteVertexArrays(expected.vao);glDeleteBuffers(expected.arrayBuffer);glDeleteBuffers(expected.elementBuffer);
            for(int texture:expected.textures)glDeleteTextures(texture);
            reset();glBindFramebuffer(GL_READ_FRAMEBUFFER,world);glDeleteFramebuffers(read);
            Image after=snapshot(rw,rh);compare(before,after,true);
            AmbientOcclusion ao=(AmbientOcclusion)field(target,"ao");check(!ao.failed()&&!target.failed(),"AO/FSR remain healthy");
            check((int)field(ao,"aoWidth")== (tier==1?(rw+1)/2:rw),"AO quality resolution");
            if(frame==0&&fsr==0){save(before,"original-"+tier);save(after,"ao-"+tier);}
            target.end();check(glGetError()==GL_NO_ERROR,"AO and FSR presentation clean");
        }
        check(!target.begin(new GameSettings().with(AMBIENT_OCCLUSION,0)),"AO Off/native releases targets");
        check((int)field(field(target,"ao"),"sceneFbo")==0,"Off releases AO resources");
        if(frame++==0){Gdx.graphics.setWindowedMode(803,451);return;}
        setupFailure();passFailure();target.dispose();target.dispose();check(glGetError()==GL_NO_ERROR,"Repeated disposal clean");
        System.out.println("AO GPU PASS: contact, flat/background, depth, GL state, both tiers, all FSR presets, scale, odd resize, Off, setup/pass fallback and disposal");Gdx.app.exit();
    }
    private void draw(boolean contact){
        reset();glClearColor(.2f,.4f,.6f,1);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        batch.begin(camera);var plane=new ModelInstance(floor);plane.transform.setToTranslation(0,-.05f,0);batch.render(plane,light);
        if(contact){var cube=new ModelInstance(box);cube.transform.setToTranslation(0,.4f,0);batch.render(cube,light);}batch.end();
    }
    private static void hostileState(){
        glEnable(GL_SCISSOR_TEST);glScissor(0,0,0,0);glEnable(GL_STENCIL_TEST);glStencilFunc(GL_NEVER,0,255);
        glEnable(GL_BLEND);glEnable(GL_CULL_FACE);glDepthMask(true);glColorMask(false,true,false,false);glPolygonMode(GL_FRONT_AND_BACK,GL_LINE);
        glBindVertexArray(glGenVertexArrays());glBindBuffer(GL_ARRAY_BUFFER,glGenBuffers());glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,glGenBuffers());
        for(int i=0;i<3;i++){int sampler=glGenSamplers();glBindSampler(i,sampler);glActiveTexture(GL_TEXTURE0+i);glBindTexture(GL_TEXTURE_2D,glGenTextures());}
        glActiveTexture(GL_TEXTURE5);
    }
    private static void reset(){
        glDisable(GL_SCISSOR_TEST);glDisable(GL_STENCIL_TEST);glDisable(GL_BLEND);glDisable(GL_CULL_FACE);glDisable(GL_DEPTH_TEST);
        glDepthMask(true);glColorMask(true,true,true,true);glPolygonMode(GL_FRONT_AND_BACK,GL_FILL);
        for(int i=0;i<3;i++){int sampler=glGetIntegeri(GL_SAMPLER_BINDING,i);glBindSampler(i,0);if(sampler!=0)glDeleteSamplers(sampler);}glActiveTexture(GL_TEXTURE0);
    }
    private static Image snapshot(int w,int h){
        int read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING),draw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        int fbo=glGenFramebuffers(),color=glGenRenderbuffers(),depth=glGenRenderbuffers(),old=glGetInteger(GL_RENDERBUFFER_BINDING);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fbo);glBindRenderbuffer(GL_RENDERBUFFER,color);glRenderbufferStorage(GL_RENDERBUFFER,GL_RGBA8,w,h);
        glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_RENDERBUFFER,color);
        glBindRenderbuffer(GL_RENDERBUFFER,depth);glRenderbufferStorage(GL_RENDERBUFFER,GL_DEPTH24_STENCIL8,w,h);
        glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER,GL_DEPTH_STENCIL_ATTACHMENT,GL_RENDERBUFFER,depth);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,draw);glBlitFramebuffer(0,0,w,h,0,0,w,h,GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT,GL_NEAREST);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,fbo);
        var pixels=BufferUtils.createByteBuffer(w*h*4);var depths=BufferUtils.createFloatBuffer(w*h);
        glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,pixels);glReadPixels(0,0,w,h,GL_DEPTH_COMPONENT,GL_FLOAT,depths);
        byte[] colors=new byte[w*h*4];float[] values=new float[w*h];pixels.get(colors);depths.get(values);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,read);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);glBindRenderbuffer(GL_RENDERBUFFER,old);
        glDeleteFramebuffers(fbo);glDeleteRenderbuffers(color);glDeleteRenderbuffers(depth);return new Image(colors,values,w,h);
    }
    private static void compare(Image before,Image after,boolean contact){
        int darkened=0,background=0,changed=0,maxDrop=0;
        for(int i=0;i<before.depth.length;i++){
            check(before.depth[i]==after.depth[i],"Opaque depth changed at "+i);
            int old=before.color[i*4]&255,now=after.color[i*4]&255;
            if(before.depth[i]>=.999999f){background++;for(int c=0;c<4;c++)check(before.color[i*4+c]==after.color[i*4+c],"Background must stay unchanged");}
            else {
                check(now<=old+1&&now>=old*.65f-2,"AO darkening bounded to 35%");
                int drop=old-now;if(drop>1)changed++;if(drop>=3)darkened++;maxDrop=Math.max(maxDrop,drop);
            }
        }
        check(background>100,"Background fixture coverage");
        if(contact)check(darkened>15,"Contact should darken, pixels="+darkened+" maximum="+maxDrop);
        else check(maxDrop<=2,"Flat surface stays unchanged within edge/resolve quantization: "+changed+" maximum="+maxDrop);
    }
    private void save(Image image,String name){
        var pixmap=new Pixmap(image.width,image.height,Pixmap.Format.RGBA8888);pixmap.getPixels().put(image.color).flip();
        PixmapIO.writePNG(Gdx.files.absolute(output.resolve(name+".png").toAbsolutePath().toString()),pixmap,-1,true);pixmap.dispose();
    }
    private void setupFailure(){
        Files original=Gdx.files;var broken=new WorldTarget();
        Gdx.files=(Files)java.lang.reflect.Proxy.newProxyInstance(Files.class.getClassLoader(),new Class<?>[]{Files.class},(proxy,method,args)->{
            if(method.getName().equals("internal")&&args[0].equals("shaders/ao/composite.glsl"))return new FileHandle("forced-ao-error"){
                @Override public String readString(String charset){return "#version 430\n#error Forced AO setup failure\n";}
            };
            try{return method.invoke(original,args);}catch(java.lang.reflect.InvocationTargetException e){throw e.getCause();}
        });
        try {
            var settings=new GameSettings().with(FSR,2);check(broken.begin(settings),"AO setup failure retains FSR target");
            check(((AmbientOcclusion)field(broken,"ao")).failed()&&!broken.failed(),"AO failure is independent of FSR");
            glClearColor(.2f,.4f,.6f,1);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);broken.occlude(camera);broken.end();
            Gdx.files=original;check(broken.begin(settings),"FSR survives latched AO setup failure");broken.abort();
        } finally {Gdx.files=original;broken.dispose();broken.dispose();}
    }
    private void passFailure(){
        var broken=new WorldTarget();var settings=new GameSettings().with(FSR,2);
        try {
            check(broken.begin(settings),"Pass-failure setup");int world=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
            draw(true);Image before=snapshot(settings.worldPixels(Gdx.graphics.getBackBufferWidth()),settings.worldPixels(Gdx.graphics.getBackBufferHeight()));
            AmbientOcclusion ao=(AmbientOcclusion)field(broken,"ao");glBindFramebuffer(GL_DRAW_FRAMEBUFFER,(int)field(ao,"shadedFbo"));
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,0,0);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,world);
            broken.occlude(camera);Image after=snapshot(before.width,before.height);
            check(java.util.Arrays.equals(before.color,after.color)&&java.util.Arrays.equals(before.depth,after.depth),"Failed AO preserves original scene in same frame");
            check(ao.failed()&&!broken.failed(),"Pass failure disables only AO");broken.end();
            check(broken.begin(settings),"FSR remains usable next frame");broken.abort();
        } finally {broken.dispose();}
    }
    @Override public void dispose(){target.dispose();if(batch!=null)batch.dispose();if(floor!=null)floor.dispose();if(box!=null)box.dispose();}
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();c.setTitle("AO GPU verification");c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,4,3);
        c.setWindowedMode(641,359);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);
        c.setBackBufferConfig(8,8,8,8,24,8,Integer.getInteger("ao.samples",4));new Lwjgl3Application(new AoGpuChecks(),c);
    }
}
