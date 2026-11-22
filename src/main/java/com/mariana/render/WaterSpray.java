package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import java.nio.ByteBuffer;
import static org.lwjgl.opengl.GL43.*;

/**
 * Tidewater Spray: a GPU ring of drops, ligaments, dense spray and mist written by
 * {@link WaterBreakers}, integrated by {@code spray.comp} and drawn as premultiplied sprites.
 * Particle kinds: 0 droplet, 1 ligament, 2 dense spray, 3 mist.
 * The emission budget is steered on the GPU in the head buffer (no readback).
 */
final class WaterSpray implements Disposable {
    private static final int[] CAPACITY = {4096, 8192, 16384};
    private static final float[] MAX_SCREEN = {.04f, .06f, .08f};

    private final WaterCoast coast;
    private final ShoreSim sim;
    private final int update, vao = glGenVertexArrays();
    private final ShaderProgram draw;
    private int pos, vel, info, head, capacity, tier = -1;

    WaterSpray(WaterCoast coast, ShoreSim sim) {
        this.coast = coast;
        this.sim = sim;
        String shore = Gdx.files.internal("shaders/coast.glsl").readString();
        update = SpectralOcean.computeSource(Gdx.files.internal("shaders/spray.comp").readString().replace("#include coast.glsl", shore));
        draw = new ShaderProgram(Gdx.files.internal("shaders/spray.vert").readString(), Gdx.files.internal("shaders/spray.frag").readString());
        if (!draw.isCompiled()) throw new IllegalStateException(draw.getLog());
        setQuality(2);
    }

    /** 0 Low 4096, 1 Medium 8192, 2 High 16384 particles. Reallocates only on a tier change. */
    void setQuality(int effectsTier) {
        int t = Math.max(0, Math.min(2, effectsTier));
        if (t == tier) return;
        tier = t;
        release();
        capacity = CAPACITY[t];
        pos = buffer(capacity * 16L);
        vel = buffer(capacity * 16L);
        info = buffer(capacity * 16L);
        head = buffer(32);
        reset();
    }

    private static int buffer(long bytes) {
        int b = glGenBuffers();
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, b);
        glBufferData(GL_SHADER_STORAGE_BUFFER, bytes, GL_DYNAMIC_COPY);
        return b;
    }

    /** Kills every particle and resets the head: {head 0, prevHead 0, capacity, 0, budget 1, 0, 0, 0}. */
    void reset() {
        for (int b : new int[]{pos, vel, info}) {
            glBindBuffer(GL_SHADER_STORAGE_BUFFER, b);
            glClearBufferData(GL_SHADER_STORAGE_BUFFER, GL_R32UI, GL_RED_INTEGER, GL_UNSIGNED_INT, (ByteBuffer) null);
        }
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, head);
        glBufferSubData(GL_SHADER_STORAGE_BUFFER, 0, new int[]{0, 0, capacity, 0, Float.floatToIntBits(1f), 0, 0, 0});
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, 0);
    }

    int posBuffer() { return pos; }
    int velBuffer() { return vel; }
    int infoBuffer() { return info; }
    int headBuffer() { return head; }
    int capacity() { return capacity; }

    /**
     * Integrates the ring (after {@link WaterBreakers#update} has emitted into it) and deposits foam
     * into {@link ShoreSim}. {@code windX/windZ}: 10 m wind velocity in m/s. {@code storm} is unused:
     * the storm reaches the spray through the waves and the wind.
     */
    void update(float dt, float time, float roughness, float windX, float windZ, float storm, int crestsBuffer, int stationCount) {
        int old = glGetInteger(GL_CURRENT_PROGRAM);
        glUseProgram(update);
        coast.bindCompute(update);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 0, pos);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 1, vel);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 2, info);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 3, head);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 4, sim.depositBuffer());
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 5, crestsBuffer);
        glUniform1f(loc(update, "u_time"), time);
        glUniform1f(loc(update, "u_dt"), Math.max(0f, Math.min(dt, .05f)));
        glUniform1f(loc(update, "u_roughness"), roughness);
        glUniform2f(loc(update, "u_wind"), windX, windZ);
        glUniform2i(loc(update, "u_simSize"), sim.width(), sim.height());
        glUniform4f(loc(update, "u_simBounds"), ShoreSim.SIM_X0, ShoreSim.SIM_Z0, ShoreSim.SIM_SX, ShoreSim.SIM_SZ);
        glDispatchCompute((capacity + 127) / 128, 1, 1);
        glMemoryBarrier(GL_SHADER_STORAGE_BARRIER_BIT);
        glUseProgram(old);
    }

    /** Premultiplied, depth-tested, no depth writes; restores the usual blend state afterwards. */
    void draw(PerspectiveCamera camera, SceneState scene, Vector3 sun, float storm, Vector3 skyLight, int crestsBuffer, int stationCount, int effectsTier) {
        int old = glGetInteger(GL_CURRENT_PROGRAM), oldVao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
        boolean cull = glIsEnabled(GL_CULL_FACE), blend = glIsEnabled(GL_BLEND);
        int p = draw.getHandle();
        glUseProgram(p);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 0, pos);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 1, vel);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 2, info);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 5, crestsBuffer);
        glActiveTexture(GL_TEXTURE0 + 8);
        glBindTexture(GL_TEXTURE_2D, sim.lace().texture());
        glUniform1i(loc(p, "u_pattern"), 8);
        glActiveTexture(GL_TEXTURE0);
        glUniformMatrix4fv(loc(p, "u_projectionView"), false, camera.combined.val);
        glUniform3f(loc(p, "u_cameraPosition"), camera.position.x, camera.position.y, camera.position.z);
        glUniform3f(loc(p, "u_sunDirection"), sun.x, sun.y, sun.z);
        glUniform1f(loc(p, "u_p11"), camera.projection.val[Matrix4.M11]);
        int[] viewport = new int[4];
        glGetIntegerv(GL_VIEWPORT, viewport); // the render target, which can differ from the camera (upscaling)
        glUniform1f(loc(p, "u_viewportH"), viewport[3]);
        glUniform1f(loc(p, "u_maxScreen"), MAX_SCREEN[Math.max(0, Math.min(2, effectsTier))]);
        glUniform1i(loc(p, "u_stationCount"), stationCount);
        glUniform1f(loc(p, "u_storm"), storm);
        glUniform1f(loc(p, "u_dayProgress"), scene.dayProgress);
        glUniform1f(loc(p, "u_lightning"), scene.lightning);
        glUniform1f(loc(p, "u_fogAmount"), scene.fogAmount);
        glUniform3f(loc(p, "u_skyIrradiance"), skyLight.x, skyLight.y, skyLight.z);
        glBindVertexArray(vao);
        glEnable(GL_BLEND);
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glDisable(GL_CULL_FACE);
        glEnable(GL_DEPTH_TEST);
        glDepthMask(false);
        glDrawArraysInstanced(GL_TRIANGLES, 0, 6, capacity);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glDepthMask(true);
        if (cull) glEnable(GL_CULL_FACE);
        if (!blend) glDisable(GL_BLEND);
        glBindVertexArray(oldVao);
        glUseProgram(old);
    }

    static int loc(int program, String name) { return glGetUniformLocation(program, name); }

    private void release() {
        for (int b : new int[]{pos, vel, info, head}) if (b != 0) glDeleteBuffers(b);
        pos = vel = info = head = 0;
    }

    @Override
    public void dispose() {
        release();
        glDeleteProgram(update);
        draw.dispose();
        glDeleteVertexArrays(vao);
    }
}
