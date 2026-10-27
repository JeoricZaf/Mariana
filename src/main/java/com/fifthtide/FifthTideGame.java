package com.fifthtide;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.fifthtide.input.HeldInputGate;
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

import static com.fifthtide.ui.GameHud.*;

/** Coordinates domain objects, first-person input and presentation. */
public final class FifthTideGame extends ApplicationAdapter {
    private static final Color HEAT_RED=Color.valueOf("D52F28");
    private final Path savePath, captureDir;
    private final boolean smoke, startMuted;
    private WorldRenderer world;
    private GameHud hud;
    private AudioDirector audio;
    private PerspectiveCamera camera;
    private GameSession session;
    private final SceneState scene = new SceneState();
    private final Vector3 direction = new Vector3(), projection = new Vector3();
    private boolean title=true, paused=false, help=false, credits=false, hasSave=false, confirmNew=false;
    private final MouseLookFilter mouseLook = new MouseLookFilter();
    private final FishingButtons fishingInput = new FishingButtons();
    private final HeldInputGate toolUse = new HeldInputGate();
    private Tool equippedTool = Tool.ROD;
    private int scrollSteps;
    private boolean chooseStage;
    private GameSession campaignSession;
    private FishingButtons.Frame fishingButtons;
    private static final Color SARDINE_BLUE=Color.valueOf("84b8d9"), ANCHOVY_SILVER=Color.valueOf("c0d4bf"),
        MACKEREL_BLUE=Color.valueOf("6dabc4");
    private float jumpHeight, jumpSpeed, castKick, reelKick, workAmount, spearKick;
    private Fish latestFish;
    private boolean steadyCamera=false, cursorCaptured=false;
    private float yaw=0, pitch=-7, playerX=0, playerZ=.4f, visualTime=0, walkTime=0, catchFlash=0, impact=0;
    private float sensitivity=.13f, toastTime=0;
    private String toast="", interaction="", interactionDetail="";
    private float interactionProgress=0;
    private int targetSpot=-1, targetLeak=-1, targetShark=-1, seenCatch=0;
    private Action targetAction=Action.NONE;
    private FishingState lastFishing=FishingState.NONE;
    private GameSession.Phase previousPhase;
    private int frame=0, smokeHold=0, smokeCapturedDay=0, smokeRetries=0, lastThunderCycle=-1;
    private boolean previousWave=false;
    private boolean smokeQteCaptured=false, smokeStormCaptured=false, smokePetCaptured=false;
    private boolean smokeHeatCaptured,smokeWindCaptured,smokeRainCaptured,smokeCatchCaptured,smokeNoonCaptured,smokeSunsetCaptured;
    private int smokeRodCaptured=-1;
    private boolean smokeSharkCaptured, smokeSpearCaptured, smokeSharkRepelled;
    private final java.util.EnumSet<Fish.Species> smokeFishCaptured=java.util.EnumSet.noneOf(Fish.Species.class);
    private final java.util.EnumSet<Fish.Species> smokeCaughtSpecies=java.util.EnumSet.noneOf(Fish.Species.class);
    private boolean smokeViewportLogged=false;
    private final IntBuffer smokeViewport;
    private boolean bailing=false;
    private String lastDogAlert="";
    private final List<String> smokeEvents=new ArrayList<>();
    private enum Action { NONE, FISH, PATCH, PUMP, CRATE, SHELTER, GEAR, PET, SPEAR }

    public FifthTideGame(Path savePath,Path captureDir,boolean smoke,boolean startMuted) {
        this.savePath=savePath;this.captureDir=captureDir;this.smoke=smoke;this.startMuted=startMuted;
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
        if(!smoke&&Files.isRegularFile(savePath)) {
            try { session=GameSession.load(savePath);hasSave=true; }
            catch(Exception e) { notifyPlayer("The saved voyage could not be read. New Game starts a fresh voyage."); }
        }
        scene.day=1;scene.storm=.08f;
        Gdx.input.setCursorCatched(false);
        System.out.println("FIFTH TIDE ready | "+Gdx.gl.glGetString(GL20.GL_RENDERER));
    }

    @Override public void render() {
        frame++;
        float dt=Math.min(Gdx.graphics.getDeltaTime(),.05f);
        if(!paused&&!help&&!credits)visualTime+=dt;
        if(!paused&&!help&&!credits) {catchFlash=Math.max(0,catchFlash-dt);castKick=Math.max(0,castKick-dt*2.8f);reelKick=Math.max(0,reelKick-dt*2f);spearKick=Math.max(0,spearKick-dt*2.5f);}
        impact=Math.max(0,impact-dt*1.4f);toastTime=Math.max(0,toastTime-dt);
        globalInput();
        mouseLook.advance(dt);
        if(smoke)smokeAutomation();
        if(!title&&session!=null&&session.phase()==GameSession.Phase.PLAYING&&!paused&&!help&&!credits&&!smoke) {
            selectTool();
            sampleFishingButtons();
            movePlayer(dt);
            updateCamera(false);
            findInteraction();
            handleInteraction(dt);
            session.tick(dt,playerX,playerZ,underShade());
        }
        if(session!=null&&!title) {
            observeSession();
            updateScene();
        } else {
            scene.day=1;scene.storm=.12f;scene.dayProgress=.26f;scene.flood=0;
            scene.rain=0;scene.wind=0;scene.heat=0;scene.heatwave=false;scene.petAmount=0;scene.boatTilt=0;scene.balanceSide=0;scene.bailing=false;
            scene.spots.clear();scene.leaks.clear();scene.sharks.clear();scene.waveWarning=0;scene.crateLoose=false;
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
        scene.braceAmount=0;
        scene.cameraBob=steadyCamera?0:(float)Math.sin(walkTime)*.015f;
        scene.steadyCamera=steadyCamera;
        scene.castKick=castKick;scene.reelKick=reelKick;scene.workAmount=workAmount;scene.catchAmount=MathUtils.clamp((catchFlash-1.2f)/1.8f,0,1);
        scene.catchSpecies=latestFish==null?0:latestFish.species().ordinal();
        world.render(camera,scene,dt);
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
        hud.end();
        audio.update(scene.storm,inWorld&&!paused&&!help,Math.abs(scene.boatTilt));
        if(Gdx.input.isKeyJustPressed(Input.Keys.F12)) capture("capture-"+System.currentTimeMillis());
        if(smoke)smokeCapture();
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
    private boolean underShade() {return Math.abs(playerX)<1.55f&&playerZ>1.3f&&playerZ<3.18f;}
    private void captureCursor(boolean capture) {
        if(smoke)return;
        if(cursorCaptured!=capture) {
            cursorCaptured=capture;Gdx.input.setCursorCatched(capture);mouseLook.captureChanged();
            fishingInput.blockUntilRelease();toolUse.blockUntilRelease();
        }
    }
    private void movePlayer(float dt) {
        if(cursorCaptured) {
            if(mouseLook.accepts(Gdx.input.getDeltaX(),Gdx.input.getDeltaY(),Gdx.graphics.getWidth(),Gdx.graphics.getHeight())) {
                yaw=(yaw+Gdx.input.getDeltaX()*sensitivity+3600)%360;
                pitch=MathUtils.clamp(pitch-Gdx.input.getDeltaY()*sensitivity,-75,72);
            }
        }
        if(Gdx.input.isKeyJustPressed(Input.Keys.SPACE)&&session.fishing().state()==FishingState.NONE&&jumpHeight==0) {
            jumpSpeed=3.7f;session.jump(playerX,playerZ);
        }
        if(jumpSpeed!=0||jumpHeight>0) {
            boolean fastFall=Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT)||Gdx.input.isKeyPressed(Input.Keys.CONTROL_RIGHT);
            jumpHeight=Math.max(0,jumpHeight+jumpSpeed*dt);
            jumpSpeed-=(fastFall?38f:jumpSpeed>0?10f:13f)*dt;
            if(jumpHeight==0)jumpSpeed=0;
        }
        float f=0,s=0;
        if(Gdx.input.isKeyPressed(Input.Keys.W))f++;
        if(Gdx.input.isKeyPressed(Input.Keys.S))f--;
        if(Gdx.input.isKeyPressed(Input.Keys.D)&&!fishingButtons.consumeD())s++;
        if(Gdx.input.isKeyPressed(Input.Keys.A)&&!fishingButtons.consumeA())s--;
        if(f!=0||s!=0) {
            if(session.fishing().state()!=FishingState.NONE)session.cancelFishing();
            float length=(float)Math.sqrt(f*f+s*s);f/=length;s/=length;
            float speed=Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)?3.5f:2.6f;
            float dx=(MathUtils.sinDeg(yaw)*f+MathUtils.cosDeg(yaw)*s)*speed*dt;
            float dz=(-MathUtils.cosDeg(yaw)*f+MathUtils.sinDeg(yaw)*s)*speed*dt;
            float nx=MathUtils.clamp(playerX+dx,-3.65f,3.65f);
            if(walkable(nx,playerZ))playerX=nx;
            float nz=MathUtils.clamp(playerZ+dz,-7.2f,7.1f);
            if(walkable(playerX,nz))playerZ=nz;
            walkTime+=dt*speed*2.8f;
        }
    }
    private boolean walkable(float x,float z) {
        // A fixed collision plane and simple prop bounds keep movement deterministic.
        if(x> -1.93f&&x<1.93f&&z>3.18f&&z<6.78f)return false;
        if(Math.abs(x-2.7f)<.62f&&Math.abs(z-4.5f)<.7f)return false;
        if(Math.abs(x+3.4f)<.27f&&Math.abs(z+4.8f)<.27f)return false;
        if(Math.abs(x-2.35f)<.34f&&Math.abs(z-1.7f)<.62f)return false;
        return true;
    }
    private void updateCamera(boolean cinematic) {
        if(cinematic) {
            float angle=visualTime*.018f;
            camera.position.set(14+(float)Math.sin(angle)*1.6f,9.8f,-17.5f);
            camera.up.set(0,1,0);camera.lookAt(0,1.2f,0);
        } else {
            float bob=steadyCamera?0:(float)Math.sin(walkTime)*.025f;
            camera.position.set(playerX,2.65f+bob+jumpHeight,playerZ);
            camera.direction.set(MathUtils.sinDeg(yaw)*MathUtils.cosDeg(pitch),MathUtils.sinDeg(pitch),-MathUtils.cosDeg(yaw)*MathUtils.cosDeg(pitch));
            camera.up.set(0,1,0);
        }
        camera.update();
    }
    private float distance(float x,float z) {return (float)Math.sqrt((x-playerX)*(x-playerX)+(z-playerZ)*(z-playerZ));}
    private void selectTool() {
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
        return Math.abs(playerX)>2.45f||playerZ< -5.8f;
    }
    private void findInteraction() {
        targetAction=Action.NONE;targetSpot=-1;targetLeak=-1;targetShark=-1;interaction="";interactionDetail="";interactionProgress=0;
        if(!isPlaying()||paused||help)return;
        if(session.fishing().state()!=FishingState.NONE) {
            boolean alternating=session.fishing().state()==FishingState.STRIKE&&session.fishing().species().minigame()==Fish.Minigame.ALTERNATE;
            interaction=alternating?"A / D work the rod during this catch":"Stay still and watch the line";
            interactionDetail="Q or a different tool reels in. Follow the fish prompt after the bite.";return;
        }
        Tool lost=session.displacedTool();
        if(lost!=null&&distance(session.gearX(),session.gearZ())<1.85f) {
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
            direction.set(hazard.x()-playerX,1.35f-camera.position.y,hazard.z()-playerZ).nor();
            float aim=direction.dot(camera.direction);
            if(aim>bestSharkAim) {
                bestSharkAim=aim;targetShark=hazard.id();interactionProgress=hazard.progress();
            }
        }
        if(targetShark>=0) {
            targetAction=Action.SPEAR;interaction="LEFT CLICK or E to thrust the spear";
            interactionDetail="Two hits per shark. Aim at the one you want to strike.";return;
        }
        if(equippedTool==Tool.HAMMER) {
            for(HazardView hazard:session.hazards())if(hazard.type()==Hazard.Type.LEAK&&distance(hazard.x(),hazard.z())<1.9f) {
                targetAction=Action.PATCH;targetLeak=hazard.id();interaction="Hold LEFT CLICK or E to hammer the leak shut";
                interactionDetail="After patching, equip the bucket (2) to clear the water.";interactionProgress=hazard.progress();return;
            }
            if(distance(2.7f,4.5f)<1.8f)for(HazardView hazard:session.hazards())if(hazard.type()==Hazard.Type.CRATE) {
                targetAction=Action.CRATE;interaction="Hold LEFT CLICK or E to secure the catch crate";
                interactionDetail="Hammer the loose fastenings back into place.";interactionProgress=hazard.progress();return;
            }
        }
        if(equippedTool==Tool.BUCKET) {
            if(atBailingPoint()) {targetAction=Action.PUMP;interaction="Hold LEFT CLICK or E to bail water";interactionDetail="Keep scooping until the hull is clear.";}
            else {interaction="Bring the bucket to a rail";interactionDetail="Hold LEFT CLICK or E at a rail to clear water.";}
            return;
        }
        direction.set(2.35f-playerX,1.9f-camera.position.y,1.7f-playerZ).nor();
        if(distance(2.35f,1.7f)<1.5f&&direction.dot(camera.direction)>.70f) {
            targetAction=Action.PET;interaction="E to pet Bantay";interactionDetail="A little company between catches.";return;
        }
        if(equippedTool!=Tool.ROD) {
            interaction=equippedTool==Tool.SPEAR?"Aim at a nearby shark to use your spear":"Find a leaking seam or a loose crate";
            interactionDetail="1 Rod   2 Bucket   3 Hammer   4 Spear   /   Mouse wheel changes tools";return;
        }
        if(!session.gearAvailable()) {interaction="Your fishing gear is on the deck";interactionDetail="Find the marked gear bag and hold E to retrieve it.";return;}
        float closest=.968f,farDistance=0;
        for(SpotView spot:session.spots()) {
            direction.set(spot.x()-camera.position.x,.12f-camera.position.y,spot.z()-camera.position.z).nor();
            float dot=direction.dot(camera.direction);
            if(dot>closest) {
                if(session.canReachSpot(spot.id(),playerX,playerZ)) {closest=dot;targetSpot=spot.id();}
                else farDistance=distance(spot.x(),spot.z());
            }
        }
        if(targetSpot>=0) {targetAction=Action.FISH;interaction="LEFT CLICK or E to cast";interactionDetail="Watch for the bite, then follow the fish prompt.";}
        else if(farDistance>0) {interaction="That shoal is too far away";interactionDetail=String.format("%.1f m away. Walk closer to the rail; casting range is 5 m.",farDistance);}
    }
    private boolean handleInteraction(float dt) {
        boolean holding=toolUse.accepts(Gdx.input.isButtonPressed(Input.Buttons.LEFT)||Gdx.input.isKeyPressed(Input.Keys.E));
        session.setFishingHeld(fishingButtons.hookHeld()&&equippedTool==Tool.ROD);
        bailing=false;workAmount=0;
        if(Gdx.input.isKeyJustPressed(Input.Keys.Q)) {if(session.fishing().state()!=FishingState.NONE)reelKick=1;session.cancelFishing();return false;}
        if(session.fishing().state()!=FishingState.NONE) {
            Fish.Minigame minigame=session.fishing().species().minigame();
            boolean waiting=session.fishing().state()==FishingState.WAITING;
            if(fishingButtons.spacePressed()&&(waiting||minigame!=Fish.Minigame.RANDOM_KEY&&minigame!=Fish.Minigame.ALTERNATE))pressFishingKey(' ');
            if(!waiting&&session.fishing().state()!=FishingState.NONE) {
                long keyCount=fishingButtons.letterPresses().stream().filter(key->
                    minigame==Fish.Minigame.ALTERNATE&&(key=='A'||key=='D')
                    ||minigame==Fish.Minigame.RANDOM_KEY&&"WASDQMV".indexOf(key)<0).count();
                if(keyCount>1) {pressFishingKey('\0');return false;}
                for(char key:fishingButtons.letterPresses()) {
                    boolean relevant=minigame==Fish.Minigame.ALTERNATE&&(key=='A'||key=='D')
                        ||minigame==Fish.Minigame.RANDOM_KEY&&"WASDQMV".indexOf(key)<0;
                    if(relevant)pressFishingKey(key);
                    if(session.fishing().state()==FishingState.NONE)break;
                }
            }
            return false;
        }
        if(holding&&(Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)||Gdx.input.isKeyJustPressed(Input.Keys.E))&&targetAction==Action.SPEAR&&equippedTool==Tool.SPEAR) {
            if(session.spearShark(targetShark,playerX,playerZ))spearKick=1;
        } else if(holding&&(Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)||Gdx.input.isKeyJustPressed(Input.Keys.E))&&targetAction==Action.FISH&&equippedTool==Tool.ROD) {
            if(session.startFishing(targetSpot,playerX,playerZ,underShade()))castKick=1;
        } else if(targetAction==Action.PET&&Gdx.input.isKeyJustPressed(Input.Keys.E))session.petDog(playerX,playerZ);
        else if(targetAction==Action.GEAR&&Gdx.input.isKeyPressed(Input.Keys.E)) {session.recoverGear(dt);workAmount=1;}
        else if(holding) {
            if(equippedTool==Tool.HAMMER&&(targetAction==Action.PATCH||targetAction==Action.CRATE)) {
                workAmount=1;
                if(targetAction==Action.PATCH)session.patchLeak(targetLeak,dt);else session.secureCrate(dt);
            } else if(equippedTool==Tool.BUCKET&&targetAction==Action.PUMP) {session.bailWater(dt);bailing=true;}
        }
        return false;
    }
    private void sampleFishingButtons() {
        StringBuilder down=new StringBuilder();
        for(int key=Input.Keys.A;key<=Input.Keys.Z;key++)
            if(Gdx.input.isKeyPressed(key))down.append((char)('A'+key-Input.Keys.A));
        FishingView fish=session.fishing();
        boolean alternating=fish.state()==FishingState.STRIKE&&fish.species().minigame()==Fish.Minigame.ALTERNATE;
        fishingButtons=fishingInput.poll(alternating,Gdx.input.isKeyPressed(Input.Keys.SPACE),
            false,down.toString());
    }
    private void pressFishingKey(char key) {
        reelKick=1;
        boolean success=session.pressFishingKey(key);
        if(!success&&session.fishing().state()==FishingState.NONE)audio.play("fail");
    }
    private void observeSession() {
        if(session.catchCount()>seenCatch) {latestFish=session.catches().get(session.catchCount()-1);catchFlash=3f;reelKick=1;audio.play("catch");}
        seenCatch=session.catchCount();
        FishingState fs=session.fishing().state();
        if(fs==FishingState.STRIKE&&lastFishing!=FishingState.STRIKE)audio.play("bite");
        lastFishing=fs;
        String dogAlert=session.dog().alert();
        if(!dogAlert.isEmpty()&&!dogAlert.equals(lastDogAlert)&&session.dog().alertRemaining()>0)audio.play("bark");
        lastDogAlert=dogAlert;
        if(previousPhase!=session.phase()) {
            previousPhase=session.phase();
            if(previousPhase!=GameSession.Phase.PLAYING) {captureCursor(false);saveCheckpoint();}
            if(previousPhase==GameSession.Phase.FAILED)audio.play("fail");
        }
    }
    private void updateScene() {
        scene.day=session.dayNumber();scene.dayProgress=session.dayProgress();scene.storm=session.storm();scene.flood=session.flood()/100;
        scene.rain=session.rainIntensity();scene.rodLevel=session.rod().level();scene.petAmount=session.dog().happyRemaining()/3f;
        scene.wind=0;scene.leakDanger=0;scene.sharkDanger=0;
        scene.heat=session.heat()/100;scene.boatTilt=session.boatTilt();scene.balanceSide=session.balanceSide();
        scene.gearLoose=session.displacedTool()!=null;scene.gearX=session.gearX();scene.gearZ=session.gearZ();
        scene.bailing=bailing&&!paused&&!help;scene.dogAlert=session.dog().alertRemaining()>0;
        scene.heatwave=false;
        scene.spots.clear();scene.leaks.clear();scene.sharks.clear();scene.waveWarning=0;scene.crateLoose=false;scene.crateProgress=0;
        for(SpotView spot:session.spots())scene.spots.add(new SceneState.SpotVisual(spot.id(),spot.x(),spot.z(),spot.lifeFraction()));
        for(HazardView hazard:session.hazards()) {
            if(hazard.type()==Hazard.Type.SHARK) {
                scene.sharks.add(new SceneState.SharkVisual(hazard.x(),hazard.z(),hazard.progress(),hazard.timeRemaining()));
                scene.sharkDanger=Math.max(scene.sharkDanger,hazard.severity());
            }
            if(hazard.type()==Hazard.Type.LEAK) {
                scene.leaks.add(new SceneState.LeakVisual(hazard.x(),hazard.z(),hazard.severity()));
                scene.leakDanger=Math.max(scene.leakDanger,hazard.severity());
            }
            if(hazard.type()==Hazard.Type.WAVE)scene.waveWarning=Math.max(.05f,1-hazard.timeRemaining()/WaveHazard.DURATION);
            if(hazard.type()==Hazard.Type.CRATE) {scene.crateLoose=true;scene.crateProgress=hazard.progress();}
            if(hazard.type()==Hazard.Type.HEATWAVE)scene.heatwave=true;
            if(hazard.type()==Hazard.Type.WIND)scene.wind=Math.max(scene.wind,.35f+hazard.severity()*.65f);
        }
        for(SpotView spot:session.spots())if(spot.id()==session.dog().spottedSpotId())scene.dogLookAngle=-MathUtils.atan2(spot.x()-2.35f,-(spot.z()-1.7f))*MathUtils.radiansToDegrees;
        scene.fishing=session.fishing().state()!=FishingState.NONE;scene.fishingProgress=session.fishing().progress();
        scene.fishOnLine=session.fishing().state()==FishingState.STRIKE;
        scene.hookedSpecies=scene.fishOnLine?(session.fishing().species().saleValue()>=500?2:session.fishing().species().saleValue()>=200?1:0):0;
        scene.reelEffort=scene.fishOnLine&&session.fishing().species()==Fish.Species.MEDIUM?session.fishing().challengeProgress():0;
        scene.castAmount=scene.fishing?1:0;scene.targetSpotId=scene.fishing?session.fishing().spotId():targetSpot;scene.repairProgress=interactionProgress;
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
    private void resetPlayer() {equippedTool=Tool.ROD;scrollSteps=0;bailing=false;spearKick=0;workAmount=0;playerX=0;playerZ=.4f;yaw=0;pitch=-8;walkTime=0;jumpHeight=0;jumpSpeed=0;castKick=0;reelKick=0;workAmount=0;latestFish=null;seenCatch=0;catchFlash=0;lastFishing=FishingState.NONE;targetAction=Action.NONE;}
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
                case WAVE -> WaveHazard.inJumpZone(playerX,playerZ,session.balanceSide())?"SPACE jump / CTRL fast fall":"Move to the gold rail "+bearing(session.balanceSide()*3f,playerZ);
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
            boolean inZone=WaveHazard.inJumpZone(playerX,playerZ,session.balanceSide());
            hud.panel(400,443,480,104,.94f);hud.rect(400,443,4,104,GOLD,1);
            hud.label("BALANCE / "+(session.balanceSide()<0?"PORT RAIL":"STARBOARD RAIL"),420,526,GOLD);
            String prompt=session.fishing().state()!=FishingState.NONE?"Q: REEL IN FIRST":inZone?"JUMP!":"MOVE TO GOLD SIDE";
            hud.text("bold",prompt,420,503,24,GOLD);
            hud.rect(420,452,108,33,INK,1);hud.centered("bold","SPACE",474,476,17,PAPER);
            hud.text("CTRL: faster fall",550,476,14,PAPER);
            hud.text("Keep jumping after each landing",550,456,11,MUTED);
        }
        if(session.heat()>1||scene.heatwave) {
            hud.panel(30,502,267,67,.8f);hud.label("HEAT STRESS  "+(int)session.heat()+"%",48,549,session.heat()>65?RED:GOLD);
            hud.bar(48,519,230,5,session.heat()/100,session.heat()>65?RED:GOLD);
        }
        if(session.dog().alertRemaining()>0) {
            hud.panel(30,417,267,68,.8f);hud.label("YOUR DOG NOTICED",48,464,TEAL);hud.wrap(session.dog().alert(),48,442,231,12,PAPER);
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
            boolean bite=fish.state()==FishingState.STRIKE;
            hud.panel(410,166,460,151,.94f);hud.rect(410,313,460,4,bite?GOLD:TEAL,1);
            String instruction=!bite?"WAIT FOR THE BITE":switch(fish.species().minigame()) {
                case TAP -> "SPRAT!  TAP NOW";
                case HOLD -> fish.needsRelease()?"BREAM!  RELEASE, THEN HOLD":"BREAM!  HOLD TO REEL";
                case TIMING -> "TREVALLY!  TAP IN THE GREEN";
                case MASH -> "SARDINE!  TEN QUICK TAPS";
                case RANDOM_KEY -> "ANCHOVY!  PRESS THE SHOWN KEY";
                case ALTERNATE -> "MACKEREL!  ALTERNATE A / D";
                case RHYTHM -> "SNAPPER!  HIT EVERY BEAT";
            };
            hud.centered("bold",instruction,640,289,17,bite?GOLD:PAPER);
            String controls=!bite?"Watch the line. Listen for the bell.":switch(fish.species().minigame()) {
                case TAP,HOLD,TIMING -> "SPACE";
                case MASH -> "SPACE  /  "+fish.presses()+" of 10";
                case RANDOM_KEY -> "One key. A wrong letter loses the fish.";
                case ALTERNATE -> fish.presses()+" of 8  /  NEXT: "+fish.requiredKey();
                case RHYTHM -> "SPACE on each beat  /  "+fish.presses()+" of 4";
            };
            hud.centered("body",controls,640,261,13,PAPER);
            if(bite&&fish.species().minigame()==Fish.Minigame.TIMING) {
                hud.rect(447,225,386,13,PAPER,.13f);
                hud.rect(447+386*fish.targetStart(),225,386*(fish.targetEnd()-fish.targetStart()),13,TEAL,1);
                hud.rect(445+386*fish.challengeProgress(),221,4,21,PAPER,1);
            } else if(bite&&fish.species().minigame()==Fish.Minigame.HOLD) {
                hud.bar(447,226,386,11,fish.challengeProgress(),TEAL);
            } else if(bite&&fish.species().minigame()==Fish.Minigame.RANDOM_KEY) {
                hud.key(String.valueOf(fish.requiredKey()),625,211,GOLD);
            } else if(bite&&fish.species().minigame()==Fish.Minigame.RHYTHM) {
                drawRhythmTrack(fish);
            } else if(bite&&(fish.species().minigame()==Fish.Minigame.MASH||fish.species().minigame()==Fish.Minigame.ALTERNATE)) {
                int count=fish.pressTarget();float gap=8,cell=(386-gap*(count-1))/count;
                for(int i=0;i<count;i++) {
                    float x=447+i*(cell+gap);
                    hud.rect(x,219,cell,22,i<fish.presses()?TEAL:PAPER,i<fish.presses()?1:.13f);
                    if(fish.species().minigame()==Fish.Minigame.ALTERNATE)
                        hud.centered("bold",i%2==0?"A":"D",x+cell/2,235,12,i<fish.presses()?INK:PAPER);
                }
            } else hud.centered("body",bite?"A quick tap lands this fish.":"Q or movement releases the line.",640,230,13,MUTED);
            if(bite)hud.bar(447,188,386,5,MathUtils.clamp(fish.strikeRemaining()/session.fishingWindowSeconds(),0,1),GOLD);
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
            hud.panel(352,79,576,66,.78f);hud.centered("bold","Look for sparkles on the water",640,126,15,PAPER);
            hud.centered("body","Equip rod (1), approach the rail, aim at a shoal and LEFT CLICK or E.",640,103,12,MUTED);
        }
        drawHotbar();
        hud.centered("body","WASD Move   SPACE Fish / Jump   CTRL Fast fall   CLICK / E Use tool   Q Reel in   F1 Help   ESC Pause",640,18,10,MUTED);
        if(session.tutorialActive()) {
            hud.panel(350,567,580,46,.85f);
            hud.centered("bold","QUICK START / FIRST MINUTE ONLY",640,598,12,GOLD);
            hud.centered("body","1 equips the rod. LEFT CLICK / E casts within 5 m. SPACE plays the fish prompt.",640,580,11,PAPER);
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
    private void drawRhythmTrack(FishingView fish) {
        float left=447,width=386,target=left+width*.2f,speed=210;
        float tolerance=fish.beatTolerance()*speed;
        hud.rect(left,220,width,20,PAPER,.12f);
        hud.rect(target-tolerance,218,tolerance*2,24,TEAL,.40f);
        hud.rect(target-1,214,2,32,TEAL,1);
        for(int i=fish.presses();i<fish.beatTimes().size();i++) {
            float x=target+(fish.beatTimes().get(i)-fish.challengeElapsed())*speed;
            if(x>=left+3&&x<=left+width-3) {
                hud.rect(x-3,216,6,28,i==fish.presses()?GOLD:PAPER,1);
                hud.centered("bold",String.valueOf(i+1),x,249,10,PAPER);
            }
        }
        hud.centered("body","HIT HERE",target,207,9,TEAL);
    }
    private void drawWeatherEffects() {
        // Effects stay behind the HUD so warnings and interaction prompts remain readable.
        if(scene.rain>.05f) {
            hud.rect(0,0,1280,720,MUTED,scene.rain*.10f);
            for(int i=0;i<16;i++) {
                float x=(i*83+visualTime*90)%1380-50,y=(i*137-visualTime*450)%800;
                if(y<0)y+=800;
                hud.line(x,y,x-11,y-36,1.2f,PAPER,scene.rain*.18f);
            }
        }
        if(scene.heat>.02f||scene.heatwave) {
            float amount=MathUtils.clamp(Math.max(scene.heat,scene.heatwave?.24f:0),0,1);
            float pulse=amount>.65f?.92f+.08f*MathUtils.sin(visualTime*3.2f):1;
            float width=180+amount*150,opacity=(.12f+amount*.62f)*pulse;
            hud.horizontalGradient(0,0,width,720,HEAT_RED,opacity,0);
            hud.horizontalGradient(1280-width,0,width,720,HEAT_RED,0,opacity);
        }
        float wind=Math.max(scene.wind,scene.storm>.7f?.6f:0);
        if(wind>0) {
            float gust=.72f+.28f*MathUtils.sin(visualTime*1.7f+MathUtils.sin(visualTime*.63f));
            // Curved air/spray streaks sweep across the view; keep the central prompts readable.
            for(int i=0;i<34;i++) {
                float phase=(visualTime*(.29f+(i%5)*.037f)+i*.618034f)%1f;
                float x=phase*1680-220;
                float y=25+(i*113)%670+MathUtils.sin(visualTime*2.2f+i)*14;
                float length=78+(i%4)*31+wind*34;
                float curl=MathUtils.sin(visualTime*2.6f+i*1.8f)*12;
                float edge=.50f+.50f*Math.abs(y-360)/360;
                float opacity=wind*gust*edge*MathUtils.sin(phase*MathUtils.PI)*.40f;
                hud.line(x,y,x+length*.55f,y+curl,1.1f,PAPER,opacity*.65f);
                hud.line(x+length*.55f,y+curl,x+length,y+curl+7,1.5f,PAPER,opacity);
            }
            for(int edge=0;edge<6;edge++) {
                float opacity=wind*gust*(6-edge)*.007f;
                hud.rect(edge*9,0,9,720,MUTED,opacity);
                hud.rect(1271-edge*9,0,9,720,MUTED,opacity);
            }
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
        hud.wrap(session.heat()>=100?"Reach the canvas shade and stop fishing to cool down. The heat meter is a temporary condition, not a general health bar.":"Bail water, patch breaches, counterbalance waves, and spear sharks from their rail. Bantay warns you of trouble.",382,302,516,16,PAPER);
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
        String[][] rows={{"W A S D","Move; reach the gold marker when the boat tilts"},{"SPACE / CTRL","Fish or jump / hold Ctrl in the air to fall faster"},{"1 - 4 / WHEEL","Equip rod, bucket, hammer or spear"},{"CLICK / E","Cast / thrust; hold to bail or hammer"},{"E / Q","Use tool, recover gear or pet Bantay / reel in"},{"A / D / LETTER","Follow the mackerel or anchovy's fish prompt"},{"SHADE / SHIFT","Rest under the canopy to cool / move faster"},{"ESC / F1","Pause / options and controls"}};
        for(int i=0;i<rows.length;i++) {
            float y=511-i*37;hud.text("bold",rows[i][0],221,y,12,GOLD);hud.text(rows[i][1],385,y,14,PAPER);
        }
        hud.rect(219,195,840,1,PAPER,.15f);
        hud.wrap("Rod: SPACE on each bite or beat; hold for bream. Bucket/hammer: hold click or E at the rail/leak/crate. Spear: two aimed clicks or E presses. Q reels in; jump inside the gold rail strip. CTRL drops faster. M sound; F11 fullscreen.",220,177,825,14,MUTED);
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
        hud.wrap("Built with Java and LibGDX. Original procedural boat, dog, scenery, weather and audio. DejaVu typography. Dependency licenses and the original proposal are included with the source.",306,276,660,15,MUTED);
        if(hud.button("Back to the harbor","",306,115,666,53,true,true))credits=false;
    }

    private boolean saveCheckpoint() {
        if(session==null)return false;
        if(session.practiceMode())return true;
        try {Path parent=savePath.toAbsolutePath().getParent();if(parent!=null)Files.createDirectories(parent);session.save(savePath);hasSave=true;return true;}
        catch(Exception e) {notifyPlayer("Checkpoint could not be saved. Keep this window open to continue.");System.err.println("Save failed: "+e);return false;}
    }
    private void notifyPlayer(String message) {toast=message;toastTime=5;}
    private void capture(String name) {
        try {
            Files.createDirectories(captureDir);
            Pixmap p=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
            PixmapIO.writePNG(Gdx.files.absolute(captureDir.resolve(name+".png").toAbsolutePath().toString()),p,-1,true);p.dispose();
            String info="title="+title+"\nphase="+(session==null?"NONE":session.phase())+"\nday="+(session==null?0:session.dayNumber())+"\npaused="+paused+"\nhelp="+help+"\ntimeRemaining="+(session==null?0:session.timeRemaining())+"\nplayerX="+playerX+"\nplayerZ="+playerZ+"\nyaw="+yaw+"\npitch="+pitch+"\ntargetSpot="+targetSpot+"\nfishing="+(session==null?"NONE":session.fishing().state())+"\ncatchCount="+(session==null?0:session.catchCount())+"\n";
            if(session!=null) {
                info+="equippedTool="+equippedTool+"\npractice="+session.practiceMode()+"\nfog="+scene.fogAmount+"\nboatTilt="+scene.boatTilt+"\njumpHeight="+jumpHeight+"\nrain="+scene.rain+"\nrodLevel="+scene.rodLevel+"\npetAmount="+scene.petAmount+"\n";
                info+="fishingProgress="+session.fishing().progress()+"\nstrikeRemaining="+session.fishing().strikeRemaining()+"\nspecies="+session.fishing().species()+"\nchallengeProgress="+session.fishing().challengeProgress()+"\npresses="+session.fishing().presses()+"\npressTarget="+session.fishing().pressTarget()+"\nrequiredKey="+session.fishing().requiredKey()+"\nchallengeElapsed="+session.fishing().challengeElapsed()+"\nspearEquipped="+scene.spearEquipped+"\nspearKick="+scene.spearKick+"\n";
                for(HazardView hazard:session.hazards()) info+="hazard_"+hazard.id()+"="+hazard.type()+","+hazard.x()+","+hazard.z()+","+hazard.progress()+","+hazard.timeRemaining()+"\n";
                for(SpotView spot:session.spots())info+="spot_"+spot.id()+"="+spot.x()+","+spot.z()+"\n";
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
                if(!smokePetCaptured) {
                    if(!session.petDog(1.3f,.9f))throw new IllegalStateException("Smoke pet interaction failed");
                    playerX=1.3f;playerZ=.9f;yaw=131;pitch=-29;
                    smokePetCaptured=true;smokeHold=5;return;
                }
                for(int i=0;i<14&&session.phase()==GameSession.Phase.PLAYING;i++) {
                    HazardView shark=session.hazards().stream().filter(h->h.type()==Hazard.Type.SHARK).findFirst().orElse(null);
                    if(shark!=null&&!smokeSharkCaptured) {
                        aimSmokeShark(shark);smokeHold=3;return;
                    }
                    if(session.fishing().state()==FishingState.STRIKE&&!smokeFishCaptured.contains(session.fishing().species())) {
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
                    } else if(session.fishing().state()==FishingState.STRIKE) {
                        equippedTool=Tool.ROD;
                        FishingView fish=session.fishing();
                        switch(fish.species().minigame()) {
                            case HOLD -> session.setFishingHeld(!fish.needsRelease());
                            case TAP,MASH -> session.attemptHook();
                            case RANDOM_KEY,ALTERNATE -> session.pressFishingKey(fish.requiredKey());
                            case TIMING -> {
                                if(fish.challengeProgress()>=fish.targetStart()&&fish.challengeProgress()<=fish.targetEnd())session.attemptHook();
                            }
                            case RHYTHM -> {
                                if(Math.abs(fish.challengeElapsed()-fish.beatTimes().get(fish.presses()))<=fish.beatTolerance())session.attemptHook();
                            }
                        }
                    }
                    else if(session.fishing().state()==FishingState.NONE&&!session.spots().isEmpty()) {
                        session.setFishingHeld(false);
                        SpotView spot=session.spots().get(0);
                        session.startFishing(spot.id(),MathUtils.clamp(spot.x(),-3.6f,3.6f),MathUtils.clamp(spot.z(),-7.1f,7.1f),false);
                    }
                    float simulatedX=session.balanceSide()==0?0:session.balanceSide()*3f;
                    if(session.balanceSide()!=0) {session.cancelFishing();session.jump(simulatedX,2.5f);}
                    session.tick(.12f,simulatedX,2.5f,cooling);
                }
                yaw=-69;pitch=-17;playerX=-2.7f;playerZ=-2;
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
            if(session.fishing().state()==FishingState.STRIKE&&smokeFishCaptured.add(session.fishing().species()))
                capture("minigame-"+session.fishing().species().name().toLowerCase(java.util.Locale.ROOT));
            if(scene.petAmount>0&&smokeHold==4)capture("04-pet-bantay");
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
        if(session.phase()==GameSession.Phase.PLAYING&&session.fishing().state()==FishingState.STRIKE&&!smokeQteCaptured) {capture("03-fishing");smokeQteCaptured=true;}
        if(session.phase()==GameSession.Phase.PLAYING&&session.dayNumber()==5&&session.dayProgress()>.65f&&!smokeStormCaptured) {capture("05-typhoon");smokeStormCaptured=true;}
    }
    private void finishSmoke(boolean success) {
        if(success) {
            boolean presentation=smokePetCaptured&&smokeHeatCaptured&&smokeWindCaptured&&smokeRainCaptured
                &&smokeCatchCaptured&&smokeNoonCaptured&&smokeSunsetCaptured&&smokeRodCaptured==2
                &&smokeSharkCaptured&&smokeSpearCaptured&&smokeSharkRepelled
                &&smokeFishCaptured.size()==Fish.Species.values().length&&smokeCaughtSpecies.size()==Fish.Species.values().length;
            smokeEvents.add("Presentation coverage "+(presentation?"PASS":"FAIL")+": pet="+smokePetCaptured+", heat="+smokeHeatCaptured
                +", wind="+smokeWindCaptured+", rain="+smokeRainCaptured+", catch="+smokeCatchCaptured
                +", noon/sunset="+smokeNoonCaptured+"/"+smokeSunsetCaptured+", rod="+smokeRodCaptured
                +", shark/spear/repelled="+smokeSharkCaptured+"/"+smokeSpearCaptured+"/"+smokeSharkRepelled+", minigames="+smokeFishCaptured+", caught="+smokeCaughtSpecies);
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
    @Override public void pause() {if(isPlaying()&&!title){paused=true;captureCursor(false);saveCheckpoint();}}
    @Override public void dispose() {saveCheckpoint();if(world!=null)world.dispose();if(hud!=null)hud.dispose();if(audio!=null)audio.dispose();}
}
