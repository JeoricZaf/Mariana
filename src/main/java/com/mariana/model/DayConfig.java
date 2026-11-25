package com.mariana.model;

import java.io.IOException;
import java.util.List;
import java.util.Properties;

public record DayConfig(int day, float durationSeconds, int foodTarget, String name,
                        String story, String forecast, float baseStorm,
                        float minEventDelay, float maxEventDelay, int maxHazards) {
    static final float DAY_FIVE_DRIZZLE = 60f;
    static final float DAY_FIVE_FIRST_LEAK = 68f;
    static final float DAY_FIVE_STORM = 90f;
    static final float LIGHTNING_INTERVAL = 19f;
    static final float LIGHTNING_DURATION = .16f;

    private static final List<DayConfig> DAYS = List.of(
        load(1, 5, .12f, 52f, 66f, 1),
        load(2, 10, .16f, 67f, 81f, 2),
        load(3, 15, .14f, 61f, 75f, 2),
        load(4, 20, .23f, 55f, 69f, 2),
        load(5, 25, .90f, 12f, 18f, 3)
    );

    private static DayConfig load(int day, int target, float storm, float minDelay, float maxDelay, int hazards) {
        try {
            Properties script = FatherVoice.loadScript(day);
            return new DayConfig(day, 180f, target, FatherVoice.required(script, "day.name"),
                FatherVoice.required(script, "day.story"), FatherVoice.required(script, "day.forecast"),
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
