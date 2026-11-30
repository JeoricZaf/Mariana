package com.mariana.model;

public enum UpgradeId {
    ROD("Fishing rod", "Attracts fish from farther away, speeds up reeling, and widens the hook window.", 600, 1100),
    HULL("Hull reinforcement", "Reduces water ingress and structural damage.", 700, 1250),
    PUMP("Bucket and repair kit", "Speeds up bailing and leak repairs.", 450, 800),
    // Retain this identifier for existing schema-2 checkpoints.
    CRATE("Catch-crate fittings", "Extends the time to secure the crate and reduces catch losses.", 400, 700),
    ROOF("Fabric roof", "Improves heat recovery in the shade and keeps out more rain.", 500, 900);

    private final String title;
    private final String description;
    private final int firstCost;
    private final int secondCost;

    UpgradeId(String title, String description, int firstCost, int secondCost) {
        this.title = title;
        this.description = description;
        this.firstCost = firstCost;
        this.secondCost = secondCost;
    }

    public String title() { return title; }
    public String description() { return description; }
    public int maxLevel() { return 2; }
    public int costAtLevel(int currentLevel) {
        return currentLevel == 0 ? firstCost : currentLevel == 1 ? secondCost : 0;
    }
}
