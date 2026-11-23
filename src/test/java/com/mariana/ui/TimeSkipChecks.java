package com.mariana.ui;

/** The save must move to Day 2 exactly once, only once the screen is fully black. */
public final class TimeSkipChecks {
    public static void verify() {
        TimeSkip skip = new TimeSkip();
        skip.start(false);
        int crossings = 0;
        for (int i = 0; i < 300; i++) if (skip.advance(.1f, true)) crossings++;
        check(crossings == 0 && skip.beforeBlack() && skip.black() == 0, "Farewell waits while Dad speaks");
        float blackAtCross = -1;
        while (skip.active()) if (skip.advance(1 / 60f, false)) { crossings++; blackAtCross = skip.black(); }
        check(crossings == 1 && blackAtCross == 1, "Next day starts once, at full black");
        check(skip.black() == 0 && skip.text() == 0, "Card clears when done");

        skip.start(false);
        for (int i = 0; i < 1000 && skip.active(); i++) if (skip.advance(.1f, true)) crossings++;
        check(crossings == 2 && !skip.active(), "A stuck speech cannot hold the farewell forever");

        skip.start(true);
        check(skip.black() == 1 && skip.advance(.016f, false), "A save from after Day 1 resumes on the black card");

        skip.start(false);
        skip.advance(TimeSkip.MIN_WORDS + .1f, false);
        check(skip.advance(TimeSkip.END * 2, false) && !skip.active(), "A long frame still crosses exactly once");

        skip.start(false);
        skip.advance(TimeSkip.MIN_WORDS + .1f, false);
        float peak = 0;
        while (skip.active()) { skip.advance(.05f, false); peak = Math.max(peak, skip.text()); }
        check(peak == 1, "Years-later text reaches full brightness");
    }

    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
