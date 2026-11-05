package com.fifthtide.render;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.data.ModelData;
import com.badlogic.gdx.utils.JsonReader;

import java.util.HashSet;
import javax.imageio.ImageIO;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.Ray;

/** CPU check for the packaged boat model and every referenced texture. */
public final class BoatAssetChecks {
    public static void main(String[] args) {
        // Classpath-only: test the built JAR/classes, never silently fall back to
        // the source tree while claiming that packaging passed.
        var files = new Lwjgl3Files();
        FileHandle file = files.classpath(BoatAsset.PATH);
        if (!file.exists()) throw new AssertionError("Boat resource missing: " + file);
        ModelData data = new G3dModelLoader(new JsonReader()).loadModelData(file);
        if (data.nodes.size != 184 || data.materials.size != 11) throw new AssertionError("Incomplete boat");
        int count = 0;
        var images = new HashSet<String>();
        for (var material : data.materials) if (material.textures != null) for (var texture : material.textures) {
            FileHandle image = files.classpath(texture.fileName);
            if (!image.exists()) throw new AssertionError("Missing texture " + texture.fileName);
            if (images.add(texture.fileName)) try (var stream = image.read()) {
                var decoded = ImageIO.read(stream);
                if (decoded == null || decoded.getWidth() != 4096 || decoded.getHeight() != 2048)
                    throw new AssertionError("Invalid boat albedo: " + image);
            } catch (java.io.IOException error) { throw new AssertionError("Undecodable " + image, error); }
            count++;
        }
        if (count != 11 || images.size() != 1) throw new AssertionError("Texture slots/unique images: " + count + "/" + images.size());
        if (!files.classpath("META-INF/licenses/boat-wood-CC0.txt").exists()
                || !file.sibling("TEXTURE_SOURCES.md").exists()) throw new AssertionError("Missing boat texture notices");
        var hull=data.meshes.get(103);
        Ray ray=new Ray();Vector3 hit=new Vector3();
        for(float z=FloodSurface.MIN_Z;z<=FloodSurface.MAX_Z;z+=.125f)for(float f:new float[]{0,.3f,.6f,1}) {
            float width=FloodSurface.halfWidth(z,f);
            float y=FloodSurface.height(f,2,.9f,width,z);
            // Asset has identity nodes and the renderer's yaw negates local X/Z.
            ray.set(0,y,-z,1,0,0);
            if(!Intersector.intersectRayTriangles(ray,hull.vertices,hull.parts[0].indices,8,hit)||width>hit.x-.008f)
                throw new AssertionError("Flood extends through measured hull at z="+z+" flood="+f+" width="+width+" hit="+hit);
        }
        System.out.println("Boat classpath loader: 184 nodes, 11 textured materials, one decoded 4096x2048 atlas + notices");
        System.out.println("PASS flood footprint checked against indexed hull triangles at four levels");
    }
}
