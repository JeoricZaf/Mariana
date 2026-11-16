package com.mariana.render;

import java.util.ArrayList;
import java.util.List;

public final class SceneState {
    public List<com.mariana.model.FishView> fish = List.of();
    public List<com.mariana.model.Fish.Species> catchFish = List.of();
    public float baitX,baitZ,castFlight=1,lineTension;
    public int hookedFishId = -1;
    public float fightSeconds, catchX, catchZ;
    public int catchSerial;
    public boolean bite;
    public float rain, wind, castKick, reelKick, workAmount, catchAmount;
    public float playerX,playerZ;
    public int rodLevel;
    public com.mariana.model.Fish.Species catchSpecies=com.mariana.model.Fish.Species.SARDINE;
    public float time, storm, dayProgress, flood, waveWarning, waveImpact, lightning;
    public int day = 1;
    public boolean fishing;
    public boolean fishOnLine;
    public boolean charging, reeling, toolTarget;
    public float castCharge, toolTargetX, toolTargetY, toolTargetZ;
    public List<LeakVisual> leaks = new ArrayList<>();
    public List<SharkVisual> sharks = new ArrayList<>();
    /** Selected hotbar tool: ROD, BUCKET, HAMMER or SPEAR. */
    public String equippedTool = "ROD";
    public boolean selectedToolAvailable = true;
    /** Typhoon-only marine fog; zero leaves normal weather visibility intact. */
    public float fogAmount;
    public boolean spearEquipped;
    public float spearKick;
    public float swingKick;
    public boolean crateLoose;
    public float repairProgress;
    public boolean cinematic;
    public boolean shore;
    public float boatX, boatZ, boatYaw, travelWake;
    public boolean steadyCamera;
    /** First-person strafe roll in degrees. */
    public float strafeRoll;

    public boolean rodVisible = true;
    public float braceAmount, cameraBob, crateProgress;
    public float heat, boatTilt;
    public float leakDanger, sharkDanger;
    public boolean gearLoose, bailing, heatwave;
    public float gearX = -3.0f, gearZ = .4f;
    public com.mariana.model.Tool displacedTool;
    public float gearFromX, gearFromZ, gearFlight = 1;
    public float waveAge;
    public int waveOriginSide=1;
    public int balanceSide;
    /** Signed player-controlled lean about the bracing pivot, in degrees. */
    public float counterbalanceLean;
    public final List<SharkStrikeVisual> sharkStrikes = new ArrayList<>();
    public record SharkStrikeVisual(float x, float z, float start, boolean repelled) { }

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
