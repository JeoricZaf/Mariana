package com.fifthtide.model;

import java.util.EnumMap;
import java.util.List;

public record Settlement(boolean success, List<Fish> reservedFish, List<Fish> soldFish,
                         int foodReserved, int foodRequired, int saleIncome, int balance) {
    public record FishGroup(Fish.Species species, int quantity) {
        public int unitPrice() { return species.saleValue(); }
        public int subtotal() { return quantity * unitPrice(); }
    }

    /** Stable display order for physical fish in a live settlement. */
    public static List<FishGroup> group(List<Fish> fish) {
        var counts = new EnumMap<Fish.Species, Integer>(Fish.Species.class);
        for (Fish item : fish) counts.merge(item.species(), 1, Integer::sum);
        return counts.entrySet().stream()
            .map(row -> new FishGroup(row.getKey(), row.getValue())).toList();
    }

    public Settlement {
        reservedFish = List.copyOf(reservedFish);
        soldFish = List.copyOf(soldFish);
    }
}
