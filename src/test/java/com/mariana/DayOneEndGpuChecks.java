package com.mariana;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.mariana.debug.DebugController;
import com.mariana.model.*;
import com.mariana.ui.*;
import java.nio.file.Files;
import java.nio.file.Path;
import static com.mariana.MarianaGame.HomecomingView.*;

/** Campaign Day 1 rides home with Papa, plays the family home, then advances to Day 2. */
public final class DayOneEndGpuChecks extends ApplicationAdapter {
    private MarianaGame game;
    private Path root;
    private int frame, homeFrame=-1;
    private boolean wentHome;
    private DebugController clock;
    private Object get(String name) throws Exception {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);return f.get(game);}
    private void call(String name) throws Exception {var m=MarianaGame.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(game);}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private void capture(String name) {
        var pixels=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try{PixmapIO.writePNG(Gdx.files.absolute(root.resolve(name+".png").toString()),pixels,-1,true);}finally{pixels.dispose();}
    }
    @Override public void create(){
        try{
            root=Files.createTempDirectory(Files.createDirectories(Path.of("build/verification/day-one-end")),"run-");
            System.out.println("DAY_ONE_CAPTURES "+root.toAbsolutePath());
            game=new MarianaGame(root.resolve("save.properties"),root,false,true,false,null,
                new SettingsStore(root.resolve("settings.properties")),new GameSettings().preset(0)).cheats(true);
            game.create();call("newGame");call("beginDay");
            clock=(DebugController)get("debugController");
            clock.clock().setFrozen(true);
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    @Override public void resize(int w,int h){if(game!=null)game.resize(w,h);}
    @Override public void render(){
        try{
            clock.clock().requestSteps(1);
            game.render();
            var session=(GameSession)get("session");
            var skip=(TimeSkip)get("timeSkip");
            var augustin=(AugustinVoice)get("augustin");
            check(!augustin.moment().equals("day_end")&&!augustin.act().equals("shoulder"),"Day 1 never plays the farewell");
            if(frame==450){
                check(session.dayNumber()==1&&session.phase()==GameSession.Phase.PLAYING,"Campaign Day 1 is playing");
                capture("day-1-fishing-end");session.finishDay(); /* setup shortcut past the Story catch goal, as skip fishing */
            }
            if(frame==451)check(get("homecoming")==CINEMATIC&&!skip.active(),"Day 1 finish rides home without a summary");
            if(frame==900)capture("day-1-boat-home");
            if(!wentHome&&get("homecoming")==VILLAGE&&session.ashore().walkingHome()
                &&get("fadeAction")==null&&(float)get("ashoreReveal")==0) {
                // AshoreFlowGpuChecks exercises the walk. This check resumes at the front door.
                var position=MarianaGame.class.getDeclaredField("villagePosition");
                position.setAccessible(true);
                position.set(game,AshoreDirector.toWorld(HousePlan.ENTRY_X,HousePlan.PORCH_Z));
                call("interactAshore");
                check(get("fadeAction")!=null,"The front door leads to the home scenes");
                wentHome=true;
            }
            if(homeFrame<0&&get("homecoming")==ASHORE_FILM){
                homeFrame=frame;
                check(session.story().sceneId().equals("arrive-home"),"Carlo and Papa arrive home");
            }
            if(homeFrame>0&&frame==homeFrame+90)capture("day-1-home-arrival");
            if(frame>451&&session.dayNumber()==2&&!skip.active()){
                check(homeFrame>0,"Day 1 played the home scenes");
                check(session.dayNumber()==2,"Time skip lands on Day 2, got "+session.dayNumber());
                check(GameSession.load(root.resolve("save.properties")).dayNumber()==2,"Save moved to Day 2");
                capture("day-2-start");
                System.out.println("PASS Day 1 home arrival, time skip, Day 2 save");Gdx.app.exit();
            }
            if(frame>9000)throw new AssertionError("Time skip never finished");
            frame++;
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();c.setWindowedMode(1280,720);c.setInitialVisible(false);
        c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);
        new Lwjgl3Application(new DayOneEndGpuChecks(),c);
    }
}
