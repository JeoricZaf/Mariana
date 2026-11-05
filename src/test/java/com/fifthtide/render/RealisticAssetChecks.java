package com.fifthtide.render;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.data.ModelTexture;
import com.badlogic.gdx.graphics.g3d.model.data.ModelData;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.utils.JsonReader;
import com.fifthtide.model.Fish;
import com.fifthtide.model.FishView;
import java.util.HashSet;
import javax.imageio.ImageIO;

/** Packaged geometry, material data and the existing first-person coordinate contracts. */
public final class RealisticAssetChecks {
    public static void verify() throws Exception {
        var files=new Lwjgl3Files();
        var decoded=new HashSet<String>();
        var fishNames=new HashSet<String>();
        for(var species:com.fifthtide.model.Fish.Species.active())fishNames.add(RealisticAssets.fishName(species));
        if(fishNames.size()!=6)throw new AssertionError("Six explicit fish asset mappings required");
        int total=0;
        for(String name:RealisticAssets.NAMES) {
            var file=files.classpath(RealisticAssets.DIRECTORY+name+".g3dj");
            if(!file.exists())throw new AssertionError("Missing asset "+name);
            var data=new G3dModelLoader(new JsonReader()).loadModelData(file);
            int triangles=0;
            float minZ=Float.POSITIVE_INFINITY;
            boolean fixedRod=false,flexibleRod=false;
            for(var mesh:data.meshes) {
                int stride=0,weights=0;
                for(var attribute:mesh.attributes) {stride+=attribute.numComponents;if(attribute.usage==VertexAttributes.Usage.BoneWeight)weights++;}
                if(stride!=8||weights!=0||mesh.vertices.length%stride!=0)
                    throw new AssertionError("Asset vertex layout "+name);
                for(int i=0;i<mesh.vertices.length;i+=stride) {
                    for(int j=0;j<stride;j++)if(!Float.isFinite(mesh.vertices[i+j]))throw new AssertionError("Nonfinite "+name);
                    float nx=mesh.vertices[i+3],ny=mesh.vertices[i+4],nz=mesh.vertices[i+5];
                    if(Math.abs(nx*nx+ny*ny+nz*nz-1)>.004f)throw new AssertionError("Nonunit normal "+name);
                    if(name.endsWith("-low")&&(mesh.vertices[i+6]<0||mesh.vertices[i+6]>1||mesh.vertices[i+7]<0||mesh.vertices[i+7]>1))
                        throw new AssertionError("Fish LOD UV outside texture "+name);
                    minZ=Math.min(minZ,mesh.vertices[i+2]);

                }
                fixedRod|=mesh.id.contains("-fixed-");flexibleRod|=mesh.id.contains("-flex-");
                for(var part:mesh.parts) {
                    if(part.indices.length%3!=0)throw new AssertionError("Incomplete triangle "+name);
                    triangles+=part.indices.length/3;
                    for(short index:part.indices)if(Short.toUnsignedInt(index)>=mesh.vertices.length/stride)
                        throw new AssertionError("Index outside mesh "+name);
                }
            }
            if(triangles<100||triangles>110000)throw new AssertionError("Geometry budget "+name+": "+triangles);
            if(name.startsWith("rod-")&&(!fixedRod||!flexibleRod||minZ> -1.96f||minZ< -2.02f))
                throw new AssertionError("Rod tip/flex separation changed: "+name+" "+minZ);
            for(var material:data.materials) {
                if(name.endsWith("-low")&&material.opacity!=1)throw new AssertionError("Fish LOD must remain opaque "+name);
                if(name.equals("crate")&&(material.id.contains("fish")||material.id.matches("real-(eye|gill|iris)")))
                    throw new AssertionError("Obsolete fish baked into crate");
                if(material.id.matches(".*(skin-hand|nail-hand|sleeve-jacket|cuff-jacket).*"))
                    throw new AssertionError("Player body material in "+name+": "+material.id);
                var roles=new HashSet<Integer>();
                for(var texture:material.textures) {
                    roles.add(texture.usage);
                    if(decoded.add(texture.fileName))try(var stream=files.classpath(texture.fileName).read()) {
                        var image=ImageIO.read(stream);
                        int minimum=name.startsWith("fish-")?64:512;
                        if(image==null||image.getWidth()<minimum||image.getHeight()<minimum)
                            throw new AssertionError("Missing/undersized map "+texture.fileName);
                        if(texture.usage==ModelTexture.USAGE_NORMAL) {
                            for(int y=0;y<image.getHeight();y+=41)for(int x=0;x<image.getWidth();x+=41)
                                if((image.getRGB(x,y)&255)<128)throw new AssertionError("Inverted tangent normal "+texture.fileName);
                        }
                    }
                }
                if(!roles.equals(java.util.Set.of(ModelTexture.USAGE_DIFFUSE,ModelTexture.USAGE_SPECULAR,ModelTexture.USAGE_NORMAL)))
                    throw new AssertionError("Incomplete material "+name+"/"+material.id);
            }
            total+=triangles;
        }
        var motion=new G3dModelLoader(new JsonReader()).loadModelData(files.classpath(RealisticAssets.DIRECTORY+"tool-motion.g3dj"));
        if(motion.meshes.size!=0||motion.materials.size!=0||motion.animations.size!=10)
            throw new AssertionError("Tool motion must contain only animation nodes");
        for(var animation:motion.animations)if(animation.nodeAnimations.size!=3)
            throw new AssertionError("Incomplete tool motion "+animation.id);
        verifyFishLods(files);
        System.out.println("Realistic assets: "+RealisticAssets.NAMES.length+" meshes, "+total+" triangles, "+decoded.size()+" decoded shared maps");
    }

    private static void verifyFishLods(Lwjgl3Files files) {
        var names=new HashSet<String>();
        for(Fish.Species species:Fish.Species.active()) {
            String name=RealisticAssets.lowFishName(species);
            if(!names.add(name)||!java.util.List.of(RealisticAssets.NAMES).contains(name))
                throw new AssertionError("Missing/duplicate low fish mapping "+species);
            var loader=new G3dModelLoader(new JsonReader());
            var high=loader.loadModelData(files.classpath(RealisticAssets.DIRECTORY+RealisticAssets.fishName(species)+".g3dj"));
            var low=loader.loadModelData(files.classpath(RealisticAssets.DIRECTORY+name+".g3dj"));
            int budget=switch(species) {
                case SARDINE -> 750;
                case ROUND_SCAD -> 1400; // Retain the scutes and narrow lateral/gill strips.
                case MACKEREL -> 850;
                case FLYING_FISH -> 700;
                case TREVALLY -> 900;
                case TUNA -> 1050;
                default -> throw new AssertionError(species);
            };
            int count=triangles(low);
            if(count>budget||count>=triangles(high)*.4f)throw new AssertionError("Fish LOD budget "+name+": "+count);
            if(low.meshes.size!=3||low.materials.size!=3||low.nodes.size!=3||!textureRoutes(high).equals(textureRoutes(low)))
                throw new AssertionError("Fish LOD material/texture routing "+name);
            var parts=new HashSet<String>();
            var materials=new HashSet<String>();
            for(var material:low.materials)materials.add(material.id);
            for(var mesh:low.meshes)for(var part:mesh.parts)parts.add(part.id);
            for(var node:low.nodes)for(var part:node.parts)
                if(!parts.contains(part.meshPartId)||!materials.contains(part.materialId))throw new AssertionError("Fish LOD closure "+name);
            float[] a=bounds(high),b=bounds(low);
            for(int i=0;i<6;i++)if(Math.abs(a[i]-b[i])>.000002f)throw new AssertionError("Fish LOD bounds/nose "+name);
            boolean sharedNose=false;
            for(var h:high.meshes)for(int i=0;i<h.vertices.length;i+=8)if(h.vertices[i+2]==a[2])
                for(var l:low.meshes)for(int j=0;j<l.vertices.length;j+=8)
                    if(Math.abs(h.vertices[i]-l.vertices[j])<.000002f&&Math.abs(h.vertices[i+1]-l.vertices[j+1])<.000002f
                        &&Math.abs(h.vertices[i+2]-l.vertices[j+2])<.000002f)sharedNose=true;
            if(!sharedNose)throw new AssertionError("Fish LOD mouth anchor "+name);
            // Sample orthographic silhouette supports, including body depth and fin outlines.
            for(String material:new String[]{"", "-skin-", "-fin-"})for(int plane=0;plane<3;plane++)for(int step=0;step<32;step++) {
                double angle=step*Math.PI/16;
                if(Math.abs(support(high,material,plane,angle)-support(low,material,plane,angle))>(a[5]-a[2])*.02)
                    throw new AssertionError("Fish LOD silhouette "+name+" "+material+" plane "+plane);
            }
            System.out.println("Fish LOD "+species+": "+triangles(high)+" -> "+count+" triangles");
        }
        var activities=new FishView.Activity[]{FishView.Activity.SWIMMING,FishView.Activity.APPROACHING,
            FishView.Activity.BITING,FishView.Activity.HOOKED,FishView.Activity.HOOKED,FishView.Activity.SWIMMING};
        for(int i=0;i<activities.length;i++)if(RealisticAssets.detailedFish(activities[i])!=(i>=2&&i<=4))
            throw new AssertionError("Fish LOD must follow current activity, including escape: "+activities[i]);
    }

    private static int triangles(ModelData data) {
        int count=0;
        for(var mesh:data.meshes)for(var part:mesh.parts)count+=part.indices.length/3;
        return count;
    }
    private static java.util.Set<String> textureRoutes(ModelData data) {
        var routes=new HashSet<String>();
        for(var material:data.materials)for(var texture:material.textures)
            routes.add(material.id+":"+texture.usage+":"+texture.fileName);
        return routes;
    }
    private static float[] bounds(ModelData data) {
        float[] b={Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY,
            Float.NEGATIVE_INFINITY,Float.NEGATIVE_INFINITY,Float.NEGATIVE_INFINITY};
        for(var mesh:data.meshes)for(int i=0;i<mesh.vertices.length;i+=8)for(int axis=0;axis<3;axis++) {
            b[axis]=Math.min(b[axis],mesh.vertices[i+axis]);b[axis+3]=Math.max(b[axis+3],mesh.vertices[i+axis]);
        }
        return b;
    }
    private static double support(ModelData data,String material,int plane,double angle) {
        double maximum=Double.NEGATIVE_INFINITY;
        for(var mesh:data.meshes)if(mesh.id.contains(material))for(int i=0;i<mesh.vertices.length;i+=8)
            maximum=Math.max(maximum,mesh.vertices[i+plane]*Math.cos(angle)+mesh.vertices[i+(plane+1)%3]*Math.sin(angle));
        return maximum;
    }
}
