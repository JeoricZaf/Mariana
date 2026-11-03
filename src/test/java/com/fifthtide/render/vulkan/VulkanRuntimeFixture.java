package com.fifthtide.render.vulkan;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.fifthtide.platform.*;
import com.fifthtide.model.*;
import java.nio.file.*;
import java.util.*;
import org.lwjgl.glfw.*;
import static org.lwjgl.glfw.GLFW.*;
import static com.fifthtide.model.GameSettings.Key.*;

/** Hidden real window/GPU/coordinator. Callbacks are injected, NOT claimed as physical OS input. */
public final class VulkanRuntimeFixture {
    private static final List<String> log=new ArrayList<>();
    private static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static Object field(Object owner,String name)throws Exception{var f=owner.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(owner);}
    private static void set(Object owner,String name,Object value)throws Exception{var f=owner.getClass().getDeclaredField(name);f.setAccessible(true);f.set(owner,value);}
    private static void key(VulkanGameHost h,int code,int action){var cb=glfwSetKeyCallback(h.context.window,null);glfwSetKeyCallback(h.context.window,cb);cb.invoke(h.context.window,code,0,action,0);}
    private static void button(VulkanGameHost h,int code,int action){var cb=glfwSetMouseButtonCallback(h.context.window,null);glfwSetMouseButtonCallback(h.context.window,cb);cb.invoke(h.context.window,code,action,0);}
    private static void cursor(VulkanGameHost h,double x,double y){var cb=glfwSetCursorPosCallback(h.context.window,null);glfwSetCursorPosCallback(h.context.window,cb);cb.invoke(h.context.window,x,y);}
    private static void scroll(VulkanGameHost h,double x,double y){var cb=glfwSetScrollCallback(h.context.window,null);glfwSetScrollCallback(h.context.window,cb);cb.invoke(h.context.window,x,y);}
    private static void tap(VulkanGameHost h,int code){key(h,code,GLFW_PRESS);h.frame();key(h,code,GLFW_RELEASE);h.frame();}
    private static void click(VulkanGameHost h,float x,float y){int w=h.graphics.getWidth(),height=h.graphics.getHeight();float scale=Math.min(w/1280f,height/720f);int vw=Math.round(1280*scale),vh=Math.round(720*scale);cursor(h,(w-vw)/2+x*vw/1280f,height-((height-vh)/2+y*vh/720f));button(h,GLFW_MOUSE_BUTTON_LEFT,GLFW_PRESS);h.frame();button(h,GLFW_MOUSE_BUTTON_LEFT,GLFW_RELEASE);h.frame();}
    private static void capture(VulkanGameHost h,Path out,String name)throws Exception{h.frame();h.platform.capture(out.resolve(name+".png"));log.add("captured="+name+" phase="+(field(h.game,"session")==null?"NONE":((GameSession)field(h.game,"session")).phase())+" size="+h.graphics.getWidth()+"x"+h.graphics.getHeight());}
    public static void verify(Path out)throws Exception {
        out=out.toAbsolutePath();Files.createDirectories(out);Path save=out.resolve("isolated/save.properties"),settings=out.resolve("isolated/settings.properties");SettingsStore store=new SettingsStore(settings);
        GameSettings desired=new GameSettings().with(MSAA,8).with(ANISOTROPY,16).withDisplay(new GameSettings.Display(false,960,540,0,0));store.save(desired);
        try(VulkanGameHost h=new VulkanGameHost(save,out,store,desired,960,540,false,true)){
            require(glfwGetCurrentContext()==0&&Gdx.gl==null&&Gdx.gl20==null&&Gdx.gl30==null&&Gdx.gl31==null&&Gdx.gl32==null,"OpenGL must not exist");
            require(glfwGetWindowAttrib(h.context.window,GLFW_CLIENT_API)==GLFW_NO_API&&glfwGetWindowAttrib(h.context.window,GLFW_VISIBLE)==GLFW_FALSE,"hidden NO_API window");
            try{Class.forName("org.lwjgl.opengl.GL");throw new AssertionError("OpenGL binding present on integration classpath");}catch(ClassNotFoundException expected){}
            log.add("device="+h.context.deviceName+" api="+h.context.apiVersion+" validation="+h.context.validationEnabled+" retirement="+h.renderer.presentationRetirement());
            var original=h.input.getInputProcessor();float[] wheel=new float[2];h.input.setInputProcessor(new InputAdapter(){public boolean scrolled(float x,float y){wheel[0]=x;wheel[1]=y;return true;}});
            key(h,GLFW_KEY_W,GLFW_PRESS);button(h,GLFW_MOUSE_BUTTON_RIGHT,GLFW_PRESS);scroll(h,2,-3);h.input.beginFrame();require(h.input.isKeyPressed(Input.Keys.W)&&h.input.isKeyJustPressed(Input.Keys.W),"key held + edge");require(h.input.isButtonPressed(Input.Buttons.RIGHT)&&h.input.isButtonJustPressed(Input.Buttons.RIGHT),"right button mapping");require(wheel[0]==-2&&wheel[1]==3,"GLFW wheel sign");
            key(h,GLFW_KEY_W,GLFW_REPEAT);h.input.beginFrame();require(h.input.isKeyPressed(Input.Keys.W)&&!h.input.isKeyJustPressed(Input.Keys.W),"repeat must not retrigger edge");
            key(h,GLFW_KEY_W,GLFW_RELEASE);button(h,GLFW_MOUSE_BUTTON_RIGHT,GLFW_RELEASE);h.input.beginFrame();require(!h.input.isKeyPressed(Input.Keys.W)&&!h.input.isButtonPressed(Input.Buttons.RIGHT),"release");
            require(GlfwGameInput.keyCode(GLFW_KEY_LEFT_SHIFT)==Input.Keys.SHIFT_LEFT&&GlfwGameInput.keyCode(GLFW_KEY_F11)==Input.Keys.F11&&GlfwGameInput.keyCode(GLFW_KEY_KP_4)==Input.Keys.NUMPAD_4,"non-ASCII mappings");
            h.input.setCursorCatched(true);require(glfwGetInputMode(h.context.window,GLFW_CURSOR)==GLFW_CURSOR_DISABLED,"real cursor disabled");h.input.setCursorCatched(false);require(glfwGetInputMode(h.context.window,GLFW_CURSOR)==GLFW_CURSOR_NORMAL,"real cursor restored");
            h.input.setInputProcessor(original);log.add("PASS callbacks: key held/edge/repeat/release, right button, wheel signs, cursor modes");
            VulkanHudCanvas swatches=new VulkanHudCanvas(h.renderer);var probe=new com.fifthtide.ui.GameHud(swatches);probe.resize(960,540);probe.begin();HudContractScene.draw(probe);probe.end();var swatchDraws=new ArrayList<VulkanRenderer.Draw>();swatches.appendDraws(swatchDraws);var swatchImage=h.renderer.render(swatchDraws,true);require(swatchImage!=null,"HUD swatch screenshot");javax.imageio.ImageIO.write(swatchImage,"PNG",out.resolve("hud-contract-vulkan.png").toFile());probe.dispose();
            h.frame();capture(h,out,"01-title");
            Object hud=field(h.game,"hud");tap(h,GLFW_KEY_TAB);require((int)field(hud,"focus")==1,"Tab focus");
            key(h,GLFW_KEY_LEFT_SHIFT,GLFW_PRESS);tap(h,GLFW_KEY_TAB);key(h,GLFW_KEY_LEFT_SHIFT,GLFW_RELEASE);h.frame();require((int)field(hud,"focus")==0,"Shift-Tab reverse focus");
            tap(h,GLFW_KEY_DOWN);tap(h,GLFW_KEY_UP);require((int)field(hud,"focus")==0,"arrow focus");
            int vsyncGeneration=h.renderer.generation;h.graphics.setVSync(false);require(h.renderer.generation>vsyncGeneration,"VSync off recreates native swapchain");h.frame();log.add("unthrottledPresentMode="+h.renderer.presentMode);h.graphics.setVSync(true);require(h.renderer.presentMode==2,"VSync FIFO active");h.frame();
            click(h,350,125);require((boolean)field(h.game,"credits"),"credits button");capture(h,out,"02-credits");tap(h,GLFW_KEY_ESCAPE);
            click(h,150,125);require((boolean)field(h.game,"help"),"options button");capture(h,out,"03-settings-display");
            for(int page=1;page<5;page++){click(h,200+214*page,585);capture(h,out,"settings-page-"+page);}
            tap(h,GLFW_KEY_ESCAPE);require(!(boolean)field(h.game,"help"),"settings cancel");
            click(h,210,190);require(((GameSession)field(h.game,"session")).phase()==GameSession.Phase.STORY,"new voyage through shared coordinator");capture(h,out,"04-story");
            click(h,300,110);require(((GameSession)field(h.game,"session")).phase()==GameSession.Phase.PLAYING,"begin day");require(h.input.isCursorCatched(),"game cursor capture");capture(h,out,"05-gameplay-hud");
            float z=(float)field(h.game,"playerZ");key(h,GLFW_KEY_W,GLFW_PRESS);for(int i=0;i<4;i++)h.frame();key(h,GLFW_KEY_W,GLFW_RELEASE);h.frame();require((float)field(h.game,"playerZ")!=z,"held movement feeds original coordinator");
            scroll(h,0,-1);h.frame();require(field(h.game,"equippedTool")==Tool.BUCKET,"scroll changes equipped tool");
            key(h,GLFW_KEY_W,GLFW_PRESS);button(h,GLFW_MOUSE_BUTTON_LEFT,GLFW_PRESS);h.input.beginFrame();var focus=glfwSetWindowFocusCallback(h.context.window,null);glfwSetWindowFocusCallback(h.context.window,focus);focus.invoke(h.context.window,false);h.frame();
            require((boolean)field(h.game,"paused")&&!h.input.isCursorCatched()&&!h.input.isKeyPressed(Input.Keys.W)&&!h.input.isButtonPressed(Input.Buttons.LEFT),"focus loss pauses coordinator and releases all held actions");
            capture(h,out,"06-pause");
            click(h,600,290);require((boolean)field(h.game,"help"),"pause settings");click(h,200,585);
            // Actual windowed trial/revert, then real 15-second scheduled timeout.
            SettingsEdit edit=(SettingsEdit)field(h.game,"settingsEdit");
            click(h,500,430);click(h,280,90);require(edit.trial()&&h.graphics.getWidth()!=960,"real display trial");capture(h,out,"07-display-trial");
            click(h,800,310);require(!edit.trial()&&h.graphics.getWidth()==960&&h.graphics.getHeight()==540,"explicit revert restores window");
            click(h,500,430);click(h,280,90);require(edit.trial(),"second trial");Thread.sleep(15_200);h.frame();require(!edit.trial()&&h.graphics.getWidth()==960,"scheduled real-time rollback");
            require(store.load().get(MSAA)==8&&store.load().get(ANISOTROPY)==16,"unsupported desired values must survive rollback");
            // Confirm persists only the real accepted display, preserving desired unsupported quality.
            click(h,500,430);click(h,280,90);require(edit.trial(),"third trial");click(h,400,310);require(!edit.trial(),"keep display");GameSettings stored=store.load();require(stored.display().width()==h.graphics.getWidth()&&stored.get(MSAA)==8&&stored.get(ANISOTROPY)==16,"confirmed real display and desired graphics stored");
            require(!Files.exists(settings.resolveSibling("settings.properties.trial")),"confirmation clears marker");
            capture(h,out,"08-settings-confirmed");
            int generation=h.renderer.generation;require(h.graphics.setWindowedMode(1100,800),"actual letterboxed resize");h.frame();h.frame();capture(h,out,"09-letterbox");require(h.renderer.generation>generation,"swapchain recreation");
            tap(h,GLFW_KEY_ESCAPE);require(!(boolean)field(h.game,"help"),"cancel returns pause");click(h,620,360);require(!(boolean)field(h.game,"paused"),"letterboxed pointer unprojection resumes");
            key(h,GLFW_KEY_ESCAPE,GLFW_PRESS);h.frame();key(h,GLFW_KEY_ESCAPE,GLFW_RELEASE);h.frame();
            log.add("PASS shared title/credits/settings5/story/play/pause navigation, movement and scroll");
            log.add("PASS display real trial/revert/15s timeout/keep, desired graphics retained, resize/letterbox pointer");
            // Cover every phase's original UI using existing model test drivers, never a second domain.
            var playDay=com.fifthtide.model.GameSessionTests.class.getDeclaredMethod("playDay",GameSession.class,boolean.class);playDay.setAccessible(true);
            GameSession campaign=new GameSession(72831);playDay.invoke(null,campaign,false);
            set(h.game,"session",campaign);set(h.game,"paused",false);set(h.game,"previousPhase",null);h.input.setCursorCatched(false);capture(h,out,"10-day-end");
            click(h,600,160);require(campaign.phase()==GameSession.Phase.SHOP,"settlement button uses model");capture(h,out,"11-shop");
            click(h,1000,110);require(campaign.phase()==GameSession.Phase.STORY&&campaign.dayNumber()==2,"next forecast button");
            for(int day=2;day<=5;day++){playDay.invoke(null,campaign,false);campaign.settle();if(day<5)campaign.beginNextDay();}
            require(campaign.phase()==GameSession.Phase.WON,"domain victory");capture(h,out,"12-won");
            click(h,600,160);require((boolean)field(h.game,"title"),"victory returns harbor");click(h,1080,90);require((boolean)field(h.game,"chooseStage"),"practice picker button");capture(h,out,"13-practice-picker");click(h,500,485);require(((GameSession)field(h.game,"session")).practiceMode(),"practice starts separately");
            GameSession failure=new GameSession(31);failure.startPracticeDay(3);failure.startDay();for(int tick=0;tick<10000&&failure.phase()==GameSession.Phase.PLAYING;tick++)failure.tick(.05f,0,.4f,false);
            require(failure.phase()==GameSession.Phase.FAILED,"domain fatal fixture");set(h.game,"session",failure);set(h.game,"previousPhase",null);capture(h,out,"14-failed");click(h,600,160);require(failure.phase()!=GameSession.Phase.FAILED,"retry button");
            log.add("PASS all phase screens via real model: dayEnd/settle/shop/nextDay/won/harbor/practice/failed/retry (not world gameplay certification)");
            // Exit during an unconfirmed display trial, leaving the confirmed file and recovery marker intact.
            tap(h,GLFW_KEY_F1);click(h,200,585);click(h,500,430);click(h,280,90);require(edit.trial(),"interrupted display trial staged");
            require(h.renderer.submittedFrames==h.renderer.presentedFrames,"all integrated frames presented");require(h.context.validationErrors==0,"validation error");
            log.add("frames="+h.renderer.presentedFrames+" generations="+h.renderer.generation+" uiFrames="+h.platform.canvas.frames+" peakUiQuads="+h.platform.canvas.peakQuads);
            log.add("noGL=true hidden=true callbackInjection=true physicalOSInputTest=false; world parity NOT certified");
        }finally{Files.write(out.resolve("integration-results.log"),log);for(String line:log)System.out.println(line);}
        SettingsStore recoveredStore=new SettingsStore(settings);GameSettings recovered=recoveredStore.load();require(recoveredStore.warning().contains("Interrupted display trial")&&!recovered.display().fullscreen()&&recovered.get(MSAA)==8,"startup recovers interrupted trial without losing desired graphics");
        try(VulkanGameHost second=new VulkanGameHost(save,out,recoveredStore,recovered.with(MASTER,0).with(MUTE,1),recovered.display().windowWidth(),recovered.display().windowHeight(),false,false)){
            second.frame();require(Gdx.gl==null&&glfwGetCurrentContext()==0,"second native lifecycle still no GL");
            Object director=field(second.game,"audio");int sounds=((Map<?,?>)field(director,"sounds")).size();log.add("secondLifecycle=true audioBackend="+(Gdx.audio==null?"unavailable":Gdx.audio.getClass().getSimpleName())+" loadedSounds="+sounds+" gain=0");
            if(Gdx.audio!=null){var noDevice=Gdx.audio.getClass().getDeclaredField("noDevice");noDevice.setAccessible(true);log.add("audioDeviceAvailable="+!noDevice.getBoolean(Gdx.audio));if(!noDevice.getBoolean(Gdx.audio))require(sounds==9,"original normal audio assets loaded");}
            require(second.renderer.presentedFrames>0,"second lifecycle presents");
        }
        log.add("PASS interrupted-trial recovery and second complete native lifecycle");Files.write(out.resolve("integration-results.log"),log);
    }
}
