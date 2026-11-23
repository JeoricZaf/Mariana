package com.mariana;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.mariana.model.*;
import com.mariana.ui.*;
import java.nio.file.Files;
import java.nio.file.Path;
import static com.mariana.MarianaGame.HomecomingView.*;

/** Campaign Day 1 ends with Tatay's farewell and the time skip, not the day summary, and lands on Day 2. */
public final class DayOneEndGpuChecks extends ApplicationAdapter {
    private MarianaGame game;
    private Path root;
    private int frame;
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
                new SettingsStore(root.resolve("settings.properties")),new GameSettings().with(GameSettings.Key.MSAA,0));
            game.create();call("newGame");call("beginDay");
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    @Override public void resize(int w,int h){if(game!=null)game.resize(w,h);}
    @Override public void render(){
        try{
            game.render();
            var session=(GameSession)get("session");
            var skip=(TimeSkip)get("timeSkip");
            if(frame==5){check(session.dayNumber()==1&&session.phase()==GameSession.Phase.PLAYING,"Campaign Day 1 is playing");call("finishDay");}
            if(frame==8){
                check(skip.active(),"Day 1 finish starts the time skip");
                check(get("homecoming")!=SUMMARY,"Day 1 skips the day summary");
            }
            if(frame==90)capture("farewell");
            if(frame>8&&!skip.active()){
                check(session.dayNumber()==2,"Time skip lands on Day 2, got "+session.dayNumber());
                check(GameSession.load(root.resolve("save.properties")).dayNumber()==2,"Save moved to Day 2");
                capture("day-2-start");
                System.out.println("PASS Day 1 farewell, time skip, Day 2 save");Gdx.app.exit();
            }
            if(frame>6000)throw new AssertionError("Time skip never finished");
            frame++;
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();c.setWindowedMode(1280,720);c.setInitialVisible(false);
        new Lwjgl3Application(new DayOneEndGpuChecks(),c);
    }
}
