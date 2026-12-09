package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.Renderable;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.shaders.DefaultShader;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.JsonReader;
import com.mariana.model.Fish;
import com.mariana.model.FishView;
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
    final Map<String, Pixmap> preloadedPixmaps = new java.util.concurrent.ConcurrentHashMap<>();

    Model load(String name) {
        return loadPath(DIRECTORY+name+".g3dj");
    }

    Model loadPath(String path) {
        return load(Gdx.files.internal(path));
    }

    Model load(FileHandle file) {
        Model model=new G3dModelLoader(file.extension().equals("g3db")?new MeshUBJsonReader():new JsonReader()).loadModel(file,
            filename -> textures.computeIfAbsent(filename,key -> {
                Pixmap preloaded = preloadedPixmaps.remove(key);
                if(preloaded == null) preloaded = preloadedPixmaps.remove(Gdx.files.internal(key).path());
                Texture texture;
                if(preloaded != null) {
                    try {
                        texture = new Texture(preloaded, true);
                    } finally {
                        preloaded.dispose();
                    }
                } else {
                    texture = TextureSettings.load(key);
                }
                texture.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear);
                texture.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat);
                texture.setAnisotropicFilter(4);
                return texture;
            }));
        if (file.path().startsWith("models/characters/")) {
            // Legacy cast bundles can contain mouth tracks. Keep those bones in their bind pose.
            for (var clip : model.animations) {
                for (int i = clip.nodeAnimations.size - 1; i >= 0; i--) {
                    String bone = clip.nodeAnimations.get(i).node.id;
                    if (bone.equals("jaw") || bone.startsWith("mouth_")
                        || bone.startsWith("lip_") || bone.startsWith("cheek_"))
                        clip.nodeAnimations.removeIndex(i);
                }
            }
            // Skin maps already paint brows; the separate brow mesh floats off the face.
            for (var node : model.nodes) dropBrowParts(node);
        }
        // Character exporters reserve cutouts for hair and brows; a prop named *-decal is paint whose map carries alpha.
        boolean decal = file.path().startsWith("models/prop/") && file.nameWithoutExtension().endsWith("-decal");
        for (var material : model.materials) {
            if (decal || file.path().startsWith("models/characters/") && material.id.startsWith("cutout-")) {
                material.set(FloatAttribute.createAlphaTest(decal ? .5f : .42f));
                material.set(new BlendingAttribute(false, GL20.GL_ONE, GL20.GL_ZERO, 1));
            }
        }
        // Models own their meshes. This cache owns maps shared by different tools.
        var owned=model.getManagedDisposables().iterator();
        while(owned.hasNext())if(owned.next() instanceof Texture)owned.remove();
        // Village sheets already have reverse faces; drawing both layers causes depth fighting.
        int cullFace=file.path().equals("models/trintsera/village.g3dj")
            || file.path().startsWith("models/houses/") ? GL20.GL_BACK : GL20.GL_NONE;
        for(var material:model.materials)material.set(IntAttribute.createCullFace(cullFace));
        for(Pixmap p : preloadedPixmaps.values()) p.dispose();
        preloadedPixmaps.clear();
        return model;
    }

    static void dropBrowParts(com.badlogic.gdx.graphics.g3d.model.Node node) {
        for (int i = node.parts.size - 1; i >= 0; i--) {
            var material = node.parts.get(i).material;
            if (material != null && material.id.endsWith("-brows")) node.parts.removeIndex(i);
        }
        for (var child : node.getChildren()) dropBrowParts(child);
    }

    Texture neutral(boolean normal) {
        return textures.computeIfAbsent(normal?"neutral-normal":"neutral-surface",key -> {
            Pixmap pixel=new Pixmap(1,1,Pixmap.Format.RGBA8888);
            try {
                pixel.setColor(normal?.5f:.8f,normal?.5f:0,1,1);pixel.fill();
                Texture texture=new Texture(pixel,true);
                texture.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear);
                texture.setAnisotropicFilter(4);
                return texture;
            } finally {pixel.dispose();}
        });
    }

    static DefaultShader.Config shaderConfig() {
        var config=new DefaultShader.Config(Gdx.files.internal("shaders/asset.vert").readString(),
            Gdx.files.internal("shaders/asset.frag").readString());
        config.numDirectionalLights=2;
        config.numPointLights=5;
        config.numBones=36;
        return config;
    }

    static class AssetShader extends DefaultShader {
        private final boolean packed;
        private final boolean village;
        private final boolean depthFade;
        private final boolean beach;

        AssetShader(Renderable renderable, Config fallback) {
            super(renderable,config(renderable,fallback));
            packed=isPacked(renderable);
            village=isVillage(renderable);
            depthFade=isDepthFade(renderable);
            beach=isBeach(renderable);
        }

        private static boolean isPacked(Renderable renderable) {
            return renderable.material.id.startsWith("real-");
        }

        private static boolean isVillage(Renderable renderable) {
            return renderable.material.id.startsWith("real-village-");
        }

        private static boolean isDepthFade(Renderable renderable) {
            return renderable.material.id.equals("real-shark-retreat");
        }

        private static boolean isBeach(Renderable renderable) {
            return renderable.material.id.startsWith("real-village-beach-");
        }

        private static Config config(Renderable renderable, Config fallback) {
            if(!isPacked(renderable))return fallback;
            Config config=shaderConfig();
            if(isVillage(renderable)) {
                config.vertexShader="#define villageCentroidUV\n"+config.vertexShader;
                config.fragmentShader="#define villageCentroidUV\n"+config.fragmentShader;
            }
            if(isDepthFade(renderable))config.fragmentShader="#define depthFadeFlag\n"+config.fragmentShader;
            if(isBeach(renderable))config.fragmentShader="#define villageBeach\n"+config.fragmentShader;
            return config;
        }

        @Override public boolean canRender(Renderable renderable) {
            // DefaultShader's material mask does not distinguish shader variants by ID.
            return packed==isPacked(renderable)&&village==isVillage(renderable)&&depthFade==isDepthFade(renderable)&&beach==isBeach(renderable)&&super.canRender(renderable);
        }

        protected void bindBeachTextures(Renderable renderable) {}

        @Override public void render(Renderable renderable) {
            if(beach)bindBeachTextures(renderable);
            super.render(renderable);
        }
    }

    @Override public void dispose() {
        for(Texture texture:textures.values())texture.dispose();
        textures.clear();
    }
}
