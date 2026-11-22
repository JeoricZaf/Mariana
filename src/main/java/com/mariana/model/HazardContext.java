package com.mariana.model;

import java.util.function.Consumer;

final class HazardContext {
    final Boat boat;
    final Fisherman fisherman;
    private final Consumer<String> announcements;
    boolean waveBraced;
    int balanceInput;
    private String fatalReason;
    private int sharkBites;

    HazardContext(Boat boat, Consumer<String> announcements) {
        this(boat, new Fisherman(), announcements);
    }

    HazardContext(Boat boat, Fisherman fisherman, Consumer<String> announcements) {
        this.boat = boat;
        this.fisherman = fisherman;
        this.announcements = announcements;
    }

    void announce(String text) { announcements.accept(text); }
    void biteHull(float damage) { boat.damageHull(damage); sharkBites++; }
    int sharkBites() { return sharkBites; }
    void fatal(String reason) { fatalReason = reason; }
    String fatalReason() { return fatalReason; }
    void reset() { fatalReason = null; waveBraced = false; balanceInput = 0; sharkBites = 0; }

}
