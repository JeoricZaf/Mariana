package com.mariana.model;

import java.util.Locale;
import java.util.Random;

import static com.mariana.model.FishingChallenge.Mode.*;

/** One landed fish. Weight is in grams; a fish saved before weights existed is a typical one of its species. */
public record Fish(int id, Species species, int grams) {
    public enum Species {
        // Keep these persisted names for existing schema-2 saves; new species are appended.
        // name, rarity, PHP per fish before weights (old saves only), PHP per kg, lightest and heaviest grams, fight
        SMALL("Silver sprat", "Common", 50, 120, 15, 45, FishFight.of(SINGLE_TAP, 0f, MASH)),
        MEDIUM("Reef bream", "Uncommon", 100, 200, 200, 700, FishFight.of(ALTERNATE, 0f, TENSION)),
        LARGE("Golden trevally", "Rare", 250, 260, 600, 2500, FishFight.of(TENSION, .6f, ALTERNATE)),
        SARDINE("Sardine / Tamban", "Common", 50, 120, 40, 140, FishFight.of(SINGLE_TAP, 0f, TIMING)),
        ANCHOVY("Striped anchovy", "Common", 50, 120, 10, 30, FishFight.of(SINGLE_TAP, 0f, MASH)),
        MACKEREL("Mackerel / Alumahan", "Uncommon", 100, 200, 200, 700, FishFight.of(ALTERNATE, 0f, MASH, RANDOM_KEY)),
        SNAPPER("Coral snapper", "Uncommon", 100, 220, 300, 1500, FishFight.of(TENSION, 0f, ALTERNATE)),
        ROUND_SCAD("Round scad / Galunggong", "Common", 50, 160, 80, 260, FishFight.of(MASH, 0f, RANDOM_KEY, SINGLE_TAP)),
        FLYING_FISH("Flying fish", "Uncommon", 100, 180, 150, 450, FishFight.of(RHYTHM, 0f, TIMING)),
        TREVALLY("Trevally / Talakitok", "Rare", 250, 260, 600, 2500, FishFight.of(TENSION, .6f, ALTERNATE)),
        TUNA("Tuna", "Rare", 250, 300, 1000, 4000, FishFight.of(TENSION, 1f, FINE_TENSION)),
        UNIDENTIFIED("???", "Rare", 250, 200, 800, 2600, FishFight.of(FINE_TENSION, .4f, RHYTHM));

        public static java.util.List<Species> active() {
            return java.util.List.of(SARDINE, ROUND_SCAD, MACKEREL, FLYING_FISH, TREVALLY, TUNA);
        }

        /** Chance in 100 that a catch is one of the biggest of its kind. */
        static final int BIG_ONE_IN_HUNDRED = 4;

        private final String name;
        private final String rarity;
        private final int legacyPrice;
        private final int pricePerKg;
        private final int minGrams, maxGrams;
        private final FishFight fight;

        Species(String name, String rarity, int legacyPrice, int pricePerKg, int minGrams, int maxGrams, FishFight fight) {
            this.name = name;
            this.rarity = rarity;
            this.legacyPrice = legacyPrice;
            this.pricePerKg = pricePerKg;
            this.minGrams = minGrams;
            this.maxGrams = maxGrams;
            this.fight = fight;
        }

        public String rarity() { return rarity; }
        public String displayName() { return name; }
        /** PHP per fish under the old rarity prices; only reloading days settled before weights uses it. */
        public int legacyPrice() { return legacyPrice; }
        public int pricePerKg() { return pricePerKg; }
        /** PHP for a typical-weight fish. */
        public int saleValue() { return saleValue(typicalGrams()); }
        public int minGrams() { return minGrams; }
        public int maxGrams() { return maxGrams; }
        /** Halfway between the lightest and heaviest; legacy fish without a weight are this heavy. */
        public int typicalGrams() { return (minGrams + maxGrams) / 2; }
        public FishFight fight() { return fight; }
        public float hookWindowMultiplier() { return this == SMALL ? 1.08f : this == LARGE || this == TREVALLY || this == TUNA ? .90f : 1f; }

        /** PHP for a fish of this weight at the species' price per kilo. */
        public int saleValue(int grams) {
            return Math.max(1, Math.round(pricePerKg * grams / 1000f));
        }

        /** 0 for the lightest fish of the species, 1 for the heaviest. */
        public float sizeFactor(int grams) {
            return Math.max(0f, Math.min(1f, (grams - minGrams) / (float) (maxGrams - minGrams)));
        }

        /** Fight effort: .7 for the lightest, 1 for a typical fish, 1.3 for the heaviest. */
        public float effort(int grams) {
            return FishingChallenge.MIN_EFFORT + (FishingChallenge.MAX_EFFORT - FishingChallenge.MIN_EFFORT) * sizeFactor(grams);
        }

        /** Most fish land near typical weight; a few are among the biggest of their kind. */
        int rollGrams(Random random) {
            float size = random.nextInt(100) < BIG_ONE_IN_HUNDRED
                ? .85f + .15f * random.nextFloat()
                : (float) Math.max(0, Math.min(1, .5 + random.nextGaussian() * .17));
            return Math.round(minGrams + size * (maxGrams - minGrams));
        }

        boolean validGrams(int grams) { return grams >= minGrams && grams <= maxGrams; }
    }

    public Fish {
        if (species == null) throw new IllegalArgumentException("Fish needs a species");
        if (!species.validGrams(grams)) throw new IllegalArgumentException("Fish weight outside its species range");
    }

    /** A typical fish of the species, as saved before weights existed. */
    public Fish(int id, Species species) {
        this(id, species, species == null ? 0 : species.typicalGrams());
    }

    public String name() { return species.displayName(); }
    /** Food for the family is the fish's weight in grams. */
    public int foodValue() { return grams; }
    public int saleValue() { return species.saleValue(grams); }
    public float sizeFactor() { return species.sizeFactor(grams); }
    public String weightLabel() { return weightLabel(grams); }

    public static String weightLabel(int grams) {
        return grams < 1000 ? grams + " g" : String.format(Locale.ROOT, "%.1f kg", grams / 1000f);
    }
}
