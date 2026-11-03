package com.fifthtide.render.vulkan;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.*;
import com.fifthtide.render.SceneLighting;
import com.fifthtide.render.SceneState;
import java.nio.*;
import java.util.*;
import java.util.regex.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Original LibGDX boat shader and authored PBR shader, with native material/lighting bindings. */
public final class VulkanMaterials implements AutoCloseable {
    public record Surface(long set,boolean realistic,VulkanResources.Buffer parameters,List<VulkanResources.Image> images){}
    private final VulkanContext c;
    public long layout,boat,realistic,thumbnailBoat,thumbnailRealistic;
    private long materialLayout,lightingLayout,pool,lightingSet;
    private VulkanResources.Buffer lighting;
    private final Set<Surface> surfaces=new HashSet<>();
    private final SceneLighting environment=new SceneLighting();
    public VulkanMaterials(VulkanContext c,long renderPass) {
        this(c,renderPass,renderPass,VK_SAMPLE_COUNT_1_BIT);
    }
    public VulkanMaterials(VulkanContext c,long renderPass,long outputPass,int samples) {
        this.c=c;
        try(MemoryStack s=MemoryStack.stackPush()) {
            LongBuffer p=s.mallocLong(1);
            var bindings=VkDescriptorSetLayoutBinding.calloc(4,s);
            for(int i=0;i<4;i++)bindings.get(i).binding(i).descriptorCount(1).descriptorType(i<3?VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER:VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER)
                .stageFlags(i<3?VK_SHADER_STAGE_FRAGMENT_BIT:VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT);
            check(vkCreateDescriptorSetLayout(c.device,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(bindings),null,p),"material bindings");materialLayout=p.get(0);
            var frameBinding=VkDescriptorSetLayoutBinding.calloc(1,s).binding(0).descriptorCount(1).descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).stageFlags(VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT);
            check(vkCreateDescriptorSetLayout(c.device,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(frameBinding),null,p),"lighting bindings");lightingLayout=p.get(0);
            var sizes=VkDescriptorPoolSize.calloc(2,s);sizes.get(0).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(512*3);sizes.get(1).type(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(513);
            check(vkCreateDescriptorPool(c.device,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().flags(VK_DESCRIPTOR_POOL_CREATE_FREE_DESCRIPTOR_SET_BIT).maxSets(513).pPoolSizes(sizes),null,p),"material pool");pool=p.get(0);
            lighting=new VulkanResources.Buffer(c,192,VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            check(vkAllocateDescriptorSets(c.device,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(lightingLayout)),p),"lighting set");lightingSet=p.get(0);
            vkUpdateDescriptorSets(c.device,VkWriteDescriptorSet.calloc(1,s).sType$Default().dstSet(lightingSet).dstBinding(0).descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1)
                .pBufferInfo(VkDescriptorBufferInfo.calloc(1,s).buffer(lighting.handle).range(192)),null);
            check(vkCreatePipelineLayout(c.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(materialLayout,lightingLayout))
                .pPushConstantRanges(VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT).size(128)),null,p),"material pipeline layout");layout=p.get(0);
            boat=VulkanPipeline.graphics(c,renderPass,layout,shader(false,true),shader(false,false),true,true,false,false,VulkanPipeline.VertexInput.MODEL,false,VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST,samples);
            realistic=VulkanPipeline.graphics(c,renderPass,layout,shader(true,true),shader(true,false),true,true,false,false,VulkanPipeline.VertexInput.MODEL,false,VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST,samples);
            if(samples>1) {
                thumbnailBoat=VulkanPipeline.graphics(c,outputPass,layout,shader(false,true),shader(false,false),true,false,false,VulkanPipeline.VertexInput.MODEL);
                thumbnailRealistic=VulkanPipeline.graphics(c,outputPass,layout,shader(true,true),shader(true,false),true,false,false,VulkanPipeline.VertexInput.MODEL);
            }else{thumbnailBoat=boat;thumbnailRealistic=realistic;}
            var camera=new PerspectiveCamera();camera.far=600;update(camera,new SceneState(),new Matrix4());
        }catch(RuntimeException|Error e){close();throw e;}
    }
    public Surface create(VulkanModel.Material material,VulkanResources.Image diffuse,VulkanResources.Image normal,VulkanResources.Image surface) {
        return create(material,diffuse,normal,surface,new Vector3());
    }
    public Surface create(VulkanModel.Material material,VulkanResources.Image diffuse,VulkanResources.Image normal,VulkanResources.Image surface,Vector3 emissive) {
        boolean pbr=material.id().startsWith("real-");
        if(pbr&&(normal==null||surface==null))throw new IllegalArgumentException("PBR material lacks original maps: "+material.id());
        var parameters=new VulkanResources.Buffer(c,64,VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
        long set=0;
        try(MemoryStack s=MemoryStack.stackPush()) {
            ByteBuffer bytes=s.calloc(64);bytes.putFloat(0,material.red()).putFloat(4,material.green()).putFloat(8,material.blue()).putFloat(12,material.alpha());
            bytes.putFloat(16,material.specular().x).putFloat(20,material.specular().y).putFloat(24,material.specular().z).putFloat(28,1).putFloat(32,material.shininess());
            bytes.putFloat(48,emissive.x).putFloat(52,emissive.y).putFloat(56,emissive.z);parameters.write(bytes);
            LongBuffer p=s.mallocLong(1);check(vkAllocateDescriptorSets(c.device,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(materialLayout)),p),"material set");set=p.get(0);
            var writes=VkWriteDescriptorSet.calloc(4,s);var images=new VulkanResources.Image[]{diffuse,normal==null?diffuse:normal,surface==null?diffuse:surface};
            for(int i=0;i<3;i++)writes.get(i).sType$Default().dstSet(set).dstBinding(i).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1)
                .pImageInfo(VkDescriptorImageInfo.calloc(1,s).imageView(images[i].view).sampler(images[i].sampler).imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL));
            writes.get(3).sType$Default().dstSet(set).dstBinding(3).descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1).pBufferInfo(VkDescriptorBufferInfo.calloc(1,s).buffer(parameters.handle).range(64));
            vkUpdateDescriptorSets(c.device,writes,null);var result=new Surface(set,pbr,parameters,List.of(images));surfaces.add(result);return result;
        }catch(RuntimeException|Error e){if(set!=0)vkFreeDescriptorSets(c.device,pool,set);parameters.close();throw e;}
    }
    /** Frame is retired; update every material alias before the old sampler is destroyed. */
    void refreshSampler(VulkanResources.Image image) {
        try(MemoryStack s=MemoryStack.stackPush()) {
            for(var surface:surfaces)for(int i=0;i<3;i++)if(surface.images.get(i)==image)
                vkUpdateDescriptorSets(c.device,VkWriteDescriptorSet.calloc(1,s).sType$Default().dstSet(surface.set).dstBinding(i).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1)
                    .pImageInfo(VkDescriptorImageInfo.calloc(1,s).imageView(image.view).sampler(image.sampler).imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL)),null);
        }
    }
    /** Caller has waited for its reusable frame fence. */
    public void update(PerspectiveCamera camera,SceneState state,Matrix4 hull) {
        environment.update(camera,state);
        try(MemoryStack s=MemoryStack.stackPush()) {
            ByteBuffer bytes=s.calloc(192);
            bytes.putFloat(0,camera.position.x).putFloat(4,camera.position.y).putFloat(8,camera.position.z).putFloat(12,environment.fogDensity);
            for(int i=0;i<6;i++)color(bytes,16+i*16,environment.ambient);
            color(bytes,112,environment.sunlight);bytes.putFloat(128,-environment.sunDirection.x).putFloat(132,-environment.sunDirection.y).putFloat(136,-environment.sunDirection.z);
            bytes.putFloat(144,environment.porchIntensity).putFloat(148,.65f*environment.porchIntensity).putFloat(152,.28f*environment.porchIntensity);
            Vector3 porch=new Vector3(0,3.65f,2.9f).mul(hull);
            bytes.putFloat(160,porch.x).putFloat(164,porch.y).putFloat(168,porch.z);color(bytes,176,environment.fog);lighting.write(bytes);
        }
    }
    private static void color(ByteBuffer bytes,int offset,Color color){bytes.putFloat(offset,color.r).putFloat(offset+4,color.g).putFloat(offset+8,color.b).putFloat(offset+12,color.a);}
    /** Tool thumbnail lighting; the next world update restores scene lighting. */
    public void thumbnailLighting() {
        try(MemoryStack s=MemoryStack.stackPush()) {
            ByteBuffer bytes=s.calloc(192);bytes.putFloat(8,6);
            for(int i=0;i<6;i++)color(bytes,16+i*16,new Color(.8f,.8f,.8f,1));
            color(bytes,112,new Color(.9f,.85f,.75f,1));Vector3 direction=new Vector3(-1,-1,-2).nor();
            bytes.putFloat(128,direction.x).putFloat(132,direction.y).putFloat(136,direction.z);lighting.write(bytes);
        }
    }
    public void bind(VkCommandBuffer command,Surface surface) {
        try(MemoryStack s=MemoryStack.stackPush()){vkCmdBindDescriptorSets(command,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(surface.set,lightingSet),null);}
    }
    public void release(Surface surface) {
        if(!surfaces.remove(surface))throw new IllegalArgumentException("Unknown/released material");
        check(vkFreeDescriptorSets(c.device,pool,surface.set),"free material set");surface.parameters.close();
    }
    private static final String HEADER="""
        #version 450
        #define normalFlag
        #define lightingFlag
        #define ambientCubemapFlag
        #define diffuseTextureFlag
        #define diffuseColorFlag
        #define specularColorFlag
        #define shininessFlag
        #define emissiveColorFlag
        #define fogFlag
        #define numDirectionalLights 1
        #define numPointLights 1
        #define u_worldTrans pc.model
        #define u_normalMatrix transpose(inverse(mat3(pc.model)))
        #define u_diffuseUVTransform vec4(0,0,1,1)
        layout(push_constant) uniform Draw { mat4 mvp; mat4 model; } pc;
        struct DirectionalLight { vec3 color; vec3 direction; };
        struct PointLight { vec3 color; vec3 position; };
        layout(std140,set=1,binding=0) uniform Lighting {
            vec4 u_cameraPosition;
            vec3 u_ambientCubemap[6];
            DirectionalLight u_dirLights[1];
            PointLight u_pointLights[1];
            vec4 u_fogColor;
        };
        layout(std140,set=0,binding=3) uniform Material { vec4 u_diffuseColor; vec4 u_specularColor; float u_shininess; vec4 u_emissiveColor; };
        """;
    static String shader(boolean pbr,boolean vertex) {
        String path=pbr?"shaders/asset."+(vertex?"vert":"frag"):"com/badlogic/gdx/graphics/g3d/shaders/default."+(vertex?"vertex":"fragment")+".glsl";
        String source=VulkanModel.resource(path).readString().replaceAll("(?m)^\\s*uniform [^;]+;", "")
            .replaceAll("(?s)struct (DirectionalLight|PointLight)\\s*\\{.*?\\};", "")
            .replace("attribute vec3 a_position;","layout(location=0) in vec3 a_position;")
            .replace("attribute vec3 a_normal;","layout(location=1) in vec3 a_normal;")
            .replace("attribute vec2 a_texCoord0;","layout(location=2) in vec2 a_texCoord0;");
        String[] names={"v_position","v_normal","v_uv","v_diffuseUV","v_lightDiffuse","v_lightSpecular","v_fog","v_color","v_emissiveUV","v_shadowMapUv","v_ambientLight","v_opacity","v_alphaTest","v_specularUV"};
        Matcher matcher=Pattern.compile("varying (?:MED )?(vec[234]|float) (\\w+);").matcher(source);StringBuilder result=new StringBuilder();
        while(matcher.find()) {
            int location=Arrays.asList(names).indexOf(matcher.group(2));if(location<0)throw new IllegalArgumentException("Unknown asset varying "+matcher.group(2));
            matcher.appendReplacement(result,"layout(location="+location+") "+(vertex?"out":"in")+" "+matcher.group(1)+" "+matcher.group(2)+";");
        }
        matcher.appendTail(result);source=result.toString();
        if(vertex)source=source.replaceAll("gl_Position\\s*=\\s*u_projViewTrans\\s*\\*\\s*(?:pos|world);",
            "gl_Position=pc.mvp*vec4(a_position,1);gl_Position.y=-gl_Position.y;gl_Position.z=(gl_Position.z+gl_Position.w)*.5;");
        else source="layout(set=0,binding=0) uniform sampler2D u_diffuseTexture;\nlayout(set=0,binding=1) uniform sampler2D u_normalTexture;\nlayout(set=0,binding=2) uniform sampler2D u_specularTexture;\nlayout(location=0) out vec4 outputColor;\n"+
            source.replace("gl_FragColor","outputColor").replace("texture2D(","texture(").replace("dFdy(","-dFdy(");
        return HEADER+source;
    }
    @Override public void close() {
        for(var surface:surfaces)surface.parameters.close();surfaces.clear();
        if(thumbnailBoat!=0&&thumbnailBoat!=boat)vkDestroyPipeline(c.device,thumbnailBoat,null);thumbnailBoat=0;
        if(thumbnailRealistic!=0&&thumbnailRealistic!=realistic)vkDestroyPipeline(c.device,thumbnailRealistic,null);thumbnailRealistic=0;
        if(boat!=0){vkDestroyPipeline(c.device,boat,null);boat=0;}if(realistic!=0){vkDestroyPipeline(c.device,realistic,null);realistic=0;}
        if(layout!=0){vkDestroyPipelineLayout(c.device,layout,null);layout=0;}if(pool!=0){vkDestroyDescriptorPool(c.device,pool,null);pool=0;}
        if(materialLayout!=0){vkDestroyDescriptorSetLayout(c.device,materialLayout,null);materialLayout=0;}if(lightingLayout!=0){vkDestroyDescriptorSetLayout(c.device,lightingLayout,null);lightingLayout=0;}
        if(lighting!=null){lighting.close();lighting=null;}
    }
}
