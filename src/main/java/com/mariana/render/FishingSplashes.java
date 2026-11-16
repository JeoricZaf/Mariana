package com.mariana.render;

import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;

/** Brief foam marks composited by the ocean fragment shader. */
final class FishingSplashes {
    private static final int LIMIT = 8;
    private static final float LIFETIME = .7f;
    private final float[] marks = new float[LIMIT * 4];
    private final Vector3 struggle = new Vector3();
    private int count, lastCatch, lastFightPulse;
    private boolean castLanded, onLine;

    void update(SceneState scene) {
        if (scene.cinematic) {
            count = 0;
            castLanded = onLine = false;
            lastCatch = scene.catchSerial;
            return;
        }
        int expired = 0;
        while (expired < count && scene.time - marks[expired * 4 + 2] >= LIFETIME) expired++;
        if (expired > 0) {
            count -= expired;
            System.arraycopy(marks, expired * 4, marks, 0, count * 4);
        }
        boolean landed = scene.fishing && scene.castFlight >= 1;
        if (landed && !castLanded) add(scene.baitX, scene.baitZ, scene.time, .55f);
        castLanded = landed;

        boolean fighting = scene.fishing && scene.fishOnLine;
        int pulse = (int)(scene.fightSeconds / .32f);
        if (fighting && (!onLine || pulse != lastFightPulse)) {
            FishingMotion.struggle(scene.baitX, scene.baitZ, scene.fightSeconds, struggle);
            add(struggle.x, struggle.z, scene.time, .75f);
        }
        onLine = fighting;
        lastFightPulse = pulse;

        if (scene.catchSerial != lastCatch) {
            lastCatch = scene.catchSerial;
            for (int i = 0; i < 5; i++) {
                double angle = i * Math.PI * 2 / 5;
                float radius = .20f + i * .075f;
                add(scene.catchX + (float)Math.cos(angle) * radius,
                    scene.catchZ + (float)Math.sin(angle) * radius, scene.time, 1f);
            }
        }
    }

    private void add(float x, float z, float time, float strength) {
        if (count == LIMIT) {
            count--;
            System.arraycopy(marks, 4, marks, 0, count * 4);
        }
        int offset = count++ * 4;
        marks[offset] = x;
        marks[offset + 1] = z;
        marks[offset + 2] = time;
        marks[offset + 3] = strength;
    }

    void bind(ShaderProgram shader) {
        shader.setUniformi("u_fishingSplashCount", count);
        if (count > 0) shader.setUniform4fv("u_fishingSplashes[0]", marks, 0, count * 4);
    }
}
