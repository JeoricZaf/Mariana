package com.mariana.model;

/** Permanent result, including family targets recorded by earlier versions. */
public record FamilyDay(int day, int target, int provided, int shortfall) {
    public FamilyDay {
        if (day < 1 || day > 5 || ((target < 3 || target > 5) && target != DayConfig.forDay(day).foodTarget() && target != day * 10 && !(day == 5 && target == 25)) || provided < 0 || provided > target
            || shortfall != target - provided) throw new IllegalArgumentException("Invalid family day");
    }
}
