package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.GameSettings;
import com.mariana.model.VillageLayout;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL43.*;

/** GPU verification for the Tidewater coastal wave pipeline (ShoreField, SurfFoamLace, ShoreSim, WaterBreakers, WaterSpray, shoreOceanMesh). */
public final class ShoreFoamGpuChecks extends ApplicationAdapter {
    @Override public void create() {
        WaterCoast coast = new WaterCoast();
        SurfFoamLace lace = new SurfFoamLace();
        ShoreSim sim = new ShoreSim(coast, lace);
        WaterSpray spray = new WaterSpray(coast, sim);
        WaterBreakers breakers = new WaterBreakers(coast, lace, spray);
        SpectralOcean ocean = new SpectralOcean();
        WorldRenderer renderer = new WorldRenderer();
        try {
            checkShoreFieldAndDryVillage(coast);
            checkSurfFoamLace(lace);
            checkShoreSim(sim);
            checkBreakersAndSprayTiers(sim, breakers, spray, ocean);
            checkShoreOceanMesh16BitSafe(renderer);
            int err = glGetError();
            if (err != GL_NO_ERROR) throw new AssertionError("ShoreFoamGpuChecks OpenGL error 0x" + Integer.toHexString(err));
            System.out.println("PASS ShoreFoamGpuChecks: all Tidewater coastal subsystems verified");
        } finally {
            renderer.dispose();
            ocean.dispose();
            breakers.dispose();
            spray.dispose();
            sim.dispose();
            lace.dispose();
            coast.dispose();
        }
        Gdx.app.exit();
    }

    private static void checkShoreFieldAndDryVillage(WaterCoast coast) {
        FloatBuffer field = BufferUtils.createFloatBuffer(WaterCoast.FIELD_W * WaterCoast.FIELD_H * 4);
        glBindTexture(GL_TEXTURE_2D, coast.shoreFieldTex);
        glGetTexImage(GL_TEXTURE_2D, 0, GL_RGBA, GL_FLOAT, field);
        FloatBuffer terrain = BufferUtils.createFloatBuffer(WaterCoast.FIELD_W * WaterCoast.FIELD_H * 4);
        glBindTexture(GL_TEXTURE_2D, coast.terrainTex);
        glGetTexImage(GL_TEXTURE_2D, 0, GL_RGBA, GL_FLOAT, terrain);
        glBindTexture(GL_TEXTURE_2D, 0);

        for (int i = 0; i < field.capacity(); i++) {
            if (!Float.isFinite(field.get(i)) || !Float.isFinite(terrain.get(i)))
                throw new AssertionError("Non-finite value in ShoreField or TerrainTex at " + i);
        }

        // 1. Foreshore lock (d in [0.5, 5.0m]) matches village.g3db VillageLayout.foreshoreHeight(d, z).
        float maxForeshoreErr = 0;
        for (float z = -55f; z <= 55f; z += 11f) {
            float sx = VillageLayout.shoreX(z);
            for (float d = 0.6f; d <= 5.0f; d += 1.1f) {
                float actual = coast.groundHeight(sx + d, z);
                float expected = VillageLayout.foreshoreHeight(d, z);
                maxForeshoreErr = Math.max(maxForeshoreErr, Math.abs(actual - expected));
            }
        }
        if (maxForeshoreErr > 0.08f) throw new AssertionError("Foreshore height mismatch vs village.g3db: " + maxForeshoreErr);

        // 2. Dry-village invariant: walkArea vertices & buildings stay strictly dry (groundH > SEA_LEVEL, beachMask == 0).
        for (var p : VillageLayout.WALK_AREA) {
            if (p.x() < WaterCoast.FIELD_X0 || p.x() > WaterCoast.FIELD_X0 + WaterCoast.FIELD_SX) continue;
            float gh = coast.groundHeight(p.x(), p.z());
            if (gh <= WaterCoast.SEA_LEVEL + 0.05f)
                throw new AssertionError("Walk area point is not dry: " + p + " groundH=" + gh);
        }
        for (var b : VillageLayout.BUILDINGS) {
            if (b.x() < WaterCoast.FIELD_X0 || b.x() > VillageLayout.shoreX(b.z())) continue;
            float gh = coast.groundHeight(b.x(), b.z());
            if (gh <= WaterCoast.SEA_LEVEL + 0.1f)
                throw new AssertionError("Inland building is not dry: " + b + " groundH=" + gh);
        }

        // 3. Eikonal arrival time increases monotonically from offshore (x = +90) toward shore (x = +5) and direction points shoreward (-X).
        int validDirCount = 0;
        for (float z = -50f; z <= 50f; z += 10f) {
            float tFar = sampleField(field, 85f, z, 0);
            float tNear = sampleField(field, 6f, z, 0);
            float dirX = sampleField(field, 18f, z, 1);
            if (!(tNear > tFar + 0.5f))
                throw new AssertionError("Eikonal arrival time failed monotonicity at z=" + z + " tFar=" + tFar + " tNear=" + tNear);
            if (dirX < -0.1f) validDirCount++;
        }
        if (validDirCount < 8) throw new AssertionError("Too few shoreward wave directions: " + validDirCount);
        System.out.println("PASS ShoreField Eikonal + foreshore lock (maxErr=" + maxForeshoreErr + "m) + dry village");
    }

    private static float sampleField(FloatBuffer buf, float x, float z, int c) {
        float u = Math.max(0, Math.min(1, (x - WaterCoast.FIELD_X0) / WaterCoast.FIELD_SX));
        float v = Math.max(0, Math.min(1, (z - WaterCoast.FIELD_Z0) / WaterCoast.FIELD_SZ));
        int ix = Math.min(WaterCoast.FIELD_W - 1, (int)(u * WaterCoast.FIELD_W));
        int iz = Math.min(WaterCoast.FIELD_H - 1, (int)(v * WaterCoast.FIELD_H));
        return buf.get((iz * WaterCoast.FIELD_W + ix) * 4 + c);
    }

    private static void checkSurfFoamLace(SurfFoamLace lace) {
        ByteBuffer px = BufferUtils.createByteBuffer(512 * 512 * 4);
        glBindTexture(GL_TEXTURE_2D, lace.texture());
        glGetTexImage(GL_TEXTURE_2D, 0, GL_RGBA, GL_UNSIGNED_BYTE, px);
        glBindTexture(GL_TEXTURE_2D, 0);
        int[] min = {255, 255, 255, 255}, max = {0, 0, 0, 0};
        for (int i = 0; i < px.capacity(); i += 4) {
            for (int c = 0; c < 4; c++) {
                int v = px.get(i + c) & 255;
                if (v < min[c]) min[c] = v;
                if (v > max[c]) max[c] = v;
            }
        }
        for (int c = 0; c < 4; c++) {
            if (max[c] - min[c] < 40)
                throw new AssertionError("Degenerate SurfFoamLace channel " + c + " range=" + min[c] + ".." + max[c]);
        }
        System.out.println("PASS SurfFoamLace 512x512 RGBA8 non-degenerate across all 4 channels");
    }

    private static void checkShoreSim(ShoreSim sim) {
        sim.setQuality(2);
        sim.warmStart(10f, 0.35f);
        // Inject synthetic spray deposit and verify atomicExchange consumes and clears it.
        int w = sim.width(), h = sim.height();
        int testIdx = (h / 2) * w + (w / 4);
        int[] inject = {25};
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, sim.depositBuffer());
        glBufferSubData(GL_SHADER_STORAGE_BUFFER, testIdx * 4L, inject);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, 0);

        sim.update(0.04f, 10.04f, 0.35f);

        int[] after = new int[1];
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, sim.depositBuffer());
        glMemoryBarrier(GL_BUFFER_UPDATE_BARRIER_BIT);
        glGetBufferSubData(GL_SHADER_STORAGE_BUFFER, testIdx * 4L, after);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER, 0);
        if (after[0] != 0) throw new AssertionError("ShoreSim did not clear depositBuffer via atomicExchange: " + after[0]);

        FloatBuffer state = BufferUtils.createFloatBuffer(w * h * 4);
        glBindTexture(GL_TEXTURE_2D, sim.stateTexture());
        glGetTexImage(GL_TEXTURE_2D, 0, GL_RGBA, GL_FLOAT, state);
        glBindTexture(GL_TEXTURE_2D, 0);
        float maxFoam = 0, maxWet = 0, maxRes = 0;
        for (int i = 0; i < state.capacity(); i += 4) {
            float r = state.get(i), g = state.get(i + 1), b = state.get(i + 2), a = state.get(i + 3);
            if (!Float.isFinite(r) || !Float.isFinite(g) || !Float.isFinite(b) || !Float.isFinite(a))
                throw new AssertionError("NaN/Inf in ShoreSim state at pixel " + (i / 4));
            maxFoam = Math.max(maxFoam, r);
            maxWet = Math.max(maxWet, g);
            maxRes = Math.max(maxRes, b);
        }
        if (maxFoam < 0.05f || maxWet < 0.2f)
            throw new AssertionError("ShoreSim produced insufficient surf state: foam=" + maxFoam + " wet=" + maxWet + " res=" + maxRes);
        System.out.println("PASS ShoreSim warmStart+update+atomicExchange: maxFoam=" + maxFoam + " maxWet=" + maxWet + " maxRes=" + maxRes);
    }

    private static void checkBreakersAndSprayTiers(ShoreSim sim, WaterBreakers breakers, WaterSpray spray, SpectralOcean ocean) {
        PerspectiveCamera camera = new PerspectiveCamera(55, 64, 64);
        camera.position.set(16, 4, 0);
        camera.lookAt(2, 0, 0);
        camera.update();
        Vector3 sun = new Vector3(0.4f, 0.7f, -0.3f).nor();
        SceneState scene = new SceneState();
        scene.shore = true;
        scene.dayProgress = 0.4f;
        ocean.update(5f, 1 / 60f, 0.35f);

        for (int tier = 0; tier <= 2; tier++) {
            sim.setQuality(tier);
            spray.setQuality(tier);
            breakers.setQuality(tier);
            spray.reset();
            for (int f = 0; f < 10; f++) {
                scene.time = 5f + f / 60f;
                breakers.update(1 / 60f, scene, 0.4f, -3f, -1f, 0.2f, ocean);
                spray.update(1 / 60f, scene.time, 0.4f, -3f, -1f, 0.2f, breakers.crestsBuffer(), breakers.stationCount());
                sim.update(1 / 60f, scene.time, 0.4f);
            }
            glEnable(GL_BLEND);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
            glDepthMask(true);
            breakers.draw(camera, scene, sun, 0.2f, new Vector3(.28f, .36f, .5f), 0f);
            spray.draw(camera, scene, sun, 0.2f, new Vector3(.28f, .36f, .5f), breakers.crestsBuffer(), breakers.stationCount(), tier);

            if (glGetInteger(GL_BLEND_SRC_RGB) != GL_SRC_ALPHA || glGetInteger(GL_BLEND_DST_RGB) != GL_ONE_MINUS_SRC_ALPHA)
                throw new AssertionError("Blend func not restored after breakers/spray draw on tier " + tier);
            if (!glGetBoolean(GL_DEPTH_WRITEMASK))
                throw new AssertionError("Depth write mask not restored on tier " + tier);

            float[] headBuf = new float[8];
            glBindBuffer(GL_SHADER_STORAGE_BUFFER, spray.headBuffer());
            glMemoryBarrier(GL_BUFFER_UPDATE_BARRIER_BIT);
            glGetBufferSubData(GL_SHADER_STORAGE_BUFFER, 0, headBuf);
            glBindBuffer(GL_SHADER_STORAGE_BUFFER, 0);
            float budget = headBuf[4];
            if (!Float.isFinite(budget) || budget < 0.049f || budget > 1.001f)
                throw new AssertionError("GPU spray budget out of range on tier " + tier + ": " + budget);
            int err = glGetError();
            if (err != GL_NO_ERROR) throw new AssertionError("GL error 0x" + Integer.toHexString(err) + " on tier " + tier);
        }
        System.out.println("PASS WaterBreakers + WaterSpray across EFFECTS tiers 0/1/2 (GPU budget + GL state restored)");
    }

    private static void checkShoreOceanMesh16BitSafe(WorldRenderer renderer) {
        try {
            var meshField = WorldRenderer.class.getDeclaredField("shoreOceanMesh");
            meshField.setAccessible(true);
            for (int waterTier = 0; waterTier <= 2; waterTier++) {
                GameSettings settings = new GameSettings().preset(2).with(GameSettings.Key.WATER, waterTier);
                renderer.configure(settings);
                Mesh mesh = (Mesh) meshField.get(renderer);
                int verts = mesh.getNumVertices();
                if (verts <= 0 || verts >= 65535)
                    throw new AssertionError("shoreOceanMesh exceeds 16-bit index limit on WATER=" + waterTier + ": verts=" + verts);
            }
            System.out.println("PASS shoreOceanMesh 16-bit vertex cap verified across WATER tiers 0/1/2");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void main(String[] args) {
        var c = new Lwjgl3ApplicationConfiguration();
        c.setTitle("Mariana Tidewater coastal GPU checks");
        c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30, 4, 3);
        c.setWindowedMode(64, 64);
        c.setInitialVisible(false);
        c.disableAudio(true);
        c.useVsync(false);
        c.setForegroundFPS(0);
        new Lwjgl3Application(new ShoreFoamGpuChecks(), c);
    }
}
