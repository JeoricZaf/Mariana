package com.fifthtide.debug;

import com.fifthtide.model.GameSession;
import java.util.EnumMap;

public final class DebugController {
    public enum Overlay { SPATIAL, WATER, FISHING;
        public static Overlay parse(String name) {
            for (Overlay value : values()) if (value.name().equalsIgnoreCase(name)) return value;
            throw new IllegalArgumentException("Unknown overlay: " + name);
        }
    }
    public static final long SEED = 72831L;
    private final DebugClock clock = new DebugClock();
    private final EnumMap<Overlay, Boolean> overlays = new EnumMap<>(Overlay.class);
    private DebugScenario scenario;
    private GameSession session;
    public DebugController() { reset(DebugScenario.CALM); }
    public GameSession reset(DebugScenario scenario) {
        if (scenario == null) throw new IllegalArgumentException("Missing scenario");
        GameSession fresh = new GameSession(SEED);
        fresh.startPracticeDay(scenario.day()); fresh.startDay();
        this.scenario = scenario; session = fresh; clock.reset();
        return fresh;
    }
    public GameSession reset(String scenario) { return reset(DebugScenario.parse(scenario)); }
    public GameSession cycleScenario() { return reset(DebugScenario.values()[(scenario.ordinal() + 1) % DebugScenario.values().length]); }
    public DebugScenario scenario() { return scenario; }
    public GameSession session() { return session; }
    public boolean finishDay() { return session.finishPracticeDay(); }
    public DebugClock clock() { return clock; }
    public boolean overlay(Overlay name) { return overlays.getOrDefault(name, false); }
    public boolean overlay(String name) { return overlay(Overlay.parse(name)); }
    public void setOverlay(Overlay name, boolean enabled) { overlays.put(name, enabled); }
    public void setOverlay(String name, boolean enabled) { setOverlay(Overlay.parse(name), enabled); }
    public void toggleOverlay(Overlay name) { setOverlay(name, !overlay(name)); }
    public void toggleOverlay(String name) { toggleOverlay(Overlay.parse(name)); }
}
