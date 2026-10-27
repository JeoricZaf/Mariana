package com.fifthtide.model;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.fifthtide.FifthTideGame;
import java.lang.reflect.*;
import java.nio.file.Path;
import java.util.List;

/** Controlled input fixture: calls actual production input methods without native UI events. */
public final class ToolInputCheck {
    static boolean space, mouse, e;
    static int checks;
    static void check(boolean value,String message) {if(!value)throw new AssertionError(message);checks++;System.out.println("PASS "+message);}
    static Field field(Object target,String name)throws Exception {Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f;}
    static Object get(Object target,String name)throws Exception {return field(target,name).get(target);}
    static void set(Object target,String name,Object value)throws Exception {field(target,name).set(target,value);}
    @SuppressWarnings({"unchecked","rawtypes"})
    static void enumField(Object target,String name,String value)throws Exception {Field f=field(target,name);f.set(target,Enum.valueOf((Class)f.getType(),value));}
    static void call(FifthTideGame game,String name)throws Exception {Method m=FifthTideGame.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(game);}
    static void call(FifthTideGame game,String name,float dt)throws Exception {Method m=FifthTideGame.class.getDeclaredMethod(name,float.class);m.setAccessible(true);m.invoke(game,dt);}
    static void frame(FifthTideGame game,boolean s,boolean m,boolean keyE)throws Exception {space=s;mouse=m;e=keyE;call(game,"sampleFishingButtons");call(game,"movePlayer",.02f);call(game,"handleInteraction",.1f);}
    static FifthTideGame game(GameSession session)throws Exception {
        FifthTideGame game=new FifthTideGame(Path.of("build/input-fixture-save"),Path.of("build/input-fixture-captures"),false,true);
        set(game,"session",session);return game;
    }
    static GameSession session(Fish.Minigame kind) {
        java.util.Random seeds=new java.util.Random(20261028); for(int attempt=0;attempt<500;attempt++) { long seed=seeds.nextLong();
            GameSession g=new GameSession(seed);g.startDay();SpotView spot=g.spots().get(0);
            g.startFishing(spot.id(),spot.x(),spot.z(),false);
            if(g.fishing().species().minigame()==kind) {GameSession fresh=new GameSession(seed);fresh.startDay();return fresh;}
        }
        throw new AssertionError("No fixture seed");
    }
    static void aim(FifthTideGame game,GameSession session)throws Exception {
        SpotView spot=session.spots().get(0);set(game,"playerX",Math.max(-3.6f,Math.min(3.6f,spot.x())));
        set(game,"playerZ",Math.max(-7.1f,Math.min(7.1f,spot.z())));set(game,"targetSpot",spot.id());enumField(game,"targetAction","FISH");
    }
    static void awaitBite(GameSession s) {for(int i=0;i<250&&s.fishing().state()==FishingState.WAITING;i++)s.tick(.05f,false);check(s.fishing().state()==FishingState.STRIKE,"Fixture reaches bite");}
    @SuppressWarnings("unchecked") static List<Hazard> hazards(GameSession s)throws Exception {return (List<Hazard>)get(s,"activeHazards");}
    public static void main(String[] args)throws Exception {
        Input old=Gdx.input;
        Gdx.input=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},(proxy,method,a)-> {
            String n=method.getName();
            if(n.equals("isKeyPressed")||n.equals("isKeyJustPressed")) {int k=(Integer)a[0];return k==Input.Keys.SPACE?space:k==Input.Keys.E&&e;}
            if(n.equals("isButtonPressed")||n.equals("isButtonJustPressed"))return (Integer)a[0]==Input.Buttons.LEFT&&mouse;
            if(method.getReturnType()==boolean.class)return false;
            if(method.getReturnType()==int.class)return 0;
            if(method.getReturnType()==float.class)return 0f;
            return null;
        });
        try {
            GameSession tap=session(Fish.Minigame.TAP);FifthTideGame g=game(tap);aim(g,tap);
            frame(g,false,false,true);check(tap.fishing().state()!=FishingState.NONE,"E casts at a shoal");awaitBite(tap);
            frame(g,false,true,false);check(tap.fishing().state()==FishingState.STRIKE&&tap.catchCount()==0,"Mouse click cannot answer the fishing minigame");
            frame(g,false,false,true);check(tap.fishing().state()==FishingState.STRIKE,"E cannot answer the fishing minigame");
            frame(g,true,false,false);check(tap.catchCount()==1,"Space lands the tap fish");check((Float)get(g,"jumpHeight")==0f,"Fishing Space does not jump or cancel");
            GameSession cast=session(Fish.Minigame.TAP);FifthTideGame click=game(cast);aim(click,cast);frame(click,false,true,false);check(cast.fishing().state()!=FishingState.NONE,"Left click still casts");
            GameSession hold=session(Fish.Minigame.HOLD);FifthTideGame reel=game(hold);aim(reel,hold);frame(reel,false,false,true);awaitBite(hold);
            frame(reel,false,true,false);hold.tick(.2f,false);check(hold.fishing().challengeProgress()==0f,"Mouse hold cannot reel a bream");
            for(int i=0;i<7;i++) {frame(reel,true,false,false);hold.tick(.1f,false);}
            check(hold.catchCount()==1,"Holding Space reels a bream");
            GameSession work=new GameSession(7);work.startDay();FifthTideGame tools=game(work);
            work.boat().addWater(30);enumField(tools,"equippedTool","BUCKET");enumField(tools,"targetAction","PUMP");float water=work.flood();frame(tools,false,false,true);check(work.flood()<water,"Holding E bails with the bucket");
            LeakHazard leak=new LeakHazard(901,0,0,1);hazards(work).add(leak);enumField(tools,"equippedTool","HAMMER");enumField(tools,"targetAction","PATCH");set(tools,"targetLeak",901);frame(tools,false,false,true);check(leak.progress()>0,"Holding E patches with the hammer");
            CrateHazard crate=new CrateHazard(902,work.boat().crate());hazards(work).add(crate);enumField(tools,"targetAction","CRATE");frame(tools,false,false,true);check(crate.progress()>0,"Holding E secures the crate");
            SharkHazard shark=new SharkHazard(903,0,0);hazards(work).add(shark);enumField(tools,"equippedTool","SPEAR");enumField(tools,"targetAction","SPEAR");set(tools,"targetShark",903);frame(tools,false,false,true);check(shark.progress()==.5f,"E thrusts the spear");
            System.out.println(checks+" production input checks passed.");
        } finally {Gdx.input=old;}
    }
}
