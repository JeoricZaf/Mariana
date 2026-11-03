package com.fifthtide.render.vulkan;

import java.nio.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_compute_shader;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Composes the final world and independently cleared held-tool depth without a CPU round trip.
 * Foreground coverage overrides world depth; MIN would incorrectly put tools behind the boat.
 * Both input attachments are restored for the next render pass. */
final class VulkanTemporalDepth implements AutoCloseable {
    private final VulkanContext c;
    final VulkanResources.Image image;
    private final VulkanResources.Image world,foreground;
    private long sampler,descriptors,pool,set,layout,pipeline;
    private boolean initialized,foregroundInitialized;
    VulkanTemporalDepth(VulkanContext c,VulkanResources.Image world,VulkanResources.Image foreground) {
        this.c=c;this.world=world;this.foreground=foreground;
        image=new VulkanResources.Image(c,world.width,world.height,VK_FORMAT_R32_SFLOAT,VK_IMAGE_USAGE_STORAGE_BIT|VK_IMAGE_USAGE_SAMPLED_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
        try(MemoryStack s=MemoryStack.stackPush()) {
            LongBuffer p=s.mallocLong(1);
            check(vkCreateSampler(c.device,VkSamplerCreateInfo.calloc(s).sType$Default().minFilter(VK_FILTER_NEAREST).magFilter(VK_FILTER_NEAREST).addressModeU(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeV(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeW(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).maxAnisotropy(1),null,p),"temporal depth sampler");sampler=p.get(0);
            var bindings=VkDescriptorSetLayoutBinding.calloc(3,s);
            for(int i=0;i<3;i++)bindings.get(i).binding(i).descriptorCount(1).descriptorType(i<2?VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER:VK_DESCRIPTOR_TYPE_STORAGE_IMAGE).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT);
            check(vkCreateDescriptorSetLayout(c.device,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(bindings),null,p),"temporal depth descriptors");descriptors=p.get(0);
            var sizes=VkDescriptorPoolSize.calloc(2,s);sizes.get(0).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(2);sizes.get(1).type(VK_DESCRIPTOR_TYPE_STORAGE_IMAGE).descriptorCount(1);
            check(vkCreateDescriptorPool(c.device,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(1).pPoolSizes(sizes),null,p),"temporal depth pool");pool=p.get(0);
            check(vkAllocateDescriptorSets(c.device,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(descriptors)),p),"temporal depth set");set=p.get(0);
            var writes=VkWriteDescriptorSet.calloc(3,s);
            for(int i=0;i<3;i++)writes.get(i).sType$Default().dstSet(set).dstBinding(i).descriptorCount(1).descriptorType(bindings.get(i).descriptorType()).pImageInfo(VkDescriptorImageInfo.calloc(1,s).imageView(i==0?world.view:i==1?foreground.view:image.view).sampler(i<2?sampler:0).imageLayout(i<2?VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL:VK_IMAGE_LAYOUT_GENERAL));
            vkUpdateDescriptorSets(c.device,writes,null);
            check(vkCreatePipelineLayout(c.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(descriptors)).pPushConstantRanges(VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT).size(4)),null,p),"temporal depth layout");layout=p.get(0);
            long module=VulkanPipeline.compileModule(c,SOURCE,shaderc_glsl_compute_shader,"temporal-depth.comp");
            try {
                var info=VkComputePipelineCreateInfo.calloc(1,s).sType$Default().layout(layout);info.stage().sType$Default().stage(VK_SHADER_STAGE_COMPUTE_BIT).module(module).pName(s.UTF8("main"));
                check(vkCreateComputePipelines(c.device,0,info,null,p),"temporal depth pipeline");pipeline=p.get(0);
            }finally{vkDestroyShaderModule(c.device,module,null);}
        }catch(RuntimeException|Error e){close();throw e;}
    }
    void record(VkCommandBuffer command,boolean hasForeground) {
        // Never sample an image in UNDEFINED layout, even for a shader branch that skips its texels.
        if(!hasForeground&&!foregroundInitialized) {
            VulkanResources.transition(command,foreground.handle,VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL,0,VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_READ_BIT,VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
        }
        foregroundInitialized=true;
        depthLayout(command,world,true);depthLayout(command,foreground,true);
        VulkanResources.transition(command,image.handle,initialized?VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL:VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_GENERAL,initialized?VK_ACCESS_SHADER_READ_BIT:0,VK_ACCESS_SHADER_WRITE_BIT,initialized?VK_PIPELINE_STAGE_ALL_COMMANDS_BIT:VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
        try(MemoryStack s=MemoryStack.stackPush()) {
            vkCmdBindPipeline(command,VK_PIPELINE_BIND_POINT_COMPUTE,pipeline);
            vkCmdBindDescriptorSets(command,VK_PIPELINE_BIND_POINT_COMPUTE,layout,0,s.longs(set),null);
            vkCmdPushConstants(command,layout,VK_SHADER_STAGE_COMPUTE_BIT,0,s.ints(hasForeground?1:0));
            vkCmdDispatch(command,(image.width+7)/8,(image.height+7)/8,1);
        }
        VulkanResources.transition(command,image.handle,VK_IMAGE_LAYOUT_GENERAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_SHADER_WRITE_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
        depthLayout(command,world,false);depthLayout(command,foreground,false);initialized=true;
    }
    private static void depthLayout(VkCommandBuffer command,VulkanResources.Image input,boolean read) {
        int writes=VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_READ_BIT|VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT|VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT;
        int stages=VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT|VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT|VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT;
        VulkanResources.transition(command,input.handle,read?VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL:VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,read?VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL:VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL,read?writes:VK_ACCESS_SHADER_READ_BIT,read?VK_ACCESS_SHADER_READ_BIT:writes,read?stages:VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,read?VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT:stages,VK_IMAGE_ASPECT_DEPTH_BIT);
    }
    public void close() {
        if(pipeline!=0){vkDestroyPipeline(c.device,pipeline,null);pipeline=0;}if(layout!=0){vkDestroyPipelineLayout(c.device,layout,null);layout=0;}
        if(pool!=0){vkDestroyDescriptorPool(c.device,pool,null);pool=0;}if(descriptors!=0){vkDestroyDescriptorSetLayout(c.device,descriptors,null);descriptors=0;}
        if(sampler!=0){vkDestroySampler(c.device,sampler,null);sampler=0;}image.close();
    }
    static final String SOURCE="""
        #version 450
        layout(local_size_x=8,local_size_y=8) in;
        layout(set=0,binding=0) uniform sampler2D worldDepth;
        layout(set=0,binding=1) uniform sampler2D foregroundDepth;
        layout(r32f,set=0,binding=2) writeonly uniform image2D finalDepth;
        layout(push_constant) uniform Frame {int foreground;} frame;
        void main(){ivec2 p=ivec2(gl_GlobalInvocationID.xy);if(any(greaterThanEqual(p,imageSize(finalDepth))))return;
            float depth=texelFetch(worldDepth,p,0).r;
            if(frame.foreground!=0){float held=texelFetch(foregroundDepth,p,0).r;if(held<1.0)depth=held;}
            imageStore(finalDepth,p,vec4(depth));}
        """;
}
