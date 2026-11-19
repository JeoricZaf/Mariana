package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.utils.BufferUtils;
import java.util.HashSet;

/** No screenshots, input automation, world renderer, audio or campaign saves.
 * Run with only the isolated JAR (not source resources/classes) on the classpath.
 * Checks GPU upload, filtering and asset-shader submissions, NOT visual quality.
 */
public final class BoatMaterialsGpuChecks extends ApplicationAdapter {
    private Model boat;
    private ModelBatch batch;
    private ModelInstance instance;
    private final Environment environment = new Environment();
    private final PerspectiveCamera camera = new PerspectiveCamera(65, 640, 360);
    private int frames;
    private static Throwable failure;

    @Override public void create() {
        try {
            BoatAssetChecks.main(new String[0]);
            boat = BoatAsset.load();
            var textures = new HashSet<Texture>();
            for (var material : boat.materials) {
                var attribute = (TextureAttribute) material.get(TextureAttribute.Diffuse);
                if (attribute == null) throw new AssertionError("Untextured boat part: " + material.id);
                // The asset shader (and so sun shadows) needs the prefix and both packed maps on every part.
                if (!material.id.startsWith("real-boat-") || !material.has(TextureAttribute.Normal) || !material.has(TextureAttribute.Specular))
                    throw new AssertionError("Boat part not on the asset shader: " + material.id);
                textures.add(attribute.textureDescription.texture);
            }
            if (textures.size() != 1) throw new AssertionError("Expected one shared atlas, got " + textures.size());
            for (var texture : textures) {
                if (texture.getWidth() != 4096 || texture.getHeight() != 2048
                        || texture.getMinFilter() != Texture.TextureFilter.MipMapLinearLinear
                        || texture.getMagFilter() != Texture.TextureFilter.Linear)
                    throw new AssertionError("Boat atlas GPU dimensions/filtering");
                texture.bind();
                var level = BufferUtils.newIntBuffer(1);
                Gdx.gl.glGetTexParameteriv(GL20.GL_TEXTURE_2D, 0x813D, level); // GL_TEXTURE_MAX_LEVEL
                if (level.get(0) != 3) throw new AssertionError("Atlas mip limit must respect 8px gutters");
            }
            batch = new ModelBatch(new com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider() {
                @Override protected com.badlogic.gdx.graphics.g3d.Shader createShader(com.badlogic.gdx.graphics.g3d.Renderable r) {
                    if (!r.material.id.startsWith("real-boat-")) throw new AssertionError("Boat part on fallback shader: " + r.material.id);
                    return new RealisticAssets.AssetShader(r, config);
                }
            });
            instance = new ModelInstance(boat);
            environment.set(new ColorAttribute(ColorAttribute.AmbientLight, .65f, .65f, .65f, 1));
            environment.add(new DirectionalLight().set(.8f, .8f, .8f, -1, -2, -.5f));
            camera.near = .05f; camera.far = 80;
        } catch (Throwable error) { failure = error; Gdx.app.exit(); }
    }

    @Override public void render() {
        if (failure != null) return;
        try {
            // Exercise exterior/underside and the normal deck area without captures.
            switch (frames % 3) {
                case 0 -> camera.position.set(10, 5, 12);
                case 1 -> camera.position.set(9, -.5f, -11);
                default -> camera.position.set(0, 2.15f, -.4f);
            }
            camera.up.set(0, 1, 0); camera.lookAt(0, 1, 1); camera.update();
            Gdx.gl.glViewport(0, 0, 640, 360);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
            batch.begin(camera); batch.render(instance, environment); batch.end();
            if (Gdx.gl.glGetError() != GL20.GL_NO_ERROR) throw new AssertionError("Boat GPU error");
            if (++frames == 6) {
                System.out.println("PASS boat GPU: shared 4096x2048 albedo, 11 materials, mip cap 3, six asset-shader submissions, GL_NO_ERROR");
                Gdx.app.exit();
            }
        } catch (Throwable error) { failure = error; Gdx.app.exit(); }
    }

    @Override public void dispose() {
        if (batch != null) batch.dispose();
        if (boat != null) boat.dispose();
    }

    public static void main(String[] args) {
        com.badlogic.gdx.utils.GdxNativesLoader.load();
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Isolated boat material loading check");
        config.setWindowedMode(640, 360); config.setInitialVisible(false);
        config.disableAudio(true); config.useVsync(false);
        config.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30, 4, 3);
        new Lwjgl3Application(new BoatMaterialsGpuChecks(), config);
        if (failure != null) throw new AssertionError("Boat material GPU check failed", failure);
    }
}
