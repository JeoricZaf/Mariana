package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.Disposable;
import java.nio.ByteBuffer;
import static org.lwjgl.opengl.GL43.*;

/**
 * Tidewater ShoreSim: foam carried by the surf, sand wetness, stranded foam and flow speed,
 * ping-ponged on the GPU over Malitbog's 64 m x 160 m surf and swash box (x -8..56, z -80..80).
 */
final class ShoreSim implements Disposable {
    static final float SIM_X0 = -8f, SIM_Z0 = -80f, SIM_SX = 64f, SIM_SZ = 160f;
    private static final int[][] RES = {{128, 256}, {192, 384}, {256, 512}};
    private static final float MAX_STEP = .05f;

    private final WaterCoast coast;
    private final SurfFoamLace lace;
    private final int program;
    private final int uSize, uBounds, uTime, uDt, uRoughness, uSimIn, uLace;
    private int stateA, stateB, deposits, width, height, tier = -1;
    private float stepInterval = 1 / 60f, pending;

    ShoreSim(WaterCoast coast, SurfFoamLace lace) {
        this.coast = coast;
        this.lace = lace;
        String shore = Gdx.files.internal("shaders/coast.glsl").readString();
        program = SpectralOcean.computeSource(Gdx.files.internal("shaders/shoresim.comp").readString().replace("#include coast.glsl", shore));
        uSize = glGetUniformLocation(program, "u_simSize");
        uBounds = glGetUniformLocation(program, "u_simBounds");
        uTime = glGetUniformLocation(program, "u_time");
        uDt = glGetUniformLocation(program, "u_dt");
        uRoughness = glGetUniformLocation(program, "u_roughness");
        uSimIn = glGetUniformLocation(program, "u_simIn");
        uLace = glGetUniformLocation(program, "u_laceTex");
        setQuality(2);
    }

    /** 0 Low 128x256 @30 Hz, 1 Medium 192x384 @30 Hz, 2 High 256x512 @60 Hz. Reallocates only on a tier change. */
    void setQuality(int effectsTier) {
        int t = Math.max(0, Math.min(2, effectsTier));
        stepInterval = t == 2 ? 1 / 60f : 1 / 30f;
        if (t == tier) return;
        tier = t;
        release();
        width = RES[t][0];
        height = RES[t][1];
        int unit = glGetInteger(GL_ACTIVE_TEXTURE);
        glActiveTexture(GL_TEXTURE0);
        int old = glGetInteger(GL_TEXTURE_BINDING_2D);
        stateA = state();
        stateB = state();
        glBindTexture(GL_TEXTURE_2D, old);
        glActiveTexture(unit);
        deposits = glGenBuffers();
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, deposits);
        glBufferData(GL_SHADER_STORAGE_BUFFER, (long) width * height * 4, GL_DYNAMIC_COPY);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, 0);
        reset();
    }

    private int state() {
        int t = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, t);
        glTexStorage2D(GL_TEXTURE_2D, 1, GL_RGBA16F, width, height);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        return t;
    }

    /** Clears both states and the deposit counters to zero. */
    void reset() {
        // ponytail: zero upload instead of GL 4.4 glClearTexImage; runs only on tier change / village entry
        ByteBuffer zero = BufferUtils.newByteBuffer(width * height * 8);
        int unit = glGetInteger(GL_ACTIVE_TEXTURE);
        glActiveTexture(GL_TEXTURE0);
        int old = glGetInteger(GL_TEXTURE_BINDING_2D);
        for (int t : new int[]{stateA, stateB}) {
            glBindTexture(GL_TEXTURE_2D, t);
            glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, width, height, GL_RGBA, GL_HALF_FLOAT, zero);
        }
        glBindTexture(GL_TEXTURE_2D, old);
        glActiveTexture(unit);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, deposits);
        glClearBufferData(GL_SHADER_STORAGE_BUFFER, GL_R32UI, GL_RED_INTEGER, GL_UNSIGNED_INT, (ByteBuffer) null);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, 0);
        pending = 0;
    }

    /** Clears, then runs 40 quick 0.25 s steps over the last 10 s so wet sand and foam are live on frame 1. */
    void warmStart(float time, float roughness) {
        reset();
        for (int i = 1; i <= 40; i++) step(.25f, time - 10f + i * .25f, roughness);
    }

    /** Steps at most 60 Hz (High) or 30 Hz (Medium/Low), each step clamped to 0.05 s. */
    void update(float dt, float time, float roughness) {
        if (!(dt > 0)) return;
        pending += dt;
        if (pending < stepInterval) return;
        float step = Math.min(pending, MAX_STEP);
        pending = 0;
        step(step, time, roughness);
    }

    private void step(float dt, float time, float roughness) {
        int oldProgram = glGetInteger(GL_CURRENT_PROGRAM), oldUnit = glGetInteger(GL_ACTIVE_TEXTURE);
        glUseProgram(program);
        coast.bindCompute(program);
        glActiveTexture(GL_TEXTURE0 + 8);
        glBindTexture(GL_TEXTURE_2D, lace.texture());
        glUniform1i(uLace, 8);
        glActiveTexture(GL_TEXTURE0);
        int old0 = glGetInteger(GL_TEXTURE_BINDING_2D);
        glBindTexture(GL_TEXTURE_2D, stateA);
        glUniform1i(uSimIn, 0);
        glBindImageTexture(0, stateB, 0, false, 0, GL_WRITE_ONLY, GL_RGBA16F);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 4, deposits);
        glUniform2i(uSize, width, height);
        glUniform4f(uBounds, SIM_X0, SIM_Z0, SIM_SX, SIM_SZ);
        glUniform1f(uTime, time);
        glUniform1f(uDt, dt);
        glUniform1f(uRoughness, roughness);
        glDispatchCompute((width + 7) / 8, (height + 7) / 8, 1);
        glMemoryBarrier(GL_TEXTURE_FETCH_BARRIER_BIT | GL_SHADER_IMAGE_ACCESS_BARRIER_BIT | GL_SHADER_STORAGE_BARRIER_BIT);
        int swap = stateA;
        stateA = stateB;
        stateB = swap;
        glBindTexture(GL_TEXTURE_2D, old0);
        glActiveTexture(oldUnit);
        glUseProgram(oldProgram);
    }

    int stateTexture() { return stateA; }
    int depositBuffer() { return deposits; }
    int width() { return width; }
    int height() { return height; }
    SurfFoamLace lace() { return lace; }

    /** Water shaders: {@code u_shoreSim} on unit 14 plus bounds and enable flag (the shader must be bound). */
    void bind(ShaderProgram shader, boolean enabled) {
        glActiveTexture(GL_TEXTURE0 + 14);
        glBindTexture(GL_TEXTURE_2D, stateA);
        if (shader.hasUniform("u_shoreSim")) shader.setUniformi("u_shoreSim", 14);
        if (shader.hasUniform("u_shoreSimBounds")) shader.setUniformf("u_shoreSimBounds", SIM_X0, SIM_Z0, 1f / SIM_SX, 1f / SIM_SZ);
        if (shader.hasUniform("u_shoreSimEnabled")) shader.setUniformf("u_shoreSimEnabled", enabled ? 1f : 0f);
        glActiveTexture(GL_TEXTURE0);
    }

    /** Beach sand ({@code villageBeach}): {@link #bind} plus the lace on unit 15 and the effects tier. */
    void bindBeach(ShaderProgram shader, boolean enabled, int effectsTier) {
        bind(shader, enabled);
        glActiveTexture(GL_TEXTURE0 + 15);
        glBindTexture(GL_TEXTURE_2D, lace.texture());
        if (shader.hasUniform("u_laceTex")) shader.setUniformi("u_laceTex", 15);
        if (shader.hasUniform("u_beachEffectsTier")) shader.setUniformf("u_beachEffectsTier", effectsTier);
        glActiveTexture(GL_TEXTURE0);
    }

    private void release() {
        if (stateA != 0) glDeleteTextures(stateA);
        if (stateB != 0) glDeleteTextures(stateB);
        if (deposits != 0) glDeleteBuffers(deposits);
        stateA = stateB = deposits = 0;
    }

    @Override
    public void dispose() {
        release();
        glDeleteProgram(program);
    }
}
