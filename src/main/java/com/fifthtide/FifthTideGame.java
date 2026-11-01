package com.fifthtide;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import com.fifthtide.input.HeldInputGate;
import com.fifthtide.debug.*;
import java.util.LinkedHashMap;
import java.util.Map;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.BufferUtils;
import com.fifthtide.model.*;
import com.fifthtide.input.MouseLookFilter;
import com.fifthtide.input.FishingButtons;
import com.fifthtide.render.SceneState;
import com.fifthtide.render.WorldRenderer;
import com.fifthtide.ui.GameHud;
import java.io.IOException;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.glfw.GLFW;

import static com.fifthtide.ui.GameHud.*;

/** Coordinates domain objects, first-person input and presentation. */
public final class FifthTideGame extends ApplicationAdapter {
    private static final Color HEAT_RED=Color.valueOf("D52F28");
    private final Path savePath, captureDir;
    private final boolean smoke, startMuted;
    private final boolean debug;
    private final DebugScript script;
    private DebugController debugController;
    private DebugScriptRunner scriptRunner;
    private DebugEvidence evidence;
    private final DebugTelemetry telemetry=new DebugTelemetry();
    private boolean debugPanel=true, debugCapture;
    private long debugFrame;
    private WorldRenderer world;
    private GameHud hud;
    private AudioDirector audio;
    private PerspectiveCamera camera;
    private GameSession session;
    private final SceneState scene = new SceneState();
    private final Vector3 direction = new Vector3(), projection = new Vector3();
    private boolean title=true, paused=false, help=false, credits=false, hasSave=false, confirmNew=false;
    private final MouseLookFilter mouseLook = new MouseLookFilter();
    private final double[] cursorX = new double[1], cursorY = new double[1];
    private final FishingButtons fishingInput = new FishingButtons();
    private final HeldInputGate toolUse = new HeldInputGate();
    private Tool equippedTool = Tool.ROD;
    private int scrollSteps;
    private boolean chooseStage;
    private GameSession campaignSession;
    private FishingButtons.CastFrame fishingButtons;
    private static final Color SARDINE_BLUE=Color.valueOf("84b8d9"), ANCHOVY_SILVER=Color.valueOf("c0d4bf"),
        MACKEREL_BLUE=Color.valueOf("6dabc4");
    private float jumpHeight, jumpSpeed, castKick, reelKick, workAmount, spearKick;
    private Fish latestFish;
    private boolean steadyCamera=false, cursorCaptured=false;
    private float yaw=0, pitch=-7, playerX=0, playerZ=BoatDeck.SPAWN_Z, visualTime=0, walkTime=0, catchFlash=0, impact=0;
    private float sensitivity=.13f, toastTime=0;
    private String toast="", interaction="", interactionDetail="";
    private float interactionProgress=0;
    private int targetLeak=-1, targetShark=-1, seenCatch=0;
    private Action targetAction=Action.NONE;
    private FishingState lastFishing=FishingState.NONE;
    private GameSession.Phase previousPhase;
    private int frame=0, smokeHold=0, smokeCapturedDay=0, smokeRetries=0, lastThunderCycle=-1;
    private boolean previousWave=false;
    private boolean smokeQteCaptured=false, smokeStormCaptured=false;
    private boolean smokeHeatCaptured,smokeWindCaptured,smokeRainCaptured,smokeCatchCaptured,smokeNoonCaptured,smokeSunsetCaptured;
    private int smokeRodCaptured=-1;
    private boolean smokeSharkCaptured, smokeSpearCaptured, smokeSharkRepelled;
    private final java.util.EnumSet<Fish.Species> smokeFishCaptured=java.util.EnumSet.noneOf(Fish.Species.class);
    private final java.util.EnumSet<Fish.Species> smokeCaughtSpecies=java.util.EnumSet.noneOf(Fish.Species.class);
    private boolean smokeViewportLogged=false;
    private final IntBuffer smokeViewport;
    private boolean bailing=false;
    private final List<String> smokeEvents=new ArrayList<>();
    private enum Action { NONE, FISH, PATCH, PUMP, CRATE, SHELTER, GEAR, SPEAR }

    public FifthTideGame(Path savePath,Path captureDir,boolean smoke,boolean startMuted) {
        this(savePath,captureDir,smoke,startMuted,false,null);
    }
    public FifthTideGame(Path savePath,Path captureDir,boolean smoke,boolean startMuted,boolean debug,DebugScript script) {
        this.savePath=savePath;this.captureDir=captureDir;this.smoke=smoke;this.startMuted=startMuted;
        this.debug=debug;this.script=script;
        smokeViewport=smoke?BufferUtils.newIntBuffer(4):null;
    }
    @Override public void create() {
        camera=new PerspectiveCamera(75,Gdx.graphics.getWidth(),Gdx.graphics.getHeight());
        camera.near=.08f; camera.far=650;
        world=new WorldRenderer();hud=new GameHud();hud.resize(Gdx.graphics.getWidth(),Gdx.graphics.getHeight());
        audio=new AudioDirector(startMuted);
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override public boolean scrolled(float amountX,float amountY) {
                if(isPlaying()&&!title&&!paused&&!help&&!credits)scrollSteps+=Math.round(amountY);
                return true;
            }
        });
        if(!smoke&&!debug&&Files.isRegularFile(savePath)) {
            try { session=GameSession.load(savePath);hasSave=true; }
            catch(Exception e) { notifyPlayer("The saved voyage could not be read. New Game starts a fresh voyage."); }
        }
        if(debug) {
            debugController=new DebugController();
            evidence=new DebugEvidence(captureDir);
            scriptRunner=script==null?null:new DebugScriptRunner(script,debugController,captureDir);
            resetDebugScenario();
        }
        scene.day=1;scene.storm=.08f;
        Gdx.input.setCursorCatched(false);
        if (GLFW.glfwRawMouseMotionSupported())
            GLFW.glfwSetInputMode(windowHandle(), GLFW.GLFW_RAW_MOUSE_MOTION, GLFW.GLFW_TRUE);
        System.out.println("FIFTH TIDE ready | "+Gdx.gl.glGetString(GL20.GL_RENDERER));
    }

    @Override public void render() {
        if(!debug) { renderFrame(); return; }
        try { renderFrame(); }
        catch(Throwable failure) {
            try { evidence.crash(failure); if(scriptRunner!=null)scriptRunner.fail(failure); }
            catch(Exception reporting) { failure.addSuppressed(reporting); }
            failure.printStackTrace();
            System.exit(1);
        }
    }
    private void renderFrame() {
        frame++;
        if(debug)telemetry.recordFrame(Gdx.graphics.getDeltaTime()*1000.0);
        if(debug && scriptRunner!=null)scriptRunner.beforeFrame(this::resetDebugScenario);
        if(debug && scriptRunner==null)debugInput();
        float dt=debug ? debugController.clock().nextDelta(!paused&&!help&&!credits) : Math.min(Gdx.graphics.getDeltaTime(),.05f);
        if(!paused&&!help&&!credits)visualTime+=dt;
        if(!paused&&!help&&!credits) {catchFlash=Math.max(0,catchFlash-dt);castKick=Math.max(0,castKick-dt*2.8f);reelKick=Math.max(0,reelKick-dt*2f);spearKick=Math.max(0,spearKick-dt*2.5f);}
        impact=Math.max(0,impact-dt*1.4f);toastTime=Math.max(0,toastTime-dt);
        if(scriptRunner==null)globalInput();
        mouseLook.advance(dt);
        if(smoke)smokeAutomation();
        updateGameplay(dt);
        if(session!=null&&!title) {
            observeSession();
            updateScene();
        } else {
            scene.day=1;scene.storm=.12f;scene.dayProgress=.26f;scene.flood=0;
            scene.rain=0;scene.wind=0;scene.heat=0;scene.heatwave=false;scene.boatTilt=0;scene.balanceSide=0;scene.bailing=false;
            scene.fish=List.of();scene.leaks.clear();scene.sharks.clear();scene.waveWarning=0;scene.crateLoose=false;
        }
        boolean inWorld=!title&&session!=null&&session.phase()==GameSession.Phase.PLAYING;
        updateCamera(!inWorld);
        if(inWorld)findInteraction();
        scene.time=visualTime;scene.cinematic=!inWorld;scene.rodVisible=inWorld&&session.gearAvailable();
        scene.equippedTool=equippedTool.name();
        scene.selectedToolAvailable=!inWorld||session.toolAvailable(equippedTool);
        scene.spearEquipped=inWorld&&equippedTool==Tool.SPEAR&&session.toolAvailable(Tool.SPEAR);
        boolean typhoon=inWorld&&(session.dayNumber()==5||session.hazards().stream().anyMatch(h->h.type()==Hazard.Type.TYPHOON));
        scene.fogAmount=typhoon?MathUtils.clamp((scene.storm-.45f)/.5f,0,1):0;
        scene.spearKick=spearKick;
        scene.braceAmount=inWorld&&session.waveBraced()?1:0;
        scene.cameraBob=steadyCamera?0:(float)Math.sin(walkTime)*.015f;
        scene.steadyCamera=steadyCamera;
        scene.castKick=castKick;scene.reelKick=reelKick;scene.workAmount=workAmount;scene.catchAmount=MathUtils.clamp((catchFlash-1.2f)/1.8f,0,1);
        scene.catchSpecies=latestFish==null?0:latestFish.species().ordinal();
        if(debug)world.setDebugOverlays(debugController.overlay("spatial"),debugController.overlay("water"),debugController.overlay("fishing"));
        world.render(camera,scene,dt);
        if(debug)debugFrame++;
        if(smoke&&!verifySmokeViewport())return;
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        hud.begin();
        hud.setInteractive(!paused&&!help&&!credits);
        if(title)drawTitle();
        else if(session!=null) {
            switch(session.phase()) {
                case STORY -> drawStory();
                case PLAYING -> drawPlay();
                case DAY_END -> drawDayEnd();
                case SHOP -> drawShop();
                case FAILED -> drawFailed();
                case WON -> drawWon();
            }
        }
        if(paused&&!title) {hud.setInteractive(!help);drawPause();}
        if(help) {hud.setInteractive(true);drawHelp();}
        if(credits) {hud.setInteractive(true);drawCredits();}
        if(toastTime>0) {
            hud.panel(310,23,660,44,.94f);hud.centered("body",toast,640,51,13,PAPER);
        }
        if(debug)drawDebug();
        hud.end();
        if(debug)evidence.remember(debugSnapshot());
        if(debug && (debugCapture || (scriptRunner!=null && scriptRunner.captureReady()))) {
            Path captured=evidence.capture(debugSnapshot());
            debugCapture=false;
            if(scriptRunner!=null)scriptRunner.captured(captured);
        }
        if(scriptRunner!=null)scriptRunner.afterFrame();
        audio.update(scene.storm,inWorld&&!paused&&!help,Math.abs(scene.boatTilt));
        if(scriptRunner==null && Gdx.input.isKeyJustPressed(Input.Keys.F12)) capture("capture-"+System.currentTimeMillis());
        if(smoke)smokeCapture();
    }

    private void updateGameplay(float dt) {
        if(!title&&session!=null&&session.phase()==GameSession.Phase.PLAYING&&!paused&&!help&&!credits&&!smoke&&(!debug||dt>0)) {
            if(scriptRunner==null && (!debug || !debugController.clock().frozen())) {
                session.braceWave(Gdx.input.isKeyPressed(Input.Keys.E));
                selectTool();
                sampleFishingButtons();
                movePlayer(dt);
                updateCamera(false);
                findInteraction();
                handleInteraction(dt);
            }
            session.tick(dt,playerX,playerZ,underShade(),
                (scriptRunner!=null || (debug && debugController.clock().frozen()))?0:(Gdx.input.isKeyPressed(Input.Keys.D)?1:0)-(Gdx.input.isKeyPressed(Input.Keys.A)?1:0));
        }
    }
    private void resetDebugScenario() {
        session=debugController.session(); title=false; paused=false; help=false; credits=false;
        visualTime=0; debugFrame=0; previousPhase=null; resetPlayer();
        impact=0;toastTime=0;toast="";lastThunderCycle=-1;previousWave=false;
        interaction="";interactionDetail="";interactionProgress=0;targetLeak=-1;targetShark=-1;
        fishingButtons=null;fishingInput.blockUntilRelease();toolUse.blockUntilRelease();mouseLook.captureChanged();
        if(debugController.scenario()==DebugScenario.FISHING) { yaw=-170; pitch=-10; }
        if(world!=null)world.dispose();
        world=new WorldRenderer(); world.setDebugEnabled(true);
        world.resize(Gdx.graphics.getWidth(),Gdx.graphics.getHeight());
        captureCursor(false);
    }
    private void debugInput() {
        if(Gdx.input.isKeyJustPressed(Input.Keys.F2))debugPanel=!debugPanel;
        if(Gdx.input.isKeyJustPressed(Input.Keys.F3)) {
            debugController.clock().toggleFrozen();
            captureCursor(!debugController.clock().frozen()&&!paused&&!help&&!credits);
        }
        if(Gdx.input.isKeyJustPressed(Input.Keys.F4) && debugController.clock().frozen() && debugController.clock().pending()==0 && !paused&&!help&&!credits)debugController.clock().requestSteps(1);
        if(Gdx.input.isKeyJustPressed(Input.Keys.F5)) {debugController.cycleScenario();resetDebugScenario();}
        if(Gdx.input.isKeyJustPressed(Input.Keys.F6))debugController.toggleOverlay("spatial");
        if(Gdx.input.isKeyJustPressed(Input.Keys.F7))debugController.toggleOverlay("water");
        if(Gdx.input.isKeyJustPressed(Input.Keys.F8))debugController.toggleOverlay("fishing");
        if(Gdx.input.isKeyJustPressed(Input.Keys.F9))debugCapture=true;
        if(Gdx.input.isKeyJustPressed(Input.Keys.F10))telemetry.toggle();
    }
    private void drawDebug() {
        hud.panel(8,680,110,30,.9f);hud.text("bold","DEBUG",18,702,17,GOLD);
        if(!debugPanel)return;
        hud.panel(8,370,620,300,.92f);
        hud.text("bold","DEBUG  "+debugController.scenario().label()+"  seed 72831",18,651,15,GOLD);
        hud.text("F2 panel  F3 freeze  F4 step  F5 scenario",18,628,12,PAPER);
        hud.text("F6 spatial F7 water F8 fishing F9 capture F10 input",18,609,12,PAPER);
        hud.text("Fixed steps: "+debugController.clock().steps()+"  frozen: "+debugController.clock().frozen(),18,588,12,PAPER);
        hud.text(String.format(java.util.Locale.ROOT,"Boat local %.2f, %.2f  yaw %.1f pitch %.1f",playerX,playerZ,yaw,pitch),18,568,12,PAPER);
        hud.text("Target: "+targetAction+"  "+interaction,18,548,12,PAPER);
        hud.text(String.format(java.util.Locale.ROOT,"Flood %.1f%%  FPS %d  frame %.1f ms CPU",session.flood(),Gdx.graphics.getFramesPerSecond(),Gdx.graphics.getDeltaTime()*1000),18,528,12,PAPER);
        WorldRenderer.Diagnostics d=world.diagnostics();
        hud.text(d==null?"Renderer: N/A":"CPU water (world): "+d.samples().stream().map(sample->sample.name()+"="+String.format(java.util.Locale.ROOT,"%.2f",sample.height())).collect(java.util.stream.Collectors.joining(" ")),18,508,12,PAPER);
        hud.text(String.format(java.util.Locale.ROOT,"Camera %.2f %.2f %.2f",camera.position.x,camera.position.y,camera.position.z),18,488,12,PAPER);
        hud.text(d==null?"Boat matrix: N/A":"Boat matrix translation: "+d.matrix().get(12)+", "+d.matrix().get(13)+", "+d.matrix().get(14),18,468,12,PAPER);
        hud.text(String.format(java.util.Locale.ROOT,"Frame interval ms current %.1f / avg %.1f / max %.1f (CPU wall)",telemetry.currentMs(),telemetry.averageMs(),telemetry.maxMs()),18,448,12,PAPER);
        hud.text("Input logging: "+(telemetry.enabled()?"ON":"OFF")+" (GLFW virtual cursor)",18,428,12,PAPER);
        hud.text("Green: deck rectangle  Red: crate exclusion  Cyan: CPU water",18,408,12,PAPER);
        hud.text("Yellow: anchors / horizontal reach / clear cast; red: rejected cast",18,388,12,PAPER);
    }
    private Map<String,Object> debugSnapshot() {
        Map<String,Object> state=new LinkedHashMap<>();
        state.put("schemaVersion",1);state.put("scenario",debugController.scenario().label());state.put("seed",72831);
        state.put("fixedStepCount",debugController.clock().steps());state.put("simulationTime",debugController.clock().time());
        state.put("visualTime",visualTime);state.put("frozen",debugController.clock().frozen());
        long renderedFrame=world.diagnostics()==null?debugFrame:world.diagnostics().frame();
        state.put("frame",renderedFrame);state.put("renderFrame",renderedFrame);state.put("captureFrame",renderedFrame);
        state.put("overlays",Map.of("spatial",debugController.overlay("spatial"),"water",debugController.overlay("water"),"fishing",debugController.overlay("fishing")));
        state.put("playerBoatLocal",List.of(playerX,playerZ));state.put("yaw",yaw);state.put("pitch",pitch);
        state.put("gameplayCameraPosition",List.of(camera.position.x,camera.position.y,camera.position.z));
        state.put("gameplayCameraDirection",List.of(camera.direction.x,camera.direction.y,camera.direction.z));
        state.put("phase",session.phase().name());state.put("day",session.dayNumber());state.put("timeRemaining",session.timeRemaining());
        state.put("floodPercent",session.flood());state.put("floodNormalized",scene.flood);
        state.put("selectedTool",equippedTool.name());state.put("targetAction",targetAction.name());state.put("interactionReason",interaction);state.put("interactionDetail",interactionDetail);
        FishingView fishing=session.fishing();Map<String,Object> fishingState=new LinkedHashMap<>();
        fishingState.put("state",fishing.state().name());fishingState.put("charge",fishing.charge());fishingState.put("castProgress",fishing.castProgress());
        fishingState.put("baitX",fishing.baitX());fishingState.put("baitZ",fishing.baitZ());fishingState.put("fishId",fishing.fishId());
        fishingState.put("species",fishing.species()==null?null:fishing.species().name());fishingState.put("biteSeconds",fishing.biteSeconds());
        fishingState.put("tension",fishing.tension());fishingState.put("pull",fishing.pull());fishingState.put("distance",fishing.distance());fishingState.put("feedback",fishing.feedback());
        state.put("fishing",fishingState);
        state.put("hazards",session.hazards().stream().map(h->Map.of("type",h.type().name(),"x",h.x(),"z",h.z(),"progress",h.progress(),"timeRemaining",h.timeRemaining())).toList());
        WorldRenderer.Diagnostics diagnostics=world.diagnostics();
        if(diagnostics==null)state.put("renderer",null);
        else {
            Map<String,Object> renderer=new LinkedHashMap<>();
            renderer.put("frame",diagnostics.frame());renderer.put("time",diagnostics.time());renderer.put("matrix",diagnostics.matrix());
            renderer.put("samples",diagnostics.samples().stream().map(sample->Map.of("name",sample.name(),"x",sample.x(),"z",sample.z(),"height",sample.height())).toList());
            renderer.put("cameraPosition",diagnostics.cameraPosition());renderer.put("cameraDirection",diagnostics.cameraDirection());
            renderer.put("castClear",diagnostics.castClear());renderer.put("castEnd",diagnostics.castEnd());
            renderer.put("castOrigin",diagnostics.castOrigin());renderer.put("castDirection",diagnostics.castDirection());
            renderer.put("waterSampleSpace","world coordinates, CPU approximations");state.put("renderer",renderer);
        }
        state.put("javaVersion",System.getProperty("java.version"));state.put("os",System.getProperty("os.name"));
        state.put("glVendor",Gdx.gl.glGetString(GL20.GL_VENDOR));state.put("glRenderer",Gdx.gl.glGetString(GL20.GL_RENDERER));state.put("glVersion",Gdx.gl.glGetString(GL20.GL_VERSION));
        state.put("logicalSize",List.of(Gdx.graphics.getWidth(),Gdx.graphics.getHeight()));state.put("backbufferSize",List.of(Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight()));
        state.put("timingSource","CPU wall frame interval including vsync, not GPU time");state.put("inputTelemetryEnabled",telemetry.enabled());state.put("frameTimesMs",telemetry.frames());
        state.put("inputSamples",telemetry.inputs().stream().map(i->Map.of("timestampNanos",i.timestampNanos(),"x",i.x(),"y",i.y(),"virtualDx",i.rawDx(),"virtualDy",i.rawDy(),"appliedDx",i.appliedDx(),"appliedDy",i.appliedDy(),"captured",i.captured())).toList());state.put("buildIdentity",DebugEvidence.buildIdentity());
        return state;
    }
    private void globalInput() {
        if(Gdx.input.isKeyJustPressed(Input.Keys.M)) { audio.toggle();notifyPlayer(audio.muted()?"Sound muted":"Sound on"); }
        if(Gdx.input.isKeyJustPressed(Input.Keys.V)) {steadyCamera=!steadyCamera;notifyPlayer(steadyCamera?"Steady camera on":"Gentle camera motion on");}
        if(Gdx.input.isKeyJustPressed(Input.Keys.F11)) {
            if(Gdx.graphics.isFullscreen())Gdx.graphics.setWindowedMode(1440,810);
            else Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
        }
        if(!credits&&Gdx.input.isKeyJustPressed(Input.Keys.F1)) {help=!help;captureCursor(!help&&!paused&&!title&&isPlaying());}
        if(Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if(credits)credits=false;
            else if(help) {help=false;captureCursor(!title&&!paused&&isPlaying());}
            else if(!title&&isPlaying()) {paused=!paused;captureCursor(!paused);if(paused)saveCheckpoint();}
            else if(!title) {returnToTitle();}
            else if(chooseStage)chooseStage=false;
            else if(confirmNew)confirmNew=false;
        }
    }
    private boolean isPlaying() {return session!=null&&session.phase()==GameSession.Phase.PLAYING;}
    private boolean enterPressed() {return !paused&&!help&&!credits&&Gdx.input.isKeyJustPressed(Input.Keys.ENTER);}
    private boolean underShade() {return BoatDeck.shade(playerX,playerZ);}
    private long windowHandle() {return ((Lwjgl3Graphics)Gdx.graphics).getWindow().getWindowHandle();}
    private void captureCursor(boolean capture) {
        if(smoke)return;
        if(debug && debugController.clock().frozen())capture=false;
        if(cursorCaptured!=capture) {
            if(debug)telemetry.captureChanged();
            cursorCaptured=capture;Gdx.input.setCursorCatched(capture);mouseLook.captureChanged();
            fishingInput.blockUntilRelease();toolUse.blockUntilRelease();
            if(session!=null&&session.fishing().state()==FishingState.CHARGING)session.cancelFishing();
            if(session!=null)session.setFishingHeld(false);
        }
    }
    private void movePlayer(float dt) {
        if(cursorCaptured) {
            GLFW.glfwGetCursorPos(windowHandle(),cursorX,cursorY);
            MouseLookFilter.Motion motion=mouseLook.sample(cursorX[0],cursorY[0]);
            float previousPitch=pitch;
            yaw=(float)(((yaw+motion.dx()*sensitivity)%360+360)%360);
            pitch=MathUtils.clamp((float)(pitch-motion.dy()*sensitivity),-75,72);
            if(debug)telemetry.recordInput(System.nanoTime(),cursorX[0],cursorY[0],motion.dx()*sensitivity,pitch-previousPitch,true);
        }
        if(session.waveBraced()) {
            playerX=WaveHazard.BRACE_X;playerZ=WaveHazard.BRACE_Z;
            jumpHeight=jumpSpeed=0;
            yaw=MathUtils.clamp(yaw>180?yaw-360:yaw,-35,35);
            pitch=MathUtils.clamp(pitch,-60,-20);
            return;
        }
        if(Gdx.input.isKeyJustPressed(Input.Keys.SPACE)&&session.fishing().state()==FishingState.NONE&&jumpHeight==0) {
            jumpSpeed=3.7f;session.jump(playerX,playerZ);
        }
        if(jumpSpeed!=0||jumpHeight>0) {
            boolean fastFall=Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT)||Gdx.input.isKeyPressed(Input.Keys.CONTROL_RIGHT);
            jumpHeight=Math.max(0,jumpHeight+jumpSpeed*dt);
            if(underShade()&&jumpHeight>.24f) {jumpHeight=.24f;jumpSpeed=Math.min(0,jumpSpeed);}
            jumpSpeed-=(fastFall?38f:jumpSpeed>0?10f:13f)*dt;
            if(jumpHeight==0)jumpSpeed=0;
        }
        float f=0,s=0;
        if(Gdx.input.isKeyPressed(Input.Keys.W))f++;
        if(Gdx.input.isKeyPressed(Input.Keys.S))f--;
        if(Gdx.input.isKeyPressed(Input.Keys.D))s++;
        if(Gdx.input.isKeyPressed(Input.Keys.A))s--;
        if(f!=0||s!=0) {
            if(session.fishing().state()!=FishingState.NONE)session.cancelFishing();
            float length=(float)Math.sqrt(f*f+s*s);f/=length;s/=length;
            float speed=Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)?3.5f:2.6f;
            float dx=(MathUtils.sinDeg(yaw)*f+MathUtils.cosDeg(yaw)*s)*speed*dt;
            float dz=(-MathUtils.cosDeg(yaw)*f+MathUtils.sinDeg(yaw)*s)*speed*dt;
            BoatDeck.Position next=BoatDeck.move(playerX,playerZ,dx,dz);
            playerX=next.x();playerZ=next.z();
            walkTime+=dt*speed*2.8f;
        }
    }
    private void updateCamera(boolean cinematic) {
        if(cinematic) {
            float angle=visualTime*.018f;
            camera.position.set(14+(float)Math.sin(angle)*1.6f,9.8f,-17.5f);
            camera.up.set(0,1,0);camera.lookAt(0,1.2f,0);
        } else {
            float bob=steadyCamera?0:(float)Math.sin(walkTime)*.025f;
            camera.position.set(playerX,(session.waveBraced()?1.9f:BoatDeck.EYE_Y)+bob+jumpHeight,playerZ);
            camera.direction.set(MathUtils.sinDeg(yaw)*MathUtils.cosDeg(pitch),MathUtils.sinDeg(pitch),-MathUtils.cosDeg(yaw)*MathUtils.cosDeg(pitch));
            camera.up.set(0,1,0);
        }
        camera.update();
    }
    private float distance(float x,float z) {return (float)Math.sqrt((x-playerX)*(x-playerX)+(z-playerZ)*(z-playerZ));}
    private void selectTool() {
        if(session.waveBraced()) {scrollSteps=0;return;}
        Tool next=equippedTool;
        int[] keys={Input.Keys.NUM_1,Input.Keys.NUM_2,Input.Keys.NUM_3,Input.Keys.NUM_4};
        for(int i=0;i<keys.length;i++)if(Gdx.input.isKeyJustPressed(keys[i]))next=Tool.values()[i];
        if(scrollSteps!=0)next=Tool.values()[Math.floorMod(next.ordinal()+scrollSteps,4)];
        scrollSteps=0;
        if(next!=equippedTool) {
            session.cancelFishing();equippedTool=next;castKick=0;reelKick=0;spearKick=0;
            bailing=false;workAmount=0;fishingInput.blockUntilRelease();toolUse.blockUntilRelease();
        }
    }
    private boolean atBailingPoint() {
        return BoatDeck.bailingPoint(playerX,playerZ);
    }
    private void findInteraction() {
        targetAction=Action.NONE;targetLeak=-1;targetShark=-1;interaction="";interactionDetail="";interactionProgress=0;
        if(!isPlaying()||paused||help)return;
        if(session.waveBraced()) {interaction="Hold "+(session.balanceSide()<0?"A":"D")+" against the roll";interactionDetail="Both hands on inside rails. Release E to move or use tools.";return;}
        if(session.fishing().state()!=FishingState.NONE) {
            interaction="Watch the fish and float";
            interactionDetail="Click on a bite; hold to reel, release to ease tension. Q puts the line away.";return;
        }
        Tool lost=session.displacedTool();
        if(lost!=null&&distance(session.gearX(),session.gearZ())<BoatDeck.GEAR_REACH) {
            targetAction=Action.GEAR;interaction="Hold E to recover your "+lost.label();
            interactionDetail="Retrieve the marked tool bag. Its hotbar slot fills when recovered.";return;
        }
        if(!session.toolAvailable(equippedTool)) {
            interaction="Your "+equippedTool.label()+" is on the deck";
            interactionDetail="Find its gold marker and hold E to recover it.";return;
        }
        float bestSharkAim=.80f;
        for(HazardView hazard:session.hazards()) {
            if(equippedTool!=Tool.SPEAR||hazard.type()!=Hazard.Type.SHARK||distance(hazard.x(),hazard.z())>GameSession.SPEAR_RANGE)continue;
            world.aimAtWater(camera,hazard.x(),hazard.z(),.70f,direction);
            float aim=direction.dot(world.worldViewDirection(camera,new Vector3()));
            if(aim>bestSharkAim) {
                bestSharkAim=aim;targetShark=hazard.id();interactionProgress=hazard.progress();
            }
        }
        if(targetShark>=0) {
            targetAction=Action.SPEAR;interaction="LEFT CLICK or E to thrust the spear";
            interactionDetail="Two hits per shark. Aim at the one you want to strike.";return;
        }
        if(equippedTool==Tool.HAMMER) {
            for(HazardView hazard:session.hazards())if(hazard.type()==Hazard.Type.LEAK&&distance(hazard.x(),hazard.z())<BoatDeck.REPAIR_REACH) {
                targetAction=Action.PATCH;targetLeak=hazard.id();interaction="Hold LEFT CLICK or E to hammer the leak shut";
                interactionDetail="After patching, equip the bucket (2) to clear the water.";interactionProgress=hazard.progress();return;
            }
            if(distance(BoatDeck.CRATE_X,BoatDeck.CRATE_Z)<BoatDeck.CRATE_REACH)for(HazardView hazard:session.hazards())if(hazard.type()==Hazard.Type.CRATE) {
                targetAction=Action.CRATE;interaction="Hold LEFT CLICK or E to secure the catch crate";
                interactionDetail="Hammer the loose fastenings back into place.";interactionProgress=hazard.progress();return;
            }
        }
        if(equippedTool==Tool.BUCKET) {
            if(atBailingPoint()) {targetAction=Action.PUMP;interaction="Hold LEFT CLICK or E to bail water";interactionDetail="Keep scooping until the hull is clear.";}
            else {interaction="Bring the bucket to a rail";interactionDetail="Hold LEFT CLICK or E at a rail to clear water.";}
            return;
        }
        if(equippedTool!=Tool.ROD) {
            interaction=equippedTool==Tool.SPEAR?"Aim at a nearby shark to use your spear":"Find a leaking seam or a loose crate";
            interactionDetail="1 Rod   2 Bucket   3 Hammer   4 Spear   /   Mouse wheel changes tools";return;
        }
        if(!session.gearAvailable()) {interaction="Your fishing gear is on the deck";interactionDetail="Find the marked gear bag and hold E to retrieve it.";return;}
        targetAction=world.clearCastAim(camera)?Action.FISH:Action.NONE;
        interaction=targetAction==Action.FISH?"Hold LEFT CLICK, then release to cast":"Aim toward clear water beyond the boat";
        interactionDetail="Watch swimming fish. Charge controls distance: 4.5 to 11.5 m.";
    }
    private boolean handleInteraction(float dt) {
        if(session.waveBraced()) {
            bailing=false;workAmount=0;castKick=reelKick=spearKick=0;
            fishingInput.blockUntilRelease();toolUse.blockUntilRelease();return false;
        }
        boolean holding=toolUse.accepts(Gdx.input.isButtonPressed(Input.Buttons.LEFT)||Gdx.input.isKeyPressed(Input.Keys.E));
        bailing=false;workAmount=0;
        if(Gdx.input.isKeyJustPressed(Input.Keys.Q)) {session.cancelFishing();fishingInput.blockUntilRelease();return false;}
        if(targetAction==Action.GEAR&&holding) {session.recoverGear(dt);workAmount=1;return false;}
        if(equippedTool==Tool.ROD&&session.gearAvailable()) {
            FishingState state=session.fishing().state();
            if(state==FishingState.NONE&&fishingButtons.pressed()&&targetAction==Action.FISH)session.beginCast(playerX,playerZ,underShade());
            else if(state==FishingState.CHARGING&&fishingButtons.released()) {
                world.worldViewDirection(camera,direction);
                if(session.releaseCast(direction.x,direction.y,direction.z,world.clearCastAim(camera)))castKick=1;
            } else if(state==FishingState.BITE&&fishingButtons.pressed()) {session.attemptHook();reelKick=1;}
            session.setFishingHeld(fishingButtons.held()&&session.fishing().state()==FishingState.HOOKED);
            return false;
        }
        if(holding&&(Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)||Gdx.input.isKeyJustPressed(Input.Keys.E))&&targetAction==Action.SPEAR) {
            if(session.spearShark(targetShark,playerX,playerZ))spearKick=1;
        } else if(holding) {
            if(equippedTool==Tool.HAMMER&&(targetAction==Action.PATCH||targetAction==Action.CRATE)) {
                workAmount=1;if(targetAction==Action.PATCH)session.patchLeak(targetLeak,dt);else session.secureCrate(dt);
            } else if(equippedTool==Tool.BUCKET&&targetAction==Action.PUMP) {session.bailWater(dt);bailing=true;}
        }
        return false;
    }
    private void sampleFishingButtons() {
        fishingButtons=fishingInput.pollCast(Gdx.input.isButtonPressed(Input.Buttons.LEFT)
            ||session.balanceSide()==0&&Gdx.input.isKeyPressed(Input.Keys.E));
    }
    private void observeSession() {
        if(session.catchCount()>seenCatch) {latestFish=session.catches().get(session.catchCount()-1);catchFlash=3f;reelKick=1;audio.play("catch");}
        seenCatch=session.catchCount();
        FishingState fs=session.fishing().state();
        if(fs==FishingState.BITE&&lastFishing!=FishingState.BITE)audio.play("bite");
        lastFishing=fs;
        if(previousPhase!=session.phase()) {
            previousPhase=session.phase();
            if(previousPhase!=GameSession.Phase.PLAYING) {captureCursor(false);saveCheckpoint();}
            if(previousPhase==GameSession.Phase.FAILED)audio.play("fail");
        }
    }
    private void updateScene() {
        scene.day=session.dayNumber();scene.dayProgress=session.dayProgress();scene.storm=session.storm();scene.flood=session.flood()/100;
        scene.rain=session.rainIntensity();scene.rodLevel=session.rod().level();
        scene.wind=0;scene.leakDanger=0;scene.sharkDanger=0;
        scene.heat=session.heat()/100;scene.boatTilt=session.boatTilt();scene.balanceSide=session.balanceSide();
        scene.gearLoose=session.displacedTool()!=null;scene.gearX=session.gearX();scene.gearZ=session.gearZ();
        scene.bailing=bailing&&!paused&&!help;
        scene.heatwave=false;
        scene.leaks.clear();scene.sharks.clear();scene.waveWarning=0;scene.crateLoose=false;scene.crateProgress=0;
        scene.playerX=playerX;scene.playerZ=playerZ;
        scene.fish=session.fish();
        for(HazardView hazard:session.hazards()) {
            if(hazard.type()==Hazard.Type.SHARK) {
                scene.sharks.add(new SceneState.SharkVisual(hazard.x(),hazard.z(),hazard.progress(),hazard.timeRemaining()));
                scene.sharkDanger=Math.max(scene.sharkDanger,hazard.severity());
            }
            if(hazard.type()==Hazard.Type.LEAK) {
                scene.leaks.add(new SceneState.LeakVisual(hazard.x(),hazard.z(),hazard.severity()));
                scene.leakDanger=Math.max(scene.leakDanger,hazard.severity());
            }
            if(hazard.type()==Hazard.Type.WAVE)scene.waveWarning=session.waveStrength();
            if(hazard.type()==Hazard.Type.CRATE) {scene.crateLoose=true;scene.crateProgress=hazard.progress();}
            if(hazard.type()==Hazard.Type.HEATWAVE)scene.heatwave=true;
            if(hazard.type()==Hazard.Type.WIND)scene.wind=Math.max(scene.wind,.35f+hazard.severity()*.65f);
        }
        scene.fishOnLine=session.fishing().state()==FishingState.HOOKED;
        scene.repairProgress=interactionProgress;
        scene.baitX=session.fishing().baitX();scene.baitZ=session.fishing().baitZ();scene.castFlight=session.fishing().castProgress();
        scene.fishing=session.fishing().state()!=FishingState.NONE&&session.fishing().state()!=FishingState.CHARGING;
        scene.bite=session.fishing().state()==FishingState.BITE;scene.lineTension=session.fishing().tension();
        boolean waveNow=session.hazards().stream().anyMatch(h->h.type()==Hazard.Type.WAVE);
        if(previousWave&&!waveNow&&session.phase()==GameSession.Phase.PLAYING)impact=1;
        previousWave=waveNow;
        float cycle=visualTime%19.0f;
        scene.lightning=scene.storm>.7f&&cycle<.13f?1:scene.storm>.7f&&cycle>.25f&&cycle<.3f?.65f:0;
        int thunderCycle=(int)(visualTime/19f);
        if(scene.lightning>0&&lastThunderCycle!=thunderCycle&&!paused&&!help) {audio.play("thunder");lastThunderCycle=thunderCycle;}
        scene.waveImpact=impact;
    }

    private void drawTitle() {
        if(chooseStage) {drawStagePicker();return;}
        hud.vignette(.75f);
        for(int i=0;i<60;i++)hud.rect(i*14,0,14,720,INK,.94f*(1-i/59f));
        hud.label("A FISHERMAN'S STORY / EASTERN PHILIPPINES",66,648,GOLD);
        hud.text("display","FIFTH",60,594,91,PAPER);
        hud.text("display","TIDE",60,490,91,PAPER);
        hud.rect(67,365,52,3,GOLD,1);
        hud.wrap("Five days until the typhoon.\nOne boat. A family waiting at home.",68,340,440,20,PAPER);
        hud.text("Find the shoals. Weather the sea. Bring enough home.",68,267,13,MUTED);
        if(confirmNew) {
            hud.wrap("Begin again? This replaces your current voyage.",68,224,410,16,GOLD);
            if(hud.button("Start a new voyage","Replace current progress",68,137,370,65,true,true))newGame();
            if(hud.button("Keep my current voyage","",68,79,370,44,true,false))confirmNew=false;
        } else if(hasSave) {
            if(hud.button("Continue your voyage","DAY "+session.dayNumber()+" / 05",68,165,370,65,true,true)) {
                title=false;paused=false;resetPlayer();captureCursor(isPlaying());
            }
            if(hud.button("New game","",68,107,180,43,true,false))confirmNew=true;
            if(hud.button("Options","",258,107,180,43,true,false))help=true;
            if(hud.button("Credits","",68,58,370,38,true,false))credits=true;
        } else {
            if(hud.button("Begin the five days","NEW GAME",68,162,370,65,true,true)||enterPressed())newGame();
            if(hud.button("Options","",68,105,180,43,true,false))help=true;
            if(hud.button("Credits","",258,105,180,43,true,false))credits=true;
        }
        if(!confirmNew&&hud.button("Choose stage","PLAYTEST ANY DAY",465,106,300,59,true,false))chooseStage=true;
        hud.text("CIS 2103 / UNIVERSITY OF SAN CARLOS",68,28,10,MUTED);
        hud.text("F11  Fullscreen     M  Sound",1018,37,10,PAPER);
    }
    private void drawStagePicker() {
        hud.panel(0,0,1280,720,.82f);hud.panel(265,60,750,610,.97f);
        hud.label("PLAYTEST / CHOOSE STAGE",305,630,GOLD);
        hud.text("display","Pick a day",302,590,42,PAPER);
        hud.wrap("Start with stock tools. Your saved voyage stays separate.",305,532,670,16,MUTED);
        for(int day=1;day<=5;day++) {
            DayConfig config=DayConfig.forDay(day);
            if(hud.button("Day "+day+" / "+config.name(),day==5?"TYPHOON / FOG / FLOODING":"PLAYTEST THIS DAY",305,446-(day-1)*70,670,58,true,day==5))startPractice(day);
        }
        if(hud.button("Back to the harbor","",305,82,670,42,true,false))chooseStage=false;
    }
    private void startPractice(int day) {
        campaignSession=session;session=new GameSession(System.nanoTime());session.startPracticeDay(day);
        title=false;paused=false;help=false;chooseStage=false;confirmNew=false;previousPhase=null;
        resetPlayer();captureCursor(false);
    }
    private void returnToTitle() {
        if(debug) {debugController.reset(debugController.scenario());resetDebugScenario();return;}
        if(session!=null&&session.practiceMode()) {session=campaignSession;campaignSession=null;}
        else if(session!=null) {
            if(!saveCheckpoint())return;
            try {session=GameSession.load(savePath);}catch(Exception e) {notifyPlayer("Could not reload the dawn checkpoint.");}
        }
        title=true;paused=false;chooseStage=false;captureCursor(false);
    }
    private void newGame() {
        session=new GameSession(System.nanoTime());title=false;paused=false;help=false;hasSave=true;confirmNew=false;
        seenCatch=0;lastFishing=FishingState.NONE;previousPhase=null;resetPlayer();saveCheckpoint();
    }
    private void resetPlayer() {equippedTool=Tool.ROD;scrollSteps=0;bailing=false;spearKick=0;workAmount=0;playerX=BoatDeck.SPAWN_X;playerZ=BoatDeck.SPAWN_Z;yaw=0;pitch=-8;walkTime=0;jumpHeight=0;jumpSpeed=0;castKick=0;reelKick=0;workAmount=0;latestFish=null;seenCatch=0;catchFlash=0;lastFishing=FishingState.NONE;targetAction=Action.NONE;}
    private void drawStory() {
        hud.panel(0,0,1280,720,.34f);
        hud.panel(62,73,690,566,.95f);hud.rect(62,73,4,566,GOLD,1);
        hud.label("A NOTE FROM HOME",100,599,GOLD);
        hud.text("display",String.format("Day %02d",session.dayNumber()),96,553,55,PAPER);
        hud.text("bold",session.day().name(),100,477,22,PAPER);
        hud.wrap(session.day().story(),100,426,606,18,PAPER);
        hud.wrap(session.familyStory(),817,345,397,16,PAPER);
        hud.rect(100,242,606,1,PAPER,.15f);
        hud.label("THE FORECAST",100,216,TEAL);
        hud.wrap(session.day().forecast(),100,198,600,15,MUTED);
        if(hud.button("Step onto the deck","BEGIN DAY "+session.dayNumber(),100,98,606,60,true,true)||enterPressed())beginDay();
        hud.panel(817,405,397,202,.88f);hud.fishIcon(855,555,18,GOLD);
        hud.label("TONIGHT'S FAMILY RESERVE",890,568,GOLD);
        hud.text("display",session.foodTarget()+" fish",849,525,38,PAPER);
        hud.wrap("Send fish home first. Sell only the surplus, then prepare for tomorrow.",850,464,325,15,MUTED);
        hud.text("ESC  Return to title",817,102,12,PAPER);
    }
    private void beginDay() {session.startDay();resetPlayer();paused=false;captureCursor(true);}
    private void drawPlay() {
        drawWeatherEffects();
        hud.vignette(.55f+scene.storm*.5f);
        hud.panel(30,603,267,87,.75f);hud.label((session.practiceMode()?"PLAYTEST  /  DAY ":"FIFTH TIDE  /  DAY ")+String.format("%02d",session.dayNumber()),48,669,GOLD);
        hud.text("bold",session.day().name(),48,643,18,PAPER);
        hud.label(scene.storm>.75f?"TYPHOON CONDITIONS":scene.storm>.43f?"ROUGH WATER":scene.rain>.15f?"PASSING RAIN":scene.storm>.2f?"WEATHER TURNING":"OPEN WATER",49,618,MUTED);
        int seconds=Math.max(0,(int)Math.ceil(session.timeRemaining()));
        int clockMinutes=300+(int)(session.dayProgress()*720);int clockHour=clockMinutes/60;
        String clock=String.format("%02d:%02d %s",clockHour%12==0?12:clockHour%12,clockMinutes%60,clockHour<12?"AM":"PM");
        hud.panel(1065,603,185,87,.75f);hud.label("05:00 AM - 05:00 PM",1080,670,GOLD);
        hud.text("bold",clock,1080,643,24,PAPER);
        hud.text(String.format("%02d:%02d until sunset",seconds/60,seconds%60),1080,616,11,MUTED);
        for(int i=0;i<5;i++) {
            Color c=i<session.dayNumber()?GOLD:MUTED;
            hud.rect(552+i*37,667,27,3,c,i<session.dayNumber()?1:.35f);
            hud.centered("bold",String.valueOf(i+1),565+i*37,655,10,c);
        }
        hud.panel(30,30,274,130,.81f);
        hud.label("FOR THE FAMILY",48,140,GOLD);hud.fishIcon(58,105,12,TEAL);
        hud.text("bold",Math.min(session.foodUnits(),session.foodTarget())+" / "+session.foodTarget()+" fish",81,115,23,PAPER);
        hud.bar(49,80,235,5,session.foodUnits()/(float)session.foodTarget(),TEAL);
        hud.text(session.catchCount()+" aboard  /  PHP "+session.coins()+" saved",49,62,12,MUTED);
        hud.panel(1011,30,239,146,.81f);hud.label("WATER IN THE HULL",1029,155,session.flood()>65?RED:MUTED);
        hud.text("bold",String.format("%02d",(int)session.flood())+"%",1029,131,25,session.flood()>65?RED:PAPER);
        hud.bar(1029,93,202,5,session.flood()/100,session.flood()>65?RED:session.flood()>35?GOLD:TEAL);
        hud.label("HULL  "+(int)session.durability()+"%",1029,73,MUTED);hud.bar(1029,48,202,5,session.durability()/100,TEAL);
        float hy=565;
        for(HazardView h:session.hazards()) {
            String name=switch(h.type()){case LEAK->"HULL LEAK";case WAVE->"BALANCE THE BOAT";case CRATE->"CATCH AT RISK";case WIND->"STRONG WIND";case HEATWAVE->"HEATWAVE";case TYPHOON->"TYPHOON FLOODING";case SHARK->"SHARK AT THE RAIL";};
            String detail=switch(h.type()){
                case LEAK -> "3: Hammer "+bearing(h.x(),h.z())+" / click";
                case WAVE -> "Hold E + "+(session.balanceSide()<0?"A":"D")+" against the roll";
                case CRATE -> "3: Hammer crate "+bearing(h.x(),h.z());
                case WIND -> session.displacedTool()==null?"Secure your footing. A tool may blow away.":"Recover "+session.displacedTool().label()+" "+bearing(h.x(),h.z());
                case HEATWAVE -> "Rest under the canopy. Put away your line.";
                case TYPHOON -> "2: Bucket / hold LEFT CLICK or E at a rail.";
                case SHARK -> "4: Spear "+bearing(h.x(),h.z())+" / "+(int)Math.ceil(h.timeRemaining())+"s";
            };
            hud.panel(970,hy-51,280,55,.86f);hud.rect(970,hy-51,3,55,h.type()==Hazard.Type.WAVE?GOLD:RED,1);
            hud.label(name,984,hy-9,h.type()==Hazard.Type.WAVE?GOLD:RED);hud.text(detail,984,hy-30,12,PAPER);hy-=64;
            if(h.type()==Hazard.Type.WAVE||h.type()==Hazard.Type.SHARK)hud.bar(984,hy+14,252,3,h.progress(),TEAL);
        }
        if(session.balanceSide()!=0) {
            hud.panel(400,443,480,104,.94f);hud.rect(400,443,4,104,GOLD,1);
            hud.label("BALANCE / BOAT-RELATIVE CONTROLS",420,526,GOLD);
            hud.text("bold",session.waveBraced()?"HOLD "+(session.balanceSide()<0?"A":"D"):"HOLD E TO GRIP BOTH RAILS",420,503,24,GOLD);
            hud.text("A: PORT (left)   D: STARBOARD (right)",420,476,14,PAPER);
            hud.text("Counter the downhill roll. Release E to move / use tools.",420,456,11,MUTED);
        }
        if(session.heat()>1||scene.heatwave) {
            hud.panel(30,502,267,67,.8f);hud.label("HEAT STRESS  "+(int)session.heat()+"%",48,549,session.heat()>65?RED:GOLD);
            hud.bar(48,519,230,5,session.heat()/100,session.heat()>65?RED:GOLD);
        }
        boolean aimed=targetAction==Action.FISH||targetAction==Action.SPEAR;
        float alpha=aimed?1:.65f;
        hud.circle(640,360,2.3f,aimed?GOLD:PAPER,alpha);
        if(aimed) {
            hud.line(630,360,634,360,1.5f,GOLD,1);hud.line(646,360,650,360,1.5f,GOLD,1);
            hud.line(640,350,640,354,1.5f,GOLD,1);hud.line(640,366,640,370,1.5f,GOLD,1);
        }
        FishingView fish=session.fishing();
        if(fish.state()!=FishingState.NONE) {
            hud.panel(410,190,460,114,.94f);
            String instruction=switch(fish.state()) {
                case CHARGING -> "HOLD / RELEASE TO CAST";
                case CASTING -> "LINE OUT";
                case WAITING -> "WATCH THE BAIT";
                case APPROACH -> "A FISH IS APPROACHING";
                case BITE -> "BITE / CLICK TO SET THE HOOK";
                case HOOKED -> fish.tension()>.85f?"EASE OFF / LINE STRAINING":fish.tension()<.15f?"REEL / LINE GOING SLACK":"HOLD TO REEL / RELEASE TO EASE";
                default -> "";
            };
            hud.centered("bold",instruction,640,279,16,fish.state()==FishingState.BITE?GOLD:PAPER);
            if(fish.state()==FishingState.CHARGING) {
                hud.bar(447,237,386,10,fish.charge(),TEAL);
                hud.centered("body",String.format("Range %.1f m",4.5f+7f*fish.charge()),640,218,12,MUTED);
            } else if(fish.state()==FishingState.HOOKED) {
                hud.bar(447,238,386,10,fish.tension(),fish.tension()>.85f?RED:TEAL);
                hud.centered("body",String.format("Tension %d%% / %.1f m to hand",(int)(fish.tension()*100),fish.distance()),640,218,12,MUTED);
            } else hud.centered("body",fish.state()==FishingState.BITE?"A fresh click hooks the fish. Q releases the line.":"Follow the swimming fish. Q puts the line away.",640,237,12,MUTED);
        } else if(catchFlash>0) {
            hud.panel(450,205,380,91,.94f);
            if(latestFish!=null) {
                Color color=fishColor(latestFish.species());
                hud.fishIcon(484,252,25,color);
                hud.text("bold",latestFish.name(),522,275,18,color);
                hud.text(latestFish.species().rarity()+" / PHP "+latestFish.saleValue()+" if surplus",522,247,13,PAPER);
                hud.text("Cheapest fish go to your family first",472,224,11,MUTED);
            }
        }
        if(!interaction.isEmpty()) {
            hud.panel(338,79,604,71,.82f);hud.centered("bold",interaction,640,129,15,PAPER);
            hud.centered("body",interactionDetail,640,105,11,MUTED);
            if(interactionProgress>0)hud.bar(356,84,568,3,interactionProgress,TEAL);
        } else if(session.tutorialActive()) {
            hud.panel(352,79,576,66,.78f);hud.centered("bold","Look for swimming fish",640,126,15,PAPER);
            hud.centered("body","Equip rod (1), aim at water, hold LEFT CLICK and release to cast.",640,103,12,MUTED);
        }
        drawHotbar();
        hud.centered("body","WASD Move   SPACE Jump   Hold / release CLICK Cast / Reel   E Tools / Brace   Q Put away   F1 Help",640,18,10,MUTED);
        if(session.tutorialActive()) {
            hud.panel(350,567,580,46,.85f);
            hud.centered("bold","QUICK START / FIRST MINUTE ONLY",640,598,12,GOLD);
            hud.centered("body","Hold / release CLICK for range. Click on a bite. Reel, then ease off before the line strains.",640,580,11,PAPER);
        }
        hud.panel(30,181,274,211,.8f);hud.label("CATCH ABOARD",48,373,MUTED);
        hud.text("PHP",208,373,10,MUTED);hud.text("#",277,373,10,MUTED);
        float fy=350;
        for(Fish.Species species:Fish.Species.values()) {
            long count=session.catches().stream().filter(f->f.species()==species).count();
            hud.fishIcon(48,fy-4,10,fishColor(species));
            hud.text(species.displayName(),66,fy,11,fishColor(species));
            hud.text(String.valueOf(species.saleValue()),208,fy,10,MUTED);
            hud.text(String.valueOf(count),277,fy,11,PAPER);fy-=23;
        }
        if(!session.message().isEmpty()&&catchFlash>0&&fish.state()==FishingState.NONE)hud.centered("body",session.message(),640,308,13,PAPER);
        else if(session.messageAge()<3.5f&&fish.state()==FishingState.NONE&&!session.message().startsWith("Day ")&&!session.message().startsWith("Sunset")) {
            hud.panel(350,170,580,31,.75f);hud.centered("body",session.message(),640,192,11,PAPER);
        }
    }
    private void drawHotbar() {
        String[] labels={"Rod","Bucket","Hammer","Spear"};
        for(int i=0;i<4;i++) {
            float x=451+i*96;boolean active=equippedTool.ordinal()==i;
            hud.panel(x,35,90,39,.94f);hud.rect(x,35,90,2,active?GOLD:MUTED,active?1:.25f);
            if(session.toolAvailable(Tool.values()[i])) {
                hud.text("bold",String.valueOf(i+1),x+8,61,12,active?GOLD:MUTED);
                hud.centered("bold",labels[i],x+53,61,13,active?GOLD:PAPER);
            }
        }
        hud.centered("body","1 - 4 / MOUSE WHEEL",640,31,8,MUTED);
    }
    private Color fishColor(Fish.Species species) {
        return switch(species) {case SMALL->PAPER;case MEDIUM->TEAL;case LARGE->GOLD;
            case SARDINE->SARDINE_BLUE;case ANCHOVY->ANCHOVY_SILVER;case MACKEREL->MACKEREL_BLUE;case SNAPPER->RED;};
    }

    private void drawWeatherEffects() {
        // Effects stay behind the HUD so warnings and interaction prompts remain readable.
        if(scene.heat>.02f||scene.heatwave) {
            float amount=MathUtils.clamp(Math.max(scene.heat,scene.heatwave?.24f:0),0,1);
            float pulse=amount>.65f?.92f+.08f*MathUtils.sin(visualTime*3.2f):1;
            float width=180+amount*150,opacity=(.12f+amount*.62f)*pulse;
            hud.horizontalGradient(0,0,width,720,HEAT_RED,opacity,0);
            hud.horizontalGradient(1280-width,0,width,720,HEAT_RED,0,opacity);
        }
        if(scene.waveWarning>.01f||scene.waveImpact>.01f) {
            hud.rect(0,0,1280,36+scene.waveImpact*60,TEAL,.07f+scene.waveImpact*.13f);
            float danger=MathUtils.clamp(Math.abs(scene.boatTilt),0,1);
            if(scene.boatTilt<-.02f)hud.horizontalGradient(0,0,240,720,GOLD,.12f+danger*.30f,0);
            if(scene.boatTilt>.02f)hud.horizontalGradient(1040,0,240,720,GOLD,0,.12f+danger*.30f);
        }
        if(scene.leakDanger>0) {
            for(int i=0;i<12;i++) {
                float rise=(visualTime*.7f+i*.618f)%1;
                float x=30+(i*107)%1220,y=rise*65;
                hud.line(x,y,x-5,y+12,2,TEAL,scene.leakDanger*(1-rise)*.5f);
            }
        }
        if(scene.crateLoose) {
            float pulse=.23f+.14f*MathUtils.sin(visualTime*4);
            hud.rect(0,0,140,5,GOLD,pulse);hud.rect(0,0,5,125,GOLD,pulse);
            hud.rect(1140,0,140,5,GOLD,pulse);hud.rect(1275,0,5,125,GOLD,pulse);
        }
        if(!scene.sharks.isEmpty()) {
            float opacity=(.08f+scene.sharkDanger*.25f)*(.7f+.3f*MathUtils.sin(visualTime*4));
            hud.horizontalGradient(0,0,125,720,RED,opacity,0);
            hud.horizontalGradient(1155,0,125,720,RED,0,opacity);
        }
        if(scene.flood>.6f)hud.rect(0,0,1280,18+scene.flood*27,TEAL,scene.flood*.15f);
    }

    private String bearing(float x,float z) {
        float desired=MathUtils.atan2(x-playerX,-(z-playerZ))*MathUtils.radiansToDegrees;
        float angle=MathUtils.atan2(MathUtils.sinDeg(desired-yaw),MathUtils.cosDeg(desired-yaw))*MathUtils.radiansToDegrees;
        if(Math.abs(angle)<28)return "ahead";
        if(Math.abs(angle)>140)return "behind you";
        return angle<0?"to your left":"to your right";
    }
    private void drawDayEnd() {
        backdrop("SUNSET", "The day's catch", "The cheapest fish go home first. Rarer surplus earns more.");
        hud.label("ON BOARD",382,396,MUTED);hud.text("bold",session.catchCount()+" fish",382,367,28,PAPER);
        hud.label("FAMILY RESERVE",690,396,MUTED);hud.text("bold",session.foodUnits()+" / "+session.foodTarget()+" fish",690,367,28,session.foodUnits()>=session.foodTarget()?TEAL:RED);
        hud.wrap(session.foodUnits()>=session.foodTarget()?"There is enough for home. The remaining catch can pay for tomorrow's equipment.":"Send every fish home. Tonight's shortage will stay with the family; tomorrow brings another chance. There is no surplus to sell.",382,300,524,17,PAPER);
        if(hud.button("Send the fish home","RESERVE FOOD, THEN SELL SURPLUS",382,149,516,66,true,true)||enterPressed()) {session.settle();saveCheckpoint();}
    }
    private void drawShop() {
        hud.panel(0,0,1280,720,.78f);
        hud.label("DAY "+session.dayNumber()+" COMPLETE",54,671,TEAL);
        hud.text("display","Home comes first.",51,628,42,PAPER);
        Settlement settled=session.settlement();
        if(settled!=null) {
            hud.text(settled.reservedFish().size()+" fish sent home  /  "+settled.foodRequired()+" needed  /  "+settled.soldFish().size()+" surplus fish sold",56,569,16,MUTED);
            hud.label("SURPLUS EARNINGS",931,670,MUTED);hud.text("bold","+PHP "+settled.saleIncome(),931,640,24,TEAL);
        }
        hud.text("bold","Prepare for Day "+(session.dayNumber()+1),55,518,21,PAPER);
        hud.text(settled!=null&&!settled.success()?"Tonight's meal was short. Your family will remember, and tomorrow's story will reflect it.":"Upgrade your equipment, or save your earnings for the days ahead.",55,488,14,MUTED);
        List<UpgradeOffer> offers=session.upgrades();
        for(int i=0;i<offers.size();i++) {
            float cardWidth=(1170-16*(offers.size()-1))/offers.size();
            UpgradeOffer o=offers.get(i);float x=55+i*(cardWidth+16);
            hud.panel(x,224,cardWidth,225,.93f);hud.rect(x,446,cardWidth,3,i==0?GOLD:TEAL,.8f);
            hud.label("0"+(i+1)+"  /  "+o.id().name(),x+19,424,i==0?GOLD:TEAL);
            hud.text("bold",o.title(),x+15,392,16,PAPER);
            hud.wrap(o.description(),x+15,355,cardWidth-30,13,MUTED);
            hud.text("LEVEL "+o.level()+" / "+o.maxLevel(),x+19,297,11,GOLD);
            boolean max=o.level()>=o.maxLevel();
            if(hud.button(max?"Fully upgraded":"PHP "+o.cost(),max?"":o.affordable()?"Buy upgrade":"Save more to afford this",x+10,235,cardWidth-20,48,!max&&o.affordable(),false)) {
                if(session.buyUpgrade(o.id())) {audio.play("buy");saveCheckpoint();}
            }
        }
        hud.label("YOUR SAVINGS",57,179,GOLD);hud.text("bold","PHP "+session.coins(),55,153,28,PAPER);
        if(hud.button("Tomorrow's forecast","CONTINUE TO DAY "+(session.dayNumber()+1),852,109,371,67,true,true)||enterPressed()) {
            session.beginNextDay();resetPlayer();saveCheckpoint();
        }
        hud.text("F1  Controls     ESC  Save and return to title",56,61,12,MUTED);
    }
    private void drawFailed() {
        boolean flooded=session.flood()>=100;
        String heading=session.heat()>=100?"The heat took over.":flooded?"The sea got in.":"The boat gave way.";
        backdrop("DAY "+session.dayNumber()+" / TRY AGAIN",heading,session.message());
        hud.wrap("Retry this day with the money and equipment you had at dawn. Completed days stay completed.",382,390,516,19,MUTED);
        hud.wrap(session.heat()>=100?"Reach the canvas shade and stop fishing to cool down. The heat meter is a temporary condition, not a general health bar.":"Bail water, patch breaches, counterbalance waves, and spear sharks from their rail. Watch the hazard warnings.",382,302,516,16,PAPER);
        if(hud.button("Retry Day "+session.dayNumber(),"RESTORE THE DAWN CHECKPOINT",382,149,516,66,true,true)||enterPressed()) {session.retryDay();resetPlayer();saveCheckpoint();}
    }
    private void drawWon() {
        if(session.practiceMode()) {
            backdrop("PLAYTEST COMPLETE","Day "+session.dayNumber()+" complete",session.catchCount()+" fish caught. Your campaign save is unchanged.");
            hud.wrap("Try another day from Choose stage, or return to your saved voyage.",382,390,516,23,PAPER);
            if(hud.button("Choose another stage","PLAYTEST",382,235,516,60,true,true)) {returnToTitle();chooseStage=true;}
            if(hud.button("Return to the harbor","",382,149,516,60,true,false)||enterPressed())returnToTitle();
            return;
        }
        boolean fed=session.family().allDaysFed();
        backdrop("THE FIFTH EVENING",fed?"Everyone is fed.":"You made it home.",fed?"For five days, you brought enough home.":"Five days survived. Every catch, and every shortfall, mattered.");
        hud.wrap("The harbor is closing. Tonight, the boat can rest. Beyond the rain, a light is still on at home.",382,390,516,23,PAPER);
        hud.label("FAMILY",382,279,TEAL);hud.text("bold",fed?"Five days provided for":session.family().shortfallDays()+" days with a shortfall",382,252,20,PAPER);
        hud.label("SAVINGS",690,279,GOLD);hud.text("bold","PHP "+session.coins(),690,252,22,PAPER);
        if(hud.button("Return to the harbor","TITLE SCREEN",382,149,516,66,true,true)||enterPressed())returnToTitle();
    }
    private void backdrop(String kicker,String heading,String subheading) {
        hud.panel(0,0,1280,720,.5f);hud.panel(340,100,600,534,.95f);hud.rect(340,100,3,534,GOLD,1);
        hud.label(kicker,382,591,GOLD);hud.text("display",heading,378,548,38,PAPER);hud.wrap(subheading,382,476,516,17,MUTED);
        hud.rect(382,431,516,1,PAPER,.15f);
    }
    private void drawPause() {
        hud.panel(0,0,1280,720,.68f);hud.panel(405,147,470,457,.97f);
        hud.label("THE SEA CAN WAIT A MOMENT",445,565,GOLD);hud.text("display","Paused",441,521,48,PAPER);
        hud.wrap("Your current attempt is paused. Leaving the game resumes this day from dawn.",445,451,390,16,MUTED);
        if(hud.button("Return to the deck","RESUME",445,329,390,61,true,true)) {paused=false;captureCursor(true);}
        if(hud.button("Controls and comfort","",445,269,390,44,true,false))help=true;
        if(hud.button(session.practiceMode()?"Leave playtest":"Save and return to title",session.practiceMode()?"CAMPAIGN SAVE STAYS SEPARATE":"CURRENT DAY RESUMES FROM DAWN",445,192,390,61,true,false))returnToTitle();
    }
    private void drawHelp() {
        hud.panel(0,0,1280,720,.88f);hud.panel(180,57,920,609,.98f);
        hud.label("ON DECK",219,626,GOLD);hud.text("display","A little preparation.",216,587,39,PAPER);
        String[][] rows={{"W A S D","Walk on the central floor; movement puts the line away"},{"HOLD / RELEASE CLICK","Charge range and cast toward clear water"},{"CLICK ON BITE","Set the hook when the actual fish takes the bait"},{"HOLD / RELEASE CLICK","Reel; ease off before strain, reel before slack"},{"1 - 4 / WHEEL","Rod, bucket, hammer, spear; Q puts the line away"},{"E + A / D","Grip both rails and follow the wave cue"},{"SHADE / SPACE","Put the line away to cool / jump with headroom"},{"ESC / F1","Pause / help; release buttons before resuming"}};
        for(int i=0;i<rows.length;i++) {
            float y=511-i*37;hud.text("bold",rows[i][0],221,y,12,GOLD);hud.text(rows[i][1],385,y,14,PAPER);
        }
        hud.rect(219,195,840,1,PAPER,.15f);
        hud.wrap("Bucket/hammer: hold click or E near the seam, crate or rail. Spear: two spaced aimed clicks. E recovers marked gear. M sound; F11 fullscreen.",220,177,825,14,MUTED);
        String comfort=steadyCamera?"Steady camera: ON":"Steady camera: OFF";
        if(hud.button(comfort,"V TO TOGGLE",219,76,252,51,true,false))steadyCamera=!steadyCamera;
        if(hud.button("Look: "+(sensitivity<.1f?"gentle":sensitivity>.15f?"fast":"standard"),"CLICK TO CYCLE",487,76,252,51,true,false))sensitivity=sensitivity<.1f?.13f:sensitivity>.15f?.08f:.19f;
        if(hud.button("Back","",755,76,304,51,true,true)) {help=false;captureCursor(!title&&!paused&&isPlaying());}
    }
    private void drawCredits() {
        hud.panel(0,0,1280,720,.8f);hud.panel(260,82,760,556,.97f);
        hud.label("CIS 2103 / OBJECT ORIENTED PROGRAMMING",306,598,GOLD);
        hud.text("display","Fifth Tide",301,551,48,PAPER);
        hud.wrap("Concept and project: the project owner and team\nUniversity of San Carlos\nImplementation assistance: ChatGPT",306,471,660,19,PAPER);
        hud.wrap("Inspired by the lives of fishers in the eastern Philippines and the pressure that typhoons and a changing climate place on family livelihoods.",306,354,660,17,MUTED);
        hud.wrap("Built with Java and LibGDX. Procedural scenery, weather and audio; project-local boat model. DejaVu typography. Dependency licenses and the original proposal are included with the source.",306,276,660,15,MUTED);
        if(hud.button("Back to the harbor","",306,115,666,53,true,true))credits=false;
    }

    private boolean saveCheckpoint() {
        if(session==null)return false;
        if(debug||session.practiceMode())return true;
        try {Path parent=savePath.toAbsolutePath().getParent();if(parent!=null)Files.createDirectories(parent);session.save(savePath);hasSave=true;return true;}
        catch(Exception e) {notifyPlayer("Checkpoint could not be saved. Keep this window open to continue.");System.err.println("Save failed: "+e);return false;}
    }
    private void notifyPlayer(String message) {toast=message;toastTime=5;}
    private void capture(String name) {
        try {
            Files.createDirectories(captureDir);
            Pixmap p=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
            PixmapIO.writePNG(Gdx.files.absolute(captureDir.resolve(name+".png").toAbsolutePath().toString()),p,-1,true);p.dispose();
            String info="title="+title+"\nphase="+(session==null?"NONE":session.phase())+"\nday="+(session==null?0:session.dayNumber())+"\npaused="+paused+"\nhelp="+help+"\ntimeRemaining="+(session==null?0:session.timeRemaining())+"\nplayerX="+playerX+"\nplayerZ="+playerZ+"\nyaw="+yaw+"\npitch="+pitch+"\nfishing="+(session==null?"NONE":session.fishing().state())+"\ncatchCount="+(session==null?0:session.catchCount())+"\n";
            if(session!=null) {
                info+="equippedTool="+equippedTool+"\npractice="+session.practiceMode()+"\nfog="+scene.fogAmount+"\nboatTilt="+scene.boatTilt+"\njumpHeight="+jumpHeight+"\nrain="+scene.rain+"\nrodLevel="+scene.rodLevel+"\n";
                info+="fishing="+session.fishing()+"\nspearEquipped="+scene.spearEquipped+"\nspearKick="+scene.spearKick+"\n";
                for(HazardView hazard:session.hazards()) info+="hazard_"+hazard.id()+"="+hazard.type()+","+hazard.x()+","+hazard.z()+","+hazard.progress()+","+hazard.timeRemaining()+"\n";
                for(FishView fish:session.fish())info+="fish_"+fish.id()+"="+fish.x()+","+fish.z()+","+fish.activity()+"\n";
            }
            Files.writeString(captureDir.resolve(name+".txt"),info);
            System.out.println("CAPTURE "+captureDir.resolve(name+".png"));
        } catch(Exception e) {System.err.println("Capture failed: "+e);}
    }
    private boolean verifySmokeViewport() {
        // Check the actual world viewport before the HUD applies its own viewport.
        smokeViewport.clear();
        Gdx.gl.glGetIntegerv(GL20.GL_VIEWPORT,smokeViewport);
        int width=Gdx.graphics.getBackBufferWidth(),height=Gdx.graphics.getBackBufferHeight();
        boolean matches=smokeViewport.get(0)==0&&smokeViewport.get(1)==0
                &&smokeViewport.get(2)==width&&smokeViewport.get(3)==height;
        if(!matches||!smokeViewportLogged) {
            String result="World viewport "+(matches?"PASS":"FAIL")
                    +" logical="+Gdx.graphics.getWidth()+"x"+Gdx.graphics.getHeight()
                    +" backbuffer="+width+"x"+height+" viewport="+smokeViewport.get(0)+","+smokeViewport.get(1)
                    +","+smokeViewport.get(2)+","+smokeViewport.get(3);
            smokeEvents.add(result);System.out.println(result);smokeViewportLogged=true;
        }
        if(!matches)finishSmoke(false);
        return matches;
    }
    private void smokeAutomation() {
        if(frame<8)return;
        if(frame==8) {session=new GameSession(72831);title=false;resetPlayer();smokeHold=8;return;}
        if(smokeHold>0) {smokeHold--;return;}
        if(session==null)return;
        switch(session.phase()) {
            case STORY -> {session.startDay();resetPlayer();smokeEvents.add("Started day "+session.dayNumber());smokeHold=5;}
            case PLAYING -> {
                if(smokeCapturedDay!=session.dayNumber()) {smokeCapturedDay=session.dayNumber();smokeHold=3;return;}
                for(int i=0;i<14&&session.phase()==GameSession.Phase.PLAYING;i++) {
                    HazardView shark=session.hazards().stream().filter(h->h.type()==Hazard.Type.SHARK).findFirst().orElse(null);
                    if(shark!=null&&!smokeSharkCaptured) {
                        aimSmokeShark(shark);smokeHold=3;return;
                    }
                    if(session.fishing().state()==FishingState.BITE&&!smokeFishCaptured.contains(session.fishing().species())) {
                        smokeHold=3;return;
                    }
                    boolean repair=session.hazards().stream().anyMatch(h->h.type()==Hazard.Type.LEAK)||session.flood()>8;
                    boolean crate=session.hazards().stream().anyMatch(h->h.type()==Hazard.Type.CRATE);
                    boolean cooling=session.heat()>25;
                    boolean gear=session.displacedTool()!=null;
                    if(repair||crate||cooling||gear||shark!=null) {
                        session.cancelFishing();
                        session.setFishingHeld(false);
                        for(HazardView h:session.hazards()) if(h.type()==Hazard.Type.LEAK)session.patchLeak(h.id(),.12f);
                        session.bailWater(.12f);session.secureCrate(.12f);session.recoverGear(.12f);
                        if(shark!=null&&session.spearShark(shark.id(),shark.x()-Math.signum(shark.x())*1.4f,shark.z())) {
                            spearKick=1;
                            if(session.hazards().stream().noneMatch(h->h.id()==shark.id()))smokeSharkRepelled=true;
                            if(!smokeSpearCaptured) {aimSmokeShark(shark);smokeHold=3;return;}
                        }
                    } else {
                        equippedTool=Tool.ROD;
                        if(session.fishing().state()==FishingState.BITE)session.attemptHook();
                        else if(session.fishing().state()==FishingState.HOOKED)session.setFishingHeld(session.fishing().tension()<.65f);
                        else if(session.fishing().state()==FishingState.NONE&&!session.fish().isEmpty()) {
                            FishView f=session.fish().get(0);float d=(float)Math.hypot(f.x(),f.z()-.4f);
                            session.beginCast(0,.4f,true);session.tick(Math.max(.01f,(d-4.5f)/7f*1.2f),0,.4f,true);
                            session.releaseCast(f.x(),-.3f,f.z()-.4f,true);castKick=1;
                        }
                    }
                    float simulatedX=0;
                    if(session.balanceSide()!=0) {session.cancelFishing();session.braceWave(true);}
                    session.tick(.12f,simulatedX,2.5f,cooling,session.balanceSide());
                }
                yaw=-80;pitch=-17;playerX=-.35f;playerZ=.4f;
            }
            case DAY_END -> {session.settle();smokeEvents.add("Settled day "+session.dayNumber()+" phase="+session.phase());saveCheckpoint();smokeHold=5;}
            case SHOP -> {
                for(UpgradeOffer offer:session.upgrades()) if(offer.affordable())session.buyUpgrade(offer.id());
                saveCheckpoint();
                try {session=GameSession.load(savePath);}catch(Exception e){throw new RuntimeException(e);}
                session.beginNextDay();smokeHold=5;
            }
            case FAILED -> {
                smokeEvents.add("Unexpected failure on day "+session.dayNumber()+": "+session.message());
                if(++smokeRetries>1){finishSmoke(false);return;}session.retryDay();smokeHold=5;
            }
            case WON -> {if(smokeHold==0&&frame>50)finishSmoke(true);}
        }
    }
    private void aimSmokeShark(HazardView shark) {
        playerX=shark.x()-Math.signum(shark.x())*1.4f;playerZ=shark.z()+.25f;
        yaw=MathUtils.atan2(shark.x()-playerX,-(shark.z()-playerZ))*MathUtils.radiansToDegrees;
        pitch=-30;equippedTool=Tool.SPEAR;
    }
    private void smokeCapture() {
        if(frame==5)capture("01-title");
        if(frame==12)capture("02-story");
        if(session==null)return;
        if(session.phase()==GameSession.Phase.PLAYING) {
            if(catchFlash>0&&latestFish!=null&&smokeCaughtSpecies.add(latestFish.species()))
                capture("caught-"+latestFish.species().name().toLowerCase(java.util.Locale.ROOT));
            if(!scene.sharks.isEmpty()&&!smokeSharkCaptured) {capture("shark-warning");smokeSharkCaptured=true;}
            if(scene.spearKick>0&&!smokeSpearCaptured) {capture("shark-spear");smokeSpearCaptured=true;}
            if(session.fishing().state()==FishingState.BITE&&smokeFishCaptured.add(session.fishing().species()))
                capture("bite-"+session.fishing().species().name().toLowerCase(java.util.Locale.ROOT));
            if(scene.heatwave&&!smokeHeatCaptured) {capture("weather-heat");smokeHeatCaptured=true;}
            if(scene.wind>0&&!smokeWindCaptured) {capture("weather-wind");smokeWindCaptured=true;}
            if(scene.rain>.4f&&!smokeRainCaptured) {capture("weather-rain");smokeRainCaptured=true;}
            if(catchFlash>0&&!smokeCatchCaptured) {capture("catch-species");smokeCatchCaptured=true;}
            if(scene.rodLevel!=smokeRodCaptured) {capture("rod-level-"+scene.rodLevel);smokeRodCaptured=scene.rodLevel;}
            if(session.dayNumber()==1&&session.dayProgress()>.48f&&!smokeNoonCaptured) {capture("sun-noon");smokeNoonCaptured=true;}
            if(session.dayNumber()==1&&session.dayProgress()>.94f&&!smokeSunsetCaptured) {capture("sun-sunset");smokeSunsetCaptured=true;}
        }
        if(session.phase()==GameSession.Phase.PLAYING&&smokeHold==2)capture("day-"+session.dayNumber()+"-deck");
        if(session.phase()==GameSession.Phase.SHOP&&smokeHold==3)capture("day-"+session.dayNumber()+"-shop");
        if(session.phase()==GameSession.Phase.WON&&smokeHold==3)capture("06-ending");
        if(session.phase()==GameSession.Phase.PLAYING&&session.fishing().state()==FishingState.BITE&&!smokeQteCaptured) {capture("03-fishing");smokeQteCaptured=true;}
        if(session.phase()==GameSession.Phase.PLAYING&&session.dayNumber()==5&&session.dayProgress()>.65f&&!smokeStormCaptured) {capture("05-typhoon");smokeStormCaptured=true;}
    }
    private void finishSmoke(boolean success) {
        if(success) {
            boolean presentation=smokeHeatCaptured&&smokeWindCaptured&&smokeRainCaptured
                &&smokeCatchCaptured&&smokeNoonCaptured&&smokeSunsetCaptured&&smokeRodCaptured==2
                &&smokeSharkCaptured&&smokeSpearCaptured&&smokeSharkRepelled
                &&smokeFishCaptured.size()==Fish.Species.values().length&&smokeCaughtSpecies.size()==Fish.Species.values().length;
            smokeEvents.add("Presentation coverage "+(presentation?"PASS":"FAIL")+": heat="+smokeHeatCaptured
                +", wind="+smokeWindCaptured+", rain="+smokeRainCaptured+", catch="+smokeCatchCaptured
                +", noon/sunset="+smokeNoonCaptured+"/"+smokeSunsetCaptured+", rod="+smokeRodCaptured
                +", shark/spear/repelled="+smokeSharkCaptured+"/"+smokeSpearCaptured+"/"+smokeSharkRepelled+", bites="+smokeFishCaptured+", caught="+smokeCaughtSpecies);
            success=presentation;
        }
        try {
            Files.createDirectories(captureDir);
            Files.writeString(captureDir.resolve("smoke-result.txt"),(success?"PASS":"FAIL")+"\n"+String.join("\n",smokeEvents)+"\n");
        }catch(IOException e){throw new RuntimeException(e);}
        System.out.println("SMOKE "+(success?"PASS":"FAIL")+" frames="+frame);Gdx.app.exit();
    }
    @Override public void resize(int width,int height) {
        if(camera!=null){camera.viewportWidth=width;camera.viewportHeight=height;camera.update();}
        if(world!=null)world.resize(width,height);if(hud!=null)hud.resize(width,height);
    }
    @Override public void pause() {if(!debug&&isPlaying()&&!title){paused=true;captureCursor(false);saveCheckpoint();}}
    @Override public void dispose() {saveCheckpoint();if(world!=null)world.dispose();if(hud!=null)hud.dispose();if(audio!=null)audio.dispose();}
}
