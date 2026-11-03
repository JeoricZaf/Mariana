package com.fifthtide.render.vulkan;

import java.nio.*;
import java.util.HashSet;
import java.util.Set;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.util.shaderc.Shaderc.*;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Shared descriptor contract and position/normal/UV graphics pipelines for scene and HUD draws. */
public final class VulkanPipeline implements AutoCloseable {
    private final VulkanContext c;
    public long descriptorLayout,descriptorPool,layout,world,hud,thumbnailWorld;
    private final Set<Long> descriptors=new HashSet<>();
    public static final int PUSH_BYTES=128;
    public enum VertexInput { NONE, POSITION, POSITION_NORMAL, POSITION_COLOR, FLUID, MODEL, MESH, MOTION, RIBBON }
    public VulkanPipeline(VulkanContext c,long renderPass,int maxTextures) {
        this(c,renderPass,renderPass,maxTextures,VK_SAMPLE_COUNT_1_BIT);
    }
    public VulkanPipeline(VulkanContext c,long worldPass,long outputPass,int maxTextures,int samples) {
        this.c=c;
        try(MemoryStack s=MemoryStack.stackPush()) {
            var binding=VkDescriptorSetLayoutBinding.calloc(1,s).binding(0).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1).stageFlags(VK_SHADER_STAGE_FRAGMENT_BIT);
            var info=VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(binding);LongBuffer p=s.mallocLong(1);
            check(vkCreateDescriptorSetLayout(c.device,info,null,p),"descriptor layout");descriptorLayout=p.get(0);
            var size=VkDescriptorPoolSize.calloc(1,s).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(maxTextures);
            check(vkCreateDescriptorPool(c.device,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().flags(VK_DESCRIPTOR_POOL_CREATE_FREE_DESCRIPTOR_SET_BIT).maxSets(maxTextures).pPoolSizes(size),null,p),"descriptor pool");descriptorPool=p.get(0);
            var push=VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT).offset(0).size(PUSH_BYTES);
            check(vkCreatePipelineLayout(c.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(descriptorLayout)).pPushConstantRanges(push),null,p),"pipeline layout");layout=p.get(0);
            world=graphics(c,worldPass,layout,VERTEX,FRAGMENT,true,true,false,false,VertexInput.MESH,false,VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST,samples);
            thumbnailWorld=samples==1?world:create(outputPass,true);
            hud=create(outputPass,false);
        }catch(RuntimeException|Error e){close();throw e;}
    }
    public long descriptor(VulkanResources.Image image) {
        try(MemoryStack s=MemoryStack.stackPush()) {LongBuffer p=s.mallocLong(1);
            var alloc=VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(descriptorPool).pSetLayouts(s.longs(descriptorLayout));
            check(vkAllocateDescriptorSets(c.device,alloc,p),"allocate texture descriptor");long set=p.get(0);
            updateDescriptor(set,image);descriptors.add(set);return set;
        }
    }
    void updateDescriptor(long set,VulkanResources.Image image) {
        try(MemoryStack s=MemoryStack.stackPush()) {
            var imageInfo=VkDescriptorImageInfo.calloc(1,s).sampler(image.sampler).imageView(image.view).imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL);
            vkUpdateDescriptorSets(c.device,VkWriteDescriptorSet.calloc(1,s).sType$Default().dstSet(set).dstBinding(0).descriptorCount(1).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).pImageInfo(imageInfo),null);
        }
    }
    void releaseDescriptor(long descriptor) {
        if(!descriptors.contains(descriptor))throw new IllegalArgumentException("Unknown/already freed Vulkan texture descriptor: "+descriptor);
        check(vkFreeDescriptorSets(c.device,descriptorPool,descriptor),"free texture descriptor");descriptors.remove(descriptor);
    }
    public int liveDescriptors(){return descriptors.size();}
    public static long compileModule(VulkanContext c,String source,int kind,String name) {
        long compiler=shaderc_compiler_initialize();if(compiler==0)throw new IllegalStateException("shaderc compiler unavailable");
        long options=shaderc_compile_options_initialize(),result=0;
        try {if(options==0)throw new IllegalStateException("shaderc options unavailable");
            shaderc_compile_options_set_target_env(options,shaderc_target_env_vulkan,shaderc_env_version_vulkan_1_0);
            result=shaderc_compile_into_spv(compiler,source,kind,name,"main",options);
            if(result==0||shaderc_result_get_compilation_status(result)!=shaderc_compilation_status_success)
                throw new IllegalArgumentException("Vulkan shader compilation failed: "+name+": "+(result==0?"no result":shaderc_result_get_error_message(result)));
            try(MemoryStack s=MemoryStack.stackPush()){var info=VkShaderModuleCreateInfo.calloc(s).sType$Default().pCode(shaderc_result_get_bytes(result));LongBuffer p=s.mallocLong(1);
                check(vkCreateShaderModule(c.device,info,null,p),"shader module "+name);return p.get(0);}
        }finally{if(result!=0)shaderc_result_release(result);if(options!=0)shaderc_compile_options_release(options);shaderc_compiler_release(compiler);}
    }
    private long create(long renderPass,boolean depth) {
        return graphics(c,renderPass,layout,VERTEX,FRAGMENT,depth,false);
    }
    public static long graphics(VulkanContext c,long renderPass,long layout,String vertex,String fragment,boolean depth,boolean additive) {
        return graphics(c,renderPass,layout,vertex,fragment,depth,additive,false);
    }
    public static long graphics(VulkanContext c,long renderPass,long layout,String vertex,String fragment,boolean depth,boolean additive,boolean depthClamp) {
        return graphics(c,renderPass,layout,vertex,fragment,depth,additive,depthClamp,VertexInput.MESH);
    }
    static VkPipelineVertexInputStateCreateInfo vertexInput(MemoryStack s,VertexInput vertices) {
        var input=VkPipelineVertexInputStateCreateInfo.calloc(s).sType$Default();
        if(vertices==VertexInput.NONE)return input;
        if(vertices==VertexInput.MOTION) {
            var bindings=VkVertexInputBindingDescription.calloc(2,s);
            for(int i=0;i<2;i++)bindings.get(i).binding(i).stride(48).inputRate(VK_VERTEX_INPUT_RATE_VERTEX);
            var attributes=VkVertexInputAttributeDescription.calloc(2,s);
            attributes.get(0).location(0).binding(0).format(VK_FORMAT_R32G32B32_SFLOAT).offset(0);
            attributes.get(1).location(4).binding(1).format(VK_FORMAT_R32G32B32_SFLOAT).offset(0);
            return input.pVertexBindingDescriptions(bindings).pVertexAttributeDescriptions(attributes);
        }
        var binding=VkVertexInputBindingDescription.calloc(1,s).binding(0).stride(48).inputRate(VK_VERTEX_INPUT_RATE_VERTEX);
        var attrs=VkVertexInputAttributeDescription.calloc(vertices==VertexInput.POSITION?1:vertices==VertexInput.POSITION_COLOR||vertices==VertexInput.POSITION_NORMAL?2:vertices==VertexInput.MODEL||vertices==VertexInput.FLUID||vertices==VertexInput.RIBBON?3:4,s);
        attrs.get(0).location(0).binding(0).format(VK_FORMAT_R32G32B32_SFLOAT).offset(0);
        if(vertices==VertexInput.POSITION_NORMAL)attrs.get(1).location(1).binding(0).format(VK_FORMAT_R32G32B32_SFLOAT).offset(12);
        if(vertices==VertexInput.POSITION_COLOR)attrs.get(1).location(3).binding(0).format(VK_FORMAT_R32G32B32A32_SFLOAT).offset(32);
        if(vertices==VertexInput.RIBBON){attrs.get(1).location(1).binding(0).format(VK_FORMAT_R32G32B32_SFLOAT).offset(12);attrs.get(2).location(3).binding(0).format(VK_FORMAT_R32G32B32A32_SFLOAT).offset(32);}
        if(vertices==VertexInput.FLUID) {
            attrs.get(1).location(2).binding(0).format(VK_FORMAT_R32G32_SFLOAT).offset(24);
            attrs.get(2).location(3).binding(0).format(VK_FORMAT_R32G32B32A32_SFLOAT).offset(32);
        }
        if(vertices==VertexInput.MESH||vertices==VertexInput.MODEL) {
            attrs.get(1).location(1).binding(0).format(VK_FORMAT_R32G32B32_SFLOAT).offset(12);
            attrs.get(2).location(2).binding(0).format(VK_FORMAT_R32G32_SFLOAT).offset(24);
            if(vertices==VertexInput.MESH)attrs.get(3).location(3).binding(0).format(VK_FORMAT_R32G32B32A32_SFLOAT).offset(32);
        }
        return input.pVertexBindingDescriptions(binding).pVertexAttributeDescriptions(attrs);
    }
    public static long graphics(VulkanContext c,long renderPass,long layout,String vertex,String fragment,boolean depth,boolean additive,boolean depthClamp,VertexInput vertices) {
        return graphics(c,renderPass,layout,vertex,fragment,depth,depth,additive,depthClamp,vertices);
    }
    /** Transparent world effects test scene depth without replacing it. */
    public static long graphics(VulkanContext c,long renderPass,long layout,String vertex,String fragment,boolean depth,boolean depthWrite,boolean additive,boolean depthClamp,VertexInput vertices) {
        return graphics(c,renderPass,layout,vertex,fragment,depth,depthWrite,additive,depthClamp,vertices,!depthWrite);
    }
    public static long graphics(VulkanContext c,long renderPass,long layout,String vertex,String fragment,boolean depth,boolean depthWrite,boolean additive,boolean depthClamp,VertexInput vertices,boolean blending) {
        return graphics(c,renderPass,layout,vertex,fragment,depth,depthWrite,additive,depthClamp,vertices,blending,VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST);
    }
    public static long graphics(VulkanContext c,long renderPass,long layout,String vertex,String fragment,boolean depth,boolean depthWrite,boolean additive,boolean depthClamp,VertexInput vertices,boolean blending,int topology) {
        return graphics(c,renderPass,layout,vertex,fragment,depth,depthWrite,additive,depthClamp,vertices,blending,topology,VK_SAMPLE_COUNT_1_BIT);
    }
    public static long graphics(VulkanContext c,long renderPass,long layout,String vertex,String fragment,boolean depth,boolean depthWrite,boolean additive,boolean depthClamp,VertexInput vertices,boolean blending,int topology,int sampleCount) {
        long vert=0,frag=0;
        try(MemoryStack s=MemoryStack.stackPush()) {
            vert=compileModule(c,vertex,shaderc_glsl_vertex_shader,"mesh.vert");frag=compileModule(c,fragment,shaderc_glsl_fragment_shader,"mesh.frag");
            var stages=VkPipelineShaderStageCreateInfo.calloc(2,s);
            stages.get(0).sType$Default().stage(VK_SHADER_STAGE_VERTEX_BIT).module(vert).pName(s.UTF8("main"));
            stages.get(1).sType$Default().stage(VK_SHADER_STAGE_FRAGMENT_BIT).module(frag).pName(s.UTF8("main"));
            var input=vertexInput(s,vertices);
            var assembly=VkPipelineInputAssemblyStateCreateInfo.calloc(s).sType$Default().topology(topology);
            var viewport=VkPipelineViewportStateCreateInfo.calloc(s).sType$Default().viewportCount(1).scissorCount(1);
            var raster=VkPipelineRasterizationStateCreateInfo.calloc(s).sType$Default().polygonMode(VK_POLYGON_MODE_FILL).cullMode(VK_CULL_MODE_NONE).frontFace(VK_FRONT_FACE_CLOCKWISE).lineWidth(1).depthClampEnable(depthClamp);
            var samples=VkPipelineMultisampleStateCreateInfo.calloc(s).sType$Default().rasterizationSamples(sampleCount);
            var ds=VkPipelineDepthStencilStateCreateInfo.calloc(s).sType$Default().depthTestEnable(depth).depthWriteEnable(depthWrite).depthCompareOp(VK_COMPARE_OP_LESS_OR_EQUAL);
            var blend=VkPipelineColorBlendAttachmentState.calloc(1,s).colorWriteMask(15).blendEnable(blending)
                .srcColorBlendFactor(additive?VK_BLEND_FACTOR_ONE:VK_BLEND_FACTOR_SRC_ALPHA).dstColorBlendFactor(additive?VK_BLEND_FACTOR_ONE:VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA).colorBlendOp(VK_BLEND_OP_ADD)
                .srcAlphaBlendFactor(VK_BLEND_FACTOR_ONE).dstAlphaBlendFactor(VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA).alphaBlendOp(VK_BLEND_OP_ADD);
            var cb=VkPipelineColorBlendStateCreateInfo.calloc(s).sType$Default().pAttachments(blend);
            var dynamic=VkPipelineDynamicStateCreateInfo.calloc(s).sType$Default().pDynamicStates(s.ints(VK_DYNAMIC_STATE_VIEWPORT,VK_DYNAMIC_STATE_SCISSOR));
            var info=VkGraphicsPipelineCreateInfo.calloc(1,s).sType$Default().pStages(stages).pVertexInputState(input).pInputAssemblyState(assembly).pViewportState(viewport)
                .pRasterizationState(raster).pMultisampleState(samples).pDepthStencilState(ds).pColorBlendState(cb).pDynamicState(dynamic).layout(layout).renderPass(renderPass).subpass(0).basePipelineIndex(-1);
            LongBuffer p=s.mallocLong(1);check(vkCreateGraphicsPipelines(c.device,VK_NULL_HANDLE,info,null,p),"create "+(depth?"world":"HUD")+" pipeline");return p.get(0);
        }finally{if(frag!=0)vkDestroyShaderModule(c.device,frag,null);if(vert!=0)vkDestroyShaderModule(c.device,vert,null);}
    }
    @Override public void close(){if(thumbnailWorld!=0&&thumbnailWorld!=world)vkDestroyPipeline(c.device,thumbnailWorld,null);thumbnailWorld=0;
        if(world!=0){vkDestroyPipeline(c.device,world,null);world=0;}if(hud!=0){vkDestroyPipeline(c.device,hud,null);hud=0;}
        if(layout!=0){vkDestroyPipelineLayout(c.device,layout,null);layout=0;}if(descriptorPool!=0){vkDestroyDescriptorPool(c.device,descriptorPool,null);descriptorPool=0;}
        if(descriptorLayout!=0){vkDestroyDescriptorSetLayout(c.device,descriptorLayout,null);descriptorLayout=0;}descriptors.clear();}
    private static final String PUSH="""
        layout(push_constant) uniform Draw { mat4 mvp; vec4 nx; vec4 ny; vec4 nz; vec4 tint; } pc;
        """;
    private static final String VERTEX="#version 450\n"+PUSH+"""
        layout(location=0) in vec3 position;
        layout(location=1) in vec3 normal;
        layout(location=2) in vec2 uv;
        layout(location=3) in vec4 tint;
        layout(location=2) out vec4 vertexTint;
        layout(location=0) out vec2 texcoord;
        layout(location=1) out vec3 worldNormal;
        void main() {
            gl_Position=pc.mvp*vec4(position,1.0);
            // LibGDX camera uses GL clip depth and Y up; Vulkan is 0..1 and Y down.
            gl_Position.y=-gl_Position.y;
            gl_Position.z=(gl_Position.z+gl_Position.w)*0.5;
            texcoord=uv;
            vertexTint=tint;
            worldNormal=mat3(pc.nx.xyz,pc.ny.xyz,pc.nz.xyz)*normal;
        }
        """;
    private static final String FRAGMENT="#version 450\n"+PUSH+"""
        layout(set=0,binding=0) uniform sampler2D albedo;
        layout(location=0) in vec2 texcoord;
        layout(location=1) in vec3 worldNormal;
        layout(location=2) in vec4 vertexTint;
        layout(location=0) out vec4 color;
        void main() {
            vec4 base=texture(albedo,texcoord)*pc.tint*vertexTint;
            float diffuse=0.38+0.62*max(dot(normalize(worldNormal),normalize(vec3(-0.5,1.0,0.4))),0.0);
            color=vec4(base.rgb*mix(1.0,diffuse,pc.nx.w),base.a);
        }
        """;
}
