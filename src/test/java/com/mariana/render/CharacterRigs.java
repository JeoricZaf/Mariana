package com.mariana.render;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.mariana.model.pose.Skeleton;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Shipped character skeletons for the pose harness checks, loaded without a graphics context. */
public final class CharacterRigs {
    static final String MODELS = "models/characters/";
    /** Skeleton-only models hold no GPU resources, so they are kept for every check in the run. */
    private static final Map<String, Model> LOADED = new HashMap<>();

    private CharacterRigs() {}

    /** Every shipped character model name, without folder or extension. */
    public static List<String> names() {
        var names = new ArrayList<String>();
        for (FileHandle file : new Lwjgl3Files().local("src/main/resources/" + MODELS).list(".g3db"))
            if (!file.isDirectory()) names.add(file.nameWithoutExtension());
        names.sort(null);
        return names;
    }

    /** A model's skeleton and clips (no meshes), for headless use; shared, so callers must not dispose it. */
    static synchronized Model load(String name) {
        return LOADED.computeIfAbsent(name, key -> AugustinModelChecks.skeleton(
            new G3dModelLoader(new MeshUBJsonReader()).loadModelData(new Lwjgl3Files().classpath(MODELS + key + ".g3db"))));
    }

    /** The bone hierarchy and bind pose the game's pose gate builds for this model. */
    public static Skeleton skeleton(String name) {
        return PoseGate.skeleton(new ModelInstance(load(name)), new ArrayList<>());
    }
}
