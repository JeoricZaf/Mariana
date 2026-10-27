package com.fifthtide.model;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;

/**
 * Entire campaign model, independent of rendering, input, audio, and LibGDX.
 * Input code validates aiming; this class validates casting distance, game rules and phases.
 * All elapsed times are seconds. A new day gets a deterministic dawn checkpoint.
 */
public final class GameSession {
    public static final float CAST_RANGE = 5f;
    public static final float SPEAR_RANGE = 2.5f;
    public static final int MAX_SHARKS = 3;
    public static final float TUTORIAL_SECONDS = 60f;

    public enum Phase { STORY, PLAYING, DAY_END, SHOP, FAILED, WON }

    private static final float[][] SPOT_POSITIONS = {
        {-7f, -5f}, {-7f, 0f}, {-7f, 5f}, {7f, -5f},
        {7f, 0f}, {7f, 5f}, {-2f, -11f}, {2f, -11f}
    };
    private static final float[][] LEAK_POSITIONS = {
        {-3.6f, -4.5f}, {3.6f, -4.5f}, {-3.6f, .5f}, {3.6f, .5f}
    };

    private static final float[][] SHARK_POSITIONS = {
        {-4.7f,-4.8f}, {-4.7f,0f}, {-4.7f,4.8f},
        {4.7f,-4.8f}, {4.7f,0f}, {4.7f,4.8f}
    };

    private final long seed;
    private final Wallet wallet = new Wallet(0);
    private final FishingRod rod = new FishingRod();
    private final Boat boat = new Boat();
    private final Fisherman fisherman = new Fisherman();
    private final Dog dog = new Dog();
    private final FamilyState family = new FamilyState();
    private final Ocean ocean = new Ocean(0);
    private final List<Fish> catches = new ArrayList<>();
    private final List<Spot> activeSpots = new ArrayList<>();
    private final List<Hazard> activeHazards = new ArrayList<>();
    private final HazardContext hazardContext = new HazardContext(boat, catches, fisherman, dog, this::announce);
    private final EnumSet<Hazard.Type> introduced = EnumSet.noneOf(Hazard.Type.class);
    private Phase phase = Phase.STORY;
    private int dayNumber = 1;
    private float elapsed;
    private float rainOffset;
    private static final int CURRENT_ECONOMY = 3;
    private int settlementEconomy = CURRENT_ECONOMY;
    private float spotCountdown;
    private float hazardCountdown;
    private int nextSpotId;
    private int nextHazardId;
    private int nextFishId;
    private Random spotRandom;
    private Random eventRandom;
    private Random windToolRandom;
    private Fish.Species hookedSpecies = Fish.Species.SMALL;
    private FishingState fishingState = FishingState.NONE;
    private int fishingSpotId = -1;
    private float biteWait;
    private float biteElapsed;
    private float strikeRemaining;
    private float strikeDuration;
    private float challengeElapsed;
    private float reelElapsed;
    private int challengePresses;
    private char challengeKey;
    private static final List<Float> RHYTHM_BEATS = List.of(.8f, 1.45f, 2.1f, 2.75f);
    private boolean fishingHeld;
    private boolean reelStarted;
    private boolean needsRelease;
    private boolean heatWarned;
    private String message = "";
    private float messageAge;
    private long messageSerial;
    private Dawn dawn;
    private Settlement settlement;
    private boolean practiceMode;
    private float failedBoatTilt;

    public GameSession(long seed) {
        this.seed = seed;
        dawn = snapshotDawn();
        resetDay();
    }

    public GameSession() { this(System.nanoTime()); }

    public long seed() { return seed; }
    public boolean practiceMode() { return practiceMode; }

    /** Select one isolated stage without inventing earlier family deliveries or achievements. */
    public void startPracticeDay(int day) {
        DayConfig.forDay(day);
        if (phase != Phase.STORY || dayNumber != 1 || elapsed != 0f || practiceMode
            || !family.history().isEmpty() || coins() != 0)
            throw new IllegalStateException("Choose a stage on a fresh session");
        practiceMode = true;
        dayNumber = day;
        dawn = snapshotDawn();
        resetDay();
        announce("Practice Day " + day + ": an isolated stage with stock equipment. Campaign progress is safe.");
    }
    public Phase phase() { return phase; }
    public int dayNumber() { return dayNumber; }
    public DayConfig day() { return DayConfig.forDay(dayNumber); }
    public float timeRemaining() { return Math.max(0f, day().durationSeconds() - elapsed); }
    public float dayProgress() { return Math.min(1f, elapsed / day().durationSeconds()); }
    public boolean tutorialActive() { return dayNumber == 1 && elapsed < TUTORIAL_SECONDS && catchCount() == 0; }
    /** Seeded passing showers affect visibility, without adding an unannounced flooding hazard. */
    public float rainIntensity() {
        if (hasHazard(Hazard.Type.TYPHOON) || dayNumber == 5) return .95f;
        if (hasHazard(Hazard.Type.HEATWAVE)) return 0f;
        float cycle = (elapsed + rainOffset) % 60f;
        float envelope = clamp(Math.min((cycle - 16f) / 6f, (44f - cycle) / 7f), 0f, 1f);
        return envelope * (.42f + dayNumber * .08f);
    }
    public float storm() {
        if (hasHazard(Hazard.Type.TYPHOON)) return .98f;
        if (hasHazard(Hazard.Type.HEATWAVE)) return .06f;
        return clamp(day().baseStorm() * (.76f + .34f * dayProgress())
            + (float) Math.sin(elapsed * .075f) * .085f + rainIntensity() * .25f, 0f, 1f);
    }
    public float flood() { return boat.flood(); }
    public float durability() { return boat.durability(); }
    public float heat() { return fisherman.heatStatus().intensity(); }
    public boolean inShade() { return fisherman.inShade(); }
    public boolean gearAvailable() { return fisherman.gearAvailable(); }
    public boolean toolAvailable(Tool tool) { return fisherman.toolAvailable(tool); }
    /** A displaced tool remains tied to its marked, recoverable deck location. */
    public Tool displacedTool() {
        return activeHazards.stream().filter(h -> h instanceof WindHazard w && w.displaced())
            .map(h -> ((WindHazard)h).tool()).findFirst().orElse(null);
    }
    public float gearX() { return activeHazards.stream().filter(h -> h.type() == Hazard.Type.WIND).map(Hazard::x).findFirst().orElse(0f); }
    public float gearZ() { return activeHazards.stream().filter(h -> h.type() == Hazard.Type.WIND).map(Hazard::z).findFirst().orElse(0f); }
    public float boatTilt() {
        if (phase == Phase.FAILED && failedBoatTilt != 0f) return failedBoatTilt;
        for (Hazard hazard : activeHazards) if (hazard instanceof WaveHazard wave) return wave.signedTilt();
        return 0f;
    }
    public int balanceSide() {
        for (Hazard hazard : activeHazards) if (hazard instanceof WaveHazard wave) return wave.requiredSide();
        return 0;
    }
    public float fishingWindowSeconds() { return strikeDuration > 0f ? strikeDuration : rod.strikeWindow(); }
    public FamilyState family() { return family; }
    public String familyStory() { return family.feedback(); }
    public Dog dog() { return dog; }
    public Fisherman fisherman() { return fisherman; }
    public int coins() { return wallet.balance(); }
    public int catchCount() { return catches.size(); }
    public int foodUnits() { return catches.stream().mapToInt(Fish::foodValue).sum(); }
    public int foodTarget() { return day().foodTarget(); }
    public int catchValue() { return catches.stream().mapToInt(Fish::saleValue).sum(); }
    public String message() { return message; }
    public float messageAge() { return messageAge; }
    public long messageSerial() { return messageSerial; }
    public Settlement settlement() { return settlement; }
    public FishingRod rod() { return rod; }
    public Boat boat() { return boat; }
    public List<Fish> catches() { return List.copyOf(catches); }

    public List<SpotView> spots() {
        return activeSpots.stream().map(s -> new SpotView(s.id, s.x(), s.z(),
            clamp(s.remaining / s.lifetime, 0f, 1f), s.locked)).toList();
    }

    public List<HazardView> hazards() {
        return activeHazards.stream().map(Hazard::view).toList();
    }

    public FishingView fishing() {
        float progress = fishingState == FishingState.WAITING ? (biteWait > 0f ? clamp(biteElapsed / biteWait, 0f, 1f) : 0f)
            : fishingState == FishingState.STRIKE ? 1f : 0f;
        float challengeProgress = switch (hookedSpecies.minigame()) {
            case HOLD -> clamp(reelElapsed / reelSeconds(), 0f, 1f);
            case TIMING -> timingMarker();
            default -> (float) challengePresses / Math.max(1, challengePressTarget());
        };
        return new FishingView(fishingState, progress, Math.max(0f, strikeRemaining), fishingSpotId,
            hookedSpecies, fishingState == FishingState.STRIKE ? challengeProgress : 0f,
            timingTargetStart(), timingTargetEnd(), needsRelease, challengePresses, challengePressTarget(),
            requiredFishingKey(), challengeElapsed,
            hookedSpecies.minigame() == Fish.Minigame.RHYTHM ? RHYTHM_BEATS : List.of(), rhythmTolerance());
    }

    private int challengePressTarget() {
        return switch (hookedSpecies.minigame()) {
            case MASH -> 10;
            case ALTERNATE -> 8;
            case RHYTHM -> RHYTHM_BEATS.size();
            case HOLD -> 0;
            default -> 1;
        };
    }

    private char requiredFishingKey() {
        return switch (hookedSpecies.minigame()) {
            case RANDOM_KEY -> challengeKey;
            case ALTERNATE -> challengePresses % 2 == 0 ? 'A' : 'D';
            default -> ' ';
        };
    }

    private float rhythmTolerance() { return .18f + rod.level() * .025f; }

    private float reelSeconds() { return .65f - rod.level() * .06f; }
    private float timingTargetStart() { return .38f - rod.level() * .035f; }
    private float timingTargetEnd() { return .65f + rod.level() * .035f; }
    private float timingMarker() {
        float cycle = challengeElapsed % 2f;
        return cycle <= 1f ? cycle : 2f - cycle;
    }

    public List<UpgradeOffer> upgrades() {
        List<UpgradeOffer> offers = new ArrayList<>();
        for (UpgradeId id : UpgradeId.values()) {
            int level = upgradeLevel(id);
            int cost = id.costAtLevel(level);
            offers.add(new UpgradeOffer(id, id.title(), id.description(), level, id.maxLevel(), cost,
                phase == Phase.SHOP && level < id.maxLevel() && wallet.balance() >= cost));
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
        if (phase != Phase.STORY) return;
        phase = Phase.PLAYING;
        announce("Day " + dayNumber + ": bring home " + foodTarget() + " fish. Cheapest fish go home first; rarer surplus earns more.");
    }

    /** Called once for a physical grounded jump, after the input code rejects held repeats. */
    public boolean jump(float x, float z) {
        if (phase != Phase.PLAYING || !Float.isFinite(x) || !Float.isFinite(z)) return false;
        fisherman.setPosition(x, z, fisherman.inShade());
        boolean helped = false;
        for (Hazard hazard : activeHazards)
            if (hazard instanceof WaveHazard wave) helped |= wave.jump(hazardContext);
        return helped;
    }

    public boolean jump() { return jump(fisherman.x(), fisherman.z()); }

    /** Large deltas are substepped so deadlines and waves behave consistently. */
    public void tick(float dt, boolean braced) {
        fisherman.setPosition(fisherman.x(), fisherman.z(), braced);
        advance(dt, braced);
    }

    /** Production input supplies actual position and roof shade; wave response uses lateral position. */
    public void tick(float dt, float playerX, float playerZ, boolean inShade) {
        fisherman.setPosition(playerX, playerZ, inShade);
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
        elapsed = Math.min(day().durationSeconds(), elapsed + dt);
        messageAge += dt;
        dog.update(dt);
        // The roof blocks new exposure, but recovering accumulated heat requires
        // putting the line away and resting. Open-air passive cooling is unchanged.
        if (!fisherman.inShade() || fishingState == FishingState.NONE)
            fisherman.heatStatus().cool(dt, fisherman.inShade(), boat.roof());
        updateFishing(dt);

        for (Spot spot : activeSpots) if (!spot.locked) spot.remaining -= dt;
        activeSpots.removeIf(s -> s.remaining <= 0f && !s.locked);
        spotCountdown -= dt;
        if (activeSpots.size() < 3 && spotCountdown <= 0f) {
            spawnRandomSpot();
            spotCountdown = between(spotRandom, 1.2f, 2.4f);
        }
        if (!activeSpots.isEmpty()) {
            Spot noticed = activeSpots.get(0);
            dog.spot(noticed.id, noticed.x(), noticed.z());
        }

        // Calls dispatch to LeakHazard, WaveHazard, or CrateHazard through the same base type.
        for (Hazard hazard : activeHazards) hazard.update(dt, hazardContext, braced);
        if (hazardContext.fatalReason() != null) failedBoatTilt = boatTilt();
        activeHazards.removeIf(Hazard::resolved);
        if (!fisherman.gearAvailable() && fishingState != FishingState.NONE) clearFishing();
        if (boat.flood() > 50f) boat.damageHull((boat.flood() - 50f) / 50f * 1.2f * dt);
        if (heat() > 70f && !heatWarned) { dog.warn("You need shade now!"); heatWarned = true; }
        if (heat() < 35f) heatWarned = false;
        if (hazardContext.fatalReason() != null) {
            fail(hazardContext.fatalReason());
            return;
        }
        if (fisherman.heatStatus().fatal()) {
            fail("Heat exposure became fatal. Reach the fabric roof's shade before the heat meter fills.");
            return;
        }
        if (boat.durability() <= 0f) {
            fail("The hull broke apart. Bail flooding, repair leaks and fend off sharks to protect the boat.");
            return;
        }
        if (boat.flood() >= 100f) {
            fail("The boat sank. Your completed days are safe; retry this morning.");
            return;
        }

        if (elapsed >= day().durationSeconds()) {
            clearFishing();
            phase = Phase.DAY_END;
            announce("Sunset. Set aside your family's fish before selling the surplus.");
            return;
        }

        hazardCountdown -= dt;
        if (hazardCountdown <= 0f) {
            // A fresh threat never starts in the last seconds of a day or above the difficulty cap.
            if (timeRemaining() > 60f && activeHazards.size() < day().maxHazards()) {
                spawnHazard();
                hazardCountdown = between(eventRandom, day().minEventDelay(), day().maxEventDelay());
            } else {
                hazardCountdown = 3f;
            }
        }
    }

    public boolean canReachSpot(int spotId, float x, float z) {
        Spot spot = findSpot(spotId);
        if (spot == null || !Float.isFinite(x) || !Float.isFinite(z)) return false;
        float dx = spot.x() - x, dz = spot.z() - z;
        return dx * dx + dz * dz <= CAST_RANGE * CAST_RANGE;
    }

    /** Production passes the current position before starting a cast, not last frame's location. */
    public boolean startFishing(int spotId, float x, float z, boolean inShade) {
        fisherman.setPosition(x, z, inShade);
        return startFishing(spotId);
    }

    public boolean startFishing(int spotId) {
        if (phase != Phase.PLAYING || fishingState != FishingState.NONE) return false;
        if (!gearAvailable()) { announce("Retrieve your windblown rod before casting again."); return false; }
        Spot spot = findSpot(spotId);
        if (spot == null || spot.remaining <= 0f) return false;
        if (!canReachSpot(spotId, fisherman.x(), fisherman.z())) {
            announce("That shoal is too far away. Walk closer to the rail before casting.");
            return false;
        }
        spot.locked = true;
        fishingSpotId = spotId;
        fishingState = FishingState.WAITING;
        hookedSpecies = ocean.nextSpecies();
        biteWait = ocean.biteWait(rod);
        strikeDuration = switch (hookedSpecies.minigame()) {
            case TAP -> ocean.strikeWindow(hookedSpecies, rod);
            case HOLD, RANDOM_KEY -> 2f + rod.level() * .2f;
            case TIMING -> 2.8f + rod.level() * .2f;
            case MASH, ALTERNATE -> 3f + rod.level() * .2f;
            case RHYTHM -> 3.1f;
        };
        biteElapsed = 0f;
        strikeRemaining = challengeElapsed = reelElapsed = 0f;
        challengePresses = 0;
        challengeKey = hookedSpecies.minigame() == Fish.Minigame.RANDOM_KEY ? ocean.nextChallengeKey() : ' ';
        reelStarted = needsRelease = false;
        announce("Line cast. Wait for the fish's bite signal.");
        updateFishing(0f); // A zero-delay bite starts its challenge immediately, with its full window.
        return true;
    }

    /** Compatibility action for the Space-key challenges. */
    public boolean attemptHook() { return pressFishingKey(' '); }

    /** One discrete press, never a held-key repeat. Time advances only through tick. */
    public boolean pressFishingKey(char key) {
        if (phase != Phase.PLAYING || fishingState == FishingState.NONE) return false;
        if (fishingState == FishingState.WAITING) {
            clearFishing();
            announce("Too early. Wait until the float dips and the HOOK signal appears.");
            return false;
        }
        key = Character.toUpperCase(key);
        switch (hookedSpecies.minigame()) {
            case HOLD -> {
                if (key == ' ' && !needsRelease) reelStarted = true;
                return false; // Reeling lands the fish when a subsequent active tick fills the meter.
            }
            case TIMING -> {
                if (key != ' ') return false;
                if (timingMarker() < timingTargetStart() || timingMarker() > timingTargetEnd())
                    return failFishing("The marker missed the green band. The trevally escaped.");
            }
            case MASH -> {
                if (key != ' ') return false;
                if (++challengePresses < challengePressTarget()) return false;
            }
            case RANDOM_KEY -> {
                if (key != challengeKey) return failFishing("Wrong key! The anchovy slipped away.");
                challengePresses++;
            }
            case ALTERNATE -> {
                if (key != requiredFishingKey()) return failFishing("Follow A, D, A, D. The mackerel escaped.");
                if (++challengePresses < challengePressTarget()) return false;
            }
            case RHYTHM -> {
                if (key != ' ') return false;
                float beatTime = RHYTHM_BEATS.get(challengePresses);
                if (Math.abs(challengeElapsed - beatTime) > rhythmTolerance() + .0001f)
                    return failFishing("Off beat! Tap SPACE as each bar reaches the target.");
                if (++challengePresses < challengePressTarget()) return false;
            }
            case TAP -> { if (key != ' ') return false; }
        }
        landFish();
        return true;
    }

    private boolean failFishing(String reason) {
        clearFishing();
        announce(reason);
        return false;
    }

    /** Held controls never advance time. A bream requires a fresh press after its bite. */
    public void setFishingHeld(boolean held) {
        if (!held) {
            needsRelease = false;
            reelStarted = false;
            reelElapsed = 0f;
        } else if (!fishingHeld && fishingState == FishingState.STRIKE && !needsRelease) {
            reelStarted = true;
        }
        fishingHeld = held;
    }

    private void landFish() {
        Fish fish = new Fish(nextFishId++, hookedSpecies);
        catches.add(fish);
        int completedSpot = fishingSpotId;
        clearFishing();
        activeSpots.removeIf(s -> s.id == completedSpot);
        announce(fish.name() + " caught! " + fish.species().rarity() + "; PHP " + fish.saleValue() + " if surplus.");
    }

    public boolean petDog(float x, float z) {
        float dx = x - 2.35f, dz = z - 1.7f;
        if (phase != Phase.PLAYING || fishingState != FishingState.NONE || dx*dx + dz*dz > 2.25f
            || !Float.isFinite(x) || !Float.isFinite(z)) return false;
        if (!dog.pet()) return false;
        announce("You pet Bantay. His tail wags happily.");
        return true;
    }

    public void cancelFishing() {
        if (fishingState == FishingState.NONE) return;
        clearFishing();
        announce("Line reeled in. You can respond to the boat's problems.");
    }

    private void updateFishing(float dt) {
        if (fishingState == FishingState.WAITING) {
            biteElapsed += dt;
            if (biteElapsed >= biteWait) {
                fishingState = FishingState.STRIKE;
                strikeRemaining = strikeDuration;
                needsRelease = hookedSpecies.minigame() == Fish.Minigame.HOLD && fishingHeld;
                announce(switch (hookedSpecies.minigame()) {
                    case TAP -> "SPRAT! Tap SPACE now!";
                    case HOLD -> "BREAM! Hold SPACE to fill the reel meter.";
                    case TIMING -> "TREVALLY! Tap when the marker enters the green band.";
                    case MASH -> "SARDINE! Tap SPACE 10 times before time runs out!";
                    case RANDOM_KEY -> "ANCHOVY! Press " + challengeKey + " now!";
                    case ALTERNATE -> "MACKEREL! Press A, D, A, D for 8 alternating taps!";
                    case RHYTHM -> "SNAPPER! Tap SPACE as each of the 4 bars reaches the target!";
                });
            }
        } else if (fishingState == FishingState.STRIKE) {
            float activeTime = Math.min(dt, Math.max(0f, strikeRemaining));
            challengeElapsed += activeTime;
            if (hookedSpecies.minigame() == Fish.Minigame.HOLD && fishingHeld && reelStarted && !needsRelease) {
                reelElapsed += activeTime;
                if (reelElapsed >= reelSeconds()) {
                    landFish();
                    return;
                }
            }
            if (hookedSpecies.minigame() == Fish.Minigame.RHYTHM
                && challengeElapsed > RHYTHM_BEATS.get(challengePresses) + rhythmTolerance() + .0001f) {
                failFishing("You missed a beat. Hit every incoming bar in sequence.");
                return;
            }
            strikeRemaining -= dt;
            if (strikeRemaining <= 0f) {
                clearFishing();
                announce("The fish slipped away. Try another cast.");
            }
        }
    }

    private void clearFishing() {
        Spot spot = findSpot(fishingSpotId);
        if (spot != null) spot.locked = false;
        fishingState = FishingState.NONE;
        fishingSpotId = -1;
        biteWait = 0f;
        biteElapsed = 0f;
        strikeRemaining = 0f;
        strikeDuration = 0f;
        challengeElapsed = reelElapsed = 0f;
        challengePresses = 0;
        challengeKey = ' ';
        fishingHeld = reelStarted = needsRelease = false;
    }

    public void patchLeak(int id, float dt) {
        if (!canWork(dt) || !toolAvailable(Tool.HAMMER)) return;
        for (Hazard hazard : activeHazards) {
            if (hazard.id() == id && hazard instanceof LeakHazard leak) {
                leak.patch(dt, hazardContext);
                break;
            }
        }
        activeHazards.removeIf(Hazard::resolved);
    }

    /** Attacking needs the available spear, free hands and a nearby rail. */
    public boolean spearShark(int id, float x, float z) {
        if (phase != Phase.PLAYING || fishingState != FishingState.NONE || !toolAvailable(Tool.SPEAR)
            || !Float.isFinite(x) || !Float.isFinite(z)) return false;
        for (Hazard hazard : activeHazards) {
            if (hazard.id() != id || !(hazard instanceof SharkHazard shark)) continue;
            float dx = x - shark.x(), dz = z - shark.z();
            if (dx * dx + dz * dz > SPEAR_RANGE * SPEAR_RANGE || !shark.spear()) return false;
            announce(shark.resolved() ? "The shark retreats. The boat is safe from its bites."
                : "Spear hit! Let it recover, then strike once more.");
            activeHazards.removeIf(Hazard::resolved);
            return true;
        }
        return false;
    }

    public void pump(float dt) {
        if (!canWork(dt) || !toolAvailable(Tool.BUCKET)) return;
        boat.pump(dt);
    }

    public void bailWater(float dt) { pump(dt); }

    public void recoverGear(float dt) {
        if (!canWork(dt)) return;
        for (Hazard hazard : activeHazards)
            if (hazard instanceof WindHazard wind) wind.recover(dt, hazardContext);
        activeHazards.removeIf(Hazard::resolved);
    }

    public void secureCrate(float dt) {
        if (!canWork(dt) || !toolAvailable(Tool.HAMMER)) return;
        for (Hazard hazard : activeHazards)
            if (hazard instanceof CrateHazard crate) crate.secure(dt, hazardContext);
        activeHazards.removeIf(Hazard::resolved);
    }

    private boolean canWork(float dt) {
        return phase == Phase.PLAYING && fishingState == FishingState.NONE && validDuration(dt);
    }

    /** Idempotent: repeated calls cannot sell the same fish twice. */
    public Settlement settle() {
        if (phase != Phase.DAY_END) return settlement;
        settlement = SettlementPlanner.plan(catches, foodTarget(), coins());
        settlementEconomy = CURRENT_ECONOMY;
        if (!practiceMode) family.record(dayNumber, foodTarget(), settlement.foodReserved());
        wallet.credit(settlement.saleIncome());
        phase = practiceMode || dayNumber == 5 ? Phase.WON : Phase.SHOP;
        if (practiceMode) {
            announce("Practice Day " + dayNumber + " complete. Choose another stage from the main menu.");
            return settlement;
        }
        announce(!settlement.success()
            ? "The family received " + settlement.foodReserved() + " of " + foodTarget()
                + " fish. The shortfall is recorded; your voyage continues."
            : dayNumber == 5 ? "Five tides survived. You brought the boat and the catch home."
                : "Family fish reserved. Surplus sold for PHP " + settlement.saleIncome() + ".");
        return settlement;
    }

    public boolean buyUpgrade(UpgradeId id) {
        if (phase != Phase.SHOP || id == null) return false;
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
        announce(id.title() + " upgraded to level " + (level + 1) + ".");
        return true;
    }

    public boolean beginNextDay() {
        if (practiceMode || phase != Phase.SHOP || dayNumber >= 5) return false;
        dayNumber++;
        dawn = snapshotDawn();
        resetDay();
        return true;
    }

    /** Completed days cannot be replayed through the retry action. */
    public void retryDay() {
        if (phase == Phase.SHOP || phase == Phase.WON) return;
        dayNumber = dawn.day;
        wallet.restore(dawn.coins);
        for (UpgradeId id : UpgradeId.values()) restoreUpgrade(id, dawn.levels.get(id));
        family.restore(dawn.familyHistory);
        resetDay();
        announce("Day " + dayNumber + " restored to dawn. Previous days and upgrades are safe.");
    }

    private void resetDay() {
        long dailySeed = seed ^ ((long) dayNumber * 0x9E3779B97F4A7C15L);
        spotRandom = new Random(dailySeed ^ 0x51A7B00BL);
        eventRandom = new Random(dailySeed ^ 0xE7E47123L);
        windToolRandom = new Random(dailySeed ^ 0x7001B10FL);
        ocean.reset(dailySeed ^ 0xF15A2026L);
        rainOffset = new Random(dailySeed ^ 0x2A1700L).nextFloat() * 60f;
        phase = Phase.STORY;
        elapsed = 0f;
        failedBoatTilt = 0f;
        boat.repairOvernight();
        fisherman.reset();
        dog.reset();
        hazardContext.reset();
        introduced.clear();
        heatWarned = false;
        catches.clear();
        activeSpots.clear();
        activeHazards.clear();
        fishingState = FishingState.NONE;
        fishingSpotId = -1;
        biteWait = biteElapsed = strikeRemaining = strikeDuration = 0f;
        challengeElapsed = reelElapsed = 0f;
        challengePresses = 0;
        challengeKey = ' ';
        fishingHeld = reelStarted = needsRelease = false;
        nextSpotId = 1;
        nextHazardId = 1;
        nextFishId = 1;
        spotCountdown = 1.5f;
        hazardCountdown = 52f - dayNumber * 4f;
        settlement = null;
        addSpot(0);
        addSpot(4);
        addSpot(7);
        announce(day().forecast());
    }

    private void spawnRandomSpot() {
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < SPOT_POSITIONS.length; i++) {
            int position = i;
            if (activeSpots.stream().noneMatch(s -> s.position == position)) free.add(i);
        }
        if (!free.isEmpty()) addSpot(free.get(spotRandom.nextInt(free.size())));
    }

    private void addSpot(int position) {
        if (activeSpots.size() >= 3) return;
        float life = between(spotRandom, 27f, 42f);
        activeSpots.add(new Spot(nextSpotId++, position, life));
    }

    private Spot findSpot(int id) {
        for (Spot spot : activeSpots) if (spot.id == id) return spot;
        return null;
    }

    private void spawnHazard() {
        List<Hazard.Type> choices = new ArrayList<>();
        long leakCount = activeHazards.stream().filter(h -> h.type() == Hazard.Type.LEAK).count();
        if (leakCount < 2) choices.add(Hazard.Type.LEAK);
        if (dayNumber >= 2 && !hasHazard(Hazard.Type.WAVE) && heat() < 60f)
            choices.add(Hazard.Type.WAVE);
        if (dayNumber >= 3 && catches.size() >= 2
            && activeHazards.stream().noneMatch(h -> h.type() == Hazard.Type.CRATE)) choices.add(Hazard.Type.CRATE);
        if (dayNumber >= 2 && !hasHazard(Hazard.Type.WIND)) choices.add(Hazard.Type.WIND);
        if (dayNumber >= 2 && activeHazards.stream().filter(h->h.type()==Hazard.Type.SHARK).count()<MAX_SHARKS) {
            // Three entries make sharks more likely without bypassing the active-hazard cap.
            for(int weight=0;weight<3;weight++)choices.add(Hazard.Type.SHARK);
        }
        if (dayNumber >= 3 && !hasHazard(Hazard.Type.HEATWAVE) && !hasHazard(Hazard.Type.TYPHOON)
            && !hasHazard(Hazard.Type.WAVE) && heat() < 20f) choices.add(Hazard.Type.HEATWAVE);
        if (dayNumber >= 4 && !hasHazard(Hazard.Type.TYPHOON) && !hasHazard(Hazard.Type.HEATWAVE)
            && flood() < 35f) choices.add(Hazard.Type.TYPHOON);
        if (choices.isEmpty()) return;
        Hazard.Type type = choices.get(eventRandom.nextInt(choices.size()));
        // Each level introduces its new response reliably before weighted variations.
        Hazard.Type introduction = dayNumber == 2 ? Hazard.Type.WIND : dayNumber == 3 ? Hazard.Type.HEATWAVE
            : dayNumber >= 4 ? Hazard.Type.TYPHOON : Hazard.Type.LEAK;
        if (!introduced.contains(introduction) && choices.contains(introduction)) type = introduction;
        else if(dayNumber>=4&&!introduced.contains(Hazard.Type.SHARK)&&choices.contains(Hazard.Type.SHARK))
            type=Hazard.Type.SHARK;
        else if (type != Hazard.Type.SHARK && dayNumber >= 2 && !introduced.contains(Hazard.Type.WAVE) && choices.contains(Hazard.Type.WAVE))
            type = Hazard.Type.WAVE;
        else if (dayNumber == 5 && !introduced.contains(Hazard.Type.WIND) && choices.contains(Hazard.Type.WIND))
            type = Hazard.Type.WIND;
        else if (dayNumber == 5 && !introduced.contains(Hazard.Type.HEATWAVE) && choices.contains(Hazard.Type.HEATWAVE))
            type = Hazard.Type.HEATWAVE;
        introduced.add(type);
        switch (type) {
            case LEAK -> {
                List<float[]> places = new ArrayList<>();
                for (float[] position : LEAK_POSITIONS) {
                    if (activeHazards.stream().noneMatch(h -> h.type() == Hazard.Type.LEAK
                        && h.x() == position[0] && h.z() == position[1])) places.add(position);
                }
                if (places.isEmpty()) return;
                float[] position = places.get(eventRandom.nextInt(places.size()));
                activeHazards.add(new LeakHazard(nextHazardId++, position[0], position[1], dayNumber));
                announce("Hull leak! Select the hammer, aim at the spraying seam and hold LEFT CLICK or E.");
            }
            case WAVE -> {
                int side = eventRandom.nextBoolean() ? -1 : 1;
                activeHazards.add(new WaveHazard(nextHazardId++, dayNumber, side));
                announce("Wave! Move to the " + (side < 0 ? "PORT (left)" : "STARBOARD (right)") + " side and repeatedly jump with SPACE to push it down.");
            }
            case CRATE -> {
                activeHazards.add(new CrateHazard(nextHazardId++, boat.crate()));
                announce("Catch crate loose! Select the hammer and hold LEFT CLICK or E by the crate before your fish wash away.");
            }
            case WIND -> {
                float x = eventRandom.nextBoolean() ? -2.6f : 2.6f;
                float z = eventRandom.nextBoolean() ? -2f : 1.8f;
                List<Tool> tools = java.util.Arrays.stream(Tool.values()).filter(this::toolAvailable).toList();
                if (tools.isEmpty()) return;
                Tool tool = tools.get(windToolRandom.nextInt(tools.size()));
                activeHazards.add(new WindHazard(nextHazardId++, x, z, tool));
                announce("Strong gust coming. Watch where the wind carries your equipment.");
            }
            case HEATWAVE -> {
                activeHazards.add(new HeatwaveHazard(nextHazardId++));
                announce("Intense heat approaching. Stop and rest under the fabric roof when you overheat.");
            }
            case TYPHOON -> {
                activeHazards.add(new TyphoonHazard(nextHazardId++, dayNumber));
                announce("Typhoon rain band! Bucket water out before flooding damages the hull.");
            }
            case SHARK -> spawnSharkPack();
        }
        dog.warn(switch (type) {
            case LEAK -> "Water at a hull seam!";
            case WAVE -> "Move to the indicated side and repeatedly jump to level the boat!";
            case CRATE -> "Your catch crate is loose!";
            case WIND -> "A strong gust is coming!";
            case HEATWAVE -> "The sun is fierce; remember the roof shade!";
            case TYPHOON -> "Heavy rain is coming aboard!";
            case SHARK -> "Sharks are closing in! Each needs two spear hits.";
        });
    }

    /** Small packs share the existing daily hazard cap; every shark owns its own timers/hits. */
    void spawnSharkPack() {
        if(phase!=Phase.PLAYING||dayNumber<2)return;
        long existing=activeHazards.stream().filter(h->h.type()==Hazard.Type.SHARK).count();
        int count=Math.min(2,Math.min(MAX_SHARKS-(int)existing,day().maxHazards()-activeHazards.size()));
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

    private void fail(String reason) {
        clearFishing();
        phase = Phase.FAILED;
        announce(reason);
    }

    private void announce(String text) {
        message = text;
        messageAge = 0f;
        messageSerial++;
    }

    private Dawn snapshotDawn() {
        EnumMap<UpgradeId, Integer> levels = new EnumMap<>(UpgradeId.class);
        for (UpgradeId id : UpgradeId.values()) levels.put(id, upgradeLevel(id));
        return new Dawn(dayNumber, coins(), Map.copyOf(levels), family.history());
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
        boolean completed = phase == Phase.SHOP || phase == Phase.WON;
        Dawn state = completed ? snapshotDawn() : dawn;
        Properties data = new Properties();
        data.setProperty("schema", "2");
        data.setProperty("economy", Integer.toString(settlementEconomy));
        data.setProperty("seed", Long.toString(seed));
        data.setProperty("phase", completed ? phase.name() : Phase.STORY.name());
        data.setProperty("day", Integer.toString(state.day));
        data.setProperty("coins", Integer.toString(state.coins));
        for (UpgradeId id : UpgradeId.values())
            data.setProperty("upgrade." + id.name(), Integer.toString(state.levels.get(id)));
        data.setProperty("family", encodeFamily(state.familyHistory));
        if (completed && settlement != null) {
            data.setProperty("reserved", encodeFish(settlement.reservedFish()));
            data.setProperty("sold", encodeFish(settlement.soldFish()));
            data.setProperty("settlement.balance", Integer.toString(settlement.balance()));
        }
        Path absolute = path.toAbsolutePath();
        Path parent = absolute.getParent();
        if (parent != null) Files.createDirectories(parent);
        Path temporary = absolute.resolveSibling(absolute.getFileName() + ".tmp");
        try (OutputStream stream = Files.newOutputStream(temporary)) {
            data.store(stream, "Fifth Tide - proposal baseline dawn checkpoint v2");
        }
        try {
            Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static GameSession load(Path path) throws IOException {
        Properties data = new Properties();
        try (InputStream stream = Files.newInputStream(path)) { data.load(stream); }
        try {
            if (!"2".equals(required(data, "schema")))
                throw new IllegalArgumentException("This proposal-baseline build needs a version 2 save; begin a new voyage");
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
            session.family.restore(familyHistory);
            session.dawn = session.snapshotDawn();
            session.resetDay();
            if (savedPhase == Phase.SHOP || savedPhase == Phase.WON) {
                List<Fish> reserved = decodeFish(required(data, "reserved"));
                List<Fish> sold = decodeFish(required(data, "sold"));
                int food = reserved.stream().mapToInt(Fish::foodValue).sum();
                FamilyDay familyDay = familyHistory.get(familyHistory.size() - 1);
                if (food != familyDay.provided() || food > familyDay.target())
                    throw new IllegalArgumentException("Settlement and family record disagree");
                if (food < familyDay.target() && !sold.isEmpty())
                    throw new IllegalArgumentException("Fish sold before the family reserve was filled");
                // Completed days keep their original target and nominal PHP income.
                // 1: uniform PHP 100; 2: original rarity prices; 3: halved rarity prices.
                session.settlementEconomy = economy;
                int saleIncome = economy == 1 ? sold.size() * 100
                    : sold.stream().mapToInt(Fish::saleValue).sum() * (economy == 2 ? 2 : 1);
                int balance = bounded(data, "settlement.balance", 0, 10_000_000);
                if (balance < coins) throw new IllegalArgumentException("Invalid settlement balance");
                session.settlement = new Settlement(food >= familyDay.target(), reserved, sold, food,
                    familyDay.target(), saleIncome, balance);
                session.catches.addAll(reserved);
                session.catches.addAll(sold);
                session.phase = savedPhase;
                session.announce(savedPhase == Phase.WON ? "Your five-day voyage is complete."
                    : "Day " + day + " completed. Your purchases are saved; prepare for tomorrow.");
            }
            return session;
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new IOException("This save is invalid or incompatible: " + e.getMessage(), e);
        }
    }

    private static String encodeFish(List<Fish> fish) {
        return String.join(",", fish.stream().map(f -> f.id() + ":" + f.species().name()).toList());
    }

    private static String encodeFamily(List<FamilyDay> history) {
        return String.join(",", history.stream().map(d -> d.day() + ":" + d.target() + ":"
            + d.provided() + ":" + d.shortfall()).toList());
    }

    private static List<FamilyDay> decodeFamily(String text) {
        if (text.isEmpty()) return List.of();
        if (text.length() > 300) throw new IllegalArgumentException("Family history too long");
        List<FamilyDay> result = new ArrayList<>();
        for (String entry : text.split(",")) {
            String[] fields = entry.split(":");
            if (fields.length != 4) throw new IllegalArgumentException("Malformed family history");
            result.add(new FamilyDay(Integer.parseInt(fields[0]), Integer.parseInt(fields[1]),
                Integer.parseInt(fields[2]), Integer.parseInt(fields[3])));
        }
        return List.copyOf(result);
    }

    private static List<Fish> decodeFish(String text) {
        if (text.isEmpty()) return List.of();
        if (text.length() > 20000) throw new IllegalArgumentException("Catch list too long");
        List<Fish> fish = new ArrayList<>();
        for (String entry : text.split(",")) {
            String[] fields = entry.split(":");
            if (fields.length != 2) throw new IllegalArgumentException("Malformed fish entry");
            int id = Integer.parseInt(fields[0]);
            if (id < 1) throw new IllegalArgumentException("Invalid fish id");
            fish.add(new Fish(id, Fish.Species.valueOf(fields[1])));
        }
        return List.copyOf(fish);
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
    private record Dawn(int day, int coins, Map<UpgradeId, Integer> levels, List<FamilyDay> familyHistory) {}

    private static final class Spot {
        final int id;
        final int position;
        final float lifetime;
        float remaining;
        boolean locked;

        Spot(int id, int position, float lifetime) {
            this.id = id;
            this.position = position;
            this.lifetime = lifetime;
            remaining = lifetime;
        }

        float x() { return SPOT_POSITIONS[position][0]; }
        float z() { return SPOT_POSITIONS[position][1]; }
    }
}
