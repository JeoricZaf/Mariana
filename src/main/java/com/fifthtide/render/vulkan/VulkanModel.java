package com.fifthtide.render.vulkan;

import com.badlogic.gdx.Files.FileType;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.data.*;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.JsonReader;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.*;
import javax.imageio.ImageIO;

/** GL-free CPU bridge: reuses LibGDX's actual G3DJ parser, not Model/Mesh/Texture. */
public final class VulkanModel implements AutoCloseable {
    public record Material(String id,float red,float green,float blue,float alpha,
                           float shininess,Vector3 specular,String diffuseTexture) { }
    public record Part(String nodeId,VulkanResources.Mesh mesh,Material material,long texture,VulkanMaterials.Surface surface) { }
    public final List<Part> parts=new ArrayList<>();
    private final List<com.fifthtide.render.WeatherSurfaces> surfaces=new ArrayList<>();
    private final Map<String,VulkanMaterials.Surface> shading=new LinkedHashMap<>();
    private final Map<String,Matrix4> restInverse=new HashMap<>();
    private record FlexiblePart(VulkanResources.Mesh mesh,float[] rest,float[] deformed,Matrix4 world,Matrix4 normal,int surface,int[] indices){}
    private final List<FlexiblePart> flexibleParts=new ArrayList<>();
    private final boolean flexibleRod;
    private float lastBend=Float.NaN,lastSway=Float.NaN;
    public com.badlogic.gdx.graphics.g3d.ModelInstance pose;
    public final Map<String,VulkanResources.Image> textures=new LinkedHashMap<>();
    public final Vector3 minimum=new Vector3(Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY);
    public final Vector3 maximum=new Vector3(Float.NEGATIVE_INFINITY,Float.NEGATIVE_INFINITY,Float.NEGATIVE_INFINITY);
    public int vertexCount,indexCount,materialCount,nodeCount;
    private final VulkanRenderer renderer;
    private final TextureCache cache;
    private final boolean ownsCache;
    private boolean closed;
    private static final class ClasspathFile extends FileHandle {
        ClasspathFile(String path){super(path,FileType.Classpath);}
        // Shader adapters match canonical source lines; Windows checkout newlines have no shader meaning.
        @Override public String readString(){return super.readString().replace("\r\n","\n");}
    }
    public static FileHandle resource(String path){return new ClasspathFile(path);}
    public static BufferedImage image(String path) {
        try(var input=resource(path).read()) {var image=ImageIO.read(input);if(image==null)throw new IOException("No image decoder");return image;}
        catch(IOException e){throw new IllegalArgumentException("Cannot decode resource "+path,e);}
    }
    public static BufferedImage image(String path,int quality) {
        if(quality==2)return image(path);
        var pixels=com.fifthtide.render.TextureSettings.pixels(resource(path),quality);
        try{var result=new BufferedImage(pixels.getWidth(),pixels.getHeight(),BufferedImage.TYPE_INT_ARGB);
            for(int y=0;y<pixels.getHeight();y++)for(int x=0;x<pixels.getWidth();x++){int rgba=pixels.getPixel(x,y);result.setRGB(x,y,(rgba>>>8)|(rgba<<24));}return result;
        }finally{pixels.dispose();}
    }
    public VulkanModel(VulkanRenderer renderer,String path) {
        this(renderer,path,new TextureCache(renderer),true,false);
    }
    public VulkanModel(VulkanRenderer renderer,String path,TextureCache cache){this(renderer,path,cache,false,false);}
    public VulkanModel(VulkanRenderer renderer,String path,TextureCache cache,boolean flexibleRod){this(renderer,path,cache,false,flexibleRod);}
    private VulkanModel(VulkanRenderer renderer,String path,TextureCache cache,boolean ownsCache,boolean flexibleRod) {
        this.renderer=renderer;this.cache=cache;this.ownsCache=ownsCache;this.flexibleRod=flexibleRod;
        try {
            ModelData data=new G3dModelLoader(new JsonReader()).loadModelData(resource(path));
            pose=com.fifthtide.render.CpuRig.from(data);
            materialCount=data.materials.size;
            Map<String,ModelMesh> meshes=new HashMap<>();for(var mesh:data.meshes)meshes.put(mesh.id,mesh);
            Map<String,Material> materials=new HashMap<>();Map<String,Long> sets=new HashMap<>();
            for(ModelMaterial m:data.materials) {
                String diffuse=null,normalMap=null,surfaceMap=null;
                if(m.textures!=null)for(var t:m.textures) {
                    if(t.usage==ModelTexture.USAGE_DIFFUSE){if(diffuse!=null)throw new IllegalArgumentException("Multiple diffuse slots: "+m.id);diffuse=t.fileName;}
                    if(t.usage==ModelTexture.USAGE_NORMAL)normalMap=t.fileName;
                    if(t.usage==ModelTexture.USAGE_SPECULAR)surfaceMap=t.fileName;
                    if(!textures.containsKey(t.fileName)){var texture=cache.get(t.fileName);textures.put(t.fileName,texture.image());sets.put(t.fileName,texture.set());}
                }
                if(diffuse==null)throw new IllegalArgumentException("Missing diffuse texture: "+m.id);
                var color=m.diffuse;
                materials.put(m.id,new Material(m.id,color==null?1:color.r,color==null?1:color.g,color==null?1:color.b,m.opacity,m.shininess,
                    m.specular==null?new Vector3():new Vector3(m.specular.r,m.specular.g,m.specular.b),diffuse));
                shading.put(m.id,renderer.materials.create(materials.get(m.id),textures.get(diffuse),textures.get(normalMap),textures.get(surfaceMap)));
            }
            for(var node:data.nodes)loadNode(node,new Matrix4(),meshes,materials,sets);
            if(parts.isEmpty())throw new IllegalArgumentException("No drawable model parts: "+path);
        }catch(RuntimeException|Error e){close();throw e;}
    }
    private void loadNode(ModelNode node,Matrix4 parent,Map<String,ModelMesh> meshes,Map<String,Material> materials,Map<String,Long> sets) {
        nodeCount++;
        Matrix4 local=new Matrix4().set(node.translation==null?new Vector3():node.translation,node.rotation==null?new Quaternion():node.rotation,node.scale==null?new Vector3(1,1,1):node.scale);
        Matrix4 world=new Matrix4(parent).mul(local),normal=new Matrix4(world).inv().tra();
        restInverse.put(node.id,new Matrix4(world).inv());
        if(node.parts!=null)for(var slot:node.parts) {
            if(slot.bones!=null&&slot.bones.size>0)throw new IllegalArgumentException("Skinned model requires skinning pipeline: "+node.id);
            ModelMesh mesh=meshes.get(node.meshId);if(mesh==null)throw new IllegalArgumentException("Missing mesh: "+node.meshId);
            if(mesh.attributes.length!=3||mesh.attributes[0].usage!=Usage.Position||mesh.attributes[1].usage!=Usage.Normal||mesh.attributes[2].usage!=Usage.TextureCoordinates
                ||mesh.attributes[0].numComponents!=3||mesh.attributes[1].numComponents!=3||mesh.attributes[2].numComponents!=2)
                throw new IllegalArgumentException("Unsupported vertex layout on "+mesh.id+" (expected position/normal/UV)");
            ModelMeshPart source=null;for(var p:mesh.parts)if(p.id.equals(slot.meshPartId))source=p;
            if(source==null||source.primitiveType!=4)throw new IllegalArgumentException("Missing triangle part: "+slot.meshPartId);
            Material material=materials.get(slot.materialId);if(material==null)throw new IllegalArgumentException("Missing material: "+slot.materialId);
            float[] v=mesh.vertices.clone();transformVertices(v,world,normal);
            for(int i=0;i<v.length;i+=8){minimum.set(Math.min(minimum.x,v[i]),Math.min(minimum.y,v[i+1]),Math.min(minimum.z,v[i+2]));maximum.set(Math.max(maximum.x,v[i]),Math.max(maximum.y,v[i+1]),Math.max(maximum.z,v[i+2]));}
            int[] indices=new int[source.indices.length];for(int i=0;i<indices.length;i++)indices[i]=Short.toUnsignedInt(source.indices[i]);
            surfaces.add(com.fifthtide.render.WeatherSurfaces.from(v,indices));
            boolean flexible=flexibleRod&&com.fifthtide.render.RodDeformation.flexible(mesh.vertices,8,0);
            var gpu=new VulkanResources.Mesh(renderer.context,v,indices,flexible);parts.add(new Part(node.id,gpu,material,sets.get(material.diffuseTexture()),shading.get(material.id())));vertexCount+=v.length/8;indexCount+=indices.length;
            if(flexible)flexibleParts.add(new FlexiblePart(gpu,mesh.vertices.clone(),mesh.vertices.clone(),world,normal,surfaces.size()-1,indices));
        }
        if(node.children!=null)for(var child:node.children)loadNode(child,world,meshes,materials,sets);
    }
    private static void transformVertices(float[] vertices,Matrix4 world,Matrix4 normal) {
        Vector3 p=new Vector3(),n=new Vector3();
        for(int i=0;i<vertices.length;i+=8){p.set(vertices[i],vertices[i+1],vertices[i+2]).mul(world);n.set(vertices[i+3],vertices[i+4],vertices[i+5]).rot(normal).nor();
            vertices[i]=p.x;vertices[i+1]=p.y;vertices[i+2]=p.z;vertices[i+3]=n.x;vertices[i+4]=n.y;vertices[i+5]=n.z;}
    }
    /** Same local flex as the GL rod; retain baked bind transforms for posedDraws. */
    public void flex(float bend,float sway) {
        if(bend==lastBend&&sway==lastSway)return;
        renderer.awaitFrame();
        for(var part:flexibleParts){System.arraycopy(part.rest,0,part.deformed,0,part.rest.length);
            com.fifthtide.render.RodDeformation.apply(part.rest,part.deformed,8,0,3,bend,sway);
            transformVertices(part.deformed,part.world,part.normal);part.mesh.updateVertices(part.deformed);
            surfaces.set(part.surface,com.fifthtide.render.WeatherSurfaces.from(part.deformed,part.indices));}
        lastBend=bend;lastSway=sway;
    }
    /** MVP and inverse-transpose model normals stay caller-owned; model-node transforms were baked on upload. */
    public boolean blocked(Vector3 from,Vector3 to,Matrix4 transform,float radius){for(var surface:surfaces)if(surface.blocked(from,to,transform,radius))return true;return false;}
    public void weatherSurfaces(List<com.fifthtide.render.WeatherSurfaces.Placed> out,Matrix4 transform,boolean posed) {
        for(int i=0;i<parts.size();i++) {
            Matrix4 model=new Matrix4(transform);
            if(posed)model.mul(pose.getNode(parts.get(i).nodeId()).globalTransform).mul(restInverse.get(parts.get(i).nodeId()));
            out.add(new com.fifthtide.render.WeatherSurfaces.Placed(surfaces.get(i),model));
        }
    }
    public List<VulkanRenderer.Draw> draws(Matrix4 viewProjection,Matrix4 model) {
        Matrix4 mvp=new Matrix4(viewProjection).mul(model),normal=new Matrix4(model).inv().tra();List<VulkanRenderer.Draw> draws=new ArrayList<>(parts.size());
        for(var part:parts){Material m=part.material();draws.add(new VulkanRenderer.Draw(part.mesh(),part.texture(),mvp,normal,m.red(),m.green(),m.blue(),m.alpha(),false).shaded(part.surface(),model).identified("model"));}return draws;
    }
    public void anisotropy(int value){cache.anisotropy(value);}
    /** Rigid authored tool nodes retain the same ModelInstance pose used by the GL viewmodel. */
    public List<VulkanRenderer.Draw> posedDraws(Matrix4 viewProjection) {
        List<VulkanRenderer.Draw> result=new ArrayList<>(parts.size());
        for(var part:parts) {
            Matrix4 model=new Matrix4(pose.transform).mul(pose.getNode(part.nodeId()).globalTransform).mul(restInverse.get(part.nodeId()));
            Material m=part.material();result.add(new VulkanRenderer.Draw(part.mesh(),part.texture(),new Matrix4(viewProjection).mul(model),new Matrix4(model).inv().tra(),m.red(),m.green(),m.blue(),m.alpha(),false).shaded(part.surface(),model).identified("model"));
        }
        return result;
    }
    /** Rest mesh without sleeves/hands; live animation and flex remain untouched. */
    public List<VulkanRenderer.Draw> thumbnailDraws(Matrix4 projection,int index) {
        var rotation=com.fifthtide.render.ToolIconPose.rotation(index);
        var bounds=new com.badlogic.gdx.math.collision.BoundingBox().inf();
        for(int i=0;i<parts.size();i++)if(com.fifthtide.render.ToolIconPose.visible(parts.get(i).material.id()))surfaces.get(i).extendBounds(bounds,rotation);
        var all=draws(projection,com.fifthtide.render.ToolIconPose.transform(rotation,bounds));
        List<VulkanRenderer.Draw> result=new ArrayList<>();
        for(int i=0;i<parts.size();i++)if(com.fifthtide.render.ToolIconPose.visible(parts.get(i).material.id()))result.add(all.get(i));
        return result;
    }
    public static final class TextureCache implements AutoCloseable {
        private record Texture(VulkanResources.Image image,long set){}
        private final VulkanRenderer renderer;
        private final boolean repeat;
        private final int quality;
        private float anisotropy;
        private final Map<String,Texture> entries=new LinkedHashMap<>();
        public TextureCache(VulkanRenderer renderer){this(renderer,false);}
        public TextureCache(VulkanRenderer renderer,boolean repeat){this.renderer=renderer;this.repeat=repeat;quality=renderer.textureQuality;anisotropy=Math.min(4,renderer.context.maxAnisotropy);}
        private Texture get(String path) {
            var found=entries.get(path);if(found!=null)return found;
            var pixels=image(path,quality);int levels=32-Integer.numberOfLeadingZeros(Math.max(pixels.getWidth(),pixels.getHeight()));
            var image=VulkanResources.texture(renderer.context,pixels,true,repeat?levels:Math.min(levels,quality+2),repeat,anisotropy);
            try{var texture=new Texture(image,renderer.texture(image));entries.put(path,texture);return texture;}catch(RuntimeException|Error e){image.close();throw e;}
        }
        public void anisotropy(int requested) {
            float value=Math.max(1,Math.min(requested,renderer.context.maxAnisotropy));if(value==anisotropy)return;
            renderer.awaitFrame();
            for(var texture:entries.values()) {
                var image=texture.image;long previous=image.sampler;
                image.sampler=VulkanResources.textureSampler(renderer.context,true,image.levels,repeat,value);
                renderer.pipeline.updateDescriptor(texture.set,image);renderer.materials.refreshSampler(image);
                org.lwjgl.vulkan.VK10.vkDestroySampler(renderer.context.device,previous,null);
            }
            anisotropy=value;
        }
        public void close(){renderer.awaitDisposal();for(var texture:entries.values()){renderer.releaseTexture(texture.set());texture.image().close();}entries.clear();}
    }
    @Override public void close(){if(closed)return;closed=true;renderer.awaitDisposal();for(var part:parts)part.mesh().close();for(var material:shading.values())renderer.materials.release(material);shading.clear();if(ownsCache)cache.close();if(pose!=null)pose.model.dispose();}
}
