package com.mariana;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.mariana.model.*;
import com.mariana.render.SceneState;
import com.mariana.render.WorldRenderer;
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
 * Captures land in build/ashore-flow/; each run first deletes the PNGs already there. Run: java -cp build/dev/build/test-classes;build/dev/build/classes;lib/* com.mariana.AshoreFlowGpuChecks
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
    private void captureWorld(String name, PerspectiveCamera camera) {
        ((WorldRenderer)get("world")).render(camera,(SceneState)get("scene"),0);
        capture(name);
    }

    private void then(String name,BooleanSupplier ready,Runnable action){steps.add(new Step(name,ready,action));}
    private void then(String name,Runnable action){then(name,()->true,action);}
    private BooleanSupplier frames(int count){int[] left={count};return ()->--left[0]<=0;}
    private void stand(float houseX,float houseZ,float yaw,float pitch) {
        set("villagePosition",AshoreDirector.toWorld(houseX,houseZ));set("yaw",yaw);set("pitch",pitch);
    }
    private void lookAt(AshoreDirector.Spot spot) {
        int day=session().dayNumber();
        float x=spot.x()-(spot.id().equals("family-picture")?.45f:0),z=spot.z();
        float tx=spot.x(),tz=spot.z(),ty=.72f;
        switch(spot.id()) {
            case "bucket" -> {tx=day==1?MorningDirector.BUCKET_X:MorningDirector.DOOR_BUCKET_X;tz=day==1?MorningDirector.BUCKET_Z:MorningDirector.DOOR_BUCKET_Z;ty=.36f;}
            case "notebook" -> {if(day==2){tx=5.442f;tz=-1.665f;ty=.66f;}else if(day==5){tx=HousePlan.Fixture.TABLE.x-.10f;tz=HousePlan.Fixture.TABLE.z+.16f;ty=HousePlan.TABLE_TOP;}}
            case "banner" -> {tx=MorningDirector.BANNER_X;tz=MorningDirector.BANNER_Z;ty=HousePlan.TABLE_TOP;}
            case "vincent-bed" -> {tx=HousePlan.Fixture.BOYS_BED.x;tz=HousePlan.Fixture.BOYS_BED.z;ty=HousePlan.BOYS_BED_MATTRESS_Y;}
            case "exam-result" -> {tx=HousePlan.EXAM_RESULT_X;tz=HousePlan.EXAM_RESULT_Z;ty=HousePlan.EXAM_RESULT_Y+.10f;}
            case "family-picture" -> ty=1.55f;
            case "tv" -> {tx=HousePlan.TV_X;tz=HousePlan.TV_Z;ty=HousePlan.TV_Y;}
            case "breakfast","dinner" -> ty=HousePlan.TABLE_TOP;
            default -> { }
        }
        float eye=HousePlan.SLAB+com.mariana.render.EyeHeight.ADULT_STANDING;
        float dx=tx-x,dz=tz-z;
        stand(x,z,(float)Math.toDegrees(Math.atan2(dz,dx)),(float)Math.toDegrees(Math.atan2(ty-eye,(float)Math.hypot(dx,dz))));
    }
    private VillageLayout.Point position() { return (VillageLayout.Point)get("villagePosition"); }
    private boolean fadeClear() { return get("fadeAction")==null && (float)get("ashoreReveal")==0; }

    private void captureWake(String name) {
        then(name, this::fadeClear, () -> {
            var eye = ((PerspectiveCamera)get("camera")).position;
            var bed = HousePlan.Fixture.BOYS_BED;
            check(Math.abs(eye.x-bed.x)<bed.width/2 && Math.abs(eye.z-bed.z)<bed.depth/2
                && eye.y>.56f && eye.y<.8f, "Carlo's eyes start above the pillow on the boys' bed");
            capture(name);
        });
    }

    private void walkTo(String name,VillageLayout.Point target) {
        then(name,()->{
            var p=position();
            if(p.near(target,.05f)){holdForward=false;return true;}
            float angle=(float)Math.toDegrees(Math.atan2(target.x()-p.x(),p.z()-target.z()));
            set("yaw",angle);holdForward=true;
            return false;
        },()->{});
    }

    private void walkHouse(String name, float x, float z) {
        var target = AshoreDirector.toWorld(x, z);
        var route = new ArrayList<VillageLayout.Point>();
        then("Find route to " + name, () -> {
            route.addAll(session().houseRoute(position(), x, z));
            check(!route.isEmpty(), "Walkable route to " + name);
        });
        then(name, () -> {
            var p = position();
            while (!route.isEmpty() && p.near(route.get(0), .075f)) route.remove(0);
            holdForward = !route.isEmpty();
            if (!holdForward) return p.near(target, .075f);
            var next = route.get(0);
            set("yaw", (float)Math.toDegrees(Math.atan2(next.x() - p.x(), p.z() - next.z())));
            return false;
        }, () -> {});
    }

    private void morningFrame(String name, String scene) {
        then(name, () -> session().story().sceneId().equals(scene) && session().morning().sceneTime() >= 1.35f,
            () -> {
                check((float)get("filmTime")>=.9f,"The camera settles for 0.9 seconds before Morning dialogue");
                check((float)get("letterboxHeight")>=50,"The Morning camera transition reaches its letterbox framing");
                capture(name);
            });
    }

    private void houseFrame(String name, String shot, int line, float time) {
        then(name, () -> {
            var home = session().ashore();
            return home.shot().equals(shot) && home.lineIndex() == line && home.lineTime() >= time;
        }, () -> {
            check((float)get("filmTime")>=.9f,"The house camera settles for 0.9 seconds before dialogue");
            check((float)get("letterboxHeight")>=50,"The house transition reaches its letterbox framing");
            capture(name);
        });
    }
    private void endingFrames(EndingDirector.Beat beat, float... times) {
        for (int i = 0; i < times.length; i++) {
            float time = times[i];
            String name = "35-day5-" + beat.name().toLowerCase(java.util.Locale.ROOT) + "-" + i;
            then(name, () -> {
                var ending = session().endingDirector();
                return ending.beat() == beat && ending.progress() >= time;
            }, () -> capture(name));
        }
    }

    @Override public void create(){
        try{
            root=Files.createDirectories(Path.of(System.getProperty("ashore.captures","build/ashore-flow")));
            // Start from an empty sheet: leftover shots from older builds would be reviewed as current.
            try(var stale=Files.newDirectoryStream(root,"*.png")){for(Path shot:stale)Files.delete(shot);}
            Path run=Files.createTempDirectory(Files.createDirectories(Path.of("build/ashore-flow/run")),"save-");
            game=new MarianaGame(run.resolve("save.properties"),run,false,true,false,null,
                new SettingsStore(run.resolve("settings.properties")),new GameSettings().with(GameSettings.Key.MSAA,0));
            game.create();call("newGame");
        }catch(Exception e){throw new IllegalStateException(e);}
        var director=(com.mariana.render.HomecomingDirector)get("director");

        then("confirm the Day 1 card",()->pressEnter=true);
        then("Day 1 wakes",()->view()==ASHORE_FILM,()->pressEnter=false);
        captureWake("00-day1-waking-in-bed");
        morningFrame("00a-day1-papa-bedroom-door", "morning-wake");
        then("Papa leaves",()->view()==VILLAGE,()->{});
        walkHouse("Reach the front door early", HousePlan.ENTRY_X, HousePlan.ENTRY_Z);
        then("Papa is gone and Mama calls Carlo back", () -> {
            call("interactAshore");
            check(get("fadeAction") == null && session().story().sceneId().equals("door-breakfast"),
                "The first missing Spot blocks the front door");
        });
        walkHouse("Walk to Vincent", 1.25f, -1.83f);
        then("Talk to Vincent while looking away",()->session().story().kind()==null,()->{
            var spot=session().morning().spots().stream().filter(s->s.id().equals("vincent")).findFirst().orElseThrow();
            stand(spot.x(),spot.z(),180,0);
            check(session().morning().nearbySpot(position(),(float)get("yaw"),(float)get("pitch"),
                HousePlan.SLAB+com.mariana.render.EyeHeight.CHILD_STANDING)!=null,
                "Vincent remains available by proximity while Carlo looks away");
            call("interactAshore");
            check(session().story().sceneId().equals("vincent"),"Proximity starts Vincent's scene while Carlo looks away");
        });
        morningFrame("00b-day1-vincent", "vincent");
        then("Vincent Cutscene ends",()->view()==VILLAGE,()->{});
        walkHouse("Walk to the breakfast table", 1.94f, -2.60f);
        then("Eat breakfast with Mama", () -> {
            var spot=session().morning().spots().stream().filter(s->s.id().equals("breakfast")).findFirst().orElseThrow();
            lookAt(spot);call("interactAshore");
        });
        morningFrame("00c-day1-breakfast", "breakfast");
        then("Breakfast Cutscene ends",()->view()==VILLAGE,()->{});
        walkHouse("Walk to the kitchen", 2.53f, -3.66f);
        then("Reject bucket while looking away",()->{
            var spot=session().morning().spots().stream().filter(s->s.id().equals("bucket")).findFirst().orElseThrow();
            float x=spot.x()-.38f,z=spot.z()-.18f;
            stand(x,z,(float)Math.toDegrees(Math.atan2(spot.z()-z,spot.x()-x))+180,0);
            check(session().morning().nearbySpot(position(),(float)get("yaw"),(float)get("pitch"),
                HousePlan.SLAB+com.mariana.render.EyeHeight.CHILD_STANDING)==null,"Looking away rejects Papa's bucket");
            call("interactAshore");
            check(session().story().kind()==null,"Looking away leaves the bucket untouched");
        });
        then("Take Papa's bucket", () -> {
            var spot=session().morning().spots().stream().filter(s->s.id().equals("bucket")).findFirst().orElseThrow();
            lookAt(spot);
            call("interactAshore");
            check(session().story().sceneId().equals("bucket")&&session().story().kind()==StoryRunner.Kind.MONOLOGUE,
                "The kitchen prompt starts Carlo's bucket monologue");
        });
        then("Bucket monologue ends",()->session().story().kind()==null,()->capture("00d-day1-bucket-monologue"));
        walkHouse("Return to the front door", HousePlan.ENTRY_X, HousePlan.ENTRY_Z);
        then("Leave the house for the Shore", () -> call("interactAshore"));
        then("On the porch", () -> fadeClear() && !AshoreDirector.indoors(position()), () -> {});
        walkTo("Walk out of the yard", new VillageLayout.Point(-16, 20));
        walkTo("Walk north through the Village", new VillageLayout.Point(-16, -6));
        then("Approach Papa at the Shore", () -> {
            set("yaw", 90f);
            holdForward = view() == VILLAGE;
            return !holdForward;
        }, () -> {});
        morningFrame("00e-day1-shore-meeting", "morning-shore");
        then("Day 1 boards with Papa",()->session().phase()==GameSession.Phase.PLAYING&&fadeClear(),()->{});
        then("Day 1 boat line resumes",
            () -> ((AugustinVoice)get("augustin")).line().equals("Look at that. Sogod, before the sun comes up."),
            () -> System.out.printf(java.util.Locale.ROOT, "Day 1 Morning to first line at sea: %.1f seconds%n",
                (float)get("visualTime")));

        // Day 1: no haul page; the boy rides home beside Papa, then the home films and the time skip.
        then("day 1 fishing",frames(30),()->{set("previousPhase",GameSession.Phase.PLAYING);session().finishDay(); /* setup shortcut past the Story catch goal, as skip fishing */});
        then("day 1 ride home",frames(3),()->check(view()==CINEMATIC,"Day 1 skips the summary and rides home"));
        then("day 1 film open",frames(40),()->capture("01-day1-boat-home-with-papa"));
        then("day 1 near shore",()->director.debugSeekShot(4));
        then("day 1 near shore shot",frames(40),()->capture("02-day1-boat-home-near-shore"));
        then("day 1 film ends",()->director.debugSeekShot(5));
        then("day 1 landing",()->view()==VILLAGE&&fadeClear(),()->{
            check(position().equals(VillageLayout.LANDING)&&session().ashore().walkingHome(),
                "Day 1 lands before the house walk");
            call("interactAshore");
            check(view()==VILLAGE&&get("fadeAction")==null,"Boarding is gated while Papa follows");
        });
        walkTo("walk inland with Papa",new VillageLayout.Point(-12,-6));
        then("look back at Papa",()->set("yaw",90f));
        then("Papa waits",frames(8),()->{
            var papa=session().ashore().villageCast().get(0);
            check(papa.move()==NpcStaging.Move.IDLE&&papa.x()>position().x(),"Papa stops behind Carlo");
            capture("02b-day1-papa-waits");
        });
        walkTo("continue down the lane",new VillageLayout.Point(-16,-6));
        walkTo("walk south through the village",new VillageLayout.Point(-16,20));
        var porch=AshoreDirector.toWorld(HousePlan.ENTRY_X,HousePlan.PORCH_Z);
        walkTo("reach the yard",new VillageLayout.Point(porch.x()+2,porch.z()));
        then("face the porch",()->set("yaw",270f));
        then("yard view",frames(6),()->capture("02c-day1-house-approach"));
        walkTo("step to the door",porch);
        then("open the front door",()->{
            call("interactAshore");
            var transition=get("fadeAction");
            call("interactAshore");
            check(transition!=null&&transition==get("fadeAction"),"Repeated input keeps the same fade");
        });
        then("day 1 home film",()->view()==ASHORE_FILM&&fadeClear(),()->check(session().story().sceneId().equals("arrive-home"),"Home after the door fade"));
        houseFrame("03a-arrive-0", "arrive-home", 0, .15f);
        houseFrame("03a-arrive-1", "arrive-home", 0, .85f);
        then("day 1 home capture",frames(70),()->capture("03-day1-arrive-home"));
        houseFrame("03a-arrive-2", "arrive-home", 1, .45f);
        then("03b-birthday-0",()->session().ashore().shot().equals("birthday-at-home")&&session().ashore().shotTime()>=0.05f,()->capture("03b-birthday-0"));
        then("03b-birthday-1",()->session().ashore().shot().equals("birthday-at-home")&&session().ashore().shotTime()>=0.65f,()->capture("03b-birthday-1"));
        then("03b-birthday-2",()->session().ashore().shot().equals("birthday-at-home")&&session().ashore().shotTime()>=1.3f,()->capture("03b-birthday-2"));
        then("03b-birthday-3",()->session().ashore().shot().equals("birthday-at-home")&&session().ashore().shotTime()>=1.8f,()->capture("03b-birthday-3"));
        then("03b-birthday-4",()->session().ashore().shot().equals("birthday-at-home")&&session().ashore().shotTime()>=2.5f,()->capture("03b-birthday-4"));
        then("03b-birthday-5",()->session().ashore().shot().equals("birthday-at-home")&&session().ashore().shotTime()>=4f,()->capture("03b-birthday-5"));
        houseFrame("03b-birthday-6", "birthday-at-home", 1, 1.05f);
        houseFrame("03b-birthday-7", "birthday-at-home", 2, 1.10f);
        houseFrame("03b-birthday-8", "birthday-at-home", 3, 1.00f);
        then("day 2 card",()->session().dayNumber()==2&&view()==NONE&&!((TimeSkip)get("timeSkip")).active(),()->{});

        // Day 2 morning: black card, wake in bed, walk the house, board the boat.
        then("card text",frames(330),()->capture("04-day2-morning-card"));
        then("wake",()->call("wakeUp"));
        captureWake("05-day2-waking-in-bed");
        then("awake",()->(float)get("wakeTime")==0,()->{});
        then("awake capture",frames(5),()->capture("06-day2-awake-in-bedroom"));
        then("bedroom door",()->stand(4.20f,-1.55f,180,-6));
        then("ask door to open",frames(5),()->call("interactAshore"));
        then("door swings with Carlo in its path",frames(12),()->{
            check(session().houseDoors().angle(HousePlan.Door.BEDROOM)>0,"Bedroom leaf swings with Carlo in its path");
        });
        then("bedroom door opens",()->session().houseDoors().angle(HousePlan.Door.BEDROOM)==HousePlan.Door.OPEN_ANGLE,
            ()->capture("07a-day2-bedroom-door-open"));
        walkTo("walk through the bedroom door",AshoreDirector.toWorld(3.07f,-1.58f));
        then("look into the main room",frames(5),()->capture("07-day2-morning-walking-inside-house"));
        then("approach CR",()->stand(3.08f,-3.94f,0,-5));
        then("request CR open",frames(5),()->call("interactAshore"));
        then("CR door opens",()->session().houseDoors().angle(HousePlan.Door.CR)==HousePlan.Door.OPEN_ANGLE,
            ()->capture("07b-day2-cr-door-open"));
        walkTo("walk into CR",AshoreDirector.toWorld(4.24f,-3.95f));
        then("CR clear floor",frames(5),()->capture("07c-day2-walking-inside-cr"));
        morningSpots("Day 2");
        then("leave house",()->{stand(HousePlan.ENTRY_X,HousePlan.ENTRY_Z,90,-6);call("interactAshore");});
        then("exit fade clears",()->!AshoreDirector.indoors(position())&&fadeClear(),()->capture("07d-day2-exit-to-porch"));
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
            set("previousPhase",GameSession.Phase.PLAYING);session().finishDay();session().settle(); /* setup shortcut past the Story goal and the keep-or-sell page, as skip fishing */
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

        then("front yard",()->stand(HousePlan.ENTRY_X,1.9f,270,-4));
        then("house exterior",frames(10),()->{
            check(!((SceneState)get("scene")).indoors,"The yard renders the village");
            capture("13b-day2-house-from-the-yard");
        });
        walkTo("porch threshold",porch);
        then("enter house via fade",()->call("interactAshore"));
        then("walked in",()->AshoreDirector.indoors(position())&&fadeClear(),()->{
            check(((SceneState)get("scene")).indoors,"The door switches to the interior");
            capture("13c-day2-walked-in-through-front-door");
        });

        // Evening house: the family waits on its marks; Interact walks Carlo in and the scene starts.
        var spots=new Object(){AshoreDirector.Spot dinner,picture;};
        then("enter house",()->{spots.dinner=session().ashore().spots().get(0);spots.picture=session().ashore().spots().get(1);
            stand(2.05f,-1.05f,285,-8);});
        then("house idle",frames(10),()->capture("14-day2-evening-house-family-waiting"));
        then("near dinner",()->stand(2.18f,-2.35f,270,-6));
        then("dinner prompt",frames(5),()->capture("15-day2-sit-down-for-dinner-prompt"));
        then("dinner interact",()->{call("interactAshore");check(view()==APPROACH,"Interact walks Carlo to his mark");});
        then("auto walk",frames(20),()->capture("16-day2-auto-walk-to-mark"));
        then("settling",()->(float)get("settleTime")>.45f,()->capture("17-day2-easing-into-first-shot"));
        then("scene start",()->view()==ASHORE_FILM,()->{});
        then("scene start capture",frames(3),()->capture("18-day2-scene-starts"));
        houseFrame("18a-dinner-news-1", "dinner-news", 0, .55f);
        houseFrame("18a-dinner-news-2", "dinner-news", 0, 1.45f);
        then("18b-serving-0",()->session().ashore().shot().equals("dinner-together")&&session().ashore().shotTime()>=0.05f,()->{
            check((float)get("letterboxHeight")>=55,"Letterbox stays up between dinner cutscenes");
            capture("18b-serving-0");
        });
        then("18b-serving-1",()->session().ashore().shot().equals("dinner-together")&&session().ashore().shotTime()>=0.3f,()->capture("18b-serving-1"));
        then("18b-serving-2",()->session().ashore().shot().equals("dinner-together")&&session().ashore().shotTime()>=0.75f,()->capture("18b-serving-2"));
        houseFrame("18b-serving-3", "dinner-together", 1, .65f);
        houseFrame("18b-serving-4", "dinner-together", 2, .8f);
        then("return",()->view()==RETURN,()->check((boolean)get("cursorCaptured"),
            "Carlo regains the captured first-person controls when RETURN starts"));
        then("RETURN camera easing",()->view()==RETURN&&(float)get("settleTime")>=.25f,
            ()->{float bars=(float)get("letterboxHeight");check(bars>0&&bars<56,"Letterbox bars fade during RETURN");capture("19a-day2-return-camera-easing");});
        then("return capture",frames(20),()->capture("19-day2-easing-back-to-carlo"));
        then("free",()->view()==VILLAGE,()->{
            check((float)get("settleTime")>=.9f,"Carlo finishes standing after the 0.9 second camera settle");
            check(session().ashore().bedReady(),"Bed opens after dinner");
        });
        then("free capture",frames(5),()->capture("20-day2-control-returned"));
        then("table after dinner",()->stand(2.28f,-3.42f,180,-40));
        then("served plate after film",frames(3),()->capture("20b-day2-plate-after-film"));
        then("reload",()->{
            try{set("session",GameSession.load((Path)get("savePath")));}catch(Exception e){throw new IllegalStateException(e);}
            set("homecoming",NONE);set("previousPhase",null);});
        then("reloaded",frames(5),()->{
            check(view()==VILLAGE&&get("villagePosition").equals(spots.dinner.world()),"Reload resumes beside the finished dinner");
            check(!session().ashore().filming()&&session().ashore().bedReady(),"Dinner does not replay after reload");});

        // The lore prop and the bed.
        then("picture",()->lookAt(spots.picture));
        then("picture interact",frames(5),()->call("interactAshore"));
        then("picture line",frames(15),()->{
            check(session().story().line().equals("Rest in peace, Pa."),"Picture line");capture("21-day2-family-picture-line");});
        then("line done",()->session().story().kind()==null,()->stand(HousePlan.WAKE_X,HousePlan.WAKE_Z+.4f,270,-25));
        then("bed prompt",frames(5),()->{capture("22-day2-bed-prompt");call("interactAshore");});
        then("sleep confirm",frames(5),()->{check((boolean)get("sleepAsked"),"Bed asks first");capture("23-day2-sleep-until-tomorrow");call("interactAshore");});
        then("day 3",()->session().dayNumber()==3&&view()==NONE,()->{});
        then("day 3 card",frames(330),()->{capture("24-day3-morning-card");
            try{check(GameSession.load(((Path)get("savePath"))).dayNumber()==3,"Waking checkpoint saved");}catch(Exception e){throw new IllegalStateException(e);}});

        // Day 3 runs the same loop (film included) and ends at the bed with no house scene.
        dayAtSea(director,"25-day3-ashore-beside-boat");
        for (String id : List.of("lina", "beto", "rosa")) {
            String name = "25b-day3-" + id;
            then(name + "-approach", () -> {
                var neighbour = session().ashore().neighbours().stream()
                    .filter(person -> person.id().equals(id)).findFirst().orElseThrow();
                var p = neighbour.position();
                set("villagePosition", new VillageLayout.Point(p.x() + 1.45f, p.z()));
                set("yaw", -90f); set("pitch", -11f);
            });
            then(name + "-idle", frames(10), () -> { capture(name + "-idle"); call("interactAshore"); });
            then(name + "-talk-1", frames(20), () -> {
                check(session().story().sceneId().equals("neighbour-" + id), id + " speaks to Carlo");
                capture(name + "-talk-1");
            });
            then(name + "-talk-2", frames(35), () -> capture(name + "-talk-2"));
            then(name + "-done", () -> session().story().kind() == null, () -> {});
        }
        then("Rosa sees the tuna", () -> {
            try {
                var caught = GameSession.class.getDeclaredField("tunaCaughtOnDayThree");
                caught.setAccessible(true);
                caught.setBoolean(session(), true);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            call("interactAshore");
            check(session().story().sceneId().equals("neighbour-rosa-tuna"), "Rosa reacts to the tuna");
        });
        then("Rosa tuna 1", frames(18), () -> capture("25c-day3-rosa-tuna-1"));
        then("Rosa tuna 2", frames(26), () -> capture("25c-day3-rosa-tuna-2"));
        then("Rosa tuna 3", frames(23), () -> capture("25c-day3-rosa-tuna-3"));
        then("Rosa tuna done", () -> session().story().kind() == null, () -> {});
        then("view the Day 3 banner",()->stand(HousePlan.ENTRY_X,2.2f,270,1));
        then("Day 3 banner",frames(8),()->capture("25d-day3-vincent-banner"));
        then("Day 3 see Mama at the table",()->stand(1.94f,-3.81f,180,-11));
        then("Day 3 Talk to Mama",frames(5),()->{
            check(session().ashore().bedReady(),"Day 3 bed is open before Carlo talks to Mama");
            capture("25e-day3-talk-to-mama");
            call("interactAshore");
            check(session().story().sceneId().equals("talk-to-mama"),"Carlo can talk to Mama at the table");
        });
        then("Day 3 Mama finishes",()->session().story().kind()==null,()->{});
        then("day 3 bed",()->stand(HousePlan.WAKE_X,HousePlan.WAKE_Z+.4f,270,-25));
        then("day 3 sleep",frames(5),()->{check(session().ashore().bedReady(),"Day 3 bed is open");call("interactAshore");call("interactAshore");});
        then("day 4",()->session().dayNumber()==4&&view()==NONE,()->{});

        // Day 4: Vincent, then the TV with Mama; the lights stay out after the blackout.
        dayAtSea(director,"26-day4-ashore-beside-boat");
        var four=new Object(){AshoreDirector.Spot vincent,tv;};
        then("day 4 house",()->{four.vincent=session().ashore().spots().get(0);four.tv=session().ashore().spots().get(1);
            stand(2.05f,-1.15f,285,-8);});
        then("day 4 idle",frames(10),()->capture("27-day4-house-cast-on-marks"));
        then("talk vincent",()->{stand(four.vincent.x(),four.vincent.z(),270,-8);call("interactAshore");check(view()==APPROACH,"Talk to Vincent");});
        then("vincent film",()->view()==ASHORE_FILM,()->{});
        then("vincent shot",frames(3),()->capture("28-day4-brothers-catch-up"));
        then("28b-notebook-0",()->session().ashore().lineIndex()==1&&session().ashore().lineTime()>=0.05f,()->capture("28b-notebook-0"));
        then("28b-notebook-1",()->session().ashore().lineIndex()==1&&session().ashore().lineTime()>=0.35f,()->capture("28b-notebook-1"));
        then("28b-notebook-2",()->session().ashore().lineIndex()==1&&session().ashore().lineTime()>=0.8f,()->capture("28b-notebook-2"));
        houseFrame("28c-vincent-turn-0", "brothers-catch-up", 3, .9f);
        houseFrame("28c-vincent-turn-1", "brothers-catch-up", 3, 1.36f);
        houseFrame("28c-vincent-turn-2", "brothers-catch-up", 3, 1.90f);
        then("after vincent",()->view()==VILLAGE,()->{});
        then("TV rejects looking away",()->{
            float x=four.tv.x()-.38f,z=four.tv.z()-.18f;
            stand(x,z,(float)Math.toDegrees(Math.atan2(four.tv.z()-z,four.tv.x()-x))+180,0);
            check(session().ashore().nearbySpot(position(),(float)get("yaw"),(float)get("pitch"),
                HousePlan.SLAB+com.mariana.render.EyeHeight.ADULT_STANDING)==null,"Looking away rejects the TV Spot");
            call("interactAshore");
            check(view()==VILLAGE,"Looking away does not start the TV approach");
        });
        then("Face the TV",()->lookAt(four.tv));
        then("tv prompt",frames(5),()->{capture("29-day4-watch-the-news-prompt");call("interactAshore");
            check(view()==APPROACH,"Looking at the TV starts Carlo's approach");});
        then("tv walking",frames(18),()->capture("29b-tv-walking"));
        then("tv sitting",()->(float)get("settleTime")>.35f,()->capture("29c-tv-sitting"));
        then("tv film",()->view()==ASHORE_FILM,()->{});
        then("29d-weather-0",()->session().ashore().shot().equals("weather-handoff")&&session().ashore().shotTime()>=0.05f,()->capture("29d-weather-0"));
        then("29d-weather-1",()->session().ashore().shot().equals("weather-handoff")&&session().ashore().shotTime()>=0.25f,()->capture("29d-weather-1"));
        then("29d-weather-2",()->session().ashore().shot().equals("weather-handoff")&&session().ashore().shotTime()>=0.77f,()->capture("29d-weather-2"));
        then("tv shot",frames(60),()->capture("30-day4-weather-handoff"));
        houseFrame("30b-blackout-0", "evening-blackout", 0, .15f);
        houseFrame("30b-blackout-1", "evening-blackout", 0, .70f);
        then("30b-blackout-mama",()->session().ashore().shot().equals("evening-blackout")&&session().ashore().lineIndex()==1&&session().ashore().lineTime()>1.2f,()->capture("30b-blackout-mama"));
        houseFrame("30b-blackout-2", "evening-blackout", 2, 1.90f);
        then("after tv",()->view()==VILLAGE,()->{check(session().ashore().bedReady(),"Bed after the TV");});
        then("blackout",frames(30),()->capture("31-day4-after-blackout-lights-out"));
        then("reload after blackout",()->{
            try{set("session",GameSession.load((Path)get("savePath")));}catch(Exception e){throw new IllegalStateException(e);}
            set("homecoming",NONE);set("previousPhase",null);
        });
        then("persistent blackout",frames(8),()->{
            check(view()==VILLAGE&&session().ashore().powerOut()&&session().ashore().tvText().isEmpty(),
                "The room stays dark after reload");
            capture("31b-day4-reload-still-dark");
        });

        then("sleep until Day 5",()->{
            stand(HousePlan.WAKE_X,HousePlan.WAKE_Z+.4f,270,-25);
            call("interactAshore");
            call("interactAshore");
        });
        then("confirm the Day 5 card",()->session().dayNumber()==5&&view()==NONE&&fadeClear(),()->pressEnter=true);
        then("Day 5 wakes",()->view()==ASHORE_FILM||view()==VILLAGE,()->pressEnter=false);
        captureWake("31c-day5-waking-in-bed");
        then("Day 5 stands",()->(float)get("wakeTime")==0,()->{});

        then("good ending",()->{
            var ending=new GameSession(31);
            ending.startPracticeDay(5);
            ending.startDay();
            check(ending.openRadioHatchForPractice(),"Radio starts the good ending");
            set("session",ending);
            set("homecoming",NONE);
        });
        var radioView = new PerspectiveCamera();
        then("radio report",frames(5),()->{
            capture("32-day5-radio-report");
            var camera = (PerspectiveCamera)get("camera");
            radioView.position.set(camera.position);
            radioView.direction.set(camera.direction);
            radioView.up.set(camera.up);
            radioView.viewportWidth = camera.viewportWidth;
            radioView.viewportHeight = camera.viewportHeight;
            radioView.fieldOfView = camera.fieldOfView;
            radioView.near = camera.near;
            radioView.far = camera.far;
            radioView.update();
        });
        then("ending title",()->session().endingDirector().beat()==EndingDirector.Beat.TITLE,()->{
            capture("33-day5-title");
            // The title card masks the deck. Capture that beat's world at the report eye for comparison.
            captureWorld("34-day5-deck-under-title",radioView);
        });
        // Straight from the title card to the epilogue on black.
        endingFrames(EndingDirector.Beat.FADE, .50f);
    }

    /** Every Spot of the day's Morning, so the front door and the bangka open. */
    private void morningSpots(String tag) {
        then(tag+" control",()->view()==VILLAGE&&session().story().kind()==null,()->{});
        for(int i=0;i<3;i++) {
            int index=i;
            then(tag+" spot "+i,()->lookAt(session().morning().spots().get(index)));
            then(tag+" use spot "+i,frames(3),()->call("interactAshore"));
            then(tag+" spot "+i+" done",()->view()==VILLAGE&&session().story().kind()==null,()->{});
        }
    }

    /** Morning card to waking, the boat, an empty-handed shift, the haul page, the ride home and the shore. */
    private void dayAtSea(com.mariana.render.HomecomingDirector director,String ashoreCapture) {
        then("card ready",frames(260),()->call("wakeUp"));
        captureWake(ashoreCapture.replace("ashore-beside-boat","waking-in-bed"));
        then("woken",()->(float)get("wakeTime")==0,()->{});
        morningSpots("Morning");
        then("to the bangka",()->{set("villagePosition",VillageLayout.LANDING);set("yaw",90f);call("interactAshore");});
        then("at sea",()->session().phase()==GameSession.Phase.PLAYING,()->{set("previousPhase",GameSession.Phase.PLAYING);session().finishDay();session().settle(); /* setup shortcut past the Story goal and the keep-or-sell page, as skip fishing */});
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
