package com.fifthtide.model;

/** Species share behavior, so they are data rather than artificial subclasses. */
public record Fish(int id, Species species) {
    /** Each species selects a small input rule, while catches share the same food and sale behavior. */
    public enum Minigame { TAP, HOLD, TIMING, MASH, RANDOM_KEY, ALTERNATE, RHYTHM }

    public enum Species {
        // Keep these persisted names for existing schema-2 saves; new species are appended.
        SMALL("Silver sprat", "Common", 1, 50, Minigame.TAP),
        MEDIUM("Reef bream", "Uncommon", 1, 100, Minigame.HOLD),
        LARGE("Golden trevally", "Rare", 1, 250, Minigame.TIMING),
        SARDINE("Blue sardine", "Common", 1, 50, Minigame.MASH),
        ANCHOVY("Striped anchovy", "Common", 1, 50, Minigame.RANDOM_KEY),
        MACKEREL("Island mackerel", "Uncommon", 1, 100, Minigame.ALTERNATE),
        SNAPPER("Coral snapper", "Uncommon", 1, 100, Minigame.RHYTHM);

        private final String name;
        private final String rarity;
        private final int food;
        private final int price;
        private final Minigame minigame;

        Species(String name, String rarity, int food, int price, Minigame minigame) {
            this.name = name;
            this.rarity = rarity;
            this.food = food;
            this.price = price;
            this.minigame = minigame;
        }

        public String rarity() { return rarity; }
        public String displayName() { return name; }
        public int foodValue() { return food; }
        public int saleValue() { return price; }
        public Minigame minigame() { return minigame; }
        public float biteWaitMultiplier() { return this == SMALL ? .85f : this == LARGE ? 1.13f : 1f; }
        public float hookWindowMultiplier() { return this == SMALL ? 1.08f : this == LARGE ? .90f : 1f; }
    }

    public Fish {
        if (species == null) throw new IllegalArgumentException("Fish needs a species");
    }

    public String name() { return species.displayName(); }
    public int foodValue() { return species.foodValue(); }
    public int saleValue() { return species.saleValue(); }
}
