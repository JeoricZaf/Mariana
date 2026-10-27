package com.fifthtide.model;

import java.util.ArrayList;
import java.util.List;

/** Records hardship without inventing a player-health or family-health meter. */
public final class FamilyState {
    private final List<FamilyDay> history = new ArrayList<>();

    public List<FamilyDay> history() { return List.copyOf(history); }
    public int shortfallDays() { return (int) history.stream().filter(d -> d.shortfall() > 0).count(); }
    public int totalShortfall() { return history.stream().mapToInt(FamilyDay::shortfall).sum(); }
    public boolean allDaysFed() { return shortfallDays() == 0; }

    public String feedback() {
        if (history.isEmpty()) return "Your family is waiting for the first catch. Every fish you bring home matters.";
        FamilyDay last = history.get(history.size() - 1);
        if (last.shortfall() > 0)
            return "Yesterday you brought home " + last.provided() + " of " + last.target()
                + " fish. The family shared what there was. That shortfall remains part of your voyage, but today is another chance to provide.";
        if (shortfallDays() > 0)
            return "Yesterday's meal was enough. The family remembers " + shortfallDays()
                + (shortfallDays() == 1 ? " difficult evening" : " difficult evenings")
                + " earlier in the voyage, and is grateful for the catch you brought home.";
        return "Yesterday there was enough for everyone. Your family is counting on you, and wants you to come home safely.";
    }

    void record(int day, int target, int provided) {
        if (day != history.size() + 1) throw new IllegalStateException("Family days must settle exactly once in order");
        if (target != DayConfig.forDay(day).foodTarget())
            throw new IllegalArgumentException("New family days must use the current target");
        int reserved = Math.min(target, Math.max(0, provided));
        history.add(new FamilyDay(day, target, reserved, target - reserved));
    }

    void restore(List<FamilyDay> saved) {
        for (int i = 0; i < saved.size(); i++)
            if (saved.get(i).day() != i + 1) throw new IllegalArgumentException("Family history is not consecutive");
        history.clear();
        history.addAll(saved);
    }
}
