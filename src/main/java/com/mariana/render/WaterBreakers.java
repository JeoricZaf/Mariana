package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import java.nio.ByteBuffer;
import static org.lwjgl.opengl.GL43.*;

/**
 * Tidewater Breakers: secant-tracked crests along Malitbog's beach, their spray (into
 * {@link WaterSpray}) and the ballistic lip curtain drawn over the water (premultiplied).
 */
final class WaterBreakers implements Disposable {
    private static final float[] SPACING = {1.4f, 1.0f, .75f};
    private static final int[] NV = {8, 12, 16};
    private static final float[] MIST_CAP = {.06f, .12f, .15f};
    private static final float EMIT_RANGE = 240f;

    private final WaterCoast coast;
    private final SurfFoamLace lace;
    private final WaterSpray spray;
    private final int compute, stations = glGenBuffers(), vao = glGenVertexArrays();
    private final ShaderProgram draw;
    private final int crests = glGenBuffers();
    private int count, tier = -1, nv = 16, frameSeed;
    private float spacing = .75f, mistCap = .15f;
    private final Vector3 camera = new Vector3();

    WaterBreakers(WaterCoast coast, SurfFoamLace lace, WaterSpray spray) {
        this.coast = coast;
        this.lace = lace;
        this.spray = spray;
        String shore = Gdx.files.internal("shaders/coast.glsl").readString();
        compute = SpectralOcean.computeSource(Gdx.files.internal("shaders/breakers.comp").readString().replace("#include coast.glsl", shore));
        draw = new ShaderProgram(Gdx.files.internal("shaders/breakers.vert").readString(), Gdx.files.internal("shaders/breakers.frag").readString()
            .replace("#include atmosphere.glsl", Gdx.files.internal("shaders/atmosphere.glsl").readString()));
        if (!draw.isCompiled()) throw new IllegalStateException(draw.getLog());
        setQuality(2);
    }

    /** 0 Low 1.4 m / NV 8, 1 Medium 1.0 m / NV 12, 2 High 0.75 m / NV 16. Rebuilds stations only on a tier change. */
    void setQuality(int effectsTier) {
        int t = Math.max(0, Math.min(2, effectsTier));
        if (t == tier) return;
        tier = t;
        spacing = SPACING[t];
        nv = NV[t];
        mistCap = MIST_CAP[t];
        float[] st = coast.buildStations(spacing);
        count = st.length / 4;
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, stations);
        glBufferData(GL_SHADER_STORAGE_BUFFER, st, GL_STATIC_DRAW);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, crests);
        glBufferData(GL_SHADER_STORAGE_BUFFER, Math.max(1, count) * 6L * 16, GL_DYNAMIC_COPY);
        glClearBufferData(GL_SHADER_STORAGE_BUFFER, GL_R32UI, GL_RED_INTEGER, GL_UNSIGNED_INT, (ByteBuffer) null);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, 0);
    }

    int crestsBuffer() { return crests; }
    int stationCount() { return count; }

    /**
     * Finds the crests and emits their spray. {@code windX/windZ}: 10 m wind velocity in m/s
     * (spindrift needs an offshore wind of 9+ m/s). Emission fades beyond 84-240 m from the camera
     * of the previous {@link #draw}. {@code storm} is unused: it reaches the surf through roughness.
     */
    void update(float dt, SceneState scene, float roughness, float windX, float windZ, float storm, SpectralOcean ocean) {
        if (count == 0) return;
        int old = glGetInteger(GL_CURRENT_PROGRAM);
        glUseProgram(compute);
        coast.bindCompute(compute);
        glActiveTexture(GL_TEXTURE0 + 4);
        glBindTexture(GL_TEXTURE_2D_ARRAY, ocean.displacement);
        glUniform1i(WaterSpray.loc(compute, "u_displacement"), 4);
        glActiveTexture(GL_TEXTURE0);
        glUniform1i(WaterSpray.loc(compute, "u_count"), count);
        glUniform1f(WaterSpray.loc(compute, "u_time"), scene.time);
        glUniform1f(WaterSpray.loc(compute, "u_dt"), Math.max(0f, Math.min(dt, .05f)));
        glUniform1f(WaterSpray.loc(compute, "u_roughness"), roughness);
        glUniform1f(WaterSpray.loc(compute, "u_spacing"), spacing);
        glUniform1f(WaterSpray.loc(compute, "u_emitRange"), EMIT_RANGE);
        glUniform1f(WaterSpray.loc(compute, "u_mistCap"), mistCap);
        glUniform3f(WaterSpray.loc(compute, "u_cameraPos"), camera.x, camera.y, camera.z);
        glUniform2f(WaterSpray.loc(compute, "u_wind"), windX, windZ);
        glUniform1ui(WaterSpray.loc(compute, "u_frameSeed"), ++frameSeed);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 0, stations);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 1, crests);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 2, spray.posBuffer());
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 3, spray.velBuffer());
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 4, spray.infoBuffer());
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 5, spray.headBuffer());
        glDispatchCompute((count + 63) / 64, 1, 1);
        glMemoryBarrier(GL_SHADER_STORAGE_BARRIER_BIT);
        glUseProgram(old);
    }

    /** Draws the lip curtain (premultiplied, depth-tested, no depth writes) and restores the usual blend state. */
    void draw(PerspectiveCamera camera, SceneState scene, Vector3 sun, float storm, Vector3 skyLight, float heat) {
        this.camera.set(camera.position);
        if (count < 2) return;
        int old = glGetInteger(GL_CURRENT_PROGRAM), oldVao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
        boolean cull = glIsEnabled(GL_CULL_FACE), blend = glIsEnabled(GL_BLEND);
        int p = draw.getHandle();
        glUseProgram(p);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 1, crests);
        glActiveTexture(GL_TEXTURE0 + 8);
        glBindTexture(GL_TEXTURE_2D, lace.texture());
        glUniform1i(WaterSpray.loc(p, "u_pattern"), 8);
        glActiveTexture(GL_TEXTURE0);
        glUniformMatrix4fv(WaterSpray.loc(p, "u_projectionView"), false, camera.combined.val);
        glUniform3f(WaterSpray.loc(p, "u_cameraPosition"), camera.position.x, camera.position.y, camera.position.z);
        glUniform3f(WaterSpray.loc(p, "u_sunDirection"), sun.x, sun.y, sun.z);
        glUniform1i(WaterSpray.loc(p, "u_nv"), nv);
        glUniform1f(WaterSpray.loc(p, "u_spacing"), spacing);
        glUniform1f(WaterSpray.loc(p, "u_time"), scene.time);
        glUniform1f(WaterSpray.loc(p, "u_storm"), storm);
        glUniform1f(WaterSpray.loc(p, "u_dayProgress"), scene.dayProgress);
        glUniform1f(WaterSpray.loc(p, "u_lightning"), scene.lightning);
        glUniform1f(WaterSpray.loc(p, "u_fogAmount"), scene.fogAmount);
        glUniform1f(WaterSpray.loc(p, "u_heat"), heat);
        glUniform3f(WaterSpray.loc(p, "u_skyIrradiance"), skyLight.x, skyLight.y, skyLight.z);
        glBindVertexArray(vao);
        glEnable(GL_BLEND);
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glDisable(GL_CULL_FACE);
        glEnable(GL_DEPTH_TEST);
        glDepthMask(false);
        glDrawArrays(GL_TRIANGLES, 0, (count - 1) * 2 * (nv - 1) * 6);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glDepthMask(true);
        if (cull) glEnable(GL_CULL_FACE);
        if (!blend) glDisable(GL_BLEND);
        glBindVertexArray(oldVao);
        glUseProgram(old);
    }

    @Override
    public void dispose() {
        glDeleteProgram(compute);
        draw.dispose();
        glDeleteBuffers(stations);
        glDeleteBuffers(crests);
        glDeleteVertexArrays(vao);
    }
}
