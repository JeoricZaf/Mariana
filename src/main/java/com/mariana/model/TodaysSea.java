package com.mariana.model;

import java.time.LocalDate;
import java.util.Objects;

/** Today's sea: an Endless run where every player gets the same sea for that date. */
public final class TodaysSea {
    private TodaysSea() {}

    /** The same seed for a date on every machine (SplitMix64 over the date's day number). */
    public static long seed(LocalDate date) {
        long z = Objects.requireNonNull(date, "date").toEpochDay() * 0x9E3779B97F4A7C15L + 0x5EA5EEDL;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
