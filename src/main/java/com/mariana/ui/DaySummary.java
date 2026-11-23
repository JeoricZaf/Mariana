package com.mariana.ui;

import com.mariana.model.Fish;
import com.mariana.model.Settlement;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;

/** Deterministic display animation. Never changes the settlement or credits the wallet. */
public final class DaySummary {
    public record Row(Fish.Species species, int caught, int home, int surplus) {}
    public record Cue(boolean tick, float pitch, boolean complete) {
        private static final Cue SILENT = new Cue(false, 1, false);
    }
    private List<Row> rows = List.of();
    private Settlement settlement;
    private double elapsed, rowSeconds, duration, lastTick;
    private int lastSoundValue;
    private boolean completionPlayed;

    public void start(Settlement result) {
        settlement = Objects.requireNonNull(result);
        var counts = new EnumMap<Fish.Species, int[]>(Fish.Species.class);
        for (Fish fish : result.reservedFish()) counts.computeIfAbsent(fish.species(), key -> new int[2])[0]++;
        for (Fish fish : result.soldFish()) counts.computeIfAbsent(fish.species(), key -> new int[2])[1]++;
        rows = counts.entrySet().stream().map(e -> new Row(e.getKey(), e.getValue()[0]+e.getValue()[1],
            e.getValue()[0], e.getValue()[1])).toList();
        rowSeconds = rows.size() * .45;
        duration = rowSeconds + (result.foodReserved() > 0 ? .6 : .2) + (result.saleIncome() > 0 ? 1.2 : .2);
        elapsed = 0; lastTick = 0; lastSoundValue = 0; completionPlayed = false;
    }
    public List<Row> rows() { return rows; }
    public Settlement settlement() { return settlement; }
    public double elapsed() { return elapsed; }
    public double duration() { return duration; }
    public boolean complete() { return settlement != null && elapsed >= duration; }
    public float rowProgress(int index) { return progress(elapsed-index*.45, .45); }
    public Row displayedRow(int index) {
        Row row = rows.get(index);
        int caught = count(row.caught(), rowProgress(index));
        int home = Math.min(caught, row.home());
        return new Row(row.species(), caught, home, caught-home);
    }
    public int displayedCaught() {
        int count = 0;
        for (int i=0;i<rows.size();i++) count += displayedRow(i).caught();
        return count;
    }
    public int displayedHome() {
        return settlement == null ? 0 : count(settlement.foodReserved(), progress(elapsed-rowSeconds, .6));
    }
    public int displayedIncome() {
        return settlement == null ? 0 : count(settlement.saleIncome(), progress(elapsed-rowSeconds-(settlement.foodReserved()>0?.6:.2), 1.2));
    }
    public Cue update(float seconds) {
        if (!Float.isFinite(seconds) || seconds < 0) throw new IllegalArgumentException("Invalid tally duration");
        if (settlement == null || seconds == 0 || complete()) return Cue.SILENT;
        elapsed = Math.min(duration, elapsed+seconds);
        if (complete() && !completionPlayed) {
            completionPlayed = true;
            return new Cue(false, 1, settlement.saleIncome()>0);
        }
        int value = displayedCaught()+displayedHome()+displayedIncome();
        // No queued sounds: slow frames emit at most one tick, never a backlog.
        if (value != lastSoundValue && elapsed-lastTick >= .1-1e-7) {
            lastSoundValue = value; lastTick = elapsed;
            float pitch = settlement.saleIncome()>0 && displayedIncome()>0
                ? .95f+.35f*displayedIncome()/settlement.saleIncome() : .95f;
            return new Cue(true, pitch, false);
        }
        return Cue.SILENT;
    }
    public void revealAll() { if (settlement != null) { elapsed = duration; completionPlayed = true; } }
    private static float progress(double at, double length) { return (float)Math.max(0, Math.min(1, at/length)); }
    private static int count(int target, float progress) { return progress >= 1 ? target : (int)Math.floor(target*progress); }
}
