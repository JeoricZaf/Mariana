package com.mariana.model;

/**
 * Press as the swinging marker crosses the band. Bigger fish narrow the band and need two clean hits,
 * one per pass: after a hit the marker must leave the band before the next press counts.
 */
final class TimingChallenge extends FishingChallenge {
    private final float start, end, duration;
    private final int required;
    private boolean armed = true;

    TimingChallenge(int rodLevel, float effort) {
        super(Mode.TIMING, rodLevel, effort);
        float typicalStart = .38f - rodLevel * .035f, typicalEnd = .65f + rodLevel * .035f;
        float centre = (typicalStart + typicalEnd) * .5f, half = (typicalEnd - typicalStart) * .5f / effort;
        start = centre - half;
        end = centre + half;
        required = effort >= 1.15f ? 2 : 1;
        duration = (2.8f + rodLevel * .2f) * required;
    }

    @Override String instruction() { return "Press the hook control when the marker enters the band."; }
    @Override float duration() { return duration; }
    @Override int requiredPresses() { return required; }
    @Override Control nextInput() { return Control.USE; }
    @Override float targetStart() { return start; }
    @Override float targetEnd() { return end; }
    @Override float beatTolerance() { return .16f + rodLevel * .035f; }

    @Override float marker() {
        float cycle = elapsed % 2f;
        return cycle <= 1f ? cycle : 2f - cycle;
    }

    private boolean inBand() { return marker() >= start && marker() <= end; }

    @Override Outcome accept() {
        if (!inBand()) return Outcome.MISSED;
        if (!armed) return Outcome.WAITING;
        armed = false;
        return super.accept();
    }

    @Override Outcome update(float dt) {
        Outcome result = super.update(dt);
        if (!inBand()) armed = true;
        return result;
    }
}
