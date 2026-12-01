package com.mariana.ui;

/**
 * Reusable state and timing controller for Mariana's loading screen.
 *
 * <p>Supports two flows:
 * <ul>
 *   <li>{@link #startStartup()}: starts fully opaque with the sea-ink glow, centered logo, and wave
 *       indicator already visible, then fades out smoothly once {@link #markReady()} is called.</li>
 *   <li>{@link #startTransition()} / {@link #startTransition(boolean)}: fades to black first. If
 *       {@link #markReady()} arrives before the fade completes, it fades straight back out without
 *       showing the wave indicator. Otherwise, it fades in the glow and waves, holds briefly so the
 *       indicator never flickers, and fades out smoothly once ready.</li>
 * </ul>
 */
public final class LoadingTransition {
    public static final float DEFAULT_FADE_IN = 0.28f;
    public static final float DEFAULT_INDICATOR_FADE_IN = 0.22f;
    public static final float DEFAULT_MIN_HOLD = 0.50f;
    public static final float DEFAULT_FADE_OUT = 0.32f;

    public enum Phase {
        IDLE,
        FADING_IN,
        LOADING,
        FADING_OUT
    }

    private final float fadeInDuration;
    private final float indicatorFadeInDuration;
    private final float minHoldDuration;
    private final float fadeOutDuration;

    private Phase phase = Phase.IDLE;
    private boolean showLogo;
    private boolean ready;
    private float minCovered;
    private float phaseTime;
    private float elapsed;
    private float backdropAlpha;
    private float glowAlpha;
    private float indicatorAlpha;
    private float logoAlpha;
    private float fadeOutStartBackdrop;
    private float fadeOutStartGlow;
    private float fadeOutStartIndicator;
    private float fadeOutStartLogo;

    public LoadingTransition() {
        this(DEFAULT_FADE_IN, DEFAULT_INDICATOR_FADE_IN, DEFAULT_MIN_HOLD, DEFAULT_FADE_OUT);
    }

    public LoadingTransition(float fadeInDuration, float indicatorFadeInDuration, float minHoldDuration, float fadeOutDuration) {
        this.fadeInDuration = Math.max(0.01f, fadeInDuration);
        this.indicatorFadeInDuration = Math.max(0.01f, indicatorFadeInDuration);
        this.minHoldDuration = Math.max(0f, minHoldDuration);
        this.fadeOutDuration = Math.max(0.01f, fadeOutDuration);
    }

    /** Begins the startup loading screen immediately visible with the centered logo and waves. */
    public void startStartup() {
        phase = Phase.LOADING;
        showLogo = true;
        ready = false;
        minCovered = 0f;
        phaseTime = indicatorFadeInDuration;
        elapsed = 0f;
        backdropAlpha = 1f;
        glowAlpha = 1f;
        indicatorAlpha = 1f;
        logoAlpha = 1f;
    }

    /** Begins a return/scene transition (short fade to black, then glow + waves if still loading). */
    public void startTransition() {
        startTransition(false);
    }

    /** Begins a transition with optional centered logo. */
    public void startTransition(boolean showLogo) {
        startTransition(showLogo, 0f);
    }

    /**
     * Begins a transition that stays fully covered for at least {@code minCovered} seconds, even
     * when the target view is ready sooner. Fades in and out are extra.
     */
    public void startTransition(boolean showLogo, float minCovered) {
        this.minCovered = Math.max(0f, minCovered);
        phase = Phase.FADING_IN;
        this.showLogo = showLogo;
        ready = false;
        phaseTime = 0f;
        elapsed = 0f;
        backdropAlpha = 0f;
        glowAlpha = 0f;
        indicatorAlpha = 0f;
        logoAlpha = 0f;
    }

    /** Marks the target view as ready to reveal. */
    public void markReady() {
        ready = true;
    }

    /** Clears the loading overlay immediately. */
    public void reset() {
        phase = Phase.IDLE;
        showLogo = false;
        ready = false;
        minCovered = 0f;
        phaseTime = 0f;
        elapsed = 0f;
        backdropAlpha = 0f;
        glowAlpha = 0f;
        indicatorAlpha = 0f;
        logoAlpha = 0f;
    }

    /** Advances timers by {@code dt} seconds. Returns {@code true} while the overlay is active. */
    public boolean advance(float dt) {
        if (phase == Phase.IDLE) return false;
        float step = Math.max(0f, dt);
        elapsed += step;
        phaseTime += step;

        switch (phase) {
            case FADING_IN: {
                float t = clamp01(phaseTime / fadeInDuration);
                backdropAlpha = smooth(t);
                glowAlpha = 0f;
                indicatorAlpha = 0f;
                logoAlpha = 0f;
                if (t >= 1f) {
                    backdropAlpha = 1f;
                    if (ready && minCovered == 0f) {
                        beginFadeOut();
                    } else {
                        phase = Phase.LOADING;
                        phaseTime = 0f;
                    }
                }
                break;
            }
            case LOADING: {
                backdropAlpha = 1f;
                float reveal = smooth(clamp01(phaseTime / indicatorFadeInDuration));
                glowAlpha = reveal;
                indicatorAlpha = reveal;
                logoAlpha = showLogo ? reveal : 0f;
                if (ready && phaseTime >= Math.max(indicatorFadeInDuration + minHoldDuration, minCovered)) {
                    beginFadeOut();
                }
                break;
            }
            case FADING_OUT: {
                float t = clamp01(phaseTime / fadeOutDuration);
                float remain = 1f - smooth(t);
                backdropAlpha = fadeOutStartBackdrop * remain;
                glowAlpha = fadeOutStartGlow * remain;
                indicatorAlpha = fadeOutStartIndicator * remain;
                logoAlpha = fadeOutStartLogo * remain;
                if (t >= 1f) {
                    reset();
                }
                break;
            }
            default:
                break;
        }
        return phase != Phase.IDLE;
    }

    private void beginFadeOut() {
        fadeOutStartBackdrop = backdropAlpha;
        fadeOutStartGlow = glowAlpha;
        fadeOutStartIndicator = indicatorAlpha;
        fadeOutStartLogo = logoAlpha;
        phase = Phase.FADING_OUT;
        phaseTime = 0f;
    }

    public boolean active() { return phase != Phase.IDLE; }
    /** True while the overlay fully covers the view and holds: the view behind it should stay frozen. */
    public boolean covering() { return phase == Phase.LOADING; }
    public Phase phase() { return phase; }
    public boolean ready() { return ready; }
    public boolean showLogo() { return showLogo; }

    /** True when the backdrop fully covers the viewport (safe moment to swap scenes). */
    public boolean isOpaque() { return phase == Phase.LOADING || backdropAlpha >= 0.999f; }

    public float backdropAlpha() { return backdropAlpha; }
    public float glowAlpha() { return glowAlpha; }
    public float indicatorAlpha() { return indicatorAlpha; }
    public float logoAlpha() { return logoAlpha; }
    public float elapsed() { return elapsed; }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static float smooth(float t) {
        return t * t * (3f - 2f * t);
    }
}
