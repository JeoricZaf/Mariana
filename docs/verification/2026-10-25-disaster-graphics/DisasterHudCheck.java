package com.fifthtide.model;
import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.ScreenUtils;
import com.fifthtide.*;
import com.fifthtide.render.SceneState;
import java.nio.file.Path;
import java.lang.reflect.*;
import java.util.*;

public class DisasterHudCheck extends ApplicationAdapter {
    final FifthTideGame game=new FifthTideGame(Path.of("build/disaster-graphics-check/save.properties"),Path.of("build/disaster-graphics-check"),false,true);
    final String[] names={"heat","flood-low","flood-mid","flood-full","wave-left","wave-right","wave-steady","leak","crate","shark","typhoon","bailed-dry"};
    GameSession fixture;int frame;float lastWater;
    Field field(Class<?> type,String name)throws Exception{Field f=type.getDeclaredField(name);f.setAccessible(true);return f;}
    void set(String name,Object value)throws Exception{field(FifthTideGame.class,name).set(game,value);}
    Object get(String name)throws Exception{return field(FifthTideGame.class,name).get(game);}
    @SuppressWarnings("unchecked")
    void setup(int group)throws Exception{
        fixture=new GameSession(73);fixture.startDay();set("session",fixture);set("title",false);set("playerX",0f);set("playerZ",-5f);set("yaw",180f);set("pitch",-20f);set("steadyCamera",group==6);
        List<Hazard> hazards=(List<Hazard>)field(GameSession.class,"activeHazards").get(fixture);
        if(group==0){fixture.fisherman().heatStatus().expose(82);hazards.add(new HeatwaveHazard(901));}
        if(group>=1&&group<=3)fixture.boat().addWater(group==1?15:group==2?55:99);
        if(group>=4&&group<=6){WaveHazard wave=new WaveHazard(902,1,group==5?-1:1);field(WaveHazard.class,"tilt").set(wave,.73f);field(WaveHazard.class,"remaining").set(wave,8f);hazards.add(wave);}
        if(group==11)fixture.boat().addWater(75);
        if(group==7)hazards.add(new LeakHazard(903,-3,-1,1));
        if(group==8)hazards.add(new CrateHazard(904,fixture.boat().crate()));
        if(group==9)hazards.add(new SharkHazard(905,-5,-3));
        if(group==10){hazards.add(new TyphoonHazard(906,5));fixture.boat().addWater(70);}
    }
    public void create(){game.create();game.resize(1280,720);}
    void capture(String name){Pixmap p=ScreenUtils.getFrameBufferPixmap(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());PixmapIO.writePNG(Gdx.files.local("build/disaster-graphics-check/"+name+".png"),p,-1,true);p.dispose();}
    public void render(){try{
        int group=frame/45,pose=frame%45;
        if(pose==0)setup(group);
        if(group==11&&pose==20)fixture.bailWater(10);
        game.render();
        if(pose==40){
            SceneState scene=(SceneState)get("scene");Object world=get("world");
            if(group>=1&&group<=3){
                ModelInstance water=(ModelInstance)field(world.getClass(),"floodPlane").get(world);
                float height=water.transform.getTranslation(new Vector3()).y;
                if(height<=lastWater)throw new AssertionError("Water did not rise monotonically");
                if(group==3&&height<1.95f)throw new AssertionError("Full water did not reach rails");
                lastWater=height;System.out.println(names[group]+" waterHeight="+height+" flood="+scene.flood);
            }
            if(group>=4&&group<=6){
                float heel=field(world.getClass(),"boatHeel").getFloat(world);
                if(Math.abs(heel)<15)throw new AssertionError("Hazard bank too small");
                if(group==5&&heel>0||group!=5&&heel<0)throw new AssertionError("Wrong bank side");
                if(group==6){PerspectiveCamera source=(PerspectiveCamera)get("camera"),rendered=(PerspectiveCamera)field(world.getClass(),"renderCamera").get(world);if(!rendered.up.equals(source.up))throw new AssertionError("Steady horizon moved");}
                System.out.println(names[group]+" heel="+heel+" steady="+scene.steadyCamera);
            }
            if(group==11&&scene.flood>0)throw new AssertionError("Bailing did not clear visual flooding");
            capture(names[group]);
            if(fixture.phase()!=GameSession.Phase.PLAYING)throw new AssertionError("Fixture unexpectedly failed");
        }
        if(++frame==names.length*45){System.out.println("PASS real HUD: heat, three flood levels, both wave sides, steady bank, leak, crate, shark, typhoon and bailing");Gdx.app.exit();}
    }catch(Exception e){throw new RuntimeException(e);}}
    public void dispose(){game.dispose();}
    public static void main(String[] args){Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fifth Tide disaster graphics verification");c.setWindowedMode(1280,720);c.disableAudio(true);c.useVsync(true);c.setForegroundFPS(60);new Lwjgl3Application(new DisasterHudCheck(),c);}
}
