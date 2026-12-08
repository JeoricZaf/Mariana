package com.mariana.model;

import java.util.List;

import static com.mariana.model.EndingDirector.Beat.*;

/** The Day 5 timeline. The report reads from the story script and a click may skip its lines; the film then runs without input. */
public final class EndingDirector {
    public enum Beat { REPORT, TITLE, ENGINE_FAIL, QUIET_PAUSE, CAPSIZE, CLIMB, PRAYER, FADE, END }

    private record Cue(Beat beat, float seconds) {}

    private static final List<String> CREDIT_NAMES = List.of("Nathaniel Ryan Ponce", "Jeoric Iden Zafra");
    /** Seconds the good-ending epilogue holds on black, including its fade in. */
    public static final float EPILOGUE_SECONDS = 7f;
    /** Shown on black after the title card. Story text: never use an em dash. */
    public static final String GOOD_EPILOGUE = "Carlo made it back before the storm hit. "
        + "Together with Maria and Vincent, the family rode out the typhoon safely.";
    // The radio report, the title card, then the epilogue on black.
    private static final List<Cue> GOOD = List.of(new Cue(REPORT, 0), new Cue(TITLE, 2.4f),
        new Cue(FADE, EPILOGUE_SECONDS), new Cue(END, 0));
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

    public static List<String> credits() { return CREDIT_NAMES; }
    public Beat beat() { return cues.get(index).beat(); }
    public boolean good() { return cues == GOOD; }
    /** The epilogue line while the good ending holds on black, else empty. */
    public String epilogue() { return cues == GOOD && beat() == FADE ? GOOD_EPILOGUE : ""; }
    /** Every beat the good ending plays, in order. */
    public static List<Beat> goodBeats() { return GOOD.stream().map(Cue::beat).toList(); }
    /** Seconds into the current beat; a spoken beat types its line from zero. */
    public float elapsed() { return elapsed; }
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
    public float throttle() {
        return beat() == ENGINE_FAIL ? .33f*starterPull() : 0;
    }

    /** Carlo's three failed pulls on the starter cord in the bad ending. */
    public float starterPull() {
        if (beat() != ENGINE_FAIL) return 0;
        float phase = Math.max(0, Math.min(1, (elapsed-.5f)/2.15f));
        return Math.max(0, (float)Math.sin(phase*Math.PI*2*3));
    }

    public float duration() {
        if (beat() != REPORT) return cues.get(index).seconds();
        if (story.line().isEmpty()) return 0;
        return VoiceBlips.seconds(story.line().equals("Typhoon...") ? 1.3f
            : Math.max(2.6f, 1.2f + story.line().length() * .035f), story.typing());
    }

    /**
     * After {@link StoryRunner#SKIP_GUARD} seconds a click finishes a radio report line still typing,
     * or jumps to the next one once it has typed out. The film beats keep their timing.
     */
    public boolean skipLine() {
        if (beat() != REPORT || story.line().isEmpty() || elapsed < StoryRunner.SKIP_GUARD) return false;
        float typed = story.typing().duration();
        advance((elapsed < typed - 1e-3f ? typed : duration()) - elapsed);
        return true;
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
