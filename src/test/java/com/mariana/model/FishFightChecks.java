package com.mariana.model;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;

/** Species pick their fights, size sets how long they last and what they sell for, and records survive saves. */
public final class FishFightChecks {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void verify() throws Exception {
        speciesPickTheirFights();
        everyFightIsPolymorphic();
        sizeScalesFights();
        tunaRuns();
        weightsRollAndPrice();
        everyFightLandsAcrossSizes();
        sessionLandsWeighedFish();
        catchLogKeepsRecords();
        savesKeepWeightsAndLoadOldFish();
    }

    private static void speciesPickTheirFights() {
        check(FishingChallenge.REACTION_KEYS.stream().map(FishingChallenge.Control::label)
            .reduce("", String::concat).equals("ASDFGHJKL"), "Reaction keys are letters only, no layout-dependent punctuation");
        check(Fish.Species.SARDINE.fight().usual() == FishingChallenge.Mode.SINGLE_TAP, "Sardines are a quick single tap");
        check(Fish.Species.TUNA.fight().usual() == FishingChallenge.Mode.TENSION && Fish.Species.TUNA.fight().runs() == 1f,
            "Tuna fight on line tension with long runs");
        check(Fish.Species.FLYING_FISH.fight().modes().containsAll(List.of(FishingChallenge.Mode.RHYTHM, FishingChallenge.Mode.TIMING)),
            "Flying fish leap: rhythm and timing");
        var reachable = EnumSet.noneOf(FishingChallenge.Mode.class);
        for (Fish.Species species : Fish.Species.active()) reachable.addAll(species.fight().modes());
        reachable.addAll(Fish.Species.UNIDENTIFIED.fight().modes());
        check(reachable.size() == FishingChallenge.Mode.values().length - 1, "Every fight mode belongs to some species in play");

        Random random = new Random(27);
        for (Fish.Species species : Fish.Species.values()) {
            var counts = new EnumMap<FishingChallenge.Mode, Integer>(FishingChallenge.Mode.class);
            for (int i = 0; i < 10000; i++) counts.merge(species.fight().pick(random), 1, Integer::sum);
            check(counts.keySet().equals(EnumSet.copyOf(species.fight().modes())), species + " gives only and all its own fights");
            int usual = counts.get(species.fight().usual());
            check(species.fight().sometimes().isEmpty() ? usual == 10000 : Math.abs(usual - 7000) < 250,
                species + " gives its usual fight seven times in ten");
        }
    }

    private static void everyFightIsPolymorphic() {
        for (FishingChallenge.Mode mode : FishingChallenge.Mode.values()) {
            if (mode == FishingChallenge.Mode.NONE) continue;
            FishingChallenge challenge = FishingChallenge.of(mode, 0, 3);
            check(challenge.mode() == mode && challenge.getClass() != FishingChallenge.class, mode + " has its own fight class");
            check(!challenge.instruction().isEmpty(), mode + " explains itself");
        }
        check(FishingChallenge.of(FishingChallenge.Mode.TENSION, 0, 0) instanceof TensionChallenge
            && FishingChallenge.of(FishingChallenge.Mode.FINE_TENSION, 0, 0) instanceof TensionChallenge, "Both tension modes share the tension class");
        try { FishingChallenge.of(FishingChallenge.Mode.NONE, 0, 0); throw new AssertionError("NONE is not a fight"); }
        catch (IllegalArgumentException expected) { }
        try { FishingChallenge.of(FishingChallenge.Mode.MASH, 0, 0, 2f, 0f); throw new AssertionError("Effort is bounded"); }
        catch (IllegalArgumentException expected) { }
    }

    private static void sizeScalesFights() {
        float small = Fish.Species.MACKEREL.effort(Fish.Species.MACKEREL.minGrams());
        float typical = Fish.Species.MACKEREL.effort(Fish.Species.MACKEREL.typicalGrams());
        float big = Fish.Species.MACKEREL.effort(Fish.Species.MACKEREL.maxGrams());
        check(Math.abs(small - .7f) < 1e-4 && Math.abs(typical - 1f) < .01f && Math.abs(big - 1.3f) < 1e-4, "Effort spans .7 to 1.3 with typical at 1");

        check(FishingChallenge.of(FishingChallenge.Mode.MASH, 0, 0).view().requiredPresses() == 6, "A typical fish keeps today's six clicks");
        check(FishingChallenge.of(FishingChallenge.Mode.MASH, 0, 0, 1.3f, 0).view().requiredPresses() == 8
            && FishingChallenge.of(FishingChallenge.Mode.MASH, 0, 0, .7f, 0).view().requiredPresses() == 4, "Bigger fish need more clicks");
        check(FishingChallenge.of(FishingChallenge.Mode.ALTERNATE, 0, 0).view().requiredPresses() == 8
            && FishingChallenge.of(FishingChallenge.Mode.ALTERNATE, 0, 0, 1.3f, 0).view().requiredPresses() == 10, "Bigger fish dart more");
        check(FishingChallenge.of(FishingChallenge.Mode.RHYTHM, 0, 0).view().beats().equals(List.of(.2f, .4f, .6f, .8f))
            && FishingChallenge.of(FishingChallenge.Mode.RHYTHM, 0, 0, 1.3f, 0).view().beats().size() == 5
            && FishingChallenge.of(FishingChallenge.Mode.RHYTHM, 0, 0, .7f, 0).view().beats().size() == 3, "Bigger fish leap more often");
        var typicalBand = FishingChallenge.of(FishingChallenge.Mode.TIMING, 0, 0).view();
        var bigBand = FishingChallenge.of(FishingChallenge.Mode.TIMING, 0, 0, 1.3f, 0).view();
        check(Math.abs(typicalBand.targetStart() - .38f) < 1e-5 && Math.abs(typicalBand.targetEnd() - .65f) < 1e-5, "A typical fish keeps today's band");
        check(bigBand.targetEnd() - bigBand.targetStart() < typicalBand.targetEnd() - typicalBand.targetStart()
            && bigBand.requiredPresses() == 2, "A big fish narrows the band and needs two hits");
        FishingChallenge twoHits = FishingChallenge.of(FishingChallenge.Mode.TIMING, 0, 0, 1.3f, 0);
        float centre = (bigBand.targetStart() + bigBand.targetEnd()) * .5f;
        twoHits.update(centre);
        check(twoHits.press(FishingChallenge.Control.USE) == FishingChallenge.Outcome.WAITING
            && twoHits.press(FishingChallenge.Control.USE) == FishingChallenge.Outcome.WAITING
            && twoHits.view().presses() == 1, "A double-click in one pass counts once");
        for (int i = 0; i < 100; i++) twoHits.update(.02f); // one full swing out of the band and back
        check(twoHits.press(FishingChallenge.Control.USE) == FishingChallenge.Outcome.WON, "The second pass lands the fish");
        check(FishingChallenge.of(FishingChallenge.Mode.SINGLE_TAP, 0, 0, 1.3f, 0).view().duration()
            < FishingChallenge.of(FishingChallenge.Mode.SINGLE_TAP, 0, 0).view().duration(), "A big fish gives less time for one tap");
    }

    private static void tunaRuns() {
        TensionChallenge tuna = (TensionChallenge) FishingChallenge.of(FishingChallenge.Mode.TENSION, 0, 0, 1f, 1f);
        TensionChallenge calm = (TensionChallenge) FishingChallenge.of(FishingChallenge.Mode.TENSION, 0, 0, 1f, 0f);
        float during = TensionChallenge.RUN_START + .1f, between = .5f;
        check(tuna.runSpeed(during) > 0 && tuna.pull(during, 1) == 1f, "A tuna run strips line at full pull");
        check(tuna.runSpeed(between) == 0 && calm.runSpeed(during) == 0, "No run between runs or from a calm fish");
        check(tuna.instruction().contains("runs"), "Tuna fights tell the player to ease off on runs");
        tuna.step(during, during, 1f, false, new FishingRod());
        check(tuna.view().running(), "The fight view shows the run so the HUD can cue it");
        FishingRod rod = new FishingRod();
        TensionChallenge heavy = (TensionChallenge) FishingChallenge.of(FishingChallenge.Mode.TENSION, 0, 0, 1.3f, 0f);
        check(heavy.reelSpeed(rod) < calm.reelSpeed(rod), "A heavy fish gives line more slowly");
    }

    private static void weightsRollAndPrice() {
        Random random = new Random(5);
        for (Fish.Species species : Fish.Species.values()) {
            long total = 0; int big = 0;
            for (int i = 0; i < 4000; i++) {
                int grams = species.rollGrams(random);
                check(grams >= species.minGrams() && grams <= species.maxGrams(), species + " weight stays in range");
                total += grams;
                if (species.sizeFactor(grams) >= .85f) big++;
            }
            double mean = total / 4000.0;
            check(Math.abs(mean - species.typicalGrams()) < (species.maxGrams() - species.minGrams()) * .06, species + " averages near typical");
            check(big > 80 && big < 400, species + " has a few big ones (" + big + ")");
        }
        Fish typical = new Fish(1, Fish.Species.TUNA);
        Fish heavy = new Fish(2, Fish.Species.TUNA, Fish.Species.TUNA.maxGrams());
        check(typical.grams() == Fish.Species.TUNA.typicalGrams() && typical.saleValue() == Fish.Species.TUNA.saleValue(),
            "A legacy fish is typical weight and keeps its old price");
        check(heavy.saleValue() > typical.saleValue() && heavy.sizeFactor() == 1f, "Bigger fish sell for more");
        check(new Fish(3, Fish.Species.SARDINE, 80).weightLabel().equals("80 g") && heavy.weightLabel().equals("4.0 kg"), "Weights read as g or kg");
        try { new Fish(4, Fish.Species.SARDINE, 9000); throw new AssertionError("Out-of-range weight"); }
        catch (IllegalArgumentException expected) { }
    }

    private static void everyFightLandsAcrossSizes() {
        for (FishingChallenge.Mode mode : FishingChallenge.Mode.values()) {
            if (mode == FishingChallenge.Mode.NONE) continue;
            for (float size : new float[] {0f, .5f, 1f}) {
                Ocean ocean = new Ocean(27);
                FishingLine line = biteLine(ocean);
                Fish.Species species = line.view().species();
                int grams = Math.round(species.minGrams() + size * (species.maxGrams() - species.minGrams()));
                check(line.hook(mode, 0, grams), "Hook " + mode);
                check(line.view().grams() == grams, "The view shows the hooked fish's weight");
                float seconds = 0;
                for (int i = 0; i < 3000 && line.view().state() == FishingState.HOOKED; i++) {
                    drive(line); ocean.update(.02f); line.update(.02f); seconds += .02f;
                }
                Fish landed = line.takeCatch();
                check(landed != null && landed.grams() == grams, mode + " lands a " + Fish.weightLabel(grams) + " fish (" + seconds + " s)");
            }
        }
        // Bigger tuna take longer on the same line.
        check(tensionSeconds(0f) < tensionSeconds(1f), "A heavy tuna takes longer to land than a light one");
    }

    private static float tensionSeconds(float size) {
        Ocean ocean = new Ocean(27);
        FishingLine line = biteLine(ocean);
        Fish.Species species = line.view().species();
        int grams = Math.round(species.minGrams() + size * (species.maxGrams() - species.minGrams()));
        line.hook(FishingChallenge.Mode.TENSION, 0, grams);
        float seconds = 0;
        for (int i = 0; i < 3000 && line.view().state() == FishingState.HOOKED; i++) {
            drive(line); line.update(.02f); seconds += .02f;
        }
        check(line.takeCatch() != null, "Tension fixture lands its fish");
        return seconds;
    }

    private static void drive(FishingLine line) {
        FishingView fish = line.view();
        FishingChallenge.View challenge = fish.challenge();
        switch (challenge.mode()) {
            case TENSION, FINE_TENSION -> line.reel(fish.tension() < (challenge.targetStart() + challenge.targetEnd()) * .5f);
            case MASH, SINGLE_TAP, RANDOM_KEY, ALTERNATE -> line.press(challenge.nextInput());
            case TIMING -> {
                float centre = (challenge.targetStart() + challenge.targetEnd()) * .5f;
                if (Math.abs(challenge.marker() - centre) < .03f) line.press(challenge.nextInput());
            }
            case RHYTHM -> {
                if (challenge.beats().stream().anyMatch(beat -> Math.abs(challenge.marker() - beat) <= challenge.beatTolerance() * .5f))
                    line.press(challenge.nextInput());
            }
            default -> { }
        }
    }

    private static FishingLine biteLine(Ocean ocean) {
        FishView fish = ocean.fish().get(0);
        float originZ = Math.max(BoatDeck.MIN_Z, Math.min(BoatDeck.ENGINE_Z - BoatDeck.ENGINE_HALF_Z - .04f, fish.z()));
        float distance = (float) Math.hypot(fish.x(), fish.z() - originZ);
        FishingLine line = new FishingLine(ocean, new FishingRod());
        check(line.begin(0, originZ), "Fixture starts a cast");
        line.update((distance - 4.5f) / 7f * 1.2f);
        check(line.release(fish.x(), -.3f, fish.z() - originZ, true), "Fixture casts at a fish");
        for (int i = 0; i < 400 && line.view().state() != FishingState.BITE; i++) { ocean.update(.02f); line.update(.02f); }
        check(line.view().state() == FishingState.BITE, "Fixture gets a bite");
        return line;
    }

    private static void sessionLandsWeighedFish() {
        GameSession game = new GameSession(91);
        game.startDay();
        var seen = new EnumMap<Fish.Species, EnumSet<FishingChallenge.Mode>>(Fish.Species.class);
        for (int attempt = 0; attempt < 24; attempt++) {
            FishView target = game.fish().get(0);
            check(castNear(game, target.id()), "Session casts");
            for (int i = 0; i < 300 && game.fishing().state() != FishingState.HOOKED; i++) game.tick(.05f, 0, .4f, true);
            check(game.fishing().state() == FishingState.HOOKED, "Session hooks a fish");
            Fish.Species species = game.fishing().species();
            FishingChallenge.Mode mode = game.fishing().challenge().mode();
            check(species.fight().modes().contains(mode), species + " fights with its own modes, not " + mode);
            check(species.validGrams(game.fishing().grams()), "The hooked fish has a weight in its species range");
            seen.computeIfAbsent(species, s -> EnumSet.noneOf(FishingChallenge.Mode.class)).add(mode);
            game.cancelFishing();
        }
        check(seen.values().stream().anyMatch(modes -> modes.size() > 1), "A species sometimes gives its rarer fight");
    }

    private static boolean castNear(GameSession game, int id) {
        FishView f = game.fish().stream().filter(v -> v.id() == id).findFirst().orElse(null);
        if (f == null) return false;
        float z = Math.max(BoatDeck.MIN_Z, Math.min(BoatDeck.ENGINE_Z - BoatDeck.ENGINE_HALF_Z - .04f, f.z()));
        if (!game.beginCast(0, z, BoatDeck.shade(0, z))) return false;
        float d = (float) Math.hypot(f.x(), f.z() - z);
        game.tick(Math.max(.001f, (d - 4.5f) / 7f * 1.2f), 0, z, BoatDeck.shade(0, z));
        return game.releaseCast(f.x(), -.3f, f.z() - z, true);
    }

    private static void catchLogKeepsRecords() {
        CatchLog log = new CatchLog();
        check(log.record(new Fish(1, Fish.Species.TUNA, 2000), 3), "First tuna is a discovery");
        check(!log.record(new Fish(2, Fish.Species.TUNA, 3500), 3) && log.entry(Fish.Species.TUNA).recordGrams() == 3500, "A heavier tuna sets the record");
        log.record(new Fish(3, Fish.Species.TUNA, 1500), 4);
        CatchLog.Entry tuna = log.entry(Fish.Species.TUNA);
        check(tuna.recordGrams() == 3500 && tuna.count() == 3 && tuna.firstDay() == 3, "A lighter tuna counts but keeps the record");
        log.record(Fish.Species.SARDINE, 0);
        check(log.entry(Fish.Species.SARDINE).recordGrams() == 0, "Fish from before weights have no record");
        try { new CatchLog.Entry(Fish.Species.SARDINE, 1, 1, 9000); throw new AssertionError("Record out of range"); }
        catch (IllegalArgumentException expected) { }
    }

    private static void savesKeepWeightsAndLoadOldFish() throws Exception {
        Path file = Files.createTempFile("mariana-weights", ".properties");
        try {
            GameSession game = new GameSession(91);
            game.startDay();
            for (int i = 0; i < 3; i++) {
                FishView target = game.fish().get(0);
                check(castNear(game, target.id()), "Save fixture casts");
                for (int t = 0; t < 300 && game.fishing().state() != FishingState.HOOKED; t++) game.tick(.05f, 0, .4f, true);
                for (int t = 0; t < 3000 && game.fishing().state() == FishingState.HOOKED; t++) {
                    FishingView fish = game.fishing();
                    FishingChallenge.View challenge = fish.challenge();
                    switch (challenge.mode()) {
                        case TENSION, FINE_TENSION -> game.setFishingHeld(fish.tension() < (challenge.targetStart() + challenge.targetEnd()) * .5f);
                        case MASH, SINGLE_TAP, RANDOM_KEY, ALTERNATE -> game.pressFishingControl(challenge.nextInput());
                        case TIMING -> { if (Math.abs(challenge.marker() - (challenge.targetStart() + challenge.targetEnd()) * .5f) < .03f) game.pressFishingControl(challenge.nextInput()); }
                        case RHYTHM -> { if (challenge.beats().stream().anyMatch(b -> Math.abs(challenge.marker() - b) <= challenge.beatTolerance() * .5f)) game.pressFishingControl(challenge.nextInput()); }
                        default -> { }
                    }
                    game.tick(.02f, 0, .4f, true);
                }
            }
            check(game.catchCount() == 3, "Save fixture lands three fish");
            List<Fish> caught = List.copyOf(game.catches());
            check(game.finishDay(), "Day ends");
            while (game.phase() != GameSession.Phase.SHOP && game.phase() != GameSession.Phase.WON) game.tick(.1f, 0, .4f, true);
            game.save(file);
            String saved = Files.readString(file);
            check(saved.contains("schema=4"), "Weights save as schema 4");
            GameSession loaded = GameSession.load(file);
            var loadedGrams = loaded.catches().stream().map(Fish::grams).sorted().toList();
            check(loadedGrams.equals(caught.stream().map(Fish::grams).sorted().toList()), "Saved fish keep their weights");
            for (Fish fish : caught)
                check(loaded.catchLog().entry(fish.species()).recordGrams() >= fish.grams(), "The catch log record survives the save");

            // A schema-3 save with two-field fish and three-field log entries still loads, as typical-weight fish.
            String legacy = saved.replace("schema=4", "schema=3")
                .replaceAll("(\\d+\\\\:[A-Z_]+)\\\\:\\d+", "$1")
                .replaceAll("([A-Z_]+\\\\:\\d+\\\\:\\d+)\\\\:\\d+", "$1");
            Files.writeString(file, legacy);
            // Schema 3 counted the family's food in whole fish: here all three fed the family.
            java.util.Properties data = new java.util.Properties();
            try (var in = Files.newInputStream(file)) { data.load(in); }
            String all = String.join(",", java.util.stream.Stream.of(data.getProperty("reserved"), data.getProperty("sold"))
                .filter(v -> !v.isEmpty()).toList());
            data.setProperty("economy", "3");
            data.setProperty("family", "1:3:3:0");
            data.setProperty("reserved", all);
            data.setProperty("sold", "");
            data.remove("settlement.billsDue"); data.remove("settlement.billsPaid");
            try (var out = Files.newOutputStream(file)) { data.store(out, "schema-3 fixture"); }
            GameSession old = GameSession.load(file);
            for (Fish fish : old.catches()) check(fish.grams() == fish.species().typicalGrams(), "Old fish load at typical weight");
            for (CatchLog.Entry entry : old.catchLog().entries()) check(entry.recordGrams() == 0, "Old log entries load with no record");
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
