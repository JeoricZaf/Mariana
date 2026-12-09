package com.mariana;

import com.badlogic.gdx.*;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.mariana.debug.ScriptedInput;
import com.mariana.model.*;
import com.mariana.render.*;
import com.mariana.ui.*;
import java.lang.reflect.*;
import java.nio.file.*;

/** Isolated real-render checks for sky casts, click input, and clearing-weather flash/audio routing. */
public final class FishingWeatherGpuChecks extends ApplicationAdapter {
    private MarianaGame game;
    private Path root;
    private static void check(boolean value,String message) {if(!value)throw new AssertionError(message);}
    private static Field field(Class<?> type,String name) throws Exception {Field f=type.getDeclaredField(name);f.setAccessible(true);return f;}
    private Object get(String name) throws Exception {return field(MarianaGame.class,name).get(game);}
    private void call(String name) throws Exception {var m=MarianaGame.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(game);}
    private void weather(float dt) throws Exception {var m=MarianaGame.class.getDeclaredMethod("updateWeather",float.class);m.setAccessible(true);m.invoke(game,dt);}
    private void capture(String name) {var p=Pixmap.createFromFrameBuffer(0,0,960,540);PixmapIO.writePNG(Gdx.files.absolute(root.resolve(name+".png").toAbsolutePath().toString()),p,-1,true);p.dispose();}
    @Override public void create() {
        try {
            root=java.nio.file.Files.createTempDirectory(java.nio.file.Files.createDirectories(Path.of("build/verification/fishing-weather")),"run-");
            game=new MarianaGame(root.resolve("save.properties"),root,false,true,false,null,new SettingsStore(root.resolve("settings.properties")),new GameSettings().with(GameSettings.Key.MSAA,0));
            game.create();game.resize(960,540);call("newGame");call("beginDay");call("updateScene");
            var world=(WorldRenderer)get("world");var camera=(PerspectiveCamera)get("camera");var scene=(SceneState)get("scene");
            camera.direction.set(-.7f,.7f,0).nor();camera.update();
            check(world.clearCastAim(camera),"Sky view permits an arcing cast");
            GameSession session=(GameSession)get("session");
            check(session.beginCast(0,.4f,true),"Sky cast begins");session.tick(.6f,0,.4f,true);
            check(session.releaseCast(-.7f,.7f,0,world.clearCastAim(camera)),"Sky cast releases into the ocean");session.cancelFishing();
            camera.direction.set(-1,-.15f,0).nor();camera.update();
            var hud=(GameHud)get("hud");
            // Use a real hooked fish and replace only its randomized challenge to test physical click edges.
            session=GameSession.startStory(27,2);session.skipMorning();
            FishView fish=session.fish().get(0);float z=Math.max(-3,Math.min(3.2f,fish.z()));
            check(session.beginCast(0,z,BoatDeck.shade(0,z)),"Click fixture starts cast");
            float distance=(float)Math.hypot(fish.x(),fish.z()-z);
            session.tick(Math.max(.001f,(distance-4.5f)/7*1.2f),0,z,true);
            check(session.releaseCast(fish.x(),-.3f,fish.z()-z,true),"Click fixture releases");
            for(int i=0;i<700&&session.fishing().state()!=FishingState.HOOKED;i++)session.tick(.05f,0,z,true);
            check(session.fishing().state()==FishingState.HOOKED,"Living fish is hooked for click check");
            Object line=field(GameSession.class,"fishingLine").get(session);
            var ctor=FishingChallenge.class.getDeclaredConstructor(FishingChallenge.Mode.class,int.class,int.class);ctor.setAccessible(true);
            field(FishingLine.class,"challenge").set(line,ctor.newInstance(FishingChallenge.Mode.MASH,0,0));
            field(MarianaGame.class,"session").set(game,session);
            ScriptedInput input=new ScriptedInput();input.install();
            input.queue("press","SPACE");input.beginFrame(true);call("handleFishingChallenge");input.endFrame();
            check(session.fishing().challenge().presses()==0,"Space does not count as a rapid click");
            hud.begin();FishingChallengeHud.draw(hud,session.fishing(),new GameSettings());hud.end();capture("rapid-left-clicks");
            for(int i=0;i<6;i++) {input.queue("press","MOUSE_LEFT");input.beginFrame(true);call("handleFishingChallenge");input.endFrame();}
            check(session.catchCount()==1,"Six actual left-click edges land the hooked fish");input.close();
            // Record actual AudioDirector Sound.play calls while rendering the real clearing overlay.
            final int[] thunder={0};var originalAudio=Gdx.audio;
            try {
                Gdx.audio=(Audio)Proxy.newProxyInstance(Audio.class.getClassLoader(),new Class[]{Audio.class},(p,m,a)-> {
                    String name=((com.badlogic.gdx.files.FileHandle)a[0]).nameWithoutExtension();
                    return Proxy.newProxyInstance(Sound.class.getClassLoader(),new Class[]{Sound.class},(sp,sm,sa)-> {
                        if(sm.getName().equals("play")) {if(name.equals("thunder"))thunder[0]++;return 1L;}
                        if(sm.getName().equals("loop"))return 1L;return null;
                    });
                });
                ((AudioDirector)get("audio")).dispose();field(MarianaGame.class,"audio").set(game,new AudioDirector(false));
            } finally {Gdx.audio=originalAudio;}
            session=new GameSession(5234);session.startPracticeDay(5);session.startDay();
            field(GameSession.class,"elapsed").setFloat(session,field(DayConfig.class,"DAY_FIVE_STORM").getFloat(null)+.1f);
            field(MarianaGame.class,"session").set(game,session);call("updateScene");
            var transition=(WeatherTransition)get("weatherTransition");transition.reset();transition.update(0,.3f,.5f,false);
            for(int i=0;i<30;i++) {
                weather(.05f);scene.time+=.05f;
                if(i==0||i==4||i==12||i==29) {
                    world.render(camera,scene,.05f);hud.begin();hud.horizontalGradient(0,0,1280,720,Color.WHITE,transition.flash(),transition.flash());hud.end();
                    capture("clearing-"+i);
                    if(i==4) {var pixels=Pixmap.createFromFrameBuffer(0,0,960,540);int rgba=pixels.getPixel(480,270);pixels.dispose();check((rgba>>>24)>250&&((rgba>>>16)&255)>250&&((rgba>>>8)&255)>250,"Transition reaches a white screen before clearing");}
                    if(i==0)check(scene.rain>.45f&&scene.rain<.95f&&session.typhoonRain(),"Typhoon rain transitions in smoothly");
                }
            }
            check(thunder[0]==1,"Entering typhoon rain plays exactly one thunder sound");
            check(scene.rain>.94f&&transition.flash()==0,"Typhoon rain settles while the white overlay fades");
            check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"No GPU errors in the affected scenes");
            System.out.println("PASS sky casting, rapid left clicks, typhoon white transition and one thunder cue; captures "+root);Gdx.app.exit();
        } catch(Exception e) {throw new IllegalStateException(e);}
    }
    @Override public void dispose() {if(game!=null)game.dispose();}
    public static void main(String[] args) {var config=new Lwjgl3ApplicationConfiguration();config.setWindowedMode(960,540);config.setInitialVisible(false);config.disableAudio(true);config.useVsync(false);config.setForegroundFPS(0);config.setBackBufferConfig(8,8,8,8,24,8,0);new Lwjgl3Application(new FishingWeatherGpuChecks(),config);}
}
