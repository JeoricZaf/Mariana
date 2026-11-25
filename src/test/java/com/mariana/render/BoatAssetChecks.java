package com.mariana.render;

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
        if (data.nodes.size != 158 || data.materials.size != 11) throw new AssertionError("Incomplete boat");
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
        // The imported outrigger floats must clear the beach even below their neutral waterline.
        var mooring=com.mariana.model.VillageLayout.MOORING;
        var pose=new com.badlogic.gdx.math.Matrix4().translate(mooring.x(),com.mariana.model.BoatDeck.DRAFT,mooring.z())
            .rotate(Vector3.Y,com.mariana.model.VillageLayout.MOORING_YAW+180);
        for(int mesh:new int[]{96,128}) {
            float[] vertices=data.meshes.get(mesh).vertices;
            for(int i=0;i<vertices.length;i+=8) {
                var p=new Vector3(vertices[i],vertices[i+1],vertices[i+2]).mul(pose);
                float sand=com.mariana.model.VillageLayout.foreshoreHeight(p.x-com.mariana.model.VillageLayout.shoreX(p.z),p.z);
                if(p.y-sand<.12f)throw new AssertionError("Moored float lacks rocking clearance above sand: "+p);
                for(var post:com.mariana.model.VillageLayout.SHED_POSTS)
                    if(Math.abs(p.x-post.x())<post.width()/2+.23f&&Math.abs(p.z-post.z())<post.length()/2+.23f)
                        throw new AssertionError("Moored float intersects shed post: "+p);
                if(p.x<=com.mariana.model.VillageLayout.shoreX(p.z))throw new AssertionError("Moored float must stay seaward of the beach lip: "+p);
            }
        }
        var departure=com.mariana.model.VillageLayout.LANDING;
        if(!com.mariana.model.VillageLayout.walkable(departure.x(),departure.z())
                ||!departure.near(new com.mariana.model.VillageLayout.Point(departure.x()-.5f,departure.z()),com.mariana.model.VillageLayout.REACH))
            throw new AssertionError("Boat-side landing must remain reachable from land");
        System.out.println("PASS moored floats clear sand and shed posts on open beach; boat-side landing remains reachable");
        var canopy=data.meshes.get(38);
        Ray shadeRay=new Ray();Vector3 shadeHit=new Vector3();
        for(float x=-1f;x<=1f;x+=.2f)for(float z=-3;z<=4.1f;z+=.1f)
            if(com.mariana.model.BoatDeck.shade(x,z)) {
                shadeRay.set(-x,2.15f,-z,0,1,0);
                if(!Intersector.intersectRayTriangles(shadeRay,canopy.vertices,canopy.parts[0].indices,8,shadeHit))
                    throw new AssertionError("Shade outside edited canopy at "+x+","+z);
            }
        var hull=data.meshes.get(80);
        Ray ray=new Ray();Vector3 hit=new Vector3();
        for(float z=FloodSurface.MIN_Z;z<=FloodSurface.MAX_Z;z+=.125f)for(float f:new float[]{0,.3f,.6f,1}) {
            float width=FloodSurface.halfWidth(z,f);
            float y=FloodSurface.height(f,2,.9f,width,z);
            // Asset has identity nodes and the renderer's yaw negates local X/Z.
            ray.set(0,y,-z,1,0,0);
            if(!Intersector.intersectRayTriangles(ray,hull.vertices,hull.parts[0].indices,8,hit)||width>hit.x-.008f)
                throw new AssertionError("Flood extends through measured hull at z="+z+" flood="+f+" width="+width+" hit="+hit);
        }
        System.out.println("Boat classpath loader: 158 nodes, 11 textured materials, one decoded 4096x2048 atlas + notices");
        System.out.println("PASS flood footprint checked against indexed hull triangles at four levels");
    }
}
