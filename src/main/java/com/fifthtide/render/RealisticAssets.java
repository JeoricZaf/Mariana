package com.fifthtide.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.shaders.DefaultShader;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.JsonReader;
import java.util.LinkedHashMap;
import java.util.Map;

/** Offline-authored meshes, with one shared texture allocation per map. */
final class RealisticAssets implements Disposable {
    static final String DIRECTORY="models/realistic/";
    static final String[] NAMES={"bucket","hammer","spear","rod-0","rod-1","rod-2",
        "crate","equipment-bag","fish-0","fish-1","fish-2",
        "fish-3","fish-4","fish-5","fish-6","shark","shark-tail","islands"};
    private final Map<String,Texture> textures=new LinkedHashMap<>();

    Model load(String name) {
        Model model=new G3dModelLoader(new JsonReader()).loadModel(Gdx.files.internal(DIRECTORY+name+".g3dj"),
            filename -> textures.computeIfAbsent(filename,key -> {
                Texture texture=new Texture(Gdx.files.internal(key),true);
                texture.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear);
                texture.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat);
                texture.setAnisotropicFilter(4);
                return texture;
            }));
        // Models own their meshes. This cache owns maps shared by different tools.
        var owned=model.getManagedDisposables().iterator();
        while(owned.hasNext())if(owned.next() instanceof Texture)owned.remove();
        for(var material:model.materials)material.set(IntAttribute.createCullFace(GL20.GL_NONE));
        return model;
    }

    static DefaultShader.Config shaderConfig() {
        var config=new DefaultShader.Config(Gdx.files.internal("shaders/asset.vert").readString(),
            Gdx.files.internal("shaders/asset.frag").readString());
        config.numDirectionalLights=2;
        config.numPointLights=5;
        config.numBones=36;
        return config;
    }

    @Override public void dispose() {
        for(Texture texture:textures.values())texture.dispose();
        textures.clear();
    }
}
