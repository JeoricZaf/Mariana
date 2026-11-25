package com.mariana.ui;

/** The save must move to Day 2 exactly once, only once the screen is fully black. */
public final class TimeSkipChecks {
    public static void verify() {
        TimeSkip skip = new TimeSkip();
        skip.start();
        check(skip.black() == 1 && skip.advance(1 / 60f) && skip.black() == 1,
            "The time skip starts at full black and immediately advances the day");
        float peak = 0;
        while (skip.active()) {
            check(skip.black() == 1, "The time skip covers the sea until the next morning card takes over");
            check(!skip.advance(.05f), "The day advances only once");
            peak = Math.max(peak, skip.text());
        }
        check(peak == 1, "Years-later text reaches full brightness");
        check(skip.black() == 0 && skip.text() == 0, "Card clears when done");

        skip.start();
        check(skip.advance(TimeSkip.END * 2) && !skip.active(), "A long frame still crosses exactly once");
    }

    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
