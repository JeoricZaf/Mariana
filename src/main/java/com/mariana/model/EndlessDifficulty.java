package com.mariana.model;

public enum EndlessDifficulty {
    EASY("Easy", 1, 2.5f, .7f, 1),
    MEDIUM("Medium", 0, 4f, 1f, 2),
    HARD("Hard", -1, 7f, 1.4f, 3);

    private final String title;
    final int fishPerSchoolAdjustment;
    final float fishRespawnSeconds;
    private final float emergencyRate;
    private final int maxEmergencies;

    EndlessDifficulty(String title, int fishPerSchoolAdjustment, float fishRespawnSeconds,
                      float emergencyRate, int maxEmergencies) {
        this.title = title;
        this.fishPerSchoolAdjustment = fishPerSchoolAdjustment;
        this.fishRespawnSeconds = fishRespawnSeconds;
        this.emergencyRate = emergencyRate;
        this.maxEmergencies = maxEmergencies;
    }

    public String title() { return title; }

    DayConfig day(int number) {
        return new DayConfig(number, 180f, 0, "Endless", "", "", .28f,
            38f / emergencyRate, 50f / emergencyRate, maxEmergencies);
    }
}
