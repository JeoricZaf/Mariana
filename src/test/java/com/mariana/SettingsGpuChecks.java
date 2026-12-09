package com.mariana;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.mariana.model.*;
import com.mariana.ui.SettingsMenu;
import java.nio.file.*;
import static com.mariana.model.GameSettings.Key.*;

/** Hidden-window integration through the actual menu transaction/apply path; no personal profile. */
public final class SettingsGpuChecks extends ApplicationAdapter {
    private MarianaGame game;
    private SettingsStore store;
    private int frame;
    private boolean rendering;
    private Input actualInput,proxyInput;
    private int inputKey=-1;
    private Vector2 click;

    private final Path root=Path.of(System.getProperty("settings.output","build/verification/2026-11-02-settings/integration"));
    private Object field(String name) throws Exception {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);return f.get(game);}
    private void call(String name) throws Exception {var m=MarianaGame.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(game);}
    private SettingsEdit edit() throws Exception{return (SettingsEdit)field("settingsEdit");}
    private Vector2 screenPoint(float x,float y) throws Exception {
        Object hud=field("hud");
        var viewport=hud.getClass().getDeclaredField("viewport");viewport.setAccessible(true);
        var screen=((Viewport)viewport.get(hud)).project(new Vector2(x,y));
        return screen.set(screen.x,Gdx.graphics.getHeight()-screen.y);
    }
    private static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
    @Override public void create(){
        try{java.nio.file.Files.createDirectories(root);store=new SettingsStore(root.resolve("settings.properties"));store.save(new GameSettings());game=new MarianaGame(root.resolve("save.properties"),root,false,true,false,null,store,store.load());game.create();game.resize(1280,720);call("openSettings");
            var runtime=(SettingsRuntime)field("settingsRuntime");
            check(runtime.monitorLabel(0).startsWith("1 of "+runtime.monitors().size()+": "),"Monitor selection shows its position");
            for(int code=1;code<256;code++)if(GameSettings.bindable(code)&&Input.Keys.toString(code)==null){
                check(runtime.normalize(new GameSettings().bind(GameSettings.Action.FORWARD,code)).binding(GameSettings.Action.FORWARD)==Input.Keys.W,"Unsupported stored key restores usable defaults");break;
            }
            actualInput=Gdx.input;proxyInput=(Input)java.lang.reflect.Proxy.newProxyInstance(Input.class.getClassLoader(),new Class[]{Input.class},(proxy,method,args)->{
                if(method.getName().equals("isKeyJustPressed"))return (int)args[0]==inputKey;
                if(click!=null){if(method.getName().equals("getX"))return Math.round(click.x);if(method.getName().equals("getY"))return Math.round(click.y);if(method.getName().equals("isButtonJustPressed"))return (int)args[0]==Input.Buttons.LEFT;}
                try{return method.invoke(actualInput,args);}catch(java.lang.reflect.InvocationTargetException e){throw e.getCause();}
            });
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    @Override public void render(){
        if(rendering){game.render();return;}rendering=true;
        try{
            var edit=edit();
            if(frame<3){edit.draft(new GameSettings().preset(frame).with(FOV,frame==0?60:100));call("applySettings");check(edit.confirmed().equals(store.load()),"Apply persisted all values");}
            if(frame==3){edit.draft(edit.confirmed().with(GameSettings.Key.MASTER,20).with(AMBIENT_OCCLUSION,0));call("closeSettings");check(((GameSettings)field("preferences")).get(GameSettings.Key.MASTER)==100&&((GameSettings)field("preferences")).get(AMBIENT_OCCLUSION)==2,"Cancel restored audio and AO draft");call("openSettings");}
            if(frame==4){var d=edit.confirmed().display();edit.draft(edit.confirmed().withDisplay(new GameSettings.Display(false,960,540,d.monitor(),0)));call("applySettings");check(edit.trial(),"Resolution enters confirmation");check(store.load().display().width()==1440,"Trial does not persist display");}
            if(frame==5){call("revertSettings");check(!edit.trial()&&Gdx.graphics.getWidth()==1440,"Revert restores confirmed dimensions");}
            if(frame==6){edit.draft(edit.confirmed().withDisplay(new GameSettings.Display(false,1024,768,0,0)));call("applySettings");call("keepSettings");check(store.load().display().width()==1024,"Keep confirms and persists dimensions");}
            if(frame==7){edit.reset();call("applySettings");if(edit.trial())call("keepSettings");check(store.load().equals(new GameSettings()),"Reset applies coherent defaults");}
            if(frame>=8&&frame<13||frame>=14&&frame<19){var menu=(SettingsMenu)field("settingsMenu");var page=SettingsMenu.class.getDeclaredField("page");page.setAccessible(true);page.setInt(menu,frame>=14?frame-14:frame-8);}
            if(frame==13){edit.draft(edit.confirmed().with(UI_SCALE,120).withDisplay(new GameSettings.Display(false,960,540,0,0)));call("applySettings");call("keepSettings");}
            if(frame==19){edit.draft(edit.confirmed().with(FSR,2).withDisplay(new GameSettings.Display(false,1024,768,0,0)));call("applySettings");call("keepSettings");check(store.load().get(FSR)==2,"FSR selection persisted with 4:3 display");}
            if(frame==20){var practice=MarianaGame.class.getDeclaredMethod("startPractice",int.class);practice.setAccessible(true);practice.invoke(game,5);((GameSession)field("session")).startDay();}
            inputKey=-1;
            if(frame==21){call("closeSettings");inputKey=Input.Keys.F11;}
            if(frame==22)inputKey=Input.Keys.ESCAPE;
            if(frame==23){call("closeSettings");inputKey=Input.Keys.F11;}
            if(frame==25)call("closeSettings");
            if(frame==26)inputKey=Input.Keys.V;
            if(frame==27)inputKey=Input.Keys.F1;
            if(frame==28)inputKey=Input.Keys.DOWN;
            if(frame==29)inputKey=Input.Keys.ENTER;
            if(frame==30){var menu=(SettingsMenu)field("settingsMenu");var capture=SettingsMenu.class.getDeclaredField("capturing");capture.setAccessible(true);capture.set(menu,GameSettings.Action.USE);check(menu.key(Input.Keys.Z),"Binding event consumed");}
            if(frame==31)call("applySettings");
            if(frame==32){var menu=(SettingsMenu)field("settingsMenu");var capture=SettingsMenu.class.getDeclaredField("capturing");capture.setAccessible(true);capture.set(menu,GameSettings.Action.FORWARD);menu.key(Input.Keys.ESCAPE);inputKey=Input.Keys.ESCAPE;}
            if(frame==33){
                var storeField=MarianaGame.class.getDeclaredField("settingsStore");storeField.setAccessible(true);storeField.set(game,new SettingsStore(root.resolve("settings.properties/child")));
                edit.draft(edit.confirmed().with(MASTER,20));call("applySettings");
                var menu=field("settingsMenu");var message=SettingsMenu.class.getDeclaredField("message");message.setAccessible(true);check(message.get(menu).toString().contains("Could not"),"Save failure visible");
                check(edit.confirmed().get(MASTER)==100,"Save failure did not confirm draft");storeField.set(game,store);call("closeSettings");
            }
            if(frame==34){var practice=MarianaGame.class.getDeclaredMethod("startPractice",int.class);practice.setAccessible(true);practice.invoke(game,5);((GameSession)field("session")).startDay();}
            if(frame==35)inputKey=Input.Keys.ESCAPE;
            if(frame==37)call("closeSettings");
            if(frame==39){call("openSettings");edit.draft(edit.confirmed().with(FSR,4).withDisplay(new GameSettings.Display(false,960,540,0,0)));}
            if(frame==41){call("revertSettings");edit.draft(edit.confirmed().with(FSR,4));call("applySettings");check(store.load().get(FSR)==4,"FSR Performance applied and persisted");}
            if(frame==43){
                edit.draft(edit.confirmed().with(FSR,2).with(TOGGLE_WORK,1));call("applySettings");check(store.load().get(FSR)==2,"FSR Quality applied before gameplay action");call("closeSettings");
                var attempt=new GameSession(31);attempt.startPracticeDay(5);attempt.startDay();attempt.tick(6,.35f,.4f,true);
                // Bailing only counts while water actually leaves the hull.
                var addWater=com.mariana.model.Boat.class.getDeclaredMethod("addWater",float.class);addWater.setAccessible(true);addWater.invoke(attempt.boat(),40f);
                for(String name:new String[]{"session","paused","playerX","playerZ","equippedTool"}){var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);switch(name){case "session"->f.set(game,attempt);case "paused"->f.setBoolean(game,false);case "playerX"->f.setFloat(game,.35f);case "playerZ"->f.setFloat(game,.4f);case "equippedTool"->f.set(game,Tool.BUCKET);}}
            }
            if(frame==44||frame==46)inputKey=Input.Keys.Z;
            if(frame==47){call("openSettings");edit.draft(edit.confirmed().with(FSR,0).with(AMBIENT_OCCLUSION,1));call("applySettings");check(store.load().get(FSR)==0&&store.load().get(AMBIENT_OCCLUSION)==1&&!edit.trial(),"FSR Off and AO Low persisted without display trial");call("closeSettings");}
            click=switch(frame){case 36->screenPoint(180,295);case 40->screenPoint(220,95);default->null;};
            Gdx.input=proxyInput;game.render();Gdx.input=actualInput;
            if(frame==20||frame==21||frame==23||frame==34||frame==43||frame==47){
                var hud=field("hud");var vf=hud.getClass().getDeclaredField("viewport");vf.setAccessible(true);var vp=(com.badlogic.gdx.utils.viewport.Viewport)vf.get(hud);
                int[] actual=new int[4];org.lwjgl.opengl.GL11.glGetIntegerv(org.lwjgl.opengl.GL11.GL_VIEWPORT,actual);
                check(actual[0]==com.badlogic.gdx.graphics.glutils.HdpiUtils.toBackBufferX(vp.getScreenX())&&actual[1]==com.badlogic.gdx.graphics.glutils.HdpiUtils.toBackBufferY(vp.getScreenY())&&actual[2]==com.badlogic.gdx.graphics.glutils.HdpiUtils.toBackBufferX(vp.getScreenWidth())&&actual[3]==com.badlogic.gdx.graphics.glutils.HdpiUtils.toBackBufferY(vp.getScreenHeight()),"HUD viewport uses native display dimensions at frame "+frame);
            }
            if(frame==40)check(edit.trial(),"Display Apply from active HUD survives synchronous render callback");
            if(frame==44||frame==45)check((boolean)field("bailing"),"Work toggle continues after physical release");
            if(frame==46)check(!(boolean)field("bailing"),"Second press stops work toggle");
            if(frame==35)check((boolean)field("paused"),"Pause shortcut works with bindings");
            if(frame==36)check((boolean)field("help")&&(boolean)field("paused"),"Settings accessible while paused");
            if(frame==37)check(!(boolean)field("help")&&(boolean)field("paused"),"Back returns to pause");
            if(frame==21||frame==23){var menu=field("settingsMenu");var message=SettingsMenu.class.getDeclaredField("message");message.setAccessible(true);check(edit.trial()&&Gdx.graphics.isFullscreen(),"Fullscreen frame="+frame+" trial: "+edit.trial()+" fullscreen="+Gdx.graphics.isFullscreen()+" message="+message.get(menu));if(frame==23){var deadline=SettingsEdit.class.getDeclaredField("deadline");deadline.setAccessible(true);deadline.setLong(edit,System.nanoTime()-1);}}
            if(frame==22||frame==24)check(!edit.trial()&&!Gdx.graphics.isFullscreen(),"Escape/timeout restores windowed mode");
            if(frame==26)check(store.load().on(STEADY),"Steady shortcut persisted");
            if(frame==27)check((boolean)field("help")&&edit.draft().on(STEADY),"Shortcut/menu synchronization");
            if(frame==29){var menu=(SettingsMenu)field("settingsMenu");var page=SettingsMenu.class.getDeclaredField("page");page.setAccessible(true);check(page.getInt(menu)==1,"Keyboard navigation activates Graphics tab");}
            if(frame==31)check(store.load().binding(GameSettings.Action.USE)==Input.Keys.Z,"Rebound action persisted through menu apply");
            if(frame==32)check((boolean)field("help"),"Cancelling binding does not close menu");
            int error=org.lwjgl.opengl.GL11.glGetError();check(error==0,"GL error "+error+" frame "+frame);
            if(frame>=8&&frame<13||frame>=14&&frame<19){Pixmap image=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());PixmapIO.writePNG(Gdx.files.absolute(root.resolve("menu-"+frame+".png").toAbsolutePath().toString()),image,-1,true);image.dispose();}
            if(++frame==48){System.out.println("PASS settings apply/cancel/reset, resolution/fullscreen keep/revert/timeout, shortcuts, keyboard navigation, rebinding, quality/FOV extremes menu display-apply reentry, held/toggle work, and ten menu captures");Gdx.app.exit();}
        }catch(Exception e){throw new IllegalStateException(e);}finally{rendering=false;}
    }
    @Override public void resize(int w,int h){if(game!=null)game.resize(w,h);}
    @Override public void dispose(){if(game!=null)game.dispose();if(actualInput!=null)Gdx.input=actualInput;}
    public static void main(String[] args){var c=new Lwjgl3ApplicationConfiguration();c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,4,3);c.setWindowedMode(1280,720);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);c.setBackBufferConfig(8,8,8,8,24,8,Integer.getInteger("settings.samples",4));new Lwjgl3Application(new SettingsGpuChecks(),c);}
}
