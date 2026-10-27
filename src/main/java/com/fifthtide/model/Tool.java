package com.fifthtide.model;

/** Tools shared by the hotbar, wind hazards and domain action guards. */
public enum Tool {
    ROD("rod"), BUCKET("bucket"), HAMMER("hammer"), SPEAR("spear");
    private final String label;
    Tool(String label) { this.label=label; }
    public String label() { return label; }
}
