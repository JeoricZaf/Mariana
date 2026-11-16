package com.mariana.debug;

import com.mariana.model.GameSession;
import java.util.EnumMap;

public final class DebugController {
    public enum Overlay { SPATIAL, WATER, FISHING, INTERACTION, COLLISION, REGIONS, UI;
        public static Overlay parse(String name) {
            for (Overlay value : values()) if (value.name().equalsIgnoreCase(name)) return value;
            throw new IllegalArgumentException("Unknown overlay: " + name);
        }
    }
    public static final long SEED = 72831L;
    private final DebugClock clock = new DebugClock();
    private final EnumMap<Overlay, Boolean> overlays = new EnumMap<>(Overlay.class);
    private DebugScenario scenario;
    private String recipe;
    private GameSession session;
    public DebugController() { reset(DebugScenario.CALM); }
    public DebugController(GameSession current) {
        scenario=DebugScenario.CALM;
        observe(current);
        clock.setFrozen(false);
    }
    public void observe(GameSession current) {
        if(current==null)throw new IllegalArgumentException("Missing developer session");
        session=current;
        recipe=current.practiceMode()?"practice:"+current.dayNumber():"checkpoint";
        boolean frozen=clock.frozen();clock.reset();clock.setFrozen(frozen);
    }
    public GameSession reset(DebugScenario scenario) {
        if (scenario == null) throw new IllegalArgumentException("Missing scenario");
        GameSession fresh = new GameSession(SEED);
        fresh.startPracticeDay(scenario.day()); fresh.startDay();
        this.scenario = scenario; recipe=scenario.label(); session = fresh; clock.reset();
        return fresh;
    }
    public GameSession reset(String scenario) { return reset(DebugScenario.parse(scenario)); }
    public GameSession practice(int day){if(day<1||day>5)throw new IllegalArgumentException("Practice day must be 1..5");scenario=day==5?DebugScenario.ROUGH:DebugScenario.CALM;recipe="practice:"+day;session=new GameSession(SEED);session.startPracticeDay(day);session.startDay();clock.reset();return session;}
    public String recipe(){return recipe;}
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
