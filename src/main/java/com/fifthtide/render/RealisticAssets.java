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
import com.fifthtide.model.Fish;
import com.fifthtide.model.FishView;
import java.util.LinkedHashMap;
import java.util.Map;

/** Offline-authored meshes, with one shared texture allocation per map. */
final class RealisticAssets implements Disposable {
    static final String DIRECTORY="models/realistic/";
    static final String[] NAMES={"bucket","hammer","spear","rod-0","rod-1","rod-2",
        "crate","equipment-bag","fish-sardine","fish-round-scad","fish-mackerel",
        "fish-trevally","fish-flying-fish","fish-tuna",
        "fish-sardine-low","fish-round-scad-low","fish-mackerel-low",
        "fish-trevally-low","fish-flying-fish-low","fish-tuna-low","shark","shark-tail","islands"};
    static String fishName(Fish.Species species) {
        return switch(species) {
            case SARDINE -> "fish-sardine";
            case ROUND_SCAD -> "fish-round-scad";
            case MACKEREL -> "fish-mackerel";
            case FLYING_FISH -> "fish-flying-fish";
            case TREVALLY -> "fish-trevally";
            case TUNA -> "fish-tuna";
            default -> throw new IllegalArgumentException("Legacy fish has no active model: "+species);
        };
    }
    static String lowFishName(Fish.Species species) { return fishName(species)+"-low"; }
    static boolean detailedFish(FishView.Activity activity) {
        return switch(activity) {
            case SWIMMING, APPROACHING -> false;
            case BITING, HOOKED -> true;
        };
    }
    private final Map<String,Texture> textures=new LinkedHashMap<>();

    Model load(String name) {
        return loadPath(DIRECTORY+name+".g3dj");
    }

    Model loadPath(String path) {
        Model model=new G3dModelLoader(new JsonReader()).loadModel(Gdx.files.internal(path),
            filename -> textures.computeIfAbsent(filename,key -> {
                Texture texture=TextureSettings.load(key);
                texture.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear);
                texture.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat);
                texture.setAnisotropicFilter(4);
                return texture;
            }));
        // Models own their meshes. This cache owns maps shared by different tools.
        var owned=model.getManagedDisposables().iterator();
        while(owned.hasNext())if(owned.next() instanceof Texture)owned.remove();
        // Village sheets already have reverse faces; drawing both layers causes depth fighting.
        int cullFace=path.equals("models/malitbog/village.g3dj")?GL20.GL_BACK:GL20.GL_NONE;
        for(var material:model.materials)material.set(IntAttribute.createCullFace(cullFace));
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
