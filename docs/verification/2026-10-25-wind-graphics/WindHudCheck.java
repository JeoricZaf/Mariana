package com.fifthtide.model;
import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.utils.ScreenUtils;
import com.fifthtide.*;
import com.fifthtide.render.SceneState;
import java.nio.file.*;
import java.lang.reflect.*;
import java.util.*;

public class WindHudCheck extends ApplicationAdapter {
    final FifthTideGame game=new FifthTideGame(Path.of("build/wind-graphics-check/save.properties"),Path.of("build/wind-graphics-check"),false,true);
    GameSession fixture;int frames;
    Field field(Class<?> type,String name)throws Exception{Field f=type.getDeclaredField(name);f.setAccessible(true);return f;}
    void set(String name,Object value)throws Exception{field(FifthTideGame.class,name).set(game,value);}
    SceneState scene()throws Exception{return (SceneState)field(FifthTideGame.class,"scene").get(game);}
    public void create(){game.create();game.resize(1280,720);try{
        fixture=new GameSession(73);fixture.startDay();set("session",fixture);set("title",false);set("playerX",-2.7f);set("playerZ",.4f);set("yaw",-69f);set("pitch",-17f);
    }catch(Exception e){throw new RuntimeException(e);}}
    void capture(String name){Pixmap p=ScreenUtils.getFrameBufferPixmap(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());PixmapIO.writePNG(Gdx.files.local("build/wind-graphics-check/"+name+".png"),p,-1,true);p.dispose();}
    public void render(){try{
        game.render();frames++;
        if(frames==2){
            if(!scene().rodVisible||!fixture.gearAvailable())throw new AssertionError("Rod missing before wind");
            capture("before-wind");
            ((List<Hazard>)field(GameSession.class,"activeHazards").get(fixture)).add(new WindHazard(999,-3,.4f));
        }
        if(frames==12){
            if(scene().wind<=0||!scene().rodVisible)throw new AssertionError("Warning gust missing or hides rod too early");
            capture("wind-warning");fixture.tick(4.6f,-2.7f,.4f,false);
        }
        if(frames==24){
            if(fixture.gearAvailable()||scene().rodVisible||!scene().gearLoose||scene().wind<.99f)throw new AssertionError("Displaced rod still visible or strong wind missing");
            capture("wind-rod-displaced");System.out.println("PASS warning keeps rod; displacement hides rod and drives full-strength screen gusts");
            fixture.recoverGear(1.7f);
        }
        if(frames==35){
            if(!fixture.gearAvailable()||!scene().rodVisible||scene().gearLoose||scene().wind!=0)throw new AssertionError("Recovered rod not restored or event wind remains");
            capture("rod-recovered");System.out.println("PASS recovery restores rod and clears event gusts");Gdx.app.exit();
        }
    }catch(Exception e){throw new RuntimeException(e);}}
    public void dispose(){game.dispose();}
    public static void main(String[] args){Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fifth Tide wind graphics verification");c.setWindowedMode(1280,720);c.disableAudio(true);c.useVsync(true);c.setForegroundFPS(60);new Lwjgl3Application(new WindHudCheck(),c);}
}
