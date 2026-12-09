package com.mariana.model;

import java.io.IOException;
import java.util.List;
import java.util.Properties;

/** typicalCatch: fish a typical player lands; fair runs from Day select use it. It is not a goal. */
public record DayConfig(int day, float durationSeconds, int typicalCatch, String name,
                        String story, String forecast, float baseStorm,
                        float minEventDelay, float maxEventDelay, int maxHazards) {
    static final float DAY_FIVE_DRIZZLE = 60f;
    static final float DAY_FIVE_FIRST_LEAK = 68f;
    static final float DAY_FIVE_STORM = 90f;
    static final float LIGHTNING_INTERVAL = 19f;
    static final float LIGHTNING_DURATION = .16f;

    private static final List<DayConfig> DAYS = List.of(
        load(1, 5, .12f, 52f, 66f, 1),
        load(2, 10, .32f, 42f, 56f, 2),
        load(3, 15, .28f, 39f, 51f, 2),
        load(4, 20, .65f, 34f, 46f, 3),
        load(5, 20, .90f, 24f, 30f, 4)
    );

    private static DayConfig load(int day, int target, float storm, float minDelay, float maxDelay, int hazards) {
        try {
            Properties script = AugustinVoice.loadScript(day);
            return new DayConfig(day, 180f, target, AugustinVoice.required(script, "day.name"),
                AugustinVoice.required(script, "day.story"), AugustinVoice.required(script, "day.forecast"),
                storm, minDelay, maxDelay, hazards);
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Invalid day " + day + " forecast or story", e);
        }
    }

    public static DayConfig forDay(int day) {
        if (day < 1 || day > DAYS.size()) throw new IllegalArgumentException("Day must be 1..5");
        return DAYS.get(day - 1);
    }

    public static List<DayConfig> all() { return DAYS; }
}
