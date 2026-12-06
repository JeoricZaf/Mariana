package com.mariana.model;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Cumulative, in-memory statistics for one Endless run. */
public final class EndlessRunStats {
    public record Snapshot(int daysCompleted, int totalFish,
                           Map<Fish.Species, Integer> speciesCounts,
                           int moneyEarned, int disastersSurvived,
                           Map<Hazard.Type, Integer> disasterCounts,
                           int upgradesAcquired,
                           Map<UpgradeId, Integer> upgradeCounts) {
        public Snapshot {
            speciesCounts = immutableEnumMap(Fish.Species.class, speciesCounts);
            disasterCounts = immutableEnumMap(Hazard.Type.class, disasterCounts);
            upgradeCounts = immutableEnumMap(UpgradeId.class, upgradeCounts);
        }
    }

    private final EnumMap<Fish.Species, Integer> speciesCounts = new EnumMap<>(Fish.Species.class);
    private final EnumMap<Hazard.Type, Integer> disasterCounts = new EnumMap<>(Hazard.Type.class);
    private final EnumMap<UpgradeId, Integer> upgradeCounts = new EnumMap<>(UpgradeId.class);
    private int daysCompleted;
    private int totalFish;
    private int moneyEarned;
    private int disastersSurvived;
    private int upgradesAcquired;

    public void recordDayCompleted() { daysCompleted = Math.addExact(daysCompleted, 1); }

    public void recordCatch(Fish.Species species) {
        Objects.requireNonNull(species, "species");
        totalFish = Math.addExact(totalFish, 1);
        speciesCounts.merge(species, 1, Math::addExact);
    }

    /** Adds gross run earnings from a settled sale; wallet balance is tracked separately. */
    public void addMoney(int amount) {
        if (amount < 0) throw new IllegalArgumentException("amount must be nonnegative");
        moneyEarned = Math.addExact(moneyEarned, amount);
    }

    public void recordDisasterSurvived(Hazard.Type type) {
        Objects.requireNonNull(type, "type");
        disastersSurvived = Math.addExact(disastersSurvived, 1);
        disasterCounts.merge(type, 1, Math::addExact);
    }

    /** Records acquired upgrade levels, allowing a multi-level award to be recorded at once. */
    public void recordUpgrade(UpgradeId id, int levels) {
        Objects.requireNonNull(id, "id");
        if (levels < 1) throw new IllegalArgumentException("levels must be positive");
        upgradesAcquired = Math.addExact(upgradesAcquired, levels);
        upgradeCounts.merge(id, levels, Math::addExact);
    }

    public Snapshot snapshot() {
        return new Snapshot(daysCompleted, totalFish, speciesCounts, moneyEarned,
            disastersSurvived, disasterCounts, upgradesAcquired, upgradeCounts);
    }

    private static <E extends Enum<E>> Map<E, Integer> immutableEnumMap(Class<E> type, Map<E, Integer> source) {
        EnumMap<E, Integer> copy = new EnumMap<>(type);
        copy.putAll(source);
        return Collections.unmodifiableMap(copy);
    }
}
