package com.mariana.render;

import com.mariana.model.CapsizeMotion;

import java.util.ArrayList;
import java.util.List;

public final class SceneState {
    public static final float CATCH_REEL_SECONDS=.4f, CATCH_LINGER_SECONDS=2f;
    public static final float CATCH_SECONDS=CATCH_REEL_SECONDS+CATCH_LINGER_SECONDS;
    public static final float CATCH_DISPLAY_START=CATCH_LINGER_SECONDS/CATCH_SECONDS;
    public boolean radioHatch;
    public List<com.mariana.model.FishView> fish = List.of();
    public List<com.mariana.model.Fish.Species> catchFish = List.of();
    public float baitX,baitZ,castFlight=1,lineTension;
    public int hookedFishId = -1;
    public float fightSeconds, reelDistance, catchX, catchY, catchZ;
    public int catchSerial;
    public boolean bite;
    public float rain, wind, castKick, reelKick, workAmount, catchAmount;
    public float playerX,playerZ;
    public int rodLevel;
    public com.mariana.model.Fish.Species catchSpecies=com.mariana.model.Fish.Species.SARDINE;
    public float time, storm, dayProgress, flood, waveImpact, lightning;
    /** Morning light before dawn: 1 dark blue with lamps lit, 0 the 05:00 light at sea. */
    public float predawn;
    public boolean stormBolt;
    /** Which strike the bolt belongs to: seeds its bearing, zigzag and fork. */
    public int boltSeed;
    public int day = 1;
    public boolean fishing;
    public boolean fishOnLine;
    public boolean charging, reeling, toolTarget;
    public float castCharge, toolTargetX, toolTargetY, toolTargetZ;
    public List<LeakVisual> leaks = new ArrayList<>();
    public List<SharkVisual> sharks = new ArrayList<>();
    /** Selected hotbar tool: ROD, BUCKET, HAMMER or SPEAR. */
    public String equippedTool = "ROD";
    /** Typhoon-only marine fog; zero leaves normal weather visibility intact. */
    public float fogAmount;
    public boolean spearEquipped;
    public float spearKick;
    public float swingKick;
    /** Carlo faces aft while bailing: the bucket's stroke runs toward the stern, in front of him. */
    public boolean bailAft;
    /** Set by the renderer: a bucket stroke is under way (it finishes even after bailing stops). */
    public boolean bucketCycling;
    public float repairProgress;
    /** A hidden-tools deck view, such as the tally, still travels with the hull. */
    public boolean deckCamera;
    public List<com.mariana.model.BirdHazard.View> birds=List.of();
    public boolean cinematic, aboardFilm;

    public boolean dayOneRideHome() { return aboardFilm && augustin; }
    /** Augustin aboard on Day 1: where he looks, where he stands and the clip he plays, and his winks at the child. */
    public boolean augustin;
    public com.mariana.model.AugustinVoice.Gaze augustinGaze = com.mariana.model.AugustinVoice.Gaze.CHILD;
    public com.mariana.model.AugustinRoutine.Pose augustinPose = new com.mariana.model.AugustinRoutine().pose();
    public int augustinWinks;
    public boolean shore;
    /** The title screen's view of the village: houses and the moored bangka only, no people at all. */
    public boolean titleBackdrop;
    /** Carlo is inside the family home; the camera is in house-local metres. */
    public boolean indoors;
    public com.mariana.model.HousePlan.Doors houseDoors;
    public boolean cutsceneOpening;
    public com.mariana.model.AshoreDirector ashore;
    public com.mariana.model.VillageLayout.Point villagePosition = com.mariana.model.VillageLayout.LANDING;
    public com.mariana.model.MorningDirector morning;
    /** The ending camera is in deck-local metres (Carlo's seat on the bangka). */
    public boolean endingAboard;
    public com.mariana.model.EndingDirector.Beat endingBeat;
    public float endingProgress, endingRoll;
    /** 0 = engine off and still; drives its shake, the propeller and the engine sound together. */
    public float engineThrottle;
    public CapsizeMotion capsizeMotion;

    public float submersion() {
        if(deathPose)return deathSubmersion;
        return endingBeat == com.mariana.model.EndingDirector.Beat.CAPSIZE
            ? com.mariana.model.EndingDirector.capsizeSubmersion(endingProgress) : 0;
    }
    public float boatX, boatZ, boatYaw, travelWake;
    public boolean deathPose;
    public float deathSink, deathRoll, deathSubmersion;
    public boolean steadyCamera;
    /** First-person strafe roll in degrees. */
    public float strafeRoll;

    public boolean rodVisible = true;
    public float braceAmount, cameraBob;
    public float heat, boatTilt;
    public float leakDanger, sharkDanger;
    public boolean bailing, heatwave;
    public float waveAge;
    public int wavePortMask, waveCrestCount=com.mariana.model.WaveHazard.CREST_COUNT, waveImpactSide=1;
    public int balanceSide;
    /** Signed player-controlled lean about the bracing pivot, in degrees. */
    public float counterbalanceLean;
    public final List<SharkStrikeVisual> sharkStrikes = new ArrayList<>();

    public int fightSplashPulse() { return fishing && fishOnLine ? (int)(fightSeconds / .32f) : -1; }

    public record SharkStrikeVisual(float x, float z, float start, boolean repelled) {
        private static final float RETREAT_SPEED = 2.6f;
        private static final float FADE_START_DISTANCE = 3f, FADE_END_DISTANCE = 6f;
        static final float BLOOD_SECONDS = 1.3f;

        // Measure how far the shark has swum outboard from its position at the hit.
        float outboardDistance(float now) { return Math.max(0f, now - start) * RETREAT_SPEED; }

        float retreatOpacity(float distance) {
            return 1f - FishingMotion.ease((distance - FADE_START_DISTANCE) / (FADE_END_DISTANCE - FADE_START_DISTANCE));
        }

        public boolean expired(float now) {
            return repelled ? outboardDistance(now) >= FADE_END_DISTANCE : now - start >= BLOOD_SECONDS;
        }
    }

    public static final class LeakVisual {
        public final float x, z, severity;
        public LeakVisual(float x, float z, float severity) {
            this.x = x; this.z = z; this.severity = severity;
        }
    }

    public static final class SharkVisual {
        public final float x, z, progress, timeRemaining;
        public SharkVisual(float x, float z, float progress, float timeRemaining) {
            this.x = x; this.z = z; this.progress = progress; this.timeRemaining = timeRemaining;
        }
    }
}
