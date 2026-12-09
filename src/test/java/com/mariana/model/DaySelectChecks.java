package com.mariana.model;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;

/** Day select: a story can start at any Day, earlier days played as a typical fair run, one save slot. */
public final class DaySelectChecks {
    private DaySelectChecks() {}

    public static void verify() throws Exception {
        fairCatches();
        dayOneIsANewGame();
        for (long seed = 0; seed < 40; seed++) for (int day = 2; day <= 5; day++) fairHistory(seed, day);
        sameHistoryForEverySeed();
        pinnedHistory();
        evenings();
        singleSlotOverwrite();
        expect(() -> GameSession.startStory(1, 0));
        expect(() -> GameSession.startStory(1, 6));
        expect(() -> GameSession.startStoryEvening(1, 5));
    }

    private static void fairCatches() {
        for (int day = 1; day <= 5; day++) {
            List<Fish.Species> fish = GameSession.fairCatch(day);
            check(fish.size() == DayConfig.forDay(day).typicalCatch(), "Day " + day + " fair catch meets its catch goal");
            Fish.Species story = Ocean.storyCatch(day);
            for (Fish.Species species : fish)
                check(species == story || Ocean.storySpeciesWeights(day).containsKey(species),
                    "Day " + day + " fair catch only holds fish that day's ocean holds");
            check(story == null || fish.stream().filter(s -> s == story).count() >= 1, "Day " + day + " lands its story fish");
        }
        check(counts(GameSession.fairCatch(1)).equals(Map.of(Fish.Species.SARDINE, 3, Fish.Species.ROUND_SCAD, 2)),
            "Day 1 fair catch is pinned");
        check(counts(GameSession.fairCatch(3)).equals(Map.of(Fish.Species.SARDINE, 5, Fish.Species.ROUND_SCAD, 4,
            Fish.Species.MACKEREL, 2, Fish.Species.FLYING_FISH, 2, Fish.Species.TREVALLY, 1, Fish.Species.TUNA, 1)),
            "Day 3 fair catch is pinned: " + counts(GameSession.fairCatch(3)));
        check(counts(GameSession.fairCatch(4)).equals(Map.of(Fish.Species.SARDINE, 6, Fish.Species.ROUND_SCAD, 5,
            Fish.Species.MACKEREL, 3, Fish.Species.FLYING_FISH, 2, Fish.Species.TREVALLY, 2, Fish.Species.TUNA, 1,
            Fish.Species.UNIDENTIFIED, 1)), "Day 4 fair catch is pinned: " + counts(GameSession.fairCatch(4)));
    }

    private static void dayOneIsANewGame() throws IOException {
        check(saved(GameSession.startStory(91, 1)).equals(saved(new GameSession(91))), "Day 1 is a plain new story");
    }

    private static void fairHistory(long seed, int day) throws IOException {
        GameSession game = GameSession.startStory(seed, day);
        String at = " (seed " + seed + ", Day " + day + ")";
        check(game.dayNumber() == day && game.phase() == GameSession.Phase.STORY, "Starts at the dawn of the Day" + at);
        check(!game.morningPlayed() && game.morning() == null && game.catchCount() == 0, "The Morning is still to play" + at);
        check(!game.practiceMode() && !game.endlessMode(), "A story, not a practice stage or endless run" + at);
        List<FamilyDay> history = game.family().history();
        check(history.size() == day - 1 && game.family().allDaysFed(), "Every earlier day fed the family" + at);
        int income = 0, landed = 0;
        FamilyDay previous = null;
        check(game.family().unpaidBills() == 0, "A fair run paid every bill" + at);
        for (int earlier = 1; earlier < day; earlier++) {
            FamilyDay fed = history.get(earlier - 1);
            Household.Need need = Household.forDay(earlier, previous, 0);
            check(fed.day() == earlier && fed.byWeight() && fed.target() == need.foodGrams() && fed.provided() >= fed.target(),
                "Day " + earlier + " met its family provision" + at);
            List<Fish.Species> species = GameSession.fairCatch(earlier);
            landed += species.size();
            // The family keeps the suggested cheapest cover (and Day 3's tuna); the rest is sold, then the bills paid.
            List<Fish> fish = new java.util.ArrayList<>();
            for (Fish.Species s : species) fish.add(new Fish(fish.size() + 1, s));
            var mustKeep = earlier == 3 ? java.util.Set.of(fish.stream().filter(f -> f.species() == Fish.Species.TUNA).findFirst().orElseThrow().id())
                : java.util.Set.<Integer>of();
            var kept = SettlementPlanner.suggestKeep(fish, need.foodGrams(), mustKeep);
            check(fish.stream().filter(f -> kept.contains(f.id())).mapToInt(Fish::grams).sum() == fed.provided(),
                "Day " + earlier + " kept the suggested fish" + at);
            income += fish.stream().filter(f -> !kept.contains(f.id())).mapToInt(Fish::saleValue).sum() - need.bills();
            previous = fed;
        }
        int spent = 0;
        for (UpgradeId id : UpgradeId.values())
            for (int level = 0; level < game.upgradeLevel(id); level++) spent += id.costAtLevel(level);
        check(game.coins() + spent == income, "Balance is the earlier days' sales less purchases" + at);
        for (UpgradeOffer offer : game.upgrades())
            check(offer.level() >= offer.maxLevel() || offer.cost() > game.coins(),
                "The last evening left nothing affordable unbought" + at);
        check(game.catchLog().entries().stream().mapToInt(CatchLog.Entry::count).sum() == landed,
            "The notebook holds every earlier fish" + at);
        check(game.catchLog().discoveries() == 0, "No discovery banner is pending at dawn" + at);
        for (CatchLog.Entry entry : game.catchLog().entries())
            check(entry.firstDay() >= 1 && entry.firstDay() < day, "Notebook first days are earlier days" + at);
        check(game.tunaCaughtOnDayThree() == (day > 3), "Tuna for Vincent was caught on Day 3" + at);
        check((game.catchLog().entry(Fish.Species.UNIDENTIFIED) != null) == (day > 4),
            "The fish without a name is in the notebook after Day 4" + at);
        String first = saved(game);
        check(first.equals(saved(GameSession.startStory(seed, day))), "Deterministic for a seed" + at);
        GameSession loaded = reload(game);
        check(saved(loaded).equals(first), "A reload is the same dawn" + at);
        check(loaded.wakeForMorning() && loaded.morning() != null, "The day opens on its Morning" + at);
        GameSession retry = GameSession.startStory(seed, day);
        retry.startDay();
        retry.retryDay();
        check(retry.family().history().equals(history) && retry.coins() == game.coins(), "Retry keeps the fair history" + at);
    }

    /** Skipped days use one family target, so the seed never changes what a player starts with. */
    private static void sameHistoryForEverySeed() {
        for (int day = 2; day <= 5; day++) {
            String first = null;
            for (long seed = 0; seed < 200; seed++) {
                GameSession game = GameSession.startStory(seed, day);
                StringBuilder history = new StringBuilder("PHP " + game.coins());
                for (UpgradeId id : UpgradeId.values()) history.append(' ').append(id).append('=').append(game.upgradeLevel(id));
                history.append(' ').append(game.family().history());
                if (first == null) first = history.toString();
                check(first.equals(history.toString()), "Day " + day + " history is the same for seed " + seed + ": " + history + " vs " + first);
            }
        }
    }

    /** The values the owner was told about, for the agent seed. */
    private static void pinnedHistory() {
        GameSession day5 = GameSession.startStory(72831L, 5);
        Map<UpgradeId, Integer> levels = new EnumMap<>(UpgradeId.class);
        for (UpgradeId id : UpgradeId.values()) levels.put(id, day5.upgradeLevel(id));
        int spent = 0;
        for (UpgradeId id : UpgradeId.values())
            for (int level = 0; level < day5.upgradeLevel(id); level++) spent += id.costAtLevel(level);
        check(spent > 0 && levels.get(UpgradeId.CRATE) == 0, "Day 5 arrives with bought upgrades, never the retired crate");
        // Re-pinned for the per-kilo economy with bills (was PHP 450 and pump 2 under whole-fish prices).
        check(day5.coins() == 643 && levels.equals(Map.of(UpgradeId.ROD, 1, UpgradeId.HULL, 1, UpgradeId.PUMP, 1,
            UpgradeId.CRATE, 0, UpgradeId.ROOF, 1)), "Day 5 for every seed: PHP 643, rod 1, hull 1, pump 1, roof 1");
        GameSession day3 = GameSession.startStory(72831L, 3);
        boolean noUpgrades = java.util.Arrays.stream(UpgradeId.values()).allMatch(id -> day3.upgradeLevel(id) == 0);
        check(day3.coins() == 189 && noUpgrades, "Day 3 for every seed: PHP 189, nothing affordable yet (was PHP 50, pump 1)");
        check(day5.catchLog().entries().size() == 7, "Day 5 notebook has all six fish and the unnamed one");
    }

    private static void evenings() {
        for (int day = 1; day <= 4; day++) {
            GameSession evening = GameSession.startStoryEvening(7, day);
            check(evening.dayNumber() == day && evening.phase() == GameSession.Phase.SHOP, "Day " + day + " evening");
            check(evening.family().history().size() == day && evening.family().allDaysFed(), "Day " + day + " evening fed the family");
            check(evening.catchCount() == DayConfig.forDay(day).typicalCatch(), "Day " + day + " evening keeps its fair catch");
            evening.reachShore();
            check(evening.ashore() != null, "Day " + day + " evening can step ashore");
        }
    }

    private static void singleSlotOverwrite() throws IOException {
        Path folder = Files.createTempDirectory("day-select-");
        Path save = folder.resolve("save.properties");
        try {
            GameSession late = GameSession.startStoryEvening(5, 3);
            late.save(save);
            Properties before = properties(save);
            check(before.containsKey("completedScenes") && before.containsKey("tunaCaughtOnDayThree"), "Late save has evening state");
            GameSession.startStory(8, 2).save(save);
            Properties after = properties(save);
            check(!after.containsKey("completedScenes") && !after.containsKey("tunaCaughtOnDayThree")
                && !after.containsKey("reserved") && !after.containsKey("morningPlayed"), "Nothing of the old story is left");
            GameSession loaded = GameSession.load(save);
            check(loaded.dayNumber() == 2 && loaded.seed() == 8 && loaded.family().history().size() == 1, "The new story replaced the old one");
            try (Stream<Path> files = Files.list(folder)) {
                check(files.map(p -> p.getFileName().toString()).toList().equals(List.of("save.properties")), "One save slot, no extra files");
            }
        } finally {
            try (Stream<Path> files = Files.list(folder)) { for (Path p : files.toList()) Files.deleteIfExists(p); }
            Files.deleteIfExists(folder);
        }
    }

    private static Map<Fish.Species, Integer> counts(List<Fish.Species> fish) {
        Map<Fish.Species, Integer> result = new EnumMap<>(Fish.Species.class);
        for (Fish.Species species : fish) result.merge(species, 1, Integer::sum);
        return result;
    }

    private static GameSession reload(GameSession game) throws IOException {
        Path file = Files.createTempFile("day-select-", ".properties");
        try { game.save(file); return GameSession.load(file); }
        finally { Files.deleteIfExists(file); }
    }

    /** The saved checkpoint, without the timestamp comment. */
    private static String saved(GameSession game) throws IOException {
        Path file = Files.createTempFile("day-select-", ".properties");
        try {
            game.save(file);
            return new java.util.TreeMap<>(properties(file)).toString();
        } finally { Files.deleteIfExists(file); }
    }

    private static Properties properties(Path file) throws IOException {
        Properties data = new Properties();
        try (InputStream in = Files.newInputStream(file)) { data.load(in); }
        return data;
    }

    private static void expect(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Expected IllegalArgumentException");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
