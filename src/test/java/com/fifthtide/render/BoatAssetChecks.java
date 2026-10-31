package com.fifthtide.render;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.data.ModelData;
import com.badlogic.gdx.utils.JsonReader;
import java.nio.file.Path;

/** CPU check for the packaged boat model and every referenced texture. */
public final class BoatAssetChecks {
    public static void main(String[] args) {
        FileHandle file = new FileHandle(Path.of("src/main/resources", BoatAsset.PATH).toFile());
        if (!file.exists()) throw new AssertionError("Boat resource missing: " + file);
        ModelData data = new G3dModelLoader(new JsonReader()).loadModelData(file);
        if (data.nodes.size != 184 || data.materials.size != 11) throw new AssertionError("Incomplete boat");
        int count = 0;
        for (var material : data.materials) if (material.textures != null) for (var texture : material.textures) {
            if (!new FileHandle(texture.fileName).exists()) throw new AssertionError("Missing texture " + texture.fileName);
            count++;
        }
        if (count != 7) throw new AssertionError("Texture count: " + count);
        System.out.println("Boat resource loader: 184 nodes, 11 materials, 7 textures");
    }
}
