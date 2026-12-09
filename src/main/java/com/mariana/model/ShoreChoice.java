package com.mariana.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Carlo's keep-or-sell choice on the Daily catch report, before the shore settlement. It starts from the
 * suggested split and changes one fish at a time per species: Keep adds the lightest fish still for sale,
 * Sell gives up the heaviest one kept. Every fish of a species sells for the same price per kilo, so which
 * one moves never changes the trade between food and PHP. On Day 3 the last tuna kept cannot be sold.
 */
public final class ShoreChoice {
    /** One species on the report: how many were caught, how many and how heavy the kept ones are. */
    public record Row(Fish.Species species, int caught, int kept, int caughtGrams, int keptGrams, boolean canKeepMore, boolean canSell) { }

    private final GameSession session;
    private final List<Fish> catches;
    private final Set<Integer> kept;

    public ShoreChoice(GameSession session) {
        if (!session.awaitingShoreChoice()) throw new IllegalStateException("No catch is waiting at the shore");
        this.session = session;
        catches = List.copyOf(session.catches());
        kept = new LinkedHashSet<>(session.suggestedKeep());
    }

    public Set<Integer> kept() { return Set.copyOf(kept); }

    public List<Row> rows() {
        var bySpecies = new EnumMap<Fish.Species, List<Fish>>(Fish.Species.class);
        for (Fish fish : catches) bySpecies.computeIfAbsent(fish.species(), s -> new ArrayList<>()).add(fish);
        List<Row> rows = new ArrayList<>();
        bySpecies.forEach((species, fish) -> {
            int keptCount = 0, caughtGrams = 0, keptGrams = 0;
            for (Fish f : fish) {
                caughtGrams += f.grams();
                if (kept.contains(f.id())) { keptCount++; keptGrams += f.grams(); }
            }
            rows.add(new Row(species, fish.size(), keptCount, caughtGrams, keptGrams,
                keptCount < fish.size(), sellable(species) != null));
        });
        return List.copyOf(rows);
    }

    /** Keeps one more fish of the species for the family; false when all are kept already. */
    public boolean keep(Fish.Species species) {
        Fish lightest = catches.stream().filter(f -> f.species() == species && !kept.contains(f.id()))
            .min(Comparator.comparingInt(Fish::grams).thenComparingInt(Fish::id)).orElse(null);
        return lightest != null && kept.add(lightest.id());
    }

    /** Sells one more fish of the species; false when none is kept or the last tuna must stay. */
    public boolean sell(Fish.Species species) {
        Fish heaviest = sellable(species);
        return heaviest != null && kept.remove(heaviest.id());
    }

    private Fish sellable(Fish.Species species) {
        return catches.stream().filter(f -> f.species() == species && kept.contains(f.id()) && !session.mustKeep(kept, f))
            .max(Comparator.comparingInt(Fish::grams).thenComparingInt(Fish::id)).orElse(null);
    }

    public int keptGrams() { return catches.stream().filter(f -> kept.contains(f.id())).mapToInt(Fish::grams).sum(); }
    public int saleIncome() { return catches.stream().filter(f -> !kept.contains(f.id())).mapToInt(Fish::saleValue).sum(); }
    public int provisionGrams() { return session.need().foodGrams(); }
    public int bills() { return session.practiceMode() ? 0 : session.need().bills(); }
    public int balanceBefore() { return session.coins(); }
    /** The balance after the sale and after paying what the bills the wallet can. */
    public int balanceAfter() { return Math.max(0, balanceBefore() + saleIncome() - bills()); }
    public int unpaidAfter() { return Math.max(0, bills() - balanceBefore() - saleIncome()); }

    /** Settles the shore with this choice. */
    public Settlement confirm() { return session.settle(kept); }
}
