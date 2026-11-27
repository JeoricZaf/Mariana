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
    private GameSession.FailureCause hullFailureCause=GameSession.FailureCause.HULL;

    HazardContext(Boat boat, Consumer<String> announcements) {
        this(boat, new Fisherman(), announcements);
    }

    HazardContext(Boat boat, Fisherman fisherman, Consumer<String> announcements) {
        this.boat = boat;
        this.fisherman = fisherman;
        this.announcements = announcements;
    }

    void announce(String text) { announcements.accept(text); }
    void damageHull(float damage,GameSession.FailureCause cause) {
        float before=boat.durability();
        boat.damageHull(damage);
        if(before>0f&&boat.durability()<=0f)hullFailureCause=cause;
    }
    GameSession.FailureCause hullFailureCause() { return hullFailureCause; }
    void biteHull(float damage) { damageHull(damage,GameSession.FailureCause.SHARK); sharkBites++; }
    int sharkBites() { return sharkBites; }
    void fatal(String reason) { fatalReason = reason; }
    String fatalReason() { return fatalReason; }
    void reset() { fatalReason = null; waveBraced = false; balanceInput = 0; sharkBites = 0; hullFailureCause=GameSession.FailureCause.HULL; }

}
