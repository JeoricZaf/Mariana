package com.mariana.model;

/**
 * The Director paces disasters at sea. It reads how much trouble Carlo is already in (stress), builds
 * pressure with disasters until stress reaches the Day's ceiling or enough waves have come, holds that peak,
 * then grants relief until things calm down before building again.
 *
 * <p>It decides only when a wave starts and how many disasters it may hold. The session picks which
 * disasters, keeps the active cap and never starts one in the last minute of a Day. The Director stays out
 * of Day 1 and Day 5 before the storm, whose disasters are scripted.
 */
public final class Director {
    public enum Phase { CALM, BUILD_UP, PEAK, RELIEF }

    /**
     * One difficulty's rhythm.
     *
     * @param buildGap      seconds between waves while building up
     * @param group         most disasters one wave may hold
     * @param wavesPerBuild waves before the Director holds the peak
     * @param ceiling       stress at which it stops adding disasters
     * @param peakHold      seconds it holds the peak with no new disasters
     * @param relief        least seconds of relief before building again
     */
    public record Profile(float buildGap, int group, int wavesPerBuild, float ceiling, float peakHold, float relief) {
        public Profile {
            if (!(buildGap > 0) || group < 1 || wavesPerBuild < 1 || !(ceiling > 0 && ceiling <= 1)
                || !(peakHold >= 0) || !(relief > 0)) throw new IllegalArgumentException("Invalid Director profile");
        }
    }

    /** The state the Director reads each step. Flood, durability and heat use their 0..100 meters. */
    public record Reading(float flood, float durability, float heat, int leaks, int sharks, int birdsLanded,
                          int weather, int catchCount) {
        static final Reading CALM = new Reading(0, 100, 0, 0, 0, 0, 0, 0);
    }

    /** Read-only state for tools and checks. */
    public record View(Phase phase, float stress, float ceiling, float timer, int wavesThisBuild) { }

    /** Stress falls this much per second once the trouble is over, so relief follows real calm. */
    static final float STRESS_DECAY = .03f;
    /** Each fish lost from the catch adds this much stress, fading at the same decay. */
    static final float LOST_FISH_STRESS = .1f;
    /** Relief ends early once stress drops below this share of the ceiling, or after RELIEF_LIMIT x relief anyway. */
    static final float CALM_SHARE = .5f, RELIEF_LIMIT = 2.5f;
    /** Retry delay when a wave is due but the session cannot start one (cap, last minute). */
    static final float BLOCKED_RETRY = 1f;

    private static final Profile DAY_TWO = new Profile(16f, 1, 1, .35f, 6f, 40f);
    private static final Profile DAY_THREE = new Profile(12f, 2, 2, .50f, 8f, 28f);
    private static final Profile DAY_FOUR = new Profile(8f, 3, 3, .75f, 10f, 16f);
    private static final Profile DAY_FIVE = new Profile(7f, 4, 3, .85f, 10f, 14f);
    /** Endless Hard: Day 3's rhythm of two at a time, with a ceiling between Day 3's and Day 4's. */
    private static final Profile ENDLESS_HARD = new Profile(10f, 2, 2, .62f, 9f, 22f);

    private final Profile profile;
    private Phase phase = Phase.CALM;
    private float timer;
    private float stress;
    private float lossStress;
    private int lastCatchCount = -1;
    private int wavesThisBuild;
    /** True when the last build-up ended at the ceiling without sending a wave; the next one must send one. */
    private boolean spared;

    Director(Profile profile, float openingCalm) {
        if (profile == null || !(openingCalm >= 0)) throw new IllegalArgumentException("Invalid Director start");
        this.profile = profile;
        timer = openingCalm;
    }

    /** Days 2 to 5. Day 1 has no Director. */
    static Profile forDay(int day) {
        return switch (day) {
            case 2 -> DAY_TWO;
            case 3 -> DAY_THREE;
            case 4 -> DAY_FOUR;
            case 5 -> DAY_FIVE;
            default -> throw new IllegalArgumentException("The Director runs Days 2 to 5");
        };
    }

    static Profile forEndless(EndlessDifficulty difficulty) {
        return switch (difficulty) {
            case EASY -> DAY_TWO;
            case MEDIUM -> DAY_THREE;
            case HARD -> ENDLESS_HARD;
        };
    }

    public Profile profile() { return profile; }
    public View view() { return new View(phase, stress, profile.ceiling(), timer, wavesThisBuild); }

    /**
     * Advances the rhythm by dt seconds.
     *
     * @param canStart whether the session could start a disaster now
     * @return the most disasters to start now as one wave, or 0
     */
    int update(float dt, Reading reading, boolean canStart) {
        if (!(dt >= 0) || reading == null) throw new IllegalArgumentException("Invalid Director update");
        readStress(dt, reading);
        timer -= dt;
        switch (phase) {
            case CALM -> {
                if (timer <= 0) { phase = Phase.BUILD_UP; wavesThisBuild = 0; timer = 0; }
            }
            case BUILD_UP -> {
                // Mercy holds back disasters once, never twice running: standing damage cannot stop the rhythm.
                if (stress >= profile.ceiling() && !spared) { spared = wavesThisBuild == 0; peak(); return 0; }
                if (timer > 0) return 0;
                if (!canStart) { timer = BLOCKED_RETRY; return 0; }
                wavesThisBuild++;
                spared = false;
                if (wavesThisBuild >= profile.wavesPerBuild()) peak();
                else timer = profile.buildGap();
                return profile.group();
            }
            case PEAK -> {
                if (timer <= 0) { phase = Phase.RELIEF; timer = profile.relief(); }
            }
            case RELIEF -> {
                boolean calm = stress < profile.ceiling() * CALM_SHARE;
                boolean overdue = timer <= -profile.relief() * (RELIEF_LIMIT - 1);
                if (timer <= 0 && (calm || overdue)) {
                    phase = Phase.BUILD_UP;
                    wavesThisBuild = 0;
                    timer = profile.buildGap() * .5f;
                }
            }
        }
        return 0;
    }

    private void peak() {
        phase = Phase.PEAK;
        timer = profile.peakHold();
    }

    private void readStress(float dt, Reading r) {
        if (lastCatchCount >= 0 && r.catchCount() < lastCatchCount)
            lossStress += LOST_FISH_STRESS * (lastCatchCount - r.catchCount());
        lastCatchCount = r.catchCount();
        lossStress = Math.max(0, lossStress - STRESS_DECAY * dt);
        float raw = stressOf(r) + lossStress;
        stress = Math.min(1f, Math.max(raw, stress - STRESS_DECAY * dt));
    }

    /** Stress from the boat and Carlo alone, 0..1, before smoothing. */
    static float stressOf(Reading r) {
        float heat = Math.max(0, Math.min(1, (r.heat() - 30f) / 70f));
        float raw = .30f * clamp01(r.flood() / 100f) + .25f * clamp01(1 - r.durability() / 100f) + .20f * heat
            + .10f * r.leaks() + .12f * r.sharks() + .05f * r.birdsLanded() + .08f * r.weather();
        return clamp01(raw);
    }

    private static float clamp01(float value) { return Math.max(0, Math.min(1, value)); }
}
