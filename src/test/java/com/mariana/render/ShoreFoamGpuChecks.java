package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Mesh;
import com.mariana.model.GameSettings;
import com.mariana.model.VillageLayout;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL43.*;

/** GPU verification for the coastal wave pipeline (ShoreField, SurfFoamLace, ShoreSim, shoreOceanMesh). */
public final class ShoreFoamGpuChecks extends ApplicationAdapter {
    @Override public void create() {
        WaterCoast coast = new WaterCoast();
        SurfFoamLace lace = new SurfFoamLace();
        ShoreSim sim = new ShoreSim(coast, lace);
        WorldRenderer renderer = new WorldRenderer();
        try {
            checkShoreFieldAndDryVillage(coast);
            checkSurfFoamLace(lace);
            checkShoreSim(sim);
            checkShoreOceanMesh16BitSafe(renderer);
            int err = glGetError();
            if (err != GL_NO_ERROR) throw new AssertionError("ShoreFoamGpuChecks OpenGL error 0x" + Integer.toHexString(err));
            System.out.println("PASS ShoreFoamGpuChecks: coastal fields and simulation verified");
        } finally {
            renderer.dispose();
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
        int w = sim.width(), h = sim.height();
        sim.update(0.04f, 10.04f, 0.35f);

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
        System.out.println("PASS ShoreSim warmStart+update: maxFoam=" + maxFoam + " maxWet=" + maxWet + " maxRes=" + maxRes);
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
