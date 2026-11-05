package com.fifthtide;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.*;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.lwjgl.opengl.GL43.*;

/** Hidden real-game regression for a drawable disappearing during display changes. */
public final class ZeroBackbufferGpuChecks extends ApplicationAdapter {
    private FifthTideGame game;

    private Object field(String name) throws Exception {
        Field field=FifthTideGame.class.getDeclaredField(name);field.setAccessible(true);return field.get(game);
    }
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}

    @Override public void create() {
        try {
            Path root=Files.createTempDirectory(Files.createDirectories(Path.of("build/verification/2026-11-05-play-crash")),"gpu-");
            game=new FifthTideGame(root.resolve("save.properties"),root,false,true);
            game.create();
        } catch(Exception failure){throw new IllegalStateException(failure);}
    }
    @Override public void render() {
        try {
            int width=Gdx.graphics.getBackBufferWidth(),height=Gdx.graphics.getBackBufferHeight();
            game.resize(Gdx.graphics.getWidth(),Gdx.graphics.getHeight());
            glViewport(0,0,width,height);game.render();
            int frame=(int)field("frame");
            Field bw=Lwjgl3Graphics.class.getDeclaredField("backBufferWidth"),bh=Lwjgl3Graphics.class.getDeclaredField("backBufferHeight");
            bw.setAccessible(true);bh.setAccessible(true);
            try {
                for(int[] size:new int[][]{{0,0},{0,height},{width,0}}) {
                    bw.setInt(Gdx.graphics,size[0]);bh.setInt(Gdx.graphics,size[1]);
                    glViewport(0,0,size[0],size[1]);
                    game.render();
                    check((int)field("frame")==frame,"Unavailable drawable must skip the whole frame");
                    check(glGetError()==GL_NO_ERROR,"Unavailable drawable must not allocate invalid GPU targets");
                }
            } finally {bw.setInt(Gdx.graphics,width);bh.setInt(Gdx.graphics,height);}
            glViewport(0,0,width,height);game.render();
            check((int)field("frame")==frame+1,"Rendering must resume when the drawable returns");
            check(glGetError()==GL_NO_ERROR,"Recovered frame must have no GPU errors");
            System.out.println("PASS zero backbuffer: 0x0, zero width, zero height skipped; normal rendering resumed");
            Gdx.app.exit();
        } catch(Exception failure){throw new IllegalStateException(failure);}
    }
    @Override public void dispose(){if(game!=null)game.dispose();}
    public static void main(String[] args) {
        var config=new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(960,540);config.setInitialVisible(false);config.disableAudio(true);
        config.useVsync(false);config.setForegroundFPS(0);config.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new ZeroBackbufferGpuChecks(),config);
    }
}
