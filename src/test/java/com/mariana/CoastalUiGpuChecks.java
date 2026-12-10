package com.mariana;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.mariana.model.*;
import java.lang.reflect.*;
import java.nio.file.Files;
import java.nio.file.Path;

/** Actual rendered screens plus modal pause/cursor checks, using only disposable saves. */
public final class CoastalUiGpuChecks extends ApplicationAdapter {
    private MarianaGame game;
    private Path root;
    private int frame;
    private boolean busy;
    private float remaining;
    private Object get(String name) throws Exception {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);return f.get(game);}
    private void set(String name,Object value) throws Exception {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);f.set(game,value);}
    private void call(String name) throws Exception {var m=MarianaGame.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(game);}
    private void dayTwoMorningCard() throws Exception {
        var start=MarianaGame.class.getDeclaredMethod("startStoryDay",int.class);
        start.setAccessible(true);start.invoke(game,2);set("firstMorningCard",8f);
    }
    private void capture(String name) {
        Pixmap pixels=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try {PixmapIO.writePNG(Gdx.files.absolute(root.resolve(name+".png").toString()),pixels,-1,true);}finally{pixels.dispose();}
    }
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    /** Pause rail "Skip morning" item (x 54..366, y 358..398 in 1280x720 HUD units, Y up). */
    private static final float SKIP_RAIL_X=210,SKIP_RAIL_Y=378;
    // A captured cursor can have coordinates over the bottom-right Finish Day button.
    private void renderInput(int key,boolean freshPress,boolean click){renderInput(key,freshPress,click,1152,45);}
    /** Renders one frame with a faked key/click and the cursor at HUD point (hudX, hudY); the window keeps 16:9. */
    private void renderInput(int key,boolean freshPress,boolean click,float hudX,float hudY) {
        Input original=Gdx.input;
        int mouseX=Math.round(Gdx.graphics.getWidth()*hudX/1280f);
        int mouseY=Math.round(Gdx.graphics.getHeight()*(1-hudY/720f));
        Gdx.input=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class[]{Input.class},(p,m,a)->switch(m.getName()) {
            case "isKeyPressed" -> (int)a[0]==key;
            case "isKeyJustPressed" -> freshPress&&(int)a[0]==key;
            case "isButtonPressed","isButtonJustPressed" -> click&&(int)a[0]==Input.Buttons.LEFT;
            case "getX" -> mouseX;
            case "getY" -> mouseY;
            default -> m.invoke(original,a);
        });
        try{game.render();}finally{Gdx.input=original;}
    }
    @Override public void create() {
        try {
            root=Files.createTempDirectory(Files.createDirectories(Path.of("build/verification/coastal-ui")),"run-");
            System.out.println("UI_CAPTURES "+root.toAbsolutePath());
            game=new MarianaGame(root.resolve("save.properties"),root,false,true,false,null,
                new com.mariana.model.SettingsStore(root.resolve("settings.properties")),
                new com.mariana.model.GameSettings().with(com.mariana.model.GameSettings.Key.MSAA,0));game.create();
        } catch(Exception e){throw new IllegalStateException(e);}
    }
    @Override public void resize(int w,int h){if(game!=null)game.resize(w,h);}
    @Override public void render() {
        if(busy)return;busy=true;
        try {
            if(frame==1){call("newGame");call("beginDay");}
            GameSession session=(GameSession)get("session");
            if(frame==2){
                var record=CatchLog.class.getDeclaredMethod("record",Fish.Species.class,int.class);record.setAccessible(true);
                for(var species:Fish.Species.active())record.invoke(session.catchLog(),species,1);
                call("observeSession");
                call("openCatchLog");remaining=session.timeRemaining();
            }
            if(frame==4) {
                check(session.timeRemaining()==remaining,"Notebook pauses live simulation");
                call("closeCatchLog");check(!(boolean)get("paused"),"Direct notebook close restores prior pause state");
                set("paused",true);call("openCatchLog");call("closeCatchLog");
                check((boolean)get("paused"),"Notebook opened from pause returns to pause");
                call("openSettings");
            }
            if(frame==5){call("closeSettings");set("paused",true);}
            if(frame==6){set("paused",false);set("toolHudTime",0f);}
            if(frame==7){Gdx.graphics.setWindowedMode(960,540);((com.mariana.ui.GameHud)get("hud")).textScale(1.2f);call("openCatchLog");}
            if(frame==8) {
                Input original=Gdx.input;
                Gdx.input=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class[]{Input.class},(p,m,a)->{
                    if(m.getName().equals("isKeyJustPressed"))return (int)a[0]==Input.Keys.ESCAPE;
                    return m.invoke(original,a);
                });
                try{call("globalInput");}finally{Gdx.input=original;}
                check(!(boolean)get("catchLogOpen"),"Escape closes notebook");
                check(!(boolean)get("paused"),"Escape restores gameplay");
                call("openSettings");
            }
            if(frame==9){call("closeSettings");call("openCatchLog");}
            if(frame>=9&&frame<=14) {
                Object menu=get("catchLogMenu");var selected=menu.getClass().getDeclaredField("selected");selected.setAccessible(true);
                selected.set(menu,Fish.Species.active().get(frame-9));
            }
            if(frame==15) {
                Object menu=get("catchLogMenu");var sources=menu.getClass().getDeclaredField("sources");sources.setAccessible(true);sources.set(menu,true);
            }
            if(frame==16){call("closeCatchLog");call("newGame");call("openCatchLog");}
            if(frame>=8)((com.mariana.ui.GameHud)get("hud")).textScale(1.2f);
            if(frame==17){
                call("closeCatchLog");call("beginDay");session=(GameSession)get("session");
                check((boolean)get("cursorCaptured"),"Fishing captures the cursor");
                check(session.beginCast(BoatDeck.SPAWN_X,BoatDeck.SPAWN_Z,true),"Start fishing before pressing D");
            }
            if(frame==20)session.cancelFishing();
            if(frame==22||frame==23){dayTwoMorningCard();session=(GameSession)get("session");}
            if(frame==23)renderInput(Input.Keys.ESCAPE,true,false,SKIP_RAIL_X,SKIP_RAIL_Y);
            if(frame>=17&&frame<=19)renderInput(Input.Keys.D,frame==17,frame==19);
            else if(frame==20||frame==21)renderInput(Input.Keys.M,true,false);
            else if(frame==22||frame==23)renderInput(-1,false,true,SKIP_RAIL_X,SKIP_RAIL_Y);
            else game.render();
            if(frame>=17&&frame<=18)check(session.phase()==GameSession.Phase.PLAYING,"Holding D keeps the day active");
            if(frame==19)check(session.phase()==GameSession.Phase.PLAYING,"Captured fishing click cannot activate Finish Day");
            if(frame==20) {
                check(session.phase()==GameSession.Phase.PLAYING,"M leaves an unfinished Story day active");
                var land=GameSession.class.getDeclaredMethod("landCatch",Fish.class);land.setAccessible(true);
                while(!session.provisionCovered())land.invoke(session,new Fish(9000+session.catchCount(),Fish.Species.SARDINE));
            }
            if(frame==21)check(session.phase()==GameSession.Phase.SHOP,"M settles the day once the goal is met");
            if(frame==22)check(session.morning()!=null&&get("fadeAction")==null,"Unpaused Morning card has no visible Skip button");
            if(frame==23)check(session.morning()==null&&get("fadeAction")!=null,"Clicking Skip morning in the pause rail begins the fade to the bangka");
            switch(frame) {
                case 0 -> capture("title");case 1 -> capture("hud");case 2 -> capture("catch-log");
                case 4 -> capture("settings");case 5 -> capture("pause");case 6 -> capture("discovery");
                case 7 -> capture("catch-log-small-large-text");case 8 -> capture("settings-small-large-text");
            }
            if(frame==5) {
                var hud=(com.mariana.ui.GameHud)get("hud");hud.resetFocus();hud.keyboard(true);
                Input original=Gdx.input;
                Gdx.input=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class[]{Input.class},(p,m,a)->{
                    if(m.getName().equals("isKeyJustPressed"))return (int)a[0]==Input.Keys.ENTER;
                    return m.invoke(original,a);
                });
                try{hud.begin();call("drawPause");hud.end();}finally{Gdx.input=original;}
                check(!(boolean)get("paused")&&session.phase()==GameSession.Phase.PLAYING,"Enter resumes rather than finishing the day");
            }
            if(frame>=9&&frame<=14)capture("large-text-"+Fish.Species.active().get(frame-9).name().toLowerCase());
            if(frame==15)capture("sources");
            if(frame==16)capture("undiscovered");
            if(frame++==23){System.out.println("PASS coastal UI modal ownership, Morning Skip, fishing input, and rendering");Gdx.app.exit();}
        } catch(Exception e){throw new IllegalStateException(e);}finally{busy=false;}
    }
    @Override public void dispose(){if(game!=null)game.dispose();}
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();c.setWindowedMode(1280,720);c.setInitialVisible(false);
        c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);c.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new CoastalUiGpuChecks(),c);
    }
}
