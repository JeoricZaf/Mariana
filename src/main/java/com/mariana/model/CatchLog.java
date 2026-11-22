package com.mariana.model;

import java.util.EnumMap;
import java.util.List;

/** Campaign knowledge, snapshotted with the same dawn checkpoint as the voyage. */
public final class CatchLog {
    public record Entry(Fish.Species species, int firstDay, int count) {
        public Entry {
            if (species == null || firstDay < 0 || firstDay > 5 || count < 1 || count > 1_000_000)
                throw new IllegalArgumentException("Invalid catch log entry");
        }
    }
    private final EnumMap<Fish.Species, Entry> entries = new EnumMap<>(Fish.Species.class);
    private long discoveries;
    private Fish.Species latest;
    public List<Entry> entries() { return List.copyOf(entries.values()); }
    public Entry entry(Fish.Species species) { return entries.get(species); }
    public long discoveries() { return discoveries; }
    public Fish.Species latestDiscovery() { return latest; }
    boolean record(Fish.Species species, int day) {
        Entry previous = entries.get(species);
        entries.put(species, new Entry(species, previous == null ? day : previous.firstDay(),
            previous == null ? 1 : Math.addExact(previous.count(), 1)));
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
