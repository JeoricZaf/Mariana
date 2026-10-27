package com.fifthtide.model;

/** Permanent result: keep historical ten-per-day targets as well as the current five-per-day schedule. */
public record FamilyDay(int day, int target, int provided, int shortfall) {
    public FamilyDay {
        if (day < 1 || day > 5 || (target != DayConfig.forDay(day).foodTarget() && target != day * 10) || provided < 0 || provided > target
            || shortfall != target - provided) throw new IllegalArgumentException("Invalid family day");
    }
}
