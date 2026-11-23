package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.utils.JsonReader;
import java.util.HashMap;

final class BoatAsset {
    static final String PATH = "models/boat/boat.g3dj";
    /** Packed asset-shader surface (roughness, metalness, occlusion): matte painted wood, glossier fittings. */
    static final float WOOD_ROUGHNESS = .92f, FITTING_ROUGHNESS = .6f;
    private BoatAsset() { }
    static Model load() {
        // Default FileTextureProvider loads once per material, even for an
        // identical filename. Share this atlas per Model, not globally, so the
        // Model owns its lifetime and eleven materials don't allocate eleven maps.
        var textures = new HashMap<String, Texture>();
        Model model;
        try {
            model = new G3dModelLoader(new JsonReader()).loadModel(Gdx.files.internal(PATH), filename ->
                textures.computeIfAbsent(filename, key -> {
                    var texture = TextureSettings.load(key);
                    texture.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
                    texture.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
                    texture.bind();
                    // Eight extruded pixels separate charts: don't sample the
                    // coarse mip levels that would blend neighbouring materials.
                    Gdx.gl.glTexParameteri(GL20.GL_TEXTURE_2D, 0x813D, TextureSettings.atlasLevel()); // GL_TEXTURE_MAX_LEVEL
                    texture.setAnisotropicFilter(4);
                    return texture;
                }));
        } catch (RuntimeException | Error error) {
            for (var texture : textures.values()) texture.dispose();
            throw error;
        }
        // The real- prefix routes every part through the asset shader, so the deck receives sun shadows.
        // Every material needs both maps, or a variant compiled without them could be reused.
        var normal = pixel(model, .5f, .5f, 1);
        var wood = pixel(model, WOOD_ROUGHNESS, 0, 1);
        var fitting = pixel(model, FITTING_ROUGHNESS, 0, 1);
        for (var material : model.materials) {
            material.set(TextureAttribute.createNormal(normal));
            material.set(TextureAttribute.createSpecular(material.id.equals("material_002") ? fitting : wood));
            material.id = "real-boat-" + material.id;
        }
        return model;
    }

    private static Texture pixel(Model owner, float r, float g, float b) {
        var pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        try {
            pixmap.setColor(r, g, b, 1); pixmap.fill();
            var texture = new Texture(pixmap);
            owner.manageDisposable(texture);
            return texture;
        } finally { pixmap.dispose(); }
    }
}
