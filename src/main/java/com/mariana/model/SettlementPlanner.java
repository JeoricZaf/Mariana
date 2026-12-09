package com.mariana.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Settles a Day's catch at the shore: the fish Carlo keeps feed the family, every other fish is sold,
 * and the bills come out of the wallet after the sale. Food is counted in grams.
 */
public final class SettlementPlanner {
    /** Weights are compared in 10 g steps so the cheapest-keep search stays small. */
    private static final int STEP = 10;

    private SettlementPlanner() {}

    /** The suggested split with no bills: the cheapest fish that cover the provision. */
    public static Settlement plan(List<Fish> catchFish, int foodRequired, int startingBalance) {
        return settle(catchFish, suggestKeep(catchFish, foodRequired, Set.of()), foodRequired, 0, startingBalance);
    }

    /**
     * The fish to keep so the family gets at least {@code foodRequired} grams while the sale loses as little
     * PHP as possible. Fish in {@code mustKeep} are always kept. If the catch cannot cover the provision,
     * every fish is kept.
     */
    public static Set<Integer> suggestKeep(List<Fish> catchFish, int foodRequired, Set<Integer> mustKeep) {
        if (foodRequired < 0) throw new IllegalArgumentException("Negative provision");
        requireUnique(catchFish);
        Set<Integer> kept = new LinkedHashSet<>();
        int need = foodRequired;
        List<Fish> free = new ArrayList<>();
        for (Fish fish : catchFish) {
            if (mustKeep.contains(fish.id())) { kept.add(fish.id()); need -= fish.grams(); }
            else free.add(fish);
        }
        if (need <= 0) return kept;
        int available = free.stream().mapToInt(Fish::grams).sum();
        if (available < need) { free.forEach(f -> kept.add(f.id())); return kept; }

        // 0/1 knapsack over 10 g steps (weights rounded down, so the kept fish always reach the need):
        // best[g] is the least PHP given up to keep at least g steps, capped at the target.
        int target = (need + STEP - 1) / STEP;
        int n = free.size();
        long[] best = new long[target + 1];
        java.util.Arrays.fill(best, Long.MAX_VALUE);
        best[0] = 0;
        boolean[][] take = new boolean[n][target + 1];
        int[][] from = new int[n][target + 1];
        for (int i = 0; i < n; i++) {
            Fish fish = free.get(i);
            int w = fish.grams() / STEP;
            long[] next = best.clone();
            for (int f = 0; f <= target; f++) {
                if (best[f] == Long.MAX_VALUE) continue;
                int t = Math.min(target, f + w);
                long cost = best[f] + fish.saleValue();
                if (cost < next[t]) { next[t] = cost; take[i][t] = true; from[i][t] = f; }
            }
            best = next;
        }
        if (best[target] == Long.MAX_VALUE) { free.forEach(f -> kept.add(f.id())); return kept; }
        for (int i = n - 1, g = target; i >= 0; i--) {
            if (!take[i][g]) continue;
            kept.add(free.get(i).id());
            g = from[i][g];
        }
        return kept;
    }

    /** Settles the catch with the given fish kept and the rest sold, then pays what the bills it can. */
    public static Settlement settle(List<Fish> catchFish, Set<Integer> keptIds, int foodRequired, int billsDue, int startingBalance) {
        if (foodRequired < 0 || billsDue < 0 || startingBalance < 0) throw new IllegalArgumentException("Negative settlement input");
        requireUnique(catchFish);
        Set<Integer> ids = new HashSet<>();
        catchFish.forEach(f -> ids.add(f.id()));
        if (!ids.containsAll(keptIds)) throw new IllegalArgumentException("Kept fish are not in the catch");
        List<Fish> reserved = new ArrayList<>(), sold = new ArrayList<>();
        int food = 0, income = 0;
        for (Fish fish : catchFish) {
            if (keptIds.contains(fish.id())) { reserved.add(fish); food += fish.grams(); }
            else { sold.add(fish); income += fish.saleValue(); }
        }
        int afterSale = Math.addExact(startingBalance, income);
        int paid = Math.min(billsDue, afterSale);
        return new Settlement(food >= foodRequired, reserved, sold, food, foodRequired, income, afterSale - paid, billsDue, paid);
    }

    private static void requireUnique(List<Fish> fish) {
        Set<Integer> ids = new HashSet<>();
        for (Fish f : fish) if (!ids.add(f.id())) throw new IllegalArgumentException("Duplicate fish id");
    }
}
