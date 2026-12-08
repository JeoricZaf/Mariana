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
 * Drives the real game through every day's Morning: the house before dawn, a Spot, the walk past the
 * Neighbour, the bangka, then the first frame at sea. Day 2 is walked on foot end to end and timed.
 * Captures land in build/mornings-phase1/; each run first deletes the PNGs already there. Run:
 * java -cp build/dev/build/test-classes;build/dev/build/classes;lib/* com.mariana.MorningsGpuChecks
 */
public final class MorningsGpuChecks extends ApplicationAdapter {
    private record Step(String name, BooleanSupplier ready, Runnable action) {}
    private final List<Step> steps = new ArrayList<>();
    private MarianaGame game;
    private Path root;
    private int frame, step, waited;
    private boolean busy, holdForward;
    private float started;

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
    private VillageLayout.Point position() {return (VillageLayout.Point)get("villagePosition");}
    private boolean fadeClear() {return get("fadeAction")==null&&(float)get("ashoreReveal")==0;}
    private float clock() {return (float)get("visualTime");}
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
    private void lookAt(AshoreDirector.Spot spot) {
        int day=session().dayNumber();
        float x=AshoreDirector.houseX(position()),z=AshoreDirector.houseZ(position());
        float tx=spot.x(),tz=spot.z(),ty=.72f;
        switch(spot.id()) {
            case "bucket" -> {tx=day==1?MorningDirector.BUCKET_X:MorningDirector.DOOR_BUCKET_X;tz=day==1?MorningDirector.BUCKET_Z:MorningDirector.DOOR_BUCKET_Z;ty=.36f;}
            case "notebook" -> {if(day==2){tx=5.442f;tz=-1.665f;ty=.66f;}else if(day==5){tx=HousePlan.Fixture.TABLE.x-.10f;tz=HousePlan.Fixture.TABLE.z+.16f;ty=HousePlan.TABLE_TOP;}}
            case "banner" -> {tx=MorningDirector.BANNER_X;tz=MorningDirector.BANNER_Z;ty=HousePlan.TABLE_TOP;}
            case "vincent-bed" -> {tx=HousePlan.Fixture.BOYS_BED.x;tz=HousePlan.Fixture.BOYS_BED.z;ty=HousePlan.BOYS_BED_MATTRESS_Y;}
            case "exam-result" -> {tx=HousePlan.EXAM_RESULT_X;tz=HousePlan.EXAM_RESULT_Z;ty=HousePlan.EXAM_RESULT_Y+.10f;}
            case "family-picture" -> ty=1.55f;
            default -> { }
        }
        float eye=HousePlan.SLAB+(day==1?com.mariana.render.EyeHeight.CHILD_STANDING:com.mariana.render.EyeHeight.ADULT_STANDING);
        float dx=tx-x,dz=tz-z;
        set("yaw",(float)Math.toDegrees(Math.atan2(dz,dx)));
        set("pitch",(float)Math.toDegrees(Math.atan2(ty-eye,Math.hypot(dx,dz))));
    }
    private void face(VillageLayout.Point target) {
        var p=position();
        set("yaw",(float)Math.toDegrees(Math.atan2(target.x()-p.x(),p.z()-target.z())));
    }
    private void walkTo(String name,VillageLayout.Point target) {
        then(name,()->{
            var p=position();
            if(p.near(target,.3f)||view()!=VILLAGE&&!holdForward){holdForward=false;return true;}
            if(view()!=VILLAGE){holdForward=false;return true;}
            face(target);holdForward=true;
            return false;
        },()->{});
    }
    private void walkHouse(String name,float x,float z) {
        var target=AshoreDirector.toWorld(x,z);
        var route=new ArrayList<VillageLayout.Point>();
        then("route to "+name,()->{route.clear();route.addAll(session().houseRoute(position(),x,z));check(!route.isEmpty(),"Walkable route to "+name);});
        then(name,()->{
            var p=position();
            while(!route.isEmpty()&&p.near(route.get(0),.075f))route.remove(0);
            holdForward=!route.isEmpty();
            if(!holdForward)return p.near(target,.075f);
            face(route.get(0));
            return false;
        },()->{});
    }

    /** Jump to the start of campaign Day N and wake Carlo in his bed. */
    private void startDay(int day) {
        then("Day "+day+" campaign",()->{
            var session=new GameSession(DebugSeed.SEED);
            for(int d=1;d<day;d++){session.startDay();session.finishDay();check(session.beginNextDay(),"advance");}
            set("session",session);set("previousPhase",GameSession.Phase.STORY);set("title",false);
            set("homecoming",NONE);call("wakeUp");
            check(view()==ASHORE_FILM&&session.morning()!=null,"Day "+day+" wakes into its Morning");
        });
        then("Day "+day+" awake",()->fadeClear()&&(float)get("wakeTime")==0&&session().story().kind()!=null,()->started=clock());
        then("Day "+day+" wake line",frames(20),()->capture("day"+day+"-01-wake-before-dawn"));
        then("Day "+day+" control",()->view()==VILLAGE&&session().story().kind()==null,()->{});
    }

    private void openBedroomDoor(int day) {
        then("Day "+day+" to bedroom door",()->stand(4.20f,-1.55f,180,-6));
        then("Day "+day+" open bedroom door",frames(3),()->call("interactAshore"));
        then("Day "+day+" door open",()->session().houseDoors().angle(HousePlan.Door.BEDROOM)==HousePlan.Door.OPEN_ANGLE,()->{});
    }

    /** Uses a Spot from where Carlo stands; Cutscenes are captured partway through. */
    private void useSpot(int day,String id,boolean film) {
        then("Day "+day+" use "+id,frames(3),()->{
            var target=session().morning().spots().stream().filter(s->s.id().equals(id)).findFirst().orElseThrow();
            if(!id.equals("breakfast")&&!id.equals("vincent"))lookAt(target);
            float eye=HousePlan.SLAB+(day==1?com.mariana.render.EyeHeight.CHILD_STANDING:com.mariana.render.EyeHeight.ADULT_STANDING);
            var spot=session().morning().nearbySpot(position(),(float)get("yaw"),(float)get("pitch"),eye);
            check(spot!=null&&spot.id().equals(id),"Day "+day+" prompts "+id+" here, got "+(spot==null?"none":spot.id()));
            call("interactAshore");
        });
        if(film) {
            then("Day "+day+" "+id+" film",()->session().morning().cutsceneActive()&&session().morning().sceneTime()>=1.6f,
                ()->capture("day"+day+"-02-spot-"+id));
            then("Day "+day+" "+id+" ends",()->view()==VILLAGE&&!session().morning().cutsceneActive(),()->{});
        } else then("Day "+day+" "+id+" line",()->session().story().kind()==null,()->{});
    }

    private void leaveHouse(int day,boolean callBack) {
        then("Day "+day+" front door",()->stand(HousePlan.ENTRY_X,HousePlan.ENTRY_Z,90,-6));
        then("Day "+day+" leave",frames(3),()->call("interactAshore"));
        then("Day "+day+" porch",()->fadeClear()&&!AshoreDirector.indoors(position()),()->{});
        then("Day "+day+" porch view",frames(4),()->{set("yaw",90f);set("pitch",-4f);});
        then("Day "+day+" outside capture",frames(8),()->capture("day"+day+"-03-porch-before-dawn"));
    }

    private void walkVillage(int day,boolean onFoot) {
        var greeter=new VillageLayout.Point[1];
        then("Day "+day+" find neighbour",()->{
            var nb=session().morning().neighbour();
            greeter[0]=nb==null?null:nb.position();
            if(!onFoot&&nb!=null)set("villagePosition",new VillageLayout.Point(-16,nb.position().z()-5.5f));
        });
        if(onFoot)walkTo("Day "+day+" out of the yard",new VillageLayout.Point(-16,20));
        then("Day "+day+" walk to neighbour",()->{
            if(greeter[0]==null){holdForward=false;return true;}
            if(session().story().kind()==StoryRunner.Kind.MONOLOGUE){holdForward=false;face(greeter[0]);set("pitch",-3f);return true;}
            face(greeter[0]);holdForward=true;return false;
        },()->{});
        then("Day "+day+" greeting",frames(25),()->{
            if(greeter[0]!=null)check(session().morning().neighbourPose().move()==NpcStaging.Move.TALK,"The Neighbour talks");
            capture("day"+day+"-04-walk-neighbour");
        });
        if(onFoot) {
            walkTo("Day "+day+" down the lane",new VillageLayout.Point(-16,-6));
            walkTo("Day "+day+" to the landing",VillageLayout.LANDING);
        } else then("Day "+day+" at the landing",()->set("villagePosition",VillageLayout.LANDING));
    }

    private void board(int day) {
        then("Day "+day+" face bangka",()->{set("yaw",90f);set("pitch",-6f);holdForward=true;});
        then("Day "+day+" step",frames(4),()->holdForward=false);
        then("Day "+day+" bangka prompt",frames(4),()->capture("day"+day+"-05-bangka-prompt"));
        then("Day "+day+" board",()->call("interactAshore"));
        then("Day "+day+" boarding line",()->view()==ASHORE_FILM&&session().morning().sceneTime()>=1f,()->{
            check(session().story().line().equals("Okay. Let's go."),"Carlo's boarding line");
            capture("day"+day+"-06-bangka-click");
        });
        atSea(day);
    }

    private void atSea(int day) {
        then("Day "+day+" at sea",()->session().phase()==GameSession.Phase.PLAYING&&fadeClear(),()->
            System.out.printf(java.util.Locale.ROOT,"Day %d Morning, wake to sea: %.1f seconds%n",day,clock()-started));
        then("Day "+day+" sea frame",frames(30),()->capture("day"+day+"-07-at-sea"));
    }

    @Override public void create(){
        try{
            root=Files.createDirectories(Path.of(System.getProperty("mornings.captures","build/mornings-phase1")));
            // Start from an empty sheet: leftover shots from older builds would be reviewed as current.
            try(var stale=Files.newDirectoryStream(root,"*.png")){for(Path shot:stale)Files.delete(shot);}
            Path run=Files.createTempDirectory(Files.createDirectories(Path.of("build/mornings-phase1/run")),"save-");
            game=new MarianaGame(run.resolve("save.properties"),run,false,true,false,null,
                new SettingsStore(run.resolve("settings.properties")),new GameSettings().with(GameSettings.Key.MSAA,0));
            game.create();call("newGame");
        }catch(Exception e){throw new IllegalStateException(e);}

        // Day 2, on foot: notebook in the bedroom, the door, breakfast, the call-back-free door, the lane, the bangka.
        startDay(2);
        useSpot(2,"notebook",false);
        openBedroomDoor(2);
        walkHouse("Day 2 front door early",HousePlan.ENTRY_X,HousePlan.ENTRY_Z);
        then("Day 2 call-back",frames(3),()->{
            call("interactAshore");
            check(get("fadeAction")==null&&session().story().sceneId().equals("door-breakfast"),"Mama calls Carlo back");
        });
        then("Day 2 call-back line",frames(30),()->capture("day2-02b-door-call-back"));
        then("Day 2 call-back ends",()->session().story().kind()==null,()->{});
        walkHouse("Day 2 to the bucket",1.10f,-1.15f);
        useSpot(2,"bucket",false);
        walkHouse("Day 2 to breakfast",1.94f,-2.60f);
        then("Frame the breakfast plate",()->stand(2.30f,-3.38f,164,-39));
        then("Day 2 breakfast serving before",frames(5),()->capture("day2-breakfast-serving-before"));
        useSpot(2,"breakfast",true);
        then("Frame the empty plate",()->stand(2.30f,-3.38f,164,-39));
        then("Day 2 breakfast serving after",()->(float)get("letterboxHeight")==0,
            ()->capture("day2-breakfast-serving-after"));
        walkHouse("Day 2 to the front door",HousePlan.ENTRY_X,HousePlan.ENTRY_Z);
        then("Day 2 leave",frames(3),()->call("interactAshore"));
        then("Day 2 porch",()->fadeClear()&&!AshoreDirector.indoors(position()),()->capture("day2-03-porch-before-dawn"));
        walkVillage(2,true);
        then("Day 2 at the bangka",()->{set("yaw",90f);check(session().morning().atBangka(position()),"Carlo is at the bangka");});
        then("Day 2 bangka prompt",frames(4),()->capture("day2-05-bangka-prompt"));
        then("Day 2 board",()->call("interactAshore"));
        then("Day 2 boarding line",()->view()==ASHORE_FILM&&session().morning().sceneTime()>=1f,()->capture("day2-06-bangka-click"));
        atSea(2);

        // Day 1: the house before dawn, a Spot and the shore with Papa.
        startDay(1);
        walkHouse("Day 1 to Vincent",1.25f,-1.83f);
        useSpot(1,"vincent",true);
        walkHouse("Day 1 to breakfast",1.94f,-2.60f);
        useSpot(1,"breakfast",false);
        then("Day 1 breakfast ends",()->view()==VILLAGE&&!session().morning().cutsceneActive(),()->{});
        walkHouse("Day 1 to the bucket",2.60f,-4.05f);
        useSpot(1,"bucket",false);
        then("Day 1 bucket ends",()->view()==VILLAGE&&!session().morning().cutsceneActive(),()->{});
        leaveHouse(1,false);
        then("Day 1 near the shore",()->set("villagePosition",new VillageLayout.Point(-12,-6)));
        then("Day 1 village",frames(6),()->{set("yaw",90f);capture("day1-04-walk-to-shore");});
        then("Day 1 meet Papa",()->{set("yaw",90f);holdForward=view()==VILLAGE;return !holdForward;},()->{});
        then("Day 1 shore film",()->session().morning().sceneTime()>=1.6f,()->capture("day1-06-shore-with-papa"));
        atSea(1);

        for(int day=3;day<=5;day++) {
            int d=day;
            startDay(d);
            if(d==5) {
                then("Day 5 look at the bed",()->stand(4.75f,-1.53f,90,-42));
                then("Day 5 Vincent asleep",frames(4),()->{
                    check(session().morning().nearbySpot(position())==null,"Sleeping Vincent has no prompt");
                    capture("day5-02-vincent-asleep");
                });
            }
            openBedroomDoor(d);
            var spots=new ArrayList<AshoreDirector.Spot>();
            then("Day "+d+" spots",()->spots.addAll(session().morning().spots()));
            for(int i=0;i<(d==5?2:3);i++) {
                int index=i;
                then("Day "+d+" spot "+i,()->{
                    var s=spots.get(index);
                    if(s.id().equals("exam-result"))stand(s.x(),s.z(),0,29);
                    else stand(s.x(),s.z(),180,-8);
                });
                then("Day "+d+" use spot "+i,frames(3),()->{
                    var s=spots.get(index);
            lookAt(s);
            float eye=HousePlan.SLAB+(d==1?com.mariana.render.EyeHeight.CHILD_STANDING:com.mariana.render.EyeHeight.ADULT_STANDING);
            check(session().morning().nearbySpot(position(),(float)get("yaw"),(float)get("pitch"),eye)==s,"Day "+d+" prompts "+s.id());
                    if(s.id().equals("vincent-bed")||s.id().equals("exam-result"))capture("day"+d+"-02-spot-"+s.id());
                    call("interactAshore");
                });
                then("Day "+d+" spot "+i+" film",()->!session().morning().cutsceneActive()&&session().story().kind()!=StoryRunner.Kind.CUTSCENE
                    ||session().morning().sceneTime()>=1.6f,()->{if(session().morning().cutsceneActive())capture("day"+d+"-02-spot-"+spots.get(index).id());});
                then("Day "+d+" spot "+i+" ends",()->view()==VILLAGE&&session().story().kind()==null,()->{});
            }
            if(d==5) {
                // Mid-Morning reload: reload the checkpoint saved at wakeUp before boarding -> lands on the boat.
                then("Day 5 mid-Morning reload",()->{
                    try{
                        var reloaded=GameSession.load((Path)get("savePath"));
                        check(reloaded.dayNumber()==5&&reloaded.phase()==GameSession.Phase.STORY&&reloaded.morningPlayed(),
                            "Mid-Morning save already marks morningPlayed");
                        check(!reloaded.wakeForMorning()&&reloaded.morning()==null,"Mid-Morning reload skips Morning");
                    }catch(Exception e){throw new IllegalStateException(e);}
                });
            }
            leaveHouse(d,false);
            walkVillage(d,true);
            board(d);
        }

        // Reload the Day 5 dawn checkpoint the boarding saved: the card's click goes straight to the boat.
        then("reload Day 5",()->{
            try{set("session",GameSession.load((Path)get("savePath")));}catch(Exception e){throw new IllegalStateException(e);}
            check(session().dayNumber()==5&&session().phase()==GameSession.Phase.STORY&&session().morningPlayed(),"Saved after the Morning");
            set("previousPhase",GameSession.Phase.STORY);set("homecoming",NONE);call("wakeUp");
            check(session().phase()==GameSession.Phase.PLAYING&&session().morning()==null,"Reload starts on the boat");
        });
        then("reload frame",frames(30),()->capture("day5-08-reload-on-boat"));
    }

    @Override public void resize(int w,int h){if(game!=null)game.resize(w,h);}
    @Override public void render(){
        if(busy)return;busy=true;
        try{
            Input original=Gdx.input;
            if(holdForward)Gdx.input=(Input)java.lang.reflect.Proxy.newProxyInstance(Input.class.getClassLoader(),new Class[]{Input.class},(proxy,m,a)->switch(m.getName()){
                case "isKeyPressed" -> holdForward&&(int)a[0]==Input.Keys.W;
                default -> m.invoke(original,a);
            });
            try{game.render();}finally{Gdx.input=original;}
            frame++;
            if(step==steps.size()){System.out.println("PASS mornings captures in "+root.toAbsolutePath());Gdx.app.exit();return;}
            Step current=steps.get(step);
            if(current.ready().getAsBoolean()){current.action().run();step++;waited=0;}
            else if(++waited>6000)throw new AssertionError("Timed out at step: "+current.name()+" view="+view()+" phase="+session().phase());
            check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"No GPU error at "+current.name());
        }finally{busy=false;}
    }
    @Override public void dispose(){if(game!=null)game.dispose();}
    private static final class DebugSeed {static final long SEED=17;}
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();c.setWindowedMode(1280,720);c.setInitialVisible(false);
        c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(60);c.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new MorningsGpuChecks(),c);
    }
}
