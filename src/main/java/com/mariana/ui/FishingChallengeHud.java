package com.mariana.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.mariana.model.FishingChallenge;
import com.mariana.model.FishingView;
import com.mariana.model.GameSettings;

/** The live ruler uses the same positions and timing windows as the fishing model. */
public final class FishingChallengeHud {
    private static final float CENTER = 640, LEFT = 518, WIDTH = 244, RULER = 140;
    private static final Color TEXT = Color.valueOf("FFF7E6");
    private static final Color TRACK = Color.valueOf("C1D5D7");
    private static final Color BAND = Color.valueOf("7BD9D2");
    private static final Color CAUTION = Color.valueOf("FFD195");
    private static final Color MARKER_EDGE = Color.valueOf("11191F");

    private FishingChallengeHud() {}

    public static void draw(GameHud hud, FishingView fish, GameSettings settings) {
        FishingChallenge.View challenge = fish.challenge();
        if(challenge.mode() == FishingChallenge.Mode.NONE) return;

        hud.fishingShade(352, 64, 576, 156);
        String use = SettingsMenu.binding(settings, GameSettings.Action.USE);
        boolean click = settings.binding(GameSettings.Action.USE) == -1;
        String title = challenge.mode().label();
        String prompt;
        boolean mousePrompt = false;
        switch(challenge.mode()) {
            case TENSION -> {
                float tension = fish.tension();
                prompt = tension > .85f ? "Release to ease off"
                    : (click ? "Hold" : "Hold " + use) + " to reel. Release to ease off.";
                mousePrompt = click && tension <= .85f;
                ruler(hud);
                band(hud, .15f, .85f);
                marker(hud, tension, tension < .15f || tension > .85f ? CAUTION : TEXT);
            }
            case TIMING -> {
                title = "Timing";
                prompt = click ? "Click within the highlighted band" : "Press " + use + " within the band";
                mousePrompt = click;
                ruler(hud);
                band(hud, challenge.targetStart(), challenge.targetEnd());
                marker(hud, challenge.marker(), TEXT);
            }
            case RHYTHM -> {
                prompt = (click ? "Click" : "Press " + use) + " as the marker crosses each beat";
                mousePrompt = click;
                ruler(hud);
                float tolerance = challenge.beatTolerance() / challenge.duration();
                for(int i = 0; i < challenge.beats().size(); i++) {
                    float center = challenge.beats().get(i) / challenge.duration();
                    if(i == challenge.presses()) band(hud, center - tolerance, center + tolerance);
                    float height = i == challenge.presses() ? 14 : 8;
                    float alpha = i < challenge.presses() ? .42f : 1;
                    hud.rect(at(center) - 1, RULER - height / 2, 2, height, TEXT, alpha);
                }
                marker(hud, challenge.marker(), TEXT);
            }
            case MASH -> {
                prompt = click ? "Click quickly" : "Tap " + use + " quickly";
                mousePrompt = click;
                countMarks(hud, challenge);
            }
            case ALTERNATE -> {
                boolean left = challenge.nextInput() == FishingChallenge.Control.LEFT;
                String next = SettingsMenu.binding(settings, left ? GameSettings.Action.LEFT : GameSettings.Action.RIGHT);
                prompt = (left ? "Left" : "Right") + " next  /  " + next;
                countMarks(hud, challenge);
            }
            case RANDOM_KEY -> {
                hud.fishingLabel(challenge.nextInput().name(), CENTER, 155, 28, TEXT, true);
                prompt = "Press the shown key";
            }
            default -> throw new IllegalStateException("Fishing challenge has no display");
        }
        if(challenge.mode() == FishingChallenge.Mode.MASH || challenge.mode() == FishingChallenge.Mode.ALTERNATE
            || challenge.mode() == FishingChallenge.Mode.RHYTHM) {
            title += "   " + challenge.presses() + " / " + challenge.requiredPresses();
        }
        if(challenge.duration() > 0) countdown(hud, challenge);
        hud.fishingLabel(title, CENTER, 180, 24, TEXT, true);
        hud.fishingLabel(prompt, CENTER, 111, 21, TEXT, false, mousePrompt);
    }

    private static float at(float fraction) {
        return LEFT + WIDTH * MathUtils.clamp(fraction, 0, 1);
    }

    private static void ruler(GameHud hud) {
        hud.rect(LEFT, RULER - .75f, WIDTH, 1.5f, TRACK, .82f);
        for(int i = 0; i <= 20; i++) {
            float height = i % 5 == 0 ? 9 : 5;
            hud.rect(at(i / 20f) - .75f, RULER - height / 2, 1.5f, height, TRACK, .84f);
        }
    }

    private static void band(GameHud hud, float start, float end) {
        float left = at(start), right = at(end);
        hud.fishingBand(left - 6, RULER - 9, right - left + 12, 18);
        hud.rect(left, RULER - 2.5f, right - left, 5, BAND, 1);
        hud.rect(left - .75f, RULER - 5, 1.5f, 10, TEXT, 1);
        hud.rect(right - .75f, RULER - 5, 1.5f, 10, TEXT, 1);
    }

    private static void marker(GameHud hud, float fraction, Color color) {
        float x = at(fraction);
        hud.rect(x - 2.5f, RULER - 14, 5, 28, MARKER_EDGE, .95f);
        hud.rect(x - 1.25f, RULER - 13, 2.5f, 26, color, 1);
    }

    private static void countMarks(GameHud hud, FishingChallenge.View challenge) {
        for(int i = 0; i < challenge.requiredPresses(); i++) {
            float x = at((i + .5f) / challenge.requiredPresses());
            boolean done = i < challenge.presses();
            hud.rect(x - 9, RULER - 2, 18, 4, done ? BAND : TRACK, done ? 1 : .44f);
        }
    }

    private static void countdown(GameHud hud, FishingChallenge.View challenge) {
        float remaining = 1 - MathUtils.clamp(challenge.elapsed() / challenge.duration(), 0, 1);
        hud.rect(LEFT, 122, WIDTH, 1.5f, TRACK, .3f);
        hud.rect(LEFT, 122, WIDTH * remaining, 1.5f, remaining < .25f ? CAUTION : TEXT, .85f);
    }
}
