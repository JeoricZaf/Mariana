package com.mariana.model;

import java.util.EnumMap;
import java.util.List;

/**
 * One Day's shore settlement. Food is in grams (whole fish for days settled before weights). The balance
 * is after the sale and after paying {@code billsPaid} of {@code billsDue}.
 */
public record Settlement(boolean success, List<Fish> reservedFish, List<Fish> soldFish,
                         int foodReserved, int foodRequired, int saleIncome, int balance, int billsDue, int billsPaid) {
    /** A settlement with no bills. */
    public Settlement(boolean success, List<Fish> reservedFish, List<Fish> soldFish,
                      int foodReserved, int foodRequired, int saleIncome, int balance) {
        this(success, reservedFish, soldFish, foodReserved, foodRequired, saleIncome, balance, 0, 0);
    }

    public int billsUnpaid() { return billsDue - billsPaid; }

    /** One receipt line: every fish of a species, their total weight and what they sold for together. */
    public record FishGroup(Fish.Species species, int quantity, int grams, int subtotal) { }

    /** Stable display order for physical fish in a live settlement. */
    public static List<FishGroup> group(List<Fish> fish) {
        var rows = new EnumMap<Fish.Species, FishGroup>(Fish.Species.class);
        for (Fish item : fish)
            rows.merge(item.species(), new FishGroup(item.species(), 1, item.grams(), item.saleValue()),
                (a, b) -> new FishGroup(a.species(), a.quantity() + b.quantity(), a.grams() + b.grams(), a.subtotal() + b.subtotal()));
        return List.copyOf(rows.values());
    }

    public Settlement {
        if (billsDue < 0 || billsPaid < 0 || billsPaid > billsDue) throw new IllegalArgumentException("Invalid bills");
        reservedFish = List.copyOf(reservedFish);
        soldFish = List.copyOf(soldFish);
    }
}
