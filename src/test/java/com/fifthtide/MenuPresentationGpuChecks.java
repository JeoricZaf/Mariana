package com.fifthtide;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.fifthtide.ui.GameHud;
import java.lang.reflect.*;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11.*;

/** Real menu pixels and native cursor ownership, with an isolated campaign. */
public final class MenuPresentationGpuChecks extends ApplicationAdapter {
    private FifthTideGame game;
    private int frame;
    private boolean rendering;
    private Object field(String name) throws Exception {
        Field f=FifthTideGame.class.getDeclaredField(name);f.setAccessible(true);return f.get(game);
    }
    private void call(String name) throws Exception {
        Method m=FifthTideGame.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(game);
    }
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static Input pointer(Input original,int x,int y,boolean clicked){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class[]{Input.class},(proxy,method,args)->{
            if(method.getName().equals("getX"))return x;
            if(method.getName().equals("getY"))return y;
            if(method.getName().equals("isButtonJustPressed"))return clicked&&(int)args[0]==Input.Buttons.LEFT;
            return method.invoke(original,args);
        });
    }
    @Override public void create(){
        try {
            Path root=Files.createTempDirectory(Files.createDirectories(Path.of("build/verification/2026-11-05-fullscreen")),"menus-");
            game=new FifthTideGame(root.resolve("save.properties"),root,false,true);game.create();
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    @Override public void resize(int w,int h){if(game!=null)game.resize(w,h);}
    private void checkBackdrop() throws Exception {
        GameHud hud=(GameHud)field("hud");
        for(boolean title:new boolean[]{false,true}) {
            glDisable(GL_DEPTH_TEST);glClearColor(1,1,1,1);glClear(GL_COLOR_BUFFER_BIT);
            hud.begin();
            if(title)hud.horizontalGradient(0,0,850,720,GameHud.INK,.98f,0);
            else hud.sheet(250,40,780,640);
            hud.end();
            Pixmap image=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
            try {
                int x=title?image.getWidth()/4:image.getWidth()-2,center=image.getPixel(x,image.getHeight()/2);
                check(center!=0xffffffff,"Menu backdrop tints the scene");
                check(image.getPixel(x,1)==center&&image.getPixel(x,image.getHeight()-2)==center,
                        "Menu tint must reach top and bottom on "+image.getWidth()+"x"+image.getHeight());
                if(!title)check(image.getPixel(1,image.getHeight()/2)==center,"Menu tint must reach both sides");
            }finally{image.dispose();}
        }
        int w=Gdx.graphics.getWidth(),h=Gdx.graphics.getHeight();
        float scale=Math.min(w/1280f,h/720f);
        Input original=Gdx.input;
        Gdx.input=pointer(original,Math.round(w/2f+(120-640)*scale),Math.round(h/2f-(200-360)*scale),true);
        try {
            hud.begin();boolean hit=hud.button("Check","",100,180,40,40,true,false);hud.end();
            check(hit,"Mouse hits centered menu buttons on "+w+"x"+h);
        }finally{Gdx.input=original;}
    }
    @Override public void render(){
        if(rendering)return;rendering=true;
        try {
            if(frame==1)Gdx.graphics.setWindowedMode(1200,540);
            if(frame==2)Gdx.graphics.setWindowedMode(1024,768);
            if(frame==3)Gdx.graphics.setWindowedMode(960,540);
            if(frame==4)Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
            game.render();
            long window=((Lwjgl3Graphics)Gdx.graphics).getWindow().getWindowHandle();
            if(frame<=4)checkBackdrop();
            if(frame==4){
                check(glfwGetInputMode(window,GLFW_CURSOR)==GLFW_CURSOR_HIDDEN,"Fullscreen menu uses the drawn cursor");
            }
            if(frame==5){
                glClearColor(0,0,0,1);glClear(GL_COLOR_BUFFER_BIT);
                Input original=Gdx.input;
                Gdx.input=pointer(original,Gdx.graphics.getWidth()/2,10,false);
                try {GameHud hud=(GameHud)field("hud");hud.begin();hud.end();}
                finally {Gdx.input=original;}
                Pixmap image=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
                int lit=0;
                try {for(int y=image.getHeight()-60;y<image.getHeight();y++)for(int x=image.getWidth()/2;x<image.getWidth()/2+40;x++)if((image.getPixel(x,y)>>>8)!=0)lit++;}
                finally{image.dispose();}
                check(lit>20,"Drawn menu cursor remains visible above the 16:9 layout");
                call("newGame");call("beginDay");
            }
            if(frame==6){check(glfwGetInputMode(window,GLFW_CURSOR)==GLFW_CURSOR_DISABLED,"Playing captures mouse look");call("openSettings");}
            if(frame==7){check(glfwGetInputMode(window,GLFW_CURSOR)==GLFW_CURSOR_HIDDEN,"Options release fullscreen cursor");call("closeSettings");}
            if(frame==8){check(glfwGetInputMode(window,GLFW_CURSOR)==GLFW_CURSOR_DISABLED,"Closing options restores mouse look");call("returnToTitle");}
            if(frame==9){check(glfwGetInputMode(window,GLFW_CURSOR)==GLFW_CURSOR_HIDDEN,"Title releases mouse look");Gdx.graphics.setWindowedMode(960,600);}
            if(frame==10){check(glfwGetInputMode(window,GLFW_CURSOR)==GLFW_CURSOR_NORMAL,"Windowed menus restore native cursor");System.out.println("PASS menu edges at 16:10, ultrawide, 4:3, 16:9; fullscreen cursor pixels and menu/play ownership");Gdx.app.exit();}
            check(glGetError()==GL_NO_ERROR,"No GPU errors at frame "+frame);frame++;
        }catch(Exception e){throw new IllegalStateException(e);}finally{rendering=false;}
    }
    @Override public void dispose(){if(game!=null)game.dispose();}
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();c.setWindowedMode(960,600);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);c.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new MenuPresentationGpuChecks(),c);
    }
}
