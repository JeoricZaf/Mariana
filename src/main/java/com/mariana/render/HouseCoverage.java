package com.mariana.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.AshoreDirector;

import static com.mariana.model.HousePlan.*;
import static com.mariana.model.HousePlan.Fixture.*;

/** House-local eye positions, gaze targets, vertical FOV and time to settle into each gaze. */
enum HouseCoverage {
    WALK_IN(ENTRY_X, SLAB+EyeHeight.CHILD_STANDING, ENTRY_Z, 2.10f, 1.43f, -3.35f, 62, 0),
    HOME(2.18f, SLAB+EyeHeight.CHILD_STANDING, -1.44f, 1.92f, 1.43f, -3.66f, 62, 2.15f),
    CHAIR(DINNER_APPROACH_X, SLAB+EyeHeight.CHILD_STANDING, DINNER_APPROACH_Z, 1.64f, 1.39f, -3.78f, 62, 1.7f),
    MAMA(CHAIR_RIGHT.x, SLAB+EyeHeight.CHILD_SEATED, CHAIR_RIGHT.z, 1.63f, 1.39f, -3.83f, 62, 1.0f),
    PROUD_PAPA(CHAIR_RIGHT.x, SLAB+EyeHeight.CHILD_SEATED, CHAIR_RIGHT.z, 2.65f, 1.58f, -1.72f, 52, .9f),
    CAKE_AND_VINCENT(CHAIR_RIGHT.x, SLAB+EyeHeight.CHILD_SEATED, CHAIR_RIGHT.z, 1.10f, .99f, -3.03f, 66, 1.1f),
    TOMORROW(CHAIR_RIGHT.x, SLAB+EyeHeight.CHILD_SEATED, CHAIR_RIGHT.z, 2.65f, 1.58f, -1.72f, 52, 1f),

    OLD_PAN(CHAIR_RIGHT.x, SLAB+EyeHeight.ADULT_SEATED, CHAIR_RIGHT.z, TABLE.x-.22f, .96f, TABLE.z-.09f, 55, 0),
    DINNER_NEWS(CHAIR_RIGHT.x, SLAB+EyeHeight.ADULT_SEATED, CHAIR_RIGHT.z, CHAIR_BACK.x, 1.29f, CHAIR_BACK.z, 52, 1.05f),
    EMPTY_CHAIR(CHAIR_RIGHT.x, SLAB+EyeHeight.ADULT_SEATED, CHAIR_RIGHT.z, CHAIR_LEFT.x, .98f, CHAIR_LEFT.z, 52, 1.25f),

    // Day 4: Carlo stands beside the right-hand chair, outboard of it, while he talks with Vincent.
    VINCENT(CHAIR_RIGHT.x+.30f, SLAB+EyeHeight.ADULT_STANDING, CHAIR_RIGHT.z, VINCENT_X, 1.46f, VINCENT_Z, 55, .9f),
    NOTEBOOK(CHAIR_RIGHT.x+.30f, SLAB+EyeHeight.ADULT_STANDING, CHAIR_RIGHT.z, TABLE.x, TABLE_TOP, TABLE.z, 55, .95f),
    TELEVISION(NEWS_SEAT_X, SLAB+EyeHeight.ADULT_SEATED, NEWS_SEAT_Z, TV_X, TV_Y, TV_Z, 43, 0),
    MARIA_IN_DARK(NEWS_SEAT_X, SLAB+EyeHeight.ADULT_SEATED, NEWS_SEAT_Z, NEWS_SEAT_X+.12f, 1.23f, NEWS_MARIA_Z, 48, 1.15f),
    VINCENT_IN_DARK(NEWS_SEAT_X, SLAB+EyeHeight.ADULT_SEATED, NEWS_SEAT_Z, VINCENT_X, 1.46f, VINCENT_Z, 49, 1.8f);

    final float x, y, z, aimX, aimY, aimZ, fov, turnSeconds;

    HouseCoverage(float x, float y, float z, float aimX, float aimY, float aimZ, float fov, float turnSeconds) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.aimX = aimX;
        this.aimY = aimY;
        this.aimZ = aimZ;
        this.fov = fov;
        this.turnSeconds = turnSeconds;
    }

    static void frame(PerspectiveCamera camera, AshoreDirector ashore, boolean steady) {
        frame(camera, ashore.shot(), ashore.lineIndex(), ashore.lineTime(), ashore.shotTime(), steady);
    }

    static void frame(PerspectiveCamera camera, String shot, int line, float time, float shotTime, boolean steady) {
        float sway = steady ? 0 : shotTime;
        switch (shot) {
            case "arrive-home" -> HOME.frame(camera, WALK_IN, shotTime, sway);
            case "birthday-at-home" -> {
                switch (line) {
                    case 0 -> {
                        if (time < CHAIR.turnSeconds) CHAIR.frame(camera, HOME, time, sway);
                        else MAMA.frame(camera, CHAIR, time-CHAIR.turnSeconds, sway);
                    }
                    case 1 -> PROUD_PAPA.frame(camera, MAMA, time, sway);
                    case 2 -> CAKE_AND_VINCENT.frame(camera, PROUD_PAPA, time, sway);
                    default -> TOMORROW.frame(camera, CAKE_AND_VINCENT, time, sway);
                }
            }
            case "dinner-news" -> OLD_PAN.frame(camera, OLD_PAN, time, sway);
            case "dinner-together" -> {
                if (line == 0) DINNER_NEWS.frame(camera, OLD_PAN, time, sway);
                else if (line == 1) DINNER_NEWS.frame(camera, DINNER_NEWS, time, sway);
                else EMPTY_CHAIR.frame(camera, DINNER_NEWS, time, sway);
            }
            case "brothers-catch-up" -> {
                if (line == 0) VINCENT.frame(camera, VINCENT, time, sway);
                else if (line == 1) NOTEBOOK.frame(camera, VINCENT, time, sway);
                else if (line == 2) VINCENT.frame(camera, NOTEBOOK, time, sway);
                else VINCENT.frame(camera, VINCENT, time, sway);
            }
            case "weather-handoff" -> TELEVISION.frame(camera, TELEVISION, time, 0);
            case "evening-blackout" -> {
                if (line == 0) TELEVISION.frame(camera, TELEVISION, time, 0);
                else if (line == 1) MARIA_IN_DARK.frame(camera, TELEVISION, time, 0);
                else VINCENT_IN_DARK.frame(camera, MARIA_IN_DARK, time, 0);
            }
            default -> throw new IllegalArgumentException("No eye position for " + shot);
        }
    }

    void frame(PerspectiveCamera camera, HouseCoverage from, float time, float sway) {
        float t = turnSeconds == 0 ? 1 : HomecomingDirector.ease(time / turnSeconds);
        float bob = (from == WALK_IN || this == CHAIR) && t < 1 ? .025f*MathUtils.sin(t*13)*MathUtils.sin(t*MathUtils.PI) : 0;
        camera.position.set(MathUtils.lerp(from.x, x, t) + .009f*MathUtils.sin(sway*1.4f),
            MathUtils.lerp(from.y, y, t) + bob + .006f*MathUtils.sin(sway*1.8f), MathUtils.lerp(from.z, z, t));
        camera.fieldOfView = MathUtils.lerp(from.fov, fov, t);
        Vector3 start = direction(from);
        Vector3 end = direction(this);
        float startYaw = MathUtils.atan2(start.x, start.z);
        float endYaw = MathUtils.atan2(end.x, end.z);
        float yawDelta = (endYaw - startYaw + 3*MathUtils.PI) % MathUtils.PI2 - MathUtils.PI;
        if (from == MARIA_IN_DARK && this == VINCENT_IN_DARK
            && MathUtils.sin(startYaw + yawDelta*.5f) < 0) {
            yawDelta -= Math.copySign(MathUtils.PI2, yawDelta);
        }
        float yaw = startYaw + yawDelta*t;
        float pitch = MathUtils.lerp((float)Math.asin(start.y), (float)Math.asin(end.y), t);
        float horizontal = MathUtils.cos(pitch);
        camera.direction.set(MathUtils.sin(yaw)*horizontal, MathUtils.sin(pitch),
            MathUtils.cos(yaw)*horizontal).nor();
        camera.up.set(Vector3.Y);
        camera.update();
    }

    private static Vector3 direction(HouseCoverage beat) {
        return new Vector3(beat.aimX-beat.x, beat.aimY-beat.y, beat.aimZ-beat.z).nor();
    }
}
