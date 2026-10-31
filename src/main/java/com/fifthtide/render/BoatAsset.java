package com.fifthtide.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.utils.JsonReader;

/** Project-local static boat; its source provenance remains unverified. */
final class BoatAsset {
    static final String PATH = "models/boat/boat.g3dj";
    private BoatAsset() { }
    static Model load() {
        return new G3dModelLoader(new JsonReader()).loadModel(Gdx.files.internal(PATH));
    }
}
