package com.mariana.ui;

/** Verifies startup, fast-fade, and held-loading flows for {@link LoadingTransition}. */
public final class LoadingTransitionChecks {
    public static void verify() {
        verifyStartupFlow();
        verifyFastTransitionSkipsWaves();
        verifySlowTransitionHoldsBeforeFadeOut();
        verifyReset();
        verifyMinimumCoveredTime();
    }

    private static void verifyMinimumCoveredTime() {
        LoadingTransition loading = new LoadingTransition();
        loading.startTransition(false, 3f);
        loading.markReady();
        loading.advance(LoadingTransition.DEFAULT_FADE_IN);
        check(loading.phase() == LoadingTransition.Phase.LOADING && loading.covering(),
            "A minimum covered time skips the fast fade-out");
        for (int i = 0; i < 28; i++) loading.advance(.1f);
        check(loading.phase() == LoadingTransition.Phase.LOADING, "Stays covered until the minimum time passes");
        loading.advance(.25f);
        check(loading.phase() == LoadingTransition.Phase.FADING_OUT && !loading.covering(),
            "Fades out once ready and the minimum covered time has passed");

        LoadingTransition slow = new LoadingTransition();
        slow.startTransition(false, 3f);
        slow.advance(LoadingTransition.DEFAULT_FADE_IN);
        for (int i = 0; i < 50; i++) slow.advance(.1f);
        check(slow.phase() == LoadingTransition.Phase.LOADING, "Stays covered past the minimum while not ready");
        slow.markReady();
        slow.advance(.01f);
        check(slow.phase() == LoadingTransition.Phase.FADING_OUT, "Fades out as soon as ready after the minimum");
    }

    private static void verifyStartupFlow() {
        LoadingTransition loading = new LoadingTransition();
        loading.startStartup();
        check(loading.active() && loading.isOpaque(), "Startup begins immediately opaque");
        check(loading.showLogo() && loading.logoAlpha() == 1f, "Startup shows logo at full opacity");
        check(loading.glowAlpha() == 1f && loading.indicatorAlpha() == 1f, "Startup shows glow and waves immediately");

        loading.markReady();
        // Should hold at least DEFAULT_MIN_HOLD before fading out.
        loading.advance(LoadingTransition.DEFAULT_MIN_HOLD * 0.5f);
        check(loading.phase() == LoadingTransition.Phase.LOADING, "Startup holds briefly for smoothness");

        loading.advance(LoadingTransition.DEFAULT_MIN_HOLD);
        check(loading.phase() == LoadingTransition.Phase.FADING_OUT, "Startup transitions to fade-out once hold completes");

        loading.advance(LoadingTransition.DEFAULT_FADE_OUT);
        check(!loading.active() && loading.backdropAlpha() == 0f && loading.logoAlpha() == 0f,
            "Startup clears cleanly after fade-out");
    }

    private static void verifyFastTransitionSkipsWaves() {
        LoadingTransition loading = new LoadingTransition();
        loading.startTransition();
        check(loading.active() && !loading.isOpaque() && !loading.showLogo(), "Transition starts fading in without logo");

        // Ready arrives before fade-in completes.
        loading.advance(LoadingTransition.DEFAULT_FADE_IN * 0.5f);
        loading.markReady();
        loading.advance(LoadingTransition.DEFAULT_FADE_IN * 0.6f);
        check(loading.phase() == LoadingTransition.Phase.FADING_OUT, "Fast transition skips loading screen");
        check(loading.indicatorAlpha() == 0f && loading.glowAlpha() == 0f, "Fast transition never flashes waves");

        loading.advance(LoadingTransition.DEFAULT_FADE_OUT);
        check(!loading.active(), "Fast transition completes cleanly");
    }

    private static void verifySlowTransitionHoldsBeforeFadeOut() {
        LoadingTransition loading = new LoadingTransition();
        loading.startTransition();
        loading.advance(LoadingTransition.DEFAULT_FADE_IN);
        check(loading.phase() == LoadingTransition.Phase.LOADING && loading.isOpaque(),
            "Slow transition enters LOADING when not ready by end of fade-in");

        loading.advance(LoadingTransition.DEFAULT_INDICATOR_FADE_IN);
        check(loading.glowAlpha() == 1f && loading.indicatorAlpha() == 1f && loading.logoAlpha() == 0f,
            "Slow transition fades in glow and waves without logo");

        loading.markReady();
        loading.advance(LoadingTransition.DEFAULT_MIN_HOLD * 0.4f);
        check(loading.phase() == LoadingTransition.Phase.LOADING,
            "Slow transition honors minimum hold time after indicator appears");

        loading.advance(LoadingTransition.DEFAULT_MIN_HOLD * 0.7f);
        check(loading.phase() == LoadingTransition.Phase.FADING_OUT,
            "Slow transition fades out once ready and minimum hold has elapsed");

        loading.advance(LoadingTransition.DEFAULT_FADE_OUT);
        check(!loading.active(), "Slow transition clears after fade-out");
    }

    private static void verifyReset() {
        LoadingTransition loading = new LoadingTransition();
        loading.startStartup();
        loading.reset();
        check(!loading.active() && loading.backdropAlpha() == 0f && loading.indicatorAlpha() == 0f,
            "Reset clears active state immediately");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
