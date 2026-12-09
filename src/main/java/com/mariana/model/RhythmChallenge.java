package com.mariana.model;

import java.util.ArrayList;
import java.util.List;

/** Tap as the marker crosses each tap mark, like a fish leaping in time. Bigger fish leap more often. */
final class RhythmChallenge extends FishingChallenge {
    static final float SWEEP_SECONDS = 1.15f;
    private final float[] marks;
    private final boolean[] completed;
    private final float duration;

    RhythmChallenge(int rodLevel, float effort) {
        super(Mode.RHYTHM, rodLevel, effort);
        int count = effort < .85f ? 3 : effort >= 1.15f ? 5 : 4;
        marks = new float[count];
        for (int i = 0; i < count; i++) marks[i] = (i + 1f) / (count + 1f);
        completed = new boolean[count];
        duration = 4.2f * count / 4f;
    }

    @Override String instruction() { return "Tap the hook control as the marker crosses each beat."; }
    @Override float duration() { return duration; }
    @Override int requiredPresses() { return marks.length; }
    @Override Control nextInput() { return Control.USE; }
    @Override float beatTolerance() { return .055f + rodLevel * .0125f; }

    @Override float marker() {
        float cycle = elapsed / SWEEP_SECONDS % 2f;
        return cycle <= 1f ? cycle : 2f - cycle;
    }

    @Override List<Float> beats() {
        var remaining = new ArrayList<Float>();
        for (int i = 0; i < marks.length; i++) if (!completed[i]) remaining.add(marks[i]);
        return List.copyOf(remaining);
    }

    @Override Outcome accept() {
        int mark = -1;
        for (int i = 0; i < marks.length; i++)
            if (!completed[i] && Math.abs(marker() - marks[i]) <= beatTolerance()) mark = i;
        if (mark < 0) return Outcome.MISSED;
        completed[mark] = true;
        return super.accept();
    }
}
