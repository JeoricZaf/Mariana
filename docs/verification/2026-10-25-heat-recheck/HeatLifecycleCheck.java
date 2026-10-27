package com.fifthtide.model;
import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.utils.ScreenUtils;
import com.fifthtide.*;
import com.fifthtide.render.SceneState;
import java.nio.file.Path;
import java.lang.reflect.*;
import java.util.*;

public class HeatLifecycleCheck extends ApplicationAdapter {
    final FifthTideGame game=new FifthTideGame(Path.of("build/heat-effect-recheck/save.properties"),Path.of("build/heat-effect-recheck"),false,true);
    GameSession fixture;int frames;
    Field field(Class<?> type,String name)throws Exception{Field f=type.getDeclaredField(name);f.setAccessible(true);return f;}
    void set(String name,Object value)throws Exception{field(FifthTideGame.class,name).set(game,value);}
    SceneState scene()throws Exception{return (SceneState)field(FifthTideGame.class,"scene").get(game);}
    public void create(){game.create();game.resize(1280,720);try{
        fixture=new GameSession(73);fixture.startDay();set("session",fixture);set("title",false);set("playerX",-2.7f);set("playerZ",.4f);set("yaw",-69f);set("pitch",-17f);
    }catch(Exception e){throw new RuntimeException(e);}}
    void capture(String name)throws Exception{
        if(Math.abs(scene().heat-fixture.heat()/100)>1e-6f)throw new AssertionError("Heat snapshot mismatch");
        Pixmap p=ScreenUtils.getFrameBufferPixmap(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());PixmapIO.writePNG(Gdx.files.local("build/heat-effect-recheck/"+name+".png"),p,-1,true);p.dispose();
        System.out.println(name+" heat="+fixture.heat()+" sceneHeat="+scene().heat+" heatwave="+scene().heatwave);
    }
    void heatTo(float amount){int guard=0;while(fixture.heat()<amount&&guard++<800)fixture.tick(.05f,-2.7f,.4f,false);if(fixture.heat()<amount||fixture.phase()!=GameSession.Phase.PLAYING)throw new AssertionError("Natural heat buildup failed");}
    @SuppressWarnings("unchecked") public void render(){try{
        game.render();frames++;
        if(frames==2){capture("no-heat");((List<Hazard>)field(GameSession.class,"activeHazards").get(fixture)).add(new HeatwaveHazard(901));}
        if(frames==5){capture("heat-onset");if(!scene().heatwave)throw new AssertionError("No heatwave warning effect");heatTo(30);}
        if(frames==8){capture("heat-30");heatTo(70);}
        if(frames==11){capture("heat-70");heatTo(90);}
        if(frames==14){capture("heat-90");set("playerX",0f);set("playerZ",2.5f);int guard=0;while((fixture.heat()>0||fixture.hazards().stream().anyMatch(h->h.type()==Hazard.Type.HEATWAVE))&&guard++<400)fixture.tick(.05f,0,2.5f,true);}
        if(frames==17){capture("cooled-in-shade");if(scene().heat>.02f||scene().heatwave)throw new AssertionError("Heat effect persists after recovery");System.out.println("PASS real HUD: onset, natural exposure to 30/70/90 percent, shade recovery and effect clearing");Gdx.app.exit();}
    }catch(Exception e){throw new RuntimeException(e);}}
    public void dispose(){game.dispose();}
    public static void main(String[] args){Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fifth Tide heat lifecycle verification");c.setWindowedMode(1280,720);c.disableAudio(true);c.useVsync(true);c.setForegroundFPS(60);new Lwjgl3Application(new HeatLifecycleCheck(),c);}
}
