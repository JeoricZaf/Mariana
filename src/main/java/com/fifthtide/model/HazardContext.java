package com.fifthtide.model;

import java.util.List;
import java.util.function.Consumer;

/** Narrow shared context given to polymorphic events. */
final class HazardContext {
    final Boat boat;
    final Fisherman fisherman;
    private final List<Fish> catchFish;
    private final Consumer<String> announcements;
    boolean waveBraced;
    int balanceInput;
    private String fatalReason;

    HazardContext(Boat boat, List<Fish> catchFish, Consumer<String> announcements) {
        this(boat, catchFish, new Fisherman(), announcements);
    }

    HazardContext(Boat boat, List<Fish> catchFish, Fisherman fisherman, Consumer<String> announcements) {
        this.boat = boat;
        this.catchFish = catchFish;
        this.fisherman = fisherman;
        this.announcements = announcements;
    }

    void announce(String text) { announcements.accept(text); }
    void fatal(String reason) { fatalReason = reason; }
    String fatalReason() { return fatalReason; }
    void reset() { fatalReason = null; waveBraced = false; balanceInput = 0; }

    int loseCatch(float fraction) {
        int lost = Math.min(catchFish.size(), (int) Math.ceil(catchFish.size() * fraction));
        for (int i = 0; i < lost; i++) catchFish.remove(catchFish.size() - 1);
        return lost;
    }
}
