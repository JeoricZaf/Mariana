package com.mariana.model;

/**
 * Permanent result of one Day's family provision. Days settled before fish weights count whole fish
 * (target 3..5, or an old Catch Goal); newer days count grams ({@code byWeight}), may provide more than
 * the target, and carry their surplus or shortfall into the next Day.
 */
public record FamilyDay(int day, int target, int provided, int shortfall, boolean byWeight) {
    public FamilyDay {
        if (day < 1 || day > 5) throw new IllegalArgumentException("Invalid family day");
        if (byWeight) {
            if (target < 100 || target > 20_000 || provided < 0 || provided > 1_000_000
                || shortfall != Math.max(0, target - provided)) throw new IllegalArgumentException("Invalid family day");
        } else if (((target < 3 || target > 5) && target != DayConfig.forDay(day).typicalCatch() && target != day * 10
            && !(day == 5 && target == 25)) || provided < 0 || provided > target || shortfall != target - provided)
            throw new IllegalArgumentException("Invalid family day");
    }

    /** A day settled before weights, counted in whole fish. */
    public FamilyDay(int day, int target, int provided, int shortfall) { this(day, target, provided, shortfall, false); }
}
