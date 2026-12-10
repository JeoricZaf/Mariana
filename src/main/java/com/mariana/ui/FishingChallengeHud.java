package com.mariana.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.mariana.model.FishingChallenge;
import com.mariana.model.FishingView;
import com.mariana.model.GameSettings;

/** Open taut braided fishing line HUD floating in the lower-center focal zone. */
public final class FishingChallengeHud {
    private static final float CENTER = 640f, LEFT = 442f, WIDTH = 396f, BASE_WASH_BOTTOM = 160f;
    /** Clearance kept between the top of an active spoken Line's paper and the fishing wash. */
    public static final float LINE_GAP = 14f;
    private static float washBottom = BASE_WASH_BOTTOM, ruler = washBottom + 64f, countdownY = ruler - 24f;
    private static final Color TEXT = CoastalStyle.IVORY;
    private static final Color TRACK = CoastalStyle.MIST;
    private static final Color BAND = CoastalStyle.SEAFOAM;
    private static final Color BRASS = CoastalStyle.AMBER;
    private static final Color CAUTION = CoastalStyle.CORAL;
    private static final Color OUTLINE = CoastalStyle.SLATE;

    private static int lastPresses = -1;
    private static float rippleAge = 1f;
    private static float rippleX = CENTER;

    private FishingChallengeHud() {}

    public static void draw(GameHud hud, FishingView fish, GameSettings settings) {
        draw(hud, fish, settings, 0f);
    }

    /** Draws the challenge; with a spoken Line up ({@code lineTop > 0}) the whole band sits clear above its paper. */
    public static void draw(GameHud hud, FishingView fish, GameSettings settings, float lineTop) {
        washBottom = lineTop > 0 ? Math.max(BASE_WASH_BOTTOM, lineTop + LINE_GAP) : BASE_WASH_BOTTOM;
        ruler = washBottom + 64f;
        countdownY = ruler - 24f;
        FishingChallenge.View challenge = fish.challenge();
        if (challenge.mode() == FishingChallenge.Mode.NONE) {
            lastPresses = -1;
            rippleAge = 1f;
            return;
        }

        // Track press hits to trigger expanding sea-foam water ripple
        if (lastPresses >= 0 && challenge.presses() > lastPresses) {
            rippleAge = 0f;
            rippleX = at(challenge.mode() == FishingChallenge.Mode.TENSION || challenge.mode() == FishingChallenge.Mode.FINE_TENSION
                ? fish.tension() : challenge.marker());
        }
        lastPresses = challenge.presses();
        rippleAge = Math.min(1f, rippleAge + 0.045f);

        // Open feathered ink wash behind taut fishing line (no hard dialog box)
        hud.fishingWash(380f, washBottom, 520f, 134f, 0.96f);

        String use = SettingsMenu.binding(settings, GameSettings.Action.USE);
        boolean click = settings.binding(GameSettings.Action.USE) == -1;
        String title = challenge.mode().label();
        String prompt = "";
        String keyPrompt = null;
        boolean mousePrompt = false;
        boolean showMarks = challenge.mode() == FishingChallenge.Mode.MASH
            || challenge.mode() == FishingChallenge.Mode.ALTERNATE
            || challenge.mode() == FishingChallenge.Mode.RHYTHM
            || challenge.mode() == FishingChallenge.Mode.TIMING && challenge.requiredPresses() > 1;

        switch (challenge.mode()) {
            case TENSION, FINE_TENSION -> {
                float tension = fish.tension();
                boolean hot = tension < challenge.targetStart() || tension > challenge.targetEnd();
                if (challenge.running()) title = "It's running!";
                prompt = challenge.running() || tension > challenge.targetEnd() ? "Release to ease off"
                    : (click ? "Hold" : "Hold " + use) + " to reel - release to ease off";
                mousePrompt = click && !challenge.running() && tension <= challenge.targetEnd();
                braidedLine(hud);
                band(hud, challenge.targetStart(), challenge.targetEnd());
                float shudder = hot ? MathUtils.sin(System.nanoTime() * 1e-9f * 42f) * 2.2f : 0f;
                bobber(hud, tension, shudder, hot ? CAUTION : BRASS);
            }
            case TIMING -> {
                title = "Tap mark";
                prompt = click ? "Click in the glow" : "Press " + use + " in the glow";
                mousePrompt = click;
                braidedLine(hud);
                band(hud, challenge.targetStart(), challenge.targetEnd());
                bobber(hud, challenge.marker(), 0f, BRASS);
            }
            case RHYTHM -> {
                title = "Tap mark";
                prompt = (click ? "Click" : "Press " + use) + " as the bobber crosses each mark";
                mousePrompt = click;
                braidedLine(hud);
                float tolerance = challenge.beatTolerance();
                for (float center : challenge.beats()) {
                    band(hud, center - tolerance, center + tolerance);
                    hud.rect(at(center) - 1f, ruler - 9f, 2f, 18f, TEXT, .92f);
                }
                bobber(hud, challenge.marker(), 0f, BRASS);
            }
            case MASH -> {
                prompt = "Left-click rapidly";
                mousePrompt = true;
                braidedLine(hud);
                countNodes(hud, challenge);
            }
            case SINGLE_TAP -> keyPrompt = "Space";
            case ALTERNATE -> {
                boolean left = challenge.nextInput() == FishingChallenge.Control.LEFT;
                keyPrompt = left ? "A" : "D";
                braidedLine(hud);
                countNodes(hud, challenge);
            }
            case RANDOM_KEY -> keyPrompt = challenge.nextInput().label();
            default -> throw new IllegalStateException("Fishing challenge has no display");
        }

        if (rippleAge < 1f) {
            float r = 10f + rippleAge * 36f;
            hud.ring(rippleX, ruler, r * 2f, BAND, (1f - rippleAge) * 0.9f);
        }

        if (keyPrompt != null) {
            if (challenge.duration() > 0) countdown(hud, challenge);
            hud.fishingKeyPrompt(keyPrompt, CENTER, ruler + 36f, TEXT, BAND);
            return;
        }

        if (challenge.duration() > 0) countdown(hud, challenge);

        // Top row: serif title + progress mark circles
        float titleTop = ruler + 48f;
        if (showMarks && challenge.requiredPresses() > 0) {
            int req = Math.min(challenge.requiredPresses(), 12);
            float titleW = hud.textWidth("bold", title, 18.5f);
            float marksW = req * 11f + Math.max(0, req - 1) * 6f;
            float totalW = titleW + 14f + marksW;
            float startX = CENTER - totalW / 2f;
            hud.text("bold", title, startX, titleTop, 18.5f, TEXT);
            float mx = startX + titleW + 14f + 5.5f;
            float my = titleTop - 8f;
            for (int i = 0; i < req; i++) {
                boolean hit = i < challenge.presses();
                if (hit) hud.circle(mx + i * 17f, my, 5.5f, BAND, 1f);
                else hud.ring(mx + i * 17f, my, 11f, TEXT, .76f);
            }
        } else {
            hud.centered("bold", title, CENTER, titleTop, 18.5f, TEXT);
        }

        hud.fishingLabel(prompt, CENTER, washBottom + 28f, 14f, CoastalStyle.SAND, false, mousePrompt);
    }

    private static float at(float fraction) {
        return LEFT + WIDTH * MathUtils.clamp(fraction, 0, 1);
    }

    private static void braidedLine(GameHud hud) {
        float fadeW = 36f;
        hud.horizontalGradient(LEFT, ruler - 1f, fadeW, 2f, TEXT, 0f, .52f);
        hud.rect(LEFT + fadeW, ruler - 1f, WIDTH - fadeW * 2f, 2f, TEXT, .55f);
        hud.horizontalGradient(LEFT + WIDTH - fadeW, ruler - 1f, fadeW, 2f, TEXT, .52f, 0f);
        // Subtle quarter ticks along the line
        for (int i = 1; i <= 3; i++) {
            float x = at(i / 4f);
            hud.rect(x - .6f, ruler - 4f, 1.2f, 8f, TRACK, .36f);
        }
    }

    private static void band(GameHud hud, float start, float end) {
        float left = at(start), right = at(end);
        hud.fishingBand(left - 8f, ruler - 14f, Math.max(16f, right - left + 16f), 28f);
        hud.rect(left, ruler - 2f, Math.max(2f, right - left), 4f, BAND, .95f);
        hud.rect(left - .75f, ruler - 6f, 1.5f, 12f, TEXT, .88f);
        hud.rect(right - .75f, ruler - 6f, 1.5f, 12f, TEXT, .88f);
    }

    /** Hand-inked cork/brass bobber gliding along the braided fishing line. */
    private static void bobber(GameHud hud, float fraction, float shudderX, Color topColor) {
        float x = at(fraction) + shudderX;
        // Drop shadow halo
        hud.circle(x, ruler, 12f, OUTLINE, .45f);
        // Vertical quill stem
        hud.rect(x - 1f, ruler - 16f, 2f, 32f, TEXT, .95f);
        // Outer dark ink rim
        hud.circle(x, ruler + 2f, 8.6f, OUTLINE, .95f);
        // Upper brass/cork body
        hud.circle(x, ruler + 2f, 7.0f, topColor, 1f);
        // Lower ivory float band
        hud.rect(x - 5.5f, ruler - 3f, 11f, 3.5f, TEXT, .95f);
        // Small sea-foam bead at stem base
        hud.circle(x, ruler - 10f, 3.2f, OUTLINE, .95f);
        hud.circle(x, ruler - 10f, 2.2f, BAND, 1f);
    }

    private static void countNodes(GameHud hud, FishingChallenge.View challenge) {
        int total = Math.max(1, challenge.requiredPresses());
        for (int i = 0; i < total; i++) {
            float x = at((i + .5f) / total);
            boolean done = i < challenge.presses();
            if (done) hud.circle(x, ruler, 6.5f, BAND, 1f);
            else hud.ring(x, ruler, 12f, TRACK, .65f);
        }
    }

    private static void countdown(GameHud hud, FishingChallenge.View challenge) {
        float remaining = 1f - MathUtils.clamp(challenge.elapsed() / challenge.duration(), 0, 1);
        hud.rect(LEFT + 40f, countdownY, WIDTH - 80f, 2f, TRACK, .24f);
        hud.rect(LEFT + 40f, countdownY, (WIDTH - 80f) * remaining, 2f, remaining < .25f ? CAUTION : BAND, .86f);
    }
}
