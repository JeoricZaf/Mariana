package com.fifthtide;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.fifthtide.render.WaterLod;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;

/** Run twice with an isolated user.home: first "set", then "verify". */
public final class WaterSettingsGpuChecks extends ApplicationAdapter {
    private final boolean set;
    private FifthTideGame game;
    private int frame;
    private Input actual,proxy;

    private WaterSettingsGpuChecks(boolean set) { this.set=set; }
    @Override public void create() {
        game=new FifthTideGame(Path.of("build/verification/water-settings/save.properties"),
                Path.of("build/verification/water-settings/captures"),false,true);
        game.create();game.resize(1280,720);
        if(set && java.nio.file.Files.exists(Path.of("build/verification/water-settings/settings.properties")))
            throw new AssertionError("Set test requires an empty isolated profile");
        actual=Gdx.input;
        proxy=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},(proxy,method,args)->{
            if(set && frame<4) {
                if(method.getName().equals("getX"))return switch(frame){case 0->100;case 1->420;case 2->250;default->220;};
                if(method.getName().equals("getY"))return switch(frame){case 0->590;case 1->132;case 2->335;default->625;};
                if(method.getName().equals("isButtonJustPressed"))return (int)args[0]==Input.Buttons.LEFT;
            }
            try {return method.invoke(actual,args);} catch(InvocationTargetException e) {throw e.getCause();}
        });
    }
    @Override public void render() {
        Gdx.input=proxy;game.render();Gdx.input=actual;
        if(++frame >= (set?5:1)) {
            try {
                var field=FifthTideGame.class.getDeclaredField("waterLod");field.setAccessible(true);
                if(field.get(game)!=WaterLod.HIGH)throw new AssertionError("Water detail was not "+(set?"selected in Options":"restored"));
            } catch(ReflectiveOperationException e) {throw new IllegalStateException(e);}
            System.out.println("PASS water settings "+(set?"UI selection":"persistence"));
            Gdx.app.exit();
        }
    }
    @Override public void dispose() {game.dispose();}
    public static void main(String[] args) {
        var config=new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(1280,720);config.setInitialVisible(false);config.disableAudio(true);
        config.useVsync(false);config.setForegroundFPS(0);
        new Lwjgl3Application(new WaterSettingsGpuChecks(args[0].equals("set")),config);
    }
}
