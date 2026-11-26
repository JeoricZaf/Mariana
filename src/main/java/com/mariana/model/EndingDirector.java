package com.mariana.model;

import java.util.List;

import static com.mariana.model.EndingDirector.Beat.*;

/** The Day 5 timeline. The report reads from the story script, then the film runs without input. */
public final class EndingDirector {
    public enum Beat { REPORT, TITLE, ENGINE_START, CROSSING, ARRIVAL, DOCKING, REUNION, EVACUATION,
        ENGINE_FAIL, QUIET_PAUSE, CAPSIZE, CLIMB, PRAYER, FADE, END }

    private record Cue(Beat beat, float seconds) {}

    private static final List<String> CREDITS = List.of("Nathaniel Ryan Ponce", "Jeoric Iden Zafra");
    private static final float CREDIT_SECONDS = 4f;
    public static final float GOOD_CROSSING_SECONDS = 2.6f, GOOD_DOCKING_SECONDS = 2.7f;
    private static final List<Cue> GOOD = List.of(new Cue(REPORT, 0), new Cue(TITLE, 2.4f),
        new Cue(ENGINE_START, 2.8f), new Cue(CROSSING, GOOD_CROSSING_SECONDS), new Cue(ARRIVAL, CREDIT_SECONDS),
        new Cue(DOCKING, GOOD_DOCKING_SECONDS), new Cue(REUNION, 3.6f), new Cue(EVACUATION, CREDIT_SECONDS * (CREDITS.size() - 1)),
        new Cue(FADE, 1.2f), new Cue(END, 0));
    private static final List<Cue> BAD = List.of(new Cue(ENGINE_FAIL, 4.6f), new Cue(QUIET_PAUSE, 2.2f), new Cue(CAPSIZE, 4.4f),
        new Cue(CLIMB, 3.2f), new Cue(PRAYER, 3.6f), new Cue(FADE, 1.8f), new Cue(END, 0));

    private final StoryRunner story;
    private final List<Cue> cues;
    private int index;
    private float elapsed;

    EndingDirector(GameSession.Ending ending, StoryRunner story) {
        this.story = story;
        cues = ending == GameSession.Ending.GOOD ? GOOD : BAD;
    }

    public static List<String> credits() { return CREDITS; }
    public Beat beat() { return cues.get(index).beat(); }
    public NpcStaging.Ending shoreCast() {
        Beat beat = beat();
        return cues == GOOD && (beat == REUNION || beat == EVACUATION || beat == FADE)
            ? NpcStaging.ending(beat, progress()) : null;
    }
    public float progress() {
        float seconds = duration();
        return seconds > 0 ? elapsed / seconds : 0;
    }

    public static float capsizeSubmersion(float progress) {
        return capsizeRamp(progress, .43f, .58f);
    }

    public static float capsizeWetness(float progress) {
        return .35f * capsizeRamp(progress, .08f, .22f) + .65f * capsizeRamp(progress, .38f, .54f);
    }

    public static float capsizeBlack(float progress) {
        return capsizeRamp(progress, .85f, .98f);
    }

    public float badEndingBlack() {
        return switch (beat()) {
            case ENGINE_FAIL -> 1-capsizeRamp(elapsed, 0, .5f);
            case CAPSIZE -> capsizeBlack(progress());
            case CLIMB -> 1-capsizeRamp(progress(), .09f, .36f);
            case FADE -> progress();
            case END -> 1;
            default -> 0;
        };
    }

    private static float capsizeRamp(float progress, float start, float end) {
        float t = Math.max(0, Math.min(1, (progress-start)/(end-start)));
        return t*t*(3-2*t);
    }
    public String credit() {
        return switch (beat()) {
            case ARRIVAL -> CREDITS.get(0);
            case EVACUATION -> CREDITS.get(1 + Math.min(CREDITS.size() - 2, (int)(elapsed / CREDIT_SECONDS)));
            default -> "";
        };
    }

    public float throttle() {
        float t = progress();
        return switch (beat()) {
            case ENGINE_FAIL -> .33f*starterPull();
            case ENGINE_START -> t < .48f ? .33f*starterPull() : .35f+(t-.48f)*.75f;
            case CROSSING -> .74f;
            case ARRIVAL -> .72f-.44f*t;
            case DOCKING -> .28f*(1-t);
            default -> 0;
        };
    }

    public float starterPull() {
        int attempts = beat() == ENGINE_FAIL ? 3 : 1;
        float phase = beat() == ENGINE_FAIL ? Math.max(0, Math.min(1, (elapsed-.5f)/2.15f)) : progress();
        return Math.max(0, (float)Math.sin(phase*Math.PI*2*attempts));
    }

    public float duration() {
        if (beat() != REPORT) return cues.get(index).seconds();
        return story.line().isEmpty() ? 0 : story.line().equals("Typhoon...") ? 1.3f
            : Math.max(2.6f, 1.2f + story.line().length() * .035f);
    }

    public void advance(float seconds) {
        if (!(seconds > 0) || !Float.isFinite(seconds)) return;
        while (beat() != END) {
            float remaining = Math.max(0, duration() - elapsed);
            if (seconds < remaining) {
                elapsed += seconds;
                return;
            }
            seconds -= remaining;
            elapsed = 0;
            if (beat() == REPORT) {
                story.advanceLine();
                if (story.cutsceneActive()) continue;
            }
            index++;
            if (cues == BAD && (beat() == PRAYER || beat() == FADE)) story.advanceLine();
        }
    }
}
