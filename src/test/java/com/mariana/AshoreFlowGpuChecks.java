package com.mariana;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.mariana.model.*;
import com.mariana.ui.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import static com.mariana.MarianaGame.HomecomingView.*;

/**
 * Drives the real game through Day 1's ride home and a full Day 2 loop:
 * morning card, waking, the boat, the haul page, the ride home, the house scenes, the picture and the bed.
 * Captures land in build/ashore-flow/. Run: java -cp build/dev/build/test-classes;build/dev/build/classes;lib/* com.mariana.AshoreFlowGpuChecks
 */
public final class AshoreFlowGpuChecks extends ApplicationAdapter {
    private record Step(String name, BooleanSupplier ready, Runnable action) {}
    private final List<Step> steps = new ArrayList<>();
    private MarianaGame game;
    private Path root;
    private int frame, step, waited;
    private boolean busy, holdForward, pressEnter;

    private Object get(String name) {
        try {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);return f.get(game);}
        catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private void set(String name,Object value) {
        try {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);f.set(game,value);}
        catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private void call(String name) {
        try {var m=MarianaGame.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(game);}
        catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private GameSession session() {return (GameSession)get("session");}
    private Object view() {return get("homecoming");}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private void capture(String name) {
        var pixels=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try{PixmapIO.writePNG(Gdx.files.absolute(root.resolve(name+".png").toAbsolutePath().toString()),pixels,-1,true);}finally{pixels.dispose();}
        System.out.println("CAPTURE "+root.resolve(name+".png").toAbsolutePath());
    }
    private void then(String name,BooleanSupplier ready,Runnable action){steps.add(new Step(name,ready,action));}
    private void then(String name,Runnable action){then(name,()->true,action);}
    private BooleanSupplier frames(int count){int[] left={count};return ()->--left[0]<=0;}
    private void stand(float houseX,float houseZ,float yaw,float pitch) {
        set("villagePosition",AshoreDirector.toWorld(houseX,houseZ));set("yaw",yaw);set("pitch",pitch);
    }

    @Override public void create(){
        try{
            root=Files.createDirectories(Path.of("build/ashore-flow"));
            Path run=Files.createTempDirectory(Files.createDirectories(Path.of("build/ashore-flow/run")),"save-");
            game=new MarianaGame(run.resolve("save.properties"),run,false,true,false,null,
                new SettingsStore(run.resolve("settings.properties")),new GameSettings().with(GameSettings.Key.MSAA,0));
            game.create();call("newGame");call("beginDay");
        }catch(Exception e){throw new IllegalStateException(e);}
        var director=(com.mariana.render.HomecomingDirector)get("director");

        // Day 1: no haul page; the boy rides home beside Tatay, then the home films and the time skip.
        then("day 1 fishing",frames(30),()->{set("previousPhase",GameSession.Phase.PLAYING);call("finishDay");});
        then("day 1 ride home",frames(3),()->check(view()==CINEMATIC,"Day 1 skips the summary and rides home"));
        then("day 1 film open",frames(40),()->capture("01-day1-boat-home-with-tatay"));
        then("day 1 near shore",()->director.debugSeekShot(4));
        then("day 1 near shore shot",frames(40),()->capture("02-day1-boat-home-near-shore"));
        then("day 1 film ends",()->director.debugSeekShot(5));
        then("day 1 home film",()->view()==ASHORE_FILM,()->check(session().story().sceneId().equals("arrive-home"),"Home after the ride"));
        then("day 1 home capture",frames(70),()->capture("03-day1-arrive-home"));
        then("day 1 skip to time skip",()->{while(session().ashore().filming())session().ashore().advance(.5f);});
        then("day 2 card",()->session().dayNumber()==2&&view()==NONE&&!((TimeSkip)get("timeSkip")).active(),()->{});

        // Day 2 morning: black card, wake in bed, walk the house, board the boat.
        then("card text",frames(330),()->capture("04-day2-morning-card"));
        then("wake",()->call("wakeUp"));
        then("waking",frames(25),()->capture("05-day2-waking-in-bed"));
        then("awake",()->(float)get("wakeTime")==0,()->{});
        then("awake capture",frames(5),()->capture("06-day2-awake-in-bedroom"));
        then("walk house",()->stand(.45f,1.2f,180,-6));
        then("walk house capture",frames(5),()->capture("07-day2-morning-walking-inside-house"));
        then("walk to boat",()->{set("villagePosition",VillageLayout.LANDING);set("yaw",90f);set("pitch",-4f);});
        then("boat prompt",frames(10),()->capture("08-day2-morning-head-out-to-sea"));
        then("board",()->call("interactAshore"));
        then("fishing",()->session().phase()==GameSession.Phase.PLAYING,()->{});
        then("fishing capture",frames(40),()->{
            capture("09-day2-fishing-after-fade");
            try {
                var f=GameSession.class.getDeclaredField("catches");f.setAccessible(true);
                @SuppressWarnings("unchecked") var catches=(List<Fish>)f.get(session());
                catches.addAll(DaySummaryChecks.fixture().reservedFish());catches.addAll(DaySummaryChecks.fixture().soldFish());
            } catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
            set("previousPhase",GameSession.Phase.PLAYING);call("finishDay");
        });

        // Haul page with savings, then the ride home and the shore beside the moored bangka.
        then("summary",()->view()==SUMMARY,()->((DaySummary)get("daySummary")).revealAll());
        then("summary capture",frames(10),()->capture("10-day2-haul-with-savings"));
        then("ride home",()->call("startHomecoming"));
        then("ride home capture",frames(60),()->capture("11-day2-boat-home"));
        then("ride ends",()->director.debugSeekShot(5));
        then("ashore",()->view()==VILLAGE,()->check(get("villagePosition").equals(VillageLayout.LANDING),"Ashore beside the boat"));
        then("ashore capture inland",frames(30),()->capture("12-day2-ashore-facing-home"));
        then("face boat",()->set("yaw",90f));
        then("ashore capture boat",frames(5),()->capture("13-day2-ashore-beside-moored-boat"));

        // Real held input: walk from the yard through the front door into the house.
        then("front yard",()->stand(0,HousePlan.FRONT+1.3f,270,-4));
        then("house exterior",frames(10),()->{
            check(!((com.mariana.render.SceneState)get("scene")).indoors,"The yard renders the village");
            capture("13b-day2-house-from-the-yard");holdForward=true;});
        then("walked in",()->AshoreDirector.houseZ((VillageLayout.Point)get("villagePosition"))<HousePlan.FRONT-1.2f,()->{
            holdForward=false;check(((com.mariana.render.SceneState)get("scene")).indoors,"Crossing the door switches to the interior");});
        then("walked in capture",frames(3),()->capture("13c-day2-walked-in-through-front-door"));

        // Evening house: the family waits on its marks; Interact walks Carlo in and the scene starts.
        var spots=new Object(){AshoreDirector.Spot dinner,picture;};
        then("enter house",()->{spots.dinner=session().ashore().spots().get(0);spots.picture=session().ashore().spots().get(1);
            stand(.1f,1.9f,270,-8);});
        then("house idle",frames(10),()->capture("14-day2-evening-house-family-waiting"));
        then("near dinner",()->stand(spots.dinner.x()-.2f,spots.dinner.z()+.3f,250,-6));
        then("dinner prompt",frames(5),()->capture("15-day2-sit-down-for-dinner-prompt"));
        then("dinner interact",()->{call("interactAshore");check(view()==APPROACH,"Interact walks Carlo to his mark");});
        then("auto walk",frames(20),()->capture("16-day2-auto-walk-to-mark"));
        then("settling",()->(float)get("settleTime")>.45f,()->capture("17-day2-easing-into-first-shot"));
        then("scene start",()->view()==ASHORE_FILM,()->{});
        then("scene start capture",frames(3),()->capture("18-day2-scene-starts"));
        then("scene end",()->{}); // plays in real time so the game saves each finished scene itself
        then("return",()->view()==RETURN,()->{});
        then("return capture",frames(20),()->capture("19-day2-easing-back-to-carlo"));
        then("free",()->view()==VILLAGE,()->check(session().ashore().bedReady(),"Bed opens after dinner"));
        then("free capture",frames(5),()->capture("20-day2-control-returned"));
        then("reload",()->{
            try{set("session",GameSession.load((Path)get("savePath")));}catch(Exception e){throw new IllegalStateException(e);}
            set("homecoming",NONE);set("previousPhase",null);});
        then("reloaded",frames(5),()->{
            check(view()==VILLAGE&&get("villagePosition").equals(spots.dinner.world()),"Reload resumes beside the finished dinner");
            check(!session().ashore().filming()&&session().ashore().bedReady(),"Dinner does not replay after reload");});

        // The lore prop and the bed.
        then("picture",()->stand(spots.picture.x(),spots.picture.z(),0,8));
        then("picture interact",frames(5),()->call("interactAshore"));
        then("picture line",frames(15),()->{
            check(session().story().line().equals("Rest in peace, pa."),"Picture line");capture("21-day2-family-picture-line");});
        then("line done",()->session().story().kind()==null,()->stand(HousePlan.WAKE_X,HousePlan.WAKE_Z+.4f,270,-25));
        then("bed prompt",frames(5),()->{capture("22-day2-bed-prompt");call("interactAshore");});
        then("sleep confirm",frames(5),()->{check((boolean)get("sleepAsked"),"Bed asks first");capture("23-day2-sleep-until-tomorrow");call("interactAshore");});
        then("day 3",()->session().dayNumber()==3&&view()==NONE,()->{});
        then("day 3 card",frames(330),()->{capture("24-day3-morning-card");
            try{check(GameSession.load(((Path)get("savePath"))).dayNumber()==3,"Waking checkpoint saved");}catch(Exception e){throw new IllegalStateException(e);}});

        // Day 3 runs the same loop (film included) and ends at the bed with no house scene.
        dayAtSea(director,"25-day3-ashore-beside-boat");
        then("day 3 bed",()->stand(HousePlan.WAKE_X,HousePlan.WAKE_Z+.4f,270,-25));
        then("day 3 sleep",frames(5),()->{check(session().ashore().bedReady(),"Day 3 bed is open");call("interactAshore");call("interactAshore");});
        then("day 4",()->session().dayNumber()==4&&view()==NONE,()->{});

        // Day 4: Vincent, then the TV with Nanay; the lights stay out after the blackout.
        dayAtSea(director,"26-day4-ashore-beside-boat");
        var four=new Object(){AshoreDirector.Spot vincent,tv;};
        then("day 4 house",()->{four.vincent=session().ashore().spots().get(0);four.tv=session().ashore().spots().get(1);
            stand(.3f,1.9f,270,-8);});
        then("day 4 idle",frames(10),()->capture("27-day4-house-cast-on-marks"));
        then("talk vincent",()->{stand(four.vincent.x(),four.vincent.z(),270,-8);call("interactAshore");check(view()==APPROACH,"Talk to Vincent");});
        then("vincent film",()->view()==ASHORE_FILM,()->{});
        then("vincent shot",frames(3),()->capture("28-day4-brothers-catch-up"));
        then("vincent end",()->{}); // plays in real time so the game saves each finished scene itself
        then("after vincent",()->view()==VILLAGE,()->stand(four.tv.x(),four.tv.z(),180,-8));
        then("tv prompt",frames(5),()->{capture("29-day4-watch-the-news-prompt");call("interactAshore");});
        then("tv film",()->view()==ASHORE_FILM,()->{});
        then("tv shot",frames(60),()->capture("30-day4-weather-handoff"));
        then("tv end",()->{}); // plays in real time so the game saves each finished scene itself
        then("after tv",()->view()==VILLAGE,()->{check(session().ashore().bedReady(),"Bed after the TV");});
        then("blackout",frames(30),()->capture("31-day4-after-blackout-lights-out"));
    }

    /** Morning card to waking, the boat, an empty-handed shift, the haul page, the ride home and the shore. */
    private void dayAtSea(com.mariana.render.HomecomingDirector director,String ashoreCapture) {
        then("card ready",frames(260),()->call("wakeUp"));
        then("woken",()->(float)get("wakeTime")==0,()->{set("villagePosition",VillageLayout.LANDING);call("interactAshore");});
        then("at sea",()->session().phase()==GameSession.Phase.PLAYING,()->{set("previousPhase",GameSession.Phase.PLAYING);call("finishDay");});
        then("haul",()->view()==SUMMARY,()->((DaySummary)get("daySummary")).revealAll());
        then("press enter",frames(5),()->pressEnter=true);
        then("film",()->view()==CINEMATIC,()->{pressEnter=false;director.debugSeekShot(5);});
        then("shore",()->view()==VILLAGE,()->set("yaw",90f));
        then("shore capture",frames(20),()->capture(ashoreCapture));
    }

    @Override public void resize(int w,int h){if(game!=null)game.resize(w,h);}
    @Override public void render(){
        if(busy)return;busy=true;
        try{
            Input original=Gdx.input;
            if(holdForward||pressEnter)Gdx.input=(Input)java.lang.reflect.Proxy.newProxyInstance(Input.class.getClassLoader(),new Class[]{Input.class},(proxy,m,a)->switch(m.getName()){
                case "isKeyPressed" -> holdForward&&(int)a[0]==Input.Keys.W;
                case "isKeyJustPressed" -> pressEnter&&(int)a[0]==Input.Keys.ENTER&&frame%2==0;
                default -> m.invoke(original,a);
            });
            try{game.render();}finally{Gdx.input=original;}
            frame++;
            if(step==steps.size()){System.out.println("PASS ashore flow captures in "+root.toAbsolutePath());Gdx.app.exit();return;}
            Step current=steps.get(step);
            if(current.ready().getAsBoolean()){current.action().run();step++;waited=0;}
            else if(++waited>4000)throw new AssertionError("Timed out at step: "+current.name()+" view="+view()+" phase="+session().phase());
            check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"No GPU error at "+current.name());
        }finally{busy=false;}
    }
    @Override public void dispose(){if(game!=null)game.dispose();}
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();c.setWindowedMode(1280,720);c.setInitialVisible(false);
        c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(60);c.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new AshoreFlowGpuChecks(),c);
    }
}
