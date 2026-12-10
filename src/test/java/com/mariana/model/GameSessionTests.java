package com.mariana.model;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.Properties;
import java.util.Random;
import java.io.InputStream;
import java.io.OutputStream;
import com.mariana.input.MouseLookFilter;
import com.mariana.input.HeldInputGate;
import com.mariana.input.FishingButtons;

/** Dependency-free behavior tests: run with java com.mariana.model.GameSessionTests. */
public final class GameSessionTests {
    private static int passed;
    private static int failed;

    private static void frameStats() {
        FrameStats stats = new FrameStats();
        stats.record(.125f);
        stats.record(.25f);
        assert stats.currentFps() == 4 && stats.frameMs() == 250;
        assert stats.minFps() == 4 && stats.maxFps() == 8;
        assert Math.abs(stats.averageFps() - 16f/3) < .001f;
        assert stats.minMs() == 125 && stats.maxMs() == 250 && stats.averageMs() == 187.5f;

        stats.record(2.875f);
        assert stats.size() == 1 && stats.fpsAt(0) == 1/2.875f;
        assert stats.currentFps() == stats.minFps() && stats.currentFps() == stats.maxFps();
        assert stats.frameMsAt(0) == 2875 && stats.minMs() == 2875 && stats.maxMs() == 2875;
        stats.clear();
        assert stats.size() == 0 && stats.averageFps() == 0;

        stats.record(.25f);
        for (int i = 0; i < 2048; i++) stats.record(1f/1024);
        assert stats.size() == 2048 && stats.fpsAt(0) == 1024;
        assert stats.averageFps() == 1024 && stats.minFps() == 1024;
        assert stats.maxMs() == 1000f/1024 && stats.averageMs() == 1000f/1024;
    }

    public static void main(String[] args) throws Exception {
        run("Endless settles every fish and continues beyond day five without touching campaign", GameSessionTests::endlessRun);
        run("Endless difficulty scales fish supply and emergency timing", GameSessionTests::endlessDifficulty);
        run("save economy and malformed input edge probes", com.mariana.SaveEdgeProbeChecks::verify);
        run("FPS and frame time over a bounded rolling window", GameSessionTests::frameStats);
        run("end of day tally reconciliation, timing, skip and bounded sound", com.mariana.ui.DaySummaryChecks::verify);
        run("loading screen startup, fast fade, hold and fade-out timing", com.mariana.ui.LoadingTransitionChecks::verify);
        run("catch log discoveries, checkpoint rollback, legacy migration and content", GameSessionTests::catchLogRules);
        run("day select starts any Day with a fair earlier history in the one save slot", DaySelectChecks::verify);
        run("binary mesh arrays match stock reader and preserve structure", com.mariana.render.MeshUBJsonChecks::verify);
        run("audio active loops voices categories mute and device failure", com.mariana.AudioDirectorChecks::verify);
        run("settings validation persistence presets bindings audio transactions and recovery", SettingsChecks::verify);
        run("FSR presets dimensions precedence persistence and defaults", FsrSettingsChecks::verify);
        run("monitor names and duplicate display labels", com.mariana.MonitorNameChecks::verify);
        run("model purity scan catches LibGDX, render and root-package references", com.mariana.ModelPurityChecks::selfTest);
        run("model package never reaches LibGDX, render, input, UI or root classes", com.mariana.ModelPurityChecks::verify);
        run("rain splash wets fast, dries slow and fully clears", com.mariana.RainSplashChecks::verify);
        run("debug options, scripts, scenarios, clock and telemetry", com.mariana.debug.DebugModeChecks::verify);
        run("debug script frame barriers", com.mariana.debug.DebugScriptIntegrationChecks::verify);
        run("virtual input isolation, labels, screens and replay", com.mariana.debug.VirtualInputChecks::verify);
        run("agent isolation, replay and read-only inspection", com.mariana.debug.AgentChecks::verify);
        run("debug evidence", com.mariana.debug.DebugEvidenceChecks::verify);
        run("developer shared console, camera, recipes, clock, hazard factory and crops", com.mariana.debug.DeveloperToolkitChecks::verify);
        run("measured floor excludes benches outriggers and raised pointed ends", GameSessionTests::measuredFloor);
        run("swept walking slides and cannot tunnel through engine or deck edge", GameSessionTests::sweptWalking);
        run("queued emergencies use distinct eligible types and retain seed/retry behavior", EmergencyQueueChecks::verify);
        run("the Director builds, peaks and relieves, climbs with the Days and skips Day 1 and scripted Day 5", DirectorChecks::verify);
        run("sharks and waves overlap occasionally rather than routinely", GameSessionTests::sharkWaveOverlap);
        run("hungry birds circle, linger, steal one-to-two fish each, and can be shooed", GameSessionTests::birdBehavior);
        run("slow bow hull repairs require free hands and a reachable bow", GameSessionTests::bowRepairs);
        run("boat deck matches the engine bed and drive line built into boat.blend", GameSessionTests::driveAnchors);
        run("living fish spawn in bounded deterministic groups beyond the hull", GameSessionTests::livingFish);
        run("held charge and water direction independently control cast endpoint", GameSessionTests::chargedCast);
        run("a living fish visibly approaches and contacts bait before a bite", GameSessionTests::fishContact);
        run("hook and controlled reeling land the same fish exactly once", GameSessionTests::fishFight);
        run("missed bites strain slack and cancellation release fish without reward", GameSessionTests::fishingLosses);
        run("species pick their fights, size scales fights and prices, records survive saves", FishFightChecks::verify);
        run("Best runs rank per difficulty and sea, persist apart from the Checkpoint, and Today's sea repeats", BestRunsChecks::verify);
        run("tension, click and reaction fights keep their tuning for a typical fish", GameSessionTests::fishingChallenges);
        run("legacy fishing inputs fail on timeout, wrong controls and missed beats", GameSessionTests::legacyFishingLosses);
        run("rhythm marker rebounds and unplayed bands remain available until timeout", GameSessionTests::rhythmRebounds);
        run("cast press hold release and menu gating own each physical edge once", GameSessionTests::castInput);
        run("session gates real casting by phase and wave ownership", GameSessionTests::sessionCast);
        run("active session retires dog interactions and preserves neutral wave difficulty", GameSessionTests::dogRetirement);
        run("essential stations fit and can be reached from measured floor", GameSessionTests::stationReach);
        run("flood surface fits measured hull and rises monotonically with bounded motion", GameSessionTests::floodSurface);
        run("shallow hull water forms a localized pool that expands with flooding", GameSessionTests::floodFootprint);
        run("hull water slosh follows tilt with delay and settles", GameSessionTests::floodSlosh);
        run("bucket cycles progress through scoop lift throw and finish a started stroke", GameSessionTests::bucketCycle);
        run("hotkey gating, Morning skip, sprint, Finish Day gate, skip day and bailing over the rail", WaveOneGameplayChecks::verify);
        run("objective tracker lists Morning, at sea and Ashore goals; the upgrades waypoint is Day 2 only", ObjectiveTrackerChecks::verify);
        run("hammer head lands on the repair spot at each strike", com.mariana.render.HammerStrikeChecks::verify);
        run("water jets conserve discharge and follow gravity to impact", com.mariana.render.WaterFlowChecks::verify);
        run("typhoon ingress counts only active rain time across a large step", GameSessionTests::rainAccounting);
        run("ocean inverse FFT matches direct inverse DFT", com.mariana.render.SpectralTransformChecks::verify);
        run("moored village boats ride the sea surface", com.mariana.render.VillageFloatChecks::verify);
        run("water LOD presets are validated and bounded",com.mariana.render.WaterLodChecks::verify);
        run("surf sky light follows the sky and crests change gently along their length", com.mariana.render.SurfLookChecks::verify);
        run("rain follows physical surfaces", com.mariana.render.WeatherChecks::verify);
        run("storm transitions flash before blending weather in both directions", com.mariana.render.WeatherTransitionChecks::verify);
        run("flood contour stays within actual runtime hull triangles", () -> com.mariana.render.BoatAssetChecks.main(new String[0]));
        run("realistic assets retain complete maps, valid geometry and rod coordinates", com.mariana.render.RealisticAssetChecks::verify);
        run("rarity prices increase and cheapest family fish are selected", GameSessionTests::rarityEconomy);
        run("legacy schema-2 settlement earnings are not repriced", GameSessionTests::legacyEconomy);
        run("five-fish meals and halved upgrade prices work together", GameSessionTests::easierEconomy);
        run("legacy targets, cash and purchases survive every checkpoint", GameSessionTests::legacyQuotaCheckpoints);
        run("short tutorial and deterministic passing showers", GameSessionTests::newPresentationRules);
        run("Day 5 builds from dry dawn into drizzle and a timed thunderstorm", GameSessionTests::dayFiveWeather);
        run("menu cursor warps cannot enter mouse look", GameSessionTests::cursorWarpFilter);
        run("fast captured mouse swipes are not discarded", GameSessionTests::fastMouseSwipe);
        run("menu resume cannot become a held fishing action", GameSessionTests::heldInputGate);
        run("five distinct days and valid progression data", GameSessionTests::dayConfiguration);
        run("state guards and immutable presentation snapshots", GameSessionTests::stateAndSnapshots);
        run("six active fish unlock cumulatively by day with seeded encounters", GameSessionTests::sixSpeciesDistribution);
        run("family fish reserved before surplus sale", GameSessionTests::familyReservation);
        run("day one Augustin script, shipped lines and time skip", AugustinVoiceChecks::verify);
        run("story triggers queue once and expose each line in order", StoryRunnerChecks::verify);
        run("Tasks and Artifacts: reach to the object, gaze anywhere on it, faint prompt, usable floor every Day", ReachChecks::verify);
        run("Artifact inspection: the eight held Artifacts, turning, tipping, zoom and settling", ArtifactInspectionChecks::verify);
        run("Day 1 Morning lets Carlo choose Tasks and gates the front door and Shore", StoryRunnerChecks::firstMorning);
        run("Days 2-5 Mornings: wake, Tasks, one Neighbour, the bangka, retry and reload at sea", StoryRunnerChecks::laterMornings);
        run("Morning Tasks and triggers never collide with the evening", StoryRunnerChecks::morningTriggersStayInTheMorning);
        run("House door travel, waiting and Day 1 arrival checkpoints", StoryRunnerChecks::houseDoorsAndArrivalSave);
        run("Left click skips cutscene lines after a guard", StoryRunnerChecks::skipLine);
        run("Every speaker has a voice blip and the samples ship", VoiceBlipsChecks::everySpeakerVoiced);
        run("Lines type out with a blip on every second letter", VoiceBlipsChecks::typingRules);
        run("Each voice keeps its own cadence", VoiceBlipsChecks::cadence);
        run("Every line stays up until it has typed out", VoiceBlipsChecks::linesOutlastTyping);
        run("Papa keeps busy on the bangka and only slides while walking", AugustinRoutineChecks::keepsBusy);
        run("Papa gives way to the child on the narrow deck", AugustinRoutineChecks::givesWay);
        run("Papa turns to the child to talk and plays gesture cues", AugustinRoutineChecks::facesWhoHeTalksTo);
        run("Papa drops his chores to watch a fish", AugustinRoutineChecks::watchesTheFish);
        run("Day 1 comes home before celebrating", () -> StoryRunnerChecks.ashoreOrder(1, "arrive-home", "birthday-at-home"));
        run("NPC cues follow house films and village conversations", StoryRunnerChecks::npcCues);
        run("Family home rooms, furniture and stage paths fit the floor plan", StoryRunnerChecks::housePlan);
        run("Cutscene camera paths and near planes clear the house and sea",
            com.mariana.render.CutsceneCameraChecks::verify);
        run("Day 2 dinner follows Maria preparing the meal", () -> StoryRunnerChecks.ashoreOrder(2, "dinner-news", "dinner-together"));
        run("shore checkpoints resume unfinished scenes without replaying finished dialogue", StoryRunnerChecks::resumeShoreDialogue);
        run("Day 3 landing leaves the village interactive", () -> StoryRunnerChecks.ashoreOrder(3));
        run("Day 4 catch-up leads to the weather handoff and blackout",
            () -> StoryRunnerChecks.ashoreOrder(4, "brothers-catch-up", "weather-handoff", "evening-blackout"));
        run("Day 3 neighbours talk only when prompted", StoryRunnerChecks::neighbours);
        run("Day 3 dialogue reacts to a landed tuna", StoryRunnerChecks::tunaReaction);
        run("Day 4 cuts off the TV before any warning", StoryRunnerChecks::weatherHandoff);
        run("present-day scripts reflect Papa's death", StoryRunnerChecks::papaAndMamaNames);
        run("Day 5 HUD and forecast keep the storm unnamed before the radio", StoryRunnerChecks::weatherBeforeRadio);
        run("Carlo walks bed to door to boat; house Tasks, bed gate and resume points", StoryRunnerChecks::houseWalk);
        run("session routes day start, catch, and shore to story scenes", GameSessionTests::storyEvents);
        run("Day 3 tuna is catchable and optional", GameSessionTests::tunaGoal);
        run("Day 4 unidentified fish is unique and survives a checkpoint", GameSessionTests::oddFish);
        run("Day 5 radio report leads to the good ending", GameSessionTests::radioEnding);
        run("Day 5 sunset without a radio leads to the bad ending", GameSessionTests::noRadioEnding);
        run("Good ending shows the report, title, then the epilogue on black", GameSessionTests::goodFilm);
        run("Bad ending shows the failed start, capsize, climb, prayer and fade in order", GameSessionTests::badFilm);
        run("Radio hatch stays shut until 60% of Day 5", GameSessionTests::radioHatchGate);
        run("Radio hatch needs a steady 1.5 s look in reach", GameSessionTests::radioHatchDwell);
        run("Radio hatch sight line hits only the flush lid", GameSessionTests::radioHatchSight);
        run("Good ending text has no em dashes", GameSessionTests::goodEndingText);
        run("day one Augustin model has its clips, acting bones and maps", com.mariana.render.AugustinModelChecks::verify);
        run("painted village cast resolves its models, animation tracks, skin palettes and maps", com.mariana.render.NpcModelChecks::verify);
        run("shipped character clips preserve joint limits and blend continuity", com.mariana.render.CharacterAnimationChecks::verify);
        run("pose harness rig axes: body frame, long axes and mirrored limits on every model", com.mariana.model.pose.PoseHarnessChecks::rigAxes);
        run("pose harness fuzz: 6,000 hostile inputs stay finite, inside limits, unstretched and speed-capped", com.mariana.model.pose.PoseHarnessChecks::fuzz);
        run("pose harness keeps knees and elbows from bending backward", com.mariana.model.pose.PoseHarnessChecks::hingeInversion);
        run("pose harness stops diagonal dislocations at shoulder, hip and ankle", com.mariana.model.pose.PoseHarnessChecks::diagonalDislocation);
        run("pose harness ignores hemisphere flips and eases teleports", com.mariana.model.pose.PoseHarnessChecks::hemisphereAndTeleport);
        run("pose harness pushes a hand out of the chest and head", com.mariana.model.pose.PoseHarnessChecks::selfCollision);
        run("pose gate passes sound clips and corrects only the listed ones", com.mariana.render.PoseGateChecks::shippedClips);
        run("pose gate hands the clip back on release", com.mariana.render.PoseGateChecks::releaseRestoresTheClip);
        run("Maria's chores through the pose gate stay finite and under 8 m/s", com.mariana.render.PoseGateChecks::mariaChoreSequence);
        run("character poses reach the screen only through the pose gate", com.mariana.render.PoseGateChecks::singleChokePoint);
        run("Bystanders keep village routes clear and the boat mechanic stays at the upgrade trigger", StoryRunnerChecks::bystanders);
        run("Day 3 Neighbours face the banner and talking to Mama is optional", StoryRunnerChecks::dayThreeHome);
        run("Maria does chores before and after breakfast, comes back for Carlo and holds film marks", NpcRoutineChecks::mariaMorningChores);
        run("Maria cooks before dinner, tidies after, talks where she stands and keeps clear of Vincent", NpcRoutineChecks::mariaAshoreChores);
        run("Bystanders and the mechanic vary by day, phase, rain and time and keep routes clear", NpcRoutineChecks::villageVariety);
        run("Neighbours do small chores by their marks and stop for Carlo", NpcRoutineChecks::neighbourChores);
        run("whole-fish allocation preserves maximum surplus value", GameSessionTests::optimalFamilyReservation);
        run("insufficient physical food cannot be replaced by money", GameSessionTests::foodShortage);
        run("wallet and upgrades reject invalid transactions", GameSessionTests::walletRules);
        run("repairs require free hands and water remains bounded", GameSessionTests::freeHands);
        run("leak inheritance behavior and patch completion", GameSessionTests::leakBehavior);
        run("boat balance geometry and water profile", com.mariana.render.BoatBalanceChecks::verify);
        run("five mixed-side wave impacts require held counterbalance", GameSessionTests::waveBehavior);
        run("emergency periods queue simultaneous and delayed disasters within daily caps", GameSessionTests::emergencyPeriods);
        run("fatal hazards identify the disaster and retry clears the failure", GameSessionTests::failureCauses);
        run("death cameras sink capsize collapse and black out by cause", com.mariana.render.DeathDirectorChecks::verify);
        run("underwater light dims in storm and at night and bends the sun into the window", com.mariana.render.UnderwaterLightChecks::verify);
        run("practice stages isolate selected-day progress and refuse campaign saves", GameSessionTests::practiceStages);
        run("shark warning, repeat bites and deliberate spear response", GameSessionTests::sharkBehavior);
        run("shark session guards, random encounter and dawn retry", GameSessionTests::sharkSession);
        run("shark packs respect caps, spacing and independent damage/hits", GameSessionTests::sharkPacks);
        run("sharks remain scheduled on Days 4 and 5", GameSessionTests::lateDaySharks);
        run("heat is a fatal status with shade recovery", GameSessionTests::heatBehavior);
        run("heatwaves are eligible on Days 1 through 4 and suppress rain", HeatwaveEligibilityChecks::verify);
        run("screen flood rises above seventy-five percent and follows bailing", com.mariana.render.ScreenFloodChecks::verify);
        run("home-row keys cycle without repeats until correctly pressed", ReactionKeyQueueChecks::verify);
        run("up to four leaks occupy randomized reachable inner hull positions", LeakPlacementChecks::verify);
        run("shade recovery requires putting the fishing line away", GameSessionTests::shadeRecoveryNeedsRest);
        run("overlapping heat and wave allow a feasible response", GameSessionTests::combinedHeatAndWave);
        run("typhoon water can be bailed and roof reduces ingress", GameSessionTests::typhoonBehavior);
        run("boat components improve their own systems", GameSessionTests::componentUpgrades);
        run("sunset shortage continues and records family consequences", GameSessionTests::sunsetFailure);
        run("village movement respects the shore, footprints and landing", GameSessionTests::villageWalking);
        run("foreshore meets sea level continuously and preserves land height", GameSessionTests::foreshoreHeight);
        run("village stop retains day and shop purchases on reload", GameSessionTests::villageCheckpoint);
        run("live settlement receipt groups fish and reconciles", GameSessionTests::homecomingReceipt);
        run("settlement is idempotent and completed days cannot replay", GameSessionTests::completedDayRules);
        run("shop prices, limits, and dawn transfer", GameSessionTests::shopRules);
        run("sinking restores current dawn and purchased equipment", GameSessionTests::retryCheckpoint);
        run("same seed and retry reproduce dawn and first catch", GameSessionTests::deterministicRetry);
        run("all five days can finish without a mandatory upgrade", GameSessionTests::fiveDayCampaign);
        run("midday save restores dawn rather than duplicating catches", GameSessionTests::middaySave);
        run("shop save preserves purchases and prevents duplicate sales", GameSessionTests::shopSave);
        run("victory persists and cannot reopen completed days", GameSessionTests::victorySave);
        run("legacy seven-species shop and victory saves retain purchases and cannot resell", GameSessionTests::sevenSpeciesSave);
        run("shortfall history saves and shapes later story", GameSessionTests::shortfallSave);
        run("all five days remain reachable with no income", GameSessionTests::shortfallCampaign);
        run("fatal heat retries dawn without changing family history", GameSessionTests::fatalHeatRetry);
        run("invalid saves and invalid time deltas are rejected safely", GameSessionTests::invalidInput);
        System.out.println("\n" + passed + " passed; " + failed + " failed.");
        if (failed != 0) throw new AssertionError(failed + " model test(s) failed");
    }

    private static void measuredFloor() {
        check(BoatDeck.contains(0,.4f), "Measured floor contains spawn");
        check(BoatDeck.contains(.35f,-2.8f), "Floor interior reachable");
        check(!BoatDeck.contains(.60f,0), "Benches excluded with player margin");
        check(!BoatDeck.contains(3.7f,0), "Float is not walking floor");
        check(!BoatDeck.contains(0,-5.5f), "Raised pointed end excluded");
        check(!BoatDeck.contains(Float.NaN,0), "Nonfinite position rejected");
    }

    private static void driveAnchors() {
        com.badlogic.gdx.utils.JsonValue a;
        try {
            a=new com.badlogic.gdx.utils.JsonReader().parse(java.nio.file.Files.readString(
                java.nio.file.Path.of("assets/source/boat/drive-anchors.json")));
        } catch(java.io.IOException e) { throw new AssertionError("drive anchors unreadable",e); }
        float[] engine=a.get("engine").asFloatArray(), jerrycan=a.get("jerrycan").asFloatArray(),
            crate=a.get("crate").asFloatArray(), hub=a.get("propeller_hub").asFloatArray();
        equal(a.getFloat("floor_y"),BoatDeck.FLOOR_Y,1e-4f,"Drive line on the measured floor");
        equal(engine[0],BoatDeck.ENGINE_X,1e-4f,"Engine x on its bed");
        equal(engine[1],BoatDeck.ENGINE_Y,1e-4f,"Engine y on its bed");
        equal(engine[2],BoatDeck.ENGINE_Z,1e-4f,"Engine z on its bed");
        equal(jerrycan[0],BoatDeck.JERRYCAN_X,1e-4f,"Jerrycan x at the hose");
        equal(jerrycan[1],BoatDeck.JERRYCAN_Y,1e-4f,"Jerrycan y at the hose");
        equal(jerrycan[2],BoatDeck.JERRYCAN_Z,1e-4f,"Jerrycan z at the hose");
        equal(crate[0],BoatDeck.CRATE_X,1e-4f,"Crate x beside the hose");
        equal(crate[1],BoatDeck.CRATE_Y,1e-4f,"Crate y on the stern deck");
        equal(crate[2],BoatDeck.CRATE_Z,1e-4f,"Crate z beside the hose");
        equal(a.getFloat("crate_pitch_deg"),BoatDeck.CRATE_PITCH,1e-4f,"Crate follows the deck");
        equal(hub[0],BoatDeck.PROPELLER_X,1e-4f,"Propeller x on the shaft");
        equal(hub[1],BoatDeck.PROPELLER_Y,1e-4f,"Propeller y on the shaft");
        equal(hub[2],BoatDeck.PROPELLER_Z,1e-4f,"Propeller z on the shaft");
        equal(a.getFloat("shaft_tilt_deg"),BoatDeck.SHAFT_TILT,.01f,"Propeller spins about the shaft");
        check(BoatDeck.PROPELLER_Y+.15f< -BoatDeck.DRAFT,"Propeller fully under the waterline");
    }

    private static void sweptWalking() {
        var edge=BoatDeck.move(0,0,10,2);
        check(BoatDeck.contains(edge.x(),edge.z())&&edge.z()>1.9f,"Slide along rail");
        var engine=BoatDeck.move(0,2.8f,0,8);
        check(BoatDeck.contains(engine.x(),engine.z())&&engine.z()<3.15f,"Cannot tunnel through engine");
        for(float x=BoatDeck.MIN_X;x<=BoatDeck.MAX_X;x+=.05f)check(!BoatDeck.contains(x,3.30f),"Engine is the walk's end wall");
        check(BoatDeck.contains(WaveHazard.BRACE_X,WaveHazard.BRACE_Z),"Brace on measured floor");
        for(float z=-2.8f;z<=3.1f;z+=.1f) check(BoatDeck.contains(0,z),"Continuous station route");
    }

    @SuppressWarnings("unchecked") private static void sharkWaveOverlap() throws Exception {
        var spawn=GameSession.class.getDeclaredMethod("spawnHazard",int.class);spawn.setAccessible(true);
        var introduced=GameSession.class.getDeclaredField("introduced");introduced.setAccessible(true);
        int sharkFollowers=0,waveFollowers=0;
        for(int seed=1;seed<=600;seed++) {
            GameSession wave=new GameSession(seed);wave.startPracticeDay(4);wave.startDay();wave.developerSpawn(Hazard.Type.WAVE);
            ((java.util.Set<Hazard.Type>)introduced.get(wave)).addAll(java.util.EnumSet.allOf(Hazard.Type.class));
            spawn.invoke(wave,1);
            if(wave.hazards().stream().anyMatch(h->h.type()==Hazard.Type.SHARK))sharkFollowers++;
            GameSession shark=new GameSession(seed);shark.startPracticeDay(4);shark.startDay();shark.developerSpawn(Hazard.Type.SHARK);
            ((java.util.Set<Hazard.Type>)introduced.get(shark)).addAll(java.util.EnumSet.allOf(Hazard.Type.class));
            spawn.invoke(shark,1);
            if(shark.hazards().stream().anyMatch(h->h.type()==Hazard.Type.WAVE))waveFollowers++;
        }
        check(sharkFollowers>0&&sharkFollowers<120,"Sharks can follow waves, but do so in fewer than one in five selections");
        check(waveFollowers>0&&waveFollowers<120,"Waves can follow sharks, but do so in fewer than one in five selections");
    }

    private static void bowRepairs() {
        GameSession game=new GameSession(92);
        game.boat().damageHull(50);
        check(!game.repairHull(1,0,-2.7f),"Cannot repair before the day begins");
        game.startDay();
        float before=game.durability();
        check(!game.repairHull(1,0,0)&&!game.repairHull(1,0,-4),"Must stand on the reachable bow deck");
        check(!game.repairHull(Float.NaN,0,-2.7f)&&!game.repairHull(-1,0,-2.7f),"Reject invalid repair durations");
        check(game.repairHull(4,0,-2.7f),"Bow maintenance works at twice the previous rate");
        equal(game.durability(),before+10,.001f,"Restoring five hull points requires four seconds");
        check(game.beginCast(0,-2.7f,false),"Begin fishing at bow");
        check(!game.repairHull(1,0,-2.7f),"Fishing owns both hands");
        game.cancelFishing();
        game.developerPreviewHazard(Hazard.Type.WAVE);game.braceWave(true);
        check(!game.repairHull(1,0,-2.7f),"Bracing owns both hands");
        game.braceWave(false);
        game.repairHull(100,0,-2.7f);
        equal(game.durability(),100,.001f,"Repairs never exceed full durability");
        check(!game.repairHull(1,0,-2.7f),"Full hull needs no more repairs");
    }

    private static void livingFish() {
        Ocean a=new Ocean(27),b=new Ocean(27);
        int population=a.fish().size();
        check(population>=6&&population<=24,"Six small schools at dawn");
        check(a.fish().equals(b.fish()),"Seeded groups reproducible");
        check(!a.fish().equals(new Ocean(28).fish()),"Different seeds place schools in different locations");
        var dawn=a.fish();
        check(dawn.stream().anyMatch(f->Math.hypot(f.x(),f.z())<8.8f),"Some fish spawn closer to the boat");
        var firstSchool=dawn.stream().filter(f->Math.hypot(f.x()-dawn.get(0).x(),f.z()-dawn.get(0).z())<1.5f).toList();
        var grouped=new java.util.HashSet<Integer>();
        int schools=0;
        for(var fish:dawn)if(!grouped.contains(fish.id())) {
            var neighbors=dawn.stream().filter(f->Math.hypot(f.x()-fish.x(),f.z()-fish.z())<1.5f).toList();
            check(neighbors.size()>=1&&neighbors.size()<=4,"Each fishing spot has one to four fish");
            for(var neighbor:neighbors)grouped.add(neighbor.id());
            schools++;
        }
        check(schools==6,"Schools are separated around the hull");
        for(int i=0;i<100;i++) {
            var previous=a.fish();a.update(.05f);b.update(.05f);
            for(int j=0;j<population;j++)check(Math.hypot(a.fish().get(j).x()-previous.get(j).x(),
                a.fish().get(j).z()-previous.get(j).z())<=.0451f,"Roaming fish move smoothly");
        }
        check(a.fish().equals(b.fish())&&!a.fish().equals(dawn),"Seeded fish swim");
        check(a.fish().stream().map(FishView::id).distinct().count()==population,"Stable unique identities");
        for(FishView f:a.fish())check(Math.abs(f.x())>4.5f||Math.abs(f.z())>6.9f,"Fish beyond measured hull and floats");
        expect(UnsupportedOperationException.class,()->a.fish().clear());

        for(FishView fish:firstSchool)a.remove(fish.id());
        a.update(4f);
        var replacements=a.fish().stream().filter(f->f.id()>population).toList();
        check(!replacements.isEmpty(),"Empty school renews");
        check(replacements.stream().allMatch(f->firstSchool.stream().allMatch(old->Math.hypot(old.x()-f.x(),old.z()-f.z())>2)),
            "An exhausted spot relocates instead of immediately repeating");
        for(int i=0;i<9;i++)a.update(4f);
        check(a.fish().size()==population,"Renewal refills the rolled school capacities");
        check(a.fish().stream().noneMatch(f->firstSchool.stream().anyMatch(old->old.id()==f.id())),
            "Replacement fish receive new identities");
    }

    private static void chargedCast() {
        FishingLine line=new FishingLine(new Ocean(27),new FishingRod());
        check(line.begin(0,.4f),"Begin on measured floor");line.update(.6f);
        check(line.view().charge()==.5f,"Half hold is half charge");
        check(line.release(-1,-.3f,0,true),"Valid water aim releases");
        equal(line.view().baitX(),-8,.001f,"Half charge sets eight meter range");
        check(!line.release(1,-.3f,0,true),"Release occurs once");
        line.cancel();line.begin(0,.4f);line.update(3);
        check(line.release(-1,-.8f,0,true),"Full charge releases");
        equal(line.view().baitX(),-11.5f,.001f,"Pitch does not override full range");
        line.cancel();line.begin(0,.4f);line.update(.6f);
        check(line.release(0,1,-1,true)&&line.view().state()==FishingState.CASTING,"Sky aim still throws toward the ocean");
        equal(line.view().baitZ(),-7.6f,.001f,"Upward pitch preserves charged range");
        line.cancel();line.begin(0,.4f);line.update(1.2f);
        check(line.release(0,1,0,true),"Straight-up aim retains a forward cast");
        line.cancel();
        line.begin(0,.4f);check(!line.release(Float.NaN,-1,1,true),"Nonfinite aim rejected");
        line.begin(0,.4f);check(!line.release(1,-.3f,0,false),"Obstructed aim rejected");
        check(!line.begin(3,0),"Cannot cast from water");
    }

    private static void fishContact() {
        Ocean ocean=new Ocean(27);FishingLine line=castAtLivingFish(ocean);
        int approached=-1;float previousX=0,previousZ=0;boolean sawApproach=false;
        for(int i=0;i<300&&line.view().state()!=FishingState.BITE;i++) {
            ocean.update(.05f);line.update(.05f);
            var view=line.view();
            if(view.state()==FishingState.APPROACH) {
                FishView f=ocean.fish().stream().filter(v->v.id()==view.fishId()).findFirst().orElseThrow();
                if(sawApproach)check(Math.hypot(f.x()-previousX,f.z()-previousZ)<=.055,"Approach cannot teleport");
                else approached=f.id();
                sawApproach=true;previousX=f.x();previousZ=f.z();
            }
        }
        check(sawApproach&&line.view().state()==FishingState.BITE,"Actual approach precedes bite");
        check(line.view().fishId()==approached,"Same fish identity bites");
        FishView biting=ocean.find(approached).view();
        check(Math.hypot(biting.x()-line.view().baitX(),biting.z()-line.view().baitZ())<.03,"Bait must reach the fish's mouth contact distance");
        check(line.takeCatch()==null,"Biting alone never grants catch");
        Ocean empty=new Ocean(27);for(FishView f:empty.fish())empty.remove(f.id());
        FishingLine none=new FishingLine(empty,new FishingRod());none.begin(0,.4f);none.update(.6f);none.release(-1,-.3f,0,true);
        for(int i=0;i<300;i++)none.update(.05f);
        check(none.view().fishId()==-1&&none.takeCatch()==null,"Zero living fish cannot bite or catch");
    }

    private static FishingLine biteLine(Ocean ocean) {
        FishingLine line=castAtLivingFish(ocean);
        for(int i=0;i<300&&line.view().state()!=FishingState.BITE;i++) {ocean.update(.05f);line.update(.05f);}
        check(line.view().state()==FishingState.BITE,"Bite fixture uses actual swimming approach");return line;
    }
    private static FishingLine castAtLivingFish(Ocean ocean) {
        FishView fish=ocean.fish().get(0);
        float originZ=Math.max(BoatDeck.MIN_Z,Math.min(BoatDeck.ENGINE_Z-BoatDeck.ENGINE_HALF_Z-.04f,fish.z()));
        float distance=(float)Math.hypot(fish.x(),fish.z()-originZ);
        FishingLine line=new FishingLine(ocean,new FishingRod());
        check(line.begin(0,originZ),"Cast fixture starts on the deck");
        line.update((distance-4.5f)/7f*1.2f);
        check(line.release(fish.x(),-.3f,fish.z()-originZ,true),"Cast fixture targets a visible roaming fish");
        return line;
    }
    private static void fishFight() {
        Ocean ocean=new Ocean(27);FishingLine line=biteLine(ocean);
        int id=line.view().fishId();Fish.Species species=line.view().species();
        check(line.hook(FishingChallenge.Mode.TENSION,0)&&line.view().state()==FishingState.HOOKED,"Fresh response hooks bitten fish");
        check(!line.hook(FishingChallenge.Mode.TENSION,0),"Extra hooks cannot duplicate ownership");
        float start=line.view().distance();
        float x=line.view().baitX(),z=line.view().baitZ();
        line.reel(true);line.update(.2f);check(line.view().distance()<start&&line.view().tension()>.3f,"Reeling pulls fish and loads line");
        check(line.view().baitX()==x&&line.view().baitZ()==z,"The fish fights near the original bait position");
        line.reel(false);line.update(.05f);
        check(ocean.find(id).view().activity()==FishView.Activity.HOOKED,"Releasing the reel keeps the fish hooked and detailed");
        for(int i=0;i<600&&line.view().state()==FishingState.HOOKED;i++) {
            line.reel(line.view().tension()<.65f);ocean.update(.05f);line.update(.05f);
        }
        check(line.view().state()==FishingState.NONE,"Winning ends the fight on the same step");
        Fish landed=line.takeCatch();
        check(landed!=null&&landed.id()==id&&landed.species()==species,"Same identified fish lands");
        check(ocean.find(id)==null&&line.takeCatch()==null,"One authoritative fish removed and awarded once");
    }

    private static void fishingLosses() {
        for(int mode=0;mode<4;mode++) {
            Ocean ocean=new Ocean(27);
            FishingLine line=biteLine(ocean);
            int id=line.view().fishId();
            if(mode==0)line.update(2);
            else if(mode==1) {line.hook(FishingChallenge.Mode.TENSION,0);line.reel(true);line.update(4);}
            else if(mode==2) {line.hook(FishingChallenge.Mode.TENSION,0);line.reel(false);line.update(5);}
            else {line.hook(FishingChallenge.Mode.TENSION,0);line.cancel();}
            check(line.view().state()==FishingState.NONE&&line.takeCatch()==null,"Loss mode "+mode+" clears bait without reward");
            check(ocean.find(id)!=null&&ocean.find(id).activity==FishView.Activity.SWIMMING,"Escaped fish remains alive and unlocked");
        }
        Ocean empty=new Ocean(27);for(FishView f:empty.fish())empty.remove(f.id());
        FishingLine noBite=new FishingLine(empty,new FishingRod());noBite.begin(0,.4f);noBite.update(.6f);noBite.release(-1,-.3f,0,true);
        noBite.update(20);check(noBite.view().state()==FishingState.NONE&&noBite.takeCatch()==null,"No-bite wait bounded");
    }

    private static void fishingChallenges() {
        FishingLine tap=biteLine(new Ocean(27));
        check(tap.hook(FishingChallenge.Mode.SINGLE_TAP,0)&&!tap.press(FishingChallenge.Control.USE)
            &&tap.view().challenge().presses()==0,"Mouse click cannot advance a Space challenge");
        check(tap.press(FishingChallenge.Control.SPACE)&&tap.takeCatch()!=null,"One Space tap lands the fish");

        FishingLine slackRegular=biteLine(new Ocean(27)),slackFine=biteLine(new Ocean(27));
        slackRegular.hook(FishingChallenge.Mode.TENSION,0);slackFine.hook(FishingChallenge.Mode.FINE_TENSION,0);
        slackRegular.update(2.5f);slackFine.update(2.5f);
        check(slackRegular.view().state()==FishingState.NONE&&slackFine.view().state()==FishingState.HOOKED,
            "Fine tension gives two extra seconds to correct slack");
        slackFine.update(3f);check(slackFine.view().state()==FishingState.NONE,"Fine tension still loses an unattended fish");
        FishingChallenge clicks=FishingChallenge.of(FishingChallenge.Mode.MASH,0,0);
        clicks.press(FishingChallenge.Control.SPACE);check(clicks.view().presses()==0,"Space cannot advance rapid clicks");
        for(int i=0;i<6;i++)check(clicks.press(FishingChallenge.Control.USE)==(i==5?FishingChallenge.Outcome.WON:FishingChallenge.Outcome.WAITING),"Six click edges win rapid clicks");
        FishingLine regular=biteLine(new Ocean(27)),fine=biteLine(new Ocean(27));
        regular.hook(FishingChallenge.Mode.TENSION,0);fine.hook(FishingChallenge.Mode.FINE_TENSION,0);
        regular.reel(true);fine.reel(true);regular.update(.5f);fine.update(.5f);
        check(fine.view().tension()<regular.view().tension()&&fine.view().tension()>.32f,"Fine tension moves more slowly");
        equal(regular.view().challenge().targetEnd()-regular.view().challenge().targetStart(),.35f,.0001f,
            "Normal tension target is half the previous width");
        equal(fine.view().challenge().targetEnd()-fine.view().challenge().targetStart(),.175f,.0001f,
            "Fine tension target is half the normal width");
        float firstStart=fine.view().challenge().targetStart();
        fine.reel(fine.view().tension()<(fine.view().challenge().targetStart()+fine.view().challenge().targetEnd())*.5f);
        fine.update(.1f);
        check(fine.view().challenge().elapsed()>.5f&&fine.view().challenge().targetStart()!=firstStart,
            "Fine tension advances the moving band during the fight");
        String keys=FishingChallenge.REACTION_KEYS.stream().map(FishingChallenge.Control::label).collect(java.util.stream.Collectors.joining());
        check(keys.equals("ASDFGHJKL"),"Reaction keys are the home-row letters only");

        GameSession game=new GameSession(27);
        game.startDay();
        catchOne(game);
        var modesBySpecies=new EnumMap<Fish.Species,java.util.EnumSet<FishingChallenge.Mode>>(Fish.Species.class);
        for(int attempt=0;attempt<10;attempt++) {
            check(castNear(game,game.fish().get(0).id()),"Repeat cast for random challenge");
            awaitStrike(game);
            FishingView fishing=game.fishing();
            FishingChallenge.Mode mode=fishing.challenge().mode();
            modesBySpecies.computeIfAbsent(fishing.species(),species->java.util.EnumSet.noneOf(FishingChallenge.Mode.class)).add(mode);
            game.cancelFishing();
        }
        check(modesBySpecies.values().stream().anyMatch(seen->seen.size()>1),"The same species can give different challenges");
        modesBySpecies.forEach((species,seen)->check(species.fight().modes().containsAll(seen),species+" only gives its own fights"));
    }

    private static void legacyFishingLosses() {
        for(FishingChallenge.Mode mode:List.of(FishingChallenge.Mode.MASH,FishingChallenge.Mode.RANDOM_KEY,
            FishingChallenge.Mode.TIMING,FishingChallenge.Mode.ALTERNATE,FishingChallenge.Mode.RHYTHM)) {
            Ocean ocean=new Ocean(27);
            FishingLine line=biteLine(ocean);
            int id=line.view().fishId();
            check(line.hook(mode,0),"Fish hooked for "+mode);
            switch(mode) {
                case RANDOM_KEY -> line.press(FishingChallenge.REACTION_KEYS.stream()
                    .filter(key->key!=line.view().challenge().nextInput()).findFirst().orElseThrow());
                case ALTERNATE -> line.press(FishingChallenge.Control.RIGHT);
                case TIMING -> line.press(FishingChallenge.Control.USE);
                case MASH -> {line.reel(true);line.update(3.2f);}
                case RHYTHM -> line.update(4.3f);
                default -> throw new AssertionError(mode);
            }
            check(line.view().state()==FishingState.NONE&&line.takeCatch()==null,"Wrong or missing input fails "+mode);
            check(ocean.find(id).activity==FishView.Activity.SWIMMING,"Failed challenge releases the fish");
        }
    }

    private static void rhythmRebounds() {
        FishingChallenge rhythm=FishingChallenge.of(FishingChallenge.Mode.RHYTHM,0,0);
        check(rhythm.view().beats().equals(List.of(.2f,.4f,.6f,.8f)),"Every rhythm band is available from the start");
        check(rhythm.update(1.37f)==FishingChallenge.Outcome.WAITING,"Missing the first pass leaves time for another pass");
        float marker=rhythm.view().marker();
        rhythm.update(.01f);
        check(rhythm.view().marker()<marker,"The marker returns left after reaching the right edge");
        for(int i=0;i<4;i++) {
            check(rhythm.view().beats().size()==4-i,"Only completed rhythm bands disappear");
            var result=rhythm.press(FishingChallenge.Control.USE);
            check(result==(i==3?FishingChallenge.Outcome.WON:FishingChallenge.Outcome.WAITING),"Each remaining band is completed once on the return pass");
            if(i<3)rhythm.update(.23f);
        }
        check(rhythm.view().beats().isEmpty(),"All completed bands are hidden");
        FishingChallenge waiting=FishingChallenge.of(FishingChallenge.Mode.RHYTHM,0,0);
        check(waiting.update(2.3f)==FishingChallenge.Outcome.WAITING,"An untouched rhythm survives a complete round trip");
        marker=waiting.view().marker();waiting.update(.18f);
        check(waiting.view().marker()>marker,"The marker rebounds to the right again");
        check(waiting.update(2f)==FishingChallenge.Outcome.TIMEOUT,"The finite rhythm timer still ends an unfinished challenge");
    }

    private static void castInput() {
        FishingButtons b=new FishingButtons();
        check(b.pollCast(true).pressed(),"First physical press begins charge");
        check(b.pollCast(true).held()&&!b.pollCast(true).pressed(),"Hold has no repeated press");
        check(b.pollCast(false).released()&&!b.pollCast(false).released(),"Release fires once");
        b.blockUntilRelease();check(!b.pollCast(true).held(),"Menu-closing hold blocked");
        check(!b.pollCast(false).released(),"Menu release never launches bait");
        check(b.pollCast(true).pressed(),"Fresh press works after release");
    }

    private static void sessionCast() {
        GameSession game=new GameSession(27);
        check(!game.beginCast(0,.4f,true),"Story blocks casting");game.startDay();
        check(game.beginCast(0,.4f,true),"Playing session accepts measured-deck charge");game.cancelFishing();
        game.developerPreviewHazard(Hazard.Type.WAVE);
        game.braceWave(true);
        check(!game.beginCast(0,.4f,true),"Bracing blocks charge");
        game.braceWave(false);
        check(game.beginCast(0,.4f,true),"Releasing the rails frees the rod");
    }

    private static void dogRetirement() {
        check(java.util.Arrays.stream(GameSession.class.getMethods()).noneMatch(m->m.getName().equals("dog")||m.getName().equals("petDog")),"No active dog interactions or spotting");
        WaveHazard wave=new WaveHazard(1,5,1);
        HazardContext context=new HazardContext(new Boat(),text->{});
        wave.update(4.5f,context,false);
        equal(wave.severity(),.20f,.001f,"A failed crest adds twenty percent hidden tilt");
    }
    private static void stationReach() {
        float sternReachZ = 3.1f;
        check(BoatDeck.contains(0, sternReachZ), "The floor beside the engine remains walkable");
        check(Math.hypot(BoatDeck.CATCH_BUCKET_X, BoatDeck.CATCH_BUCKET_Z - sternReachZ) < GameSession.BIRD_SHOO_RANGE,
            "Raised-stern catch bucket stays within shoo reach from the end of the walk");
        check(BoatDeck.bailingPoint(.35f,0)&&BoatDeck.shade(0,1.4f),"Bailing and shade within corridor");
        check(!BoatDeck.shade(0,-1)&&!BoatDeck.shade(0,.12f)&&BoatDeck.shade(0,.4f)
            &&BoatDeck.shade(0,3.8f)&&!BoatDeck.shade(0,4.09f),"Shade follows shortened canopy after boat yaw");
        GameSession game=new GameSession(27);game.startPracticeDay(5);game.startDay();game.spawnSharkPack();
        for(HazardView h:game.hazards())check(BoatDeck.contains(Math.copySign(.35f,h.x()),h.z())
            &&Math.hypot(h.x()-Math.copySign(.35f,h.x()),0)<GameSession.SPEAR_RANGE,"Sharks reachable from actual deck");
    }
    private static void floodSurface() {
        for(float z=-3;z<=4;z+=.125f) {
            float old=0;
            for(float f=0;f<=1;f+=.025f) {
                float width=com.mariana.render.FloodSurface.halfWidth(z,f);
                check(width>.4f&&width<.84f,"Flood contained within measured hull, never floats");
                float h=com.mariana.render.FloodSurface.height(f,2,.9f,width,z);
                check(h>old&&h>=BoatDeck.FLOOR_Y&&h<=1.29f,"Monotonic surface reaches inside rails");old=h;
            }
        }
        equal(com.mariana.render.FloodSurface.height(1,0,0,0,0),1.28f,.001f,"Full flood reaches the gunwale");
        check(com.mariana.render.FloodSurface.halfWidth(-4.5f,.5f)==0,"Flood stops inside end bulkheads");
    }
    private static void floodFootprint() throws Exception {
        var radius=com.mariana.render.FloodSurface.class.getMethod("poolRadius",float.class);
        float dry=(float)radius.invoke(null,0f), shallow=(float)radius.invoke(null,.01f);
        float medium=(float)radius.invoke(null,.25f), full=(float)radius.invoke(null,1f);
        check(dry==0f,"Dry hull has no pool");
        check(shallow>0f&&shallow<medium&&medium<full,"Pool expands as water accumulates");
        check(full<=1f,"Pool remains inside the hull footprint");
    }
    private static void floodSlosh() throws Exception {
        Class<?> type=Class.forName("com.mariana.render.HullWaterMotion");
        Object motion=type.getConstructor().newInstance();
        var advance=type.getMethod("advance",float.class,float.class,float.class);
        var x=type.getMethod("slopeX");
        advance.invoke(motion,.01f,.2f,0f);
        float initial=(float)x.invoke(motion);
        for(int i=0;i<180;i++)advance.invoke(motion,1f/60f,.2f,0f);
        float settled=(float)x.invoke(motion);
        check(Math.abs(initial)<Math.abs(settled)*.1f,"Slosh responds gradually rather than snapping");
        check(settled<-.05f&&settled>-.25f,"Water leans opposite the boat tilt");
        for(int i=0;i<360;i++)advance.invoke(motion,1f/60f,0f,0f);
        check(Math.abs((float)x.invoke(motion))<.002f,"Water settles when tilt is removed");
    }
    private static void bucketCycle() throws Exception {
        Class<?> type=Class.forName("com.mariana.render.BucketCycle");
        Object cycle=type.getConstructor().newInstance();
        var advance=type.getMethod("advance",float.class,boolean.class);
        var phase=type.getMethod("phase");
        var scoopStarted=type.getMethod("scoopStarted");
        var pourStarted=type.getMethod("pourStarted");
        advance.invoke(cycle,.3f,true);
        float scoop=(float)phase.invoke(cycle);
        check((boolean)scoopStarted.invoke(cycle)&&!(boolean)pourStarted.invoke(cycle),"First scoop cues once before the throw");
        advance.invoke(cycle,.5f,true);
        float throwing=(float)phase.invoke(cycle);
        check(!(boolean)scoopStarted.invoke(cycle)&&(boolean)pourStarted.invoke(cycle),"Pour cues at the start of water release");
        check(scoop>0&&scoop<.4f&&throwing>.5f&&throwing<1f,"Held bailing progresses through distinct phases");
        check(Boolean.TRUE.equals(advance.invoke(cycle,.4f,true)),"Each thrown bucket emits an ocean impact");
        check(!(boolean)pourStarted.invoke(cycle),"The returning bucket does not repeat the pour cue");
        advance.invoke(cycle,.1f,true);
        check((boolean)scoopStarted.invoke(cycle)&&!(boolean)pourStarted.invoke(cycle),"Holding bailing cues the next scoop");
        advance.invoke(cycle,0f,true);
        check(!(boolean)scoopStarted.invoke(cycle)&&!(boolean)pourStarted.invoke(cycle),"A stationary frame does not replay water cues");
        var running=type.getMethod("running");
        float held=(float)phase.invoke(cycle);
        advance.invoke(cycle,.1f,false);
        check((boolean)running.invoke(cycle)&&(float)phase.invoke(cycle)>held,"Releasing mid-stroke finishes the scoop and throw");
        advance.invoke(cycle,2f,false);
        check(!(boolean)running.invoke(cycle)&&(float)phase.invoke(cycle)==0f,"Once the stroke wraps the bucket rests");
        advance.invoke(cycle,.1f,false);
        check(!(boolean)scoopStarted.invoke(cycle)&&!(boolean)pourStarted.invoke(cycle),"An inactive bucket stays silent");
        advance.invoke(cycle,.3f,true);
        type.getMethod("reset").invoke(cycle);
        check(!(boolean)running.invoke(cycle)&&(float)phase.invoke(cycle)==0f,"Putting the bucket away stops at once");
    }
    @SuppressWarnings("unchecked")
    private static List<Hazard> activeHazardList(GameSession game) throws ReflectiveOperationException {
        var field=GameSession.class.getDeclaredField("activeHazards");field.setAccessible(true);
        return (List<Hazard>)field.get(game);
    }

    private static void rainAccounting() throws Exception {
        Boat one=new Boat(),many=new Boat();
        TyphoonHazard a=new TyphoonHazard(1,5),b=new TyphoonHazard(1,5);
        a.update(10,new HazardContext(one,s->{}),false);
        HazardContext context=new HazardContext(many,s->{});
        for(int i=0;i<100;i++)b.update(.1f,context,false);
        equal(one.flood(),10.5f,.01f,"Five warning seconds produce no water");
        equal(one.flood(),many.flood(),.02f,"No duplicated rain across warning boundary");
        equal(one.durability(),99.5f,.01f,"Wear uses the same active seconds");
        GameSession showers=new GameSession(5234);showers.startDay();
        float expected=0;
        for(int i=0;i<400;i++) {
            showers.tick(.1f,0,1.4f,true);
            expected+=.35f*showers.rainIntensity()*.1f;
        }
        check(expected>0,"Passing showers occur in fixture");
        equal(showers.flood(),expected,.002f,"Visible passing showers fill the boat");
        GameSession storm=new GameSession(5234);storm.startPracticeDay(5);storm.startDay();
        for(int i=0;i<910;i++) {
            for(var h:storm.hazards())if(h.type()==Hazard.Type.LEAK)storm.patchLeak(h.id(),.1f);
            storm.tick(.1f,0,1.4f,true);
        }
        var active=activeHazardList(storm);
        active.removeIf(h->h.type()==Hazard.Type.TYPHOON);
        storm.boat().resetWater();
        storm.tick(2f,0,1.4f,true);
        equal(storm.flood(),.35f*.95f*2,.002f,"Day 5 background rain fills the boat without a hazard");
        storm.boat().resetWater();storm.developerSpawn(Hazard.Type.TYPHOON);
        storm.tick(10f,0,1.4f,true);
        equal(storm.flood(),10.5f,.02f,"Active typhoon fills the boat once without duplicate background ingress");

    }
    private static boolean castNear(GameSession game,int id) {
        FishView f=game.fish().stream().filter(v->v.id()==id).findFirst().orElse(null);
        if(f==null)return false;
        float z=Math.max(BoatDeck.MIN_Z,Math.min(BoatDeck.ENGINE_Z-BoatDeck.ENGINE_HALF_Z-.04f,f.z()));
        if(!game.beginCast(0,z,BoatDeck.shade(0,z)))return false;
        float d=(float)Math.hypot(f.x(),f.z()-z);
        game.tick(Math.max(.001f,(d-4.5f)/7f*1.2f),0,z,BoatDeck.shade(0,z));
        return game.releaseCast(f.x(),-.3f,f.z()-z,true);
    }

    private static void rarityEconomy() {
        check(Fish.Species.SMALL.legacyPrice()==50 && Fish.Species.MEDIUM.legacyPrice()==100
            && Fish.Species.LARGE.legacyPrice()==250, "Old saves keep the rarity prices");
        // Typical weights: sprat 30 g (PHP 4), bream 450 g (PHP 90), trevally 1550 g (PHP 403).
        check(Fish.Species.SMALL.saleValue()==4 && Fish.Species.MEDIUM.saleValue()==90
            && Fish.Species.LARGE.saleValue()==403, "Fish sell by the kilo");
        List<Fish> fish=List.of(new Fish(1,Fish.Species.LARGE),new Fish(2,Fish.Species.MEDIUM),new Fish(3,Fish.Species.SMALL));
        Settlement result=SettlementPlanner.plan(fish,10,0);
        check(result.reservedFish().equals(List.of(fish.get(2))) && result.saleIncome()==493, "Cheapest feeds family despite later catch id");
        Settlement shortage=SettlementPlanner.plan(fish,10_000,0);
        check(shortage.reservedFish().size()==3 && shortage.saleIncome()==0, "Rare fish also feed family when needed");
    }

    private static void legacyEconomy() throws IOException {
        Path file=Files.createTempFile("fifth-tide-legacy-economy", ".properties");
        try {
            GameSession original=successfulFirstDay(12);original.save(file);
            Properties data=new Properties();
            try(InputStream in=Files.newInputStream(file)){data.load(in);}
            data.remove("economy");
            // An economy-1 save counted whole fish: three fed the family and the rest sold at PHP 100 each.
            List<Fish> all=new ArrayList<>(original.settlement().reservedFish());all.addAll(original.settlement().soldFish());
            check(all.size()>3,"Legacy fixture has fish to sell");
            data.setProperty("reserved", encodeTestFish(all.subList(0,3)));
            data.setProperty("sold", encodeTestFish(all.subList(3,all.size())));
            data.setProperty("family","1:3:3:0");
            data.remove("settlement.billsDue");data.remove("settlement.billsPaid");
            int sales=all.size()-3;
            data.setProperty("coins",Integer.toString(sales*100));
            data.setProperty("settlement.balance",Integer.toString(sales*100));
            try(OutputStream out=Files.newOutputStream(file)){data.store(out,"legacy fixture");}
            GameSession old=GameSession.load(file);
            check(old.coins()==sales*100 && old.settlement().saleIncome()==sales*100, "Legacy settled prices preserved");
            old.save(file);GameSession again=GameSession.load(file);
            check(again.settlement().equals(old.settlement()), "Legacy income survives another save/load");
            again.settle();check(again.coins()==sales*100,"Old catch cannot sell twice");
        } finally {Files.deleteIfExists(file);}
    }

    private static void easierEconomy() {
        GameSession game = new GameSession(441);
        game.startDay();
        for (int i = 0; i < 5; i++) catchOne(game);
        playDay(game, false);
        Settlement meal = game.settle();
        int landed = meal.reservedFish().stream().mapToInt(Fish::grams).sum() + meal.soldFish().stream().mapToInt(Fish::grams).sum();
        check(meal.foodRequired() == 400 && landed >= 400 && meal.success() && meal.foodReserved() >= 400,
            "Five real catches feed the family on Day 1 (0.4 kg for Mama)");
        check(meal.soldFish().size() + meal.reservedFish().size() == 5 && meal.billsDue() == 0 && game.coins() == meal.saleIncome(),
            "Surplus earns money and Day 1 has no bills");
        check(game.beginNextDay() && game.need().foodGrams() == 600 && game.need().bills() == 110, "Day 2 needs 0.6 kg for Mama and Carlo, and fuel and ice");
        int[][] costs = {{600,1100},{700,1250},{450,800},{400,700},{500,900}};
        for (UpgradeId id : UpgradeId.values()) {
            check(id.costAtLevel(0) == costs[id.ordinal()][0]
                && id.costAtLevel(1) == costs[id.ordinal()][1], "Both " + id + " prices halved");
            Wallet wallet = new Wallet(id.costAtLevel(0) - 1);
            check(!wallet.spend(id.costAtLevel(0)), "Unaffordable upgrade cannot charge");
            wallet.credit(1);
            check(wallet.spend(id.costAtLevel(0)) && wallet.balance() == 0, "Exact price is affordable");
        }
        expect(IllegalArgumentException.class, () -> new FamilyDay(1, 7, 7, 0));
        FamilyState family = new FamilyState();
        expect(IllegalArgumentException.class, () -> family.record(1, 10, 10));
    }

    private static void legacyQuotaCheckpoints() throws IOException {
        Path file = Files.createTempFile("fifth-tide-legacy-quotas-", ".properties");
        try {
            for (int economy : new int[] {1, 2}) {
                for (GameSession.Phase phase : List.of(GameSession.Phase.STORY, GameSession.Phase.SHOP, GameSession.Phase.WON)) {
                    for (boolean shortage : new boolean[] {false, true}) {
                        new GameSession(718).save(file);
                        Properties data = new Properties();
                        try (InputStream in = Files.newInputStream(file)) { data.load(in); }
                        int day = phase == GameSession.Phase.WON ? 5 : phase == GameSession.Phase.STORY ? 3 : 2;
                        int completed = phase == GameSession.Phase.STORY ? day - 1 : day;
                        List<FamilyDay> history = new ArrayList<>();
                        for (int d = 1; d <= completed; d++)
                            history.add(new FamilyDay(d, d * 10, d * 10 - (shortage ? 1 : 0), shortage ? 1 : 0));
                        data.setProperty("family", String.join(",", history.stream().map(h ->
                            h.day() + ":" + h.target() + ":" + h.provided() + ":" + h.shortfall()).toList()));
                        data.setProperty("phase", phase.name());
                        data.setProperty("day", Integer.toString(day));
                        data.setProperty("economy", Integer.toString(economy));
                        data.setProperty("upgrade.ROD", "1");
                        int coins = 1234, income = 0;
                        if (phase != GameSession.Phase.STORY) {
                            List<Fish> reserved = new ArrayList<>(), sold = new ArrayList<>();
                            for (int i = 0; i < history.get(completed - 1).provided(); i++)
                                reserved.add(new Fish(i + 1, Fish.Species.SMALL));
                            if (!shortage) for (Fish.Species species : Fish.Species.values())
                                sold.add(new Fish(reserved.size() + sold.size() + 1, species));
                            income = economy == 1 ? sold.size() * 100 : sold.stream().mapToInt(f -> f.species().legacyPrice()).sum() * 2;
                            int balance = 2000 + income;
                            coins = balance - 1200; // Original rod purchase stays paid; no refunds or repricing.
                            data.setProperty("reserved", encodeTestFish(reserved));
                            data.setProperty("sold", encodeTestFish(sold));
                            data.setProperty("settlement.balance", Integer.toString(balance));
                        }
                        data.setProperty("coins", Integer.toString(coins));
                        try (OutputStream out = Files.newOutputStream(file)) { data.store(out, "Original quota/economy fixture"); }
                        GameSession restored = GameSession.load(file);
                        check(restored.phase() == phase && restored.coins() == coins
                            && restored.upgradeLevel(UpgradeId.ROD) == 1, "Old checkpoint, cash and purchase preserved");
                        check(restored.family().history().equals(history), "Completed deliveries and shortages not rewritten");
                        if (phase != GameSession.Phase.STORY) {
                            check(restored.settlement().foodRequired() == day * 10
                                && restored.settlement().success() == !shortage
                                && restored.settlement().saleIncome() == income, "Historical target and earnings preserved");
                            restored.settle(); restored.retryDay();
                            check(restored.coins() == coins && restored.phase() == phase, "No resale or completed-day replay");
                        }
                        restored.save(file);
                        GameSession again = GameSession.load(file);
                        check(again.coins() == coins && again.family().history().equals(history)
                            && java.util.Objects.equals(again.settlement(), restored.settlement()), "Repeated load does not reprice history");
                        if (phase == GameSession.Phase.SHOP) {
                            check(again.beginNextDay() && again.need().foodGrams() == 1500, "Legacy campaign adopts the new family provision, with no carry-over from fish counts");
                            playDay(again, false); again.settle(); again.save(file);
                            GameSession mixed = GameSession.load(file);
                            check(mixed.family().history().subList(0, 2).equals(history)
                                && mixed.family().history().get(2).byWeight() && mixed.family().history().get(2).target() == 1500, "Old and new family targets coexist");
                            check(mixed.settlement().saleIncome() == 0 && mixed.settlement().billsPaid() == Math.min(110, coins)
                                && mixed.coins() == coins - mixed.settlement().billsPaid(), "New settlement cannot resell legacy fish; only the bills come out");
                        } else if (phase == GameSession.Phase.STORY) {
                            check(again.need().foodGrams() == 1500 && again.catchCount() == 0, "Active attempt restores the dawn need");
                            again.startDay(); catchOne(again); again.boat().addWater(200); again.tick(.1f, false); again.retryDay();
                            check(again.coins() == coins && again.catchCount() == 0
                                && again.family().history().equals(history), "Legacy dawn retry keeps cash and history");
                        } else check(!again.beginNextDay(), "Legacy victory cannot reopen");
                    }
                }
            }
        } finally { Files.deleteIfExists(file); }
    }

    private static void newPresentationRules() {
        GameSession game=new GameSession(10), same=new GameSession(10);
        check(game.tutorialActive(),"Day-one tutorial initially available");
        game.startDay();same.startDay();
        boolean rain=false,clear=false;
        for(int i=0;i<600;i++) {
            game.tick(.1f,true);same.tick(.1f,true);
            equal(game.rainIntensity(),same.rainIntensity(),.0001f,"Seeded weather repeatable");
            rain|=game.rainIntensity()>.2f;clear|=game.rainIntensity()==0;
        }
        check(rain&&clear,"Passing rain has wet and clear periods");
        game.tick(.2f,true);check(!game.tutorialActive(),"Tutorial expires by first minute");
    }

    private static void dayFiveWeather() {
        var game = new GameSession(72831);
        game.startPracticeDay(5);
        game.startDay();

        game.tick(30f, true);
        check(game.rainIntensity() == 0f && game.storm() < .15f && !game.lightningEligible(), "Dry and calm at 0:30");
        check(game.daylightProgress() < game.dayProgress() && game.fishingWind() < .15f
            && game.weatherLabel().equals("Calm and dry"), "Dawn light, low wind and calm HUD");
        check(game.hazards().isEmpty(), "Calm opening is clear of hazards");

        game.tick(45f, true);
        check(game.rainIntensity() > .1f && game.rainIntensity() < .3f && game.storm() > .3f
            && game.storm() < .7f && !game.lightningEligible(), "Light drizzle and no lightning at 1:15");
        check(game.fishingWind() > .3f && game.weatherLabel().equals("Light drizzle"), "Wind and HUD follow the buildup");
        check(game.hazards().size() == 1 && game.hazards().get(0).type() == Hazard.Type.LEAK, "Only a small leak before the storm");

        game.tick(14.9f, true);
        check(game.dayFiveLightningStrike() == -1, "No strike before 1:30");
        game.tick(.15f, true);
        check(game.dayFiveLightningStrike() == 0, "One opening strike at 1:30");
        check(game.hazards().stream().anyMatch(h -> h.type() == Hazard.Type.TYPHOON), "Typhoon arrives with the opening strike");

        game.tick(4.95f, true);
        check(game.rainIntensity() == .95f && game.storm() >= .9f && game.lightningEligible()
            && game.dayFiveLightningStrike() == -1 && game.weatherLabel().equals("Heavy rain"), "Heavy rain between strikes at 1:35");
        game.tick(14.05f, true);
        check(game.dayFiveLightningStrike() == 1, "Recurring lightning follows the storm clock");
    }

    private static void cursorWarpFilter() {
        MouseLookFilter filter=new MouseLookFilter();filter.captureChanged();
        check(filter.sample(900,-400).dx()==0,"Initial warp suppressed");
        filter.advance(.1f);check(filter.sample(912,-392).dx()==0,"Recapture grace period");
        filter.advance(.11f);check(filter.sample(924,-384).dx()==12,"Ordinary mouse look resumes");
        filter.captureChanged();check(filter.sample(-500,300).dx()==0,"Pause/resume resets baseline");
        filter.advance(.21f);check(filter.sample(-499.5,299.75).dx()==.5,"Fractional motion is retained");
    }

    private static void fastMouseSwipe() {
        MouseLookFilter filter = new MouseLookFilter();
        filter.captureChanged();
        filter.sample(0,0);
        filter.advance(.21f);
        MouseLookFilter.Motion flick = filter.sample(700,-500);
        check(flick.dx()==700 && flick.dy()==-500, "Fast diagonal flick must rotate on both axes");
        check(filter.sample(700,-500).dx()==0, "Motion is consumed exactly once");
        MouseLookFilter.Motion next = filter.sample(1700,-300);
        check(next.dx()==1000 && next.dy()==200, "Continuous large swipe is retained");
        // A virtual cursor's final position includes all intermediate reports between render ticks.
        double x=1700, y=-300;
        for(int i=0;i<1000;i++) { x+=.25; y-=.125; }
        MouseLookFilter.Motion highRate = filter.sample(x,y);
        check(highRate.dx()==250 && highRate.dy()==-125, "1000 subpixel reports survive one render interval");
        check(filter.sample(Double.NaN,0).dx()==0, "Invalid coordinates are ignored");
        check(filter.sample(100,200).dx()==0, "Invalid coordinates force a fresh baseline");
        check(filter.sample(101,201).dx()==1, "Input resumes after a fresh baseline");
    }

    private static void heldInputGate() {
        HeldInputGate gate = new HeldInputGate();
        check(gate.accepts(true), "Ordinary deliberate hold is accepted");
        gate.blockUntilRelease();
        check(!gate.accepts(true) && !gate.accepts(true), "Resume click stays blocked while held");
        check(!gate.accepts(false), "Release clears the block without producing an action");
        check(gate.accepts(true) && gate.accepts(true), "Later fresh hold works continuously");
        gate.blockUntilRelease();
        check(!gate.accepts(true), "Every menu transition can re-arm the guard");
        check(!gate.accepts(false) && !gate.accepts(false), "Released input never activates a hold");
        check(gate.accepts(true), "Guard becomes usable again after release");
    }





    private static void dayConfiguration() {
        check(DayConfig.all().size() == 5, "Five levels required");
        equal((float)DayConfig.all().stream().mapToDouble(DayConfig::durationSeconds).sum(),900f,.001f,"Fifteen active minutes per campaign");
        for (int day = 1; day <= 5; day++) {
            DayConfig config = DayConfig.forDay(day);
            check(config.day() == day && config.typicalCatch() == (day == 5 ? 20 : day * 5), "Typical catch progression for fair runs");
            if(day==5)check(new FamilyDay(5,25,25,0).shortfall()==0,"Previous Day 5 family targets still load after quota reduction");
            check(config.durationSeconds() == 180f, "Every day has exactly three active minutes");
            check(!config.story().isBlank() && !config.forecast().isBlank(), "Narrative and forecast present");
        }
        DayConfig finalDay = DayConfig.forDay(5);
        for (int day = 2; day <= 4; day++) {
            GameSession outing = new GameSession(19);
            outing.startPracticeDay(day);
            outing.startDay();
            check(outing.day().baseStorm() < finalDay.baseStorm()
                && outing.day().minEventDelay() > finalDay.maxEventDelay(), "Middle days are quieter");
            expect(IllegalArgumentException.class, () -> outing.developerSpawn(Hazard.Type.TYPHOON));
        }
        check(finalDay.baseStorm() > DayConfig.forDay(1).baseStorm(), "Final day storm intensity");
        expect(IllegalArgumentException.class, () -> DayConfig.forDay(0));
    }

    private static void storyEvents() {
        GameSession game = new GameSession(72833);
        game.startPracticeDay(2);
        game.startDay();
        check(game.story().sceneId().isEmpty(), "Day 2 waits for the first fish");
        catchOne(game);
        check(game.story().sceneId().equals("first-sketch"), "The landed fish starts the sketch");
        while (game.story().kind() == StoryRunner.Kind.MONOLOGUE) game.story().advanceLine();
        game.finishDay();
        check(!game.story().cutsceneActive(), "Settlement alone is not shore arrival");
        game.reachShore();
        check(!game.story().cutsceneActive(), "Dinner waits until Carlo sits down at home");

        GameSession next = new GameSession(19);
        next.startPracticeDay(3);
        next.startDay();
        check(next.story().sceneId().equals("favourite-fish"), "Day 3 opens with Carlo's goal");
        next.retryDay();
        check(next.story().sceneId().isEmpty(), "Retry clears the old scene");
        next.startDay();
        check(next.story().sceneId().equals("favourite-fish"), "The day-start trigger replays after retry");
    }

    private static void stateAndSnapshots() {
        GameSession game = new GameSession(1);
        check(game.phase() == GameSession.Phase.STORY, "Begins with story");
        check(game.fish().size()>=6&&game.fish().size()<=24,"Small living schools at dawn");
        check(!castNear(game, game.fish().get(0).id()), "Cannot fish during story");
        check(!game.buyUpgrade(UpgradeId.ROD), "Cannot buy outside shop");
        check(!game.beginNextDay(), "Cannot skip a day");
        game.tick(20f, false);
        equal(game.timeRemaining(), 180f, .001f, "Story does not run timer");
        expect(UnsupportedOperationException.class, () -> game.fish().clear());
        expect(UnsupportedOperationException.class, () -> game.catches().add(new Fish(1, Fish.Species.SMALL)));
        game.startDay();
        check(game.phase() == GameSession.Phase.PLAYING, "Start is explicit");
    }





















    private static void sixSpeciesDistribution() {
        Fish.Species[] active={Fish.Species.SARDINE,Fish.Species.ROUND_SCAD,Fish.Species.MACKEREL,
            Fish.Species.FLYING_FISH,Fish.Species.TREVALLY,Fish.Species.TUNA};
        int[] firstDay={1,1,2,2,3,4};
        check(Fish.Species.active().size()==6, "Exactly six active fish");
        for(int day=1;day<=5;day++) {
            GameSession stage=new GameSession(52461);
            stage.startPracticeDay(day);
            for(FishView fish:stage.fish()) {
                if (day == 3 && fish.species() == Fish.Species.TUNA
                    || day == 4 && fish.species() == Fish.Species.UNIDENTIFIED) continue;
                int index=Fish.Species.active().indexOf(fish.species());
                check(index>=0&&firstDay[index]<=day,"Session day eligibility");
            }
            Ocean ocean=new Ocean(52461),same=new Ocean(52461);
            ocean.reset(52461,day);same.reset(52461,day);
            EnumMap<Fish.Species,Integer> counts=new EnumMap<>(Fish.Species.class);
            for(int i=0;i<10000;i++) {
                Fish.Species species=ocean.nextSpecies();
                check(species==same.nextSpecies(), "Seeded encounters match on Day "+day);
                counts.merge(species,1,Integer::sum);
            }
            for(int i=0;i<active.length;i++)
                check((counts.getOrDefault(active[i],0)>0)==(day>=firstDay[i]),active[i]+" eligibility on Day "+day);
            check(counts.getOrDefault(Fish.Species.SARDINE,0)+counts.getOrDefault(Fish.Species.ROUND_SCAD,0)>5000,
                "Common fish remain available for food on Day "+day);
            check(counts.keySet().stream().allMatch(Fish.Species.active()::contains),"No legacy fish spawns");
        }
    }







    private static void familyReservation() {
        List<Fish> fish = List.of(new Fish(1, Fish.Species.LARGE), new Fish(2, Fish.Species.SMALL),
            new Fish(3, Fish.Species.MEDIUM), new Fish(4, Fish.Species.SMALL));
        Settlement result = SettlementPlanner.plan(fish, 510, 10);
        check(result.success(), "Enough food");
        check(result.foodReserved() == 510, "The kept fish weigh what the family needs");
        check(result.reservedFish().size() == 3, "Three actual fish reserved");
        check(result.soldFish().equals(List.of(fish.get(0))), "Only one surplus fish sold");
        check(result.saleIncome() == 403 && result.balance() == 413, "Rare surplus earns PHP 403");
        Set<Integer> reserved = new HashSet<>();
        result.reservedFish().forEach(f -> reserved.add(f.id()));
        check(result.soldFish().stream().noneMatch(f -> reserved.contains(f.id())), "No fish both fed and sold");
        check(result.soldFish().size() + result.reservedFish().size() == fish.size(), "Every fish accounted for");
        check(fish.size() == 4, "Planning does not mutate inventory");
        expect(UnsupportedOperationException.class, () -> result.reservedFish().clear());
    }

    private static void foodShortage() {
        Settlement result = SettlementPlanner.plan(List.of(new Fish(1, Fish.Species.LARGE)), 4_000, 1000);
        check(!result.success(), "Coins do not substitute for fish reserved as food");
        check(result.saleIncome() == 0 && result.balance() == 1000, "Shortage produces no sale");
        check(result.foodReserved() == 1550 && result.soldFish().isEmpty(), "Shortfall reported accurately");
    }

    private static void optimalFamilyReservation() {
        List<Fish> fish = List.of(new Fish(1, Fish.Species.SMALL), new Fish(2, Fish.Species.MEDIUM),
            new Fish(3, Fish.Species.LARGE));
        Settlement result = SettlementPlanner.plan(fish, 480, 0);
        check(result.success() && result.foodReserved() == 480, "Exact allocation exists");
        check(result.reservedFish().equals(List.of(fish.get(0), fish.get(1))),
            "Cheaper common and uncommon fish are reserved first");
        check(result.saleIncome() == 403 && result.soldFish().equals(List.of(fish.get(2))),
            "Maximum possible income preserved");
        check(result.equals(SettlementPlanner.plan(fish, 480, 0)), "Selection is deterministic");
        Settlement heavier = SettlementPlanner.plan(fish, 500, 0);
        check(heavier.reservedFish().equals(List.of(fish.get(2))) && heavier.saleIncome() == 94,
            "When the light fish fall short, one big fish covers the family");
        Settlement allSold = SettlementPlanner.plan(fish, 0, 0);
        check(allSold.reservedFish().isEmpty() && allSold.saleIncome() == 497, "Zero requirement sells all fish");
    }

    private static void walletRules() {
        Wallet wallet = new Wallet(10);
        check(!wallet.spend(11) && wallet.balance() == 10, "Cannot overspend");
        check(wallet.spend(7) && wallet.balance() == 3, "Valid debit");
        wallet.credit(12);
        check(wallet.balance() == 15, "Valid credit");
        expect(IllegalArgumentException.class, () -> wallet.spend(-1));
        expect(IllegalArgumentException.class, () -> wallet.credit(-1));
        check(wallet.balance() == 15, "Invalid operations leave balance intact");
        FishingRod rod = new FishingRod();
        expect(IllegalArgumentException.class, () -> rod.restore(3));
    }

    private static void freeHands() {
        GameSession game = new GameSession(5);
        game.startDay();
        game.boat().addWater(30f);
        check(castNear(game, game.fish().get(0).id()), "Cast before attempting to pump");
        game.pump(1f);
        equal(game.flood(), 30f, .001f, "Cannot fish and pump simultaneously");
        game.cancelFishing();
        game.pump(1f);
        equal(game.flood(), 12f, .001f, "Pump removes water twice as fast");
        game.pump(10f);
        equal(game.flood(), 0f, .001f, "Pump cannot produce negative water");
        game.pump(-1f);
        equal(game.flood(), 0f, .001f, "Negative duration ignored");
    }

    private static void leakBehavior() {
        Boat boat = new Boat();
        List<String> messages = new ArrayList<>();
        HazardContext context = new HazardContext(boat, messages::add);
        LeakHazard leak = new LeakHazard(1, -3.6f, .5f, 2);
        Hazard polymorphic = leak;
        polymorphic.update(10f, context, false);
        check(boat.flood() > 0f && leak.severity() > .35f, "Leak floods and worsens over time");
        leak.patch(1f, context);
        check(leak.progress() > 0f && leak.progress() < 1f && !leak.resolved(), "Repair takes time");
        leak.patch(2f, context);
        check(leak.resolved() && leak.progress() == 1f, "Completed repair resolves event");
        check(!messages.isEmpty(), "Repair announces result");
    }

    private static void waveBehavior() {
        int[] counts=new int[6];
        java.util.Random countRandom=new java.util.Random(8142);
        for(int i=0;i<100000;i++) counts[WaveHazard.rollCrestCount(countRandom)]++;
        float[] probabilities={0,0,.25f,.5025f,.165825f,.081675f};
        for(int count=2;count<=5;count++) {
            equal(counts[count]/100000f,probabilities[count],.01f,"Precomputed wave count follows decreasing odds");
            WaveHazard shortSet=new WaveHazard(1,2,0b10101,count);
            HazardContext shortContext=new HazardContext(new Boat(),text->{});
            shortContext.waveBraced=true;
            advanceWhileBalancing(shortSet,shortContext,WaveHazard.impactTime(count-1)+1.6f);
            check(shortSet.resolved()&&shortContext.fatalReason()==null,"Each set ends after its selected final crest");
            equal(shortContext.boat.flood(),count*10f,.001f,"Only the precomputed crests add water");
        }
        for(int portMask:new int[]{0b10101,0b01010}) {
            WaveHazard wave=new WaveHazard(1,5,portMask);
            HazardContext context=new HazardContext(new Boat(),text->{});
            equal(wave.requiredSide(),WaveHazard.crestSide(portMask,0),0f,"Initial key follows incoming side");
            equal(wave.signedTilt(),0f,.0001f,"Emergency roll starts smoothly from level");
            context.waveBraced=true;
            context.balanceInput=wave.requiredSide();
            wave.update(3.4f,context,false);
            equal(wave.severity(),0f,.0001f,"Warning provides reaction time");
            context.waveBraced=true;
            for (int crest=0;crest<WaveHazard.CREST_COUNT;crest++) {
                float peak=WaveHazard.impactTime(crest);
                int side=WaveHazard.crestSide(portMask,crest);
                advanceWhileBalancing(wave,context,peak);
                check(wave.requiredSide()==side && wave.signedTilt()*side<-.17f,"Cue and hull roll follow each individual crest");
                check(!wave.resolved(),"Bracing cannot end the event before all five impacts");
                advanceWhileBalancing(wave,context,peak+1.5f);
                check(wave.waveStrength()<.04f,"Hull pressure eases between impacts");
                if(crest+1<WaveHazard.CREST_COUNT) {
                    advanceWhileBalancing(wave,context,peak+2f);
                    check(wave.requiredSide()==WaveHazard.crestSide(portMask,crest+1),"Next cue changes before its crest hits");
                }
            }
            advanceWhileBalancing(wave,context,WaveHazard.DURATION);
            check(wave.resolved()&&wave.progress()==1&&context.fatalReason()==null,"Following cue recovers");
            equal(context.boat.flood(),50f,.001f,"Each of five correctly braced crests adds ten percent water");
            equal(context.boat.durability(),100f,.001f,"Correct bracing protects the hull at every crest");
            equal(wave.severity(),0f,.001f,"Successful braces do not accumulate hidden tilt");
            wave.update(5f,context,false);
            equal(context.boat.flood(),50f,.001f,"Resolved waves cannot add more water");
        }
        var patterns=new java.util.HashSet<Integer>();
        for(long seed=1;seed<=12;seed++) {
            GameSession stage=new GameSession(seed);stage.startPracticeDay(2);stage.startDay();
            stage.developerSpawn(Hazard.Type.WAVE);
            int pattern=stage.wavePortMask();
            check(pattern>0&&pattern<(1<<WaveHazard.CREST_COUNT)-1,"Generated waves use both rails");
            patterns.add(pattern);
            stage.retryDay();stage.startDay();stage.developerSpawn(Hazard.Type.WAVE);
            check(stage.wavePortMask()==pattern,"Retry reproduces a seeded wave sequence");
        }
        check(patterns.size()>1,"Wave directions vary across encounters");
        WaveHazard mixed=new WaveHazard(6,2,0b10101);
        HazardContext mc=new HazardContext(new Boat(),text->{});
        mixed.update(WaveHazard.FIRST_IMPACT+.1f,mc,false);
        equal(mc.boat.flood(),20f,.001f,"An incorrectly braced crest adds twenty percent water");
        equal(mc.boat.durability(),90f,.001f,"Incorrect bracing still causes ten base hull damage");
        mc.waveBraced=true;
        advanceWhileBalancing(mixed,mc,WaveHazard.impactTime(1)+.1f);
        equal(mc.boat.flood(),30f,.001f,"A following correctly braced crest adds only ten percent water");
        equal(mc.boat.durability(),90f,.001f,"Correctly braced crest protects the hull");
        equal(mixed.severity(),.2f,.001f,"Successful opposite-side bracing does not subtract prior hidden tilt");
        WaveHazard none=new WaveHazard(1,5,1),wrong=new WaveHazard(2,5,1);
        HazardContext nc=new HazardContext(new Boat(),text->{});
        HazardContext wc=new HazardContext(new Boat(),text->{});
        wc.waveBraced=true;
        for(int i=0;i<200;i++) {
            wc.balanceInput=-wrong.requiredSide();
            none.update(.05f,nc,false);wrong.update(.05f,wc,false);
        }
        equal(wrong.severity(),none.severity(),.001f,"Wrong-side and absent braces each add one failed-crest increment");
        equal(wrong.progress(),0f,.001f,"Wrong-side braces never count as successful crests");
        equal(nc.boat.flood(),wc.boat.flood(),.001f,"Bracing does not affect wave water ingress");
        equal(nc.boat.durability(),70f,.001f,"Three unbraced crests deal ten hull damage each");
        equal(wc.boat.durability(),70f,.001f,"Wrong bracing also deals ten hull damage on impact");
        while(!none.resolved())none.update(.05f,nc,false);
        check(nc.fatalReason()!=null&&none.severity()>.5f,"The third failed crest exceeds fifty percent tilt and capsizes");
        equal(none.severity(),.6f,.001f,"Three failed crests accumulate sixty percent hidden tilt");
        WaveHazard ungripped=new WaveHazard(3,5,1);
        HazardContext uc=new HazardContext(new Boat(),text->{});
        for(int i=0;i<200;i++) {uc.balanceInput=ungripped.requiredSide();ungripped.update(.05f,uc,false);}
        equal(ungripped.progress(),0f,.0001f,"Direction without E grip does not recover");
        WaveHazard partial=new WaveHazard(4,2,0b10101);
        HazardContext pc=new HazardContext(new Boat(),text->{});
        for(int crest=0;crest<2;crest++) {
            float target=WaveHazard.impactTime(crest)+.1f;
            partial.update(target-partial.elapsed(),pc,false);
            equal(partial.severity(),(crest+1)*.2f,.001f,"Alternating directions accumulate rather than cancel hidden tilt");
            check(!partial.resolved()&&pc.fatalReason()==null,"Two misses remain survivable");
            pc.boat.pump(10f);
        }
        pc.waveBraced=true;
        advanceWhileBalancing(partial,pc,WaveHazard.DURATION);
        check(partial.resolved()&&pc.fatalReason()==null,"Two misses followed by successful braces survive the set");
        equal(partial.severity(),.4f,.001f,"Later successful braces never erase accumulated tilt");
        equal(partial.progress(),.6f,.001f,"Three successful crests are counted");
        equal(pc.boat.flood(),30f,.001f,"The remaining three braced crests each add ten percent water");
        equal(pc.boat.durability(),80f,.001f,"Only the two failed crests damage the hull");
        WaveHazard large=new WaveHazard(5,2,0b10101),small=new WaveHazard(5,2,0b10101);
        HazardContext lc=new HazardContext(new Boat(),text->{}),sc=new HazardContext(new Boat(),text->{});
        large.update(17f,lc,false);
        for(int i=0;i<340;i++)small.update(.05f,sc,false);
        equal(lc.boat.flood(),60f,.001f,"A large step capsizes on the third unbraced crest");
        equal(lc.boat.flood(),sc.boat.flood(),.001f,"Wave ingress is independent of frame size");
        equal(lc.boat.durability(),sc.boat.durability(),.001f,"Hull impact damage is independent of frame size");
        equal(large.severity(),.6f,.001f,"Large steps preserve the same cumulative fatal tilt");
        check(lc.fatalReason()!=null&&Math.abs(large.signedTilt())>.5f,"Fatal visible roll exceeds the fifty-percent threshold");
        GameSession capsized=new GameSession(772);capsized.startPracticeDay(2);capsized.startDay();
        capsized.boat().hull().restore(2);capsized.developerSpawn(Hazard.Type.WAVE);
        // Use a seed with at least three crests for the fatal third-miss scenario.
        check(capsized.waveCrestCount()>=3,"Capsize fixture has three or more crests");
        for(int i=0;i<400&&capsized.phase()==GameSession.Phase.PLAYING;i++) {
            capsized.boat().pump(10f);
            capsized.tick(.05f,0,WaveHazard.BRACE_Z,true,0);
        }
        check(capsized.phase()==GameSession.Phase.FAILED&&capsized.failureCause()==GameSession.FailureCause.WAVE,
            "Capsize is attributed directly to the rogue-wave disaster");
        check(capsized.flood()<100f&&capsized.durability()>0f&&Math.abs(capsized.boatTilt())>.5f,
            "Fatal wave tilt is preserved for death animation even with water bailed and hull intact");
        GameSession flooded=new GameSession(772);flooded.startPracticeDay(2);flooded.startDay();
        flooded.boat().hull().restore(2);
        flooded.developerSpawn(Hazard.Type.WAVE);
        int floodedCrests=flooded.waveCrestCount();
        for(int i=0;i<400&&flooded.phase()==GameSession.Phase.PLAYING;i++) {
            flooded.braceWave(true);
            flooded.tick(.05f,0,WaveHazard.BRACE_Z,true,flooded.balanceSide());
        }
        check(flooded.phase()==GameSession.Phase.PLAYING&&flooded.balanceSide()==0,
            "Correctly braced wave set ends without sinking an upgraded boat");
        check(flooded.flood()>=floodedCrests*10f&&flooded.flood()<floodedCrests*10f+5f,"Braced wave water plus background rain respects hull ingress upgrades");
        GameSession game=new GameSession(772);game.startPracticeDay(2);game.startDay();
        for(int i=0;i<2000&&game.balanceSide()==0;i++)game.tick(.05f,0,1.4f,true);
        check(game.balanceSide()!=0,"Session wave reached");
        game.tick(.05f,.3f,-1f,false,game.balanceSide());
        check(!game.waveBraced()&&game.fisherman().x()==.3f&&game.fisherman().z()==-1f,
            "Wave leaves the fisherman free to move until braced");
        float before=game.boatTilt();
        for(int i=0;i<100;i++)check(!game.jump(3,0),"Jump cannot help");
        equal(game.boatTilt(),before,.0001f,"Jump does not change roll");
        game.braceWave(true);
        check(game.waveBraced()&&game.fishing().state()==FishingState.NONE,"Brace frees both hands");
        game.tick(.05f,.3f,-1f,false,game.balanceSide());
        check(game.fisherman().x()==WaveHazard.BRACE_X&&game.fisherman().z()==WaveHazard.BRACE_Z,
            "Brace brings the fisherman to the cockpit and holds him there");
        check(!castNear(game,game.fish().get(0).id()),"Bracing prevents fishing");
        game.boat().addWater(20);float flood=game.flood();game.bailWater(1);
        equal(game.flood(),flood,.0001f,"Bracing prevents tools");
        game.braceWave(false);
        game.tick(.05f,-.3f,-2f,false,0);
        check(!game.waveBraced()&&game.balanceSide()!=0&&game.fisherman().x()==-.3f&&game.fisherman().z()==-2f,
            "Letting go restores movement during the same wave");
        game.bailWater(1);check(game.flood()<flood,"Tools resume after release");
        game.boat().pump(10f);
        for(int i=0;i<700&&game.balanceSide()!=0&&game.phase()==GameSession.Phase.PLAYING;i++) {
            if(game.flood()>18f&&game.waveStrength()<.1f) {game.braceWave(false);game.bailWater(.05f);}
            else game.braceWave(true);
            game.tick(.05f,3,0,false,game.balanceSide());
        }
        check(game.balanceSide()==0&&!game.waveBraced(),"Resolution clears brace and cue");
        equal(game.boatTilt(),0f,.0001f,"Resolution clears domain roll");
        equal(game.waveStrength(),0f,.0001f,"Ordinary ocean has no emergency contribution");
        game.braceWave(true);check(!game.waveBraced(),"Cannot brace without wave");
        game.retryDay();game.startDay();
        for(int i=0;i<2000&&game.balanceSide()==0;i++)game.tick(.05f,0,1.4f,true);
        game.braceWave(true);game.boat().addWater(200);game.tick(.05f,0,1.4f,true,game.balanceSide());
        check(game.phase()==GameSession.Phase.FAILED&&!game.waveBraced()&&game.balanceSide()==0,"Other fatal hazards release brace and cue");
        game.retryDay();
        check(!game.waveBraced()&&game.balanceSide()==0&&game.waveStrength()==0,"Retry starts with clean emergency state");
    }

    private static void advanceWhileBalancing(WaveHazard wave,HazardContext context,float targetAge) {
        while(!wave.resolved()&&targetAge-wave.elapsed()>.0001f) {
            context.balanceInput=wave.requiredSide();
            wave.update(Math.min(.05f,targetAge-wave.elapsed()),context,false);
        }
    }

    private static void emergencyPeriods() throws Exception {
        var queued=GameSession.class.getDeclaredField("queuedHazards");queued.setAccessible(true);
        boolean together=false,delayed=false;
        for(int day=2;day<=5;day++)for(int seed=1;seed<=80;seed++) {
            GameSession game=new GameSession(seed*0x9E3779B97F4A7C15L);game.startPracticeDay(day);game.startDay();
            var original=new java.util.ArrayList<String>();
            for(int retry=0;retry<2;retry++) {
                var arrivals=new java.util.ArrayList<String>();
                var seen=new java.util.HashSet<Integer>();
                for(int step=0;step<1600;step++) {
                    game.boat().pump(10f);
                    game.tick(.05f,0,1.4f,true,game.balanceSide());
                    for(var hazard:game.hazards())if(seen.add(hazard.id()))
                        arrivals.add(step+"/"+hazard.type());
                    check(game.hazards().size()<=game.day().maxHazards(),"Emergency queue respects the active cap");
                    if(!arrivals.isEmpty()) {
                        if(queued.getInt(game)==0)break;
                    }
                }
                int limit=day>=3?day-1:1;
                check(!arrivals.isEmpty()&&arrivals.size()<=limit,"Period count follows the daily limit");
                check(arrivals.stream().map(a->a.split("/")[1]).distinct().count()==arrivals.size(),"A queued burst contains different emergency types");
                if(retry==0)original.addAll(arrivals);
                else check(arrivals.equals(original),"Dawn retry reproduces count, type and timing of queued emergencies");
                if(arrivals.size()>1) {
                    String firstTime=arrivals.get(0).split("/")[0];
                    boolean simultaneous=arrivals.stream().allMatch(a->a.startsWith(firstTime+"/"));
                    together|=simultaneous;delayed|=!simultaneous;
                }
                game.retryDay();game.startDay();
            }
        }
        check(together&&delayed,"Periods include simultaneous and staggered arrivals");
    }

    private static void failureCauses() {
        for(GameSession.FailureCause cause:GameSession.FailureCause.values()) {
            GameSession game=new GameSession(712);game.startPracticeDay(5);game.startDay();
            switch(cause) {
                case FLOODING -> {game.boat().addWater(200);game.tick(.01f,false);}
                case HEATSTROKE -> {game.fisherman().heatStatus().expose(100);game.tick(.01f,false);}
                case SHARK -> {game.boat().damageHull(93);game.developerSpawn(Hazard.Type.SHARK);game.tick(5.1f,false);}
                case WAVE -> {game.boat().damageHull(91);game.developerSpawn(Hazard.Type.WAVE);game.tick(3.6f,false);}
                case HULL -> {game.boat().damageHull(100);game.tick(.01f,false);}
            }
            check(game.phase()==GameSession.Phase.FAILED&&game.failureCause()==cause,"Failure records its cause "+cause);
            game.retryDay();
            check(game.failureCause()==null&&game.phase()==GameSession.Phase.STORY,"Retry clears failure presentation state");
        }
    }

    private static void endlessRun() throws IOException {
        GameSession game = GameSession.startEndless(832, EndlessDifficulty.EASY);
        check(game.phase() == GameSession.Phase.PLAYING && game.dayNumber() == 1, "Sail directly on day one");
        check(!game.tutorialActive() && game.story().kind() == null, "No story scenes or tutorial");
        catchOne(game);
        Fish.Species landed = game.catches().get(0).species();
        check(game.endlessStats().speciesCounts().get(landed) == 1, "Count the actual landed species");

        Path save = Files.createTempFile("mariana-endless-campaign-guard", ".properties");
        try {
            new GameSession(194).save(save);
            byte[] original = Files.readAllBytes(save);
            expect(IOException.class, () -> game.save(save));
            check(java.util.Arrays.equals(original, Files.readAllBytes(save)), "Endless cannot replace campaign save");
        } finally { Files.deleteIfExists(save); }

        int expectedIncome = 0;
        for (int day = 1; day <= 6; day++) {
            check(game.dayNumber() == day && game.phase() == GameSession.Phase.PLAYING, "Start next day directly");
            check(game.ending() == GameSession.Ending.NONE && !game.radioHatchAvailable(), "No campaign finale");
            if (day == 1) {
                game.developerSpawn(Hazard.Type.LEAK);
                game.patchLeak(game.hazards().get(0).id(), 60f);
                check(game.endlessStats().disastersSurvived() == 1, "Patched leak counted once");
            }
            if (day <= 2) {
                for (int i = 0; i < 4; i++) catchOne(game);
                expectedIncome += game.catchValue();
            }
            check(game.finishDay() && game.phase() == GameSession.Phase.SHOP, "Finish at the shop");
            game.reachShore();
            Settlement settled = game.settle();
            check(game.ashore() == null && game.family().history().isEmpty() && settled.reservedFish().isEmpty(),
                "No ashore story or food reservation");
            check(settled.soldFish().size() == game.catchCount(), "Sell the complete catch");
            check(game.endlessStats().moneyEarned() == expectedIncome, "Repeated settlement preserves gross income");
            if (day == 2) {
                check(game.upgrades().stream().noneMatch(o -> o.id() == UpgradeId.CRATE), "Retired crate upgrade is absent from offers");
                check(!game.buyUpgrade(UpgradeId.CRATE), "Retired crate upgrade cannot be purchased");
                check(game.coins() == settled.balance(), "Rejected retired upgrade does not spend earnings");
            }
            check(game.beginNextDay(), "Endless shop advances the day");
        }
        check(game.upgradeLevel(UpgradeId.CRATE) == 0 && game.endlessStats().daysCompleted() == 6,
            "Legacy crate upgrade stays at its restored level while run stats carry past day five");
        check(game.endlessStats().totalFish() == 9, "Catches persist across day resets");
        game.boat().addWater(200f);
        game.tick(.1f, false);
        check(game.phase() == GameSession.Phase.FAILED && !game.endEndlessRun(), "Death preserves failure for recap");
        game.retryDay();
        check(game.phase() == GameSession.Phase.FAILED, "Run cannot restart at dawn after death");
        GameSession quit = GameSession.startEndless(832, EndlessDifficulty.MEDIUM);
        check(quit.endEndlessRun() && !quit.endEndlessRun() && quit.phase() == GameSession.Phase.ENDED,
            "Voluntary exit ends the run once");
    }

    private static void endlessDifficulty() {
        int previousPopulation = Integer.MAX_VALUE;
        int previousFirstEmergency = Integer.MAX_VALUE;
        for (EndlessDifficulty difficulty : EndlessDifficulty.values()) {
            GameSession game = GameSession.startEndless(832, difficulty);
            int population = game.fish().size();
            check(population < previousPopulation, "Higher difficulties start with fewer fish");
            previousPopulation = population;
            int seconds = 0;
            while (seconds < 120 && game.hazards().isEmpty()) {
                game.tick(1f, false);
                seconds++;
            }
            check(!game.hazards().isEmpty() && seconds < previousFirstEmergency,
                "Higher difficulties spawn emergencies sooner");
            previousFirstEmergency = seconds;
        }
    }

    private static void practiceStages() throws IOException {
        Path save=Files.createTempFile("fifth-tide-campaign-guard", ".properties");
        try {
            GameSession campaign=new GameSession(882);
            campaign.save(save);
            byte[] original=Files.readAllBytes(save);
            for(int day=1;day<=5;day++) {
                GameSession stage=new GameSession(881+day);
                stage.startPracticeDay(day);
                check(stage.practiceMode() && stage.dayNumber()==day && stage.phase()==GameSession.Phase.STORY,
                    "Selected stage begins at its own dawn");
                check(stage.family().history().isEmpty() && stage.coins()==0,
                    "Choosing a later stage invents no prior deliveries or money");
                expect(IOException.class,()->stage.save(save));
                check(java.util.Arrays.equals(original,Files.readAllBytes(save)),"Practice cannot replace campaign save");
                stage.startDay(); stage.boat().addWater(200f); stage.tick(.1f,0,.4f,false);
                stage.retryDay();
                check(stage.dayNumber()==day && stage.phase()==GameSession.Phase.STORY && stage.practiceMode(),
                    "Retry returns to selected stage rather than day one");
                playDay(stage,false); stage.settle();
                check(stage.phase()==GameSession.Phase.WON && stage.family().history().isEmpty(),
                    "Practice completes one stage without fictional campaign achievements");
                check(!stage.beginNextDay(),"Practice cannot silently continue into campaign");
            }
            expect(IllegalArgumentException.class,()->new GameSession(1).startPracticeDay(0));
            expect(IllegalArgumentException.class,()->new GameSession(1).startPracticeDay(6));
            GameSession active=new GameSession(1);active.startDay();
            expect(IllegalStateException.class,()->active.startPracticeDay(3));
            check(!new GameSession(1).jump() && !active.jump(Float.NaN,0),"Jumps reject inactive phase and invalid coordinates");
        } finally { Files.deleteIfExists(save); }
    }



    private static void birdBehavior() {
        List<Fish> fish = fishList(8);
        Random random = new Random(431);
        BirdHazard[] flock = {
            new BirdHazard(1, random, 0),
            new BirdHazard(2, random, 1),
            new BirdHazard(3, random, 2)
        };
        List<String> messages = new ArrayList<>();
        HazardContext context = new HazardContext(new Boat(), fish, messages::add);
        for (BirdHazard bird : flock) check(bird.phase() == BirdHazard.Phase.CIRCLING && bird.birdView().y() > 3f,
            "Bird starts high above the deck while circling");
        for (int frame = 0; frame < 500; frame++) for (BirdHazard bird : flock) bird.update(.05f, context, false);
        int stolen = java.util.Arrays.stream(flock).mapToInt(b -> b.stolenFish().size()).sum();
        check(java.util.Arrays.stream(flock).allMatch(BirdHazard::resolved), "Flock departs after landing window");
        check(stolen >= 3 && stolen <= 6 && fish.size() == 8 - stolen
            && java.util.Arrays.stream(flock).allMatch(b -> b.stolenFish().size() >= 1 && b.stolenFish().size() <= 2),
            "Each unshooed bird steals one or two fish independently");

        boolean tookOne = false, tookTwo = false;
        for (int seed = 1; seed <= 60 && !(tookOne && tookTwo); seed++) {
            List<Fish> sample = fishList(8);
            BirdHazard bird = new BirdHazard(seed, new Random(seed), 0);
            HazardContext sampleContext = new HazardContext(new Boat(), sample, s -> {});
            for (int frame = 0; frame < 250 && !bird.resolved(); frame++) bird.update(.1f, sampleContext, false);
            tookOne |= bird.stolenFish().size() == 1;
            tookTwo |= bird.stolenFish().size() == 2;
        }
        check(tookOne && tookTwo, "Seeded bird outcomes cover both independent theft amounts");

        BirdHazard shooed = new BirdHazard(4, new Random(3), 0);
        check(!shooed.pressShoo(), "Circling birds are out of shooing reach");
        for (int frame = 0; frame < 100 && shooed.phase() == BirdHazard.Phase.CIRCLING; frame++)
            shooed.update(.1f, context, false);
        check(shooed.pressShoo() && shooed.phase() == BirdHazard.Phase.LANDED && shooed.birdView().shooPresses() == 1,
            "First accepted press counts while bird remains landed");
        check(shooed.pressShoo() && shooed.phase() == BirdHazard.Phase.DEPARTING && shooed.stolenFish().isEmpty(),
            "Second accepted press starts safe departure without taking fish");
        BirdHazard untouched = new BirdHazard(5, new Random(9), 1);
        check(untouched.birdView().shooPresses() == 0, "Shoo press progress is independent per bird");

        GameSession game = new GameSession(71);
        game.startDay();
        game.developerPreviewHazard(Hazard.Type.BIRD);
        for (int i = 0; i < 100 && game.birds().stream().noneMatch(b -> b.phase() == BirdHazard.Phase.LANDED); i++)
            game.tick(.1f, false);
        BirdHazard.View landed = game.birds().stream().filter(b -> b.phase() == BirdHazard.Phase.LANDED).findFirst().orElseThrow();
        float playerX = 0f, playerZ = 3.1f;
        check(game.canReachBird(landed.id(), playerX, playerZ), "Reach check accepts a nearby deck stance");
        check(game.shooBird(landed.id(), playerX, playerZ), "Player can shoo landed bird by id");
        var firstPress = game.birds().stream().filter(b -> b.id() == landed.id()).findFirst().orElseThrow();
        check(firstPress.phase() == BirdHazard.Phase.LANDED && firstPress.shooPresses() == 1,
            "First press exposes per-bird progress to renderer");
        check(game.shooBird(landed.id(), playerX, playerZ), "Second accepted press shooes the same bird");
        check(game.birds().stream().filter(b -> b.id() == landed.id()).findFirst().orElseThrow().phase() == BirdHazard.Phase.DEPARTING,
            "Second press exposes animated departure to renderer");
        check(!game.shooBird(landed.id(), playerX, playerZ), "One bird cannot be shooed twice");
    }

    private static void sharkBehavior() {
        Boat boat = new Boat();
        List<String> warnings = new ArrayList<>();
        HazardContext context = new HazardContext(boat, warnings::add);
        SharkHazard shark = new SharkHazard(1, 4.7f, -3f);
        shark.update(4.9f, context, false);
        equal(boat.durability(), 100f, .001f, "Shark gives five seconds before damage");
        check(context.sharkBites()==0,"A warning is not a bite");
        check(warnings.stream().anyMatch(s->s.contains("Shark")), "Neutral shark warning remains");
        shark.update(.11f, context, false);
        equal(boat.durability(), 92f, .001f, "First stock-hull bite deals eight damage");
        check(context.sharkBites()==1,"Hull damage records the first bite");
        shark.update(3.9f, context, false);
        equal(boat.durability(), 92f, .001f, "No extra bite before interval ends");
        shark.update(.1f, context, false);
        equal(boat.durability(), 84f, .001f, "Ignoring shark permits another bite four seconds later");
        check(shark.spear() && shark.progress() == .5f, "First strike is partial defense");
        check(!shark.spear(), "Repeated immediate input cannot skip recovery");
        shark.update(.64f, context, false);
        check(!shark.spear(), "Cooldown lasts at least 0.65 seconds");
        shark.update(.02f, context, false);
        check(shark.spear() && shark.resolved(), "Second deliberate strike drives shark away");
        float savedHull = boat.durability();
        shark.update(8f, context, false);
        equal(boat.durability(), savedHull, .001f, "Repelled shark causes no later damage");
        check(context.sharkBites()==2,"Repeated bites are counted and a repelled shark adds none");
        check(!shark.spear(), "Resolved shark rejects further strikes");

        Boat upgraded = new Boat(); upgraded.hull().restore(2);
        SharkHazard armored = new SharkHazard(2, -4.7f, 0f);
        armored.update(5.01f, new HazardContext(upgraded, s -> {}), false);
        check(upgraded.durability() > 92f, "Existing hull upgrade mitigates shark damage");
    }

    private static void sharkSession() {
        GameSession game = sharkFixture();
        HazardView encounter = shark(game);
        float encounterTime = game.timeRemaining();
        var history = game.family().history();
        float railX = Math.copySign(.35f, encounter.x());
        check(!game.spearShark(encounter.id(), encounter.x()+GameSession.SPEAR_RANGE+1, encounter.z()),
            "Distant spear rejected on either side of the boat");
        check(!game.spearShark(encounter.id(), Float.NaN, encounter.z()), "Invalid position rejected");
        check(!game.spearShark(999999, railX, encounter.z()), "Unknown hazard id rejected");
        check(castNear(game, game.fish().get(0).id()), "Can start cast with shark still circling");
        check(!game.spearShark(encounter.id(), railX, encounter.z()), "Fishing occupies the spear hand");
        game.cancelFishing();
        float exactRangeX = encounter.x() - Math.copySign(GameSession.SPEAR_RANGE, encounter.x());
        check(game.spearShark(encounter.id(), exactRangeX, encounter.z()), "Exact spear reach accepted");
        check(!game.spearShark(encounter.id(), railX, encounter.z()), "Session preserves spear cooldown");
        game.tick(.7f, game.balanceSide() * 2.5f, .4f, false);
        check(game.spearShark(encounter.id(), railX, encounter.z()), "Second legal strike repels encounter");
        check(game.hazards().stream().noneMatch(h -> h.id() == encounter.id()), "Only the repelled shark is removed immediately");
        check(!game.spearShark(encounter.id(), railX, encounter.z()), "Old shark id cannot be attacked again");
        game.retryDay();
        check(game.hazards().isEmpty() && game.family().history().equals(history),
            "Dawn retry clears live challenge but preserves completed family history");
        check(advanceToShark(game, true), "Shark encounter repeats after retry");
        HazardView repeated = shark(game);
        equal(game.timeRemaining(), encounterTime, .001f, "Unrelated fishing RNG does not alter encounter timing");
        check(repeated.x() == encounter.x() && repeated.z() == encounter.z() && repeated.id() == encounter.id(),
            "Retry reproduces same randomly chosen shark side and position");
    }

    private static void sharkPacks() {
        GameSession pack=new GameSession(551);pack.startPracticeDay(5);pack.startDay();pack.spawnSharkPack();
        List<HazardView> sharks=pack.hazards().stream().filter(h->h.type()==Hazard.Type.SHARK).toList();
        check(sharks.size()==2,"A shark encounter can start two sharks together");
        check(sharks.get(0).x()*sharks.get(1).x()<0,"A pair approaches from opposite rails");
        pack.tick(5.01f,0f,.4f,false);equal(pack.durability(),84f,.01f,"Both sharks retain independent bite damage");
        check(pack.sharkBiteCount()==2,"Simultaneous damage retains both bite events");
        HazardView first=sharks.get(0),second=sharks.get(1);
        check(pack.spearShark(first.id(),first.x(),first.z()),"First shark accepts its own first hit");
        check(pack.hazards().stream().filter(h->h.id()==second.id()).findFirst().orElseThrow().progress()==0f,"Hit never transfers to another shark");
        check(pack.spearShark(second.id(),second.x(),second.z()),"Second shark has its own strike cooldown");
        check(!pack.spearShark(first.id(),first.x(),first.z()),"First shark still enforces its own cooldown");
        pack.tick(.7f,0f,.4f,false);check(pack.spearShark(first.id(),first.x(),first.z()),"Second hit repels the selected shark");
        check(pack.hazards().stream().noneMatch(h->h.id()==first.id()),"Only selected shark is removed");
        check(pack.hazards().stream().anyMatch(h->h.id()==second.id()&&h.progress()==.5f),"Other shark keeps its hit progress");
        pack.spawnSharkPack();pack.spawnSharkPack();
        check(pack.hazards().size()==3&&pack.hazards().size()<=pack.day().maxHazards(),"Later days allow three without exceeding global hazard cap");
        var points=pack.hazards().stream().map(h->h.x()+":"+h.z()).distinct().count();check(points==3,"Concurrent sharks occupy separate reachable rails");
        GameSession early=new GameSession(552);early.startPracticeDay(2);early.startDay();early.spawnSharkPack();early.spawnSharkPack();
        check(early.hazards().size()==2,"Early-day total hazard limit still applies");
        GameSession dawn=new GameSession(553);dawn.spawnSharkPack();check(dawn.hazards().isEmpty(),"No sharks before an eligible day starts");
    }

    private static void lateDaySharks() {
        for(int day:new int[]{4,5}) {
            boolean found=false;
            for(int i=0;i<24&&!found;i++) {
                GameSession stage=new GameSession(i*0x9E3779B97F4A7C15L+day);stage.startPracticeDay(day);
                found=advanceToShark(stage,false);
            }
            check(found,"Natural scheduler permits sharks on Day "+day);
        }
    }

    private static HazardView shark(GameSession game) {
        return game.hazards().stream().filter(h -> h.type() == Hazard.Type.SHARK).findFirst().orElseThrow();
    }

    private static GameSession sharkFixture() {
        GameSession game = new GameSession(19);
        for (int day = 1; day < 4; day++) {
            game.startDay();
            game.finishDay();
            check(game.beginNextDay(), "Advance to shark introduction day");
        }
        check(advanceToShark(game, false), "Day 4 introduces a natural shark encounter");
        return game;
    }

    private static boolean advanceToShark(GameSession game, boolean varyFishingRandom) {
        game.startDay();
        while (game.phase() == GameSession.Phase.PLAYING) {
            if (game.hazards().stream().anyMatch(h -> h.type() == Hazard.Type.SHARK)) return true;
            if (varyFishingRandom && !game.fish().isEmpty()) {
                game.beginCast(0,.4f,true); game.cancelFishing();
            }
            for (HazardView hazard : game.hazards())
                if (hazard.type() == Hazard.Type.LEAK) game.patchLeak(hazard.id(), .1f);
            game.braceWave(game.balanceSide()!=0&&(game.flood()<=18f||game.waveStrength()>=.1f));
            if (game.flood() > 18f) game.bailWater(.1f);
            game.tick(.1f, game.balanceSide() * 2.5f, .4f, false,game.balanceSide());
        }
        return false;
    }

    private static void heatBehavior() {
        Boat boat = new Boat();
        HazardContext context = new HazardContext(boat, s -> {});
        HeatwaveHazard heat = new HeatwaveHazard(1);
        for (int i = 0; i < 150; i++) {
            context.fisherman.heatStatus().cool(.1f, false, boat.roof());
            heat.update(.1f, context, false);
        }
        float exposed = context.fisherman.heatStatus().intensity();
        check(exposed > 35f, "Direct sun builds actual heat exposure");
        context.fisherman.setPosition(0f, 2.5f, true);
        for (int i = 0; i < 30; i++) {
            context.fisherman.heatStatus().cool(.1f, true, boat.roof());
            heat.update(.1f, context, false);
        }
        check(context.fisherman.heatStatus().intensity() < exposed - 20f, "Roof shade actively cools status");
        float basicCooling = boat.roof().coolingPerSecond();
        boat.roof().restore(2);
        check(boat.roof().coolingPerSecond() > basicCooling, "Roof upgrade improves recovery");
        context.fisherman.heatStatus().expose(200f);
        check(context.fisherman.heatStatus().fatal(), "Heat status has its own fatal threshold");
        context.fisherman.reset();
        check(context.fisherman.heatStatus().intensity() == 0f, "Dawn reset clears heat");
    }

    private static void typhoonBehavior() {
        Boat unprotected = new Boat();
        Boat roofed = new Boat();
        Boat bailed = new Boat();
        roofed.roof().restore(2);
        HazardContext plain = new HazardContext(unprotected, s -> {});
        HazardContext covered = new HazardContext(roofed, s -> {});
        HazardContext working = new HazardContext(bailed, s -> {});
        TyphoonHazard rain = new TyphoonHazard(1, 5);
        TyphoonHazard roofRain = new TyphoonHazard(2, 5);
        TyphoonHazard bailRain = new TyphoonHazard(3, 5);
        for (int i = 0; i < 500; i++) {
            if (!rain.resolved()) rain.update(.1f, plain, false);
            if (!roofRain.resolved()) roofRain.update(.1f, covered, false);
            if (!bailRain.resolved()) bailRain.update(.1f, working, false);
            bailed.pump(.1f);
        }
        check(unprotected.flood() > 85f, "Typhoon produces serious sustained flooding");
        check(roofed.flood() < unprotected.flood() * .8f, "Fabric roof protection reduces rain ingress");
        check(bailed.flood() < 1f, "Bailing counters typhoon water");
        check(unprotected.durability() < 100f, "Typhoon wears actual hull durability");
        unprotected.repairOvernight();
        check(unprotected.durability() == 100f && unprotected.flood() == 0f,
            "Overnight repair prevents permanent post-typhoon progression lockout");
    }

    private static void combinedHeatAndWave() {
        Boat boat = new Boat();
        HazardContext context = new HazardContext(boat, s -> {});
        HeatwaveHazard heat = new HeatwaveHazard(1);
        heat.update(5f, context, false); // The heatwave is already active when the wave arrives.
        context.fisherman.heatStatus().expose(59f - context.fisherman.heatStatus().intensity());
        WaveHazard wave = new WaveHazard(2, 5, 1);
        for (int i = 0; i < 180 && !wave.resolved(); i++) {
            // Brace under the canopy while following the alternating cue.
            context.fisherman.setPosition(0f, WaveHazard.BRACE_Z, true);
            context.waveBraced=true;context.balanceInput=wave.requiredSide();
            context.fisherman.heatStatus().cool(.1f, false, boat.roof());
            heat.update(.1f, context, false);
            wave.update(.1f, context, false);

        }
        check(wave.resolved() && context.fatalReason() == null, "Can brace and balance in time");
        check(!context.fisherman.heatStatus().fatal(), "Permitted overlap does not force fatal heat during balance");
        context.fisherman.setPosition(0f, 2.5f, true);
        float before = context.fisherman.heatStatus().intensity();
        for (int i = 0; i < 50; i++) {
            context.fisherman.heatStatus().cool(.1f, true, boat.roof());
            if (!heat.resolved()) heat.update(.1f, context, false);
        }
        check(context.fisherman.heatStatus().intensity() < before - 30f,
            "After balancing, returning to shade gives real recovery");
    }

    private static void shadeRecoveryNeedsRest() {
        GameSession game = new GameSession(188);
        game.startDay();
        game.fisherman().heatStatus().expose(40f);
        check(castNear(game, game.fish().get(0).id()), "Cast begins for rest-rule test");
        game.tick(.5f, 0f, 2.5f, true);
        check(game.fishing().state() != FishingState.NONE, "Still actively fishing beneath the roof");
        equal(game.heat(), 40f, .001f, "Casting in shade cannot remove accumulated heat");
        HazardContext context = new HazardContext(game.boat(), game.fisherman(), s -> {});
        new HeatwaveHazard(1).update(5f, context, false);
        equal(game.heat(), 40f, .001f, "Roof still prevents new direct-sun exposure while casting");
        game.cancelFishing();
        game.tick(.5f, 0f, 2.5f, true);
        check(game.heat() < 37f, "Putting the line away enables active shade recovery");
    }

    private static void dogBehavior() {
        Dog dog = new Dog();
        dog.spot(12, -7f, 0f);
        check(dog.spottedSpotId() == 12 && dog.alert().contains("port"), "Dog identifies an actual shoal");
        dog.warn("A wave is coming!");
        check(dog.spottedSpotId() == -1 && dog.alert().contains("wave"), "Threat takes priority over fishing alert");
        dog.update(6.1f);
        check(dog.alert().isEmpty() && dog.alertRemaining() == 0f, "Alert expires rather than spamming indefinitely");
        dog.spot(13, 7f, 0f);
        check(dog.spottedSpotId() == -1, "Spot alerts obey cooldown");
        dog.update(6.1f); dog.spot(13, 7f, 0f);
        check(dog.spottedSpotId() == 13, "Later useful alerts resume");
        check(dog.balanceAssist() > 0f && dog.balanceAssist() < .5f, "Dog assists balance without solving it alone");
    }

    private static void componentUpgrades() {
        Boat stock = new Boat();
        Boat upgraded = new Boat();
        upgraded.hull().restore(2);
        upgraded.pump().restore(2);
        stock.addWater(20f);
        upgraded.addWater(20f);
        check(upgraded.flood() < stock.flood(), "Hull reduces water ingress");
        equal(stock.pump().waterPerSecond(),18f,.001f,"Stock bucket bails twice as fast");
        equal(upgraded.pump().waterPerSecond(),(9f+2*4f)*2,.001f,"Pump upgrades retain their bonus at twice the rate");
        check(upgraded.pump().patchSeconds() < stock.pump().patchSeconds(), "Repair kit faster");
        FishingRod stockRod = new FishingRod();
        FishingRod betterRod = new FishingRod();
        betterRod.restore(2);
        check(betterRod.strikeWindow() > stockRod.strikeWindow(), "Rod widens hook window");
        check(betterRod.reelSpeed() > stockRod.reelSpeed()&&betterRod.attractionRadius()>stockRod.attractionRadius(), "Rod improves actual reeling and attraction");
    }

    private static void sunsetFailure() {
        GameSession game = new GameSession(6);
        playDay(game, false);
        check(game.phase() == GameSession.Phase.SHOP, "Sunset automatically settles a shortfall");
        Settlement result = game.settlement();
        check(!result.success() && game.phase() == GameSession.Phase.SHOP, "Food shortage continues campaign");
        check(game.coins() == 0, "No sale without surplus");
        check(game.family().shortfallDays() == 1 && game.family().totalShortfall() == game.family().history().get(0).target(), "Shortfall permanently recorded");
        game.retryDay();
        check(game.dayNumber() == 1 && game.phase() == GameSession.Phase.SHOP, "Completed poor day cannot be erased by retry");
        game.beginNextDay();
        check(game.dayNumber() == 2 && game.familyStory().contains(" of 400 g."), "Later story acknowledges shortage in weight");
    }

    private static void foreshoreHeight() {
        VillageLayoutChecks.run();
        float d = VillageLayout.FORESHORE_WIDTH, z = 0;
        float cusp = .12f * (float)(.6 * Math.sin(.7) + .4 * Math.sin(2.1));
        check(Math.abs(d - 4.1f) < .00001f, "Foreshore is 4.1 metres wide");
        check(Math.abs(VillageLayout.foreshoreHeight(d, z) - cusp + .13f) < .00001f, "Base meets sea level beneath cusp");
        check(Math.abs(VillageLayout.foreshoreHeight(6.9999f, z) - VillageLayout.foreshoreHeight(7.0001f, z)) < .0002f, "Continuous at underwater slope transition");
        check(VillageLayout.ground(VillageLayout.shoreX(z) - 2, z) > .28f, "Sampled land rises inland of the beach lip");
        check(VillageLayout.foreshoreHeight(-2, z) == VillageLayout.ground(VillageLayout.shoreX(z) - 2, z), "Land height is unchanged");
    }

    private static void villageWalking() {
        var landing = VillageLayout.LANDING;
        check(VillageLayout.walkable(landing.x(), landing.z()), "Landing is walkable");
        var shore = VillageLayout.move(landing, 100, 0);
        check(shore.x() <= VillageLayout.shoreX(shore.z()) - .32f && shore.x() > landing.x(), "Walking reaches the shore but cannot enter water");
        var house = VillageLayout.BUILDINGS.get(0);
        var start = new VillageLayout.Point(house.x() + house.width()/2 + 1, house.z());
        var moved = VillageLayout.move(start, -30, 0);
        check(moved.x() > house.x()+house.width()/2, "Large move cannot tunnel through a house");
        check(VillageLayout.walkable(VillageLayout.SHOP.x(), VillageLayout.SHOP.z()), "Shop is reachable");
        check(landing.near(new VillageLayout.Point(VillageLayout.shoreX(landing.z()), VillageLayout.MOORING.z()), 1.5f)
            && Math.abs(landing.z() - VillageLayout.MOORING.z()) < 1f, "Carlo steps ashore on the beach beside the moored boat");
    }

    private static void villageCheckpoint() throws IOException {
        GameSession game = successfulFirstDay(7);
        var visitor = VillageLayout.enter(game);
        check(visitor.equals(VillageLayout.LANDING), "New visitor starts at the landing");
        VillageLayout.move(visitor, 0, -8);
        check(game.dayNumber() == 1 && game.phase() == GameSession.Phase.SHOP, "Walking cannot advance the day");
        UpgradeOffer affordable = game.upgrades().stream().filter(UpgradeOffer::affordable).findFirst().orElseThrow();
        check(game.buyUpgrade(affordable.id()), "Existing shop purchases work");
        Path file = Files.createTempFile("fifth-tide-homecoming-", ".properties");
        try {
            game.save(file);
            GameSession restored = GameSession.load(file);
            check(VillageLayout.enter(restored).equals(VillageLayout.LANDING), "Reload starts at landing");
            check(restored.dayNumber() == 1 && restored.upgradeLevel(affordable.id()) == 1
                && restored.coins() == game.coins(), "Village purchase and wallet survive reload");
        } finally { Files.deleteIfExists(file); }
    }

    private static void homecomingReceipt() {
        Settlement settlement = successfulFirstDay(7).settlement();
        check(!settlement.soldFish().isEmpty(), "Receipt fixture earns surplus");
        var receipt = Settlement.group(settlement.soldFish());
        check(receipt.stream().mapToInt(Settlement.FishGroup::subtotal).sum() == settlement.saleIncome(),
            "Live receipt reconciles to authoritative sale income");
        check(receipt.stream().mapToInt(Settlement.FishGroup::quantity).sum() == settlement.soldFish().size(),
            "Receipt accounts for every sold fish");
        check(receipt.stream().map(Settlement.FishGroup::species).distinct().count() == receipt.size(),
            "Receipt has one row per species");
        check(Settlement.group(List.of()).isEmpty(), "No sales means no line items");
    }

    private static void completedDayRules() {
        GameSession game = successfulFirstDay(7);
        int money = game.coins();
        Settlement original = game.settlement();
        check(game.settle() == original && game.coins() == money, "No repeated sale");
        game.retryDay();
        check(game.phase() == GameSession.Phase.SHOP && game.dayNumber() == 1, "Completed day cannot retry");
        game.startDay();
        check(game.phase() == GameSession.Phase.SHOP, "Story action cannot reopen day");
        check(game.beginNextDay() && game.dayNumber() == 2, "Advance exactly once");
        check(!game.beginNextDay() && game.dayNumber() == 2, "Cannot skip again");
        check(game.catchCount() == 0, "New day does not carry sold or reserved fish");
    }

    private static void shopRules() {
        GameSession game = successfulFirstDay(8);
        int starting = game.coins();
        check(game.buyUpgrade(UpgradeId.ROD), "First rod upgrade");
        check(game.coins() == starting - 600, "First level charged once");
        game.beginNextDay();
        playDay(game,true);game.settle();
        int dayTwoMoney=game.coins();
        check(game.buyUpgrade(UpgradeId.ROD), "Second rod upgrade");
        check(game.coins() == dayTwoMoney - 1100 && game.upgradeLevel(UpgradeId.ROD) == 2, "Second level price");
        int remaining = game.coins();
        check(!game.buyUpgrade(UpgradeId.ROD) && game.coins() == remaining, "Max level cannot charge again");
        game.beginNextDay();
        check(game.upgradeLevel(UpgradeId.ROD) == 2 && game.coins() == remaining, "Equipment and wallet at dawn");
        check(!game.buyUpgrade(UpgradeId.HULL), "Cannot buy from a day story");
    }

    private static void retryCheckpoint() {
        GameSession game = successfulFirstDay(9);
        check(game.buyUpgrade(UpgradeId.HULL), "Buy before next dawn");
        game.beginNextDay();
        playDay(game,true);game.settle();
        check(game.buyUpgrade(UpgradeId.ROD), "Second equipment component");
        game.beginNextDay();
        int dawnMoney = game.coins();
        List<FishView> dawnSpots = game.fish();
        game.startDay();
        catchOne(game);
        check(game.catchCount() == 1, "Attempt has a catch to discard");
        game.boat().addWater(200f);
        game.tick(.1f, false);
        check(game.phase() == GameSession.Phase.FAILED, "Flooding sinks boat");
        game.retryDay();
        check(game.dayNumber() == 3, "Previous day is not replayed");
        check(game.coins() == dawnMoney && game.catchCount() == 0, "No retry profits or wallet loss");
        check(game.upgradeLevel(UpgradeId.HULL) == 1 && game.upgradeLevel(UpgradeId.ROD) == 1,
            "Purchased gear persists");
        check(game.fish().equals(dawnSpots), "Same dawn restored");
        equal(game.timeRemaining(), 180f, .001f, "Full day timer restored");
        check(game.family().history().size() == 2, "Failed current day does not duplicate earlier family result");
    }

    private static void deterministicRetry() {
        GameSession a = new GameSession(123456);
        GameSession b = new GameSession(123456);
        check(a.fish().equals(b.fish()), "Same seed, same dawn");
        a.startDay(); b.startDay();
        catchOne(a); catchOne(b);
        check(a.catches().equals(b.catches()), "Same actions, same fish");
        Fish first = a.catches().get(0);
        a.retryDay(); a.startDay(); catchOne(a);
        check(a.catches().get(0).equals(first), "Retry is deterministic");
    }

    private static void fiveDayCampaign() {
        GameSession game = new GameSession(10);
        for (int day = 1; day <= 5; day++) {
            check(game.dayNumber() == day, "Correct campaign day");
            playDay(game, true);
            Settlement result = game.settlement();
            int caught = result.reservedFish().stream().mapToInt(Fish::grams).sum() + result.soldFish().stream().mapToInt(Fish::grams).sum();
            int settledBalance = game.coins();
            check(game.settle() == result && game.coins() == settledBalance, "Sunset credits sale only once");
            check(caught < result.foodRequired() ? result.foodReserved() == caught : result.foodReserved() >= result.foodRequired(),
                "Actual fish delivered on day " + day);
            check(result.success() == (caught >= result.foodRequired()), "Success reflects actual food on day " + day);
            check(game.family().history().size() == day, "Every completed delivery recorded");
            if (day < 5) {
                check(game.phase() == GameSession.Phase.SHOP, "Shop between days");
                check(game.beginNextDay(), "Advance after settlement, including any shortfall");
            }
        }
        check(game.phase() == GameSession.Phase.WON, "Fifth day wins campaign");
        for (UpgradeId id : UpgradeId.values()) check(game.upgradeLevel(id) == 0, "No mandatory equipment gate");
        check(!game.beginNextDay(), "No sixth day");
        game.retryDay();
        check(game.phase() == GameSession.Phase.WON, "Won campaign cannot replay its last day");
    }

    private static void middaySave() throws IOException {
        Path folder = Files.createTempDirectory("fifth-tide-midday-test-");
        Path path = folder.resolve("save.properties");
        try {
            GameSession game = successfulFirstDay(11);
            check(game.buyUpgrade(UpgradeId.PUMP), "Upgrade before checkpoint");
            game.beginNextDay();
            int dawnMoney = game.coins();
            List<FishView> dawnSpots = game.fish();
            game.startDay();
            catchOne(game);
            game.boat().addWater(20f);
            game.save(path);
            GameSession restored = GameSession.load(path);
            check(restored.phase() == GameSession.Phase.STORY && restored.dayNumber() == 2, "Loads current dawn");
            check(restored.catchCount() == 0 && restored.flood() == 0f, "No live attempt data carried");
            check(restored.coins() == dawnMoney && restored.upgradeLevel(UpgradeId.PUMP) == 1,
                "Dawn wallet and upgrades restored");
            check(restored.fish().equals(dawnSpots), "Dawn randomness restored");
            check(game.catchCount() == 1 && game.phase() == GameSession.Phase.PLAYING, "Save is nonmutating");
        } finally { Files.deleteIfExists(path); Files.deleteIfExists(folder); }
    }

    private static void shopSave() throws IOException {
        Path folder = Files.createTempDirectory("fifth-tide-shop-test-");
        Path path = folder.resolve("save.properties");
        try {
            GameSession game = successfulFirstDay(12);
            check(game.upgrades().stream().noneMatch(o->o.id()==UpgradeId.CRATE), "Legacy crate upgrade is hidden from shop offers");
            game.save(path);
            Files.writeString(path, Files.readString(path).replace("upgrade.CRATE=0", "upgrade.CRATE=1"));
            GameSession restored = GameSession.load(path);
            check(restored.phase() == GameSession.Phase.SHOP && restored.dayNumber() == 1, "Completed-day shop restored");
            check(restored.coins() == game.coins() && restored.upgradeLevel(UpgradeId.CRATE) == 1,
                "Saved purchase retained");
            check(restored.settlement().equals(game.settlement()), "Settlement summary retained");
            int balance = restored.coins();
            restored.settle(); restored.retryDay();
            check(restored.coins() == balance && restored.phase() == GameSession.Phase.SHOP,
                "Load cannot duplicate sales or replay completed day");
            restored.beginNextDay();
            check(restored.dayNumber() == 2 && restored.upgradeLevel(UpgradeId.CRATE) == 1,
                "Next dawn receives purchased gear");
        } finally { Files.deleteIfExists(path); Files.deleteIfExists(folder); }
    }

    private static void victorySave() throws IOException {
        Path folder = Files.createTempDirectory("fifth-tide-victory-test-");
        Path path = folder.resolve("save.properties");
        try {
            GameSession game = new GameSession(13);
            for (int day = 1; day <= 5; day++) {
                playDay(game, true);
                game.settle();
                check(game.family().history().size() == day, "Victory fixture records day " + day);
                if (day < 5) game.beginNextDay();
            }
            game.save(path);
            GameSession restored = GameSession.load(path);
            check(restored.phase() == GameSession.Phase.WON && restored.dayNumber() == 5, "Victory retained");
            check(restored.coins() == game.coins(), "Victory money retained");
            check(restored.family().history().equals(game.family().history()), "Victory retains actual deliveries and shortfalls");
            restored.retryDay();
            check(restored.phase() == GameSession.Phase.WON && !restored.beginNextDay(), "Victory immutable");
        } finally { Files.deleteIfExists(path); Files.deleteIfExists(folder); }
    }

    private static void sevenSpeciesSave() throws IOException {
        Path file = Files.createTempFile("fifth-tide-seven-species-", ".properties");
        try {
            for (boolean victory : new boolean[] {false, true}) {
                GameSession initial = new GameSession(829);
                initial.save(file);
                Properties data = new Properties();
                try (InputStream in = Files.newInputStream(file)) { data.load(in); }
                int day = victory ? 5 : 1, required = day == 5 ? 20 : day * 5;
                List<Fish> reserved = new ArrayList<>(), sold = new ArrayList<>();
                Fish.Species[] species = java.util.Arrays.copyOf(Fish.Species.values(),7);
                Fish.Species[] common = {Fish.Species.SMALL, Fish.Species.SARDINE, Fish.Species.ANCHOVY};
                for (int i = 0; i < required; i++) reserved.add(new Fish(i + 1, common[i % common.length]));
                for (int i = 0; i < species.length; i++) sold.add(new Fish(required + i + 1, species[i]));
                // Economy 3 sold whole fish at the halved rarity prices.
                int income = sold.stream().mapToInt(f -> f.species().legacyPrice()).sum();
                List<String> family = new ArrayList<>();
                for (int completed = 1; completed <= day; completed++) {
                    int target = completed == 5 ? 20 : completed * 5;
                    family.add(completed + ":" + target + ":" + target + ":0");
                }
                data.setProperty("phase", victory ? "WON" : "SHOP");
                data.setProperty("day", Integer.toString(day));
                data.setProperty("economy", "3");
                data.setProperty("family", String.join(",", family));
                data.setProperty("reserved", encodeTestFish(reserved));
                data.setProperty("sold", encodeTestFish(sold));
                data.setProperty("coins", Integer.toString(income - UpgradeId.ROD.costAtLevel(0)));
                data.setProperty("settlement.balance", Integer.toString(income));
                data.setProperty("upgrade.ROD", "1");
                try (OutputStream out = Files.newOutputStream(file)) { data.store(out, "Seven-species completed-save fixture"); }
                GameSession restored = GameSession.load(file);
                check(restored.settlement().reservedFish().equals(reserved) && restored.settlement().soldFish().equals(sold),
                    "Schema two restores all old and new species in " + restored.phase());
                check(restored.coins() == income - UpgradeId.ROD.costAtLevel(0)
                    && restored.upgradeLevel(UpgradeId.ROD) == 1, "Completed purchase and wallet survive");
                check(restored.settlement().saleIncome() == income && restored.family().history().size() == day,
                    "Species prices and completed family history survive");
                restored.save(file);
                GameSession again = GameSession.load(file);
                check(again.settlement().equals(restored.settlement()) && again.coins() == restored.coins(),
                    "A write/read roundtrip preserves every physical fish and payment");
                int wallet = again.coins();
                again.settle(); again.retryDay();
                check(again.coins() == wallet && again.phase() == restored.phase(), "No duplicate sale or completed-day replay");
            }
        } finally { Files.deleteIfExists(file); }
    }

    private static String encodeTestFish(List<Fish> fish) {
        return String.join(",", fish.stream().map(f -> f.id() + ":" + f.species().name()).toList());
    }

    private static void invalidInput() throws IOException {
        GameSession game = new GameSession(14);
        game.startDay();
        game.tick(Float.NaN, false);
        game.tick(Float.POSITIVE_INFINITY, false);
        game.tick(-2f, false);
        equal(game.timeRemaining(), 180f, .001f, "Invalid deltas do not corrupt clock");
        check(!game.beginCast(Float.NaN,0,false), "Invalid cast position rejected");
        Path folder = Files.createTempDirectory("fifth-tide-invalid-test-");
        Path path = folder.resolve("save.properties");
        try {
            Files.writeString(path, "schema=2\nseed=1\nphase=STORY\nday=6\ncoins=0\n");
            expect(IOException.class, () -> GameSession.load(path));
            Files.writeString(path, "schema=999\n");
            expect(IOException.class, () -> GameSession.load(path));
        } finally { Files.deleteIfExists(path); Files.deleteIfExists(folder); }
    }

    private static void shortfallSave() throws IOException {
        Path folder = Files.createTempDirectory("fifth-tide-shortfall-test-");
        Path path = folder.resolve("save.properties");
        try {
            GameSession game = new GameSession(201);
            playDay(game, false);
            Settlement result = game.settle();
            check(!result.success() && game.phase() == GameSession.Phase.SHOP, "Poor catch still settles");
            game.save(path);
            check(Files.readString(path).contains("schema=4"), "Catch log uses save schema four");
            GameSession restored = GameSession.load(path);
            check(restored.family().history().equals(game.family().history()), "Family history survives save/load");
            check(!restored.settlement().success() && restored.coins() == 0, "Shortfall summary has no invented sale");
            restored.beginNextDay();
            check(restored.familyStory().contains(" of 400 g."), "Later-day narrative reflects actual prior shortage");
            restored.startDay(); restored.boat().addWater(200f); restored.tick(.1f, 0f, .4f, false);
            restored.retryDay();
            check(restored.family().shortfallDays() == 1 && restored.dayNumber() == 2,
                "Death retry does not erase completed-day hardship");
            restored.save(path);
            check(GameSession.load(path).family().totalShortfall() == restored.family().totalShortfall(), "Dawn saves also preserve family record");
        } finally { Files.deleteIfExists(path); Files.deleteIfExists(folder); }
    }

    private static void shortfallCampaign() {
        GameSession game = new GameSession(202);
        for (int day = 1; day <= 5; day++) {
            playDay(game, false);
            check(!game.settle().success(), "No catch means shortfall on day " + day);
            check(game.coins() == 0, "No money created from a poor catch");
            if (day < 5) {
                check(game.beginNextDay(), "A shortfall does not block campaign progress");
                check(game.durability() == 100f && game.flood() == 0f, "Boat viable at next dawn without buying upgrades");
            }
        }
        check(game.phase() == GameSession.Phase.WON, "Five completed days reach ending despite hardship");
        // 0.4 + 0.6 kg, then half of each shortfall carries from Day 3: 1.5 + 0.3, 0.9 + 0.9, 0.9 + 0.9 kg.
        check(game.family().shortfallDays() == 5 && game.family().totalShortfall() == 6_400
            && game.family().history().stream().allMatch(d -> d.byWeight() && d.provided() == 0),
            "Every family shortage remains in campaign history");
        check(game.family().unpaidBills() > 0, "Bills nobody could pay stay owed");
        check(!game.family().allDaysFed(), "Ending can distinguish hardship from full provision");
    }

    private static void fatalHeatRetry() {
        GameSession game = successfulFirstDay(203);
        game.beginNextDay();
        int day = game.dayNumber();
        List<FamilyDay> history = game.family().history();
        game.startDay();
        game.fisherman().heatStatus().expose(100f);
        game.tick(.001f, 0f, .4f, false);
        // Directly reaching 100 must fail before natural cooling can erase the fatal transition.
        check(game.phase() == GameSession.Phase.FAILED, "Fatal heat ends the attempt");
        game.retryDay();
        check(game.dayNumber() == day && game.heat() == 0f && game.durability() == 100f,
            "Fatal-status retry restores this dawn");
        check(game.family().history().equals(history), "Completed family history unchanged");
    }

    /** Ideal-input simulation verifies domain reachability; it does not simulate walking or rendering. */
    private static void playDay(GameSession game, boolean fish) {
        game.startDay();
        int ticks = autoplay(game, fish, () -> false);
        check(ticks < 10000, "Day reaches a terminal phase");
        if (game.awaitingShoreChoice()) game.settle();
        GameSession.Phase settledPhase = game.practiceMode() || game.dayNumber() == 5
            ? GameSession.Phase.WON : GameSession.Phase.SHOP;
        check(game.phase() == settledPhase, "Autoplayer settled automatically on day " + game.dayNumber()
            + ": " + game.message());
    }

    /** Survive the day's hazards until {@code stop} holds or the day ends. Returns the ticks used. */
    private static int autoplay(GameSession game, boolean fish, java.util.function.BooleanSupplier stop) {
        int ticks = 0;
        boolean cooling = false;
        while (game.phase() == GameSession.Phase.PLAYING && !stop.getAsBoolean() && ticks++ < 10000) {
            check(game.hazards().size() <= game.day().maxHazards(), "Concurrent hazard cap");
            check(game.fish().size() <= 19, "Concurrent fishing spot cap");
            HazardView shark = game.hazards().stream().filter(h -> h.type() == Hazard.Type.SHARK).findFirst().orElse(null);
            HazardView task = game.hazards().stream()
                .filter(h -> h.type() == Hazard.Type.LEAK)
                .findFirst().orElse(null);
            float x = 0f, z = .4f;
            boolean shade = false;
            if (game.heat() > 52f) cooling = true;
            if (game.heat() < 12f) cooling = false;
            boolean brace=game.balanceSide()!=0&&(game.waveStrength()>=.55f
                ||game.flood()<=18f&&shark==null&&task==null);
            game.braceWave(brace);
            if (brace) {
                game.cancelFishing();
                x = 0; z = WaveHazard.BRACE_Z;shade=true;
            } else if(game.flood()>60f) {
                game.cancelFishing();x=.35f;z=1.4f;shade=true;game.bailWater(.05f);
            } else if (cooling) {
                game.cancelFishing();
                x = 0f; z = 2.5f; shade = true;
            } else if (shark != null) {
                game.cancelFishing();
                x = Math.copySign(.35f, shark.x()); z = shark.z();
                game.spearShark(shark.id(), x, z);
            } else if (task != null) {
                game.cancelFishing();
                x=Math.copySign(.35f,task.x());z=task.z();
                game.patchLeak(task.id(), .05f);
            } else if (game.flood() > 18f) {
                game.cancelFishing();
                x=.35f;
                game.bailWater(.05f);
            } else if (fish) {
                if (game.fishing().state()==FishingState.HOOKED) driveChallenge(game);
                else if (game.fishing().state() == FishingState.NONE && !game.fish().isEmpty())
                    castNear(game, game.fish().get(0).id());
            }
            check(BoatDeck.contains(x,z),"Driver remains on measured floor");
            game.tick(.05f, x, z, BoatDeck.shade(x,z), game.balanceSide());
        }
        return ticks;
    }

    /** Day 5 played past the 60% squall, Carlo free to stand over the hatch. */
    private static GameSession atRadioWindow() {
        GameSession game = atDay(5);
        autoplay(game, false, () -> game.dayProgress() >= GameSession.RADIO_HATCH_UNLOCK_PROGRESS
            && game.canReachRadioHatch(0, BoatDeck.RADIO_HATCH_Z));
        check(game.phase() == GameSession.Phase.PLAYING && game.canReachRadioHatch(0, BoatDeck.RADIO_HATCH_Z),
            "Day 5 reaches the radio window");
        return game;
    }

    /** Look at the hatch, in reach, for {@code seconds} in small frames. */
    private static boolean lookAtHatch(GameSession game, float seconds, float x, float z) {
        boolean noticed = false;
        for (int i = 0; i < Math.round(seconds / .05f); i++) noticed = game.watchRadioHatch(.05f, x, z, true);
        return noticed;
    }

    /** The real path: wait for the squall, look at the hatch for 1.6 s, then open it. */
    private static boolean findRadio(GameSession game) {
        lookAtHatch(game, 1.6f, 0, BoatDeck.RADIO_HATCH_Z);
        return game.turnOnRadio(0, BoatDeck.RADIO_HATCH_Z);
    }

    private static void radioHatchGate() throws Exception {
        GameSession game = atDay(5);
        check(!game.radioHatchAvailable(), "The hatch is shut at dawn");
        check(!game.watchRadioHatch(5f, 0, BoatDeck.RADIO_HATCH_Z, true) && !game.turnOnRadio(0, BoatDeck.RADIO_HATCH_Z),
            "A long look at dawn cannot open it");
        autoplay(game, false, () -> game.dayProgress() >= .595f);
        check(game.phase() == GameSession.Phase.PLAYING && game.dayProgress() < .6f && !game.radioHatchAvailable(),
            "The hatch is still shut just before 60%: " + game.dayProgress());
        check(!lookAtHatch(game, 3.4f, 0, BoatDeck.RADIO_HATCH_Z) && !game.turnOnRadio(0, BoatDeck.RADIO_HATCH_Z),
            "Looking before the squall cannot open it");
        autoplay(game, false, () -> game.dayProgress() >= .6f);
        check(game.phase() == GameSession.Phase.PLAYING && game.radioHatchAvailable(),
            "The hatch unlocks at 60%: " + game.dayProgress());
        check(!atDay(4).radioHatchAvailable(), "The hatch is Day 5 only");
    }

    private static void radioHatchDwell() throws Exception {
        GameSession game = atRadioWindow();
        float x = 0, z = BoatDeck.RADIO_HATCH_Z;
        check(GameSession.RADIO_HATCH_DWELL_SECONDS == 1.5f, "Dwell is 1.5 s");
        check(!lookAtHatch(game, 1.4f, x, z) && !game.turnOnRadio(x, z), "1.4 s is not long enough");
        check(lookAtHatch(game, .2f, x, z), "1.6 s of steady looking notices the hatch");
        check(!game.watchRadioHatch(.05f, x, z, false) && !game.turnOnRadio(x, z), "Looking away resets the dwell");
        check(!lookAtHatch(game, 1.4f, x, z), "After looking away the full 1.5 s starts again");
        check(!game.watchRadioHatch(.05f, 0, -2f, true) && !game.turnOnRadio(0, -2f), "Out of reach resets the dwell");
        check(!lookAtHatch(game, 1.4f, x, z), "After stepping away the full 1.5 s starts again");
        check(lookAtHatch(game, .2f, x, z), "Steady look in reach notices the hatch again");
        check(game.turnOnRadio(x, z), "The noticed hatch opens");
        check(game.ending() == GameSession.Ending.GOOD, "The radio starts the good ending");
    }

    private static void radioHatchSight() throws Exception {
        float eyeY = BoatDeck.FLOOR_Y + 1.4f, eyeZ = BoatDeck.RADIO_HATCH_Z - 1.1f;
        float dy = BoatDeck.FLOOR_Y - eyeY, dz = BoatDeck.RADIO_HATCH_Z - eyeZ;
        float n = (float)Math.sqrt(dy * dy + dz * dz);
        check(BoatDeck.radioHatchInSight(0, eyeY, eyeZ, 0, dy / n, dz / n), "Crosshair on the lid centre");
        check(!BoatDeck.radioHatchInSight(0, eyeY, eyeZ, 0, 0, 1), "Looking ahead misses the lid");
        float far = BoatDeck.RADIO_HATCH_Z + BoatDeck.RADIO_HATCH_HALF_Z + .15f - eyeZ;
        float m = (float)Math.sqrt(dy * dy + far * far);
        check(!BoatDeck.radioHatchInSight(0, eyeY, eyeZ, 0, dy / m, far / m), "Planks past the lid are not the hatch");
        float side = BoatDeck.RADIO_HATCH_HALF_X + .12f;
        float k = (float)Math.sqrt(side * side + dy * dy + dz * dz);
        check(!BoatDeck.radioHatchInSight(0, eyeY, eyeZ, side / k, dy / k, dz / k), "Planks beside the lid are not the hatch");
    }

    private static void goodEndingText() throws Exception {
        String dash = "\u2014", doubleHyphen = "--";
        List<String> text = new ArrayList<>(EndingDirector.credits());
        text.add(EndingDirector.GOOD_EPILOGUE);
        GameSession game = atRadioWindow();
        check(findRadio(game), "Turn on the radio at the hatch");
        boolean epilogue = false;
        EndingDirector film = game.endingDirector();
        for (int i = 0; i < 600 && film.beat() != EndingDirector.Beat.END; i++) {
            if (!game.story().line().isEmpty()) text.add(game.story().line());
            if (!film.epilogue().isEmpty()) {
                check(film.beat() == EndingDirector.Beat.FADE, "The epilogue plays on the black fade");
                epilogue = true;
                text.add(film.epilogue());
            }
            film.advance(.1f);
        }
        check(epilogue, "The good ending shows its epilogue");
        check(EndingDirector.GOOD_EPILOGUE.contains("Maria and Vincent") && EndingDirector.GOOD_EPILOGUE.contains("typhoon safely"),
            "The epilogue says the family rode out the typhoon safely");
        for (String line : text)
            check(!line.contains(dash) && !line.contains(doubleHyphen), "No em dash in: " + line);
        Properties day = new Properties();
        try (InputStream in = GameSessionTests.class.getResourceAsStream("/story/day5.properties")) {
            check(in != null, "Day 5 script exists");
            day.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        }
        for (String key : day.stringPropertyNames())
            check(!day.getProperty(key).contains(dash) && !day.getProperty(key).contains(doubleHyphen), "No em dash in " + key);
    }

    private static GameSession successfulFirstDay(long seed) {
        GameSession game = new GameSession(seed);
        playDay(game, true);
        check(game.settle().success(), "First-day fixture succeeded");
        return game;
    }

    private static void catchLogRules() throws Exception {
        CatchLog log=new CatchLog();
        check(log.record(Fish.Species.SARDINE,1),"First landing discovers a fish");
        check(!log.record(Fish.Species.SARDINE,2),"Repeat landing is silent");
        check(log.entry(Fish.Species.SARDINE).count()==2&&log.entry(Fish.Species.SARDINE).firstDay()==1,"Count and first day retained");
        check(log.discoveries()==1,"Only discovery increments notification serial");
        expect(UnsupportedOperationException.class,()->log.entries().clear());
        for(var species:Fish.Species.active()) {
            var page=FishGuide.page(species);
            check(!page.habitat().isBlank()&&!page.diet().isBlank()&&!page.note().isBlank()&&!page.sources().isEmpty(),"Complete guide for "+species);
            check(page.sources().stream().allMatch(source->source.url().startsWith("https://")),"Source attribution");
        }
        GameSession game=new GameSession(217);
        game.startDay();catchOne(game);
        check(game.catchLog().entries().size()==1,"Real catch path records discovery");
        Path file=Files.createTempFile("catch-log-", ".properties");
        try {
            game.save(file);
            check(GameSession.load(file).catchLog().entries().isEmpty(),"At-sea load rolls back discovery with the day");
            game.retryDay();check(game.catchLog().entries().isEmpty(),"Retry rolls back discovery");
            game.startDay();catchOne(game);game.finishDay();
            var saved=game.catchLog().entries();game.save(file);
            var restored=GameSession.load(file);
            check(restored.catchLog().entries().equals(saved),"Completed catch log round trip");
            check(restored.catchLog().discoveries()==0,"Loading does not announce discoveries");
            check(restored.beginNextDay(),"Next day opens");restored.startDay();catchOne(restored);restored.retryDay();
            check(restored.catchLog().entries().equals(saved),"Later retry retains previous day records");
            Properties props=new Properties();try(var in=Files.newInputStream(file)){props.load(in);}
            props.setProperty("schema","2");props.remove("catchLog");try(var out=Files.newOutputStream(file)){props.store(out,"");}
            var legacy=GameSession.load(file);
            check(!legacy.catchLog().entries().isEmpty()&&legacy.catchLog().entries().stream().allMatch(e->e.firstDay()==0),"Legacy settlement recovered without invented first day");
            legacy.save(file);check(GameSession.load(file).catchLog().entries().equals(legacy.catchLog().entries()),"Migrated log survives saving");
            props.setProperty("schema","3");props.setProperty("catchLog","SARDINE:1:2,SARDINE:1:3");
            try(var out=Files.newOutputStream(file)){props.store(out,"");}expect(IOException.class,()->GameSession.load(file));
            props.setProperty("catchLog","TUNA:5:1");try(var out=Files.newOutputStream(file)){props.store(out,"");}expect(IOException.class,()->GameSession.load(file));
            var practice=new GameSession(217);practice.startPracticeDay(1);practice.startDay();catchOne(practice);
            check(!practice.catchLog().entries().isEmpty(),"Practice has its own field notes");
            expect(IOException.class,()->practice.save(file));
            check(game.catchLog().entries().equals(saved),"Practice cannot change campaign knowledge");
        } finally {Files.deleteIfExists(file);}
    }

    private static GameSession atDay(int day) {
        var game = new GameSession(217);
        while (game.dayNumber() < day) {
            game.startDay();
            game.finishDay();
            check(game.beginNextDay(), "Campaign advances after sunset");
        }
        game.startDay();
        return game;
    }

    private static void tunaGoal() throws Exception {
        GameSession game = atDay(3);
        check(!game.tunaCaughtOnDayThree(), "The optional goal starts incomplete");
        game.story().update(30);
        catchSpecies(game, Fish.Species.TUNA);
        check(game.tunaCaughtOnDayThree() && game.story().sceneId().equals("tuna-caught"),
            "The first tuna queues Carlo's scene");
        game.story().update(30);
        game.developerSpawnFish(Fish.Species.TUNA);
        catchSpecies(game, Fish.Species.TUNA);
        check(game.story().line().isEmpty(), "Later tuna catches do not replay the scene");
        GameSession missed = atDay(3);
        check(missed.finishDay() && !missed.tunaCaughtOnDayThree(), "Day 3 can finish without tuna");
        missed.reachShore();
        var rosa = missed.ashore().neighbours().stream().filter(n -> n.id().equals("rosa")).findFirst().orElseThrow();
        check(!missed.talkAshore(VillageLayout.LANDING), "The interact key needs a nearby neighbour");
        check(missed.talkAshore(rosa.position()), "Carlo can greet Rosa");
        missed.story().advanceLine();
        check(missed.story().line().isEmpty(), "Rosa has no tuna reaction without a tuna");
        Path file = Files.createTempFile("tuna-goal-", ".properties");
        try {
            game.save(file);
            check(!GameSession.load(file).tunaCaughtOnDayThree(), "At-sea save restores dawn");
            game.finishDay();
            game.reachShore();
            check(game.talkAshore(rosa.position()), "Carlo can greet Rosa with his catch");
            game.story().advanceLine();
            check(game.story().line().contains("tuna"), "Rosa reacts to the tuna that Carlo landed");
            game.save(file);
            game = GameSession.load(file);
            game.reachShore();
            check(game.talkAshore(rosa.position()) && game.story().sceneId().equals("neighbour-rosa-tuna"),
                "Reload leaves Rosa's unfinished tuna reaction available without replaying her greeting");
            game.story().advanceLine();
            check(!game.talkAshore(rosa.position()), "Rosa has no new dialogue after both scenes complete");
            check(game.beginNextDay(), "Day 4 opens");
            game.save(file);
            check(GameSession.load(file).tunaCaughtOnDayThree(), "Later days can react to the Day 3 catch");
        } finally { Files.deleteIfExists(file); }
    }

    private static void oddFish() throws Exception {
        for (int day = 1; day <= 5; day++) {
            long count = atDay(day).fish().stream().filter(f -> f.species().displayName().equals("???")).count();
            check(count == (day == 4 ? 1 : 0), "Exactly one unidentified fish on Day 4 only");
        }
        GameSession game = atDay(4);
        Fish.Species species = game.fish().stream().map(FishView::species)
            .filter(s -> s.displayName().equals("???")).findFirst().orElseThrow();
        catchSpecies(game, species);
        check(game.story().sceneId().equals("odd-fish"), "The catch triggers the unidentified fish scene");
        game.tick(8f, true);
        check(game.fish().stream().noneMatch(f -> f.species() == species), "The fish does not respawn");
        game.finishDay();
        check(game.awaitingShoreChoice(), "Day 4 waits for the keep-or-sell choice at the shore");
        game.settle();
        Path file = Files.createTempFile("odd-fish-", ".properties");
        try {
            game.save(file);
            GameSession restored = GameSession.load(file);
            CatchLog.Entry notebook = restored.catchLog().entry(species);
            check(notebook.firstDay() == 4 && notebook.count() == 1 && notebook.equals(game.catchLog().entry(species))
                && species.validGrams(notebook.recordGrams()),
                "The checkpoint preserves the notebook entry");
            check(restored.catches().stream().anyMatch(f -> f.species() == species),
                "The checkpoint preserves the settled fish");
            check(restored.fish().stream().noneMatch(f -> f.species() == species), "A completed checkpoint cannot respawn the catch");
        } finally { Files.deleteIfExists(file); }
    }

    private static void radioEnding() throws Exception {
        check(!atDay(4).turnOnRadio(0f, BoatDeck.RADIO_HATCH_Z), "The hatch interaction is Day 5 only");
        GameSession game = atRadioWindow();
        check(!game.turnOnRadio(0f, -2f), "The radio must be within reach");
        check(!game.turnOnRadio(0f, BoatDeck.RADIO_HATCH_Z), "An unnoticed hatch stays shut");
        check(findRadio(game), "The hatch opens and the radio switches on");
        check(!game.turnOnRadio(0f, BoatDeck.RADIO_HATCH_Z), "The report plays once");
        check(game.story().cutsceneActive() && game.story().sceneId().equals("radio-found"), "Radio plays a cutscene");
        game.story().advanceLine();
        check(game.story().line().contains("Signal No. 4") && game.story().line().endsWith("Barangay Trintsera."),
            "The alert names Trintsera last");
        game.story().advanceLine();
        check(game.story().line().equals("Typhoon..."), "The reporter is cut off before the title");
        game.story().advanceLine();
        check(game.phase() == GameSession.Phase.WON && game.ending() == GameSession.Ending.GOOD
            && game.story().line().isEmpty(), "The report ends the campaign with no additional scene");
        Path file = Files.createTempFile("good-ending-", ".properties");
        try {
            game.save(file);
            check(GameSession.load(file).ending() == GameSession.Ending.GOOD, "The completed checkpoint retains the good ending");
        } finally { Files.deleteIfExists(file); }
    }
    private static void noRadioEnding() throws Exception {
        GameSession game = atDay(5);
        playDay(game, false);
        check(game.phase() == GameSession.Phase.WON && game.ending() == GameSession.Ending.BAD && game.story().cutsceneActive()
            && game.story().sceneId().equals("bad-ending"), "Sunset plays the bad ending cutscene");
        while (game.story().cutsceneActive() && !game.story().line().contains("I just need to make it through."))
            game.story().advanceLine();
        check(game.story().cutsceneActive(), "Carlo prays on the overturned hull");
        Path file = Files.createTempFile("bad-ending-", ".properties");
        try {
            game.save(file);
            GameSession restored = GameSession.load(file);
            check(restored.ending() == GameSession.Ending.BAD,
                "The completed checkpoint retains the bad ending");
        } finally { Files.deleteIfExists(file); }
    }
    private static void goodFilm() throws Exception {
        GameSession game = atRadioWindow();
        check(findRadio(game), "Turn on the radio at the hatch");
        List<String> beats = new ArrayList<>();
        for (String frame : endingFrames(game)) {
            String beat = frame.split("\\|", 2)[0];
            if (beats.isEmpty() || !beats.get(beats.size() - 1).equals(beat)) beats.add(beat);
        }
        check(beats.equals(List.of("REPORT", "TITLE", "FADE", "END")), "Good ending beats: " + beats);
        check(beats.stream().noneMatch(b -> b.equals("REUNION") || b.equals("EVACUATION")),
            "No shore reunion or evacuation scene");
        check(java.util.Arrays.stream(EndingDirector.Beat.values())
            .noneMatch(b -> b.name().equals("REUNION") || b.name().equals("EVACUATION")), "The shore beats are gone");
        check(EndingDirector.goodBeats().equals(beats.stream().map(EndingDirector.Beat::valueOf).toList()),
            "The timeline plays every good beat");
        game.endingDirector().advance(10);
        check(game.endingDirector().beat() == EndingDirector.Beat.END, "The ending stays complete");
    }
    private static void badFilm() throws Exception {
        GameSession game = atDay(5);
        playDay(game, false);
        List<String> beats = endingFrames(game).stream().distinct().toList();
        check(beats.equals(List.of("ENGINE_FAIL|", "QUIET_PAUSE|", "CAPSIZE|", "CLIMB|", "PRAYER|", "FADE|", "END|")),
            "Bad ending beats: " + beats);
    }
    private static List<String> endingFrames(GameSession game) {
        EndingDirector film = game.endingDirector();
        List<String> frames = new ArrayList<>();
        for (int i = 0; i < 600; i++) {
            frames.add(film.beat() + "|");
            if (film.beat() == EndingDirector.Beat.END) return frames;
            film.advance(.1f);
        }
        throw new AssertionError("Ending never completed");
    }

    private static void catchSpecies(GameSession game, Fish.Species species) {
        var fish = game.fish().stream().filter(f -> f.species() == species).findFirst();
        check(fish.isPresent(), species + " is available");
        check(castNear(game, fish.orElseThrow().id()), "Can cast at " + species);
        awaitStrike(game);
        finishChallenge(game);
        check(game.catches().get(game.catchCount() - 1).species() == species, "Landed " + species);
    }

    private static void catchOne(GameSession game) {
        check(!game.fish().isEmpty(), "Spot exists for fishing test");
        check(castNear(game, game.fish().get(0).id()), "Can cast");
        awaitStrike(game);
        finishChallenge(game);
    }

    private static void driveChallenge(GameSession game) {
        FishingView fish=game.fishing();
        if(fish.state()!=FishingState.HOOKED)return;
        FishingChallenge.View challenge=fish.challenge();
        switch(challenge.mode()) {
            case TENSION, FINE_TENSION -> game.setFishingHeld(fish.tension()<(challenge.targetStart()+challenge.targetEnd())*.5f);
            case MASH, SINGLE_TAP, RANDOM_KEY, ALTERNATE -> game.pressFishingControl(challenge.nextInput());
            case TIMING -> {
                if(challenge.marker()>=challenge.targetStart()&&challenge.marker()<=challenge.targetEnd())
                    game.pressFishingControl(challenge.nextInput());
            }
            case RHYTHM -> {
                if(challenge.beats().stream().anyMatch(beat->Math.abs(challenge.marker()-beat)<=challenge.beatTolerance()))
                    game.pressFishingControl(challenge.nextInput());
            }
            default -> { }
        }
    }
    private static void finishChallenge(GameSession game) {
        int before=game.catchCount();
        for(int i=0;i<800&&game.fishing().state()!=FishingState.NONE;i++) {driveChallenge(game);game.tick(.02f,0,.4f,true);}
        check(game.catchCount()==before+1,"Controlled reel lands one bitten fish");
    }
    private static void awaitStrike(GameSession game) {
        for(int i=0;i<300&&game.fishing().state()!=FishingState.HOOKED;i++)game.tick(.05f,0,.4f,true);
        check(game.fishing().state()==FishingState.HOOKED,"A bite starts the challenge automatically");
    }

    private static List<Fish> fishList(int count) {
        List<Fish> fish = new ArrayList<>();
        for (int i = 1; i <= count; i++) fish.add(new Fish(i, Fish.Species.SMALL));
        return fish;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void equal(float actual, float expected, float tolerance, String message) {
        check(Math.abs(actual - expected) <= tolerance, message + " (actual " + actual + ", expected " + expected + ")");
    }

    private static void expect(Class<? extends Throwable> type, CheckedRunnable action) {
        try { action.run(); }
        catch (Throwable error) {
            if (type.isInstance(error)) return;
            throw new AssertionError("Expected " + type.getSimpleName() + ", got " + error, error);
        }
        throw new AssertionError("Expected " + type.getSimpleName() + " to be thrown");
    }

    private static void run(String name, CheckedRunnable test) {
        try { test.run(); passed++; System.out.println("PASS " + name); }
        catch (Throwable error) {
            failed++;
            System.err.println("FAIL " + name + ": " + error);
            error.printStackTrace(System.err);
        }
    }

    @FunctionalInterface private interface CheckedRunnable { void run() throws Exception; }
}
