package com.mariana;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.mariana.model.*;
import com.mariana.ui.*;
import com.mariana.render.SceneState;
import com.mariana.render.WorldRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import java.lang.reflect.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import static com.mariana.MarianaGame.HomecomingView.*;

/** Real transitions, input edges, saves and pixels, using a disposable campaign. */
public final class DaySummaryGpuChecks extends ApplicationAdapter {
    private MarianaGame game;
    private GameSession campaign;
    private Path root;
    private int frame, balance;
    private boolean busy;
    private Object get(String name) throws Exception {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);return f.get(game);}
    private void set(String name,Object value) throws Exception {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);f.set(game,value);}
    private void call(String name) throws Exception {var m=MarianaGame.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(game);}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private DaySummary tally() throws Exception {return (DaySummary)get("daySummary");}
    private void verifyCamera(boolean deck) throws Exception {
        SceneState scene=(SceneState)get("scene");
        check(scene.deckCamera==deck,"Only the tally retains the deck camera");
        var source=(PerspectiveCamera)get("camera");
        var renderer=(WorldRenderer)get("world");
        var cameraField=WorldRenderer.class.getDeclaredField("renderCamera");cameraField.setAccessible(true);
        var poseField=WorldRenderer.class.getDeclaredField("boatTransform");poseField.setAccessible(true);
        var rendered=(PerspectiveCamera)cameraField.get(renderer);
        var pose=(Matrix4)poseField.get(renderer);
        Vector3 expectedEye=new Vector3(source.position),expectedView=new Vector3(source.direction);
        if(deck) {
            check(scene.cinematic&&!scene.rodVisible,"Tally keeps tools hidden while its camera follows the hull");
            if(scene.steadyCamera)expectedEye.set(source.position.x,BoatDeck.FLOOR_Y,source.position.z).mul(pose)
                .add(0,source.position.y-BoatDeck.FLOOR_Y,0);
            else expectedEye.mul(pose);
            if(!scene.steadyCamera)expectedView.rot(pose).nor();
        }
        check(rendered.position.epsilonEquals(expectedEye,.0001f),"Tally eye and boat share heave, roll and flood draft");
        check(rendered.direction.epsilonEquals(expectedView,.0001f),"Tally view follows the same boat pose as its eye");
    }
    private void capture(String name) {
        var pixels=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try{PixmapIO.writePNG(Gdx.files.absolute(root.resolve(name+".png").toString()),pixels,-1,true);}finally{pixels.dispose();}
    }
    @Override public void create(){
        try{
            root=Files.createTempDirectory(Files.createDirectories(Path.of("build/verification/day-summary")),"run-");
            System.out.println("SUMMARY_CAPTURES "+root.toAbsolutePath());
            game=new MarianaGame(root.resolve("save.properties"),root,false,true,false,null,
                new SettingsStore(root.resolve("settings.properties")),new GameSettings().with(GameSettings.Key.MSAA,0));
            game.create();call("newGame");call("beginDay");
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    @Override public void resize(int w,int h){if(game!=null)game.resize(w,h);}
    private void renderInput(boolean enter,boolean held) {
        Input original=Gdx.input;
        Gdx.input=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class[]{Input.class},(p,m,a)->{
            return switch(m.getName()){
                case "isKeyJustPressed" -> (int)a[0]==Input.Keys.ENTER&&enter;
                case "isKeyPressed" -> (int)a[0]==Input.Keys.ENTER&&held;
                case "isButtonJustPressed","isButtonPressed" -> false;
                case "getX","getY" -> 0;
                default -> m.invoke(original,a);
            };
        });
        try{game.render();}finally{Gdx.input=original;}
    }
    @SuppressWarnings("unchecked")
    @Override public void render(){
        if(busy)return;busy=true;
        try{
            if(frame==1){
                campaign=(GameSession)get("session");
                var f=GameSession.class.getDeclaredField("catches");f.setAccessible(true);
                var catches=(List<Fish>)f.get(campaign);
                // Check the summary before the standard Day 2 homecoming.
                campaign.startDay();campaign.finishDay();campaign.settle();campaign.beginNextDay();campaign.startDay();
                check(campaign.dayNumber()==2&&campaign.phase()==GameSession.Phase.PLAYING,"Campaign reaches Day 2");set("previousPhase",campaign.phase());
                catches.addAll(DaySummaryChecks.fixture().reservedFish());catches.addAll(DaySummaryChecks.fixture().soldFish());
                campaign.finishDay();campaign.settle();balance=campaign.coins(); /* setup shortcut past the Story goal and the keep-or-sell page, as skip fishing */
            }
            if(frame==9)set("filmTime",1f); // Allow the opening settle to finish before the fresh skip press.
            if(frame==12){
                var loaded=GameSession.load(root.resolve("save.properties"));
                check(loaded.coins()==balance,"Reload keeps exactly one income award");
                set("session",loaded);set("homecoming",NONE);set("previousPhase",null);set("fadeAction",null);
            }
            if(frame==13){
                var practice=new GameSession(19);practice.startPracticeDay(5);practice.startDay();
                set("session",practice);set("homecoming",NONE);set("previousPhase",null);call("resetPlayer");
            }
            if(frame==14){
                var session=(GameSession)get("session");
                var elapsed=GameSession.class.getDeclaredField("elapsed");elapsed.setAccessible(true);
                elapsed.setFloat(session,session.day().durationSeconds()-.001f);
                session.tick(.01f,0,.4f,true);
                check(session.phase()==GameSession.Phase.WON,"Final practice day naturally reaches sunset");
            }
            if(frame==15){
                call("openSettings");double before=tally().elapsed();
                var advance=MarianaGame.class.getDeclaredMethod("advanceDaySummary",float.class);advance.setAccessible(true);advance.invoke(game,1f);
                check(tally().elapsed()==before,"Settings freeze count-up");
            }
            if(frame==16){call("closeSettings");tally().revealAll();call("startHomecoming");call("landAfterFilm");}
            if(frame==17){
                set("session",campaign);set("previousPhase",campaign.phase());set("homecoming",SUMMARY);tally().start(campaign.settlement());tally().revealAll();
                Gdx.graphics.setWindowedMode(960,540);((GameHud)get("hud")).textScale(1.2f);
            }
            if(frame==18){tally().start(campaign.settlement());tally().update(3.7f);}
            boolean press=frame==2||frame==4||frame==5||frame==7||frame==8||frame==10;
            boolean held=press||frame==5;
            renderInput(press,held);
            switch(frame){
                case 1 -> {check(get("homecoming")==SUMMARY,"Early Finish Day opens summary before film");capture("summary-start");}
                case 2 -> check(!tally().complete()&&get("homecoming")==SUMMARY,"Incoming held key cannot skip summary");
                case 4 -> {check(tally().complete()&&get("homecoming")==SUMMARY,"First activation only reveals totals");}
                case 5 -> {check(get("homecoming")==SUMMARY,"Holding the reveal input cannot advance");capture("summary-complete");}
                case 7 -> {check(get("homecoming")==CINEMATIC,"Fresh activation starts homecoming");check(((com.mariana.render.HomecomingDirector)get("director")).elapsed()==0,"Transition press cannot advance film");}
                case 8 -> check(get("homecoming")==CINEMATIC&&get("fadeAction")==null,"Held transition key cannot skip the opening settle");
                case 10 -> {check(get("fadeAction")!=null,"Fresh cinematic skip fades toward the shore");check(campaign.coins()==balance,"Sequence never credits twice");}
                case 11 -> capture("homecoming-fade");
                case 12 -> check(get("homecoming")==VILLAGE,"Completed save resumes village without replaying tally");
                case 14 -> {check(get("homecoming")==SUMMARY,"Natural final-day sunset also opens summary");capture("summary-empty-practice-final");}
                case 16 -> check(get("homecoming")==NONE,"Practice victory returns to its end screen after homecoming");
                case 17 -> {check(get("homecoming")==SUMMARY,"Large-text capture stays on summary");capture("summary-small-large-text");}
                case 18 -> {check(get("homecoming")==SUMMARY,"Counting capture stays on summary");capture("summary-counting-small-large-text");}
            }
            if(frame==1||frame==5||frame==17||frame==18)verifyCamera(true);
            check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"No GPU error");
            if(frame++==19){System.out.println("PASS summary transitions, input edges, saves, practice, sunset and rendering");Gdx.app.exit();}
        }catch(Exception e){throw new IllegalStateException(e);}finally{busy=false;}
    }
    @Override public void dispose(){if(game!=null)game.dispose();}
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();c.setWindowedMode(1280,720);c.setInitialVisible(false);
        c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);c.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new DaySummaryGpuChecks(),c);
    }
}
