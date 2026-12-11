package com.mariana.model;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.Set;

/**
 * Entire campaign model, independent of rendering, input, audio, and LibGDX.
 * Input code validates aiming; this class validates casting distance, game rules and phases.
 * All elapsed times are seconds. A new day gets a deterministic dawn checkpoint.
 */
public final class GameSession {
    public static final float SPEAR_RANGE = 2.5f;
    public static final float BIRD_SHOO_RANGE = 2.1f;
    public static final int MAX_SHARKS = 3;
    public static final int MAX_LEAKS = 4;
    public static final float TUTORIAL_SECONDS = 60f;

    public enum Phase { STORY, PLAYING, DAY_END, SHOP, FAILED, WON, ENDED }
    public enum Ending { NONE, GOOD, BAD }
    public enum FailureCause { FLOODING, SHARK, WAVE, HEATSTROKE, HULL }

    private static final float[][] SHARK_POSITIONS = {
        {-1.95f,-2.5f}, {-1.95f,0f}, {-1.95f,2.5f},
        {1.95f,-2.5f}, {1.95f,0f}, {1.95f,2.5f}
    };

    private final long seed;
    private final EndlessDifficulty endlessDifficulty;
    private final EndlessRunStats endlessStats;
    private DayConfig endlessDay;
    private java.time.LocalDate todaysSea;
    private final Wallet wallet = new Wallet(0);
    private final FishingRod rod = new FishingRod();
    private final Boat boat = new Boat();
    private final Fisherman fisherman = new Fisherman();
    private final FamilyState family = new FamilyState();
    private final CatchLog catchLog = new CatchLog();
    private StoryRunner story;
    private AshoreDirector ashore;
    private MorningDirector morning;
    /** The current day's Morning has been played: retry and reload start back on the boat at dawn. */
    private boolean morningPlayed;
    /** The family keeps this many fish on a fair day: the middle of the seeded 3..5, so every seed shares one history. */
    /** True only while {@link #playFairDay} settles a skipped day; never saved. */
    private HousePlan.Doors houseDoors = new HousePlan.Doors();
    private final Ocean ocean = new Ocean(0);
    private final List<Fish> catches = new ArrayList<>();
    private int legacyCrateLevel;
    public record SharkStrike(float x, float z, boolean repelled) { }
    private SharkStrike sharkStrike;
    private final List<Hazard> activeHazards = new ArrayList<>();
    private final HazardContext hazardContext = new HazardContext(boat, catches, fisherman, this::announce);
    private final EnumSet<Hazard.Type> introduced = EnumSet.noneOf(Hazard.Type.class);
    private Phase phase = Phase.STORY;
    private Ending ending = Ending.NONE;
    private EndingDirector endingDirector;
    private boolean tunaCaughtOnDayThree;
    private int dayNumber = 1;
    private float elapsed;
    private float radioHatchDwell;
    private float rainOffset;
    private static final int CURRENT_ECONOMY = 4;
    private int settlementEconomy = CURRENT_ECONOMY;
    private float hazardCountdown;
    /** Paces disasters on Days 2 to 5 (Day 5 only once the storm breaks) and in Endless; null on Day 1. */
    private Director director;
    /** Today's family provision and bills, set at dawn. */
    private Household.Need need = Household.forDay(1, null, 0);
    private int queuedHazards;
    private final EnumSet<Hazard.Type> queuedTypes = EnumSet.noneOf(Hazard.Type.class);
    private float queuedHazardDelay;
    private int nextHazardId;
    private Random eventRandom;
    private Random fishingRandom;
    private Random reactionRandom;
    private Random sizeRandom;
    private final ArrayDeque<FishingChallenge.Control> reactionKeys = new ArrayDeque<>();
    private FishingChallenge.Control lastReactionKey;
    private final FishingLine fishingLine = new FishingLine(ocean, rod);
    private boolean heatWarned;
    private String message = "";
    private float messageAge;
    private long messageSerial;
    private Dawn dawn;
    private Settlement settlement;
    private boolean practiceMode;
    private float failedBoatTilt;
    private FailureCause failureCause;

    public GameSession(long seed) { this(seed, null); }

    private GameSession(long seed, EndlessDifficulty difficulty) {
        this.seed = seed;
        endlessDifficulty = difficulty;
        endlessStats = difficulty == null ? null : new EndlessRunStats();
        dawn = snapshotDawn();
        resetDay();
    }

    public GameSession() { this(System.nanoTime()); }

    public long seed() { return seed; }
    public boolean practiceMode() { return practiceMode; }
    public boolean endlessMode() { return endlessDifficulty != null; }
    public EndlessDifficulty endlessDifficulty() { return endlessDifficulty; }
    public EndlessRunStats.Snapshot endlessStats() { return endlessStats.snapshot(); }

    public static GameSession startEndless(long seed, EndlessDifficulty difficulty) {
        GameSession session = new GameSession(seed, java.util.Objects.requireNonNull(difficulty));
        session.startDay();
        return session;
    }

    /** An Endless run on Today's sea: the same sea for every player on that date. */
    public static GameSession startTodaysSea(java.time.LocalDate date, EndlessDifficulty difficulty) {
        GameSession session = new GameSession(TodaysSea.seed(date), java.util.Objects.requireNonNull(difficulty));
        session.todaysSea = date;
        session.startDay();
        return session;
    }

    /** The date of Today's sea this Endless run is on, or null for any sea. */
    public java.time.LocalDate todaysSea() { return todaysSea; }

    /** This Endless run as a Best runs entry, once it has ended. */
    public BestRuns.Run endlessRun(java.time.LocalDate today) {
        if (!endlessMode() || phase != Phase.ENDED && phase != Phase.FAILED)
            throw new IllegalStateException("Only a finished Endless run has a result");
        EndlessRunStats.Snapshot stats = endlessStats.snapshot();
        return new BestRuns.Run(endlessDifficulty, today, todaysSea, stats.daysCompleted(), stats.moneyEarned(), stats.totalFish());
    }

    public boolean endEndlessRun() {
        if (!endlessMode() || phase == Phase.ENDED || phase == Phase.FAILED) return false;
        clearFishing();
        phase = Phase.ENDED;
        return true;
    }

    /** Select one isolated stage without inventing earlier family deliveries or achievements. */
    public void startPracticeDay(int day) {
        DayConfig.forDay(day);
        if (phase != Phase.STORY || dayNumber != 1 || elapsed != 0f || practiceMode || endlessMode()
            || !family.history().isEmpty() || coins() != 0)
            throw new IllegalStateException("Choose a stage on a fresh session");
        practiceMode = true;
        dayNumber = day;
        dawn = snapshotDawn();
        resetDay();
        announce("Practice Day " + day + ": an isolated stage with stock equipment. Campaign progress is safe.");
    }

    /**
     * A new story that starts at the dawn of {@code day}, before its Morning. Days before it are
     * played as a typical fair run through the normal rules: each lands {@link #fairCatch} (its catch
     * goal), settles it (family fed first, surplus sold) and, from Day 2, shops with
     * {@link #shopAsTypicalPlayer}. Day 1 is exactly {@code new GameSession(seed)}.
     */
    public static GameSession startStory(long seed, int day) {
        DayConfig.forDay(day);
        GameSession session = new GameSession(seed);
        while (session.dayNumber < day) {
            session.playFairDay();
            session.shopAsTypicalPlayer();
            if (!session.beginNextDay()) throw new IllegalStateException("Fair day did not reach the evening");
        }
        // As after a reload: the notebook holds the earlier days' fish without new-discovery banners.
        session.catchLog.restore(session.catchLog.entries());
        session.dawn = session.snapshotDawn();
        return session;
    }

    /** The evening of {@code day} 1..4 after the same fair run, that day included, still at the shore. */
    public static GameSession startStoryEvening(long seed, int day) {
        if (day < 1 || day > 4) throw new IllegalArgumentException("Evenings ashore are Days 1..4");
        GameSession session = startStory(seed, day);
        session.playFairDay();
        return session;
    }

    /**
     * A typical fair catch for a story day: exactly its catch goal, including the day's placed
     * story fish (Day 3 tuna, Day 4 unnamed fish), with the rest split across that day's species by
     * the ocean's own spawn weights (largest remainder, ties in spawn order).
     */
    static List<Fish.Species> fairCatch(int day) {
        int goal = DayConfig.forDay(day).typicalCatch();
        Fish.Species story = Ocean.storyCatch(day);
        int remaining = goal - (story == null ? 0 : 1);
        Map<Fish.Species, Integer> weights = Ocean.storySpeciesWeights(day);
        int total = weights.values().stream().mapToInt(Integer::intValue).sum();
        List<Fish.Species> species = new ArrayList<>(weights.keySet());
        int[] counts = new int[species.size()];
        int given = 0;
        for (int i = 0; i < counts.length; i++) {
            counts[i] = remaining * weights.get(species.get(i)) / total;
            given += counts[i];
        }
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < counts.length; i++) order.add(i);
        order.sort((a, b) -> Integer.compare(remaining * weights.get(species.get(b)) % total,
            remaining * weights.get(species.get(a)) % total));
        for (int i = 0; given < remaining; i++, given++) counts[order.get(i)]++;
        List<Fish.Species> result = new ArrayList<>();
        for (int i = 0; i < counts.length; i++) for (int n = 0; n < counts[i]; n++) result.add(species.get(i));
        if (story != null) result.add(story);
        return List.copyOf(result);
    }

    /** Leaves the house, lands the fair catch at sea and settles it at the shore. */
    private void playFairDay() {
        if (practiceMode || endlessMode() || phase != Phase.STORY)
            throw new IllegalStateException("Fair days are played from a story dawn");
        startDay();
        int id = 1;
        for (Fish.Species species : fairCatch(dayNumber)) landCatch(new Fish(id++, species));
        if (!finishDay()) throw new IllegalStateException("Fair day could not end");
        settle();
    }

    /**
     * Evening shopping of a typical player: keep buying the cheapest affordable upgrade (ties in
     * upgrade order) until none is affordable. Day 1 has no shop visit: its evening is a film.
     */
    private void shopAsTypicalPlayer() {
        if (dayNumber == 1) return;
        while (true) {
            UpgradeOffer pick = null;
            for (UpgradeOffer offer : upgrades())
                if (offer.affordable() && (pick == null || offer.cost() < pick.cost())) pick = offer;
            if (pick == null || !buyUpgrade(pick.id())) return;
        }
    }
    public Phase phase() { return phase; }
    public FailureCause failureCause() { return failureCause; }
    public int dayNumber() { return dayNumber; }
    public DayConfig day() { return endlessMode() ? endlessDay : DayConfig.forDay(dayNumber); }
    public float timeRemaining() { return Math.max(0f, day().durationSeconds() - elapsed); }
    public float dayProgress() { return Math.min(1f, elapsed / day().durationSeconds()); }
    private boolean storyStormDay() { return !endlessMode() && dayNumber == 5; }
    private boolean dayFiveStorm() { return storyStormDay() && elapsed >= DayConfig.DAY_FIVE_STORM; }
    private float dayFiveBuildup() {
        return clamp((elapsed - DayConfig.DAY_FIVE_DRIZZLE)
            / (DayConfig.DAY_FIVE_STORM - DayConfig.DAY_FIVE_DRIZZLE), 0f, 1f);
    }
    public float daylightProgress() {
        if (!storyStormDay() || dayFiveStorm()) return dayProgress();
        if (elapsed < DayConfig.DAY_FIVE_DRIZZLE) return Math.min(.12f, dayProgress());
        return .12f + (dayProgress() - .12f) * dayFiveBuildup();
    }
    public boolean tutorialActive() { return !endlessMode() && dayNumber == 1 && elapsed < TUTORIAL_SECONDS && catchCount() == 0; }
    /** Seeded rain intensity drives both presentation and background water ingress. */
    public float rainIntensity() {
        if (storyStormDay()) return dayFiveStorm() ? .95f
            : elapsed < DayConfig.DAY_FIVE_DRIZZLE ? 0f : .12f + .16f * dayFiveBuildup();
        if (hasHazard(Hazard.Type.HEATWAVE)) return 0f;
        if (hasHazard(Hazard.Type.TYPHOON)) return .95f;
        float cycle = (elapsed + rainOffset) % 60f;
        float envelope = clamp(Math.min((cycle - 16f) / 6f, (44f - cycle) / 7f), 0f, 1f);
        return envelope * (endlessMode() ? .58f : .42f + dayNumber * .08f);
    }
    public float storm() {
        if (storyStormDay() && !dayFiveStorm()) return .08f + .51f * dayFiveBuildup();
        if (hasHazard(Hazard.Type.HEATWAVE)) return .06f;
        if (hasHazard(Hazard.Type.TYPHOON)) return .98f;
        return clamp(day().baseStorm() * (.76f + .34f * dayProgress())
            + (float) Math.sin(elapsed * .075f) * .085f + rainIntensity() * .25f, 0f, 1f);
    }
    public boolean lightningEligible() {
        return storyStormDay() ? phase == Phase.PLAYING && dayFiveStorm() : storm() > .7f;
    }
    public float fishingWind() {
        if (!storyStormDay()) return 0f;
        return dayFiveStorm() ? .95f : .08f + .49f * dayFiveBuildup();
    }

    /** Day 5 strikes use the fishing clock. Strike zero marks the storm's arrival. */
    public int dayFiveLightningStrike() {
        if (!storyStormDay() || !lightningEligible()) return -1;
        float sinceOnset = elapsed - DayConfig.DAY_FIVE_STORM;
        int strike = (int) (sinceOnset / DayConfig.LIGHTNING_INTERVAL);
        return sinceOnset - strike * DayConfig.LIGHTNING_INTERVAL < DayConfig.LIGHTNING_DURATION ? strike : -1;
    }
    public float flood() { return boat.flood(); }
    public float durability() { return boat.durability(); }
    public float heat() { return fisherman.heatStatus().intensity(); }
    public boolean inShade() { return fisherman.inShade(); }
    /** A displaced tool remains tied to its marked, recoverable deck location. */
    public float boatTilt() {
        if (phase == Phase.FAILED && failedBoatTilt != 0f) return failedBoatTilt;
        for (Hazard hazard : activeHazards) if (hazard instanceof WaveHazard wave) return wave.signedTilt();
        return 0f;
    }
    public int balanceSide() {
        if (phase != Phase.PLAYING) return 0;
        for (Hazard hazard : activeHazards) if (hazard instanceof WaveHazard wave) return wave.requiredSide();
        return 0;
    }
    public float waveElapsed() {
        for (Hazard hazard : activeHazards) if (hazard instanceof WaveHazard wave)
            return wave.elapsed();
        return 0;
    }
    public int waveCrestCount() {
        for (Hazard hazard : activeHazards) if (hazard instanceof WaveHazard wave) return wave.crestCount();
        return 0;
    }
    public int wavePortMask() {
        for (Hazard hazard : activeHazards) if (hazard instanceof WaveHazard wave) return wave.portMask();
        return 0;
    }
    public int waveImpactSide() {
        for (Hazard hazard : activeHazards) if (hazard instanceof WaveHazard wave) return wave.impactSide();
        return 1;
    }
    public FamilyState family() { return family; }
    public CatchLog catchLog() { return catchLog; }
    public boolean tunaCaughtOnDayThree() { return tunaCaughtOnDayThree; }
    public Ending ending() { return ending; }
    public EndingDirector endingDirector() { return endingDirector; }
    /** The hatch stays shut until the Day 5 squall: this share of the day must have passed. */
    public static final float RADIO_HATCH_UNLOCK_PROGRESS = .6f;
    /** Seconds Carlo must keep the crosshair on the hatch, in reach, before it can be opened. */
    public static final float RADIO_HATCH_DWELL_SECONDS = 1.5f;
    public boolean radioHatchAvailable() {
        return !practiceMode && storyStormDay() && phase == Phase.PLAYING
            && dayProgress() >= RADIO_HATCH_UNLOCK_PROGRESS;
    }
    public boolean canReachRadioHatch(float x, float z) {
        return radioHatchAvailable() && BoatDeck.contains(x, z) && balanceSide() == 0
            && fishing().state() == FishingState.NONE
            && Math.hypot(x, z - BoatDeck.RADIO_HATCH_Z) <= BoatDeck.RADIO_HATCH_REACH;
    }
    /**
     * One frame of Carlo's gaze. {@code aimed} means the crosshair is on the hatch. The dwell only
     * grows while the hatch is open to him and in reach; looking away or stepping off resets it.
     */
    public boolean watchRadioHatch(float dt, float x, float z, boolean aimed) {
        if (!aimed || !canReachRadioHatch(x, z)) radioHatchDwell = 0;
        else if (dt > 0 && Float.isFinite(dt)) radioHatchDwell += dt;
        return radioHatchNoticed();
    }
    /** Carlo has looked long enough to notice the hatch: only now may it be prompted or opened. */
    public boolean radioHatchNoticed() { return radioHatchDwell >= RADIO_HATCH_DWELL_SECONDS - 1e-4f; }

    public boolean turnOnRadio(float x, float z) {
        if (!canReachRadioHatch(x, z) || !radioHatchNoticed()) return false;
        ending = Ending.GOOD;
        finishFishingDay();
        return true;
    }
    public boolean typhoonRain() { return dayFiveStorm() || !hasHazard(Hazard.Type.HEATWAVE) && hasHazard(Hazard.Type.TYPHOON); }
    public String weatherLabel() {
        if (storyStormDay()) return dayFiveStorm() ? "Heavy rain"
            : elapsed < DayConfig.DAY_FIVE_DRIZZLE ? "Calm and dry" : "Light drizzle";
        if (hasHazard(Hazard.Type.TYPHOON)) return "Heavy rain";
        if (hasHazard(Hazard.Type.HEATWAVE)) return "Hot and clear";
        if (rainIntensity() > .65f) return "Heavy rain";
        if (rainIntensity() > .1f) return "Passing rain";
        return storm() > .45f ? "Overcast" : "Fair breaks";
    }
    public String familyStory() { return family.feedback(); }
    public Fisherman fisherman() { return fisherman; }
    public int coins() { return wallet.balance(); }
    public int catchCount() { return catches.size(); }
    /** Grams of fish aboard: what the catch could give the family. */
    public int catchGrams() { return catches.stream().mapToInt(Fish::grams).sum(); }
    /** Today's family provision and bills, set at dawn. */
    public Household.Need need() { return need; }
    /** Whether the catch aboard already covers today's family provision. */
    public boolean provisionCovered() { return catchGrams() >= need.foodGrams(); }
    public int catchValue() { return catches.stream().mapToInt(Fish::saleValue).sum(); }
    public String message() { return message; }
    public float messageAge() { return messageAge; }
    public long messageSerial() { return messageSerial; }
    public Settlement settlement() { return settlement; }
    public FishingRod rod() { return rod; }
    public Boat boat() { return boat; }
    public List<Fish> catches() { return List.copyOf(catches); }

    public List<FishView> fish() { return ocean.fish(); }

    public List<HazardView> hazards() {
        return activeHazards.stream().map(Hazard::view).toList();
    }

    /** First-person render data for the circling and landed birds. */
    public List<BirdHazard.View> birds() {
        return activeHazards.stream().filter(BirdHazard.class::isInstance)
            .map(BirdHazard.class::cast).map(BirdHazard::birdView).toList();
    }

    public boolean canReachBird(int id, float x, float z) {
        if (phase != Phase.PLAYING || waveBraced() || fishing().state() != FishingState.NONE
            || !Float.isFinite(x) || !Float.isFinite(z) || !BoatDeck.contains(x, z)) return false;
        for (Hazard hazard : activeHazards) {
            if (hazard.id() != id || !(hazard instanceof BirdHazard bird)
                || bird.phase() != BirdHazard.Phase.LANDED) continue;
            BirdHazard.View view = bird.birdView();
            return Math.hypot(x - view.x(), z - view.z()) <= BIRD_SHOO_RANGE;
        }
        return false;
    }

    /** Shoo the bird from beside the catch bucket. */
    public boolean shooBird(int id, float x, float z) {
        if (!canReachBird(id, x, z)) return false;
        for (Hazard hazard : activeHazards) {
            if (hazard.id() != id || !(hazard instanceof BirdHazard bird) || !bird.pressShoo()) continue;
            if (bird.phase() == BirdHazard.Phase.DEPARTING) {
                announce("You shooed the bird away. Your catch is safe.");
                removeResolvedHazards(true);
            } else announce("The bird is startled.");
            return true;
        }
        return false;
    }

    public SharkStrike sharkStrike() { return sharkStrike; }
    public int sharkBiteCount() { return hazardContext.sharkBites(); }

    public FishingView fishing() { return fishingLine.view(); }

    public List<UpgradeOffer> upgrades() {
        List<UpgradeOffer> offers = new ArrayList<>();
        for (UpgradeId id : UpgradeId.values()) {
            if (id == UpgradeId.CRATE) continue;
            int level = upgradeLevel(id);
            int cost = id.costAtLevel(level);
            offers.add(new UpgradeOffer(id, id.title(), id.description(), level, id.maxLevel(), cost,
                shopOpen() && level < id.maxLevel() && wallet.balance() >= cost));
        }
        return List.copyOf(offers);
    }

    public int upgradeLevel(UpgradeId id) {
        return switch (id) {
            case ROD -> rod.level();
            case HULL -> boat.hull().level();
            case PUMP -> boat.pump().level();
            case CRATE -> boat.crate().level();
            case ROOF -> boat.roof().level();
        };
    }

    public void startDay() {
        if (phase != Phase.STORY || morning != null && !morning.readyForSea()) return;
        morning = null;
        while (story.kind() != null) story.advanceLine(); // nothing from the Morning carries out to sea
        if (!practiceMode) morningPlayed = true;
        phase = Phase.PLAYING;
        if (endlessMode()) {
            announce("Day " + dayNumber + " at sea.");
            return;
        }
        story.fire("day-start");
        announce("Day " + dayNumber + ": the family needs " + Fish.weightLabel(need.foodGrams()) + " tonight"
            + (need.bills() > 0 ? "; bills PHP " + need.bills() + "." : "."));
    }

    public StoryRunner story() { return story; }
    public AshoreDirector ashore() { return ashore; }
    public MorningDirector morning() { return morning; }

    public boolean morningPlayed() { return morningPlayed; }

    /** Every campaign day opens on its Morning, once. Practice stages and replays start on the boat. */
    public boolean wakeForMorning() {
        if (practiceMode || morningPlayed || phase != Phase.STORY || morning != null) return false;
        morning = story.morning();
        if (!practiceMode && dayNumber >= 3) morning.household(family.lastDayShort(), family.unpaidBills() > 0);
        morningPlayed = true;
        if (morning.withPapa()) {
            houseDoors.toggle(HousePlan.Door.BEDROOM);
            // Papa opened the bedroom door before calling from the doorway.
            houseDoors.update(1, HousePlan.WAKE_X, HousePlan.WAKE_Z);
        }
        return true;
    }

    /**
     * Skip the Morning: whatever is playing ends, the Morning's required Tasks and its leaving scene count
     * as done, and Carlo is at sea. Works from the Morning card too. Optional Tasks and Artifacts stay unplayed.
     */
    public boolean skipMorning() {
        if (practiceMode || endlessMode() || phase != Phase.STORY) return false;
        if (morning == null && !morningPlayed && !wakeForMorning()) return false;
        if (morning != null) morning.skip();
        startDay();
        return phase == Phase.PLAYING;
    }

    public void reachShore() {
        settleWaitingCatch();
        if (settlement == null || endlessMode()) return;
        if (practiceMode) story.fire("shore");
        else if (phase == Phase.SHOP && ashore == null) ashore = story.land(dayNumber);
    }

    public boolean talkAshore(VillageLayout.Point position) {
        return ashore != null && ashore.village() && ashore.talk(position, tunaCaughtOnDayThree);
    }

    /** Morning and evening walks share the village and the family home's walls and furniture. */
    public VillageLayout.Point moveAshore(VillageLayout.Point from, float dx, float dz) {
        var next = VillageLayout.move(from, dx, dz, (fromX, fromZ, x, z) -> AshoreDirector.allowsWalking(x,z)
            && houseDoors.allowsStep(AshoreDirector.houseX(fromZ), AshoreDirector.houseZ(fromX),
                AshoreDirector.houseX(z), AshoreDirector.houseZ(x)));
        if (ashore != null) ashore.follow(from, next);
        if (morning != null) morning.follow(next);
        return next;
    }

    public HousePlan.Doors houseDoors() { return houseDoors; }

    public boolean allowsAshore(VillageLayout.Point position) {
        return AshoreDirector.allowsWalking(position.x(), position.z())
            && houseDoors.allows(AshoreDirector.houseX(position), AshoreDirector.houseZ(position));
    }

    public List<VillageLayout.Point> houseRoute(VillageLayout.Point from, float x, float z) {
        var start = new VillageLayout.Point(AshoreDirector.houseX(from), AshoreDirector.houseZ(from));
        return HousePlan.route(start, new VillageLayout.Point(x,z),
            p -> HousePlan.inside(p.x(),p.z()) && HousePlan.open(p.x(),p.z()) && houseDoors.allows(p.x(),p.z()))
            .stream().map(p -> AshoreDirector.toWorld(p.x(),p.z())).toList();
    }

    /** Carlo's bed ends the evening, once tonight's house scenes have played. */
    public boolean sleep(VillageLayout.Point position) {
        return ashore != null && AshoreDirector.nearBed(position) && ashore.bedReady() && beginNextDay();
    }

    public boolean jump(float x, float z) { return false; }
    public boolean jump() { return false; }

    public boolean waveBraced() {
        return phase == Phase.PLAYING && balanceSide() != 0 && hazardContext.waveBraced;
    }
    public void braceWave(boolean bracing) {
        hazardContext.waveBraced = bracing && phase == Phase.PLAYING && balanceSide() != 0;
        if (waveBraced()) {
            clearFishing();
            fisherman.setPosition(WaveHazard.BRACE_X, WaveHazard.BRACE_Z, true);
        }
    }
    public float waveStrength() {
        if (phase != Phase.PLAYING) return 0f;
        for (Hazard hazard : activeHazards) if (hazard instanceof WaveHazard wave) return wave.waveStrength();
        return 0f;
    }
    /** One frame of boat-relative held input; both/neither keys is neutral. */
    public void tick(float dt, float x, float z, boolean shade, int balanceInput) {
        hazardContext.balanceInput = balanceInput == -1 || balanceInput == 1 ? balanceInput : 0;
        try { tick(dt, x, z, shade); }
        finally { hazardContext.balanceInput = 0; }
    }

    /** Large deltas are substepped so deadlines and waves behave consistently. */
    public void tick(float dt, boolean braced) {
        fisherman.setPosition(fisherman.x(), fisherman.z(), braced);
        advance(dt, braced);
    }

    /** Production input supplies actual position and roof shade; bracing uses the central cockpit. */
    public void tick(float dt, float playerX, float playerZ, boolean inShade) {
        fisherman.setPosition(waveBraced() ? WaveHazard.BRACE_X : playerX,
            waveBraced() ? WaveHazard.BRACE_Z : playerZ, waveBraced() || inShade);
        advance(dt, inShade);
    }

    private void advance(float dt, boolean braced) {
        if (!validDuration(dt) || phase != Phase.PLAYING) return;
        float remaining = dt;
        while (remaining > .00001f && phase == Phase.PLAYING) {
            float step = Math.min(.1f, remaining);
            remaining -= step;
            updateStep(step, braced);
        }
    }

    private void updateStep(float dt, boolean braced) {
        boolean stormBeforeStep = dayFiveStorm();
        elapsed = Math.min(day().durationSeconds(), elapsed + dt);
        messageAge += dt;
        story.update(dt);
        // The roof blocks new exposure, but recovering accumulated heat requires
        // putting the line away and resting. Open-air passive cooling is unchanged.
        if (!fisherman.inShade() || fishing().state() == FishingState.NONE)
            fisherman.heatStatus().cool(dt, fisherman.inShade(), boat.roof());
        ocean.update(dt);
        String oldFeedback=fishing().feedback();
        fishingLine.update(dt);
        if (fishing().state()==FishingState.BITE) hookBitingFish();
        if(!collectLandedFish()&&!fishing().feedback().equals(oldFeedback)) announce(fishing().feedback());

        // Typhoon hazards account for their own stronger ingress after the warning.
        if (!hasHazard(Hazard.Type.TYPHOON)) boat.addRain(.35f * rainIntensity() * dt);
        for (Hazard hazard : activeHazards) hazard.update(dt, hazardContext, braced);
        if (hazardContext.fatalReason() != null) failedBoatTilt = boatTilt();
        boolean survivedStep = hazardContext.fatalReason() == null && !fisherman.heatStatus().fatal()
            && boat.durability() > 0f && boat.flood() < 100f;
        removeResolvedHazards(survivedStep);
        if (balanceSide() == 0) braceWave(false);
        if (boat.flood() > 50f) boat.damageHull((boat.flood() - 50f) / 50f * 1.2f * dt);
        if (heat() > 70f && !heatWarned) { announce("Heat stress: put the line away and rest under the canopy."); heatWarned = true; }
        if (heat() < 35f) heatWarned = false;
        if (hazardContext.fatalReason() != null) {
            fail(FailureCause.WAVE,hazardContext.fatalReason());
            return;
        }
        if (fisherman.heatStatus().fatal()) {
            fail(FailureCause.HEATSTROKE,"Heat exposure became fatal. Reach the fabric roof's shade before the heat meter fills.");
            return;
        }
        if (boat.durability() <= 0f) {
            fail(hazardContext.hullFailureCause(),"The hull broke apart. Bail flooding, repair leaks and fend off sharks to protect the boat.");
            return;
        }
        if (boat.flood() >= 100f) {
            fail(FailureCause.FLOODING, endlessMode() ? "The boat sank."
                : "The boat sank. Your completed days are safe; retry this morning.");
            return;
        }

        if (elapsed >= day().durationSeconds()) {
            finishFishingDay();
            return;
        }

        if (!endlessMode() && !stormBeforeStep && dayFiveStorm()) {
            if (activeHazards.size() < day().maxHazards() && !hasHazard(Hazard.Type.TYPHOON))
                createHazard(Hazard.Type.TYPHOON);
            return;
        }
        if (directorPaces()) {
            if (queuedHazards > 0) dispatchQueuedHazards(dt);
            boolean canStart = queuedHazards == 0 && timeRemaining() > lateCutoff()
                && activeHazards.size() < day().maxHazards();
            int group = director.update(dt, directorReading(), canStart);
            if (group > 0) queueWave(1 + eventRandom.nextInt(group));
            return;
        }
        if(queuedHazards>0) {
            dispatchQueuedHazards(dt);
            return;
        }
        hazardCountdown -= dt;
        if (hazardCountdown <= 0f) {
            // A fresh threat never starts in the last seconds of a day or above the difficulty cap.
            if (timeRemaining() > lateCutoff() && activeHazards.size() < day().maxHazards()) {
                queueWave(1);
                // Give the carried-over leak a slot before the late-day cutoff.
                hazardCountdown = dayNumber==5&&!dayFiveStorm()?day().durationSeconds():introduced.contains(Hazard.Type.LEAK)
                    ? between(eventRandom, day().minEventDelay(), day().maxEventDelay())
                    : between(eventRandom, 12f, 18f);
            } else {
                hazardCountdown = 3f;
            }
        }
    }

    /** True when the Director, not the scripted countdown, starts disasters. */
    private boolean directorPaces() {
        return director != null && (!storyStormDay() || dayFiveStorm());
    }

    /** A fresh disaster never starts in the last minute of a Day (last half minute on Day 5). */
    private float lateCutoff() { return storyStormDay() ? 30f : 60f; }

    private void queueWave(int size) {
        queuedTypes.clear();
        queuedHazards = Math.min(size, day().maxHazards() - activeHazards.size());
        queuedHazardDelay = 0f;
        dispatchQueuedHazards(0f);
    }

    private Director.Reading directorReading() {
        int leaks = 0, sharks = 0, birds = 0, weather = 0;
        for (Hazard hazard : activeHazards) {
            switch (hazard.type()) {
                case LEAK -> leaks++;
                case SHARK -> sharks++;
                case BIRD -> { if (hazard instanceof BirdHazard bird && bird.phase() == BirdHazard.Phase.LANDED) birds++; }
                case WAVE, HEATWAVE, TYPHOON -> weather++;
            }
        }
        return new Director.Reading(flood(), durability(), heat(), leaks, sharks, birds, weather, catches.size());
    }

    /** The Director's phase and stress, for tools and checks; null on Day 1. */
    public Director.View director() { return director == null ? null : director.view(); }

    private void dispatchQueuedHazards(float dt) {
        queuedHazardDelay-=dt;
        while(queuedHazards>0&&queuedHazardDelay<=0f) {
            int slots=Math.min(queuedHazards,day().maxHazards()-activeHazards.size());
            if(slots<=0) {queuedHazards=0;return;}
            int before=activeHazards.size();
            // Each selection is one emergency type; a bird flock remains one queued selection.
            spawnHazard(1,queuedTypes);
            int added=activeHazards.size()-before;
            if(added==0) {queuedHazards=0;return;}
            queuedTypes.add(activeHazards.get(activeHazards.size()-1).type());
            queuedHazards--;
            // A flock creates multiple models; do not leave more pending emergencies than free active slots.
            queuedHazards=Math.min(queuedHazards,day().maxHazards()-activeHazards.size());
            // Each follower can arrive in the same frame, or after a short random gap.
            queuedHazardDelay=eventRandom.nextInt(3)==0?0f:between(eventRandom,.75f,4.5f);
        }
    }

    public boolean beginCast(float x,float z,boolean shade) {
        if(phase!=Phase.PLAYING||waveBraced())return false;
        if(!fishingLine.begin(x,z))return false;
        fisherman.setPosition(x,z,shade);return true;
    }
    public boolean releaseCast(float dx,float dy,float dz,boolean clearWaterAim) {
        if(phase!=Phase.PLAYING||waveBraced()) {clearFishing();return false;}
        boolean result=fishingLine.release(dx,dy,dz,clearWaterAim);
        announce(fishing().feedback());return result;
    }
    /** The biting fish's species picks its fight; its rolled weight sets how long that fight lasts. */
    private void hookBitingFish() {
        Fish.Species species=fishing().species();
        FishingChallenge.Mode mode=species.fight().pick(fishingRandom);
        int reactionSeed=fishingRandom.nextInt();
        if(mode==FishingChallenge.Mode.RANDOM_KEY)
            reactionSeed=FishingChallenge.REACTION_KEYS.indexOf(nextReactionKey());
        fishingLine.hook(mode,reactionSeed,species.rollGrams(sizeRandom));
    }

    private FishingChallenge.Control nextReactionKey() {
        if(reactionKeys.isEmpty()) {
            var keys=new ArrayList<>(FishingChallenge.REACTION_KEYS);
            Collections.shuffle(keys,reactionRandom);
            if(keys.get(0)==lastReactionKey)Collections.swap(keys,0,1);
            reactionKeys.addAll(keys);
        }
        return reactionKeys.getFirst();
    }
    public boolean pressFishingControl(FishingChallenge.Control control) {
        if(phase!=Phase.PLAYING||fishing().state()!=FishingState.HOOKED)return false;
        FishingChallenge.Mode mode=fishing().challenge().mode();
        boolean won=fishingLine.press(control);
        if (won) {
            if(mode==FishingChallenge.Mode.RANDOM_KEY)lastReactionKey=reactionKeys.removeFirst();
            collectLandedFish();
        }
        else if (fishing().state()!=FishingState.HOOKED) announce(fishing().feedback());
        return won;
    }
    private boolean collectLandedFish() {
        Fish landed = fishingLine.takeCatch();
        if (landed == null) return false;
        landCatch(landed);
        return true;
    }

    /** One fish in the crate: catch log, story triggers and the Day 3 tuna flag follow from here. */
    private void landCatch(Fish landed) {
        catches.add(landed);
        if (endlessMode()) endlessStats.recordCatch(landed.species());
        else fireCatchStory(landed);
        CatchLog.Entry before = endlessMode() ? null : catchLog.entry(landed.species());
        if (!endlessMode() && catchLog.record(landed, dayNumber) && eventObserver != null)
            eventObserver.accept("discovery", landed.species().name());
        boolean heaviest = before != null && before.recordGrams() > 0 && landed.grams() > before.recordGrams();
        if (eventObserver != null) eventObserver.accept("catch", landed.name());
        announce(landed.name()+" caught, "+landed.weightLabel()+(heaviest ? ", Carlo's heaviest yet" : "")
            +"! "+landed.species().rarity()+"; PHP "+landed.saleValue()
            +(endlessMode() ? " at market." : " if surplus."));
    }

    private void fireCatchStory(Fish landed) {
        List<String> triggers = new ArrayList<>();
        if(catches.size()==1)triggers.add("first-catch");
        if (dayNumber == 3 && landed.species() == Fish.Species.TUNA) {
            tunaCaughtOnDayThree = true;
            triggers.add("tuna-caught");
        }
        if (landed.species() == Fish.Species.UNIDENTIFIED) triggers.add("odd-fish-caught");
        story.fire(triggers.toArray(String[]::new));
    }
    public void setFishingHeld(boolean held) {fishingLine.reel(held);}
    public void cancelFishing() {
        if(fishing().state()==FishingState.NONE)return;
        clearFishing();announce("Line put away. Hands free for the boat.");
    }
    private void clearFishing() {fishingLine.cancel();}

    /** Slow bow-plank maintenance: a quarter of the hull takes twenty seconds. */
    public boolean repairHull(float dt, float x, float z) {
        if (!canWork(dt) || !BoatDeck.hullRepairPoint(x,z) || durability()>=100f) return false;
        boat.hull().repair(2.5f * dt);
        return true;
    }

    public void patchLeak(int id, float dt) {
        if (!canWork(dt)) return;
        for (Hazard hazard : activeHazards) {
            if (hazard.id() == id && hazard instanceof LeakHazard leak) {
                leak.patch(dt, hazardContext);
                break;
            }
        }
        removeResolvedHazards(true);
    }

    /** Attacking needs the available spear, free hands and a nearby rail. */
    public boolean spearShark(int id, float x, float z) {
        if (phase != Phase.PLAYING || waveBraced() || fishing().state() != FishingState.NONE
            || !Float.isFinite(x) || !Float.isFinite(z)) return false;
        for (Hazard hazard : activeHazards) {
            if (hazard.id() != id || !(hazard instanceof SharkHazard shark)) continue;
            float dx = x - shark.x(), dz = z - shark.z();
            if (dx * dx + dz * dz > SPEAR_RANGE * SPEAR_RANGE || !shark.spear()) return false;
            sharkStrike = new SharkStrike(shark.x(), shark.z(), shark.resolved());
            announce(shark.resolved() ? "The shark retreats. The boat is safe from its bites."
                : "Spear hit! Let it recover, then strike once more.");
            removeResolvedHazards(true);
            return true;
        }
        return false;
    }

    public void pump(float dt) {
        if (!canWork(dt)) return;
        boat.pump(dt);
    }

    public void bailWater(float dt) { pump(dt); }

    /**
     * Carlo bails with the bucket at (x, z) on the deck, facing yaw: water only leaves the bilge when he
     * faces out over a side (anywhere on the deck; at a rail, that rail's side). Returns whether he could throw it over the side.
     */
    public boolean bailOverRail(float dt, float x, float z, float yawDegrees) {
        if (!BoatDeck.bailingPoint(x, z) || !BoatDeck.facingWater(x, z, yawDegrees)) return false;
        pump(dt);
        return true;
    }

    private void removeResolvedHazards(boolean survived) {
        if (endlessMode() && survived) {
            for (Hazard hazard : activeHazards)
                if (hazard.resolved()) endlessStats.recordDisasterSurvived(hazard.type());
        }
        activeHazards.removeIf(Hazard::resolved);
    }

    private boolean canWork(float dt) {
        return phase == Phase.PLAYING && !waveBraced() && fishing().state() == FishingState.NONE && validDuration(dt);
    }

    private void finishFishingDay() {
        finishFishingDay(false);
    }

    private void finishFishingDay(boolean previewEnding) {
        queuedHazards=0;queuedTypes.clear();
        clearFishing();
        if (storyStormDay() && (!practiceMode || previewEnding)) {
            if (ending == Ending.NONE) {
                ending = Ending.BAD;
                catches.clear();
            }
            activeHazards.clear();
            while (story.kind() != null) story.advanceLine();
            story.fire(ending == Ending.GOOD ? "radio-found" : "bad-ending");
            endingDirector = new EndingDirector(ending, story);
        }
        phase = Phase.DAY_END;
        if (!shoreChoice()) settle();
    }

    /**
     * Whether this sunset waits at the shore for Carlo to choose which fish to keep for the family:
     * Days 2 to 4 of the story and practice. Day 1 (Papa's), Day 5 (the endings) and Endless settle at once.
     */
    private boolean shoreChoice() {
        return !endlessMode() && dayNumber >= 2 && dayNumber <= 4;
    }

    /** True while the Daily catch report waits for the keep-or-sell choice. */
    public boolean awaitingShoreChoice() { return phase == Phase.DAY_END && settlement == null; }

    /** The suggested fish to keep: the cheapest cover for the family provision, any locked tuna included. */
    public Set<Integer> suggestedKeep() {
        if (endlessMode()) return Set.of();
        return SettlementPlanner.suggestKeep(catches, need.foodGrams(), dayThreeTuna().map(f -> Set.of(f.id())).orElse(Set.of()));
    }

    /**
     * Whether this fish may not be sold with the others in {@code kept}: on Day 3 the last tuna kept
     * always goes home to Vincent.
     */
    public boolean mustKeep(Set<Integer> kept, Fish fish) {
        if (endlessMode() || dayNumber != 3 || fish.species() != Fish.Species.TUNA || !kept.contains(fish.id())) return false;
        return catches.stream().noneMatch(f -> f.id() != fish.id() && f.species() == Fish.Species.TUNA && kept.contains(f.id()));
    }

    private java.util.Optional<Fish> dayThreeTuna() {
        if (endlessMode() || dayNumber != 3) return java.util.Optional.empty();
        return catches.stream().filter(f -> f.species() == Fish.Species.TUNA).findFirst();
    }

    /** Developer shortcut, practice only: skip to the squall, notice the hatch and switch the radio on. */
    public boolean openRadioHatchForPractice() {
        if (!practiceMode || dayNumber != 5 || phase != Phase.PLAYING) return false;
        elapsed = Math.max(elapsed, RADIO_HATCH_UNLOCK_PROGRESS * day().durationSeconds());
        ending = Ending.GOOD;
        finishFishingDay(true);
        return true;
    }

    /** Developer shortcut, available only in the isolated practice model. */
    public boolean finishPracticeDay() {
        return practiceMode&&finishDay();
    }

    /**
     * What a Story day still asks for before Carlo may head home early with Finish Day (M); empty when
     * he may. Practice and Endless are never held back. The day's catch goal must be met, and on Day 4
     * the fish without a name must be aboard, since the brothers' scene ashore turns to its sketch.
     * The Day 3 tuna stays optional: the village has lines for either outcome.
     */
    public String finishDayShortfall() {
        if (phase != Phase.PLAYING || practiceMode || endlessMode()) return "";
        int missing = Math.max(0, need.foodGrams() - catchGrams());
        boolean oddFishMissing = dayNumber == 4 && !strangeFishAboard();
        if (missing == 0 && !oddFishMissing) return "";
        String fish = Fish.weightLabel(missing) + " more for the family";
        if (missing > 0 && oddFishMissing) return "Catch " + fish + " and the strange fish before heading home.";
        if (missing > 0) return "Catch " + fish + " before heading home.";
        return "Catch the strange fish before heading home.";
    }

    /** Whether the fish without a name is in today's catch. */
    public boolean strangeFishAboard() {
        return catches.stream().anyMatch(fish -> fish.species() == Fish.Species.UNIDENTIFIED);
    }

    /** Finish Day as the player asks for it: refused while {@link #finishDayShortfall()} names something. */
    public boolean finishDayEarly() {
        return finishDayShortfall().isEmpty() && finishDay();
    }

    /**
     * Developer bypass: ends the day whatever the quota, settling the actual catch. From the Morning it
     * first skips the Morning, so the day still goes through settlement and the ride home.
     */
    public boolean forceFinishDay() {
        if (phase == Phase.STORY && !skipMorning()) return false;
        return finishDay();
    }

    /** End the active day with the catch already aboard. */
    public boolean finishDay() {
        if (phase != Phase.PLAYING) return false;
        elapsed = day().durationSeconds();
        finishFishingDay();
        return true;
    }

    /** Settles with the suggested split. Idempotent: repeated calls cannot sell the same fish twice. */
    public Settlement settle() {
        if (phase != Phase.DAY_END || settlement != null) return settlement;
        return settle(suggestedKeep());
    }

    /**
     * Settles with Carlo's choice: the fish in {@code keptIds} go home to the family, the rest are sold,
     * then the bills are paid from the wallet. On Day 3 a tuna is always kept. Endless keeps nothing.
     */
    public Settlement settle(Set<Integer> keptIds) {
        if (phase != Phase.DAY_END || settlement != null) return settlement;
        Set<Integer> kept = new java.util.HashSet<>(endlessMode() ? Set.of() : keptIds);
        dayThreeTuna().ifPresent(tuna -> {
            if (catches.stream().noneMatch(f -> f.species() == Fish.Species.TUNA && kept.contains(f.id()))) kept.add(tuna.id());
        });
        int bills = practiceMode ? 0 : need.bills();
        settlement = SettlementPlanner.settle(catches, kept, need.foodGrams(), bills, coins());
        settlementEconomy = CURRENT_ECONOMY;
        if (!practiceMode && !endlessMode()) family.record(dayNumber, need.foodGrams(), settlement.foodReserved());
        if (!practiceMode) family.payBills(bills, settlement.billsPaid());
        wallet.credit(settlement.saleIncome());
        if (!wallet.spend(settlement.billsPaid())) throw new IllegalStateException("Bills exceed the balance");
        if (endlessMode()) {
            endlessStats.recordDayCompleted();
            if (settlement.saleIncome() > 0) endlessStats.addMoney(settlement.saleIncome());
            for (Hazard hazard : activeHazards) endlessStats.recordDisasterSurvived(hazard.type());
            activeHazards.clear();
            phase = Phase.SHOP;
            announce("Catch sold for PHP " + settlement.saleIncome() + ". Fuel and ice paid: PHP " + settlement.billsPaid()
                + (settlement.billsUnpaid() > 0 ? ", PHP " + settlement.billsUnpaid() + " still owed." : "."));
            return settlement;
        }
        phase = practiceMode || dayNumber == 5 ? Phase.WON : Phase.SHOP;
        if (ending == Ending.BAD) {
            announce("The bangka capsized.");
            return settlement;
        }
        if (practiceMode) {
            announce("Practice Day " + dayNumber + " complete. Choose another stage from the main menu.");
            return settlement;
        }
        announce(dayNumber == 5 ? "Five tides survived."
            : "Surplus sold for PHP " + settlement.saleIncome() + ".");
        return settlement;
    }

    private boolean shopOpen() {
        return phase == Phase.SHOP && (ashore == null || dayNumber != 1 || ashore.dayOneFinished());
    }

    public boolean buyUpgrade(UpgradeId id) {
        if (!shopOpen() || id == null || id == UpgradeId.CRATE) return false;
        int level = upgradeLevel(id);
        if (level >= id.maxLevel()) {
            announce(id.title() + " is already fully upgraded.");
            return false;
        }
        if (!wallet.spend(id.costAtLevel(level))) {
            announce("Not enough PHP for " + id.title().toLowerCase() + ".");
            return false;
        }
        restoreUpgrade(id, level + 1);
        if (endlessMode()) endlessStats.recordUpgrade(id, 1);
        announce(id.title() + " upgraded to level " + (level + 1) + ".");
        return true;
    }

    /** A catch still waiting at the shore when the story moves on is settled with the suggested split. */
    private void settleWaitingCatch() {
        if (awaitingShoreChoice()) settle();
    }

    public boolean beginNextDay() {
        settleWaitingCatch();
        if (practiceMode || phase != Phase.SHOP || !endlessMode() && dayNumber >= 5) return false;
        dayNumber++;
        morningPlayed = false;
        dawn = snapshotDawn();
        resetDay();
        if (endlessMode()) startDay();
        return true;
    }

    /** Completed days cannot be replayed through the retry action. */
    public void retryDay() {
        if (endlessMode() || phase == Phase.SHOP || phase == Phase.WON || phase == Phase.DAY_END) return;
        dayNumber = dawn.day;
        wallet.restore(dawn.coins);
        for (UpgradeId id : UpgradeId.values()) restoreUpgrade(id, dawn.levels.get(id));
        family.restore(dawn.familyHistory, dawn.unpaidBills);
        catchLog.restore(dawn.catchEntries);
        resetDay();
        announce("Day " + dayNumber + " restored to dawn. Previous days and upgrades are safe.");
    }

    private void resetDay() {
        long dailySeed = seed ^ ((long) dayNumber * 0x9E3779B97F4A7C15L);
        eventRandom = new Random(dailySeed ^ 0xE7E47123L);
        fishingRandom = new Random(dailySeed ^ 0xC47C4L);
        reactionRandom = new Random(dailySeed ^ 0xA5DF1234L);
        sizeRandom = new Random(dailySeed ^ 0x51E5L);
        reactionKeys.clear();lastReactionKey=null;
        if (endlessMode()) endlessDay = endlessDifficulty.day(dayNumber);
        ocean.reset(dailySeed ^ 0xF15A2026L, dayNumber, endlessDifficulty);
        rainOffset = new Random(dailySeed ^ 0x2A1700L).nextFloat() * 60f;
        phase = Phase.STORY;
        ending = Ending.NONE;
        endingDirector = null;
        if (dayNumber <= 3) tunaCaughtOnDayThree = false;
        story = endlessMode() ? StoryRunner.empty() : StoryRunner.load(dayNumber);
        ashore = null;
        morning = null;
        houseDoors = new HousePlan.Doors();
        elapsed = 0f;
        radioHatchDwell = 0f;
        failedBoatTilt = 0f;
        failureCause = null;
        queuedHazards=0;queuedHazardDelay=0f;queuedTypes.clear();
        boat.repairOvernight();
        fisherman.reset();
        hazardContext.reset();
        introduced.clear();
        heatWarned = false;
        catches.clear();
        sharkStrike = null;
        activeHazards.clear();
        clearFishing();fishingLine.takeCatch();
        nextHazardId = 1;
        hazardCountdown = endlessMode() ? between(eventRandom, day().minEventDelay(), day().maxEventDelay()) : switch (dayNumber) {
            case 1 -> 48f;
            case 5 -> DayConfig.DAY_FIVE_FIRST_LEAK;
            default -> day().minEventDelay();
        };
        // The Director opens with the Day's old first-disaster delay; on Day 5 that counts from the storm.
        need = endlessMode() ? Household.forEndless(dayNumber, family.unpaidBills())
            : practiceMode ? Household.forDay(dayNumber, null, 0)
            : Household.forDay(dayNumber, family.lastDay(), family.unpaidBills());
        director = endlessMode() ? new Director(Director.forEndless(endlessDifficulty), hazardCountdown)
            : dayNumber == 1 ? null : new Director(Director.forDay(dayNumber), day().minEventDelay());
        settlement = null;
        message = ""; // No forecast: the morning card keeps the weather a surprise.
    }

    private List<Hazard.Type> hazardChoices() {
        List<Hazard.Type> choices = new ArrayList<>();
        long leakCount = activeHazards.stream().filter(h -> h.type() == Hazard.Type.LEAK).count();
        if (leakCount < MAX_LEAKS) choices.add(Hazard.Type.LEAK);
        if ((endlessMode() || dayNumber >= 2) && !hasHazard(Hazard.Type.WAVE) && heat() < 60f)
            choices.add(Hazard.Type.WAVE);
        if ((endlessMode() || dayNumber >= 3) && catches.size() >= 2
            && activeHazards.stream().noneMatch(h -> h.type() == Hazard.Type.BIRD)) choices.add(Hazard.Type.BIRD);
        if ((endlessMode() || dayNumber >= 2) && activeHazards.stream().filter(h->h.type()==Hazard.Type.SHARK).count()<MAX_SHARKS) {
            // Three entries make sharks more likely without bypassing the active-hazard cap.
            for(int weight=0;weight<3;weight++)choices.add(Hazard.Type.SHARK);
        }
        if ((endlessMode() || dayNumber <= 4) && !hasHazard(Hazard.Type.HEATWAVE) && !hasHazard(Hazard.Type.TYPHOON)
            && !hasHazard(Hazard.Type.WAVE) && heat() < 20f) choices.add(Hazard.Type.HEATWAVE);
        if ((endlessMode() || dayNumber == 5) && !hasHazard(Hazard.Type.TYPHOON) && !hasHazard(Hazard.Type.HEATWAVE)
            && flood() < 35f) choices.add(Hazard.Type.TYPHOON);
        return choices;
    }

    public void developerSpawn(Hazard.Type type) {
        if(phase!=Phase.PLAYING)throw new IllegalArgumentException("Spawn requires an active day");
        if(activeHazards.size()>=day().maxHazards()||!hazardChoices().contains(type))throw new IllegalArgumentException("Hazard not eligible: check day, active caps, heat and flooding");
        createHazard(type);
    }

    /** Developer panel can preview any supported hazard on the current testing day. */
    public void developerPreviewHazard(Hazard.Type type) {
        if (phase != Phase.PLAYING) throw new IllegalArgumentException("Begin a day to spawn hazards");
        if (activeHazards.size() >= day().maxHazards()) throw new IllegalArgumentException("Active hazard limit reached. Resolve one first.");
        if (type != Hazard.Type.LEAK && hasHazard(type)) throw new IllegalArgumentException("That hazard is already active");
        if (type == Hazard.Type.LEAK && activeHazards.stream().filter(h -> h.type() == type).count() >= MAX_LEAKS)
            throw new IllegalArgumentException("Four leaks are already active");
        if (type == Hazard.Type.SHARK) spawnSharkPack(true);
        else createHazard(type);
    }

    public void developerSpawnFish(Fish.Species species) {
        if (phase != Phase.PLAYING || !Fish.Species.active().contains(species))
            throw new IllegalArgumentException("Select an active fish during a day");
        ocean.spawnForTesting(species, fisherman.z());
        announce(species.displayName()+" spawned off the right rail.");
    }

    private void spawnHazard(int slots) {
        spawnHazard(slots,java.util.Set.of());
    }

    private void spawnHazard(int slots,java.util.Set<Hazard.Type> excluded) {
        List<Hazard.Type> choices=hazardChoices();
        choices.removeIf(excluded::contains);
        if(storyStormDay()&&!dayFiveStorm())choices.removeIf(type->type!=Hazard.Type.LEAK);
        // Combined threats remain possible, but most selections give each response room.
        if (hasHazard(Hazard.Type.WAVE)) {
            if(eventRandom.nextFloat()>=.25f) choices.removeIf(type->type==Hazard.Type.SHARK);
            else {
                choices.removeIf(type->type==Hazard.Type.SHARK);
                if(!excluded.contains(Hazard.Type.SHARK)&&hazardChoices().contains(Hazard.Type.SHARK))choices.add(Hazard.Type.SHARK);
            }
        }
        if (hasHazard(Hazard.Type.SHARK)&&eventRandom.nextFloat()>=.25f)
            choices.removeIf(type->type==Hazard.Type.WAVE);
        if (choices.isEmpty()) return;
        Hazard.Type type = choices.get(eventRandom.nextInt(choices.size()));
        if (endlessMode()) {
            createHazard(type, slots);
            return;
        }
        // Each level introduces its new response reliably before weighted variations.
        Hazard.Type introduction = dayNumber == 2 ? Hazard.Type.WAVE : dayNumber == 3 ? Hazard.Type.HEATWAVE
            : dayNumber >= 4 ? Hazard.Type.TYPHOON : Hazard.Type.LEAK;
        if (!introduced.contains(introduction) && choices.contains(introduction)) type = introduction;
        else if (!introduced.contains(Hazard.Type.LEAK) && choices.contains(Hazard.Type.LEAK))
            type = Hazard.Type.LEAK;
        else if(dayNumber>=4&&!introduced.contains(Hazard.Type.SHARK)&&choices.contains(Hazard.Type.SHARK))
            type=Hazard.Type.SHARK;
        else if (type != Hazard.Type.SHARK && dayNumber >= 2 && !introduced.contains(Hazard.Type.WAVE) && choices.contains(Hazard.Type.WAVE))
            type = Hazard.Type.WAVE;
        createHazard(type,slots);
    }

    private void createHazard(Hazard.Type type) {
        createHazard(type,2);
    }

    private void createHazard(Hazard.Type type,int slots) {
        if(type==Hazard.Type.HEATWAVE&&storyStormDay())
            throw new IllegalArgumentException("Heatwaves are disabled on Day 5");
        introduced.add(type);
        switch (type) {
            case LEAK -> {
                List<float[]> places = new ArrayList<>();
                // Jitter both inner rails along the accessible floor, before the catch bucket.
                // Ten candidates leave room for four separated leaks without crowding a seam.
                for (int side = -1; side <= 1; side += 2) for (int section = 0; section < 5; section++) {
                    float x = side * between(eventRandom, .52f, .60f);
                    float z = -2.4f + section * 1.2f + between(eventRandom, -.45f, .45f);
                    float[] position = {x, z};
                    if (activeHazards.stream().noneMatch(h -> h.type() == Hazard.Type.LEAK
                        && Math.hypot(h.x() - x, h.z() - z) < .85f)) places.add(position);
                }
                if (places.isEmpty()) return;
                float[] position = places.get(eventRandom.nextInt(places.size()));
                int leakDifficulty = endlessMode() ? 3 : dayNumber == 5 && !dayFiveStorm() ? 1 : dayNumber;
                activeHazards.add(new LeakHazard(nextHazardId++, position[0], position[1], leakDifficulty));
                announce("Hull leak! Select the hammer, aim at the spraying seam and hold LEFT CLICK or E.");
            }
            case WAVE -> {
                // Exclude the two patterns that send every crest to the same side.
                int crestCount = WaveHazard.rollCrestCount(eventRandom);
                int portMask = 1 + eventRandom.nextInt((1 << crestCount) - 2);
                activeHazards.add(new WaveHazard(nextHazardId++, dayNumber, portMask, crestCount));
                announce("Wave! Hold E to brace and follow the A or D cue until the waves pass.");
            }
            case HEATWAVE -> {
                activeHazards.add(new HeatwaveHazard(nextHazardId++));
                announce("Intense heat approaching. Stop and rest under the fabric roof when you overheat.");
            }
            case TYPHOON -> {
                activeHazards.add(new TyphoonHazard(nextHazardId++, endlessMode() ? 3 : dayNumber));
                announce("Heavy rain! Bucket water out before flooding damages the hull.");
            }
            case SHARK -> spawnSharkPack(false,slots);
            case BIRD -> spawnBirdPack();
        }
    }

    private void spawnBirdPack() {
        int existing = (int)activeHazards.stream().filter(h -> h.type() == Hazard.Type.BIRD).count();
        // A flock is one scheduled emergency even though each bird animates independently.
        int count = Math.min(Math.min(3 - existing, day().maxHazards() - activeHazards.size()),
            1 + eventRandom.nextInt(3));
        for (int i = 0; i < count; i++) activeHazards.add(new BirdHazard(nextHazardId++, eventRandom, existing + i));
        if (count > 0) announce(count == 1
            ? "A hungry bird is circling overhead. Get beside the catch and shoo it away after it lands."
            : count + " hungry birds are circling overhead. Get beside the catch and shoo them away after they land.");
    }

    /** Small packs share the existing daily hazard cap; every shark owns its own timers/hits. */
    void spawnSharkPack() { spawnSharkPack(false,2); }

    private void spawnSharkPack(boolean preview) { spawnSharkPack(preview,2); }

    private void spawnSharkPack(boolean preview,int slots) {
        if (phase != Phase.PLAYING || (!preview && !endlessMode() && dayNumber < 2)) return;
        long existing=activeHazards.stream().filter(h->h.type()==Hazard.Type.SHARK).count();
        int count=Math.min(slots,Math.min(2,Math.min(MAX_SHARKS-(int)existing,day().maxHazards()-activeHazards.size())));
        List<float[]> free=new ArrayList<>();
        for(float[] position:SHARK_POSITIONS) {
            if(activeHazards.stream().noneMatch(h->h.type()==Hazard.Type.SHARK&&h.x()==position[0]&&h.z()==position[1]))free.add(position);
        }
        float previousSide=0;
        for(int i=0;i<count&&!free.isEmpty();i++) {
            List<float[]> choices=new ArrayList<>();
            for(float[] position:free)if(previousSide==0||Math.signum(position[0])!=previousSide)choices.add(position);
            if(choices.isEmpty())choices.addAll(free);
            float[] position=choices.get(eventRandom.nextInt(choices.size()));free.remove(position);
            previousSide=Math.signum(position[0]);
            activeHazards.add(new SharkHazard(nextHazardId++,position[0],position[1]));
        }
        long total=activeHazards.stream().filter(h->h.type()==Hazard.Type.SHARK).count();
        announce(total>1?total+" sharks at the rails! Two aimed spear hits drive away each shark."
            :"Shark at the rail! Select the spear, approach and aim; LEFT CLICK or E to thrust.");
    }

    private boolean hasHazard(Hazard.Type type) { return activeHazards.stream().anyMatch(h -> h.type() == type); }

    private void fail(FailureCause cause,String reason) {
        failureCause=cause;
        if(failedBoatTilt==0f)failedBoatTilt=boatTilt();
        queuedHazards=0;queuedTypes.clear();
        clearFishing();
        phase = Phase.FAILED;
        braceWave(false);
        announce(reason);
    }

    private java.util.function.BiConsumer<String,String> eventObserver;
    /** Optional read-only diagnostic observation; never persisted. */
    public void observeEvents(java.util.function.BiConsumer<String,String> observer) { eventObserver=observer; }

    private void announce(String text) {
        message = text;
        messageAge = 0f;
        messageSerial++;
        if(eventObserver!=null)eventObserver.accept("announcement",text);
    }

    private Dawn snapshotDawn() {
        EnumMap<UpgradeId, Integer> levels = new EnumMap<>(UpgradeId.class);
        for (UpgradeId id : UpgradeId.values()) levels.put(id, upgradeLevel(id));
        return new Dawn(dayNumber, coins(), Map.copyOf(levels), family.history(), family.unpaidBills(), catchLog.entries());
    }

    private void restoreUpgrade(UpgradeId id, int level) {
        switch (id) {
            case ROD -> rod.restore(level);
            case HULL -> boat.hull().restore(level);
            case PUMP -> boat.pump().restore(level);
            case CRATE -> boat.crate().restore(level);
            case ROOF -> boat.roof().restore(level);
        }
    }

    /**
     * Saves a dawn/preparation checkpoint, never a half-completed fishing attempt.
     * At sea, loading returns to this day's dawn. A completed day stays in its shop
     * with all purchases preserved, so loading cannot replay or resell it.
     */
    public void save(Path path) throws IOException {
        if (practiceMode) throw new IOException("Practice stages are isolated and cannot overwrite campaign saves");
        if (endlessMode()) throw new IOException("Endless runs are isolated and cannot overwrite campaign saves");
        boolean completed = phase == Phase.SHOP || phase == Phase.WON;
        Dawn state = completed ? snapshotDawn() : dawn;
        Properties data = new Properties();
        data.setProperty("schema", "4");
        data.setProperty("catchLog", encodeLog(state.catchEntries));
        if (state.day > 3 || (state.day == 3 && completed))
            data.setProperty("tunaCaughtOnDayThree", Boolean.toString(tunaCaughtOnDayThree));
        if (completed) data.setProperty("completedScenes", String.join(",", story.completedScenes()));
        else if (morningPlayed) data.setProperty("morningPlayed", "true");
        if (ending != Ending.NONE) data.setProperty("ending", ending.name());
        data.setProperty("economy", Integer.toString(settlementEconomy));
        data.setProperty("seed", Long.toString(seed));
        data.setProperty("phase", completed ? phase.name() : Phase.STORY.name());
        data.setProperty("day", Integer.toString(state.day));
        data.setProperty("coins", Integer.toString(state.coins));
        for (UpgradeId id : UpgradeId.values())
            data.setProperty("upgrade." + id.name(), Integer.toString(state.levels.get(id)));
        data.setProperty("family", encodeFamily(state.familyHistory));
        data.setProperty("bills.unpaid", Integer.toString(state.unpaidBills));
        if (completed && settlement != null) {
            data.setProperty("reserved", encodeFish(settlement.reservedFish()));
            data.setProperty("sold", encodeFish(settlement.soldFish()));
            data.setProperty("settlement.balance", Integer.toString(settlement.balance()));
            data.setProperty("settlement.billsDue", Integer.toString(settlement.billsDue()));
            data.setProperty("settlement.billsPaid", Integer.toString(settlement.billsPaid()));
        }
        Path absolute = path.toAbsolutePath();
        Path parent = absolute.getParent();
        if (parent != null) Files.createDirectories(parent);
        Path temporary = absolute.resolveSibling(absolute.getFileName() + ".tmp");
        try {
            try (OutputStream stream = Files.newOutputStream(temporary)) {
                data.store(stream, "Mariana - proposal baseline dawn checkpoint v4");
            }
            try {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException failure) {
            try { Files.deleteIfExists(temporary); }
            catch (IOException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    public static GameSession load(Path path) throws IOException {
        Properties data = new Properties();
        try (InputStream stream = Files.newInputStream(path)) { data.load(stream); }
        try {
            String schema = required(data, "schema");
            // 4 adds fish weights and catch log records; older fish load as typical weight.
            if (!schema.equals("2") && !schema.equals("3") && !schema.equals("4"))
                throw new IllegalArgumentException("Unsupported save version");
            int economy = Integer.parseInt(data.getProperty("economy", "1"));
            if (economy < 1 || economy > CURRENT_ECONOMY)
                throw new IllegalArgumentException("Unknown economy version");
            long seed = Long.parseLong(required(data, "seed"));
            int day = bounded(data, "day", 1, 5);
            int coins = bounded(data, "coins", 0, 10_000_000);
            Phase savedPhase = Phase.valueOf(required(data, "phase"));
            if (savedPhase != Phase.STORY && savedPhase != Phase.SHOP && savedPhase != Phase.WON)
                throw new IllegalArgumentException("Invalid checkpoint phase");
            if ((savedPhase == Phase.SHOP && day == 5) || (savedPhase == Phase.WON && day != 5))
                throw new IllegalArgumentException("Invalid campaign progress");
            GameSession session = new GameSession(seed);
            session.dayNumber = day;
            session.wallet.restore(coins);
            for (UpgradeId id : UpgradeId.values())
                session.restoreUpgrade(id, bounded(data, "upgrade." + id.name(), 0, id.maxLevel()));
            List<FamilyDay> familyHistory = decodeFamily(required(data, "family"));
            int completedDays = savedPhase == Phase.STORY ? day - 1 : day;
            if (familyHistory.size() != completedDays) throw new IllegalArgumentException("Family history does not match campaign progress");
            session.family.restore(familyHistory, optionalBounded(data, "bills.unpaid", 0, 1_000_000));
            if (!schema.equals("2")) session.catchLog.restore(decodeLog(required(data, "catchLog"), day));
            session.dawn = session.snapshotDawn();
            session.resetDay();
            session.tunaCaughtOnDayThree = Boolean.parseBoolean(data.getProperty("tunaCaughtOnDayThree", "false"));
            session.morningPlayed = savedPhase == Phase.STORY && Boolean.parseBoolean(data.getProperty("morningPlayed", "false"));
            if (savedPhase == Phase.SHOP || savedPhase == Phase.WON) {
                session.story.restoreCompletedScenes(List.of(data.getProperty("completedScenes", "").split(",")));
                List<Fish> reserved = decodeFish(required(data, "reserved"));
                List<Fish> sold = decodeFish(required(data, "sold"));
                FamilyDay familyDay = familyHistory.get(familyHistory.size() - 1);
                boolean byWeight = economy >= 4;
                // Economy 4 counts food in grams and lets Carlo keep any fish; earlier economies counted whole
                // fish and always filled the family reserve before selling.
                int food = byWeight ? reserved.stream().mapToInt(Fish::grams).sum() : reserved.size();
                if (byWeight != familyDay.byWeight() || food != familyDay.provided()
                    || !byWeight && food > familyDay.target())
                    throw new IllegalArgumentException("Settlement and family record disagree");
                if (!byWeight && food < familyDay.target() && !sold.isEmpty())
                    throw new IllegalArgumentException("Fish sold before the family reserve was filled");
                // Completed days keep their original target and nominal PHP income.
                // 1: uniform PHP 100; 2: original rarity prices; 3: halved rarity prices; 4: price per kilo.
                session.settlementEconomy = economy;
                int saleIncome = economy == 1 ? sold.size() * 100
                    : economy == 4 ? sold.stream().mapToInt(Fish::saleValue).sum()
                    : sold.stream().mapToInt(f -> f.species().legacyPrice()).sum() * (economy == 2 ? 2 : 1);
                int balance = bounded(data, "settlement.balance", 0, 10_000_000);
                if (balance < coins) throw new IllegalArgumentException("Invalid settlement balance");
                int billsDue = optionalBounded(data, "settlement.billsDue", 0, 1_000_000);
                int billsPaid = optionalBounded(data, "settlement.billsPaid", 0, billsDue);
                session.settlement = new Settlement(food >= familyDay.target(), reserved, sold, food,
                    familyDay.target(), saleIncome, balance, billsDue, billsPaid);
                session.catches.addAll(reserved);
                session.catches.addAll(sold);
                if (schema.equals("2")) {
                    for (Fish fish : session.catches) session.catchLog.record(fish.species(), 0);
                    session.catchLog.restore(session.catchLog.entries());
                }
                session.phase = savedPhase;
                if (savedPhase == Phase.WON)
                    session.ending = Ending.valueOf(data.getProperty("ending", Ending.GOOD.name()));
                if (day == 4) {
                    for (FishView fish : session.fish())
                        if (fish.species() == Fish.Species.UNIDENTIFIED) session.ocean.remove(fish.id());
                }
                session.announce(savedPhase == Phase.WON ? "Your five-day voyage is complete."
                    : "Day " + day + " completed. Your purchases are saved; prepare for tomorrow.");
            }
            session.dawn = session.snapshotDawn();
            return session;
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new IOException("This save is invalid or incompatible: " + e.getMessage(), e);
        }
    }

    private static String encodeFish(List<Fish> fish) {
        return String.join(",", fish.stream().map(f -> f.id() + ":" + f.species().name() + ":" + f.grams()).toList());
    }

    private static String encodeFamily(List<FamilyDay> history) {
        return String.join(",", history.stream().map(d -> d.day() + ":" + d.target() + ":"
            + d.provided() + ":" + d.shortfall() + (d.byWeight() ? ":g" : "")).toList());
    }

    private static List<FamilyDay> decodeFamily(String text) {
        if (text.isEmpty()) return List.of();
        if (text.length() > 300) throw new IllegalArgumentException("Family history too long");
        List<FamilyDay> result = new ArrayList<>();
        for (String entry : text.split(",")) {
            String[] fields = entry.split(":");
            if (fields.length != 4 && !(fields.length == 5 && fields[4].equals("g")))
                throw new IllegalArgumentException("Malformed family history");
            result.add(new FamilyDay(Integer.parseInt(fields[0]), Integer.parseInt(fields[1]),
                Integer.parseInt(fields[2]), Integer.parseInt(fields[3]), fields.length == 5));
        }
        return List.copyOf(result);
    }

    private static List<Fish> decodeFish(String text) {
        if (text.isEmpty()) return List.of();
        if (text.length() > 20000) throw new IllegalArgumentException("Catch list too long");
        List<Fish> fish = new ArrayList<>();
        for (String entry : text.split(",")) {
            String[] fields = entry.split(":");
            if (fields.length != 2 && fields.length != 3) throw new IllegalArgumentException("Malformed fish entry");
            int id = Integer.parseInt(fields[0]);
            if (id < 1) throw new IllegalArgumentException("Invalid fish id");
            Fish.Species species = Fish.Species.valueOf(fields[1]);
            fish.add(fields.length == 2 ? new Fish(id, species) : new Fish(id, species, Integer.parseInt(fields[2])));
        }
        return List.copyOf(fish);
    }

    /** A key older saves lack: absent reads as 0. */
    private static int optionalBounded(Properties data, String key, int min, int max) {
        return data.getProperty(key) == null ? 0 : bounded(data, key, min, max);
    }

    private static String required(Properties data, String key) {
        String result = data.getProperty(key);
        if (result == null) throw new IllegalArgumentException("Missing " + key);
        return result;
    }

    private static int bounded(Properties data, String key, int min, int max) {
        int result = Integer.parseInt(required(data, key));
        if (result < min || result > max) throw new IllegalArgumentException("Out-of-range " + key);
        return result;
    }

    private static boolean validDuration(float dt) { return Float.isFinite(dt) && dt > 0f && dt <= 3600f; }
    private static float clamp(float value, float min, float max) { return Math.max(min, Math.min(max, value)); }
    private static float between(Random random, float min, float max) { return min + random.nextFloat() * (max - min); }
    private static String encodeLog(List<CatchLog.Entry> entries) {
        return entries.stream().map(e -> e.species().name()+":"+e.firstDay()+":"+e.count()+":"+e.recordGrams())
            .collect(java.util.stream.Collectors.joining(","));
    }
    private static List<CatchLog.Entry> decodeLog(String encoded, int day) {
        List<CatchLog.Entry> entries = new ArrayList<>();
        if (encoded.isEmpty()) return entries;
        for (String value : encoded.split(",", -1)) {
            String[] fields = value.split(":", -1);
            if (fields.length != 3 && fields.length != 4) throw new IllegalArgumentException("Malformed catch log");
            CatchLog.Entry entry = new CatchLog.Entry(Fish.Species.valueOf(fields[0]),
                Integer.parseInt(fields[1]), Integer.parseInt(fields[2]),
                fields.length == 4 ? Integer.parseInt(fields[3]) : 0);
            if (entry.firstDay() > day) throw new IllegalArgumentException("Catch log is ahead of voyage");
            entries.add(entry);
        }
        return entries;
    }
    private record Dawn(int day, int coins, Map<UpgradeId, Integer> levels, List<FamilyDay> familyHistory, int unpaidBills,
                        List<CatchLog.Entry> catchEntries) {}


}
