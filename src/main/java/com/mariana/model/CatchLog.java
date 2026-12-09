package com.mariana.model;

import java.util.EnumMap;
import java.util.List;

/** Campaign knowledge, snapshotted with the same dawn checkpoint as the voyage. */
public final class CatchLog {
    /** Carlo's notebook page for one species. recordGrams is his heaviest catch, 0 when saved before weights. */
    public record Entry(Fish.Species species, int firstDay, int count, int recordGrams) {
        public Entry {
            if (species == null || firstDay < 0 || firstDay > 5 || count < 1 || count > 1_000_000)
                throw new IllegalArgumentException("Invalid catch log entry");
            if (recordGrams != 0 && !species.validGrams(recordGrams))
                throw new IllegalArgumentException("Catch log record outside the species range");
        }

        public Entry(Fish.Species species, int firstDay, int count) { this(species, firstDay, count, 0); }
    }
    private final EnumMap<Fish.Species, Entry> entries = new EnumMap<>(Fish.Species.class);
    private long discoveries;
    private Fish.Species latest;
    public List<Entry> entries() { return List.copyOf(entries.values()); }
    public Entry entry(Fish.Species species) { return entries.get(species); }
    public long discoveries() { return discoveries; }
    public Fish.Species latestDiscovery() { return latest; }

    /** Counts a landed fish and keeps the heavier of it and the species record. True for a first catch. */
    boolean record(Fish fish, int day) {
        return record(fish.species(), day, fish.grams());
    }

    /** Counts a fish whose weight is unknown (saves from before weights). */
    boolean record(Fish.Species species, int day) {
        return record(species, day, 0);
    }

    private boolean record(Fish.Species species, int day, int grams) {
        Entry previous = entries.get(species);
        entries.put(species, new Entry(species, previous == null ? day : previous.firstDay(),
            previous == null ? 1 : Math.addExact(previous.count(), 1),
            Math.max(grams, previous == null ? 0 : previous.recordGrams())));
        if (previous == null) { latest = species; discoveries++; }
        return previous == null;
    }
    void restore(List<Entry> saved) {
        entries.clear();
        for (Entry entry : saved)
            if (entries.put(entry.species(), entry) != null) throw new IllegalArgumentException("Duplicate catch log entry");
        discoveries = 0; latest = null;
    }
}
