package com.mariana;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.mariana.debug.HudInventory;
import com.mariana.model.*;
import com.mariana.ui.GameHud;
import java.nio.file.Files;
import java.nio.file.Path;
import static com.mariana.model.GameSettings.Key.*;
import static org.lwjgl.opengl.GL43.*;

/** Real menu clicks, preference transactions and world/HUD captures, using an isolated profile. */
public final class PixelFilterIntegrationChecks extends ApplicationAdapter {
    private MarianaGame game;
    private SettingsStore store;
    private final HudInventory inventory=new HudInventory();
    private Input original,proxy;
    private int mouseX=-1,mouseY=-1;
    private boolean clicking,running;
    private Path root;
    private Object field(String name) throws Exception {
        var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);return f.get(game);
    }
    private void call(String name) throws Exception {
        var m=MarianaGame.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(game);
    }
    private SettingsEdit edit() throws Exception {return (SettingsEdit)field("settingsEdit");}
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    @Override public void create(){
        try {
            root=Files.createTempDirectory(Files.createDirectories(Path.of("build/verification/pixel-filter")),"menu-");
            store=new SettingsStore(root.resolve("settings.properties"));
            GameSettings initial=new GameSettings().withDisplay(new GameSettings.Display(false,
                Gdx.graphics.getWidth(),Gdx.graphics.getHeight(),0,0));
            store.save(initial);
            game=new MarianaGame(root.resolve("save.properties"),root,false,true,false,null,store,initial);
            game.create();((GameHud)field("hud")).inventory(inventory);
            var practice=MarianaGame.class.getDeclaredMethod("startPractice",int.class);
            practice.setAccessible(true);practice.invoke(game,2);((GameSession)field("session")).startDay();
            original=Gdx.input;
            proxy=(Input)java.lang.reflect.Proxy.newProxyInstance(Input.class.getClassLoader(),new Class[]{Input.class},(p,m,a)->{
                return switch(m.getName()){
                    case "getX" -> mouseX;case "getY" -> mouseY;
                    case "isButtonJustPressed" -> clicking&&(int)a[0]==Input.Buttons.LEFT;
                    case "isKeyJustPressed","isKeyPressed","isButtonPressed" -> false;
                    default -> {try{yield m.invoke(original,a);}catch(java.lang.reflect.InvocationTargetException e){throw e.getCause();}}
                };
            });
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    private void draw(){
        Gdx.input=proxy;try{game.render();}finally{Gdx.input=original;}
        check(glGetError()==GL_NO_ERROR,"Game frame has no GPU errors");
    }
    private void click(String label){
        var b=inventory.resolve(label);mouseX=(int)b.get("x")+(int)b.get("w")/2;mouseY=(int)b.get("y")+(int)b.get("h")/2;
        clicking=true;try{draw();}finally{clicking=false;}draw();
    }
    private void capture(String name){
        Pixmap p=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try{PixmapIO.writePNG(Gdx.files.absolute(root.resolve(name+".png").toAbsolutePath().toString()),p,-1,true);}finally{p.dispose();}
    }
    private void checkWorldResolution() throws Exception {
        GameSettings s=(GameSettings)field("preferences");Object world=field("world");
        var materialField=world.getClass().getDeclaredField("waterMaterial");materialField.setAccessible(true);
        Object material=materialField.get(world);
        for(String dimension:new String[]{"width","height"}){
            var f=material.getClass().getDeclaredField(dimension);f.setAccessible(true);
            int output=dimension.equals("width")?Gdx.graphics.getBackBufferWidth():Gdx.graphics.getBackBufferHeight();
            check(f.getInt(material)==s.worldPixels(output),"Water capture follows the reduced world resolution");
        }
        var targetField=world.getClass().getDeclaredField("worldTarget");targetField.setAccessible(true);
        Object target=targetField.get(world);var failed=target.getClass().getDeclaredField("failed");failed.setAccessible(true);
        check(!failed.getBoolean(target),"Pixel renderer did not silently fall back to native resolution");
    }
    @Override public void render(){
        if(running)return;running=true;
        try {
            draw();capture("world-off");call("openSettings");draw();click("Graphics");capture("menu-off");
            int bold=PIXEL_FILTER.choices().length-1;
            for(int level=1;level<=bold;level++){
                click("Pixel filter:");
                check(edit().draft().get(PIXEL_FILTER)==level,"Click advances filter level");
                check(((GameSettings)field("preferences")).get(PIXEL_FILTER)==level-1,"Draft does not apply early");
                click("Apply");
                check(!edit().trial(),"Filter applies immediately without display confirmation");
                check(new SettingsStore(root.resolve("settings.properties")).load().get(PIXEL_FILTER)==level,"Filter persists on disk");
                check(((GameSettings)field("preferences")).get(PIXEL_FILTER)==level,"Apply updates renderer preferences");
                call("closeSettings");draw();checkWorldResolution();capture("world-"+level);
                var hud=(GameHud)field("hud");var v=GameHud.class.getDeclaredField("viewport");v.setAccessible(true);
                var vp=(com.badlogic.gdx.utils.viewport.Viewport)v.get(hud);int[] actual=new int[4];glGetIntegerv(GL_VIEWPORT,actual);
                check(actual[2]==com.badlogic.gdx.graphics.glutils.HdpiUtils.toBackBufferX(vp.getScreenWidth())
                    &&actual[3]==com.badlogic.gdx.graphics.glutils.HdpiUtils.toBackBufferY(vp.getScreenHeight()),"HUD keeps native viewport");
                call("openSettings");draw();
            }
            capture("menu-bold");click("Pixel filter:");check(edit().draft().get(PIXEL_FILTER)==0,"Bold cycles to Off");
            click("Cancel / Back");check(((GameSettings)field("preferences")).boldPixels(),"Cancel preserves applied Bold");
            call("openSettings");draw();click("Reset defaults");check(edit().draft().get(PIXEL_FILTER)==0,"Reset stages Off");
            click("Cancel / Back");check(store.load().boldPixels(),"Cancelled reset does not overwrite preferences");
            call("openSettings");draw();click("Pixel filter:");click("Apply");call("closeSettings");draw();
            check(store.load().get(PIXEL_FILTER)==0,"Off applies and persists");capture("world-off-restored");
            System.out.println("PASS pixel filter menu: cycling, Apply, Cancel, reset/cancel, disk reload, native HUD, Off; captures: "+root);
            Gdx.app.exit();
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    @Override public void resize(int width,int height){if(game!=null)game.resize(width,height);}
    @Override public void dispose(){if(game!=null)game.dispose();if(original!=null)Gdx.input=original;}
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,4,3);
        c.setWindowedMode(Integer.getInteger("pixel.width",1280),Integer.getInteger("pixel.height",720));
        c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);
        c.setBackBufferConfig(8,8,8,8,24,8,Integer.getInteger("pixel.samples",4));
        new Lwjgl3Application(new PixelFilterIntegrationChecks(),c);
    }
}
