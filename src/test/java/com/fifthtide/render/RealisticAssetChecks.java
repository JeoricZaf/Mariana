package com.fifthtide.render;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.data.ModelTexture;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.utils.JsonReader;
import java.util.HashSet;
import javax.imageio.ImageIO;

/** Packaged geometry, material data and the existing first-person coordinate contracts. */
public final class RealisticAssetChecks {
    public static void verify() throws Exception {
        var files=new Lwjgl3Files();
        var decoded=new HashSet<String>();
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
                if(material.id.matches(".*(skin-hand|nail-hand|sleeve-jacket|cuff-jacket).*"))
                    throw new AssertionError("Player body material in "+name+": "+material.id);
                var roles=new HashSet<Integer>();
                for(var texture:material.textures) {
                    roles.add(texture.usage);
                    if(decoded.add(texture.fileName))try(var stream=files.classpath(texture.fileName).read()) {
                        var image=ImageIO.read(stream);
                        if(image==null||image.getWidth()<512||image.getHeight()<512)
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
        System.out.println("Realistic assets: "+RealisticAssets.NAMES.length+" meshes, "+total+" triangles, "+decoded.size()+" decoded shared maps");
    }
}
