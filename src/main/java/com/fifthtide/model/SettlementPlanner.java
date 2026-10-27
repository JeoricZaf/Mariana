package com.fifthtide.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Reserves physical fish first; only the unreserved surplus becomes coins. */
public final class SettlementPlanner {
    private SettlementPlanner() {}

    public static Settlement plan(List<Fish> catchFish, int foodRequired, int startingBalance) {
        if (foodRequired < 0 || startingBalance < 0) throw new IllegalArgumentException("Negative settlement input");
        List<Fish> sorted = new ArrayList<>(catchFish);
        sorted.sort(Comparator.comparingInt(Fish::saleValue).thenComparingInt(Fish::id));
        Set<Integer> ids = new HashSet<>();
        for (Fish fish : sorted)
            if (!ids.add(fish.id())) throw new IllegalArgumentException("Duplicate fish id");
        int available = sorted.stream().mapToInt(Fish::foodValue).sum();
        if (available < foodRequired)
            return new Settlement(false, sorted, List.of(), available, foodRequired, 0, startingBalance);

        // Whole fish cannot be split. Greedily taking the cheapest food ratio can
        // overshoot and consume every fish unnecessarily. This small 0/1 dynamic
        // program minimizes the value reserved, which maximizes surplus income.
        int largestFish = sorted.stream().mapToInt(Fish::foodValue).max().orElse(1);
        int limit = Math.min(available, foodRequired + largestFish - 1);
        Selection[] best = new Selection[limit + 1];
        best[0] = new Selection(0, List.of());
        for (Fish fish : sorted) {
            for (int food = limit - fish.foodValue(); food >= 0; food--) {
                if (best[food] == null) continue;
                int next = food + fish.foodValue();
                int cost = best[food].cost + fish.saleValue();
                List<Fish> selection = new ArrayList<>(best[food].fish);
                selection.add(fish);
                if (best[next] == null || cost < best[next].cost
                    || (cost == best[next].cost && selection.size() < best[next].fish.size()))
                    best[next] = new Selection(cost, List.copyOf(selection));
            }
        }
        int food = foodRequired;
        Selection selected = null;
        for (int amount = foodRequired; amount <= limit; amount++) {
            if (best[amount] != null && (selected == null || best[amount].cost < selected.cost)) {
                selected = best[amount];
                food = amount;
            }
        }
        if (selected == null) throw new IllegalStateException("A feasible food allocation was not found");
        List<Fish> reserved = selected.fish;
        Set<Integer> reservedIds = new HashSet<>();
        reserved.forEach(f -> reservedIds.add(f.id()));
        List<Fish> sold = new ArrayList<>();
        int income = 0;
        for (Fish fish : sorted) {
            if (!reservedIds.contains(fish.id())) {
                sold.add(fish);
                income += fish.saleValue();
            }
        }
        return new Settlement(true, reserved, sold, food, foodRequired, income,
            Math.addExact(startingBalance, income));
    }

    private record Selection(int cost, List<Fish> fish) {}
}
