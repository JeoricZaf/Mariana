package com.mariana;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import com.mariana.input.HeldInputGate;
import com.mariana.debug.*;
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
import com.mariana.model.*;
import com.mariana.input.MouseLookFilter;
import com.mariana.input.FishingButtons;
import com.mariana.render.HomecomingDirector;
import com.mariana.render.DeathDirector;
import com.mariana.render.EyeHeight;
import com.mariana.render.SceneState;
import com.mariana.render.WorldRenderer;
import com.mariana.render.WeatherTransition;
import com.mariana.render.ScreenFlood;
import com.mariana.render.WaterLod;
import com.mariana.ui.SettingsMenu;
import com.mariana.ui.CatchLogMenu;
import com.mariana.ui.DaySummary;
import com.mariana.ui.DaySummaryMenu;
import com.mariana.ui.EndlessMenu;
import static com.mariana.model.GameSettings.Key.*;
import com.mariana.ui.GameHud;
import com.mariana.ui.FishingChallengeHud;
import com.mariana.ui.LoadingOverlay;
import com.mariana.ui.LoadingTransition;
import com.mariana.ui.TimeSkip;
import java.io.IOException;
import java.time.LocalDate;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.glfw.GLFW;

import static com.mariana.ui.GameHud.*;

public final class MarianaGame extends ApplicationAdapter {
    private static final Color HEAT_RED=Color.valueOf("D52F28");
    private final Path savePath, captureDir;
    private final boolean smoke, startMuted;
    private final boolean debug;
    private final DebugScript script;
    private DebugController debugController;
    private DeveloperCommands developer;
    private DeveloperConsole console;
    private FlightRecorder humanRecorder;
    private final FreeCamera freeCamera=new FreeCamera();
    private boolean consoleWasFrozen,consoleCursor,consoleInputConsumed;
    private String selectedTarget="",recipe="calm";
    private final List<String> setupChanges=new ArrayList<>();
    private int freeMouseX,freeMouseY;
    private String macro="",macroResult="idle",waitPath="",waitValue="";
    private float walkGoalX,walkGoalZ;
    private int macroRemaining;
    private boolean macroForward;


    private DebugScriptRunner scriptRunner;
    private ScriptedInput scriptedInput; private HudInventory agentUi;
    private AgentSession agentSession; private boolean agentMode;
    public MarianaGame agent(boolean enabled) {agentMode=enabled;debugPanel=!enabled;return this;}
    private boolean cheats;
    public MarianaGame cheats(boolean enabled) {cheats=enabled;if(enabled)debugPanel=false;return this;}
    MarianaGame loadingScreens(boolean enabled) { loadingScreens=enabled; return this; }

    private boolean loadingScreens, startupFrameDrawn, startupComplete;
    private final LoadingTransition loading = new LoadingTransition();
    private final LoadingOverlay loadingOverlay = new LoadingOverlay();
    private Runnable revealReturn;
    private java.util.Iterator<Runnable> returnPreparation;
    /** The loading screen after the ride home stays covered at least this long, so the village loads out of sight. */
    private static final float LANDING_COVER_SECONDS=3f;
    /** Frames drawn behind the loading screen after a reveal, so first-draw work happens while covered. */
    private static final int WARM_FRAMES=3;
    private int warmFrames;
    private boolean coverShown, wasCovering;
    private boolean developerEnabled() {return debug||cheats;}
    private DebugEvidence evidence;
    private final DebugTelemetry telemetry=new DebugTelemetry();
    private boolean debugPanel=true, debugCapture;
    /** A report folder waiting for this frame's capture. */
    private Path pendingReport;
    private long debugFrame;
    private WorldRenderer world;
    private final java.util.concurrent.ScheduledExecutorService displayTimer=java.util.concurrent.Executors.newSingleThreadScheduledExecutor(task->{Thread thread=new Thread(task,"Mariana display rollback");thread.setDaemon(true);return thread;});
    private boolean disposed;
    private SettingsStore settingsStore;
    private GameSettings preferences;
    private SettingsEdit settingsEdit;
    private SettingsMenu settingsMenu;
    private SettingsRuntime settingsRuntime;
    private boolean workToggle,actionBlocked=true,bindingInputConsumed,rendering;
    private WaterLod waterLod=WaterLod.NORMAL;
    private GameHud hud;
    private final FrameStats frameStats = new FrameStats();
    private boolean fpsHud;
    private final CatchLogMenu catchLogMenu=new CatchLogMenu();
    private final DaySummary daySummary=new DaySummary();
    private final DaySummaryMenu daySummaryMenu=new DaySummaryMenu();
    /** The keep-or-sell choice while the Daily catch report waits for it; null otherwise. */
    private ShoreChoice shoreChoice;
    private boolean summaryInputReady, homecomingInputReady;
    private int summaryOpenedFrame;
    private boolean catchLogOpen, catchLogWasPaused, unreadLog;
    private long seenDiscoveries;
    private float discoveryTime, toolHudTime=5, objectiveTime=5;
    private Fish.Species discoveredFish;
    private Tool lastHudTool=Tool.ROD;
    private AudioDirector audio;
    private VoiceBlips.Typing blipTyping=VoiceBlips.Typing.NONE;
    private int blipShown;
    private PerspectiveCamera camera;
    private GameSession session;
    private final SceneState scene = new SceneState();
    private final Vector3 direction = new Vector3(), projection = new Vector3();
    private boolean title=true, paused=false, help=false, credits=false, hasSave=false, confirmNew=false, confirmExit=false;
    private final MouseLookFilter mouseLook = new MouseLookFilter();
    private final double[] cursorX = new double[1], cursorY = new double[1];
    private final FishingButtons fishingInput = new FishingButtons();
    private final HeldInputGate toolUse = new HeldInputGate();
    private Tool equippedTool = Tool.ROD;
    private int scrollSteps;
    private boolean chooseStage, chooseDay;
    /** The Day waiting on the overwrite confirm in the title Day select; 0 when none. */
    private int confirmDay;
    private boolean chooseEndless;
    private static final float ENDLESS_DAY_CARD_SECONDS=1.6f, ENDLESS_DAY_CARD_FADE=.20f;
    private float endlessDayCardRemaining;
    private boolean endlessRecapInputReady;
    private final EndlessMenu endlessMenu=new EndlessMenu();
    private BestRuns bestRuns;
    private boolean runRecorded;
    private int runPlace;
    private UpgradeId selectedUpgrade=UpgradeId.ROD;
    private GameSession campaignSession;
    private FishingButtons.CastFrame fishingButtons;
    private static final Color HULL_GREEN=Color.valueOf("A6DFA5");
    private static final Color SARDINE_BLUE=Color.valueOf("84b8d9"), ANCHOVY_SILVER=Color.valueOf("c0d4bf"),
        MACKEREL_BLUE=Color.valueOf("6dabc4");
    private float jumpHeight, jumpSpeed, castKick, reelKick, workAmount, spearKick;
    private static final float RAIN_SPLASH_LOOP=8f;
    /** Day 1 ride home: Papa runs the engine low. */
    private static final float RIDE_HOME_THROTTLE=.18f;
    /** Screen wetness 0..1 that drives the rain splash overlay alpha. */
    private float rainWetness, rainSplashTime;
    private final Color splashTint=new Color();
    private Fish latestFish;
    private boolean steadyCamera=false, cursorCaptured=false;
    private float yaw=0, pitch=-7, playerX=0, playerZ=BoatDeck.SPAWN_Z, visualTime=0, walkTime=0, catchFlash=0;
    private float sensitivity=.13f, toastTime=0;
    private float strafeAmount;
    private String toast="", interaction="", interactionDetail="";
    private float interactionProgress=0;
    private int targetLeak=-1, targetShark=-1, seenCatch=0;
    private int targetBird=-1;
    private final Map<Integer,BirdHazard.Phase> birdPhases=new java.util.HashMap<>();
    private Action targetAction=Action.NONE;
    private FishingState lastFishing=FishingState.NONE;
    private FishingChallenge.Mode fishingKeyMode=FishingChallenge.Mode.NONE;
    private boolean spawnMenu, spawnFishTab;
    private float swingKick;
    private GameSession.SharkStrike previousSharkStrike;
    private int seenSharkBites;
    private GameSession.Phase previousPhase;
    /** APPROACH walks Carlo to the scene. RETURN gives back control as he rises to standing height. */
    public enum HomecomingView { NONE, SUMMARY, CINEMATIC, VILLAGE, SHOP, ASHORE_FILM, APPROACH, RETURN }
    private HomecomingView homecoming=HomecomingView.NONE;
    private final HomecomingDirector director=new HomecomingDirector();
    /** Day 1 film: Augustin's voice, the black title card, the fade onto the boat and the time skip. */
    private final AugustinVoice augustin=AugustinVoice.load();
    private final AugustinRoutine augustinRoutine=new AugustinRoutine();
    private final TimeSkip timeSkip=new TimeSkip();
    private static final float ASHORE_FADE = .5f, WAKE = 2.4f, SETTLE = .9f;
    /** One fade to black at a time: the action runs at full black, then {@link #ashoreReveal} fades back in. */
    private Runnable fadeAction;
    private float fadeOut, wakeTime, settleTime;
    private List<VillageLayout.Point> houseRoute = List.of();
    private int houseWaypoint;
    private boolean sleepAsked;
    private Task approachTask;
    /** A Task or Artifact in reach but not looked at shows its prompt this faintly, without a key. */
    private static final float FAINT_PROMPT=.42f;
    private final PerspectiveCamera shotPose = new PerspectiveCamera();
    private final PerspectiveCamera filmOrigin = new PerspectiveCamera();
    private final Vector3 filmVector = new Vector3();
    private final Vector3 standingOffset = new Vector3();
    private float filmTime=SETTLE, letterboxHeight;
    /** Top edge of the spoken Line paper drawn this HUD frame, or 0; later layers (the toast) stay above it. */
    private float lineTop;
    /** Close-up Resident Evil-style Artifact inspection state and mouse-drag tracking. */
    private final ArtifactInspection artifactInspection=new ArtifactInspection();
    private boolean inspectDragging;
    private float inspectDragX, inspectDragY;
    /** Deck tool dock visibility, eased to 0 while a spoken Line covers the bottom centre at sea. */
    private float dockLineFade=1f;
    private boolean blendFilmOpening;
    private float firstMorningCard, intro, bars, watchingAugustin, ashoreReveal;
    private final DeathDirector deathDirector=new DeathDirector();
    private boolean failureInputReady;
    private static final Color BLOOD=Color.valueOf("8C1126");
    private final WeatherTransition weatherTransition=new WeatherTransition();
    private final ScreenFlood screenFlood=new ScreenFlood();
    private VillageLayout.Point villagePosition=VillageLayout.LANDING;
    private boolean villageModalOpened;
    private int smokeShot;
    private int frame=0, smokeHold=0, smokeCapturedDay=0, smokeRetries=0, lastThunderCycle=-1;
    private boolean smokeQteCaptured=false, smokeStormCaptured=false;
    private boolean smokeHeatCaptured,smokeRainCaptured,smokeCatchCaptured,smokeNoonCaptured,smokeSunsetCaptured;
    private int smokeRodCaptured=-1;
    private boolean smokeSharkCaptured, smokeSpearCaptured, smokeSharkRepelled;
    private final java.util.EnumSet<Fish.Species> smokeFishCaptured=java.util.EnumSet.noneOf(Fish.Species.class);
    private final java.util.EnumSet<Fish.Species> smokeCaughtSpecies=java.util.EnumSet.noneOf(Fish.Species.class);
    private final java.util.EnumSet<FishingChallenge.Mode> smokeFinishedChallenges=java.util.EnumSet.noneOf(FishingChallenge.Mode.class);
    private boolean smokeViewportLogged=false;
    private final IntBuffer smokeViewport;
    private boolean bailing=false;
    /** A brief gameplay hint (Finish Day refused, facing inward to bail); fades with its time. */
    private String notice="";
    private float noticeTime;
    private final List<String> smokeEvents=new ArrayList<>();
    private enum Action { NONE, FISH, PATCH, REPAIR_HULL, PUMP, SHOO_BIRD, SHELTER, SPEAR, RADIO }

    public MarianaGame(Path savePath,Path captureDir,boolean smoke,boolean startMuted) {
        this(savePath,captureDir,smoke,startMuted,false,null);
    }
    public MarianaGame(Path savePath,Path captureDir,boolean smoke,boolean startMuted,boolean debug,DebugScript script) {
        this(savePath,captureDir,smoke,startMuted,debug,script,new SettingsStore(savePath.toAbsolutePath().getParent().resolve("settings.properties")),null);
    }
    public MarianaGame(Path savePath,Path captureDir,boolean smoke,boolean startMuted,boolean debug,DebugScript script,SettingsStore store,GameSettings initial) {
        settingsStore=store;preferences=initial==null?store.load():initial;
        this.savePath=savePath;this.captureDir=captureDir;this.smoke=smoke;this.startMuted=startMuted;
        this.debug=debug;this.script=script;
        smokeViewport=smoke?BufferUtils.newIntBuffer(4):null;
    }
    @Override public void create() {
        if(loadingScreens) loading.startStartup();
        else {
            createWorld();
            finishStartup();
        }
    }

    private void createWorld() {
        camera=new PerspectiveCamera(75,Gdx.graphics.getWidth(),Gdx.graphics.getHeight());
        camera.near=.08f; camera.far=650;
        world=new WorldRenderer();
        world.resize(Gdx.graphics.getWidth(),Gdx.graphics.getHeight());
    }

    private void finishStartup() {
        hud=new GameHud();hud.resize(Gdx.graphics.getWidth(),Gdx.graphics.getHeight());
        settingsRuntime=new SettingsRuntime(smoke||script!=null||agentMode);preferences=settingsRuntime.normalize(preferences);settingsRuntime.rememberedWindow(preferences);
        if(!settingsStore.exists()&&!smoke&&!debug&&savePath.toAbsolutePath().normalize().equals(Path.of(System.getProperty("user.home"),".fifth-tide","save.properties").toAbsolutePath().normalize())) {
            try {var legacy=Gdx.app.getPreferences("fifth-tide-settings");if(legacy.contains("waterDetail"))preferences=preferences.with(WATER,WaterLod.parse(legacy.getString("waterDetail","normal")).ordinal());}catch(RuntimeException e){notifyPlayer("Legacy water preference could not be read.");}
        }
        settingsEdit=new SettingsEdit(preferences);
        settingsMenu=new SettingsMenu(settingsEdit,settingsRuntime,new SettingsMenu.Host(){
            public void apply(){applySettings();}public void cancel(){closeSettings();}public void keep(){keepSettings();}public void revert(){revertSettings();}
        });
        audio=new AudioDirector(startMuted);
        applyRuntime(preferences);
        if(!settingsStore.warning().isEmpty())notifyPlayer(settingsStore.warning());
        if(!smoke&&settingsRuntime.actualSamples()!=preferences.get(MSAA))notifyPlayer("Requested anti-aliasing differs from this device. Check Graphics for the running sample count.");
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override public boolean keyDown(int key){
                if(loading.active())return true;
                if (developerEnabled() && (key == Input.Keys.F12 || spawnMenu && key == Input.Keys.ESCAPE)) {
                    toggleSpawnMenu();return true;
                }
                if (spawnMenu) return true;
                if(developerEnabled()&&console!=null&&(key==Input.Keys.GRAVE||(console.open()&&key==Input.Keys.ESCAPE))){toggleConsole();return true;}
                if(console!=null&&console.open())return console.key(key);
                return help&&settingsMenu.key(key);
            }
            @Override public boolean keyTyped(char c){return console!=null&&console.typed(c);}
            @Override public boolean touchDown(int x,int y,int pointer,int button){
                if(developerFocus())return true;
                if(help)return settingsMenu.mouse(button);
                if(artifactInspection.active()&&!paused&&!credits&&!catchLogOpen) {
                    if(button==Input.Buttons.RIGHT){closeArtifactInspection();return true;}
                    if(button==Input.Buttons.LEFT){inspectDragging=true;inspectDragX=x;inspectDragY=y;return true;}
                }
                return false;
            }
            @Override public boolean touchDragged(int x,int y,int pointer){
                if(artifactInspection.active()&&inspectDragging&&!paused&&!help&&!credits&&!catchLogOpen&&!developerFocus()) {
                    artifactInspection.drag(x-inspectDragX,y-inspectDragY);
                    inspectDragX=x;inspectDragY=y;
                    return true;
                }
                return false;
            }
            @Override public boolean touchUp(int x,int y,int pointer,int button){
                if(button==Input.Buttons.LEFT)inspectDragging=false;
                return false;
            }
            @Override public boolean scrolled(float amountX,float amountY) {
                if(artifactInspection.active()&&!developerFocus()&&!freeCamera.enabled()&&!paused&&!help&&!credits&&!catchLogOpen) {
                    artifactInspection.zoomBy(-amountY*.15f);
                    return true;
                }
                if(!developerFocus()&&!freeCamera.enabled()&&isPlaying()&&!endlessDayCardActive()
                    &&!title&&!paused&&!help&&!credits)scrollSteps+=Math.round(amountY);
                return true;
            }
        });
        if(!smoke&&!debug&&Files.isRegularFile(savePath)) {
            try { session=GameSession.load(savePath);hasSave=true; }
            catch(Exception e) { notifyPlayer("The saved voyage could not be read. New Game starts a fresh voyage."); }
        }
        if(developerEnabled()) {
            if(cheats&&session==null)session=new GameSession();
            debugController=cheats?new DebugController(session):new DebugController();
            evidence=new DebugEvidence(captureDir);
            scriptRunner=script==null?null:new DebugScriptRunner(script,debugController,captureDir);
            if(debug)resetDebugScenario(false);else recipe=debugController.recipe();
            if(!agentMode){agentUi=new HudInventory();hud.inventory(agentUi);}
            if(!agentMode){humanRecorder=new FlightRecorder(captureDir);humanRecorder.attach(session,debugController.clock());}
            developer=new DeveloperCommands((action,argument)->{
                if(humanRecorder!=null)humanRecorder.event(debugController.clock().steps(),"command",Map.of("action",action,"argument",argument));
                return developerCommand(action,argument);
            });
            console=new DeveloperConsole(this::consoleCommand);
            if(agentMode) {scriptedInput=new ScriptedInput();scriptedInput.install();agentUi=new HudInventory();hud.inventory(agentUi);agentSession=new AgentSession(captureDir,debugController,evidence,scriptedInput,agentUi);title=true;agentSession.developer(developer);}
            audio.listen(detail->{
                if(agentSession!=null)agentSession.event("sound",detail);
                else if(humanRecorder!=null)humanRecorder.event(debugController.clock().steps(),"sound",detail);
            });
            if(script!=null && script.commands().get(0).action()==DebugScript.Action.TITLE)title=true;
        }
        scene.day=1;scene.storm=.08f;
        Gdx.input.setCursorCatched(false);
        if (!agentMode && GLFW.glfwRawMouseMotionSupported())
            GLFW.glfwSetInputMode(windowHandle(), GLFW.GLFW_RAW_MOUSE_MOTION, GLFW.GLFW_TRUE);
        System.out.println("MARIANA ready | "+Gdx.gl.glGetString(GL20.GL_RENDERER));
        startupComplete=true;
    }

    @Override public void render() {
        if(rendering)return;
        rendering=true;
        try {renderGuarded();}finally{rendering=false;}
    }
    private void renderGuarded() {
        if(!developerEnabled()) { renderFrame(); return; }
        try { renderFrame(); }
        catch(Throwable failure) {
            try { evidence.crash(failure); if(scriptRunner!=null)scriptRunner.fail(failure); }
            catch(Exception reporting) { failure.addSuppressed(reporting); }
            failure.printStackTrace();
            if(agentSession!=null)agentSession.close();
            System.exit(1);
        }
    }
    private void renderFrame() {
        // Fullscreen transitions can temporarily remove the drawable surface.
        if(Gdx.graphics.getBackBufferWidth()<=0||Gdx.graphics.getBackBufferHeight()<=0)return;
        float loadingDelta=Math.min(Gdx.graphics.getDeltaTime(),.05f);
        if(!startupComplete) {
            // Swap the loading screen to the front before the first batch of GL resource creation.
            if(!startupFrameDrawn)startupFrameDrawn=true;
            else if(world==null)createWorld();
            else {
                finishStartup();
                loading.markReady();
            }
            loading.advance(loadingDelta);
            drawLoadingScreen();
            return;
        }
        loading.advance(loadingDelta);
        boolean covering=loading.covering();
        if(wasCovering&&!covering)mouseLook.captureChanged();
        wasCovering=covering;
        if(revealReturn!=null) {
            // Heavy work runs only after a fully covered frame is on screen, one step per frame.
            if(covering&&coverShown) {
                if(returnPreparation.hasNext())returnPreparation.next().run();
                else {
                    Runnable reveal=revealReturn;
                    revealReturn=null;
                    returnPreparation=null;
                    reveal.run();
                    // Draw the new view a few times behind the cover before it may fade out.
                    warmFrames=WARM_FRAMES;
                }
            }
            if(revealReturn!=null&&loading.isOpaque()) {
                drawLoadingScreen();
                coverShown=true;
                return;
            }
        }
        frame++;
        villageModalOpened=false;
        syncDeveloperSession();
        if(agentSession!=null)agentSession.beforeFrame(session);
        bindingInputConsumed=settingsMenu.consumeInput();
        if(help&&settingsEdit.trial()&&settingsEdit.expired(System.nanoTime()))revertSettings();
        if(developerEnabled())telemetry.recordFrame(Gdx.graphics.getDeltaTime()*1000.0);
        if(developerEnabled() && scriptRunner!=null)scriptRunner.beforeFrame(this::resetDebugScenario);
        if(!loading.active()&&developerEnabled() && !agentMode && scriptRunner==null&&!developerFocus()&&homecoming!=HomecomingView.CINEMATIC)debugInput();
        else if(developerEnabled()&&!agentMode&&scriptRunner==null&&Gdx.input.isKeyJustPressed(Input.Keys.F9))debugCapture=true;
        if(developerEnabled()&&!agentMode&&scriptRunner==null&&!developerFocus()&&Gdx.input.isKeyJustPressed(Input.Keys.F9)
            &&(Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)||Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT)))developer.execute("report","");
        float dt=debug ? debugController.clock().nextDelta(agentMode||!paused&&!help&&!credits)
            : cheats ? debugController.clock().liveDelta(Gdx.graphics.getDeltaTime(),!paused&&!help&&!credits)
            : Math.min(Gdx.graphics.getDeltaTime(),.05f);
        if(spawnMenu||agentMode&&(paused||help||credits))dt=0;
        // Nothing moves behind a covering loading screen; it only gets drawn.
        if(covering)dt=0;
        boolean showingEndlessDay=endlessDayCardActive();
        if(!paused&&!help&&!credits)visualTime+=dt;
        if(!paused&&!help&&!credits) {catchFlash=Math.max(0,catchFlash-dt);castKick=Math.max(0,castKick-dt*2.8f);reelKick=Math.max(0,reelKick-dt*2f);spearKick=Math.max(0,spearKick-dt*2.5f);swingKick=Math.max(0,swingKick-dt*2.1f);}
        if(!paused&&!help&&!credits) {
            discoveryTime=Math.max(0,discoveryTime-dt);
            toolHudTime=Math.max(0,toolHudTime-dt);objectiveTime=Math.max(0,objectiveTime-dt);
        }
        if(lastHudTool!=equippedTool){lastHudTool=equippedTool;toolHudTime=4;}
        toastTime=Math.max(0,toastTime-dt);noticeTime=Math.max(0,noticeTime-dt);
        fishingKeyMode=!title&&!paused&&!help&&!credits&&isPlaying()
            ?session.fishing().challenge().mode():FishingChallenge.Mode.NONE;
        if(!loading.active()&&scriptRunner==null&&!developerFocus()&&!freeCamera.enabled()&&(!agentMode||scriptedInput.active()))globalInput();
        mouseLook.advance(freeCamera.enabled()&&!agentMode?Math.min(.05f,Gdx.graphics.getDeltaTime()):dt);
        ashoreReveal=Math.max(0,ashoreReveal-dt);
        strafeAmount=0;
        if(smoke)smokeAutomation();
        if(developerEnabled())advanceMacro(dt);
        updateGameplay(dt);
        if(developerEnabled())finishMacro(dt);
        advanceFade(dt);
        if(!covering&&!freeCamera.enabled()&&!developerFocus()&&walkingAshore()&&fadeAction==null&&ashoreReveal==0&&!paused&&!help&&!smoke&&scriptRunner==null)moveAshore(dt);
        if(!title&&(homecoming==HomecomingView.APPROACH||homecoming==HomecomingView.RETURN)&&!paused&&!help)advanceHouseMove(dt);
        if(session!=null&&!title) {
            observeSession();
            updateStory(dt);
            if(!title) {
                updateScene();
                updateWeather(paused||help||credits?0f:dt);
            }
        }
        if(title||session==null) {
            scene.day=1;scene.storm=.12f;scene.dayProgress=.26f;scene.flood=0;
            scene.rain=0;scene.lightning=0;scene.heat=0;scene.heatwave=false;scene.boatTilt=0;scene.balanceSide=0;scene.bailing=false;
            scene.fish=List.of();scene.catchFish=List.of();scene.leaks.clear();scene.sharks.clear();scene.waveImpact=0;scene.birds=List.of();scene.radioHatch=false;
        }
        advanceDaySummary(dt);
        if(!title&&session!=null&&session.phase()==GameSession.Phase.FAILED) {
            if(deathDirector.started())deathDirector.advance(paused||help||credits?0f:dt);
            if(!deathDirector.active()&&!summaryActivationHeld())failureInputReady=true;
        }
        boolean showingSummary=!title&&homecoming==HomecomingView.SUMMARY;
        boolean inWorld=!title&&!showingEndlessDay&&session!=null&&session.phase()==GameSession.Phase.PLAYING;
        if(inWorld)screenFlood.update(scene.flood,paused||help||credits?0f:dt);
        else screenFlood.reset();
        boolean showingFilm=homecoming==HomecomingView.CINEMATIC;
        boolean showingEnding=!title&&revealReturn==null&&endingCutscene();
        boolean showingAshoreFilm=homecoming==HomecomingView.ASHORE_FILM;
        boolean showingShore=ashore();
        scene.boatX=0;scene.boatZ=0;scene.boatYaw=0;scene.travelWake=0;scene.shore=false;scene.indoors=false;scene.titleBackdrop=false;
        scene.capsizeMotion=null;scene.endingBeat=null;scene.endingRoll=0;
        scene.wind=inWorld?session.fishingWind():0;
        scene.aboardFilm=showingFilm;
        scene.cutsceneOpening=showingAshoreFilm&&(filmTime<SETTLE||wakeTime>0||ashoreReveal>0);
        scene.endingAboard=false;
        scene.villagePosition=villagePosition;
        scene.augustin=!title&&firstMorning();
        scene.morning=title||session==null?null:session.morning();
        scene.predawn=scene.morning==null?0:scene.morning.predawn();
        scene.ashore=title||session==null?null:session.ashore();
        scene.houseDoors=title||session==null?null:session.houseDoors();
        camera.fieldOfView=preferences.get(FOV);
        if(directedStoryView()&&freeCamera.enabled())freeCamera.enabled(false,camera.position,camera.direction);
        if(title||session==null)titleCamera();
        else if(showingFilm)director.frame(camera,scene);
        else if(showingAshoreFilm&&scene.morning==null)director.ashoreFrame(camera,scene,steadyCamera);
        else if(showingShore||showingAshoreFilm)shoreCamera();
        else updateCamera();
        if(inWorld){findInteraction(0);interaction=bindingText(interaction);interactionDetail=bindingText(interactionDetail);}
        scene.toolTarget=false;
        if(inWorld&&targetAction==Action.PATCH) {
            for(HazardView hazard:session.hazards())if(hazard.id()==targetLeak) {
                scene.toolTarget=true;scene.toolTargetX=hazard.x();scene.toolTargetY=BoatDeck.FLOOR_Y+.12f;scene.toolTargetZ=hazard.z();break;
            }
        }
        if(inWorld&&targetAction==Action.REPAIR_HULL) {
            scene.toolTarget=true;scene.toolTargetX=BoatDeck.HULL_REPAIR_X;scene.toolTargetY=BoatDeck.FLOOR_Y+.12f;scene.toolTargetZ=BoatDeck.HULL_REPAIR_Z;
        }
        scene.augustinGaze=augustin.gaze();
        scene.augustinPose=augustinRoutine.pose();scene.augustinWinks=augustin.winks();
        scene.time=visualTime;scene.cinematic=!inWorld;
        scene.deckCamera=!inWorld&&!showingFilm&&!showingShore&&!showingAshoreFilm&&!showingEnding&&!scene.titleBackdrop;
        scene.rodVisible=inWorld;
        scene.deathPose=false;scene.deathSink=0;scene.deathRoll=0;
        scene.equippedTool=equippedTool.name();
        scene.spearEquipped=inWorld&&equippedTool==Tool.SPEAR;
        boolean typhoon=(inWorld||showingFilm||showingShore||showingSummary)
            &&(!session.endlessMode()&&session.dayNumber()==5
                ||session.hazards().stream().anyMatch(h->h.type()==Hazard.Type.TYPHOON));
        scene.fogAmount=typhoon||weatherTransition.flash()>0f?MathUtils.clamp((scene.storm-.45f)/.5f,0,1):0;
        if(showingFilm||showingShore||showingSummary) {
            scene.fogAmount=Math.min(.52f,scene.fogAmount);
            scene.bailing=false;scene.balanceSide=0;scene.waveImpact=0;scene.boatTilt=0;
            scene.fish=List.of();scene.leaks.clear();scene.sharks.clear();scene.birds=List.of();
        }
        scene.steadyCamera=steadyCamera;
        if(showingEnding)director.endingFrame(camera,scene,session.endingDirector(),session.ending()==GameSession.Ending.GOOD);
        // One throttle drives the sound, engine shake, and propeller in this frame.
        scene.engineThrottle=showingEnding?session.endingDirector().throttle():scene.dayOneRideHome()?RIDE_HOME_THROTTLE:0;
        if(blendFilmOpening&&(showingFilm||showingAshoreFilm||showingEnding)&&filmTime<SETTLE)
            blendOpeningView(showingFilm||showingEnding);
        scene.spearKick=spearKick;scene.swingKick=swingKick;
        scene.braceAmount=inWorld&&session.waveBraced()?1:0;
        scene.cameraBob=steadyCamera?0:(float)Math.sin(walkTime)*.015f;
        boolean allowStrafeRoll=(inWorld&&scene.balanceSide==0||walkingAshore())&&!paused&&!help&&!credits
            &&!steadyCamera&&!developerFocus()&&!freeCamera.enabled();
        scene.strafeRoll=allowStrafeRoll
            ? MathUtils.lerp(scene.strafeRoll,strafeAmount*1.8f,1-(float)Math.exp(-dt*13)) : 0;
        scene.castKick=castKick;scene.reelKick=reelKick;scene.workAmount=workAmount;scene.catchAmount=MathUtils.clamp(catchFlash/SceneState.CATCH_SECONDS,0,1);
        scene.catchSpecies=latestFish==null?Fish.Species.SARDINE:latestFish.species();
        if(preferences.on(FLASHING))scene.lightning=0;
        int lightningStrike=session==null?0:session.dayFiveLightningStrike();
        scene.stormBolt=inWorld&&scene.lightning>0&&lightningStrike==0;
        scene.boltSeed=Math.max(0,lightningStrike);
        if(!title&&session!=null&&session.phase()==GameSession.Phase.FAILED&&deathDirector.started())
            deathDirector.frame(camera,scene);
        if(developerEnabled())world.setDebugOverlays(inWorld&&(debugController.overlay("spatial")||debugController.overlay("collision")||debugController.overlay("regions")),
            inWorld&&debugController.overlay("water"),inWorld&&debugController.overlay("fishing"));
        if(developerEnabled()){updateFreeCamera();world.debugCamera(freeCamera);}
        // The years-later skip and the black morning card cover the screen: draw no world behind them.
        boolean blackout=showingEndlessDay||timeSkip.active()
            ||!title&&session!=null&&session.phase()==GameSession.Phase.STORY&&!ashore()&&homecoming==HomecomingView.NONE;
        if(blackout){Gdx.gl.glClearColor(0,0,0,1);Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT|GL20.GL_DEPTH_BUFFER_BIT);}
        else world.render(camera,scene,dt);
        if(artifactInspection.active()&&(!walkingAshore()||fadeAction!=null||ashoreReveal>0))closeArtifactInspection();
        boolean inspecting=artifactInspection.active()&&!blackout&&!freeCamera.enabled()&&!paused&&!help&&!credits&&!catchLogOpen&&walkingAshore();
        if(inspecting) {
            Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
            hud.begin();
            hud.fill(Color.BLACK,artifactInspection.backdrop());
            hud.end();
            world.renderArtifactInspection(artifactInspection);
        }
        if(world.bucketScoopStarted())audio.play("bail-scoop");
        if(world.bucketPourStarted())audio.play("bail-pour");
        if(developerEnabled())debugFrame++;
        if(smoke&&!verifySmokeViewport())return;
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        hud.keyboard(!artifactInspection.active()&&(spawnMenu||!freeCamera.enabled()&&!developerFocus()&&(help||title||paused||credits||!isPlaying()&&!walkingAshore())&&!settingsMenu.capturing()&&!bindingInputConsumed&&!villageModalOpened));
        if(showingEndlessDay||deathDirector.active()||!title&&session!=null&&(session.phase()==GameSession.Phase.FAILED&&!failureInputReady
            ||session.phase()==GameSession.Phase.ENDED&&!endlessRecapInputReady))
            hud.keyboard(false);
        hud.begin();
        lineTop=0;
        hud.setInteractive(!loading.active()&&!freeCamera.enabled()&&!paused&&!help&&!credits&&!villageModalOpened&&!developerFocus()&&!timeSkip.active());
        if(showingEndlessDay)drawEndlessDayCard();
        else if(!freeCamera.enabled()) {
            if(!title&&letterboxHeight>.01f)hud.letterbox(letterboxHeight);
            if(catchLogOpen) {hud.setInteractive(!developerFocus());if(catchLogMenu.draw(hud,session))closeCatchLog();}
            else if(showingFilm)drawLetterbox();
            else if(!paused&&!help&&!credits&&title)drawTitle();
            else if(showingSummary&&!paused&&!help&&!credits)drawDaySummary();
            else if(showingEnding)drawEndingCutscene();
            else if(showingAshoreFilm) {
                if(!paused&&!help&&!credits&&!scene.cutsceneOpening&&!session.story().line().isEmpty())drawStoryLine(storyLineAge(),1);
            }
            else if(!paused&&!help&&!credits&&session!=null) {
                switch(session.phase()) {
                    case STORY -> {if(ashore())drawVillagePrompt();else if(!timeSkip.active())drawMorningCard();}
                    case PLAYING -> {if(intro<=0)drawPlay();}
                    case DAY_END -> { }
                    case SHOP -> {
                        switch(homecoming) {
                            case SHOP -> drawShop();
                            case VILLAGE, RETURN -> drawVillagePrompt();
                            default -> { }
                        }
                    }
                    case FAILED -> {
                        drawDeathOverlay();
                        if(!deathDirector.active()) {
                            hud.setInteractive(failureInputReady&&!developerFocus());
                            if(session.endlessMode())drawEndlessRecap(failureInputReady&&!developerFocus());
                            else drawFailed();
                        }
                    }
                    case WON -> drawWon();
                    case ENDED -> drawEndlessRecap(endlessRecapInputReady&&!developerFocus());
                }
                if(!title)drawCinema();
            }
            if(paused&&!title&&!help&&!catchLogOpen) {hud.setInteractive(!developerFocus());drawPause();}
            if(help&&!catchLogOpen) {hud.setInteractive(!developerFocus());drawHelp();}
            if(credits&&!catchLogOpen) {hud.setInteractive(!developerFocus());drawCredits();}
            if(!showingFilm&&!showingEnding&&!showingSummary&&!deathDirector.active()&&toastTime>0) {
                if(agentUi!=null)agentUi.toast(toast);
                float toastY=lineTop>0?lineTop+10:23;
                hud.hudPanel(310,toastY,660,42,.95f);hud.centered("uibold",toast,640,toastY+26,13.5f,PAPER);
            }
            if(!showingFilm&&!showingEnding&&!showingSummary&&!deathDirector.active()&&noticeTime>0&&!help&&!catchLogOpen)
                hud.gameplayNotice(notice,Math.min(1,noticeTime/.4f));
        }
        float black=Math.max(ramp(ashoreReveal,0,ASHORE_FADE),fadeAction==null?0:ramp(fadeOut,0,ASHORE_FADE));
        if(black>0)hud.fill(Color.BLACK,black);
        if(fpsHud) {
            frameStats.record(Gdx.graphics.getDeltaTime());
            if(!title&&!showingEndlessDay&&(isPlaying()||walkingAshore())&&!paused&&!help&&!credits&&!catchLogOpen)
                hud.frameStats(frameStats,developerEnabled()&&debugPanel?208:466);
        }
        if(!showingEndlessDay&&developerEnabled()&&((!showingFilm&&(session==null||session.endingDirector()==null))||freeCamera.enabled()))drawDebug();
        if(!showingEndlessDay&&developerEnabled()){drawSelection();drawConsole();}
        if(!showingEndlessDay&&spawnMenu)drawSpawnMenu();
        if(inWorld&&!paused&&!help&&!credits&&!preferences.on(FLASHING))
            hud.horizontalGradient(0,0,1280,720,Color.WHITE,weatherTransition.flash(),weatherTransition.flash());
        int cursorMode=cursorCaptured?GLFW.GLFW_CURSOR_DISABLED:Gdx.graphics.isFullscreen()?GLFW.GLFW_CURSOR_HIDDEN:GLFW.GLFW_CURSOR_NORMAL;
        if(!agentMode&&GLFW.glfwGetInputMode(windowHandle(),GLFW.GLFW_CURSOR)!=cursorMode)
            GLFW.glfwSetInputMode(windowHandle(),GLFW.GLFW_CURSOR,cursorMode);
        hud.end();
        if(loading.active())drawLoadingScreen();
        if(warmFrames>0&&--warmFrames==0)loading.markReady();
        syncDeveloperSession();
        if(developerEnabled()&&!agentMode){humanRecorder.heartbeat();humanRecorder.observe(debugController.clock().steps(),session);evidence.remember(debugSnapshot());}
        if(agentSession!=null)agentSession.afterFrame(session,debugSnapshot(),title);
        boolean scriptCapture=scriptRunner!=null && scriptRunner.captureReady();
        if(developerEnabled() && (debugCapture || scriptCapture || pendingReport!=null)) {
            Path captured=evidence.capture(debugSnapshot());
            if(pendingReport!=null) {
                try{BugReport.attachCapture(pendingReport,captured);}catch(java.io.IOException e){evidence.failed(pendingReport.resolve("frame.png"),e);}
                pendingReport=null;
            }
            if(scriptRunner!=null&&(debugCapture||scriptCapture))scriptRunner.captured(captured);
            debugCapture=false;
        }
        if(scriptRunner!=null)scriptRunner.afterFrame();
        float filmSound=showingEnding ? switch(session.endingDirector().beat()) {
            case TITLE -> 0;
            case CAPSIZE -> (1-.80f*scene.submersion())*(1-EndingDirector.capsizeBlack(scene.endingProgress));
            // The good ending stays silent from the title card through the epilogue.
            case FADE -> session.endingDirector().good() ? 0 : 1-session.endingDirector().progress();
            default -> 1;
        } : 1;
        audio.update(scene.storm,(inWorld||showingFilm||showingEnding||showingAshoreFilm&&scene.day==4)&&!paused&&!help,
            // The Ride home's motion is the engine loop alone; the hull creak is the balance warning, not a travel bed.
            showingFilm?0:Math.max(Math.abs(scene.boatTilt),scene.endingRoll/178),filmSound*(1-timeSkip.black()));
        audio.endingEngine(scene.engineThrottle);
        audio.updateFishFight(!title&&isPlaying()?scene.fightSplashPulse():-1,!paused&&!help&&!credits);
        if(scriptRunner==null&&!developerFocus()&&pressed(GameSettings.Action.CAPTURE)) capture("capture-"+System.currentTimeMillis());
        if(smoke)smokeCapture();
        if(showingFilm&&!smoke&&filmTime>=SETTLE&&!covering) {
            boolean ready=homecomingInputReady;
            if(!homecomingInputReady)homecomingInputReady=!summaryActivationHeld();
            boolean skip=!loading.active()&&ready&&scriptRunner==null&&!developerFocus()&&!freeCamera.enabled()&&summaryActivationPressed();
            float seconds=developerEnabled()?dt:Gdx.graphics.getDeltaTime();
            // The ride keeps moving while the loading screen fades in over it; it lands only once.
            boolean ended=director.advance(seconds);
            if((skip||ended)&&revealReturn==null) {
                if(loadingScreens&&session.phase()==GameSession.Phase.SHOP&&!session.endlessMode())
                    prepareReturn(true,this::landBehindLoadingScreen,LANDING_COVER_SECONDS);
                else fadeTo(this::landAfterFilm);
            }
        }
        if(showingEndlessDay)endlessDayCardRemaining=Math.max(0f,endlessDayCardRemaining-dt);
        if(scriptedInput!=null)scriptedInput.endFrame();
        consoleInputConsumed=false;
    }

    private void drawLoadingScreen() {
        int width=Gdx.graphics.getBackBufferWidth(), height=Gdx.graphics.getBackBufferHeight();
        Gdx.gl.glViewport(0,0,width,height);
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        loadingOverlay.render(loading,width,height);
    }

    private void updateGameplay(float dt) {
        if(endlessDayCardActive())return;
        if(!title&&session!=null&&session.phase()==GameSession.Phase.PLAYING&&!paused&&!help&&!credits&&!smoke&&(!developerEnabled()||dt>0)) {
            bailing=false;
            if(macroForward)movePlayer(dt);
            else if(scriptRunner==null && !freeCamera.enabled()&&!developerFocus() && (agentMode || !developerEnabled() || !debugController.clock().frozen())) {
                boolean anyAction=held(GameSettings.Action.USE)||held(GameSettings.Action.INTERACT);
                if(actionBlocked&&!anyAction)actionBlocked=false;
                session.braceWave(!actionBlocked&&held(GameSettings.Action.INTERACT));
                if(session.waveBraced()) fishingKeyMode=FishingChallenge.Mode.NONE;
                selectTool();
                sampleFishingButtons();
                movePlayer(dt);
                updateCamera();
                findInteraction(dt);
                handleInteraction(dt);
            }
            boolean acceptsBalanceInput = !freeCamera.enabled() && !developerFocus() && scriptRunner==null
                && (agentMode || !developerEnabled() || !debugController.clock().frozen());
            int balanceInput = acceptsBalanceInput
                ? (held(GameSettings.Action.RIGHT)?1:0)-(held(GameSettings.Action.LEFT)?1:0) : 0;
            session.tick(dt,playerX,playerZ,underShade(),balanceInput);
            if (session.waveBraced()) {
                scene.counterbalanceLean = MathUtils.lerp(scene.counterbalanceLean,balanceInput*18f,1-(float)Math.exp(-dt*14));
            } else scene.counterbalanceLean = 0;
        }
        boolean fighting=isPlaying()&&(session.fishing().state()==FishingState.BITE||session.fishing().state()==FishingState.HOOKED);
        boolean splashed=isPlaying()&&!walkingAshore()&&!fighting;
        rainWetness=stepWetness(rainWetness,splashed?session.rainIntensity():0f,dt);
        if(rainWetness>0f)rainSplashTime=(rainSplashTime+dt)%RAIN_SPLASH_LOOP;
    }
    private void resetDebugScenario() {
        resetDebugScenario(true);
    }
    private void resetDebugScenario(boolean recreateWorld) {
        recipe=debugController.recipe();setupChanges.clear();setupChanges.add("Seeded practice recipe: "+recipe+"; campaign progression omitted");
        selectedTarget="";macro="";macroForward=false;macroResult="reset";macroRemaining=0;
        freeCamera.enabled(false,new Vector3(),new Vector3(0,0,-1));
        session=debugController.session(); title=false; paused=false; help=false; credits=false;
        if(humanRecorder!=null)humanRecorder.attach(session,debugController.clock());
        if(console!=null&&console.open())consoleWasFrozen=true;
        visualTime=0; debugFrame=0; previousPhase=GameSession.Phase.PLAYING; homecoming=HomecomingView.NONE; resetPlayer();
        toastTime=0;toast="";lastThunderCycle=-1;
        interaction="";interactionDetail="";interactionProgress=0;targetLeak=-1;targetShark=-1;
        fishingButtons=null;fishingInput.blockUntilRelease();toolUse.blockUntilRelease();mouseLook.captureChanged();
        if(debugController.scenario()==DebugScenario.FISHING) { yaw=-170; pitch=-10; }
        if(recreateWorld) {
            if(world!=null)world.dispose();
            world=new WorldRenderer();
        }
        world.configure(preferences);world.setDebugEnabled(true);
        world.resize(Gdx.graphics.getWidth(),Gdx.graphics.getHeight());
        captureCursor(false);
    }
    private void syncDeveloperSession() {
        if(!developerEnabled()||debugController==null||session==null||debugController.session()==session)return;
        debugController.observe(session);
        recipe=debugController.recipe();
        selectedTarget="";macro="";macroForward=false;macroRemaining=0;
        setupChanges.clear();
        setupChanges.add(session.endlessMode()?"Started isolated Endless run":session.practiceMode()?"Selected isolated practice day"
            :"Normal sandbox campaign; reset reloads its saved checkpoint");
        if(humanRecorder!=null)humanRecorder.attach(session,debugController.clock());
    }
    private String restartSandboxCheckpoint() {
        try {
            session=GameSession.load(savePath);
        } catch(IOException e) { throw new IllegalArgumentException("No readable sandbox checkpoint: "+e.getMessage()); }
        syncDeveloperSession();
        debugController.clock().cancelSteps();
        if(console.open())consoleWasFrozen=true;
        title=false;paused=false;help=false;credits=false;homecoming=HomecomingView.NONE;previousPhase=null;
        freeCamera.enabled(false,new Vector3(),new Vector3(0,0,-1));resetPlayer();
        setupChanges.add("Reloaded sandbox checkpoint from "+savePath);
        return "Reloaded saved sandbox checkpoint";
    }
    private Object consoleCommand(String line) {
        String[] parts=line.split("\\s+",2);String action=parts[0],argument=parts.length==2?parts[1]:"";
        return developer.execute(action,argument);
    }
    private Object developerCommand(String action,String argument) {
        switch(action){
            case "help" -> {if(!argument.isBlank())throw new IllegalArgumentException("help takes no arguments");return DeveloperCommands.HELP;}
            case "state","status" -> {if(!argument.isBlank())throw new IllegalArgumentException("state/status takes no arguments");return debugSnapshot();}
            case "step" -> {debugController.clock().requestSteps(argument.isBlank()?1:Integer.parseInt(argument));return "Fixed steps queued";}
            case "report" -> {
                Path root=agentMode?captureDir.resolve("reports"):Path.of("build","reports");
                Map<String,Object> facts=new LinkedHashMap<>();
                facts.put("commands",developer==null?java.util.List.of():developer.recent());
                facts.put("agent",agentMode);facts.put("title",title);
                if(session!=null){facts.put("day",session.dayNumber());facts.put("phase",session.phase().name());}
                try{pendingReport=BugReport.open(root,java.time.LocalDateTime.now(),argument,facts,captureDir.resolve("events.jsonl"),savePath,settingsStore.path());}
                catch(java.io.IOException e){throw new IllegalArgumentException("Report failed: "+e.getMessage());}
                if(!agentMode)notifyPlayer("Report saved: build/reports/"+pendingReport.getFileName());
                return "Report at "+pendingReport+"; this frame's capture is added when it is drawn";
            }
            case "capture" -> {if(!argument.isBlank()){if(!agentMode)throw new IllegalArgumentException("Human console capture takes no arguments; use agent crop=<target-id> zoom=1..8");DebugEvidence.cropOptions(debugSnapshot(),argument);}if(!agentMode)debugCapture=true;return "Capture under "+captureDir;}
            case "inspect" -> {
                if(argument.startsWith("session"))try{return AgentSession.inspect(session,argument);}catch(Exception e){throw new IllegalArgumentException(e.getMessage());}
                String id=argument.equals("selection")?selectedTarget:argument;for(var target:targets(id))if(target.get("id").equals(id))return target;
                throw new IllegalArgumentException("Unknown target; use targets or inspect session.field");
            }
            case "events" -> {try{return AgentSession.events(captureDir.resolve("events.jsonl"),AgentSession.eventCount(argument),AgentSession.eventType(argument));}catch(Exception e){throw new IllegalArgumentException(e.getMessage());}}
            case "ui" -> {if(!argument.isBlank())throw new IllegalArgumentException("ui takes no arguments");return agentUi.snapshot();}
            case "press","hold","release","look","scroll","click" -> {
                if(scriptedInput==null)throw new IllegalArgumentException("Virtual input requires --agent; human console uses physical controls");
                ScriptedInput.validate(action,argument);
                if(action.equals("click")){var b=agentUi.resolve(argument);scriptedInput.click((int)b.get("x")+(int)b.get("w")/2,(int)b.get("y")+(int)b.get("h")/2);}else scriptedInput.queue(action,argument);
                return "Input queued for next fixed step";
            }
            case "aim_at" -> {
                if(freeCamera.enabled())throw new IllegalArgumentException("Disable freecam before aiming the body");
                for(var target:targets(argument))if(target.get("id").equals(argument)&&target.containsKey("position")){
                    var p=(List<?>)target.get("position");Vector3 delta=new Vector3(((Number)p.get(0)).floatValue(),((Number)p.get(1)).floatValue(),((Number)p.get(2)).floatValue()).sub(world.debugWorldPoint(playerX,eyeY(),playerZ));
                    yaw=(float)Math.toDegrees(Math.atan2(delta.x,-delta.z));pitch=MathUtils.clamp((float)Math.toDegrees(Math.atan2(delta.y,Math.hypot(delta.x,delta.z))),-75,72);return "Aimed body at "+argument;
                }throw new IllegalArgumentException("Unknown world target; use targets");
            }
            case "walk_to","wait_until" -> {
                if(!debugController.clock().frozen()||debugController.clock().pending()!=0)throw new IllegalArgumentException("Pause and finish pending steps before a macro");
                String[] p=argument.split("\\s+");int max;
                if(action.equals("walk_to")){
                if(title||!isPlaying()||freeCamera.enabled()||paused||help)throw new IllegalArgumentException("walk_to requires active deck and freecam off");
                    if(p.length<2||p.length>3)throw new IllegalArgumentException("walk_to x z [maxSteps=600]");
                    float x=DeveloperCommands.number(p[0],BoatDeck.MIN_X,BoatDeck.MAX_X),z=DeveloperCommands.number(p[1],BoatDeck.MIN_Z,BoatDeck.MAX_Z);
                    if(!BoatDeck.contains(x,z))throw new IllegalArgumentException("Destination is outside walkable deck");walkGoalX=x;walkGoalZ=z;max=p.length==3?Integer.parseInt(p[2].replace("maxSteps=","")):600;
                }else{
                    if(p.length<1||p.length>2||!p[0].contains("="))throw new IllegalArgumentException("wait_until session.field=value [maxSteps=600]");
                    String[] condition=p[0].split("=",2);try{AgentSession.inspect(session,condition[0]);}catch(Exception e){throw new IllegalArgumentException(e.getMessage());}waitPath=condition[0];waitValue=condition[1];max=p.length==2?Integer.parseInt(p[1].replace("maxSteps=","")):600;
                }
                if(max<1||max>600)throw new IllegalArgumentException("maxSteps must be 1..600");
                debugController.clock().requestSteps(max);macro=action;macroRemaining=max;macroResult="running";return "Macro queued; inspect macro status for reached or exhausted";
            }
            case "goto" -> {
                String[] p=argument.split("\\s+");String waypoint=p[0];
                if(waypoint.startsWith("practice:"))return developerCommand("scenario",waypoint);
                int shot=0,day=session.practiceMode()?session.dayNumber():1;
                if(p.length==2&&p[1].startsWith("day="))day=Integer.parseInt(p[1].substring(4));else if(p.length>1)throw new IllegalArgumentException("goto waypoint [day=1..5]");
                if(waypoint.equals("morning")&&debug) {
                    if(day<1||day>5)throw new IllegalArgumentException("goto morning day=1..5");
                    startStoryDay(day); // the title Day select's own entry, without its overwrite confirm
                    syncDeveloperSession();
                    recipe="goto "+argument;
                    setupChanges.add("Story started on Day "+day+" through the title Day select entry; earlier days a fair run; on the morning card, the Morning still to play");
                    return "Reached Day "+day+" morning card";
                }
                if(waypoint.equals("ashore")&&debug) {
                    if(day<1||day>4)throw new IllegalArgumentException("goto ashore day=1..4");
                    session=GameSession.startStoryEvening(DebugController.SEED,day);
                    syncDeveloperSession();
                    title=false;paused=false;help=false;credits=false;
                    previousPhase=session.phase();resetPlayer();arriveAshore();
                    recipe="goto "+argument;
                    setupChanges.add("Ashore on Day "+day+" after a fair run, that day's fair catch settled too; Morning skipped");
                    return "Reached Day "+day+" ashore";
                }
                if(waypoint.equals("sea")&&debug) {
                    if(day<1||day>5)throw new IllegalArgumentException("goto sea day=1..5");
                    session=GameSession.startStory(DebugController.SEED,day);
                    syncDeveloperSession();
                    title=false;paused=false;help=false;credits=false;
                    beginDay();previousPhase=session.phase();
                    recipe="goto "+argument;
                    setupChanges.add("Story day at sea without its Morning; earlier days a fair run (same history as the Day select)");
                    return "Reached Day "+day+" at sea";
                }
                if(waypoint.startsWith("homecoming:shot-"))shot=Integer.parseInt(waypoint.substring(16));else if(!waypoint.equals("shop"))throw new IllegalArgumentException("goto practice:1..5 | homecoming:shot-1..5 | shop [day=1..5] | morning day=1..5 | sea day=1..5 | ashore day=1..4");
                if(day<1||day>5||shot<0||shot>5||(waypoint.startsWith("homecoming:")&&shot==0))throw new IllegalArgumentException("Day and shot must be 1..5");
                developerCommand("scenario","practice:"+day);developerCommand("skip","fishing");observeSession();
                if(shot>0){beginHomecoming(false);director.debugSeekShot(shot);}else homecoming=HomecomingView.SHOP;
                recipe="goto "+argument;setupChanges.add("Waypoint "+argument+"; practice settlement without campaign history; cutscene seek skips earlier shots");return "Reached practice waypoint "+argument;
            }
            case "console" -> {if(argument.equals("open")){if(!console.open())toggleConsole();}else if(argument.equals("close")){if(console.open())toggleConsole();}else if(argument.startsWith("exec "))return consoleCommand(argument.substring(5));else throw new IllegalArgumentException("console open|close|exec <command>");return "Console open: "+console.open();}
            case "pause" -> {boolean frozen=DeveloperCommands.toggle(argument);debugController.clock().setFrozen(frozen);if(console.open())consoleWasFrozen=frozen;return "Paused: "+frozen;}
            case "speed" -> {debugController.clock().speed(DeveloperCommands.number(argument,.05f,1));return "Simulation speed: "+debugController.clock().speed();}
            case "freecam" -> {boolean on=DeveloperCommands.toggle(argument);if(on&&directedStoryView())throw new IllegalArgumentException("The story directs the view");if(on&&!macro.isEmpty()){macro="";macroForward=false;macroResult="cancelled by freecam";debugController.clock().cancelSteps();}freeCamera.enabled(on,world.debugEye(),world.debugDirection());if(on){if(scriptedInput!=null){scriptedInput.cursor(cursorX,cursorY);freeMouseX=(int)cursorX[0];freeMouseY=(int)cursorY[0];}}if(!console.open())captureCursor(on||!debugController.clock().frozen());return freeCamera.snapshot();}
            case "camera" -> {if(!freeCamera.enabled())throw new IllegalArgumentException("Enable detached camera with freecam on");return freeCamera.command(argument);}
            case "overlay" -> {String[] p=argument.split("\\s+");if(p.length!=2)throw new IllegalArgumentException(DeveloperCommands.HELP.get("overlay"));debugController.setOverlay(p[0],DeveloperCommands.toggle(p[1]));return "Overlay "+argument;}
            case "cel-shading" -> {boolean on=DeveloperCommands.toggle(argument);world.setCelShading(on);return "Cel shading: "+(on?"on":"off");}
            case "targets","anchors" -> {return argument.isBlank()?targets():targets(argument);}
            case "select" -> {
                if(argument.equals("none")){selectedTarget="";return "Selection cleared";}
                var all=targets(argument);String id=argument;
                if(id.equals("pick"))all=targets();
                if(id.equals("pick")){double best=Double.MAX_VALUE;id="";for(var target:all){if(!Boolean.TRUE.equals(target.get("visible")))continue;var xy=(List<?>)target.get("screen");double dx=((Number)xy.get(0)).doubleValue()-Gdx.graphics.getWidth()/2.0,dy=((Number)xy.get(1)).doubleValue()-Gdx.graphics.getHeight()/2.0;double d=dx*dx+dy*dy;if(d<best&&d<6400){best=d;id=(String)target.get("id");}}}
                if(argument.equals("pick")&&scene.shore){var picked=world.debugVillagePick();if(!picked.isEmpty()){selectedTarget=(String)picked.get("id");return villageTarget(picked);}}
                for(var target:all)if(target.get("id").equals(id)){selectedTarget=id;return target;}
                throw new IllegalArgumentException("Target not found; use targets for current ids or aim at an object and select pick");
            }
            case "scenario","reset" -> {
                if(action.equals("reset")&&!argument.isBlank())throw new IllegalArgumentException("reset takes no arguments");
                String next=action.equals("reset")?recipe:argument;
                if(action.equals("reset")&&cheats&&next.equals("checkpoint"))return restartSandboxCheckpoint();
                if(action.equals("reset")&&next.startsWith("goto "))return developerCommand("goto",next.substring(5));
                if(cheats&&!session.practiceMode()){
                    if(!saveCheckpoint())throw new IllegalArgumentException("Sandbox checkpoint could not be saved; setup cancelled");
                    campaignSession=session;
                }
                macro="";macroForward=false;macroResult="reset";
                if(next.startsWith("practice:"))debugController.practice(Integer.parseInt(next.substring(9)));else debugController.reset(next);
                recipe=next;setupChanges.clear();setupChanges.add("Seeded practice recipe: "+next+"; campaign progression omitted");selectedTarget="";
                freeCamera.enabled(false,new Vector3(),new Vector3(0,0,-1));resetDebugScenario();return "Reset "+next+" seed "+DebugController.SEED;
            }
            case "spawn" -> {session.developerSpawn(Hazard.Type.valueOf(argument.toUpperCase(java.util.Locale.ROOT)));if(setupChanges.size()<100)setupChanges.add("Forced spawn: "+argument+" at step "+debugController.clock().steps());return "Spawned "+argument;}
            case "skip" -> {
                if(DeveloperCommands.skip(argument)==DeveloperCommands.Skip.FISHING) {
                    if(!session.finishDay())throw new IllegalArgumentException("Requires active day");
                    setupChanges.add("Skipped remaining fishing time; actual catches and normal history settled");return "Settlement reached";
                }
                // skip day: past the Story catch goal; from the Morning, skip it to sea first.
                if(session.phase()==GameSession.Phase.STORY) {
                    if(!session.skipMorning())throw new IllegalArgumentException("Requires a Story Morning or an active day");
                    fadeAction=null;enterSea();
                    previousPhase=GameSession.Phase.PLAYING; // so the settled day still rides home through its summary
                }
                if(!session.forceFinishDay())throw new IllegalArgumentException("Requires a Story Morning or an active day");
                if(session.awaitingShoreChoice())session.settle(); // the suggested keep-or-sell split
                setupChanges.add("Skipped the day past its catch goal; actual catches and normal history settled");return "Settlement reached";
            }
            default -> throw new IllegalArgumentException("Unknown command; use help");
        }
    }
    private void advanceMacro(float dt){
        macroForward=false;if(macro.isEmpty()||dt<=0)return;
        if(macro.equals("walk_to")){
            float dx=walkGoalX-playerX,dz=walkGoalZ-playerZ;
            if(dx*dx+dz*dz>=.0064f){yaw=(float)Math.toDegrees(Math.atan2(dx,-dz));macroForward=true;}
        }
    }
    private void finishMacro(float dt){
        if(macro.isEmpty()||dt<=0)return;
        boolean reached;
        if(macro.equals("walk_to")){float dx=walkGoalX-playerX,dz=walkGoalZ-playerZ;reached=dx*dx+dz*dz<.0064f;}
        else try{reached=String.valueOf(AgentSession.inspect(session,waitPath)).equals(waitValue);}catch(Exception e){macroResult=e.getMessage();macro="";debugController.clock().cancelSteps();return;}
        if(reached||--macroRemaining<=0){macroResult=reached?"reached":"exhausted bounded steps";macro="";macroForward=false;debugController.clock().cancelSteps();}
    }
    private void toggleConsole(){
        consoleInputConsumed=true;
        if(console.open()){console.open(false);debugController.clock().setFrozen(consoleWasFrozen);captureCursor(freeCamera.enabled()||consoleCursor);}
        else {consoleWasFrozen=debugController.clock().frozen();consoleCursor=cursorCaptured;debugController.clock().setFrozen(true);console.open(true);captureCursor(false);}
        freeMouseX=Gdx.input.getX();freeMouseY=Gdx.input.getY();
    }
    private boolean developerFocus(){return spawnMenu||consoleInputConsumed||(console!=null&&console.open());}
    private void toggleSpawnMenu() {
        if (!isPlaying() || endlessDayCardActive() || title || help || freeCamera.enabled() || console.open()) return;
        spawnMenu = !spawnMenu;
        if (spawnMenu) paused = false;
        hud.resetFocus();actionBlocked=true;
        fishingInput.blockUntilRelease();toolUse.blockUntilRelease();
        captureCursor(!spawnMenu);
        consoleInputConsumed=true;
    }

    private void drawSpawnMenu() {
        hud.setInteractive(true);
        hud.sheet(335,110,610,500);
        hud.text("display","Developer spawn menu",376,565,31,PAPER);
        if (hud.button("Emergencies","",375,470,250,53,true,!spawnFishTab)) {
            spawnFishTab=false;hud.resetFocus();return;
        }
        if (hud.button("Fish","",655,470,250,53,true,spawnFishTab)) {
            spawnFishTab=true;hud.resetFocus();return;
        }
        if (spawnFishTab) {
            var species = Fish.Species.active();
            for (int i=0;i<species.size();i++) {
                var fish=species.get(i);
                if (hud.button(fish.displayName(),"",375+(i%2)*280,390-(i/2)*69,250,53,true,false)) {
                    spawnFromPanel(() -> session.developerSpawnFish(fish));return;
                }
            }
        } else {
            var hazards=List.of(Hazard.Type.LEAK,Hazard.Type.WAVE,Hazard.Type.BIRD,
                Hazard.Type.HEATWAVE,Hazard.Type.TYPHOON,Hazard.Type.SHARK);
            for (int i=0;i<hazards.size();i++) {
                var type=hazards.get(i);
                String label=switch(type) {
                    case LEAK -> "Hull leak";
                    case WAVE -> "Counterbalance wave";
                    case BIRD -> "Hungry birds";
                    case HEATWAVE -> "Heatwave";
                    case TYPHOON -> "Heavy rain";
                    case SHARK -> "Shark attack";
                    default -> throw new IllegalArgumentException("Unavailable emergency: "+type);
                };
                if (hud.button(label,"",375+(i%2)*280,390-(i/2)*69,250,53,true,false)) {
                    spawnFromPanel(() -> session.developerPreviewHazard(type));return;
                }
            }
        }
        if (hud.button("Back to deck","F12 or Escape",375,150,250,48,true,false)) toggleSpawnMenu();
    }

    private void spawnFromPanel(Runnable spawn) {
        try { spawn.run();toggleSpawnMenu();notifyPlayer(session.message()); }
        catch (IllegalArgumentException failure) { notifyPlayer(failure.getMessage()); }
    }

    private void updateFreeCamera(){
        if(!freeCamera.enabled()||developerFocus()||scriptRunner!=null)return;
        float seconds=agentMode? (scriptedInput.active()?DebugClock.STEP:0):Math.min(.05f,Gdx.graphics.getDeltaTime());
        freeCamera.fly((Gdx.input.isKeyPressed(Input.Keys.W)?1:0)-(Gdx.input.isKeyPressed(Input.Keys.S)?1:0),
            (Gdx.input.isKeyPressed(Input.Keys.D)?1:0)-(Gdx.input.isKeyPressed(Input.Keys.A)?1:0),
            (Gdx.input.isKeyPressed(Input.Keys.SPACE)?1:0)-(Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT)?1:0),seconds,Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT));
        if(agentMode){scriptedInput.cursor(cursorX,cursorY);freeCamera.turn((float)(cursorX[0]-freeMouseX)*sensitivity,(float)(cursorY[0]-freeMouseY)*sensitivity);freeMouseX=(int)cursorX[0];freeMouseY=(int)cursorY[0];}
        else if(cursorCaptured){MouseLookFilter.Motion motion=mouseMotion();freeCamera.turn((float)motion.dx()*sensitivity,(float)motion.dy()*sensitivity*(preferences.on(INVERT)?-1:1));}
        if(Gdx.input.isKeyJustPressed(Input.Keys.P))try{developer.execute("select","pick");}catch(IllegalArgumentException e){notifyPlayer(e.getMessage());}
    }
    private List<Map<String,Object>> targets(){
        List<Map<String,Object>> result=new ArrayList<>();
        if(world==null||session==null)return result;
        if(!title&&session.phase()==GameSession.Phase.PLAYING){
            addTarget(result,"boat", "boat",world.debugWorldPoint(0,BoatDeck.FLOOR_Y,0),5,"Body remains on the measured deck");
            addTarget(result,"catch-bucket","catch storage",world.debugWorldPoint(BoatDeck.CATCH_BUCKET_X,BoatDeck.CATCH_BUCKET_Y+.5f,BoatDeck.CATCH_BUCKET_Z),.6f,"Holds your landed fish");
            for(var h:session.hazards())if(h.type()!=Hazard.Type.BIRD)
                addTarget(result,"hazard:"+h.id(),h.type().name(),world.debugWorldPoint(h.x(),BoatDeck.FLOOR_Y+.3f,h.z()),.6f,"Progress "+h.progress()+"; remaining "+h.timeRemaining()+"; body reach/tool rules apply");
            for(var bird:session.birds())
                addTarget(result,"hazard:"+bird.id(),"BIRD",world.debugWorldPoint(bird.x(),bird.y()+.12f,bird.z()),.3f,bird.phase().name());
            for(var f:session.fish())addTarget(result,"fish:"+f.id(),f.species().name(),new Vector3(f.x(),-.5f,f.z()),.4f,f.activity().name()+"; use bait and rod through normal fishing");
        }
        if(scene.shore) {
            for(var group:world.debugVillageGroups("",true))result.add(villageTarget(group));
            if(selectedTarget.startsWith("village:")&&result.stream().noneMatch(t->t.get("id").equals(selectedTarget))) {
                var group=world.debugVillageGroup(selectedTarget.substring(8));
                if(!group.isEmpty())result.add(villageTarget(group));
            }
        }
        if(agentUi!=null)for(var b:agentUi.buttons()){var t=new LinkedHashMap<String,Object>(b);t.put("id","ui:"+b.get("label"));t.put("kind","ui");t.put("visible",true);t.put("screen",List.of(((Number)b.get("x")).floatValue()+((Number)b.get("w")).floatValue()/2,Gdx.graphics.getHeight()-((Number)b.get("y")).floatValue()-((Number)b.get("h")).floatValue()/2));result.add(t);}
        return result;
    }
    private List<Map<String,Object>> targets(String prefix) {
        var result=new ArrayList<Map<String,Object>>();
        for(var target:targets())if(((String)target.get("id")).startsWith(prefix))result.add(target);
        if(scene.shore&&prefix.startsWith("village:")) {
            var exact=world.debugVillageGroup(prefix.substring(8));
            if(!exact.isEmpty()&&result.stream().noneMatch(t->t.get("id").equals(prefix)))result.add(villageTarget(exact));
            for(var group:world.debugVillageGroups(prefix.substring(8),false))
                if(result.size()<32&&result.stream().noneMatch(t->t.get("id").equals(group.get("id"))))result.add(villageTarget(group));
        }
        return result;
    }
    private Map<String,Object> villageTarget(Map<String,Object> group) {
        var result=new LinkedHashMap<String,Object>(group);
        var point=(List<?>)group.get("position");
        Vector3 projected=world.debugProject(new Vector3(((Number)point.get(0)).floatValue(),((Number)point.get(1)).floatValue(),((Number)point.get(2)).floatValue()));
        result.put("kind","village");result.put("screen",List.of(projected.x,projected.y));
        result.put("visible",Boolean.TRUE.equals(group.get("rendered"))&&projected.z>=0&&projected.z<=1&&projected.x>=0&&projected.y>=0&&projected.x<Gdx.graphics.getWidth()&&projected.y<Gdx.graphics.getHeight());
        return result;
    }
    private void addTarget(List<Map<String,Object>> out,String id,String kind,Vector3 point,float radius,String restriction){
        Vector3 projected=world.debugProject(new Vector3(point));
        out.add(Map.of("id",id,"kind",kind,"position",List.of(point.x,point.y,point.z),"boundsRadius",radius,"screen",List.of(projected.x,projected.y),"visible",projected.z>=0&&projected.z<=1&&projected.x>=0&&projected.y>=0&&projected.x<Gdx.graphics.getWidth()&&projected.y<Gdx.graphics.getHeight(),"restriction",restriction));
    }
    private void drawSelection(){
        boolean interactionOverlay=debugController.overlay("interaction"), uiOverlay=debugController.overlay("ui");
        for(var t:targets())if(Boolean.TRUE.equals(t.get("visible"))&&(t.get("id").equals(selectedTarget)||(uiOverlay&&t.get("kind").equals("ui"))||(interactionOverlay&&t.get("kind").equals("interactable")))){
            var p=(List<?>)t.get("screen");float x=((Number)p.get(0)).floatValue()*1280/Gdx.graphics.getWidth(),y=((Number)p.get(1)).floatValue()*720/Gdx.graphics.getHeight();
            hud.text("bold","[ + ] "+t.get("id"),x-15,y,15,GOLD);
            if(t.get("id").equals(selectedTarget))hud.text("body",String.valueOf(t.getOrDefault("restriction",t.get("enabled"))),18,350,12,PAPER);
        }
        if(interactionOverlay){hud.text("body","Body interaction: "+interaction,18,330,12,PAPER);hud.text("body",interactionDetail,18,312,12,PAPER);}
        if(debugController.overlay("regions"))hud.text("body","Body region: "+(walkingAshore()?"village":underShade()?"covered deck":"open deck")+"; collision overlay uses measured deck and catch bucket",18,294,12,PAPER);
    }
    private void drawConsole(){
        if(!console.open())return;
        hud.panel(8,8,1264,230,.96f);hud.text("bold","DEVELOPER CONSOLE  ` / Esc close; Tab complete; Up/Down history; PgUp/PgDn output",18,218,15,GOLD);
        int y=195;for(String line:console.lines()){hud.text("body",line,18,y,12,PAPER);y-=19;}
        hud.text("body","> "+console.text()+"_",18,24,14,PAPER);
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
        if(!paused&&!help&&Gdx.input.isKeyJustPressed(Input.Keys.END)&&hotkey(HotkeyGate.Hotkey.DEVELOPER))debugController.finishDay();
    }
    private void drawDebug() {
        if(!debugPanel)return;
        hud.panel(8,370,620,300,.92f);
        hud.text("bold","DEBUG  "+recipe+"  seed "+session.seed(),18,651,15,GOLD);
        hud.text("F2 panel  F3 freeze  F4 step  F5 scenario",18,628,12,PAPER);
        hud.text("F6 spatial  F7 water  F8 fishing  F9 capture  F12 spawn",18,609,12,PAPER);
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
        hud.text("Green: deck rectangle  Red: catch bucket exclusion  Cyan: CPU water",18,408,12,PAPER);
        hud.text("Yellow: anchors / horizontal reach / clear cast; red: rejected cast",18,388,12,PAPER);
    }
    private Map<String,Object> debugSnapshot() {
        Map<String,Object> state=new LinkedHashMap<>();
        state.put("developer",Map.of("camera",freeCamera.snapshot(),"bodyPosition",List.of(playerX,playerZ),"console",console!=null&&console.open(),"speed",debugController.clock().speed(),"recentCommands",developer==null?List.of():developer.recent(),"recipe",recipe,"mode",cheats?"sandbox-campaign":"fixed-step-practice","savePath",savePath.toString()));
        state.put("lodReferencePosition",world.debugLodPosition());
        state.put("macro",Map.of("active",macro,"result",macroResult,"remaining",macroRemaining));
        state.put("cutscene",Map.of("shot",director.shotNumber(),"seconds",director.elapsed(),"shots",5));
        if(session.endingDirector()!=null)state.put("endingFilm",Map.of("beat",session.endingDirector().beat().name(),
            "progress",session.endingDirector().progress(),"line",session.story().line()));
        if(session.ashore()!=null)state.put("shoreStory",Map.of("shot",session.ashore().shot(),
            "seconds",session.ashore().shotTime(),"scene",session.story().sceneId(),"line",session.story().line(),
            "position",List.of(villagePosition.x(),villagePosition.z())));
        state.put("dialogue",Map.of("line",blipTyping.text(),"typed",blipShown,"voice",blipTyping.voice()==null?"":blipTyping.voice().name()));
        state.put("augustin",Map.of("act",augustin.act(),"actTime",augustin.actTime(),"clip",augustinRoutine.clip().id,"clipTime",augustinRoutine.clipTime(),
            "position",List.of(augustinRoutine.x(),augustinRoutine.z()),"heading",augustinRoutine.heading(),"gaze",augustin.gaze().name(),"line",augustin.line(),
            "feet",world==null?List.of():world.augustinFeet()));
        state.put("targets",targets());state.put("selectedTarget",selectedTarget);state.put("skipped",List.copyOf(setupChanges));
        state.put("schemaVersion",1);state.put("scenario",recipe);state.put("seed",session.seed());
        state.put("fixedStepCount",debugController.clock().steps());state.put("simulationTime",debugController.clock().time());
        state.put("visualTime",visualTime);state.put("frozen",debugController.clock().frozen());
        long renderedFrame=world.diagnostics()==null?debugFrame:world.diagnostics().frame();
        state.put("frame",renderedFrame);state.put("renderFrame",renderedFrame);state.put("captureFrame",renderedFrame);
        var overlays=new LinkedHashMap<String,Boolean>();for(var overlay:DebugController.Overlay.values())overlays.put(overlay.name().toLowerCase(java.util.Locale.ROOT),debugController.overlay(overlay));state.put("overlays",overlays);
        state.put("playerBoatLocal",List.of(playerX,playerZ));state.put("yaw",yaw);state.put("pitch",pitch);
        state.put("gameplayCameraPosition",List.of(camera.position.x,camera.position.y,camera.position.z));
        state.put("cameraFov",camera.fieldOfView);
        state.put("cursorCaptured",cursorCaptured);
        state.put("gameplayCameraDirection",List.of(camera.direction.x,camera.direction.y,camera.direction.z));
        state.put("shoreChoice",shoreChoice!=null);
        state.put("summary",Map.of("complete",daySummary.complete(),"caught",daySummary.displayedCaught(),"home",daySummary.displayedHome(),"income",daySummary.displayedIncome()));
        state.put("homecoming",homecoming.name());state.put("shot",director.shotNumber());
        state.put("phase",session.phase().name());state.put("day",session.dayNumber());state.put("timeRemaining",session.timeRemaining());
        state.put("presentation",Map.of("swingKick",swingKick,"spearKick",spearKick,"castKick",castKick,
            "catchSerial",scene.catchSerial,"sharkStrikes",scene.sharkStrikes.size(),
            "spawnMenu",spawnMenu,"counterbalanceLean",scene.counterbalanceLean));
        state.put("floodPercent",session.flood());state.put("floodNormalized",scene.flood);
        state.put("selectedTool",equippedTool.name());state.put("targetAction",targetAction.name());state.put("interactionReason",interaction);state.put("interactionDetail",interactionDetail);
        FishingView fishing=session.fishing();Map<String,Object> fishingState=new LinkedHashMap<>();
        fishingState.put("state",fishing.state().name());fishingState.put("charge",fishing.charge());fishingState.put("castProgress",fishing.castProgress());
        fishingState.put("baitX",fishing.baitX());fishingState.put("baitZ",fishing.baitZ());fishingState.put("fishId",fishing.fishId());
        fishingState.put("species",fishing.species()==null?null:fishing.species().name());fishingState.put("biteSeconds",fishing.biteSeconds());
        fishingState.put("tension",fishing.tension());fishingState.put("pull",fishing.pull());fishingState.put("distance",fishing.distance());fishingState.put("feedback",fishing.feedback());
        fishingState.put("fightSeconds",fishing.fightSeconds());
        FishingChallenge.View challenge=fishing.challenge();
        fishingState.put("challenge",Map.ofEntries(Map.entry("mode",challenge.mode().name()),Map.entry("elapsed",challenge.elapsed()),
            Map.entry("duration",challenge.duration()),Map.entry("presses",challenge.presses()),Map.entry("requiredPresses",challenge.requiredPresses()),
            Map.entry("nextInput",challenge.nextInput()==null?"":challenge.nextInput().name()),Map.entry("marker",challenge.marker()),
            Map.entry("targetStart",challenge.targetStart()),Map.entry("targetEnd",challenge.targetEnd()),
            Map.entry("beats",challenge.beats()),Map.entry("beatTolerance",challenge.beatTolerance())));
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
        if(agentUi!=null) {
            state.put("ui",agentUi.snapshot());
            if(session.endlessMode())state.put("endlessDifficulty",session.endlessDifficulty().name());
            state.put("screen",catchLogOpen?"catch-log":title&&chooseEndless&&!help?(endlessMenu.showingBestRuns()?"best-runs":"endless-menu")
                :title&&chooseDay&&!help&&!credits&&!confirmExit?(confirmDay>0?"day-select:confirm":"day-select")
                :endlessDayCardActive()?"endless-day-card"
                :session.endlessMode()&&(session.phase()==GameSession.Phase.ENDED
                    ||session.phase()==GameSession.Phase.FAILED&&!deathDirector.active())?"endless-recap"
                :AgentScreen.name(session.phase(),homecoming,title,chooseStage,confirmNew,paused,help,credits));
        }
        return state;
    }
    private boolean held(GameSettings.Action a) {
        if(macroForward)return a==GameSettings.Action.FORWARD;
        int binding=preferences.binding(a);
        if(fishingOwnsKey(binding)&&!(a==GameSettings.Action.INTERACT&&session.balanceSide()!=0))return false;
        return binding<0?Gdx.input.isButtonPressed(-1-binding):Gdx.input.isKeyPressed(binding);
    }
    private boolean pressed(GameSettings.Action a) {
        if(macroForward)return false;
        int binding=preferences.binding(a);
        if(fishingOwnsKey(binding))return false;
        return binding<0?Gdx.input.isButtonJustPressed(-1-binding):Gdx.input.isKeyJustPressed(binding);
    }
    private static final Map<FishingChallenge.Control,Integer> REACTION_CODES=reactionCodes();
    private static Map<FishingChallenge.Control,Integer> reactionCodes() {
        var codes=new java.util.EnumMap<FishingChallenge.Control,Integer>(FishingChallenge.Control.class);
        for(var control:FishingChallenge.REACTION_KEYS)codes.put(control,reactionKeyCode(control));
        return codes;
    }
    private boolean fishingOwnsKey(int binding) {
        return HotkeyGate.challengeOwns(fishingKeyMode,binding,REACTION_CODES,Input.Keys.SPACE,Input.Keys.A,Input.Keys.D);
    }
    /** What holds input now, for the global shortcuts (K, M, steady camera, F11, F1, End). */
    private HotkeyGate.Context hotkeyContext() {
        boolean playing=!title&&isPlaying();
        boolean hooked=playing&&session.fishing().state()==FishingState.HOOKED;
        boolean busy=playing&&HotkeyGate.minigame(session.fishing().state(),session.waveBraced(),workAmount>0||bailing||workToggle);
        boolean modal=paused||help||credits||catchLogOpen||developerFocus()||sleepAsked||confirmExit||villageModalOpened
            ||!title&&homecoming==HomecomingView.SHOP;
        return new HotkeyGate.Context(hooked?session.fishing().challenge().mode():FishingChallenge.Mode.NONE,busy,modal);
    }
    private boolean hotkey(HotkeyGate.Hotkey key) {return HotkeyGate.allows(key,hotkeyContext());}
    private static int reactionKeyCode(FishingChallenge.Control control) {
        return Input.Keys.valueOf(control.name());
    }
    private String key(GameSettings.Action a){return SettingsMenu.binding(preferences,a);}
    private void openSettings(){settingsRuntime.refreshMonitorNames();settingsMenu.message("Changes are pending until Apply. * Takes effect on next launch.");settingsEdit.cancel();help=true;hud.resetFocus();captureCursor(false);workToggle=false;actionBlocked=true;}
    private void applyRuntime(GameSettings next){
        preferences=next;sensitivity=next.get(SENSITIVITY)/100f;steadyCamera=next.on(STEADY);
        if(camera!=null){camera.fieldOfView=next.get(FOV);camera.update();}
        if(world!=null){world.configure(next);waterLod=WaterLod.values()[next.get(WATER)];}
        if(audio!=null)audio.configure(next);if(hud!=null)hud.textScale(next.get(UI_SCALE)/100f);
        if(settingsRuntime!=null)settingsRuntime.timing(next);
    }
    private void applySettings(){
        var requested=settingsEdit.draft();var applied=settingsRuntime.normalize(requested);settingsEdit.draft(applied);
        try {
            if(settingsEdit.displayChanged()){
                settingsStore.beginTrial();settingsEdit.trial(System.nanoTime());
                displayTimer.schedule(()->Gdx.app.postRunnable(()->{if(!disposed&&settingsEdit.expired(System.nanoTime()))revertSettings();}),15,java.util.concurrent.TimeUnit.SECONDS);
                settingsEdit.draft(settingsRuntime.display(applied));
                applyRuntime(settingsEdit.draft());hud.resetFocus();
            }else{applyRuntime(applied);settingsStore.save(applied);settingsEdit.confirm();settingsMenu.message(requested.equals(applied)?"Settings saved. * Restart for texture quality / anti-aliasing changes.":"Saved with supported hardware limits. Check the applied values.");}
        }catch(Exception e){e.printStackTrace(System.err);if(settingsEdit.trial())revertSettings();settingsMenu.message("Could not apply/save settings: "+e.getMessage());}
    }
    private void keepSettings(){try{settingsStore.save(settingsEdit.draft());settingsStore.endTrial();settingsEdit.confirm();settingsMenu.message("Display confirmed and settings saved.");hud.resetFocus();}catch(Exception e){revertSettings();settingsMenu.message("Settings could not be saved: "+e.getMessage());}}
    private void revertSettings(){
        var confirmed=settingsEdit.confirmed();
        try{settingsRuntime.display(confirmed);}catch(Exception e){var d=confirmed.display();confirmed=confirmed.withDisplay(new GameSettings.Display(false,960,540,d.monitor(),0));Gdx.graphics.setWindowedMode(960,540);notifyPlayer("Display recovery used a safe 960 x 540 window.");}
        applyRuntime(confirmed);settingsEdit.cancel();try{settingsStore.endTrial();}catch(IOException e){notifyPlayer("Display recovered; recovery marker could not be removed.");}settingsMenu.message("Display trial reverted. Previous settings restored.");hud.resetFocus();
    }
    private void closeSettings(){if(settingsEdit.trial())revertSettings();applyRuntime(settingsEdit.confirmed());settingsEdit.cancel();help=false;captureCursor(!title&&!paused&&(isPlaying()||walkingAshore()));}
    private void shortcut(GameSettings.Key k){var next=preferences.with(k,preferences.on(k)?0:1);applyRuntime(next);settingsEdit.draft(next);settingsEdit.confirm();try{settingsStore.save(next);}catch(IOException e){notifyPlayer("Settings changed, but could not be saved.");}}
    private void globalInput() {
        if(endlessDayCardActive())return;
        if(deathDirector.active()||!title&&session!=null&&session.phase()==GameSession.Phase.FAILED
            &&previousPhase!=GameSession.Phase.FAILED)return;
        if(catchLogOpen){if(Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE))closeCatchLog();return;}
        if(artifactInspection.active()){if(Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE))closeArtifactInspection();return;}
        if(!title&&endingCutscene())return;
        if(homecoming==HomecomingView.CINEMATIC||homecoming==HomecomingView.ASHORE_FILM&&(session==null||session.morning()==null)||homecoming==HomecomingView.APPROACH
            ||timeSkip.active()||fadeAction!=null)return;
        if(help){
            if(bindingInputConsumed||settingsMenu.capturing())return;
            if(Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)){if(settingsEdit.trial())revertSettings();else closeSettings();}return;
        }
        if(title&&confirmExit) {
            if(Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)){confirmExit=false;hud.resetFocus();}
            return;
        }
        if(!title&&!paused&&!credits&&(isPlaying()||walkingAshore())&&Gdx.input.isKeyJustPressed(Input.Keys.K)
            &&!preferences.hasBinding(Input.Keys.K)&&hotkey(HotkeyGate.Hotkey.PERFORMANCE_READER)) {
            fpsHud=!fpsHud;
            if(fpsHud)frameStats.clear();
        }
        if(!title&&isPlaying()&&!credits&&Gdx.input.isKeyJustPressed(Input.Keys.M)&&hotkey(HotkeyGate.Hotkey.FINISH_DAY)) {finishDay();return;}
        if(pressed(GameSettings.Action.STEADY)&&hotkey(HotkeyGate.Hotkey.STEADY_CAMERA)){shortcut(STEADY);notifyPlayer(steadyCamera?"Steady camera on":"Gentle camera motion on");}
        if(pressed(GameSettings.Action.FULLSCREEN)&&hotkey(HotkeyGate.Hotkey.FULLSCREEN)){openSettings();settingsEdit.draft(settingsRuntime.shortcutDisplay(preferences));applySettings();return;}
        if(!credits&&pressed(GameSettings.Action.HELP)&&hotkey(HotkeyGate.Hotkey.HELP)){openSettings();return;}
        if(Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if(credits)credits=false;
            else if(sleepAsked&&!paused)sleepAsked=false;
            else if(ashore()&&!paused&&!walkingAshore()) {
                homecoming=HomecomingView.VILLAGE;captureCursor(true);
            }
            else if(!title&&(isPlaying()||walkingAshore()||morningSkippable()||session.endlessMode()&&homecoming==HomecomingView.SHOP)){
                paused=!paused;captureCursor(!paused&&(isPlaying()||walkingAshore()));if(paused){hud.resetFocus();saveCheckpoint();}
            }
            else if(homecoming==HomecomingView.SUMMARY)return;
            else if(!title&&session.endlessMode())return;
            else if(!title)returnToTitle();else if(chooseStage)chooseStage=false;else if(confirmDay>0){confirmDay=0;hud.resetFocus();}else if(chooseDay){chooseDay=false;hud.resetFocus();}else if(chooseEndless){if(!endlessMenu.closeBestRuns())chooseEndless=false;hud.resetFocus();}else if(confirmNew)confirmNew=false;
            else requestExit();
        }
    }
    private boolean isPlaying() {return session!=null&&session.phase()==GameSession.Phase.PLAYING;}
    private boolean enterPressed() {return !paused&&!help&&!credits&&Gdx.input.isKeyJustPressed(Input.Keys.ENTER);}
    private boolean underShade() {return BoatDeck.shade(playerX,playerZ);}
    /** Moves the splash overlay's wetness toward the current rain target; 0 hides it. */
    static float stepWetness(float wetness,float target,float dt) {
        // ponytail: linear rates, wets in ~0.3s and dries in ~2.5s; swap for an ease if it reads mechanical
        float rate=target>wetness?3f:.4f;
        return wetness<target?Math.min(target,wetness+rate*dt):Math.max(target,wetness-rate*dt);
    }
    private long windowHandle() {return ((Lwjgl3Graphics)Gdx.graphics).getWindow().getWindowHandle();}
    private void captureCursor(boolean capture) {
        if(smoke)return;
        if(developerEnabled() && !agentMode && debugController.clock().frozen()&&!freeCamera.enabled())capture=false;
        if(cursorCaptured!=capture) {
            if(developerEnabled())telemetry.captureChanged();
            workToggle=false;actionBlocked=true;
            cursorCaptured=capture;Gdx.input.setCursorCatched(capture);mouseLook.captureChanged();
            fishingInput.blockUntilRelease();toolUse.blockUntilRelease();
            if(session!=null&&session.fishing().state()==FishingState.CHARGING)session.cancelFishing();
            if(session!=null)session.setFishingHeld(false);
        }
    }
    private MouseLookFilter.Motion mouseMotion() {
        if(scriptedInput!=null)scriptedInput.cursor(cursorX,cursorY);else GLFW.glfwGetCursorPos(windowHandle(),cursorX,cursorY);
        return mouseLook.sample(cursorX[0],cursorY[0]);
    }
    private void lookAround(boolean horizontalOnly) {
        if(cursorCaptured&&!directedStoryView()) {
            MouseLookFilter.Motion motion=mouseMotion();
            float previousPitch=pitch;
            yaw=(float)(((yaw+motion.dx()*sensitivity)%360+360)%360);
            if(!horizontalOnly)
                pitch=MathUtils.clamp((float)(pitch-motion.dy()*sensitivity*(preferences.on(INVERT)?-1:1)),-75,72);
            if(developerEnabled())telemetry.recordInput(System.nanoTime(),cursorX[0],cursorY[0],motion.dx()*sensitivity,pitch-previousPitch,true);
        }
    }
    private void movePlayer(float dt) {
        if(session.waveBraced()) {
            if(!macroForward)lookAround(true);
            playerX=WaveHazard.BRACE_X;playerZ=WaveHazard.BRACE_Z;
            jumpHeight=jumpSpeed=0;
            return;
        }
        if(!macroForward)lookAround(false);
        if(pressed(GameSettings.Action.JUMP)&&session.fishing().state()==FishingState.NONE&&jumpHeight==0) {
            jumpSpeed=3.7f;session.jump(playerX,playerZ);
            if(firstMorning())augustin.playful();
        }
        advanceJump(dt,underShade());
        float f=0,s=0;
        FishingView fishing=session.fishing();
        boolean alternating=fishing.state()==FishingState.HOOKED&&fishing.challenge().mode()==FishingChallenge.Mode.ALTERNATE;
        if(held(GameSettings.Action.FORWARD))f++;
        if(held(GameSettings.Action.BACKWARD))f--;
        if(!alternating&&held(GameSettings.Action.RIGHT))s++;
        if(!alternating&&held(GameSettings.Action.LEFT))s--;
        if(f!=0||s!=0) {
            workToggle=false;
            if(fishing.state()!=FishingState.NONE)session.cancelFishing();
            float length=(float)Math.sqrt(f*f+s*s);f/=length;s/=length;
            float speed=Stride.speed(held(GameSettings.Action.SPRINT));
            float dx=(MathUtils.sinDeg(yaw)*f+MathUtils.cosDeg(yaw)*s)*speed*dt;
            float dz=(-MathUtils.cosDeg(yaw)*f+MathUtils.sinDeg(yaw)*s)*speed*dt;
            BoatDeck.Position next=BoatDeck.move(playerX,playerZ,dx,dz);
            trackStrafe(next.x()-playerX,next.z()-playerZ,s,speed*dt);
            playerX=next.x();playerZ=firstMorning()?Math.max(next.z(),augustinRoutine.childLimitZ()):next.z();
            walkTime+=dt*speed*2.8f;
        }
    }

    private void trackStrafe(float dx, float dz, float requested, float stride) {
        if(requested==0||stride<=0)return;
        // A blocked step has no lateral displacement, even while the key is held.
        float lateral=(dx*MathUtils.cosDeg(yaw)+dz*MathUtils.sinDeg(yaw))/stride;
        strafeAmount=MathUtils.clamp(lateral,Math.min(0,requested),Math.max(0,requested));
    }

    private void advanceJump(float dt,boolean underCanopy) {
        if(jumpSpeed!=0||jumpHeight>0) {
            boolean fastFall=held(GameSettings.Action.FALL)||(preferences.binding(GameSettings.Action.FALL)==Input.Keys.CONTROL_LEFT&&Gdx.input.isKeyPressed(Input.Keys.CONTROL_RIGHT));
            jumpHeight=Math.max(0,jumpHeight+jumpSpeed*dt);
            if(underCanopy&&jumpHeight>.24f) {jumpHeight=.24f;jumpSpeed=Math.min(0,jumpSpeed);}
            jumpSpeed-=(fastFall?38f:jumpSpeed>0?10f:13f)*dt;
            if(jumpHeight==0)jumpSpeed=0;
        }
    }

    private boolean ashore() {
        return !title&&(homecoming==HomecomingView.VILLAGE||homecoming==HomecomingView.SHOP&&!session.endlessMode()
            ||homecoming==HomecomingView.APPROACH||homecoming==HomecomingView.RETURN);
    }

    private boolean walkingAshore() {
        return !title&&(homecoming==HomecomingView.VILLAGE||homecoming==HomecomingView.RETURN);
    }

    /** Stepping ashore (or reloading): beside the moored boat, or where the last finished house scene played. */
    private void enterVillage() {
        villagePosition=session.ashore()==null?VillageLayout.enter(session):session.ashore().resume();
        yaw=VillageLayout.LANDING_YAW;
        pitch=-5;
        walkTime=0;jumpHeight=jumpSpeed=0;wakeTime=0;sleepAsked=false;
        homecoming=HomecomingView.VILLAGE;
        captureCursor(true);
    }

    /** The morning card fades into Carlo waking on his mattress, facing the bedroom door. */
    private void wakeUp() {
        // The Morning plays once per day: a retry or reload of a day already under way starts on the boat.
        if(session.morningPlayed()){beginDay();return;}
        villagePosition=AshoreDirector.toWorld(HousePlan.WAKE_X,HousePlan.WAKE_Z);
        yaw=180;pitch=-5;walkTime=0;jumpHeight=jumpSpeed=0;sleepAsked=false;
        wakeTime=WAKE;ashoreReveal=ASHORE_FADE;
        boolean woke=session.wakeForMorning();
        if(woke)saveCheckpoint();
        homecoming=woke?HomecomingView.ASHORE_FILM:HomecomingView.VILLAGE;
        if(woke&&session.morning().cutsceneActive())beginFilm(false);
        else filmTime=SETTLE;
        hud.resetFocus();captureCursor(!woke);
    }

    private void fadeTo(Runnable action) {
        if(fadeAction!=null)return;
        fadeAction=action;fadeOut=0;
    }

    private void advanceFade(float dt) {
        if(fadeAction==null)return;
        fadeOut+=dt;
        if(fadeOut<ASHORE_FADE)return;
        Runnable action=fadeAction;
        fadeAction=null;
        action.run();
        ashoreReveal=ASHORE_FADE;
    }

    private boolean walkingHome() { return session.ashore()!=null&&session.ashore().walkingHome(); }

    private HousePlan.Door nearbyRoomDoor() {
        if(!AshoreDirector.indoors(villagePosition))return null;
        return session.houseDoors().nearby(AshoreDirector.houseX(villagePosition),AshoreDirector.houseZ(villagePosition));
    }

    private void useFrontDoor(VillageLayout.Point destination) {
        boolean entering=AshoreDirector.indoors(destination);
        villagePosition=destination;
        yaw=entering?270:90;pitch=-5;
        walkTime=0;jumpSpeed=jumpHeight=0;sleepAsked=false;actionBlocked=true;
        if(entering&&session.ashore()!=null&&session.ashore().enterFirstHome()) {
            shoreCamera();
            beginAshoreFilm(true);
            bars=0;hud.resetFocus();
        }
    }

    private boolean bedOffered() {
        return session.ashore()!=null&&AshoreDirector.nearBed(villagePosition)&&session.ashore().bedReady();
    }

    private float standingHouseEye() {
        return HousePlan.SLAB+(firstMorning()?EyeHeight.CHILD_STANDING:EyeHeight.ADULT_STANDING);
    }

    private float houseEye() {
        float bob=steadyCamera?0:MathUtils.sin(walkTime)*.025f;
        float offset=homecoming==HomecomingView.RETURN?standingOffset.y*(1-ease(settleTime/SETTLE)):0;
        return standingHouseEye()+bob+jumpHeight+offset;
    }

    /** Carlo's eye for looking at Tasks and Artifacts: house-local height indoors, village height outdoors. */
    private float reachEye() {
        if(AshoreDirector.indoors(villagePosition))return houseEye();
        float bob=steadyCamera?0:MathUtils.sin(walkTime)*.025f;
        return AshoreDirector.outdoorFloor(villagePosition)
            +(firstMorning()?EyeHeight.CHILD_STANDING:EyeHeight.ADULT_STANDING)+bob+jumpHeight;
    }

    /** The Task or Artifact in reach, and whether Carlo is looking at it. */
    private Reach.Sight ashoreSight() {
        var morning=session.morning();
        if(morning!=null)return morning.sight(villagePosition,yaw,pitch,reachEye());
        var home=session.ashore();
        return home==null?null:home.sight(villagePosition,yaw,pitch,reachEye());
    }

    /** An inspectable Artifact Carlo is looking directly at right now (allows re-inspecting after its line played). */
    private Artifact inspectableArtifactAimed() {
        if(!walkingAshore()||walkingHome()||session==null||session.story().kind()!=null)return null;
        return Artifact.inspectAimed(session.dayNumber(),villagePosition,yaw,pitch,reachEye());
    }

    private void openArtifactInspection(Artifact artifact) {
        if(artifact==null||!artifactInspection.open(artifact))return;
        inspectDragging=false;sleepAsked=false;actionBlocked=true;
        captureCursor(false);
    }

    private void closeArtifactInspection() {
        if(!artifactInspection.active())return;
        artifactInspection.close();
        inspectDragging=false;actionBlocked=true;
        if(walkingAshore()&&!paused&&!help&&!credits&&!catchLogOpen)captureCursor(true);
    }

    private void updateArtifactInspection(float dt) {
        if(!artifactInspection.active())return;
        float yawIn=((held(GameSettings.Action.RIGHT)||Gdx.input.isKeyPressed(Input.Keys.RIGHT))?1f:0f)
            -((held(GameSettings.Action.LEFT)||Gdx.input.isKeyPressed(Input.Keys.LEFT))?1f:0f);
        float pitchIn=((held(GameSettings.Action.BACKWARD)||Gdx.input.isKeyPressed(Input.Keys.DOWN))?1f:0f)
            -((held(GameSettings.Action.FORWARD)||Gdx.input.isKeyPressed(Input.Keys.UP))?1f:0f);
        if(yawIn!=0||pitchIn!=0)artifactInspection.rotateKeys(yawIn,pitchIn,dt);
        float zoomIn=((Gdx.input.isKeyPressed(Input.Keys.EQUALS)||Gdx.input.isKeyPressed(Input.Keys.PLUS)||Gdx.input.isKeyPressed(Input.Keys.Q))?1f:0f)
            -((Gdx.input.isKeyPressed(Input.Keys.MINUS)||Gdx.input.isKeyPressed(Input.Keys.Z))?1f:0f);
        if(zoomIn!=0)artifactInspection.zoomBy(zoomIn*1.5f*dt);
        if(Gdx.input.isKeyJustPressed(Input.Keys.R))artifactInspection.resetView();
        artifactInspection.update(dt);
        if(actionBlocked) {
            if(!held(GameSettings.Action.INTERACT))actionBlocked=false;
            return;
        }
        if(pressed(GameSettings.Action.INTERACT))closeArtifactInspection();
    }

    private void interactAshore() {
        if(!walkingAshore()||fadeAction!=null||ashoreReveal>0)return;
        var destination=AshoreDirector.frontDoorDestination(villagePosition);
        if(destination!=null) {
            var morning=session.morning();
            if(morning==null||morning.useFrontDoor(villagePosition)!=null)fadeTo(()->useFrontDoor(destination));
            return;
        }
        var door=nearbyRoomDoor();
        if(door!=null) {
            session.houseDoors().toggle(door);
            return;
        }
        if(session.morning()!=null) {
            var morning=session.morning();
            var sight=morning.sight(villagePosition,yaw,pitch,reachEye());
            Artifact inspected=sight!=null&&sight.looking()&&sight.target() instanceof Artifact a&&a.inspectable()?a:null;
            if(morning.use(villagePosition,yaw,pitch,reachEye())) {
                if(morning.cutsceneActive())beginMorningFilm();
                else if(inspected!=null)openArtifactInspection(inspected);
            } else if(morning.board(villagePosition))beginMorningFilm();
            else {
                Artifact again=inspectableArtifactAimed();
                if(again!=null)openArtifactInspection(again);
            }
            return;
        }
        if(walkingHome())return;
        if(session.talkAshore(villagePosition))return;
        var home=session.ashore();
        var sight=ashoreSight();
        if(sight!=null&&sight.looking()) {
            var target=sight.target();
            if(home.openingShot(target).isEmpty()) {
                home.use(target);
                if(target instanceof Artifact artifact&&artifact.inspectable())openArtifactInspection(artifact);
            } else if(target instanceof Task task)approach(task);
            return;
        }
        Artifact again=inspectableArtifactAimed();
        if(again!=null){openArtifactInspection(again);return;}
        if(sleepAsked) {
            sleepAsked=false;
            fadeTo(()->{if(session.sleep(villagePosition))prepareNextDay();});
            return;
        }
        if(bedOffered()) {sleepAsked=true;return;}
        boolean evening=session.phase()==GameSession.Phase.SHOP;
        if(evening&&villagePosition.near(VillageLayout.SHOP,VillageLayout.REACH)) {
            homecoming=HomecomingView.SHOP;
            upgradesSeenSession=session;upgradesSeenDay=session.dayNumber();
            villageModalOpened=true;
            hud.resetFocus();
            captureCursor(false);
        } else if(session.phase()==GameSession.Phase.STORY&&villagePosition.near(VillageLayout.LANDING,VillageLayout.REACH))
            fadeTo(this::beginDay);
    }

    /** Control is taken: Carlo walks to the first shot's eye, then the view settles into it. */
    private void approach(Task task) {
        boolean news=session.ashore().watchingNews(task);
        houseRoute=session.houseRoute(villagePosition,news?HousePlan.NEWS_APPROACH_X:HousePlan.DINNER_APPROACH_X,
            news?HousePlan.NEWS_SEAT_Z:HousePlan.DINNER_APPROACH_Z);
        if(houseRoute.isEmpty())return;
        houseWaypoint=0;approachTask=task;settleTime=0;sleepAsked=false;
        shotPose.viewportWidth=camera.viewportWidth;shotPose.viewportHeight=camera.viewportHeight;
        HomecomingDirector.houseOpening(shotPose,session.ashore().openingShot(task));
        beginFilm(false);
        homecoming=HomecomingView.APPROACH;
    }

    private void advanceHouseMove(float dt) {
        if(dt<=0)return;
        if(homecoming==HomecomingView.APPROACH) {
            if(houseWaypoint<houseRoute.size()) {
                var target=houseRoute.get(houseWaypoint);
                float dx=target.x()-villagePosition.x(),dz=target.z()-villagePosition.z();
                float d=(float)Math.hypot(dx,dz);
                if(d>.006f) {
                    float step=Math.min(d,1.3f*dt);
                    yaw=MathUtils.lerpAngleDeg(yaw,MathUtils.atan2(dx,-dz)*MathUtils.radiansToDegrees,1-(float)Math.exp(-dt*6));
                    pitch=MathUtils.lerp(pitch,-8,1-(float)Math.exp(-dt*4));
                    var next=session.moveAshore(villagePosition,dx/d*step,dz/d*step);
                    if(next.near(villagePosition,.0001f)) {
                        // Return control if the route becomes blocked while walking.
                        homecoming=HomecomingView.VILLAGE;
                        captureCursor(true);
                        return;
                    }
                    walkTime+=step*3;
                    villagePosition=next;
                    return;
                }
                houseWaypoint++;
                return;
            }
            settleTime+=dt;
            if(settleTime<SETTLE)return;
            session.ashore().use(approachTask);
            homecoming=session.ashore().filming()?HomecomingView.ASHORE_FILM:HomecomingView.VILLAGE;
            if(walkingAshore())captureCursor(true);
            return;
        }
        settleTime+=dt;
        if(settleTime>=SETTLE)homecoming=HomecomingView.VILLAGE;
    }

    /** Resume look and movement from the scene's final gaze while Carlo stands. */
    private void standUpFromScene() {
        standingOffset.set(camera.position).sub(AshoreDirector.houseX(villagePosition),standingHouseEye(),
            AshoreDirector.houseZ(villagePosition));
        shotPose.fieldOfView=camera.fieldOfView;
        yaw=viewYaw(camera.direction)-90;
        pitch=viewPitch(camera.direction);
        walkTime=0;jumpHeight=jumpSpeed=0;settleTime=0;
        homecoming=HomecomingView.RETURN;
        actionBlocked=true;
        captureCursor(true);
    }

    private void moveAshore(float dt) {
        session.houseDoors().update(dt,AshoreDirector.houseX(villagePosition),AshoreDirector.houseZ(villagePosition));
        if(artifactInspection.active()) {
            updateArtifactInspection(dt);
            return;
        }
        if(wakeTime>0) {
            wakeTime=Math.max(0,wakeTime-dt);
            if(cursorCaptured)mouseMotion();
            return;
        }
        lookAround(false);
        if (pressed(GameSettings.Action.JUMP)&&jumpHeight==0) jumpSpeed=3.7f;
        advanceJump(dt,false);
        float forward=(held(GameSettings.Action.FORWARD)?1:0)-(held(GameSettings.Action.BACKWARD)?1:0);
        float sideways=(held(GameSettings.Action.RIGHT)?1:0)-(held(GameSettings.Action.LEFT)?1:0);
        if(forward!=0||sideways!=0) {
            float distance=Stride.speed(held(GameSettings.Action.SPRINT))*dt;
            float length=(float)Math.hypot(forward,sideways);
            float stride=distance/length;
            float dx=(MathUtils.sinDeg(yaw)*forward+MathUtils.cosDeg(yaw)*sideways)*stride;
            float dz=(-MathUtils.cosDeg(yaw)*forward+MathUtils.sinDeg(yaw)*sideways)*stride;
            var next=session.moveAshore(villagePosition,dx,dz);
            if(!next.equals(villagePosition))sleepAsked=false;
            trackStrafe(next.x()-villagePosition.x(),next.z()-villagePosition.z(),sideways/length,distance);
            walkTime+=Math.hypot(next.x()-villagePosition.x(),next.z()-villagePosition.z())*3;
            villagePosition=next;
        } else if(walkingHome())session.moveAshore(villagePosition,0,0);
        if(session.morning()!=null&&session.morning().meetAtShore(villagePosition)) {
            beginMorningFilm();
            return;
        }
        if(actionBlocked) {
            if(!held(GameSettings.Action.INTERACT))actionBlocked=false;
            return;
        }
        if(pressed(GameSettings.Action.INTERACT))interactAshore();
    }

    private void shoreCamera() {
        scene.shore=true;
        if(storyVillage()) {
            scene.dayProgress=.86f;
            scene.storm=Math.min(scene.storm,.18f);
            scene.rain=0;
        }
        scene.boatX=VillageLayout.MOORING.x();
        scene.boatZ=VillageLayout.MOORING.z();
        scene.boatYaw=VillageLayout.MOORING_YAW;
        camera.up.set(0,1,0);
        float bob=steadyCamera?0:MathUtils.sin(walkTime)*.025f;
        boolean child=firstMorning();
        float eye=child?EyeHeight.CHILD_STANDING:EyeHeight.ADULT_STANDING;
        boolean moving=homecoming==HomecomingView.APPROACH||homecoming==HomecomingView.RETURN;
        if(moving||AshoreDirector.indoors(villagePosition)) {
            // Inside, the camera lives in house-local metres: the frame the house films are shot in.
            scene.indoors=true;
            float turn=yaw+90, look=pitch;
            camera.position.set(AshoreDirector.houseX(villagePosition),
                HousePlan.SLAB+eye+bob+jumpHeight,AshoreDirector.houseZ(villagePosition));
            if(wakeTime>0) {
                // Sit up on the mattress, then swing into the aisle and rise to standing height.
                float elapsed=WAKE-wakeTime;
                float sit=ramp(elapsed,.25f,.95f), stand=ramp(elapsed,1.15f,1.25f);
                float seatedY=child?.90f:1.13f;
                camera.position.set(
                    MathUtils.lerp(HousePlan.BED_PILLOW_X,camera.position.x,sit),
                    MathUtils.lerp(MathUtils.lerp(HousePlan.BED_PILLOW_EYE_Y,seatedY,sit),camera.position.y,stand),
                    MathUtils.lerp(HousePlan.BED_PILLOW_Z,camera.position.z,stand));
                look=MathUtils.lerp(MathUtils.lerp(28,-15,sit),pitch,stand);
            }
            camera.direction.set(MathUtils.sinDeg(turn)*MathUtils.cosDeg(look),MathUtils.sinDeg(look),-MathUtils.cosDeg(turn)*MathUtils.cosDeg(look));
            if(wakeTime>0&&scene.morning!=null&&scene.morning.withPapa())
                camera.lookAt(NpcStaging.WAKE_AUGUSTIN_X,1.60f,NpcStaging.WAKE_AUGUSTIN_Z);
            float blend=ease(settleTime/SETTLE);
            if(homecoming==HomecomingView.APPROACH) {
                camera.position.lerp(shotPose.position,blend);
                blendDirection(camera.direction,shotPose.direction,blend);
                camera.fieldOfView=MathUtils.lerp(camera.fieldOfView,shotPose.fieldOfView,blend);
            } else if(homecoming==HomecomingView.RETURN) {
                camera.position.mulAdd(standingOffset,1-blend);
                camera.fieldOfView=MathUtils.lerp(shotPose.fieldOfView,camera.fieldOfView,blend);
            }
        } else {
            camera.position.set(villagePosition.x(),AshoreDirector.outdoorFloor(villagePosition)+eye+bob+jumpHeight,
                villagePosition.z());
            camera.direction.set(MathUtils.sinDeg(yaw)*MathUtils.cosDeg(pitch),MathUtils.sinDeg(pitch),-MathUtils.cosDeg(yaw)*MathUtils.cosDeg(pitch));
        }
        camera.update();
    }

    /**
     * The title screen: Carlo standing knee-deep in the shallows off Barangay Trintsera, looking back along
     * the shore at the village with the family bangka moored beside him. Only houses and boats: no one ashore.
     */
    private void titleCamera() {
        scene.shore=true;scene.titleBackdrop=true;
        scene.dayProgress=TITLE_DAY_PROGRESS;scene.storm=Math.min(scene.storm,.16f);scene.rain=0;
        scene.boatX=VillageLayout.MOORING.x();scene.boatZ=VillageLayout.MOORING.z();scene.boatYaw=VillageLayout.MOORING_YAW;
        camera.up.set(Vector3.Y);
        camera.position.set(TITLE_EYE.x,TITLE_EYE.y,TITLE_EYE.z);
        camera.lookAt(TITLE_LOOK.x,TITLE_LOOK.y,TITLE_LOOK.z);
        camera.update();
    }
    private static final float TITLE_DAY_PROGRESS=.95f;
    /** Eye 1.6 m over the shallows beside the bangka's outrigger, looking slightly down the shoreline. */
    private static final Vector3 TITLE_EYE=new Vector3(8f,1.6f,.9f),TITLE_LOOK=new Vector3(3.65f,1.55f,-8.09f);

    private void updateCamera() {
        if(title||session==null) {
            camera.position.set(BoatDeck.SPAWN_X,BoatDeck.EYE_Y,BoatDeck.SPAWN_Z);
            camera.up.set(Vector3.Y);camera.lookAt(-4f,1.4f,-6f);
        } else if(session.waveBraced()) {
            float radius = 1.9f - BoatDeck.FLOOR_Y;
            float angle = scene.counterbalanceLean;
            camera.position.set(WaveHazard.BRACE_X+radius*MathUtils.sinDeg(angle),
                BoatDeck.FLOOR_Y+radius*MathUtils.cosDeg(angle),WaveHazard.BRACE_Z);
            camera.up.set(0,1,0);camera.direction.set(MathUtils.sinDeg(yaw),-.27f,-MathUtils.cosDeg(yaw)).nor();
        } else {
            float bob=steadyCamera?0:(float)Math.sin(walkTime)*.025f;
            camera.position.set(playerX,(session.waveBraced()?Math.min(1.9f,eyeY()):eyeY())+bob+jumpHeight,playerZ);
            camera.direction.set(MathUtils.sinDeg(yaw)*MathUtils.cosDeg(pitch),MathUtils.sinDeg(pitch),-MathUtils.cosDeg(yaw)*MathUtils.cosDeg(pitch));
            camera.up.set(0,1,0);
        }
        camera.update();
    }
    private float distance(float x,float z) {return (float)Math.sqrt((x-playerX)*(x-playerX)+(z-playerZ)*(z-playerZ));}
    private void selectTool() {
        if(session.waveBraced()) {scrollSteps=0;return;}
        Tool next=equippedTool;
        GameSettings.Action[] keys={GameSettings.Action.ROD,GameSettings.Action.BUCKET,GameSettings.Action.HAMMER,GameSettings.Action.SPEAR};
        for(int i=0;i<keys.length;i++)if(pressed(keys[i]))next=Tool.values()[i];
        if(scrollSteps!=0)next=Tool.values()[Math.floorMod(next.ordinal()+scrollSteps,4)];
        scrollSteps=0;
        if(next!=equippedTool) {
            session.cancelFishing();equippedTool=next;castKick=0;reelKick=0;spearKick=0;
            bailing=false;workAmount=0;workToggle=false;fishingInput.blockUntilRelease();toolUse.blockUntilRelease();
        }
    }
    private static final String FACE_WATER="Face the water to bail";
    private boolean atBailingPoint() {
        return BoatDeck.bailingPoint(playerX,playerZ);
    }
    /** {@code dt} grows the hatch dwell; the render-side refresh passes 0 so a frame is counted once. */
    private void findInteraction(float dt) {
        targetAction=Action.NONE;targetLeak=-1;targetShark=-1;targetBird=-1;interaction="";interactionDetail="";interactionProgress=0;
        // The hidden hatch: only a long, steady look at it in reach lets Carlo notice it. Every other path resets it.
        boolean hatchInSight=isPlaying()&&!paused&&!help&&BoatDeck.radioHatchInSight(camera.position.x,camera.position.y,
            camera.position.z,camera.direction.x,camera.direction.y,camera.direction.z);
        boolean hatchNoticed=session!=null&&session.watchRadioHatch(dt,playerX,playerZ,hatchInSight);
        if(!isPlaying()||paused||help)return;
        if(session.waveBraced()) {interaction="Hold "+(session.balanceSide()<0?key(GameSettings.Action.LEFT):key(GameSettings.Action.RIGHT))+" against the roll";interactionDetail="Both hands on inside rails. Release E to move or use tools.";return;}
        if(session.fishing().state()!=FishingState.NONE) {
            interaction="Watch the fish and float";
            interactionDetail="A bite starts the challenge. Right-click or Q puts the line away.";return;
        }
        if(hatchNoticed&&hatchInSight&&session.canReachRadioHatch(playerX,playerZ)) {
            targetAction=Action.RADIO;interaction="E to check under the floor";
            interactionDetail="The old emergency kits are stowed here.";return;
        }
        String toolInput=session.balanceSide()==0?"LEFT CLICK or E":"LEFT CLICK";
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
            targetAction=Action.SPEAR;interaction=toolInput+" to thrust the spear";
            interactionDetail="Two hits per shark. Aim at the one you want to strike.";return;
        }
        if(equippedTool==Tool.SPEAR) {
            float bestBirdAim=.82f;
            for(var bird:session.birds()) {
                if(bird.phase()!=BirdHazard.Phase.LANDED||!session.canReachBird(bird.id(),playerX,playerZ))continue;
                float aim=direction.set(bird.x(),bird.y()+.10f,bird.z()).sub(camera.position).nor().dot(camera.direction);
                if(aim>bestBirdAim) {
                    bestBirdAim=aim;targetBird=bird.id();
                }
            }
            if(targetBird>=0) {
                targetAction=Action.SHOO_BIRD;
                interaction=toolInput+" / Shoo bird";
                return;
            }
        }
        if(equippedTool==Tool.HAMMER) {
            for(HazardView hazard:session.hazards())if(hazard.type()==Hazard.Type.LEAK&&distance(hazard.x(),hazard.z())<BoatDeck.REPAIR_REACH) {
                targetAction=Action.PATCH;interaction="Hold "+toolInput+" to hammer the leak shut";targetLeak=hazard.id();
                interactionDetail="After patching, equip the bucket (2) to clear the water.";interactionProgress=hazard.progress();return;
            }

        }
        if(equippedTool==Tool.HAMMER&&BoatDeck.hullRepairPoint(playerX,playerZ)) {
            targetAction=Action.REPAIR_HULL;interactionProgress=session.durability()/100f;
            interaction=session.durability()<100f?"Hold "+toolInput+" to repair the bow planks":"Bow planks are sound";
            interactionDetail="Slow hull repair. Keep hammering here to restore durability.";return;
        }
        if(equippedTool==Tool.BUCKET) {
            if(atBailingPoint()&&BoatDeck.facingWater(playerX,playerZ,yaw)) {targetAction=Action.PUMP;interaction="Hold "+toolInput+" to bail water";interactionDetail="Keep scooping until the hull is clear.";}
            else if(atBailingPoint()) {interaction=FACE_WATER;interactionDetail="Turn toward the side, then hold "+toolInput+" to throw the water overboard.";}
            else {interaction="Step back onto the deck to bail";interactionDetail="Hold "+toolInput+" facing the side to clear water.";}
            return;
        }
        if(equippedTool!=Tool.ROD) {
            interaction=equippedTool==Tool.SPEAR?"Aim at a nearby shark to use your spear":"Use the hammer on a leak or the bow planks";
            interactionDetail="1 Rod   2 Bucket   3 Hammer   4 Spear   /   Mouse wheel changes tools";return;
        }
        targetAction=world.clearCastAim(camera)?Action.FISH:Action.NONE;
        interaction=targetAction==Action.FISH?"Hold LEFT CLICK, then release to cast":"Aim toward clear water beyond the boat";
        interactionDetail="Watch swimming fish. Charge controls distance: 4.5 to 11.5 m.";
    }
    private boolean handleInteraction(float dt) {
        if (session.fishing().state()!=FishingState.NONE && Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)) {
            session.cancelFishing();fishingInput.blockUntilRelease();return false;
        }
        if(session.waveBraced()) {
            bailing=false;workToggle=false;workAmount=0;castKick=reelKick=spearKick=0;
            fishingInput.blockUntilRelease();toolUse.blockUntilRelease();return false;
        }
        boolean toolInteract=session.balanceSide()==0;
        boolean actionHeld=!actionBlocked&&(held(GameSettings.Action.USE)||toolInteract&&held(GameSettings.Action.INTERACT));
        boolean actionPressed=!actionBlocked&&(pressed(GameSettings.Action.USE)||toolInteract&&pressed(GameSettings.Action.INTERACT));
        if(preferences.on(TOGGLE_WORK)&&(targetAction==Action.PUMP||targetAction==Action.PATCH||targetAction==Action.REPAIR_HULL)){if(actionPressed)workToggle=!workToggle;actionHeld=workToggle;}
        boolean holding=toolUse.accepts(actionHeld);
        bailing=false;workAmount=0;
        if(targetAction==Action.RADIO&&toolInteract&&!actionBlocked&&pressed(GameSettings.Action.INTERACT)) {
            session.turnOnRadio(playerX,playerZ);
            return false;
        }
        if(pressed(GameSettings.Action.REEL)) {session.cancelFishing();fishingInput.blockUntilRelease();return false;}
        if(equippedTool==Tool.ROD) {
            FishingState state=session.fishing().state();
            if(state==FishingState.NONE&&fishingButtons.pressed()) {
                if(targetAction==Action.FISH)session.beginCast(playerX,playerZ,underShade());
                else castKick=1;
            }
            else if(state==FishingState.CHARGING&&fishingButtons.released()) {
                world.worldViewDirection(camera,direction);
                if(session.releaseCast(direction.x,direction.y,direction.z,world.clearCastAim(camera))) {
                    audio.play("cast-reel");
                }
                castKick=1;
            } else if(state==FishingState.HOOKED&&!actionBlocked) handleFishingChallenge();
            session.setFishingHeld(fishingButtons.held()&&session.fishing().state()==FishingState.HOOKED);
            return false;
        }
        boolean swing = holding && actionPressed;
        if (swing) {
            if (equippedTool==Tool.SPEAR) {
                spearKick=1;
                if (targetAction==Action.SPEAR)session.spearShark(targetShark,playerX,playerZ);
                else if(targetAction==Action.SHOO_BIRD)session.shooBird(targetBird,playerX,playerZ);
            } else swingKick=1;
        }
        if (holding&&equippedTool==Tool.HAMMER&&targetAction==Action.PATCH) {
            workAmount=1;session.patchLeak(targetLeak,dt);
        } else if(holding&&equippedTool==Tool.HAMMER&&targetAction==Action.REPAIR_HULL) {
            if(session.repairHull(dt,playerX,playerZ))workAmount=1;
        } else if (holding&&equippedTool==Tool.BUCKET&&targetAction==Action.PUMP) {
            float waterBefore=session.flood();
            session.bailOverRail(dt,playerX,playerZ,yaw);
            bailing=session.flood()<waterBefore;
            if(FACE_WATER.equals(notice))noticeTime=0; // facing out now: the inward hint has done its job
        } else if (holding&&equippedTool==Tool.BUCKET&&atBailingPoint()&&session.flood()>0) {
            hint(FACE_WATER); // facing back into the bangka: no water moves
        }
        return false;
    }
    private void handleFishingChallenge() {
        FishingChallenge.View challenge=session.fishing().challenge();
        FishingChallenge.Control control=switch(challenge.mode()) {
            case SINGLE_TAP -> Gdx.input.isKeyJustPressed(Input.Keys.SPACE)?FishingChallenge.Control.SPACE:null;
            case MASH -> Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)?FishingChallenge.Control.USE:null;
            case TIMING, RHYTHM -> fishingButtons.pressed()?FishingChallenge.Control.USE:null;
            case RANDOM_KEY -> FishingChallenge.REACTION_KEYS.stream()
                .filter(key->Gdx.input.isKeyJustPressed(reactionKeyCode(key)))
                .min(java.util.Comparator.comparing(key->key==challenge.nextInput())).orElse(null);
            case ALTERNATE -> {
                boolean left=Gdx.input.isKeyJustPressed(Input.Keys.A),right=Gdx.input.isKeyJustPressed(Input.Keys.D);
                if(left&&right)yield challenge.nextInput()==FishingChallenge.Control.LEFT?FishingChallenge.Control.RIGHT:FishingChallenge.Control.LEFT;
                yield left?FishingChallenge.Control.LEFT:right?FishingChallenge.Control.RIGHT:null;
            }
            default -> null;
        };
        if(control==null)return;
        boolean landed=session.pressFishingControl(control);
        if(landed||session.fishing().challenge().presses()>challenge.presses()) {
            float pitch=1f+.05f*(challenge.presses()%3-1);
            audio.play("fishing-splash",pitch);
        }
        if(landed)reelKick=1;
    }
    private void sampleFishingButtons() {
        fishingButtons=fishingInput.pollCast(!actionBlocked&&(held(GameSettings.Action.USE)
            ||session.balanceSide()==0&&held(GameSettings.Action.INTERACT)));
    }
    private void observeSession() {
        int sharkBites=session.sharkBiteCount();
        for(int bite=seenSharkBites;bite<sharkBites;bite++)audio.play("shark-crunch",.95f+.10f*(bite%2));
        seenSharkBites=sharkBites;
        if(session.catchCount()!=seenCatch)objectiveTime=5;
        if(session.catchCount()>seenCatch) {
            latestFish=session.catches().get(session.catchCount()-1);catchFlash=SceneState.CATCH_SECONDS;reelKick=1;audio.play("catch");
            world.catchOrigin(session.fishing().baitX(),session.fishing().baitZ(),direction);
            scene.catchX=direction.x;scene.catchY=direction.y;scene.catchZ=direction.z;scene.catchSerial++;
        }
        seenCatch=session.catchCount();
        if(session.catchLog().discoveries()!=seenDiscoveries) {
            seenDiscoveries=session.catchLog().discoveries();
            if(session.catchLog().latestDiscovery()!=null) {
                discoveredFish=session.catchLog().latestDiscovery();discoveryTime=5;objectiveTime=5;unreadLog=true;
            }
        }
        FishingState fs=session.fishing().state();
        if(fs==FishingState.HOOKED&&lastFishing!=FishingState.HOOKED){audio.play("bite");reelKick=1;}
        lastFishing=fs;
        if(previousPhase!=session.phase()) {
            boolean justSettled=previousPhase==GameSession.Phase.PLAYING&&session.settlement()!=null
                &&(session.phase()==GameSession.Phase.SHOP||session.phase()==GameSession.Phase.WON);
            previousPhase=session.phase();
            boolean awaitingShore=session.awaitingShoreChoice();
            if(previousPhase!=GameSession.Phase.PLAYING) {captureCursor(false);saveCheckpoint();}
            if(awaitingShore) openShoreChoice();
            else if(justSettled) {
                if(session.endlessMode())startHomecoming();
                else if(firstMorningOver())startHomecoming(true);
                else if(session.ending()!=GameSession.Ending.NONE){
                    homecoming=HomecomingView.NONE;hud.resetFocus();
                    if(session.ending()==GameSession.Ending.GOOD)prepareReturn(false,()->beginFilm(true));
                    else beginFilm(true);
                }
                else openDaySummary();
                if(smoke)smokeEvents.add("Settled day "+session.dayNumber()+" phase="+session.phase());
            } else if(previousPhase==GameSession.Phase.SHOP&&!session.endlessMode())arriveAshore();
            else homecoming=HomecomingView.NONE;
            if(previousPhase==GameSession.Phase.FAILED) {
                paused=false;help=false;credits=false;failureInputReady=false;
                if(!session.endlessMode())
                    deathDirector.start(session.failureCause(),camera,session.boatTilt());
                hud.resetFocus();audio.play("fail");
            }
        }
    }
    private void updateScene() {
        scene.day=session.endlessMode()?1:session.dayNumber();
        scene.dayProgress=session.phase()==GameSession.Phase.SHOP||session.phase()==GameSession.Phase.WON
            ?1:session.daylightProgress();
        scene.storm=session.storm();scene.flood=session.flood()/100;
        scene.rain=session.rainIntensity();scene.rodLevel=session.rod().level();
        scene.leakDanger=0;scene.sharkDanger=0;
        scene.heat=session.heat()/100;scene.boatTilt=session.boatTilt();scene.balanceSide=session.balanceSide();
        if (scene.balanceSide==0) scene.counterbalanceLean = 0;
        scene.waveAge=session.waveElapsed();scene.wavePortMask=session.wavePortMask();scene.waveCrestCount=session.waveCrestCount();
        scene.waveImpact=session.waveStrength();scene.waveImpactSide=session.waveImpactSide();
        var strike=session.sharkStrike();
        if (strike!=null && strike!=previousSharkStrike) {
            scene.sharkStrikes.add(new SceneState.SharkStrikeVisual(strike.x(),strike.z(),visualTime,strike.repelled()));
        }
        previousSharkStrike=strike;
        scene.sharkStrikes.removeIf(hit -> hit.expired(visualTime));
        scene.bailing=bailing&&!paused&&!help&&!credits;
        if(!scene.bailing)scene.bailAft=-MathUtils.cosDeg(yaw)>0; // kept for a whole held stroke
        scene.heatwave=false;
        scene.leaks.clear();scene.sharks.clear();
        scene.birds=session.birds();
        birdPhases.keySet().removeIf(id->scene.birds.stream().noneMatch(bird->bird.id()==id));
        boolean call=false, flap=false;
        for(var bird:scene.birds) {
            var previous=birdPhases.put(bird.id(),bird.phase());
            if(previous==null&&bird.phase()==BirdHazard.Phase.CIRCLING)call=true;
            if(previous!=bird.phase()&&bird.phase()!=BirdHazard.Phase.CIRCLING)flap=true;
        }
        if(call) {audio.play("bird-call");audio.play("bird-flap",.92f);}
        else if(flap)audio.play("bird-flap");
        scene.playerX=playerX;scene.playerZ=playerZ;
        scene.radioHatch=session.radioHatchAvailable();
        scene.fish=session.fish();
        scene.catchFish=session.catches().stream().map(Fish::species)
            .filter(s->Fish.Species.active().contains(s)||s==Fish.Species.UNIDENTIFIED).limit(12).toList();
        for(HazardView hazard:session.hazards()) {
            if(hazard.type()==Hazard.Type.SHARK) {
                scene.sharks.add(new SceneState.SharkVisual(hazard.x(),hazard.z(),hazard.progress(),hazard.timeRemaining()));
                scene.sharkDanger=Math.max(scene.sharkDanger,hazard.severity());
            }
            if(hazard.type()==Hazard.Type.LEAK) {
                scene.leaks.add(new SceneState.LeakVisual(hazard.x(),hazard.z(),hazard.severity()));
                scene.leakDanger=Math.max(scene.leakDanger,hazard.severity());
            }
            if(hazard.type()==Hazard.Type.HEATWAVE)scene.heatwave=true;
        }
        FishingView fishing=session.fishing();
        scene.fishOnLine=fishing.state()==FishingState.HOOKED;
        scene.hookedFishId=scene.fishOnLine?fishing.fishId():-1;
        scene.fightSeconds=fishing.fightSeconds();scene.reelDistance=fishing.distance();
        scene.charging=fishing.state()==FishingState.CHARGING;
        scene.castCharge=fishing.charge();
        scene.reeling=scene.fishOnLine&&fishingButtons!=null&&fishingButtons.held();
        scene.repairProgress=interactionProgress;
        scene.baitX=fishing.baitX();scene.baitZ=fishing.baitZ();scene.castFlight=fishing.castProgress();
        scene.fishing=fishing.state()!=FishingState.NONE&&!scene.charging;
        scene.bite=fishing.state()==FishingState.BITE;scene.lineTension=fishing.tension();
    }

    private void updateWeather(float dt) {
        if(session.phase()!=GameSession.Phase.PLAYING) {
            scene.lightning=0;
            return;
        }
        boolean thunder=weatherTransition.update(dt,session.storm(),session.rainIntensity(),session.typhoonRain());
        scene.storm=weatherTransition.storm();
        scene.rain=weatherTransition.rain();
        int thunderCycle;
        if(!session.endlessMode()&&session.dayNumber()==5) {
            thunderCycle=session.dayFiveLightningStrike();
            scene.lightning=thunderCycle==0?1:thunderCycle>0?.8f:0;
            if(!session.lightningEligible())lastThunderCycle=-1;
        } else {
            float cycle=visualTime%19.0f;
            boolean lightning=session.typhoonRain()&&session.lightningEligible();
            scene.lightning=lightning&&cycle<.13f?1:lightning&&cycle>.25f&&cycle<.3f?.65f:0;
            thunderCycle=(int)(visualTime/19f);
        }
        if(thunder) {
            audio.play("thunder");
            lastThunderCycle=thunderCycle;
        }
        if(weatherTransition.flash()>0f)scene.lightning=Math.max(scene.lightning,weatherTransition.flash());
        else if(scene.lightning>0&&lastThunderCycle!=thunderCycle&&dt>0f) {
            audio.play("thunder");
            lastThunderCycle=thunderCycle;
        }
    }

    private void requestExit() {
        confirmExit=true;
        hud.resetFocus();
    }

    private void drawTitle() {
        if(confirmExit) {drawExitPrompt();return;}
        if(chooseStage) {drawStagePicker();return;}
        if(chooseDay) {drawDayPicker();return;}
        if(chooseEndless) {
            var selection=endlessMenu.drawDifficulty(hud,!developerFocus(),bestRuns(),LocalDate.now());
            if(selection.start())startEndless(selection.difficulty(),selection.todaysSea());
            else if(selection.back()){chooseEndless=false;hud.resetFocus();}
            hud.menuStyle(false);
            return;
        }
        // Unified left composition rail leaving the right ~65% open bay.
        hud.horizontalGradient(0,0,500,720,SLATE_DARK,.88f,.58f);
        hud.horizontalGradient(500,0,340,720,SLATE_DARK,.58f,0f);
        hud.verticalGradient(hud.left(),hud.bottom(),hud.worldWidth(),94,SLATE_DARK,.74f,0f);

        hud.menuStyle(true);
        hud.logo(66,576,340,.55f);
        hud.text("body","A coastal fishing story",70,564,15.5f,SAND);
        hud.horizontalGradient(68,536,248,1.5f,GOLD,.74f,0f);

        if(confirmNew) {
            hud.wrap("Begin again? This replaces your current voyage.",70,492,380,18.5f,PAPER);
            if(hud.navItem("Start a new voyage","Replace current progress",68,402,360,52,true,false))newGame();
            if(hud.navItem("Keep my current voyage","",68,348,360,42,true,false))confirmNew=false;
        } else if(hasSave) {
            String phaseText=session.phase()==GameSession.Phase.SHOP?"Ashore":session.phase()==GameSession.Phase.PLAYING?"At sea":"Morning";
            if(hud.navItem("Continue","Day "+session.dayNumber()+" / "+phaseText,68,466,356,50,true,false)) {
                title=false;paused=false;previousPhase=session.phase();resetPlayer();seenCatch=session.catchCount();
                if(session.phase()==GameSession.Phase.SHOP)arriveAshore();else captureCursor(isPlaying());
            }
            if(hud.navItem("New Game","",68,422,356,38,true,false))confirmNew=true;
            if(hud.navItem("Start on a day","Any of the five days",68,368,356,48,true,false)){chooseDay=true;hud.resetFocus();}
            if(hud.navItem("Endless","Fish, upgrade, and survive",68,314,356,48,true,false)){chooseEndless=true;hud.resetFocus();}
            if(hud.navItem("Practice a day","",68,274,356,36,true,false))chooseStage=true;
            if(hud.navItem("Carlo's notebook","",68,236,356,36,true,false))openCatchLog();
            hud.horizontalGradient(90,224,196,1f,PAPER,.32f,0f);
            if(hud.navItem("Settings","",68,180,320,34,true,true))openSettings();
            if(hud.navItem("Credits","",68,144,320,34,true,true))credits=true;
            if(hud.navItem("Quit","",68,108,320,34,true,true))requestExit();
        } else {
            if(hud.navItem("Begin voyage","Five days on Sogod Bay",68,458,356,52,true,false))newGame();
            if(hud.navItem("Start on a day","Any of the five days",68,400,356,48,true,false)){chooseDay=true;hud.resetFocus();}
            if(hud.navItem("Endless","Fish, upgrade, and survive",68,342,356,48,true,false)){chooseEndless=true;hud.resetFocus();}
            if(hud.navItem("Practice a day","Separate from your voyage",68,284,356,48,true,false))chooseStage=true;
            hud.horizontalGradient(90,268,196,1f,PAPER,.32f,0f);
            if(hud.navItem("Settings","",68,222,320,36,true,true))openSettings();
            if(hud.navItem("Credits","",68,184,320,36,true,true))credits=true;
            if(hud.navItem("Quit","",68,146,320,36,true,true))requestExit();
        }

        // Docked bottom bar: keycap legend left, Barangay Trintsera + shortcuts right
        hud.menuStyle(false);
        float lx=36f;
        float kwW=hud.keycap("W",lx,13,21,false,false,1f);
        lx+=kwW+4f;
        lx+=hud.keyLegendItem("S","Navigate",lx,13,1f);
        hud.keyLegendItem("Enter","Select",lx,13,1f);
        hud.textRight("ui","Barangay Trintsera   |   "+key(GameSettings.Action.FULLSCREEN)+" Fullscreen   "+key(GameSettings.Action.HELP)+" Settings",1244,29,13f,MUTED);
    }
    private void drawExitPrompt() {
        hud.ledgerDialog(340,200,600,320,"Exit Mariana?","Barangay Trintsera");
        hud.wrap("body","Return to your desktop. Your latest checkpoint stays saved.",384,412,512,17f,PAPER_INK);
        if(hud.tealButton("Keep playing","Esc",384,302,244,44,true)) {
            confirmExit=false;hud.resetFocus();
        }
        hud.paperMode(false);
        if(hud.chromeButton("Exit game","",776,208,144,32,true,false))Gdx.app.exit();
    }
    private void drawStagePicker() {
        hud.ledgerDialog(210,44,860,632,"Practice a day","Stock tools / Separate from voyage");
        hud.wrap("body","Learn the weather with stock tools. Your saved voyage stays separate.",254,586,772,15.5f,PAPER_SOFT);
        for(int day=1;day<=5;day++) {
            DayConfig config=DayConfig.forDay(day);
            float y=480-(day-1)*72;
            if(hud.paperSelectRow("Day "+day+" / "+config.name(),254,y,772,62,false,true))startPractice(day);
            hud.text("bold","Day "+day+" / "+config.name(),278,y+44,17.5f,PAPER_INK);
            hud.text("ui","Family provision: "+Fish.weightLabel(Household.tableGrams(day))+(day==5?"   |   Typhoon":""),278,y+21,13.5f,PAPER_SOFT);
            hud.textRight("uibold","Sail",1004,y+37,14f,PAPER_TEAL);
        }
        hud.paperMode(false);
        if(hud.chromeButton("Back to the harbor","Esc",232,52,216,32,true,false))chooseStage=false;
    }
    /** Day select: start the story on any Day; earlier days count as a fair run. One save, so ask before replacing it. */
    private void drawDayPicker() {
        if(confirmDay>0) {
            hud.ledgerDialog(260,156,760,408,"Start Day "+confirmDay+"?","Replace saved voyage");
            hud.wrap("body","This replaces your current voyage on Day "+session.dayNumber()+" of 5. There is only one saved voyage.",306,456,668,17f,PAPER_INK);
            if(hud.tealButton("Start Day "+confirmDay,"Enter",306,322,314,46,true))startStoryDay(confirmDay);
            hud.paperMode(false);
            if(hud.chromeButton("Keep my current voyage","Esc",750,164,248,32,true,false)){confirmDay=0;hud.resetFocus();}
            return;
        }
        hud.ledgerDialog(210,44,860,632,"Start on a day","Any of the five days");
        hud.wrap("body","Every day is open. Earlier days count as a fair run: the family fed, the catch sold, upgrades bought.",254,586,772,15.5f,PAPER_SOFT);
        for(int day=1;day<=5;day++) {
            DayConfig config=DayConfig.forDay(day);
            float y=480-(day-1)*72;
            if(hud.paperSelectRow("Day "+day+" / "+config.name(),254,y,772,62,false,true)) {
                if(hasSave){confirmDay=day;hud.resetFocus();}else startStoryDay(day);
            }
            hud.text("bold","Day "+day+" / "+config.name(),278,y+44,17.5f,PAPER_INK);
            hud.text("ui",day==1?"From the very beginning":"Begins with the morning at home",278,y+21,13.5f,PAPER_SOFT);
            hud.textRight("uibold","Start",1004,y+37,14f,PAPER_TEAL);
        }
        hud.paperMode(false);
        if(hud.chromeButton("Back to the harbor","Esc",232,52,216,32,true,false)){chooseDay=false;hud.resetFocus();}
    }
    private void startPractice(int day) {
        campaignSession=session;session=new GameSession(agentMode?DebugController.SEED:System.nanoTime());session.startPracticeDay(day);
        title=false;paused=false;help=false;chooseStage=false;confirmNew=false;previousPhase=null;
        resetPlayer();captureCursor(false);
    }
    private void startEndless(EndlessDifficulty difficulty,boolean todaysSea) {
        campaignSession=session;
        session=todaysSea?GameSession.startTodaysSea(LocalDate.now(),difficulty)
            :GameSession.startEndless(agentMode?DebugController.SEED:System.nanoTime(),difficulty);
        runRecorded=false;runPlace=0;
        title=false;paused=false;help=false;chooseEndless=false;homecoming=HomecomingView.NONE;
        previousPhase=session.phase();
        intro=0;bars=0;
        beginEndlessDayCard();
    }
    private boolean endlessDayCardActive() {
        return endlessDayCardRemaining>0f&&!title&&session!=null&&session.endlessMode()&&isPlaying();
    }
    private void beginEndlessDayCard() {
        resetPlayer();hud.resetFocus();captureCursor(true);
        endlessDayCardRemaining=ENDLESS_DAY_CARD_SECONDS;
    }
    private void drawEndlessDayCard() {
        float fadeIn=ramp(ENDLESS_DAY_CARD_SECONDS-endlessDayCardRemaining,0,ENDLESS_DAY_CARD_FADE);
        float fadeOut=ramp(endlessDayCardRemaining,0,ENDLESS_DAY_CARD_FADE);
        hud.centered("display","Day "+session.dayNumber(),640,393,76,fade(PAPER,Math.min(fadeIn,fadeOut)));
    }
    private void endEndlessRun() {
        if(!session.endEndlessRun())return;
        endlessDayCardRemaining=0;
        if(settingsEdit.trial())revertSettings();
        homecoming=HomecomingView.NONE;fadeAction=null;ashoreReveal=0;
        paused=false;help=false;credits=false;catchLogOpen=false;spawnMenu=false;
        if(console!=null&&console.open())console.open(false);
        freeCamera.enabled(false,camera.position,camera.direction);
        endlessRecapInputReady=false;
        hud.resetFocus();captureCursor(false);
    }
    boolean windowCloseRequested() {
        if(title||session==null||!session.endlessMode())return true;
        if(session.phase()==GameSession.Phase.ENDED||session.phase()==GameSession.Phase.FAILED&&failureInputReady)return true;
        endEndlessRun();
        return false;
    }
    private void returnToTitle() {
        if(debug&&!agentMode&&(session==null||!session.endlessMode())) {debugController.reset(debugController.scenario());resetDebugScenario();return;}
        if(session!=null&&(session.practiceMode()||session.endlessMode())) {session=campaignSession;campaignSession=null;}
        else if(session!=null) {
            if(!saveCheckpoint())return;
            try {session=GameSession.load(savePath);}catch(Exception e) {notifyPlayer("Could not reload the dawn checkpoint.");}
        }
        title=true;paused=false;chooseStage=false;chooseEndless=false;chooseDay=false;confirmDay=0;homecoming=HomecomingView.NONE;hud.resetFocus();captureCursor(false);
    }
    private void newGame() {startStoryDay(1);}
    /** The one way a story starts: Begin and New voyage (Day 1), the title Day select and the agent's goto morning. */
    private void startStoryDay(int day) {
        session=GameSession.startStory(agentMode?DebugController.SEED:System.nanoTime(),day);
        title=false;paused=false;help=false;credits=false;hasSave=true;confirmNew=false;chooseDay=false;confirmDay=0;chooseStage=false;chooseEndless=false;
        homecoming=HomecomingView.NONE;firstMorningCard=0;seenCatch=0;lastFishing=FishingState.NONE;previousPhase=null;resetPlayer();saveCheckpoint(); // replaces the one story save
    }
    private void resetPlayer() {screenFlood.reset();deathDirector.reset();failureInputReady=false;weatherTransition.reset();confirmExit=false;catchLogOpen=false;unreadLog=false;discoveryTime=0;seenDiscoveries=session==null?0:session.catchLog().discoveries();toolHudTime=5;objectiveTime=5;scene.counterbalanceLean=0;spawnMenu=false;swingKick=0;previousSharkStrike=null;seenSharkBites=session==null?0:session.sharkBiteCount();scene.sharkStrikes.clear();equippedTool=Tool.ROD;scrollSteps=0;bailing=false;spearKick=0;workAmount=0;playerX=BoatDeck.SPAWN_X;playerZ=BoatDeck.SPAWN_Z;yaw=0;pitch=-8;walkTime=0;jumpHeight=0;jumpSpeed=0;castKick=0;reelKick=0;workAmount=0;latestFish=null;seenCatch=0;catchFlash=0;lastFishing=FishingState.NONE;targetAction=Action.NONE;}
    /** Every morning opens on Day 1's black card: the day's name and story, no forecast. */
    private void drawMorningCard() {
        if(firstMorning()){drawFirstMorning();return;}
        float t=firstMorningCard;
        hud.fill(Color.BLACK,1);
        hud.centered("display",session.day().name(),640,476,44,fade(PAPER,ramp(t,.6f,1.4f)));
        hud.centered("body",(session.practiceMode()?"Practice / ":"")+"Day "+session.dayNumber()+" of 5",640,420,18,fade(MUTED,ramp(t,1.6f,1.2f)));
        hud.centeredWrap("body",session.day().story(),640,372,760,18,fade(MUTED,ramp(t,2.4f,1.4f)));
        // Practice skips the house: one labelled button, also what tools/agent.py clicks.
        if(session.practiceMode()){if(hud.button("Step onto the deck","Begin Day "+session.dayNumber(),440,96,400,62,true,true))beginDay();return;}
        if(t<4.2f)return;
        float pulse=.62f+.38f*MathUtils.sin(visualTime*2.1f);
        hud.centered("body",session.practiceMode()?"Click to begin":"Click to wake up",640,124,15,fade(MUTED,ramp(t,4.2f,1.2f)*pulse));
        if(Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)||enterPressed()||Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) {
            if(session.practiceMode())beginDay();else wakeUp();
        }
    }
    private void beginDay() {
        session.startDay();enterSea();
    }
    private void enterSea() {
        resetPlayer();paused=false;homecoming=HomecomingView.NONE;captureCursor(true);if(firstMorning())intro=1;
        saveCheckpoint(); // the Morning is played: a reload from here starts back on the boat at dawn
    }
    /** The Morning card, the house and the walk to the bangka, on a Story day. */
    private boolean morningSkippable() {
        return !title&&session!=null&&session.phase()==GameSession.Phase.STORY&&!session.practiceMode()&&!session.endlessMode()
            &&!loading.active()&&!timeSkip.active()&&homecoming!=HomecomingView.CINEMATIC;
    }
    /** Skip: the Morning's required Tasks count as done and Carlo fades straight to the bangka at sea. */
    private void skipMorning() {
        if(!morningSkippable())return;
        paused=false;fadeAction=null;wakeTime=0;sleepAsked=false;
        captureCursor(false);
        fadeTo(()->{if(session.skipMorning())enterSea();});
    }
    /** The campaign's Day 1, played as the child. Practice stages and debug scenarios stay as before. */
    private boolean firstMorning() {return session!=null&&session.dayNumber()==1&&!session.practiceMode()&&!session.endlessMode();}
    private float eyeY() {return firstMorning()?BoatDeck.CHILD_EYE_Y:BoatDeck.EYE_Y;}
    private boolean firstMorningOver() {
        return !smoke&&firstMorning()&&session.phase()==GameSession.Phase.SHOP;
    }
    private void arriveAshore() {
        session.reachShore();
        if(session.ashore()!=null&&session.ashore().filming()) {
            beginAshoreFilm(false);
            ashoreReveal=0;
            bars=0;
            hud.resetFocus();
        } else if(session.ashore()!=null&&session.ashore().dayOneFinished())finishAshoreFilm();
        else enterVillage();
    }
    private void finishAshoreFilm() {
        if(firstMorning()) {
            timeSkip.start();
            homecoming=HomecomingView.NONE;
        } else standUpFromScene();
    }

    private void beginFilm(boolean interpolateOpening) {
        filmTime=0;
        blendFilmOpening=interpolateOpening;
        if(interpolateOpening) {
            filmOrigin.position.set(camera.position);
            filmOrigin.direction.set(camera.direction);
            filmOrigin.fieldOfView=camera.fieldOfView;
        }
        captureCursor(false);
    }

    private void beginAshoreFilm(boolean interpolateOpening) {
        beginFilm(interpolateOpening);
        homecoming=HomecomingView.ASHORE_FILM;
    }

    private void beginMorningFilm() {
        shoreCamera();
        beginAshoreFilm(true);
        jumpHeight=jumpSpeed=0;
        frameMorning();
    }

    private static float viewYaw(Vector3 direction) {
        return MathUtils.atan2(direction.x,-direction.z)*MathUtils.radiansToDegrees;
    }

    private static float viewPitch(Vector3 direction) {
        return MathUtils.atan2(direction.y,(float)Math.hypot(direction.x,direction.z))*MathUtils.radiansToDegrees;
    }

    private static void blendDirection(Vector3 from,Vector3 to,float t) {
        float angle=MathUtils.lerpAngleDeg(viewYaw(from),viewYaw(to),t);
        float tilt=MathUtils.lerp(viewPitch(from),viewPitch(to),t);
        from.set(MathUtils.sinDeg(angle)*MathUtils.cosDeg(tilt),MathUtils.sinDeg(tilt),
            -MathUtils.cosDeg(angle)*MathUtils.cosDeg(tilt));
    }

    private void blendOpeningView(boolean aboard) {
        float remaining=1-ease(filmTime/SETTLE);
        // Carry the boat-local gameplay pose onto the bangka's film path.
        filmVector.set(filmOrigin.position);
        if(aboard)filmVector.rotate(Vector3.Y,scene.boatYaw).add(scene.boatX,BoatDeck.DRAFT,scene.boatZ);
        camera.position.lerp(filmVector,remaining);
        camera.fieldOfView=MathUtils.lerp(camera.fieldOfView,filmOrigin.fieldOfView,remaining);
        filmVector.set(filmOrigin.direction);
        if(aboard)filmVector.rotate(Vector3.Y,scene.boatYaw);
        blendDirection(camera.direction,filmVector,remaining);
        camera.update();
    }

    private static float ease(float t) {
        t=MathUtils.clamp(t,0,1);
        return t*t*(3-2*t);
    }

    private float letterboxTarget() {
        if(homecoming==HomecomingView.CINEMATIC||endingCutscene())return 70;
        if(homecoming==HomecomingView.APPROACH||homecoming==HomecomingView.ASHORE_FILM
            &&(session.morning()==null||session.morning().cutsceneActive()))return 56;
        return 0;
    }

    private void advanceLetterbox(float dt) {
        float target=title||session==null?0:letterboxTarget();
        float step=70*dt/SETTLE;
        letterboxHeight+=MathUtils.clamp(target-letterboxHeight,-step,step);
    }

    private void advanceMorning(float dt) {
        var morning=session.morning();
        if(ashoreReveal>0||fadeAction!=null)return;
        session.houseDoors().update(dt,AshoreDirector.houseX(villagePosition),AshoreDirector.houseZ(villagePosition));
        if(wakeTime>0) {
            wakeTime=Math.max(0,wakeTime-dt);
            if(wakeTime==0&&morning.cutsceneActive())frameMorning();
            return;
        }
        morning.advance(dt);
        if(morning.cutsceneActive())return;
        actionBlocked=true;
        if(morning.readyForSea())fadeTo(this::beginDay);
        else {
            homecoming=HomecomingView.VILLAGE;
            captureCursor(true);
        }
    }

    private void frameMorning() {
        var morning=session.morning();
        float stand=firstMorning()?EyeHeight.CHILD_STANDING:EyeHeight.ADULT_STANDING;
        float eye=HousePlan.SLAB+stand+jumpHeight;
        float outdoorEye=AshoreDirector.outdoorFloor(villagePosition)+stand+jumpHeight;
        switch(morning.scene()) {
            case "morning-wake" -> aimMorning(NpcStaging.WAKE_AUGUSTIN_X,1.60f,NpcStaging.WAKE_AUGUSTIN_Z,eye,true);
            case "breakfast" -> {
                if (morning.day() == 1)
                    aimMorning(NpcStaging.MORNING_MARIA_X,1.28f,NpcStaging.MORNING_MARIA_Z,eye,true);
                else
                    aimMorning(HousePlan.Fixture.CHAIR_BACK.x,1.29f,HousePlan.Fixture.CHAIR_BACK.z,eye,true);
            }
            case "vincent" -> {
                if(morning.day()==1)
                    aimMorning(NpcStaging.MORNING_VINCENT_X,.64f,NpcStaging.MORNING_VINCENT_Z,eye,true);
                else
                    // Vincent stands on the slab; his eyes are 1.58 m above it. Meet them.
                    aimMorning(NpcStaging.EARLY_VINCENT_X,HousePlan.SLAB+1.58f,NpcStaging.EARLY_VINCENT_Z,eye,true);
            }
            case "morning-shore" -> {
                var mark=MorningDirector.AUGUSTIN_AT_SHORE;
                aimMorning(mark.x(),VillageLayout.ground(mark.x(),mark.z())+1.54f,mark.z(),outdoorEye,false);
            }
            case "morning-launch" -> aimMorning(VillageLayout.MOORING.x(),
                VillageLayout.ground(VillageLayout.LANDING.x(),VillageLayout.LANDING.z())+.2f,VillageLayout.MOORING.z(),outdoorEye,false);
            default -> {
                // The banner is laid out on the dining table.
                var focus=morning.focus();
                if(focus!=null)aimMorning(focus.x(),HousePlan.TABLE_TOP,focus.z(),eye,true);
            }
        }
    }

    private void aimMorning(float x,float y,float z,float eye,boolean indoors) {
        float dx=x-(indoors?AshoreDirector.houseX(villagePosition):villagePosition.x());
        float dz=z-(indoors?AshoreDirector.houseZ(villagePosition):villagePosition.z());
        yaw=MathUtils.atan2(dx,-dz)*MathUtils.radiansToDegrees-(indoors?90:0);
        pitch=MathUtils.clamp(MathUtils.atan2(y-eye,(float)Math.hypot(dx,dz))*MathUtils.radiansToDegrees,-75,72);
    }

    /** After the boat-home film, at full black: step ashore, or back to the end screen. */
    private void landAfterFilm() {
        if(session.endlessMode()) {homecoming=HomecomingView.SHOP;hud.resetFocus();}
        else if(session.phase()==GameSession.Phase.SHOP)arriveAshore();
        else {homecoming=HomecomingView.NONE;hud.resetFocus();}
    }
    /** The loading screen is the reveal after the ride home, so no extra fade from black. */
    private void landBehindLoadingScreen() {
        landAfterFilm();
        ashoreReveal=0;
    }
    private boolean storyVillage() {
        return session.ashore()!=null&&session.ashore().village();
    }
    private void updateStory(float dt) {
        if(paused||help||credits||revealReturn!=null)return;
        advanceLetterbox(dt);
        boolean opening=filmTime<SETTLE;
        filmTime=Math.min(SETTLE,filmTime+dt);
        if(session.endlessMode())return;
        // Left click skips a spoken line: Morning and Ashore cutscenes, Monologues on foot and the Day 5 radio report.
        // At sea left click casts and reels, so lines there keep their pace.
        boolean skipLine=!opening&&!loading.active()&&scriptRunner==null&&!developerFocus()&&!freeCamera.enabled()
            &&Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        if(endingCutscene()) {
            EndingDirector ending=session.endingDirector();
            if(skipLine)ending.skipLine();
            if(!opening)ending.advance(dt);
            if(ending.beat()==EndingDirector.Beat.END&&session.ending()==GameSession.Ending.GOOD) {
                if(debug&&!agentMode){title=true;hud.resetFocus();}
                else returnToTitle();
            }
            return;
        }
        String shoreScene=session.ashore()==null?"":session.story().sceneId();
        if(homecoming==HomecomingView.ASHORE_FILM&&session.morning()!=null) {
            if(skipLine&&ashoreReveal==0&&fadeAction==null&&wakeTime==0&&session.morning().skipLine())actionBlocked=true;
            if(!opening)advanceMorning(dt);
        } else if(homecoming==HomecomingView.ASHORE_FILM) {
            if(skipLine&&ashoreReveal==0&&session.ashore().skipLine())actionBlocked=true;
            if(!opening&&ashoreReveal==0)session.ashore().advance(dt);
            if(!session.ashore().filming())finishAshoreFilm();
        } else if(!isPlaying()) {
            if(skipLine&&walkingAshore()&&!artifactInspection.active()&&!villageModalOpened&&fadeAction==null&&session.story().skipMonologueLine())actionBlocked=true;
            session.story().update(dt);
            // Maria's chores and the village routines move only while Carlo walks.
            if(session.morning()!=null)session.morning().tend(dt);
            else if(session.ashore()!=null)session.ashore().tend(dt);
        }
        if(!shoreScene.isEmpty()&&!shoreScene.equals(session.story().sceneId()))saveCheckpoint();
        boolean card=session.phase()==GameSession.Phase.STORY&&homecoming==HomecomingView.NONE&&!timeSkip.active();
        if(card) {
            float before=firstMorningCard;firstMorningCard+=dt;
            if(before==0&&firstMorning())world.warmAugustin(); // the card is still black: hide the model load here
            if(firstMorning()&&before<openingAt()&&firstMorningCard>=openingAt())augustin.say("opening");
        } else firstMorningCard=0;
        intro=isPlaying()?Math.max(0,intro-dt/7f):0;
        if(timeSkip.active()) {
            if(!cursorCaptured)captureCursor(true);
            // The save moves to the next morning while the screen is black, before the card can be interrupted.
            if(timeSkip.advance(dt))nextDay();
            if(!timeSkip.active()){captureCursor(false);hud.resetFocus();}
        }
        boolean film=isPlaying()&&intro>0;
        bars+=((film?1:0)-bars)*Math.min(1,dt*2.2f);
        if(isPlaying()&&firstMorning())watchAugustin(dt);
        augustin.update(dt,session);
        if(firstMorning())augustinRoutine.update(dt,session,augustin,playerX,playerZ);
    }
    /** Looking straight at Papa's face for a while makes him wink. */
    private void watchAugustin(float dt) {
        float dx=augustinRoutine.x()-playerX,dy=BoatDeck.FLOOR_Y+augustinRoutine.eyeHeight()-eyeY(),dz=augustinRoutine.z()-playerZ;
        float d=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
        float cos=(MathUtils.sinDeg(yaw)*MathUtils.cosDeg(pitch)*dx+MathUtils.sinDeg(pitch)*dy-MathUtils.cosDeg(yaw)*MathUtils.cosDeg(pitch)*dz)/d;
        watchingAugustin=cos>MathUtils.cosDeg(7)?watchingAugustin+dt:0;
        if(watchingAugustin>2.5f){watchingAugustin=0;augustin.noticed();}
    }
    private float openingAt() {return 2.4f+augustin.lines("card").size()*1.2f+.6f;}
    private static float ramp(float t,float start,float duration) {
        float x=MathUtils.clamp((t-start)/duration,0,1);return x*x*(3-2*x);
    }
    /** Black title card before Day 1: the title, place lines, Dad's voice in the dark, then the prompt. */
    private void drawFirstMorning() {
        float t=firstMorningCard;
        hud.fill(Color.BLACK,1);
        hud.centered("display",augustin.text("card.title",session.day().name()),640,476,44,fade(PAPER,ramp(t,.8f,1.6f)));
        List<String> lines=augustin.lines("card");
        for(int i=0;i<lines.size();i++)hud.centered("body",lines.get(i),640,410-i*30,18,fade(MUTED,ramp(t,2.4f+i*1.2f,1.4f)));
        float promptAt=openingAt()+3f;
        if(t<promptAt)return;
        float pulse=.62f+.38f*MathUtils.sin(visualTime*2.1f);
        hud.centered("body",augustin.text("card.prompt","Click to begin"),640,124,15,fade(MUTED,ramp(t,promptAt,1.2f)*pulse));
        if(Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)||enterPressed()||Gdx.input.isKeyJustPressed(Input.Keys.SPACE))wakeUp();
    }
    /** Film layer over Day 1: letterbox, fades, the years-later card and Dad's subtitle on top. */
    private void drawCinema() {
        if(session.endlessMode())return;
        if(56*bars>Math.max(.5f,letterboxHeight))hud.letterbox(56*bars);
        float black=Math.max(timeSkip.black(),ramp(intro,.45f,.55f));
        if(black>0)hud.fill(Color.BLACK,black);
        float later=timeSkip.text();
        if(later>0) {
            List<String> lines=augustin.lines("later");
            if(lines.isEmpty())lines=List.of("Years later");
            hud.centered("display",lines.get(0),640,392,36,fade(PAPER,later));
            for(int i=1;i<lines.size();i++)hud.centered("body",lines.get(i),640,340-(i-1)*28,17,fade(MUTED,later));
        }
        String line=cinemaLine();
        if(line.isEmpty())return;
        StoryRunner story=session.story();
        boolean monologue=cinemaMonologue();
        float a=monologue?1f:augustin.alpha();
        drawDialogue(cinemaSpeaker(),line,monologue?story.typing():augustin.typing(),monologue?story.lineAge():augustin.lineAge(),a);
    }
    private boolean cinemaMonologue() {
        return isPlaying()&&session.story().kind()==StoryRunner.Kind.MONOLOGUE;
    }
    private String cinemaSpeaker() {
        return cinemaMonologue()?session.story().speaker():augustin.speaker();
    }
    /** The spoken Line the film layer draws this frame: Carlo's at-sea monologue or Papa's, or empty when none is heard. */
    private String cinemaLine() {
        if(session==null||session.endlessMode())return "";
        boolean heard=isPlaying()||session.phase()==GameSession.Phase.STORY&&firstMorning()&&session.morning()==null;
        boolean monologue=cinemaMonologue();
        float a=monologue?1f:augustin.alpha();
        String line=monologue?session.story().line():augustin.line();
        return heard&&a>0&&line!=null?line:"";
    }
    /** Top of the film layer's spoken Line paper this frame, or 0 when no line is up; the deck HUD stacks above it. */
    private float seaLineTop() {
        String line=cinemaLine();
        return line.isEmpty()?0f:hud.dialogueTop(cinemaSpeaker(),line,dialogueFloor());
    }
    /** Bottom edge of the spoken Line's paper: just above a film bar, otherwise near the foot of the screen. */
    private float dialogueFloor() {
        float bar=Math.max(letterboxHeight,56*bars);
        return hud.bottom()+(bar>.5f?Math.max(GameHud.DIALOGUE_FLOOR,bar+14f):GameHud.DIALOGUE_FLOOR);
    }
    private void drawStoryLine(float age,float a) {
        StoryRunner story=session.story();
        drawDialogue(story.speaker(),story.line(),story.typing(),age,a);
    }
    /** Seconds the story line on screen has been up, from whichever director times it. */
    private float storyLineAge() {
        StoryRunner story=session.story();
        if(!story.cutsceneActive()||homecoming!=HomecomingView.ASHORE_FILM)return story.lineAge();
        return session.morning()!=null?session.morning().lineTime():session.ashore().lineTime();
    }
    private void drawDialogue(String speaker,String line,VoiceBlips.Typing typing,float age,float a) {
        int shown=typing.text().equals(line)?typeOut(typing,age):line.length();
        boolean skippable=!isPlaying()&&!artifactInspection.active()&&(walkingAshore()||homecoming==HomecomingView.ASHORE_FILM);
        lineTop=Math.max(lineTop,hud.dialogue(speaker,line,shown,dialogueFloor(),a,skippable));
    }
    /**
     * Characters of the line to show; sounds at most one voice blip for the letters typed since the last frame.
     * A jump of many letters (a click finishing the line, or frames spent hidden) stays silent.
     */
    private int typeOut(VoiceBlips.Typing typing,float age) {
        int shown=typing.shown(age);
        if(typing!=blipTyping||shown<blipShown){blipTyping=typing;blipShown=0;}
        int blip=shown-blipShown>6?-1:typing.lastBlip(blipShown,shown);
        if(blip>=0&&!paused&&!help&&!credits&&!loading.active())audio.blip(typing.sample(blip),typing.pitch(blip),blip);
        blipShown=shown;
        return shown;
    }
    private void drawPlay() {
        drawWeatherEffects();
        Color light=world.ambientLight();
        splashTint.set(Math.min(1f,light.r*1.6f+.2f),Math.min(1f,light.g*1.6f+.2f),Math.min(1f,light.b*1.6f+.2f),1f);
        hud.rainSplash(rainWetness,rainSplashTime/RAIN_SPLASH_LOOP,splashTint);
        hud.vignette(.20f+scene.storm*.22f);

        FishingView fish=session.fishing();
        boolean hooked=fish.state()==FishingState.HOOKED;
        hud.hudSkyScrim(hooked?.55f:1f);

        // Anchor 1: Top-Center Unified Horizon Instrument (Top-Right stays 100% open sky)
        String dayPrefix=session.endlessMode()?"Endless ":session.practiceMode()?"Practice ":"";
        int clockMinutes=300+(int)(session.dayProgress()*720);
        String weatherIcon=session.rainIntensity()>.1f?"weather":session.storm()>.45f?"cloud":"sun";
        hud.horizonBar(dayPrefix+"Day "+session.dayNumber(),"At sea",session.dayProgress(),weatherIcon,
            String.format("%02d:%02d",clockMinutes/60,clockMinutes%60),session.weatherLabel(),hooked?.48f:1f);

        // Anchor 2: Top-Left Slender Unboxed Objective Rail (Finish Day attaches here when goal met)
        float objectiveAlpha=(.86f+.14f*Math.min(1,objectiveTime))*(hooked?.28f:1f);
        boolean goalMet=session.finishDayShortfall().isEmpty();
        hud.objectiveRail(ObjectiveTracker.of(session,null,false),"Today's catch",26,700,objectiveAlpha,"M",goalMet);

        // Anchor 3: Bottom-Left Tight Vessel Cluster (Rocking Bangka + 8 Timber Planks + Bilge/Sun)
        boolean roughWeather=session.storm()>.45f||session.rainIntensity()>.1f;
        hud.vesselCorner(session.durability(),session.flood(),session.heat(),roughWeather,steadyCamera,visualTime,hooked?.32f:1f);

        drawEmergencyAlerts();

        // Lower-centre stack, bottom up: tool dock, the spoken Line's paper (film layer), then prompts, catch flash,
        // the cast bar and the fishing challenge, each kept clear above the paper while a line is up.
        float seaLine=seaLineTop();
        // A toast shown with a line sits just above the paper (lineTop + 10, 42 tall), so the stack starts above it.
        float clear=seaLine>0?seaLine+FishingChallengeHud.LINE_GAP+(toastTime>0?52f:0f):0f;
        // Under a tall line the fishing band's title (wash bottom + 112) can reach the reticle at 360; the fight needs
        // no aim, so the dot steps aside rather than sit on the words.
        boolean reticleCovered=hooked&&clear+112f>348f;

        // Subtle Center Reticle
        boolean aimed=targetAction==Action.FISH||targetAction==Action.SPEAR;
        if(!reticleCovered) {
            hud.circle(640,360,4.2f,INK,.72f);
            hud.circle(640,360,2.5f,aimed?TEAL:PAPER,aimed?1:.88f);
        }

        if(fish.state()==FishingState.CHARGING) {
            float castY=Math.max(248f,clear);
            hud.hudPanel(478,castY,324,52,.78f);
            hud.centered("uibold","Release to cast",640,castY+39,14.5f,PAPER);
            hud.bar(500,castY+12,280,6,fish.charge(),TEAL);
        } else if(hooked) {
            FishingChallengeHud.draw(hud,fish,preferences,seaLine);
        }
        float promptY=Math.max(GameHud.PROMPT_Y,clear);
        boolean prompted=false;
        if(fish.state()==FishingState.NONE&&!session.waveBraced()) {
            String prompt=switch(targetAction) {
                case PATCH, REPAIR_HULL -> "Hold click / Repair";
                case SHOO_BIRD -> interaction;
                case PUMP -> "Hold click / Bail";
                case SPEAR -> "LEFT CLICK / Thrust";
                case RADIO -> interaction;
                case FISH -> session.tutorialActive()?"Hold click, release to cast":"";
                default -> "";
            };
            if(!prompt.isEmpty()) {
                String label=targetAction==Action.SHOO_BIRD?prompt:
                    bindingText(preferences.on(TOGGLE_WORK)&&equippedTool!=Tool.ROD?prompt.replace("Hold ","Toggle "):prompt);
                hud.reticlePrompt("",label,1f,promptY);
                if(interactionProgress>0)hud.bar(510,promptY+GameHud.PROMPT_H+6,260,4,interactionProgress,TEAL);
                prompted=true;
            }
        }
        if(fish.state()==FishingState.NONE&&catchFlash>0&&latestFish!=null) {
            float flashY=prompted?promptY+GameHud.PROMPT_H+16:Math.max(176f,clear);
            hud.hudPanel(490,flashY,300,44,.92f);
            hud.fishIcon(518,flashY+22,12,fishColor(latestFish.species()));
            hud.text("bold",latestFish.name(),546,flashY+30,16.5f,PAPER);
        }
        // The line's paper takes the foot of the screen, so the tool dock under it fades out while a line is up.
        dockLineFade=MathUtils.clamp(dockLineFade+(seaLine>0?-1:1)*Gdx.graphics.getDeltaTime()*6f,0f,1f);
        drawHotbar((hooked?.30f:1f)*dockLineFade);
        if(discoveryTime>0&&discoveredFish!=null) {
            float alpha=Math.min(1,discoveryTime);
            float cardY=Math.max(112f,clear);
            hud.card(865,cardY,388,78,alpha*.92f);
            hud.rect(879,cardY+14,2.5f,50,GOLD,alpha*.9f);
            hud.inkIcon("book",892,cardY+26,26,PAPER,alpha);
            hud.text("uibold","New sketch in Carlo's notebook",928,cardY+60,13.5f,fade(GOLD,alpha));
            hud.text("bold",discoveredFish.displayName(),928,cardY+35,16.5f,fade(PAPER,alpha));
        }
    }

    /** Finish Day (M or the pause button): a Story day must meet its catch first; Practice and Endless never wait. */
    private void finishDay() {
        String missing=session.finishDayShortfall();
        if(!missing.isEmpty()){hint(missing);return;}
        if(session.finishDayEarly())paused=false;
    }
    private void drawHotbar(float focusAlpha) {
        float alpha=Math.max(.80f,Math.min(1f,toolHudTime))*focusAlpha;
        if(alpha<=0)return;
        String[] icons={"rod","bucket","hammer","spear"};
        String[] keys={
            key(GameSettings.Action.ROD),
            key(GameSettings.Action.BUCKET),
            key(GameSettings.Action.HAMMER),
            key(GameSettings.Action.SPEAR)
        };
        String[] names={"Fishing rod","Bailing bucket","Repair kit","Spear"};
        hud.deckToolDock(icons,keys,names,equippedTool.ordinal(),alpha);
    }
    private Color fishColor(Fish.Species species) {
        return switch(species) {case SMALL->PAPER;case MEDIUM->TEAL;case LARGE->GOLD;
            case SARDINE->SARDINE_BLUE;case ANCHOVY->ANCHOVY_SILVER;case MACKEREL->MACKEREL_BLUE;case SNAPPER->RED;
            case ROUND_SCAD->ANCHOVY_SILVER;case FLYING_FISH->TEAL;case TREVALLY->GOLD;case TUNA->MACKEREL_BLUE;case UNIDENTIFIED->PAPER;};
    }

    private void drawWeatherEffects() {
        // Effects stay behind the HUD so warnings and interaction prompts remain readable.
        hud.floodWater(screenFlood.level(),visualTime);
        if(scene.heat>.02f||scene.heatwave) {
            float amount=MathUtils.clamp(Math.max(scene.heat,scene.heatwave?.24f:0),0,1);
            float pulse=amount>.65f?.92f+.08f*MathUtils.sin(visualTime*3.2f):1;
            float width=180+amount*150,opacity=(.12f+amount*.62f)*pulse;
            hud.horizontalGradient(0,0,width,720,HEAT_RED,opacity,0);
            hud.horizontalGradient(1280-width,0,width,720,HEAT_RED,0,opacity);
        }
        if(scene.waveImpact>.01f) {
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
        if(!scene.sharks.isEmpty()) {
            float opacity=(.08f+scene.sharkDanger*.25f)*(.7f+.3f*MathUtils.sin(visualTime*4));
            hud.horizontalGradient(0,0,125,720,RED,opacity,0);
            hud.horizontalGradient(1155,0,125,720,RED,0,opacity);
        }
    }

    private void drawEmergencyAlerts() {
        final float right = 1233, rowHeight = 30;
        float top = 643;
        int side = session.balanceSide();
        if(side != 0) {
            String interact = key(GameSettings.Action.INTERACT);
            if(session.waveBraced()) {
                GameSettings.Action lean = side < 0 ? GameSettings.Action.LEFT : GameSettings.Action.RIGHT;
                String direction = side < 0 ? "left" : "right";
                hud.emergencyNotice("alert-wave","Brace "+direction+" / Hold "+key(lean),
                    "Release "+interact+" to let go",right,top);
                top -= 50;
            } else {
                hud.emergencyNotice("alert-wave","Wave / Hold "+interact+" to brace","",right,top);
                top -= rowHeight;
            }
        }
        if(session.flood() > 65) {
            hud.emergencyNotice("alert-water","Water high / Bail now","",right,top);
            top -= rowHeight;
        }
        if(session.heat() > 65) {
            String action = underShade() ? "Rest in shade" : "Get to shade";
            hud.emergencyNotice("alert-heat","Heat stress / "+action,"",right,top);
            top -= rowHeight;
        }
        if(session.durability() < 35) {
            hud.emergencyNotice("alert-hull","Hull low / Repair at bow","",right,top);
            top -= rowHeight;
        }
        long sharkCount=session.hazards().stream().filter(h->h.type()==Hazard.Type.SHARK).count();
        if(sharkCount>0) {
            hud.emergencyNotice("alert-shark",sharkCount+(sharkCount==1?" shark":" sharks"),"",right,top);
            top -= rowHeight;
        }
        if(scene.birds.stream().anyMatch(bird->bird.phase()==BirdHazard.Phase.LANDED)) {
            long birdsRemaining=scene.birds.stream().filter(bird->bird.phase()!=BirdHazard.Phase.DEPARTING).count();
            hud.emergencyNotice("alert-bird",birdsRemaining+(birdsRemaining==1?" bird remaining":" birds remaining"),"",right,top);
            top-=rowHeight;
        }
        for(HazardView hazard : session.hazards()) {
            if(hazard.type()==Hazard.Type.LEAK)
                hud.emergencyNotice("alert-leak","Leak / "+bearing(hazard.x(),hazard.z()),"",right,top);
            else continue;
            top -= rowHeight;
        }
    }
    private String bearing(float x,float z) {
        float desired=MathUtils.atan2(x-playerX,-(z-playerZ))*MathUtils.radiansToDegrees;
        float angle=MathUtils.atan2(MathUtils.sinDeg(desired-yaw),MathUtils.cosDeg(desired-yaw))*MathUtils.radiansToDegrees;
        if(Math.abs(angle)<28)return "Ahead";
        if(Math.abs(angle)>140)return "Behind";
        return angle<0?"Left":"Right";
    }
    private void openShoreChoice() {
        shoreChoice=new ShoreChoice(session);
        homecoming=HomecomingView.SUMMARY;summaryInputReady=false;summaryOpenedFrame=frame;
        hud.resetFocus();captureCursor(false);
    }
    /** Settles the shore with the choice on the report, saves the evening checkpoint and starts the tally. */
    private void confirmShoreChoice() {
        if(shoreChoice==null)return;
        shoreChoice.confirm();shoreChoice=null;
        previousPhase=session.phase(); // DAY_END to SHOP here is the settlement itself, not a new arrival ashore
        saveCheckpoint();
        openDaySummary();
    }
    private void openDaySummary() {
        daySummary.start(session.settlement());
        homecoming=HomecomingView.SUMMARY;summaryInputReady=false;summaryOpenedFrame=frame;
        hud.resetFocus();captureCursor(false);
    }
    private void advanceDaySummary(float dt) {
        if(title||homecoming!=HomecomingView.SUMMARY||shoreChoice!=null||help||paused||credits||spawnMenu||developerFocus()||freeCamera.enabled())return;
        DaySummary.Cue cue=daySummary.update(dt);
        if(cue.tick())audio.play("tally-tick",cue.pitch());
        if(cue.complete())audio.play("tally-complete");
    }
    private boolean summaryActivationHeld() {
        return Gdx.input.isKeyPressed(Input.Keys.ENTER)||Gdx.input.isKeyPressed(Input.Keys.SPACE)
            ||Gdx.input.isButtonPressed(Input.Buttons.LEFT);
    }
    private boolean summaryActivationPressed() {
        return Gdx.input.isKeyJustPressed(Input.Keys.ENTER)||Gdx.input.isKeyJustPressed(Input.Keys.SPACE)
            ||Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
    }
    private void drawDaySummary() {
        boolean ready=!loading.active()&&summaryInputReady&&frame>summaryOpenedFrame;
        if(!summaryInputReady&&frame>summaryOpenedFrame&&!summaryActivationHeld())summaryInputReady=true;
        hud.setInteractive(ready&&!developerFocus());
        if(shoreChoice!=null) {
            // Enter always settles, before the page draws, so it never also presses the focused Sell or Keep.
            if(ready&&!developerFocus()&&Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
                confirmShoreChoice();summaryInputReady=false;ready=false;hud.setInteractive(false);
            } else {
                boolean settle=daySummaryMenu.drawChoice(hud,shoreChoice,session.dayNumber(),session.practiceMode(),ready);
                if(ready&&!developerFocus()&&settle){confirmShoreChoice();summaryInputReady=false;}
                return;
            }
        }
        boolean button=daySummaryMenu.draw(hud,daySummary,session.dayNumber(),session.practiceMode(),ready);
        if(!ready||!summaryActivationPressed()||developerFocus())return;
        if(!daySummary.complete()){daySummary.revealAll();summaryInputReady=false;}
        else if(button||Gdx.input.isKeyJustPressed(Input.Keys.ENTER)||Gdx.input.isKeyJustPressed(Input.Keys.SPACE))startHomecoming();
    }
    private void startHomecoming() {
        startHomecoming(false);
    }

    private void startHomecoming(boolean fromDeck) {
        if(session.endlessMode()) {
            beginHomecoming(fromDeck);
            return;
        }
        prepareReturn(session.phase()==GameSession.Phase.SHOP,()->beginHomecoming(fromDeck));
    }

    private void prepareReturn(boolean landing, Runnable reveal) {
        prepareReturn(landing,reveal,0f);
    }

    private void prepareReturn(boolean landing, Runnable reveal, float minCoveredSeconds) {
        if(!loadingScreens) {
            reveal.run();
            return;
        }
        if(revealReturn!=null)return;
        returnPreparation=world.prepareReturn(session.dayNumber(),session.story(),landing,firstMorning());
        revealReturn=reveal;
        coverShown=false;
        loading.startTransition(false,minCoveredSeconds);
    }

    private void beginHomecoming(boolean fromDeck) {
        homecoming=HomecomingView.CINEMATIC;homecomingInputReady=false;
        director.start();smokeShot=0;hud.resetFocus();
        beginFilm(fromDeck);
        // Behind a loading screen there is no view to ease out of: the bangka is already under way as it fades.
        if(loading.active()) {filmTime=SETTLE;blendFilmOpening=false;}
    }

    private void drawLetterbox() {
        if(filmTime<SETTLE)return;
        hud.centered("body","Enter or click to skip",640,hud.bottom()+42,16,MUTED);
    }

    private void drawVillagePrompt() {
        boolean speaking=session.story().kind()==StoryRunner.Kind.MONOLOGUE;
        if(artifactInspection.active()) {
            drawArtifactInspectionHud();
            if(speaking)drawStoryLine(session.story().lineAge(),1);
            return;
        }
        if(speaking)drawStoryLine(session.story().lineAge(),1);
        if(!walkingAshore()||wakeTime>0||fadeAction!=null||ashoreReveal>0)return;
        hud.hudSkyScrim(1f);

        var home=session.ashore();
        var morning=session.morning();
        boolean evening=session.phase()==GameSession.Phase.SHOP;

        // Same Top-Center Unified Horizon Instrument (Top-Right stays 100% open sky)
        String phaseLabel=morning!=null?"Morning":"Ashore";
        hud.horizonBar("Day "+session.dayNumber(),phaseLabel,morning!=null?.14f:.84f,
            morning!=null?"sun":"cloud",morning!=null?"06:30":"17:15",morning!=null?"Dawn":"Dusk",1f);

        // Slender Unboxed Objective Rail
        var tracker=ObjectiveTracker.of(session,villagePosition,upgradesSeen());
        String railHeading=morning!=null?"Morning in Trintsera":"Ashore in Trintsera";
        hud.objectiveRail(tracker,railHeading,26,700,1f,null,false);
        drawWaypoint(tracker.waypoint());

        // Subtle Center Reticle
        hud.circle(640,360,4.2f,INK,.72f);
        hud.circle(640,360,2.5f,PAPER,.88f);

        if(speaking)return;
        var neighbour=storyVillage()?home.nearby(villagePosition,session.tunaCaughtOnDayThree()):null;
        var sight=ashoreSight();
        var looked=sight!=null&&sight.looking()?sight.target():null;
        String interactKey=key(GameSettings.Action.INTERACT);
        var destination=AshoreDirector.frontDoorDestination(villagePosition);
        var door=nearbyRoomDoor();
        String action=destination!=null?(AshoreDirector.indoors(destination)?"Enter the house":"Leave the house")
            :door!=null?(session.houseDoors().opening(door)?"Close the ":"Open the ")+door.label
            :walkingHome()?""
            :sleepAsked?"Sleep until tomorrow? (Esc No)"
            :neighbour!=null?"Talk to "+neighbour.name()
            :looked!=null?looked.prompt()
            :bedOffered()?"Go to sleep"
            :morning!=null&&AshoreDirector.indoors(villagePosition)?""
            :morning!=null&&morning.withPapa()?""
            :morning!=null&&morning.atBangka(villagePosition)?"Head out to sea"
            :morning!=null?""
            :evening&&villagePosition.near(VillageLayout.SHOP,VillageLayout.REACH)?"Bangka upgrades"
            :!evening&&villagePosition.near(VillageLayout.LANDING,VillageLayout.REACH)?"Head out to sea"
            :"";
        // In reach but not looked at: a faint hint, with no key, of what looking at it would offer.
        if(action.isEmpty()&&sight!=null&&!walkingHome())hud.reticlePrompt(null,sight.target().prompt(),FAINT_PROMPT);
        if(action.isEmpty()) {
            Artifact again=inspectableArtifactAimed();
            if(again!=null)action="Inspect "+again.title();
        }
        if(action.isEmpty())return;
        hud.reticlePrompt(interactKey,action,1f);
    }

    /** Clean title and control hints while Carlo holds an Artifact close; stays clear of the Artifact and bottom paper. */
    private void drawArtifactInspectionHud() {
        float a=Math.max(.01f,artifactInspection.openProgress());
        hud.verticalGradient(hud.left(),620,hud.worldWidth(),100,INK,0f,.72f*a);
        hud.centered("display",artifactInspection.title(),640,702,20.5f,fade(PAPER,a));
        hud.horizontalGradient(480,679,160,1f,PAPER,0f,.28f*a);
        hud.horizontalGradient(640,679,160,1f,PAPER,.28f*a,0f);
        String controls="Drag / WASD  Rotate   |   Scroll  Zoom   |   R  Reset   |   Esc / Right-click  Put down";
        hud.centered("uibold",controls,640,666,12f,fade(PAPER,.86f*a));
    }

    /** The Day 2 bangka upgrades marker, projected from the village into window pixels. */
    private void drawWaypoint(ObjectiveTracker.Waypoint waypoint) {
        if(waypoint==null||AshoreDirector.indoors(villagePosition)||scene.indoors)return;
        var at=waypoint.at();
        waypointWorld.set(at.x(),AshoreDirector.outdoorFloor(at)+2.4f,at.z());
        waypointOffset.set(waypointWorld).sub(camera.position);
        boolean behind=waypointOffset.dot(camera.direction)<=.05f;
        waypointScreen.set(waypointWorld);
        if(behind)waypointScreen.set(camera.position).sub(waypointOffset);
        camera.project(waypointScreen,0,0,Gdx.graphics.getWidth(),Gdx.graphics.getHeight());
        float metres=(float)Math.hypot(at.x()-villagePosition.x(),at.z()-villagePosition.z());
        hud.waypoint(waypointScreen.x,waypointScreen.y,behind,waypoint.label(),Math.round(metres)+" m",1);
    }
    private final Vector3 waypointWorld=new Vector3(),waypointOffset=new Vector3(),waypointScreen=new Vector3();
    /** Opening the bangka upgrades on an evening ticks off the Day 2 optional objective; it is never saved. */
    private GameSession upgradesSeenSession;
    private int upgradesSeenDay;
    private boolean upgradesSeen() {return upgradesSeenSession==session&&session!=null&&upgradesSeenDay==session.dayNumber();}

    private void nextDay() {
        if(session.beginNextDay())prepareNextDay();
    }

    private void prepareNextDay() {
        homecoming=HomecomingView.NONE;
        resetPlayer();
        hud.resetFocus();
        captureCursor(false);
        saveCheckpoint();
    }

    private void drawShop() {
        boolean endless=session.endlessMode();
        if(endless&&ashoreReveal>0)hud.setInteractive(false);
        String sub="Day "+session.dayNumber()+(endless?" / Endless":" / Shore workshop");
        hud.ledgerShell("Upgrade shop",sub,"Available funds","PHP "+session.coins(),true);

        List<UpgradeOffer> offers=session.upgrades();
        UpgradeOffer activeOffer=offers.get(0);
        for(var o:offers)if(o.id()==selectedUpgrade){activeOffer=o;break;}

        // Left Pane (~45%): Selectable gear list
        hud.text("bold","Bangka & fishing gear",84,606,15f,PAPER_SOFT);
        hud.rect(580,96,1.5f,520,PAPER_INK,.24f);

        for(int i=0;i<offers.size();i++) {
            UpgradeOffer o=offers.get(i);
            float y=506-i*80;
            boolean sel=o.id()==activeOffer.id();
            if(hud.paperSelectRow(o.title(),82,y,478,72,sel,true))selectedUpgrade=o.id();
            hud.inkIcon(upgradeIcon(o.id()),104,y+19,34,PAPER_INK,1f);
            hud.text("bold",o.title(),152,y+54,17f,PAPER_INK);
            // Diamond tier pips
            for(int lv=0;lv<o.maxLevel();lv++) {
                float px=156+lv*16;
                if(lv<o.level())hud.diamond(px,y+21,9f,PAPER_TEAL,1f);
                else {hud.diamond(px,y+21,9f,PAPER_INK,.40f);hud.diamond(px,y+21,5.5f,PAPER_CREAM,1f);}
            }
            boolean maxed=o.level()>=o.maxLevel();
            String priceText=maxed?"Maxed":"PHP "+o.cost();
            Color priceCol=maxed?PAPER_FAINT:o.affordable()?PAPER_TEAL:PAPER_WARN;
            hud.textRight("uibold",priceText,546,y+43,14.5f,priceCol);
        }

        // Right Pane (~55%): Selected gear blueprint inspector
        float rx=612, rw=580;
        hud.text("bold","Selected fitting",rx,606,15f,PAPER_SOFT);

        // Drafted blueprint plate with corner registration frame
        float bpY=446, bpH=134;
        hud.rect(rx,bpY,rw,bpH,PAPER_INK,.048f);
        hud.drawRectStroke(rx,bpY,rw,bpH,1.2f,PAPER_INK,.24f);
        hud.drawRectStroke(rx+7,bpY+7,rw-14,bpH-14,1f,PAPER_INK,.15f);
        hud.inkIcon(upgradeIcon(activeOffer.id()),rx+44,bpY+28,78,PAPER_INK,1f);
        boolean maxed=activeOffer.level()>=activeOffer.maxLevel();
        String tierLabel=maxed?"Tier "+activeOffer.maxLevel()+" (Maxed)":"Tier "+activeOffer.level()+" -> Tier "+(activeOffer.level()+1);
        hud.text("hand",tierLabel,rx+148,bpY+104,22f,PAPER_TEAL);
        hud.text("bold",activeOffer.title(),rx+148,bpY+68,26f,PAPER_INK);

        // Exact UpgradeId description
        hud.wrap("body",activeOffer.description(),rx,424,rw,16.5f,PAPER_INK);

        // Capability progression bars
        float statsTop=354;
        hud.rect(rx,statsTop,rw,1f,PAPER_INK,.24f);
        String[][] bars=upgradeBars(activeOffer.id(),activeOffer.level(),activeOffer.maxLevel());
        for(int i=0;i<bars.length;i++) {
            float by=statsTop-26-i*38;
            float curPct=Float.parseFloat(bars[i][1]);
            float nxtPct=Float.parseFloat(bars[i][2]);
            hud.text("uibold",bars[i][0],rx,by+12,13.5f,PAPER_SOFT);
            float tx=rx+156, tw=rw-260;
            hud.rect(tx,by,tw,9f,PAPER_INK,.13f);
            if(!maxed)hud.rect(tx,by,tw*nxtPct,9f,PAPER_BRASS,.55f);
            hud.rect(tx,by,tw*curPct,9f,PAPER_TEAL,1f);
            hud.textRight("uibold",bars[i][3],rx+rw,by+12,13f,PAPER_TEAL);
        }
        hud.rect(rx,statsTop-16-bars.length*38,rw,1f,PAPER_INK,.24f);

        // Cost & Install footer
        String afterLine=maxed?"Maximum reinforcement fitted"
            :activeOffer.affordable()?"After upgrade: PHP "+(session.coins()-activeOffer.cost())+" remaining"
            :"Need PHP "+(activeOffer.cost()-session.coins())+" more";
        hud.text("uibold",afterLine,rx,164,13f,maxed||activeOffer.affordable()?PAPER_SOFT:PAPER_WARN);
        hud.text("bold",maxed?"Fully upgraded":"PHP "+activeOffer.cost(),rx,140,24f,PAPER_INK);

        boolean canBuy=!maxed&&activeOffer.affordable();
        if(hud.tealButton(maxed?"Fully upgraded":"Install upgrade",canBuy?"Enter":"",rx+rw-224,114,224,44,canBuy)) {
            if(session.buyUpgrade(activeOffer.id())){audio.play("buy");saveCheckpoint();}
        }

        // Docked bottom dark chrome bar
        hud.paperMode(false);
        float lx=72f;
        float kwW=hud.keycap("W",lx,35,20,false,false,1f);
        lx+=kwW+4f;
        lx+=hud.keyLegendItem("S","Browse",lx,35,1f);
        lx+=hud.keyLegendItem("Enter","Install",lx,35,1f);
        hud.keyLegendItem("Esc","Return",lx,35,1f);

        if(endless) {
            if(hud.chromeButton("End run","",812,29,132,32,true,false)){endEndlessRun();return;}
            if(hud.chromeButton("Finish shopping","",956,29,252,32,true,true)&&session.beginNextDay()) {
                homecoming=HomecomingView.NONE;
                beginEndlessDayCard();
            }
            return;
        }
        if(hud.chromeButton("Return to the village","Esc",978,29,230,32,true,true)) {
            homecoming=HomecomingView.VILLAGE;
            captureCursor(true);
        }
    }

    private static String upgradeIcon(UpgradeId id) {
        return switch(id) {
            case ROD -> "rod";
            case HULL -> "hull";
            case PUMP -> "bucket";
            case CRATE -> "hammer";
            case ROOF -> "sun";
        };
    }

    private static String[][] upgradeBars(UpgradeId id,int level,int maxLevel) {
        float cur=level==0?.38f:level==1?.68f:1f;
        float nxt=level==0?.68f:1f;
        String c=Float.toString(cur), n=Float.toString(nxt);
        boolean maxed=level>=maxLevel;
        return switch(id) {
            case ROD -> new String[][]{
                {"Hook window",c,n,maxed?"Max":"+30% wider"},
                {"Reel speed",c,n,maxed?"Max":"+30% faster"},
                {"Attraction reach",c,n,maxed?"Max":"Farther"}
            };
            case HULL -> new String[][]{
                {"Timber strength",c,n,maxed?"Max":"+30% hull"},
                {"Leak resistance",c,n,maxed?"Max":"Slower fill"}
            };
            case PUMP -> new String[][]{
                {"Bailing volume",c,n,maxed?"Max":"+30% scoop"},
                {"Patch speed",c,n,maxed?"Max":"Faster seal"}
            };
            case CRATE -> new String[][]{
                {"Latch hold time",c,n,maxed?"Max":"Longer"},
                {"Storm protection",c,n,maxed?"Max":"Less loss"}
            };
            case ROOF -> new String[][]{
                {"Shade cooling",c,n,maxed?"Max":"+30% faster"},
                {"Rain shelter",c,n,maxed?"Max":"Drier deck"}
            };
        };
    }
    private void drawDeathOverlay() {
        if(!deathDirector.started())return;
        float black=deathDirector.blackout();
        hud.horizontalGradient(0,0,1280,720,Color.BLACK,black,black);
        float blood=deathDirector.blood();
        if(blood<=0)return;
        hud.circle(640,365,72*blood,BLOOD,1);
        for(int i=0;i<24;i++) {
            float angle=i*137.5f,spread=(45+(i*53)%135)*blood;
            float x=640+MathUtils.cosDeg(angle)*spread*1.6f;
            float y=365+MathUtils.sinDeg(angle)*spread;
            float radius=(9+(i*17)%34)*blood;
            hud.line(640,365,x,y,radius*.7f,BLOOD,1);
            hud.circle(x,y,radius,BLOOD,1);
        }
        for(int i=0;i<50;i++) {
            float angle=i*137.5f,spread=(150+(i*37)%180)*blood;
            float x=640+MathUtils.cosDeg(angle)*spread*1.5f;
            float y=365+MathUtils.sinDeg(angle)*spread;
            hud.circle(x,y,(2+(i*13)%7)*blood,BLOOD,.9f);
        }
    }
    private void drawFailed() {
        boolean flooded=session.flood()>=100;
        String heading=session.heat()>=100?"The heat took over":flooded?"The sea got in":"The bangka gave way";
        backdrop("Day "+session.dayNumber()+" / Lost at sea",heading,session.message());
        hud.wrap("body","Return to dawn with your equipment and savings. Earlier days stay completed.",306,422,668,18.5f,PAPER_INK);
        hud.wrap("body",session.heat()>=100?"Put the line away and rest beneath the canopy.":flooded?"Bail over the side. Patch leaking seams with the hammer.":"Watch the hull. Brace against waves and repel sharks at the rail.",306,336,668,16f,PAPER_SOFT);
        if(hud.tealButton("Retry Day "+session.dayNumber(),"Enter",306,204,340,46,true)) {session.retryDay();saveCheckpoint();beginDay();}
        hud.paperMode(false);
        hud.keyLegendItem("Enter","Return to dawn checkpoint",286,92,1f);
    }
    /** Best runs live beside the Checkpoint in their own file, so Endless never touches the campaign save. */
    private BestRuns bestRuns() {
        if(bestRuns==null)bestRuns=BestRuns.load(bestRunsPath());
        return bestRuns;
    }
    private Path bestRunsPath() {return savePath.toAbsolutePath().resolveSibling("best-runs.properties");}
    /** Ranks a finished Endless run once, when its recap first shows. */
    private void recordRun() {
        if(runRecorded)return;
        runRecorded=true;
        runPlace=bestRuns().record(session.endlessRun(LocalDate.now()));
        try{bestRuns.save(bestRunsPath());}catch(IOException e){System.err.println("Best runs not saved: "+e.getMessage());}
    }
    private void drawEndlessRecap(boolean ready) {
        recordRun();
        hud.setInteractive(ready);
        var action=endlessMenu.drawSummary(hud,session.endlessStats(),session.coins(),session.endlessDifficulty(),
            session.failureCause(),session.todaysSea()!=null,runPlace,ready);
        hud.menuStyle(false);
        if(!ready&&!summaryActivationHeld())endlessRecapInputReady=true;
        switch(action) {
            case NEW_RUN -> {returnToTitle();chooseEndless=true;}
            case MAIN_MENU -> returnToTitle();
            case QUIT -> Gdx.app.exit();
            case NONE -> { }
        }
    }
    private boolean directedStoryView() {
        return !title&&(homecoming==HomecomingView.ASHORE_FILM||homecoming==HomecomingView.CINEMATIC
            ||homecoming==HomecomingView.APPROACH||endingCutscene()||deathDirector.active());
    }

    private boolean endingCutscene() {
        return homecoming!=HomecomingView.SUMMARY&&homecoming!=HomecomingView.CINEMATIC
            &&session!=null&&session.endingDirector()!=null&&session.endingDirector().beat()!=EndingDirector.Beat.END;
    }
    private void drawEndingCutscene() {
        EndingDirector ending=session.endingDirector();
        if(ending.beat()==EndingDirector.Beat.TITLE) {
            hud.fill(Color.BLACK,1);
            hud.centered("display","MARIANA",640,402,76,PAPER);
            return;
        }
        if(filmTime<SETTLE) {
            if(!ending.good())hud.fill(Color.BLACK,ending.badEndingBlack());
            return;
        }
        switch(ending.beat()) {
            case REPORT, ENGINE_FAIL, PRAYER -> drawStoryLine(ending.elapsed(),1f);
            case FADE -> {
                if (session.ending() == GameSession.Ending.GOOD) {
                    // Hold on black: the family's epilogue fades in, then out before the credits.
                    hud.fill(Color.BLACK,1);
                    float seconds=ending.progress()*ending.duration();
                    float alpha=Math.min(ramp(seconds,.4f,1.2f),1-ramp(seconds,ending.duration()-.8f,.8f));
                    hud.centeredWrap("body",ending.epilogue(),640,400,820,26,new Color(PAPER.r,PAPER.g,PAPER.b,PAPER.a*alpha));
                }
            }
            default -> { }
        }
        if (session.ending() == GameSession.Ending.BAD) hud.fill(Color.BLACK,ending.badEndingBlack());
    }
    private void drawWon() {
        if(session.ending()==GameSession.Ending.GOOD) {
            backdrop("Good ending","You made it home","Carlo, Maria and Vincent rode out the typhoon together.");
            if(hud.tealButton("Return to the harbor","Enter",306,204,320,46,true))returnToTitle();
            hud.paperMode(false);
            return;
        }
        if(session.ending()==GameSession.Ending.BAD) {
            hud.fill(Color.BLACK,1);
            backdrop("Bad ending","The bangka capsized","Carlo held on to the overturned hull.");
            if(hud.tealButton("Return to the harbor","Enter",306,204,320,46,true))returnToTitle();
            hud.paperMode(false);
            return;
        }
        if(session.practiceMode()) {
            hud.ledgerDialog(260,124,760,472,"Day "+session.dayNumber()+" complete","Practice");
            Settlement result=session.settlement();
            if(result!=null) {
                int retained=result.soldFish().size()+result.reservedFish().size();
                hud.statusMetric("Catch retained",Integer.toString(retained),306,396,314);
                hud.statusMetric("Sale proceeds","PHP "+result.saleIncome(),644,396,314);
            }
            hud.rect(306,368,652,1.2f,PAPER_INK,.22f);
            if(hud.tealButton("Choose another practice day","Enter",306,288,380,46,true)) {returnToTitle();chooseStage=true;}
            hud.paperMode(false);
            if(hud.chromeButton("Return to title","Esc",808,132,190,32,true,false))returnToTitle();
            return;
        }
        boolean fed=session.family().allDaysFed();
        backdrop("The fifth evening",fed?"Everyone is fed":"You made it home",fed?"For five days, you brought enough home.":"Every catch, and every shortfall, mattered.");
        hud.wrap("body","The harbor is closing. Tonight, the bangka can rest. Beyond the rain, a light is still on at home.",306,422,668,19f,PAPER_INK);
        hud.text("uibold",fed?"Five days provided for":session.family().shortfallDays()+" days with a shortfall",306,310,16f,PAPER_TEAL);
        hud.textRight("uibold","PHP "+session.coins()+" saved",974,310,16f,PAPER_INK);
        if(hud.tealButton("Return to the harbor","Enter",306,204,320,46,true))returnToTitle();
        hud.paperMode(false);
    }
    private void backdrop(String kicker,String heading,String subheading) {
        hud.ledgerDialog(260,80,760,576,heading,kicker);
        hud.wrap("body",subheading,306,522,668,17f,PAPER_SOFT);
        hud.rect(306,466,668,1.2f,PAPER_INK,.22f);
    }
    private static Color fade(Color color,float alpha) {return new Color(color.r,color.g,color.b,alpha);}
    private void openCatchLog() {
        if(session==null)return;
        catchLogWasPaused=paused;paused=true;catchLogOpen=true;unreadLog=false;
        catchLogMenu.open(session.catchLog());hud.focus(catchLogMenu.initialFocus());captureCursor(false);
    }
    private void closeCatchLog() {
        catchLogOpen=false;paused=catchLogWasPaused;hud.resetFocus();
        captureCursor(!title&&!paused&&(isPlaying()||walkingAshore()));
    }
    private void drawPause() {
        // Dimmed live 3D bay on the right + structured full-height left navigation rail
        hud.dim(.36f);
        float railLeft=hud.left();
        float railW=406f-railLeft;
        hud.rect(railLeft,hud.bottom(),railW,hud.worldHeight(),SLATE_DARK,.94f);
        hud.rect(406f,hud.bottom(),1.5f,hud.worldHeight(),GOLD,.36f);
        hud.horizontalGradient(407.5f,0,46,720,Color.BLACK,.48f,0f);

        hud.menuStyle(true);
        hud.logo(56,620,206,.30f);

        // Pause header: At anchor + Day / Phase / Clock
        hud.text("display","At anchor",56,592,29f,PAPER);
        int clockMinutes=300+(int)(session.dayProgress()*720);
        String phaseStr=session.endlessMode()?(homecoming==HomecomingView.SHOP?"Endless / Shop":"Endless / At sea")
            :walkingAshore()?(session.morning()!=null?"Morning":"Ashore")
            :morningSkippable()?"Morning"
            :"At sea / "+String.format("%02d:%02d",clockMinutes/60,clockMinutes%60);
        hud.text("uibold","Day "+session.dayNumber()+" / "+phaseStr,56,554,14f,GOLD);
        hud.rect(56,530,308,1f,PAPER,.18f);

        if(session.endlessMode()) {
            boolean atShop=homecoming==HomecomingView.SHOP;
            if(hud.navItem(atShop?"Resume shopping":"Resume","",54,442,312,44,true,false)) {
                paused=false;captureCursor(!atShop);
            }
            hud.horizontalGradient(76,340,220,1f,PAPER,.24f,0f);
            // Positioned to include (180, 295) for SettingsGpuChecks frame 36
            if(hud.navItem("Settings","",54,276,312,40,true,true))openSettings();
            if(hud.navItem("End run","View your run stats",54,214,312,50,true,true))endEndlessRun();
        } else {
            boolean canSkip=morningSkippable();
            String resumeLabel=walkingAshore()?"Resume village":canSkip?"Resume morning":"Resume";
            float resumeY=canSkip?462:442;
            float logY=canSkip?404:380;
            if(hud.navItem(resumeLabel,"",54,resumeY,312,44,true,false)) {
                paused=false;captureCursor(isPlaying()||walkingAshore());
            }
            String logSub=unreadLog?"New sketch added":session.catchLog().entries().size()+" fish groups sketched";
            if(hud.navItem("Carlo's notebook",logSub,54,logY,312,50,true,false))openCatchLog();
            if(canSkip&&hud.navItem("Skip morning","",54,358,312,40,true,false)){hud.menuStyle(false);skipMorning();return;}
            hud.horizontalGradient(76,336,220,1f,PAPER,.24f,0f);
            // Positioned to include (180, 295) for SettingsGpuChecks frame 36
            if(hud.navItem("Settings","",54,276,312,40,true,true))openSettings();
            String exitLabel=session.practiceMode()?"Leave practice":"Return to title";
            String exitSub=session.practiceMode()?"Your voyage stays separate":walkingAshore()?"Resume from shore checkpoint":"Resume day from dawn";
            if(hud.navItem(exitLabel,exitSub,54,214,312,52,true,true))returnToTitle();
            if(developerEnabled()&&hud.navItem("Developer spawn menu","F12",54,170,312,38,true,true))toggleSpawnMenu();
        }

        // Run Status Footer cleanly separated at bottom of rail
        hud.menuStyle(false);
        hud.rect(56,154,308,1f,PAPER,.18f);
        String catchVal=session.endlessMode()?Integer.toString(session.catchCount())
            :Fish.weightLabel(session.catchGrams())+" / "+Fish.weightLabel(session.need().foodGrams());
        boolean goalMet=!session.endlessMode()&&session.provisionCovered();
        int durPct=Math.round(session.durability());
        String hullWord=durPct>=75?"Good":durPct>=45?"Steady":durPct>=25?"Leaking":"Critical";

        hud.text("uibold","Catch",56,138,11.5f,MUTED);
        hud.text("uibold",catchVal,56,118,16f,goalMet?TEAL:PAPER);
        hud.text("uibold","Funds",164,138,11.5f,MUTED);
        hud.text("uibold","PHP "+session.coins(),164,118,16f,PAPER);
        hud.text("uibold","Hull",284,138,11.5f,MUTED);
        hud.text("uibold",hullWord,284,118,16f,durPct<35?RED:PAPER);

        float lx=56f;
        lx+=hud.keyLegendItem("Esc","Resume",lx,42,1f);
        if(!session.endlessMode())hud.keyLegendItem("J","Notebook",lx,42,1f);

        // Bottom-right quick action
        if(isPlaying()) {
            boolean ready=session.finishDayShortfall().isEmpty();
            if(hud.chromeButton("Finish Day",ready?"M":"",1088,24,168,40,ready,ready))finishDay();
        }
    }
    private String bindingText(String text){
        var pattern=java.util.regex.Pattern.compile("LEFT CLICK|[Cc]lick|\\bE\\b|\\bQ\\b|\\(2\\)|1 Rod   2 Bucket   3 Hammer   4 Spear");
        return pattern.matcher(text).replaceAll(match->java.util.regex.Matcher.quoteReplacement(switch(match.group()){
            case "E"->key(GameSettings.Action.INTERACT);case "Q"->key(GameSettings.Action.REEL);case "(2)"->"("+key(GameSettings.Action.BUCKET)+")";
            case "1 Rod   2 Bucket   3 Hammer   4 Spear"->key(GameSettings.Action.ROD)+" Rod   "+key(GameSettings.Action.BUCKET)+" Bucket   "+key(GameSettings.Action.HAMMER)+" Hammer   "+key(GameSettings.Action.SPEAR)+" Spear";
            default->key(GameSettings.Action.USE);
        }));
    }
    private void drawHelp(){hud.setInteractive(!bindingInputConsumed);settingsMenu.draw(hud);}
    private void drawCredits() {
        hud.ledgerDialog(230,56,820,608,"Mariana","Credits");
        hud.waves(278,546,94,PAPER_TEAL);
        hud.wrap("body",String.join("\n",EndingDirector.credits()),278,512,724,20f,PAPER_INK);
        hud.paperMode(false);
        if(hud.chromeButton("Back","Esc",894,64,134,32,true,true))credits=false;
    }

    private boolean saveCheckpoint() {
        if(session==null)return false;
        // A Day waiting on the keep-or-sell choice has no checkpoint of its own: closing the game settles it
        // as chosen so far, otherwise the saved dawn would replay the whole Day.
        if(session.awaitingShoreChoice()) {
            if(!disposed)return true;
            session.settle(shoreChoice!=null?shoreChoice.kept():session.suggestedKeep());
        }
        if(debug||session.practiceMode()||session.endlessMode())return true;
        if(cheats&&!hasSave)return true;
        try {Path parent=savePath.toAbsolutePath().getParent();if(parent!=null)Files.createDirectories(parent);session.save(savePath);hasSave=true;return true;}
        catch(Exception e) {notifyPlayer("Checkpoint could not be saved. Keep this window open to continue.");System.err.println("Save failed: "+e);return false;}
    }
    private void notifyPlayer(String message) {toast=message;toastTime=5;}
    /** A short HUD hint, kept up while the cause repeats. */
    private void hint(String message) {notice=message;noticeTime=2.2f;}
    private void capture(String name) {
        try {
            Files.createDirectories(captureDir);
            Pixmap p=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
            PixmapIO.writePNG(Gdx.files.absolute(captureDir.resolve(name+".png").toAbsolutePath().toString()),p,-1,true);p.dispose();
            String info="title="+title+"\nhomecoming="+homecoming+"\nphase="+(session==null?"NONE":session.phase())+"\nday="+(session==null?0:session.dayNumber())+"\npaused="+paused+"\nhelp="+help+"\ntimeRemaining="+(session==null?0:session.timeRemaining())+"\nplayerX="+playerX+"\nplayerZ="+playerZ+"\nyaw="+yaw+"\npitch="+pitch+"\nfishing="+(session==null?"NONE":session.fishing().state())+"\ncatchCount="+(session==null?0:session.catchCount())+"\n";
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
        // This smoke seed exercises all six active fish and the weather coverage.
        if(frame==8) {session=new GameSession(72833);title=false;resetPlayer();smokeHold=8;return;}
        if(smokeHold>0) {smokeHold--;return;}
        if(session==null)return;
        if(homecoming==HomecomingView.SUMMARY) {
            if(shoreChoice!=null){confirmShoreChoice();smokeHold=5;return;}
            if(!daySummary.complete()){daySummary.revealAll();smokeHold=5;}
            else startHomecoming();
            return;
        }
        if(homecoming==HomecomingView.CINEMATIC) {
            if(smokeShot==director.shotNumber()) {
                float[] advances={3,2.6f,2.7f,2.7f,3};
                if(director.advance(advances[smokeShot-1])) {
                    if(session.phase()==GameSession.Phase.SHOP)enterVillage();
                    else homecoming=HomecomingView.NONE;
                    smokeHold=5;
                }
            }
            return;
        }
        if(homecoming==HomecomingView.VILLAGE) {
            // Walk inland from the landing, then enter the open side of the boathouse.
            for(var waypoint:List.of(new VillageLayout.Point(-16.5f,VillageLayout.LANDING.z()),
                new VillageLayout.Point(-16.5f,VillageLayout.SHOP.z()),VillageLayout.SHOP)) {
                villagePosition=VillageLayout.move(villagePosition,
                    waypoint.x()-villagePosition.x(),waypoint.z()-villagePosition.z());
                if(!villagePosition.near(waypoint,.05f))throw new IllegalStateException("Smoke village route blocked at "+waypoint);
            }
            if(!villagePosition.near(VillageLayout.SHOP,VillageLayout.REACH))throw new IllegalStateException("Smoke could not reach boathouse");
            homecoming=HomecomingView.SHOP;
            smokeHold=5;
            return;
        }
        switch(session.phase()) {
            case STORY -> {session.startDay();resetPlayer();smokeEvents.add("Started day "+session.dayNumber());smokeHold=5;}
            case PLAYING -> {
                if(smokeCapturedDay!=session.dayNumber()) {smokeCapturedDay=session.dayNumber();smokeHold=3;return;}
                for(int i=0;i<14&&session.phase()==GameSession.Phase.PLAYING;i++) {
                    HazardView shark=session.hazards().stream().filter(h->h.type()==Hazard.Type.SHARK).findFirst().orElse(null);
                    if(shark!=null&&!smokeSharkCaptured) {
                        aimSmokeShark(shark);smokeHold=3;return;
                    }
                    if(session.fishing().state()==FishingState.HOOKED&&!smokeFishCaptured.contains(session.fishing().species())) {
                        smokeHold=3;return;
                    }
                    FishingChallenge.Mode mode=session.fishing().challenge().mode();
                    int before=session.catchCount();
                    if(session.balanceSide()!=0)
                        session.braceWave(session.flood()<=18f||session.waveStrength()>=.1f);
                    boolean repair=session.hazards().stream().anyMatch(h->h.type()==Hazard.Type.LEAK)||session.flood()>8;
                    boolean cooling=session.heat()>25;
                    var birds=session.birds().stream().filter(bird->bird.phase()==BirdHazard.Phase.LANDED).toList();
                    if(repair||!birds.isEmpty()||cooling||shark!=null) {
                        session.cancelFishing();
                        session.setFishingHeld(false);
                        for(HazardView h:session.hazards()) if(h.type()==Hazard.Type.LEAK)session.patchLeak(h.id(),.12f);
                        session.bailWater(.12f);
                        for(var bird:birds)session.shooBird(bird.id(),BoatDeck.CATCH_BUCKET_X,BoatDeck.ENGINE_Z-BoatDeck.ENGINE_HALF_Z-.04f);
                        if(shark!=null&&session.spearShark(shark.id(),shark.x()-Math.signum(shark.x())*1.4f,shark.z())) {
                            spearKick=1;
                            if(session.hazards().stream().noneMatch(h->h.id()==shark.id()))smokeSharkRepelled=true;
                            if(!smokeSpearCaptured) {aimSmokeShark(shark);smokeHold=3;return;}
                        }
                    } else {
                        equippedTool=Tool.ROD;
                        if(session.fishing().state()==FishingState.HOOKED) driveSmokeFishing();
                        else if(session.fishing().state()==FishingState.NONE&&!session.fish().isEmpty()) {
                            FishView f=session.fish().get(0);float d=(float)Math.hypot(f.x(),f.z()-.4f);
                            session.beginCast(0,.4f,true);session.tick(Math.max(.01f,(d-4.5f)/7f*1.2f),0,.4f,true);
                            session.releaseCast(f.x(),-.3f,f.z()-.4f,true);castKick=1;
                        }
                    }
                    float simulatedX=0;
                    if(session.balanceSide()!=0)session.cancelFishing();
                    session.tick(.12f,simulatedX,2.5f,cooling,session.balanceSide());
                    if(mode!=FishingChallenge.Mode.NONE&&session.catchCount()>before&&smokeFinishedChallenges.add(mode)) {
                        smokeEvents.add("Landed "+mode+" on day "+session.dayNumber());
                    }
                }
                yaw=-80;pitch=-17;playerX=-.35f;playerZ=.4f;
            }
            case DAY_END -> {if(!session.awaitingShoreChoice())throw new IllegalStateException("Sunset was not settled");}
            case SHOP -> {
                for(UpgradeOffer offer:session.upgrades()) if(offer.affordable())session.buyUpgrade(offer.id());
                saveCheckpoint();
                try {session=GameSession.load(savePath);}catch(Exception e){throw new RuntimeException(e);}
                enterVillage();
                if(!villagePosition.equals(VillageLayout.LANDING))throw new IllegalStateException("Reload missed landing");
                smokeEvents.add("Reloaded day "+session.dayNumber()+" at the village landing");
                nextDay();smokeHold=5;
            }
            case FAILED -> {
                smokeEvents.add("Unexpected failure on day "+session.dayNumber()+": "+session.message());
                if(++smokeRetries>1){finishSmoke(false);return;}session.retryDay();smokeHold=5;
            }
            case WON -> {if(smokeHold==0&&frame>50)finishSmoke(true);}
        }
    }
    private void driveSmokeFishing() {
        FishingView fishing=session.fishing();
        FishingChallenge.View challenge=fishing.challenge();
        switch(challenge.mode()) {
            case TENSION, FINE_TENSION -> session.setFishingHeld(fishing.tension()<(challenge.targetStart()+challenge.targetEnd())*.5f);
            case MASH, SINGLE_TAP, RANDOM_KEY, ALTERNATE -> session.pressFishingControl(challenge.nextInput());
            case TIMING -> {
                if(challenge.marker()>=challenge.targetStart()&&challenge.marker()<=challenge.targetEnd())
                    session.pressFishingControl(challenge.nextInput());
            }
            case RHYTHM -> {
                if(challenge.beats().stream().anyMatch(beat->Math.abs(challenge.marker()-beat)<=challenge.beatTolerance()))
                    session.pressFishingControl(challenge.nextInput());
            }
            default -> { }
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
            if(session.fishing().state()==FishingState.HOOKED&&smokeFishCaptured.add(session.fishing().species()))
                capture("bite-"+session.fishing().species().name().toLowerCase(java.util.Locale.ROOT));
            if(scene.heatwave&&!smokeHeatCaptured) {capture("weather-heat");smokeHeatCaptured=true;}
            if(scene.rain>.4f&&!smokeRainCaptured) {capture("weather-rain");smokeRainCaptured=true;}
            if(catchFlash>0&&!smokeCatchCaptured) {capture("catch-species");smokeCatchCaptured=true;}
            if(scene.rodLevel!=smokeRodCaptured) {capture("rod-level-"+scene.rodLevel);smokeRodCaptured=scene.rodLevel;}
            if(session.dayNumber()==1&&session.dayProgress()>.48f&&!smokeNoonCaptured) {capture("sun-noon");smokeNoonCaptured=true;}
            if(session.dayNumber()==1&&session.dayProgress()>.94f&&!smokeSunsetCaptured) {capture("sun-sunset");smokeSunsetCaptured=true;}
        }
        if(session.phase()==GameSession.Phase.PLAYING&&smokeHold==2)capture("day-"+session.dayNumber()+"-deck");
        if(homecoming==HomecomingView.CINEMATIC&&smokeShot!=director.shotNumber()) {
            smokeShot=director.shotNumber();
            capture("day-"+session.dayNumber()+"-shot-"+smokeShot);
        }
        if(homecoming==HomecomingView.SUMMARY&&smokeHold==3)capture("day-"+session.dayNumber()+"-summary");
        if(homecoming==HomecomingView.VILLAGE&&smokeHold==3)capture("day-"+session.dayNumber()+"-village");
        if(homecoming==HomecomingView.SHOP&&smokeHold==3)capture("day-"+session.dayNumber()+"-shop");
        if(homecoming==HomecomingView.NONE&&session.phase()==GameSession.Phase.WON&&smokeHold==3)capture("06-ending");
        if(session.phase()==GameSession.Phase.PLAYING&&session.fishing().state()==FishingState.HOOKED&&!smokeQteCaptured) {capture("03-fishing");smokeQteCaptured=true;}
        if(session.phase()==GameSession.Phase.PLAYING&&session.dayNumber()==5&&session.dayProgress()>.65f&&!smokeStormCaptured) {capture("05-typhoon");smokeStormCaptured=true;}
    }
    private void finishSmoke(boolean success) {
        if(success) {
            boolean presentation=smokeHeatCaptured&&smokeRainCaptured
                &&smokeCatchCaptured&&smokeNoonCaptured&&smokeSunsetCaptured&&smokeRodCaptured==2
                &&smokeSharkCaptured&&smokeSpearCaptured&&smokeSharkRepelled
                &&smokeFishCaptured.containsAll(Fish.Species.active())&&smokeCaughtSpecies.containsAll(Fish.Species.active())
                &&smokeFinishedChallenges.size()==FishingChallenge.Mode.values().length-1;
            smokeEvents.add("Presentation coverage "+(presentation?"PASS":"FAIL")+": heat="+smokeHeatCaptured
                +", rain="+smokeRainCaptured+", catch="+smokeCatchCaptured
                +", noon/sunset="+smokeNoonCaptured+"/"+smokeSunsetCaptured+", rod="+smokeRodCaptured
                +", shark/spear/repelled="+smokeSharkCaptured+"/"+smokeSpearCaptured+"/"+smokeSharkRepelled+", bites="+smokeFishCaptured+", caught="+smokeCaughtSpecies
                +", fishing challenges landed="+smokeFinishedChallenges);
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
    @Override public void pause() {if(!debug&&!title&&(isPlaying()||walkingAshore())){paused=true;captureCursor(false);saveCheckpoint();}}
    @Override public void dispose() {disposed=true;if(agentSession!=null)agentSession.close();if(humanRecorder!=null)humanRecorder.close();if(scriptedInput!=null)scriptedInput.close();displayTimer.shutdownNow();saveCheckpoint();loadingOverlay.dispose();if(world!=null)world.dispose();if(hud!=null)hud.dispose();if(audio!=null)audio.dispose();}
}
