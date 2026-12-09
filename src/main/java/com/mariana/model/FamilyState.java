package com.mariana.model;

import java.util.ArrayList;
import java.util.List;

/** The family's history of provision and the household bills still owed. */
public final class FamilyState {
    private final List<FamilyDay> history = new ArrayList<>();
    private int unpaidBills;

    public List<FamilyDay> history() { return List.copyOf(history); }
    public int shortfallDays() { return (int) history.stream().filter(d -> d.shortfall() > 0).count(); }
    public int totalShortfall() { return history.stream().mapToInt(FamilyDay::shortfall).sum(); }
    public boolean allDaysFed() { return shortfallDays() == 0; }
    /** PHP the wallet could not cover, owed on the next Day's bills. */
    public int unpaidBills() { return unpaidBills; }
    public FamilyDay lastDay() { return history.isEmpty() ? null : history.get(history.size() - 1); }
    /** Whether the most recent Day left the family short. */
    public boolean lastDayShort() { return lastDay() != null && lastDay().shortfall() > 0; }

    public String feedback() {
        if (history.isEmpty()) return "Your family is waiting for the first catch. Every fish you bring home matters.";
        FamilyDay last = history.get(history.size() - 1);
        if (last.shortfall() > 0)
            return "Yesterday you brought home " + amount(last, last.provided()) + " of " + amount(last, last.target())
                + ". The family shared what there was. That shortfall remains part of your voyage, but today is another chance to provide.";
        if (shortfallDays() > 0)
            return "Yesterday's meal was enough. The family remembers " + shortfallDays()
                + (shortfallDays() == 1 ? " difficult evening" : " difficult evenings")
                + " earlier in the voyage, and is grateful for the catch you brought home.";
        return "Yesterday there was enough for everyone. Your family is counting on you, and wants you to come home safely.";
    }

    private static String amount(FamilyDay day, int value) {
        return day.byWeight() ? Fish.weightLabel(value) : value + " fish";
    }

    /** Records a Day's provision in grams; the family keeps every gram brought home. */
    void record(int day, int targetGrams, int keptGrams) {
        if (day != history.size() + 1) throw new IllegalStateException("Family days must settle exactly once in order");
        int kept = Math.max(0, keptGrams);
        history.add(new FamilyDay(day, targetGrams, kept, Math.max(0, targetGrams - kept), true));
    }

    /** Records what the Day's bills came to and what the wallet covered; the rest is owed tomorrow. */
    void payBills(int due, int paid) {
        if (due < 0 || paid < 0 || paid > due) throw new IllegalArgumentException("Invalid bill payment");
        unpaidBills = due - paid;
    }

    void restore(List<FamilyDay> saved, int unpaid) {
        for (int i = 0; i < saved.size(); i++)
            if (saved.get(i).day() != i + 1) throw new IllegalArgumentException("Family history is not consecutive");
        if (unpaid < 0 || unpaid > 1_000_000) throw new IllegalArgumentException("Invalid unpaid bills");
        history.clear();
        history.addAll(saved);
        unpaidBills = unpaid;
    }
}
