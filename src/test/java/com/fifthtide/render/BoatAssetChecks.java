package com.fifthtide.render;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.data.ModelData;
import com.badlogic.gdx.utils.JsonReader;
import java.nio.file.Path;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.Ray;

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
        var hull=data.meshes.get(103);
        Ray ray=new Ray();Vector3 hit=new Vector3();
        for(float z=-2.9f;z<3.95f;z+=.4f)for(float f:new float[]{0,.3f,.6f,1}) {
            float width=FloodSurface.halfWidth(z,f);
            float y=FloodSurface.height(f,2,.9f,width,z);
            // Asset has identity nodes and the renderer's yaw negates local X/Z.
            ray.set(0,y,-z,1,0,0);
            if(!Intersector.intersectRayTriangles(ray,hull.vertices,hull.parts[0].indices,8,hit)||width>hit.x-.008f)
                throw new AssertionError("Flood extends through measured hull at z="+z+" flood="+f+" width="+width+" hit="+hit);
        }
        System.out.println("Boat resource loader: 184 nodes, 11 materials, 7 textures");
        System.out.println("PASS flood footprint checked against indexed hull triangles at four levels");
    }
}
