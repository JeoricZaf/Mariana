package com.mariana;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.mariana.model.*;
import com.mariana.ui.EndlessMenu;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

/** Renders the Endless menu with Best runs and Today's sea, the Best runs page and a ranked recap. Run by hand. */
public final class BestRunsGpuChecks extends ApplicationAdapter {
    private MarianaGame game;
    private Path root;
    private int frame;
    private boolean busy;
    private Object get(String name) throws Exception {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);return f.get(game);}
    private void set(String name,Object value) throws Exception {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);f.set(game,value);}
    private void setMenu(String name,Object value) throws Exception {
        var f=EndlessMenu.class.getDeclaredField(name);f.setAccessible(true);f.set(get("endlessMenu"),value);
    }
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private void capture(String name) {
        var pixels=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try{PixmapIO.writePNG(Gdx.files.absolute(root.resolve(name+".png").toString()),pixels,-1,true);}finally{pixels.dispose();}
    }
    private void renderKey(int key) {
        Input original=Gdx.input;
        Gdx.input=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class[]{Input.class},(p,m,a)->switch(m.getName()){
            case "isKeyJustPressed","isKeyPressed" -> (int)a[0]==key;
            case "isButtonJustPressed","isButtonPressed" -> false;
            default -> m.invoke(original,a);
        });
        try{game.render();}finally{Gdx.input=original;}
    }
    @Override public void create(){
        try{
            root=Files.createTempDirectory(Files.createDirectories(Path.of("build/verification/best-runs")),"run-");
            System.out.println("BEST_RUNS_CAPTURES "+root.toAbsolutePath());
            LocalDate today=LocalDate.now();
            BestRuns seeded=new BestRuns();
            for(int i=0;i<12;i++)seeded.record(new BestRuns.Run(EndlessDifficulty.MEDIUM,today.minusDays(i),null,1+i%5,300+i*97,8+i*3));
            seeded.record(new BestRuns.Run(EndlessDifficulty.HARD,today,null,2,640,14));
            seeded.record(new BestRuns.Run(EndlessDifficulty.MEDIUM,today,today,3,1180,31));
            seeded.save(root.resolve("best-runs.properties"));
            game=new MarianaGame(root.resolve("save.properties"),root,false,true,false,null,
                new SettingsStore(root.resolve("settings.properties")),new GameSettings().with(GameSettings.Key.MSAA,0));
            game.create();
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    @Override public void resize(int w,int h){if(game!=null)game.resize(w,h);}
    @Override public void render(){
        if(busy)return;busy=true;
        try{
            switch(frame){
                case 1 -> set("chooseEndless",true);
                case 5 -> setMenu("todaysSea",true);
                case 9 -> setMenu("todaysSea",false);
                case 10 -> setMenu("showingBestRuns",true);
                case 14 -> {
                    check(!((EndlessMenu)get("endlessMenu")).showingBestRuns()&&(boolean)get("chooseEndless"),"Esc on Best runs returns to the difficulty choice");
                    var method=MarianaGame.class.getDeclaredMethod("startEndless",EndlessDifficulty.class,boolean.class);method.setAccessible(true);
                    method.invoke(game,EndlessDifficulty.MEDIUM,true);
                    var session=(GameSession)get("session");
                    check(session.todaysSea()!=null&&session.todaysSea().equals(LocalDate.now()),"Today's sea starts from the menu");
                    check(session.endEndlessRun(),"The run ends");
                    set("endlessDayCardRemaining",0f);
                }
            }
            if(frame==13)renderKey(Input.Keys.ESCAPE);else game.render();
            switch(frame){
                case 3 -> capture("endless-menu-any-sea");
                case 7 -> capture("endless-menu-todays-sea");
                case 12 -> {check(((EndlessMenu)get("endlessMenu")).showingBestRuns(),"The Best runs page opens");capture("best-runs-medium");}
                case 17 -> {
                    check((int)get("runPlace")==2,"An empty run on Today's sea ranks 2nd behind the seeded run");
                    BestRuns saved=BestRuns.load(root.resolve("best-runs.properties"));
                    check(saved.top(EndlessDifficulty.MEDIUM,LocalDate.now()).size()==2,"The finished run is saved to Best runs");
                    check(!Files.exists(root.resolve("save.properties")),"Endless never writes the campaign Checkpoint");
                    capture("recap-ranked");
                }
            }
            check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"No GPU error");
            if(frame++==18){System.out.println("PASS best runs captures");Gdx.app.exit();}
        }catch(Exception e){throw new IllegalStateException(e);}finally{busy=false;}
    }
    @Override public void dispose(){if(game!=null)game.dispose();}
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();c.setWindowedMode(1280,720);c.setInitialVisible(false);
        c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);c.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new BestRunsGpuChecks(),c);
    }
}
