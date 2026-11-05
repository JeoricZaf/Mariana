package com.fifthtide.debug;

public enum DebugScenario {
    CALM(1), ROUGH(5), FISHING(1);
    private final int day;
    DebugScenario(int day) { this.day = day; }
    public int day() { return day; }
    public String label() { return name().toLowerCase(java.util.Locale.ROOT); }
    public static DebugScenario parse(String name) {
        for (DebugScenario value : values()) if (value.label().equals(name)) return value;
        throw new IllegalArgumentException("Unknown scenario: " + name);
    }
}
