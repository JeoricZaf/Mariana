package com.fifthtide.model;

/** Species share behavior, so they are data rather than artificial subclasses. */
public record Fish(int id, Species species) {
    public enum Species {
        // Keep these persisted names for existing schema-2 saves; new species are appended.
        SMALL("Silver sprat", "Common", 1, 50),
        MEDIUM("Reef bream", "Uncommon", 1, 100),
        LARGE("Golden trevally", "Rare", 1, 250),
        SARDINE("Sardine / Tamban", "Common", 1, 50),
        ANCHOVY("Striped anchovy", "Common", 1, 50),
        MACKEREL("Mackerel / Alumahan", "Uncommon", 1, 100),
        SNAPPER("Coral snapper", "Uncommon", 1, 100),
        ROUND_SCAD("Round scad / Galunggong", "Common", 1, 50),
        FLYING_FISH("Flying fish", "Uncommon", 1, 100),
        TREVALLY("Trevally / Talakitok", "Rare", 1, 250),
        TUNA("Tuna", "Rare", 1, 250);

        public static java.util.List<Species> active() {
            return java.util.List.of(SARDINE, ROUND_SCAD, MACKEREL, FLYING_FISH, TREVALLY, TUNA);
        }

        private final String name;
        private final String rarity;
        private final int food;
        private final int price;

        Species(String name, String rarity, int food, int price) {
            this.name = name;
            this.rarity = rarity;
            this.food = food;
            this.price = price;
        }

        public String rarity() { return rarity; }
        public String displayName() { return name; }
        public int foodValue() { return food; }
        public int saleValue() { return price; }
        public float hookWindowMultiplier() { return this == SMALL ? 1.08f : this == LARGE || this == TREVALLY || this == TUNA ? .90f : 1f; }
    }

    public Fish {
        if (species == null) throw new IllegalArgumentException("Fish needs a species");
    }

    public String name() { return species.displayName(); }
    public int foodValue() { return species.foodValue(); }
    public int saleValue() { return species.saleValue(); }
}
