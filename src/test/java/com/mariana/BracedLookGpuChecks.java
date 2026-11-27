package com.mariana;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Vector3;
import com.mariana.debug.ScriptedInput;
import com.mariana.input.MouseLookFilter;
import com.mariana.model.BoatDeck;
import com.mariana.model.GameSession;
import com.mariana.model.GameSettings;
import com.mariana.model.Hazard;
import com.mariana.model.SettingsStore;
import com.mariana.model.WaveHazard;
import com.mariana.render.SceneState;
import com.mariana.render.WorldRenderer;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

/** Virtual-device checks of held bracing with yaw-only look and matching rendered aim. */
public final class BracedLookGpuChecks extends ApplicationAdapter {
    private MarianaGame game;
    private ScriptedInput input;

    private static void check(boolean value,String message) {if(!value)throw new AssertionError(message);}
    private static Field field(String name) throws Exception {
        Field result=MarianaGame.class.getDeclaredField(name);result.setAccessible(true);return result;
    }
    private Object get(String name) throws Exception {return field(name).get(game);}
    private void call(String name) throws Exception {
        var method=MarianaGame.class.getDeclaredMethod(name);method.setAccessible(true);method.invoke(game);
    }
    private void step() throws Exception {
        ((MouseLookFilter)get("mouseLook")).advance(.05f);
        var update=MarianaGame.class.getDeclaredMethod("updateGameplay",float.class);update.setAccessible(true);
        input.beginFrame(true);
        try {update.invoke(game,.05f);}finally{input.endFrame();}
    }

    @Override public void create() {
        try {
            Path root=Files.createTempDirectory(Files.createDirectories(Path.of("build/verification/braced-look")),"run-");
            game=new MarianaGame(root.resolve("save.properties"),root,false,true,false,null,
                new SettingsStore(root.resolve("settings.properties")),new GameSettings().with(GameSettings.Key.MSAA,0));
            game.create();game.resize(960,540);call("newGame");
            GameSession session=(GameSession)get("session");session.startPracticeDay(2);call("beginDay");
            session.developerSpawn(Hazard.Type.WAVE);
            input=new ScriptedInput();input.install();field("scriptedInput").set(game,input);
            for(int i=0;i<6;i++)step();
            input.queue("hold","E");step();
            check(session.waveBraced(),"Held E starts bracing");
            PerspectiveCamera camera=(PerspectiveCamera)get("camera");
            float pitch=(float)get("pitch"),vertical=camera.direction.y;
            input.queue("look","600 300");input.queue("hold","W");input.queue("press","SPACE");step();
            check(camera.direction.x>.9f,"Horizontal look turns toward the starboard waves");
            check((float)get("pitch")==pitch&&Math.abs(camera.direction.y-vertical)<.00001f,
                "Braced look ignores vertical motion and retains its fixed viewing pitch");
            check((float)get("playerX")==WaveHazard.BRACE_X&&(float)get("playerZ")==WaveHazard.BRACE_Z
                &&(float)get("jumpHeight")==0f,"Walking and jumping cannot move a braced player");
            input.queue("look","-1200 -600");step();
            check(camera.direction.x<-.9f,"Horizontal look turns toward the port waves");
            SceneState scene=(SceneState)get("scene");
            scene.time=.1f;scene.dayProgress=.5f;scene.braceAmount=1f;scene.counterbalanceLean=18f;
            scene.balanceSide=session.balanceSide();scene.waveAge=session.waveElapsed();scene.wavePortMask=session.wavePortMask();
            WorldRenderer renderer=(WorldRenderer)get("world");renderer.resize(960,540);renderer.render(camera,scene,.05f);
            check(renderer.debugDirection().epsilonEquals(camera.direction,.00001f),"Rendered wave view preserves the yawed gameplay heading");
            check(renderer.worldViewDirection(camera,new Vector3()).epsilonEquals(renderer.debugDirection(),.00001f),
                "Braced gameplay aim and rendered heading remain aligned");
            input.queue("release","W");input.queue("release","E");input.queue("look","10 100");step();
            check(!session.waveBraced()&&(float)get("pitch")!=pitch,"Releasing E restores ordinary vertical look");
            check(BoatDeck.contains((float)get("playerX"),(float)get("playerZ")),"Released player remains on the deck");
            check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"No GPU error while looking around incoming waves");
            System.out.println("PASS braced port/starboard look, fixed pitch and body, matching render aim, and normal look after release");
            Gdx.app.exit();
        } catch(Exception e) {throw new IllegalStateException(e);}
    }

    @Override public void dispose() {if(game!=null)game.dispose();}
    public static void main(String[] args) {
        var config=new Lwjgl3ApplicationConfiguration();config.setWindowedMode(960,540);config.setInitialVisible(false);
        config.disableAudio(true);config.useVsync(false);config.setForegroundFPS(0);config.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new BracedLookGpuChecks(),config);
    }
}
