package com.mariana.model;

/**
 * Hold to reel and keep the line's tension inside a band. Strong fish make runs: every few seconds
 * they pull hard and strip line, so the player must ease off instead of reeling against them.
 * The fish is landed once the line is reeled in to the rail.
 */
final class TensionChallenge extends FishingChallenge {
    static final float RUN_PERIOD = 4.5f, RUN_START = 2.4f, RUN_LENGTH = 1.3f, RUN_SPEED = 1.1f;
    static final float START_TENSION = .32f, RAIL = 1.35f;
    private final float runs;
    private float tension = START_TENSION, lineOut = RAIL, over, slack, fightSeconds;

    TensionChallenge(Mode mode, int rodLevel, float effort, float runs) {
        super(mode, rodLevel, effort);
        if (!mode.usesTension()) throw new IllegalArgumentException("Tension fights need a tension mode");
        if (!Float.isFinite(runs) || runs < 0f || runs > 1f) throw new IllegalArgumentException("Run strength out of range");
        this.runs = runs;
    }

    private boolean fine() { return mode() == Mode.FINE_TENSION; }

    @Override String instruction() {
        return runs > 0f ? "Hold to reel. Ease off when the fish runs." : "Hold to reel and keep the tension in the band.";
    }

    @Override float duration() { return 0; }
    @Override Control nextInput() { return null; }
    @Override int requiredPresses() { return 0; }

    @Override float targetStart() { return (fine() ? .4125f : .325f) + movingBandOffset(); }
    @Override float targetEnd() { return (fine() ? .5875f : .675f) + movingBandOffset(); }

    private float movingBandOffset() {
        return fine() ? .18f * (float) Math.sin(elapsed * .65f - .9f) : 0f;
    }

    @Override void hooked(float castDistance) { lineOut = Math.max(RAIL, castDistance); }
    @Override float tension() { return tension; }
    @Override float lineOut(float castDistance) { return lineOut; }
    @Override boolean running() { return running(fightSeconds); }

    boolean running(float fightSeconds) {
        if (runs <= 0f) return false;
        float phase = fightSeconds % RUN_PERIOD;
        return phase >= RUN_START && phase < RUN_START + RUN_LENGTH;
    }

    @Override float pull(float fightSeconds, int fishId) {
        return running(fightSeconds) ? 1f : super.pull(fightSeconds, fishId);
    }

    @Override float runSpeed(float fightSeconds) {
        return running(fightSeconds) ? RUN_SPEED * runs * effort : 0f;
    }

    /** Reeling a bigger fish wins less line per second. */
    float reelSpeed(FishingRod rod) { return rod.reelSpeed() / effort; }

    @Override Outcome step(float dt, float fightSeconds, float pull, boolean reeling, FishingRod rod) {
        this.fightSeconds = fightSeconds;
        elapsed += dt;
        float rate = reeling ? (.24f + .24f * pull) * (1 - rod.level() * .1f) : -.50f + .12f * pull;
        tension = Math.max(0, Math.min(1, tension + dt * rate * (fine() ? .60f : 1f)));
        over = tension > targetEnd() ? over + dt : 0;
        slack = tension < targetStart() ? slack + dt : 0;
        if (over >= (fine() ? 2.8f : .8f)) return Outcome.SNAPPED;
        if (slack >= (fine() ? 3.8f : 1.8f)) return Outcome.SLACKED;
        lineOut = Math.max(RAIL, lineOut + dt * ((reeling ? -reelSpeed(rod) : .18f * pull) + runSpeed(fightSeconds)));
        return lineOut <= RAIL ? Outcome.WON : Outcome.WAITING;
    }

    @Override Outcome update(float dt) {
        elapsed += dt;
        return Outcome.WAITING;
    }
}
