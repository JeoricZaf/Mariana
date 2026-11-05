package com.fifthtide.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.files.FileHandle;
import com.fifthtide.model.GameSettings;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL43.*;

/** Hidden driver checks: real AMD shader compilation, all presets, MSAA, resize and setup fallback. */
public final class FsrGpuChecks extends ApplicationAdapter {
    private final WorldTarget target=new WorldTarget();
    private int frame;
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    @Override public void render(){
        int w=Gdx.graphics.getBackBufferWidth(),h=Gdx.graphics.getBackBufferHeight();
        int read=glGenFramebuffers();
        for(int preset=0;preset<=4;preset++){
            GameSettings settings=new GameSettings().with(GameSettings.Key.AMBIENT_OCCLUSION,0).with(GameSettings.Key.FSR,preset).with(GameSettings.Key.SCALE,preset==0?67:50);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,0);glBindFramebuffer(GL_READ_FRAMEBUFFER,read);glViewport(3,5,w-7,h-9);
            check(target.begin(settings),"Expected scaled target for preset "+preset);
            int[] vp=new int[4];glGetIntegerv(GL_VIEWPORT,vp);
            check(vp[2]==settings.worldPixels(w)&&vp[3]==settings.worldPixels(h),"Bound viewport follows preset");
            glDisable(GL_SCISSOR_TEST);glDisable(GL_STENCIL_TEST);glColorMask(true,true,true,true);
            glClearColor(.2f,.4f,.6f,1);glClear(GL_COLOR_BUFFER_BIT);
            // Deliberately hostile fullscreen state must neither crop presentation nor leak changes.
            glEnable(GL_SCISSOR_TEST);glScissor(0,0,0,0);glEnable(GL_STENCIL_TEST);glStencilFunc(GL_NEVER,0,255);
            glColorMask(false,false,false,false);glDepthMask(false);glPolygonMode(GL_FRONT_AND_BACK,GL_LINE);glActiveTexture(GL_TEXTURE3);
            target.end();
            check(!target.failed(),"Shader/target unexpectedly fell back");
            check(glGetInteger(GL_READ_FRAMEBUFFER_BINDING)==read&&glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING)==0,"Separate read/draw FBO restoration");
            glGetIntegerv(GL_VIEWPORT,vp);check(vp[0]==3&&vp[1]==5&&vp[2]==w-7&&vp[3]==h-9,"Native caller viewport restored");
            check(glIsEnabled(GL_SCISSOR_TEST)&&glIsEnabled(GL_STENCIL_TEST)&&!glGetBoolean(GL_DEPTH_WRITEMASK)&&glGetInteger(GL_ACTIVE_TEXTURE)==GL_TEXTURE3,"Fullscreen state restored");
            glBindFramebuffer(GL_READ_FRAMEBUFFER,0);
            for(int[] point:new int[][]{{0,0},{w/2,h/2},{w-1,h-1}}){
                var pixel=BufferUtils.createByteBuffer(4);glReadPixels(point[0],point[1],1,1,GL_RGBA,GL_UNSIGNED_BYTE,pixel);
                check(Math.abs((pixel.get(0)&255)-51)<=2&&Math.abs((pixel.get(1)&255)-102)<=2&&Math.abs((pixel.get(2)&255)-153)<=2,"Full frame color/edge sampling preset "+preset);
            }
            reset();check(glGetError()==GL_NO_ERROR,"GPU error after preset "+preset);
        }
        glDeleteFramebuffers(read);
        check(!target.begin(new GameSettings().with(GameSettings.Key.AMBIENT_OCCLUSION,0)),"Off/native bypasses target");
        if(frame++==0){Gdx.graphics.setWindowedMode(803,451);return;}
        presentationFailure();setupFailure();target.dispose();target.dispose();
        check(glGetError()==GL_NO_ERROR,"GPU error after disposal");
        System.out.println("FSR GPU PASS: EASU+RCAS, all presets, edges, state/FBO restoration, resize, native and setup/presentation fallback; MSAA "+glGetInteger(GL_SAMPLES));
        Gdx.app.exit();
    }
    private static void reset(){
        glDisable(GL_SCISSOR_TEST);glDisable(GL_STENCIL_TEST);glColorMask(true,true,true,true);glDepthMask(true);
        glPolygonMode(GL_FRONT_AND_BACK,GL_FILL);glActiveTexture(GL_TEXTURE0);
    }
    private static void presentationFailure(){
        WorldTarget broken=new WorldTarget();
        GameSettings active=new GameSettings().with(GameSettings.Key.AMBIENT_OCCLUSION,0).with(GameSettings.Key.FSR,2);
        try {
            check(broken.begin(active),"Late-failure target setup");
            int world=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
            var field=WorldTarget.class.getDeclaredField("easuFbo");field.setAccessible(true);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,field.getInt(broken));
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,0,0);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,world);glClearColor(.2f,.4f,.6f,1);glClear(GL_COLOR_BUFFER_BIT);
            broken.end();
            check(broken.failed(),"Incomplete EASU target latches fallback after world rendered");
            var pixel=BufferUtils.createByteBuffer(4);
            glReadPixels(Gdx.graphics.getBackBufferWidth()/2,Gdx.graphics.getBackBufferHeight()/2,1,1,GL_RGBA,GL_UNSIGNED_BYTE,pixel);
            check(Math.abs((pixel.get(0)&255)-51)<=2&&Math.abs((pixel.get(2)&255)-153)<=2,"Late failure presents existing resolved world");
            check(!broken.begin(active),"Next frame after presentation failure is native");
            check(glGetError()==GL_NO_ERROR,"Presentation failure leaves no GL errors");
        } catch(ReflectiveOperationException e){throw new AssertionError(e);}
        finally {broken.dispose();}
    }
    private static void setupFailure(){
        Files original=Gdx.files;
        WorldTarget broken=new WorldTarget();
        Gdx.files=(Files)java.lang.reflect.Proxy.newProxyInstance(Files.class.getClassLoader(),new Class<?>[]{Files.class},(proxy,method,args)->{
            if(method.getName().equals("internal")&&args[0].equals("shaders/fsr/rcas.glsl"))return new FileHandle("forced-rcas-error"){
                @Override public String readString(String charset){return "\n#error Deliberate FSR initialization failure\n";}
            };
            try{return method.invoke(original,args);}catch(java.lang.reflect.InvocationTargetException e){throw e.getCause();}
        });
        try {
            GameSettings active=new GameSettings().with(GameSettings.Key.AMBIENT_OCCLUSION,0).with(GameSettings.Key.FSR,2).with(GameSettings.Key.SCALE,50);
            check(!broken.begin(active)&&broken.failed(),"Bad second shader falls back before world render");
            check(glGetInteger(GL_READ_FRAMEBUFFER_BINDING)==0&&glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING)==0,"Setup failure restores FBOs");
            int[] vp=new int[4];glGetIntegerv(GL_VIEWPORT,vp);
            check(vp[2]==Gdx.graphics.getBackBufferWidth()&&vp[3]==Gdx.graphics.getBackBufferHeight(),"Same-frame fallback viewport is native");
            Gdx.files=original;
            check(!broken.begin(active),"Failure remains latched after source recovery");
        } finally {Gdx.files=original;broken.dispose();broken.dispose();}
    }
    @Override public void dispose(){target.dispose();}
    public static void main(String[] args){
        Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("FSR GPU verification");
        c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,4,3);
        c.setWindowedMode(641,359);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);
        c.setBackBufferConfig(8,8,8,8,24,8,Integer.getInteger("fsr.samples",4));
        new Lwjgl3Application(new FsrGpuChecks(),c);
    }
}
