package com.fifthtide.render;

import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.utils.MeshBuilder;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.graphics.Color;
import com.fifthtide.render.vulkan.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.function.Consumer;

/** LibGDX's CPU shape tessellation, uploaded directly to Vulkan without creating a GL Mesh. */
final class VulkanShapes implements AutoCloseable {
    private final VulkanRenderer renderer;
    private final VulkanResources.Image white;
    private final long texture;
    private final List<VulkanResources.Mesh> meshes=new ArrayList<>();
    private final Map<VulkanResources.Mesh,WeatherSurfaces> surfaces=new IdentityHashMap<>();
    private final List<VulkanMaterials.Surface> materials=new ArrayList<>();
    VulkanShapes(VulkanRenderer renderer) {
        this.renderer=renderer;var pixels=new BufferedImage(1,1,BufferedImage.TYPE_INT_ARGB);pixels.setRGB(0,0,0xffffffff);
        white=VulkanResources.texture(renderer.context,pixels);texture=renderer.texture(white);
    }
    VulkanResources.Mesh build(Consumer<MeshBuilder> shape) {
        var builder=new MeshBuilder();builder.begin(Usage.Position|Usage.Normal|Usage.TextureCoordinates,4);shape.accept(builder);
        float[] vertices=new float[builder.getNumVertices()*8];short[] source=new short[builder.getNumIndices()];builder.getVertices(vertices,0);builder.getIndices(source,0);
        int[] indices=new int[source.length];for(int i=0;i<indices.length;i++)indices[i]=Short.toUnsignedInt(source[i]);
        var mesh=new VulkanResources.Mesh(renderer.context,vertices,indices);meshes.add(mesh);surfaces.put(mesh,WeatherSurfaces.from(vertices,indices));return mesh;
    }
    void weather(List<WeatherSurfaces.Placed> out,VulkanResources.Mesh mesh,Matrix4 transform){out.add(new WeatherSurfaces.Placed(surfaces.get(mesh),transform));}
    VulkanRenderer.Draw draw(VulkanResources.Mesh mesh,Matrix4 projection,Matrix4 transform,float r,float g,float b){return new VulkanRenderer.Draw(mesh,texture,new Matrix4(projection).mul(transform),new Matrix4(transform).inv().tra(),r,g,b,1,false);}
    VulkanMaterials.Surface material(String hex,float shine,float emission) {
        Color c=Color.valueOf(hex);Vector3 specular=shine>0?new Vector3(.24f,.26f,.25f):new Vector3();
        var surface=renderer.materials.create(new VulkanModel.Material("scene",c.r,c.g,c.b,1,shine,specular,"white"),white,null,null,new Vector3(c.r,c.g,c.b).scl(emission));
        materials.add(surface);return surface;
    }
    VulkanRenderer.Draw draw(VulkanResources.Mesh mesh,Matrix4 projection,Matrix4 transform,VulkanMaterials.Surface material) {
        return draw(mesh,projection,transform,1,1,1).shaded(material,new Matrix4(transform));
    }
    public void close(){renderer.awaitDisposal();for(var mesh:meshes)mesh.close();for(var material:materials)renderer.materials.release(material);renderer.releaseTexture(texture);white.close();}
}
