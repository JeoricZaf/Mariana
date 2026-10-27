package com.fifthtide.render;

import java.util.ArrayList;
import java.util.List;

/** A presentation snapshot. The renderer never mutates the game simulation. */
public final class SceneState {
    public float rain, wind, petAmount, castKick, reelKick, workAmount, catchAmount;
    public int rodLevel, catchSpecies;
    public float time, storm, dayProgress, flood, waveWarning, waveImpact, lightning;
    public int day = 1;
    public boolean fishing;
    public boolean fishOnLine;
    public float reelEffort;
    public int hookedSpecies;
    public float fishingProgress;
    public int targetSpotId = -1;
    public List<SpotVisual> spots = new ArrayList<>();
    public List<LeakVisual> leaks = new ArrayList<>();
    public List<SharkVisual> sharks = new ArrayList<>();
    /** Selected hotbar tool: ROD, BUCKET, HAMMER or SPEAR. */
    public String equippedTool = "ROD";
    public boolean selectedToolAvailable = true;
    /** Typhoon-only marine fog; zero leaves normal weather visibility intact. */
    public float fogAmount;
    public boolean spearEquipped;
    public float spearKick;
    public boolean crateLoose;
    public float repairProgress;
    public boolean cinematic;
    public boolean steadyCamera;

    // Optional presentation details. Defaults also support the core contract.
    public boolean rodVisible = true;
    public float castAmount, braceAmount, cameraBob, crateProgress;
    public float heat, boatTilt, dogLookAngle;
    public float leakDanger, sharkDanger;
    public boolean dogAlert, gearLoose, bailing, heatwave;
    public float gearX = -3.0f, gearZ = .4f;
    public int balanceSide;

    public static final class SpotVisual {
        public final int id;
        public final float x, z, lifeFraction;
        public SpotVisual(int id, float x, float z, float lifeFraction) {
            this.id = id; this.x = x; this.z = z; this.lifeFraction = lifeFraction;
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
