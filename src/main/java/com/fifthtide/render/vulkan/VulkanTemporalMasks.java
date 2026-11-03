package com.fifthtide.render.vulkan;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_compute_shader;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** GPU color-difference heuristic plus explicit ribbon material opacity. Compare opaque+sky before
 * water/effects with final post-effect world color. HUD is later; held-tool coverage is excluded.
 * R32 intermediates avoid an extended-storage-format requirement; SDK-facing format selection
 * remains part of FSR integration. No CPU color readback or temporal history advancement.
 */
final class VulkanTemporalMasks implements AutoCloseable {
    private final VulkanContext c;
    private final VulkanResources.Image color,foreground;
    private VulkanResources.Image opaque;
    VulkanResources.Image reactive,composition,coverage;
    private long sampler,descriptors,pool,set,layout,pipeline,coveragePass,coverageFramebuffer;
    private boolean initialized,opaqueInitialized;
    VulkanTemporalMasks(VulkanContext c,VulkanResources.Image color,VulkanResources.Image foreground) {
        this.c=c;this.color=color;this.foreground=foreground;
        try(MemoryStack s=MemoryStack.stackPush()) {
            opaque=new VulkanResources.Image(c,color.width,color.height,color.format,VK_IMAGE_USAGE_TRANSFER_DST_BIT|VK_IMAGE_USAGE_SAMPLED_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
            int usage=VK_IMAGE_USAGE_STORAGE_BIT|VK_IMAGE_USAGE_SAMPLED_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT;
            reactive=new VulkanResources.Image(c,color.width,color.height,VK_FORMAT_R32_SFLOAT,usage,VK_IMAGE_ASPECT_COLOR_BIT);
            composition=new VulkanResources.Image(c,color.width,color.height,VK_FORMAT_R32_SFLOAT,usage,VK_IMAGE_ASPECT_COLOR_BIT);
            coverage=new VulkanResources.Image(c,color.width,color.height,VK_FORMAT_R32G32_SFLOAT,VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT|VK_IMAGE_USAGE_SAMPLED_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
            var p=s.mallocLong(1);
            // Compatible with the single-sample RG32 motion pass; only clear/store behavior differs.
            var attachment=VkAttachmentDescription.calloc(1,s).format(coverage.format).samples(VK_SAMPLE_COUNT_1_BIT).loadOp(VK_ATTACHMENT_LOAD_OP_CLEAR).storeOp(VK_ATTACHMENT_STORE_OP_STORE).stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE).stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE).initialLayout(VK_IMAGE_LAYOUT_UNDEFINED).finalLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL);
            var reference=VkAttachmentReference.calloc(1,s).attachment(0).layout(VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL);
            var subpass=VkSubpassDescription.calloc(1,s).pipelineBindPoint(VK_PIPELINE_BIND_POINT_GRAPHICS).colorAttachmentCount(1).pColorAttachments(reference);
            var dependencies=VkSubpassDependency.calloc(2,s);
            dependencies.get(0).srcSubpass(VK_SUBPASS_EXTERNAL).dstSubpass(0).srcStageMask(VK_PIPELINE_STAGE_ALL_COMMANDS_BIT).srcAccessMask(VK_ACCESS_MEMORY_READ_BIT|VK_ACCESS_MEMORY_WRITE_BIT).dstStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT).dstAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT);
            dependencies.get(1).srcSubpass(0).dstSubpass(VK_SUBPASS_EXTERNAL).srcStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT).srcAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT).dstStageMask(VK_PIPELINE_STAGE_ALL_COMMANDS_BIT).dstAccessMask(VK_ACCESS_SHADER_READ_BIT);
            check(vkCreateRenderPass(c.device,VkRenderPassCreateInfo.calloc(s).sType$Default().pAttachments(attachment).pSubpasses(subpass).pDependencies(dependencies),null,p),"material coverage pass");coveragePass=p.get(0);
            check(vkCreateFramebuffer(c.device,VkFramebufferCreateInfo.calloc(s).sType$Default().renderPass(coveragePass).pAttachments(s.longs(coverage.view)).width(color.width).height(color.height).layers(1),null,p),"material coverage framebuffer");coverageFramebuffer=p.get(0);
            check(vkCreateSampler(c.device,VkSamplerCreateInfo.calloc(s).sType$Default().minFilter(VK_FILTER_NEAREST).magFilter(VK_FILTER_NEAREST).addressModeU(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeV(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeW(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).maxAnisotropy(1),null,p),"mask sampler");sampler=p.get(0);
            var bindings=VkDescriptorSetLayoutBinding.calloc(6,s);
            for(int i=0;i<6;i++)bindings.get(i).binding(i).descriptorCount(1).descriptorType(i<3||i==5?VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER:VK_DESCRIPTOR_TYPE_STORAGE_IMAGE).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT);
            check(vkCreateDescriptorSetLayout(c.device,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(bindings),null,p),"mask descriptors");descriptors=p.get(0);
            var sizes=VkDescriptorPoolSize.calloc(2,s);sizes.get(0).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(4);sizes.get(1).type(VK_DESCRIPTOR_TYPE_STORAGE_IMAGE).descriptorCount(2);
            check(vkCreateDescriptorPool(c.device,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(1).pPoolSizes(sizes),null,p),"mask pool");pool=p.get(0);
            check(vkAllocateDescriptorSets(c.device,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(descriptors)),p),"mask set");set=p.get(0);
            var images=new VulkanResources.Image[]{opaque,color,foreground,reactive,composition,coverage};var writes=VkWriteDescriptorSet.calloc(6,s);
            for(int i=0;i<6;i++){boolean sampled=i<3||i==5;writes.get(i).sType$Default().dstSet(set).dstBinding(i).descriptorCount(1).descriptorType(bindings.get(i).descriptorType()).pImageInfo(VkDescriptorImageInfo.calloc(1,s).imageView(images[i].view).sampler(sampled?sampler:0).imageLayout(sampled?VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL:VK_IMAGE_LAYOUT_GENERAL));}
            vkUpdateDescriptorSets(c.device,writes,null);
            check(vkCreatePipelineLayout(c.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(descriptors)).pPushConstantRanges(VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT).size(4)),null,p),"mask layout");layout=p.get(0);
            long module=VulkanPipeline.compileModule(c,SOURCE,shaderc_glsl_compute_shader,"temporal-masks.comp");
            try{var info=VkComputePipelineCreateInfo.calloc(1,s).sType$Default().layout(layout);info.stage().sType$Default().stage(VK_SHADER_STAGE_COMPUTE_BIT).module(module).pName(s.UTF8("main"));check(vkCreateComputePipelines(c.device,0,info,null,p),"mask pipeline");pipeline=p.get(0);}finally{vkDestroyShaderModule(c.device,module,null);}
        }catch(RuntimeException|Error e){close();throw e;}
    }
    void captureOpaque(VkCommandBuffer cmd) {
        VulkanResources.transition(cmd,opaque.handle,opaqueInitialized?VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL:VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,opaqueInitialized?VK_ACCESS_SHADER_READ_BIT:0,VK_ACCESS_TRANSFER_WRITE_BIT,opaqueInitialized?VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT:VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
        try(MemoryStack s=MemoryStack.stackPush()) {
            var copy=VkImageCopy.calloc(1,s);copy.srcSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);copy.dstSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);copy.extent().set(color.width,color.height,1);
            vkCmdCopyImage(cmd,color.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,opaque.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,copy);
        }
        VulkanResources.transition(cmd,opaque.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_WRITE_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);opaqueInitialized=true;
    }
    void record(VkCommandBuffer cmd,boolean hasForeground,VulkanRenderer.WorldPass world) {
        try(MemoryStack s=MemoryStack.stackPush()) {
            var begin=VkRenderPassBeginInfo.calloc(s).sType$Default().renderPass(coveragePass).framebuffer(coverageFramebuffer).pClearValues(VkClearValue.calloc(1,s));begin.renderArea().extent().set(color.width,color.height);
            vkCmdBeginRenderPass(cmd,begin,VK_SUBPASS_CONTENTS_INLINE);
            vkCmdSetViewport(cmd,0,VkViewport.calloc(1,s).width(color.width).height(color.height).minDepth(0).maxDepth(1));var scissor=VkRect2D.calloc(1,s);scissor.extent().set(color.width,color.height);vkCmdSetScissor(cmd,0,scissor);
            if(world!=null&&world.temporalFrame()!=null&&world.objectFrame()!=null)world.materialMasks(cmd);
            vkCmdEndRenderPass(cmd);
        }
        VulkanResources.transition(cmd,foreground.handle,VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_MEMORY_READ_BIT|VK_ACCESS_MEMORY_WRITE_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
        for(var image:new VulkanResources.Image[]{reactive,composition})VulkanResources.transition(cmd,image.handle,initialized?VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL:VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_GENERAL,initialized?VK_ACCESS_MEMORY_READ_BIT:0,VK_ACCESS_SHADER_WRITE_BIT,initialized?VK_PIPELINE_STAGE_ALL_COMMANDS_BIT:VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
        try(MemoryStack s=MemoryStack.stackPush()) {
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,pipeline);vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,layout,0,s.longs(set),null);vkCmdPushConstants(cmd,layout,VK_SHADER_STAGE_COMPUTE_BIT,0,s.ints(hasForeground?1:0));vkCmdDispatch(cmd,(color.width+7)/8,(color.height+7)/8,1);
        }
        for(var image:new VulkanResources.Image[]{reactive,composition})VulkanResources.transition(cmd,image.handle,VK_IMAGE_LAYOUT_GENERAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_SHADER_WRITE_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
        VulkanResources.transition(cmd,foreground.handle,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL,VK_ACCESS_SHADER_READ_BIT,VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_READ_BIT|VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT|VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);initialized=true;
    }
    public void close(){if(coverageFramebuffer!=0)vkDestroyFramebuffer(c.device,coverageFramebuffer,null);if(coveragePass!=0)vkDestroyRenderPass(c.device,coveragePass,null);if(pipeline!=0)vkDestroyPipeline(c.device,pipeline,null);if(layout!=0)vkDestroyPipelineLayout(c.device,layout,null);if(pool!=0)vkDestroyDescriptorPool(c.device,pool,null);if(descriptors!=0)vkDestroyDescriptorSetLayout(c.device,descriptors,null);if(sampler!=0)vkDestroySampler(c.device,sampler,null);if(opaque!=null)opaque.close();if(reactive!=null)reactive.close();if(composition!=null)composition.close();if(coverage!=null)coverage.close();}
    private static final String SOURCE="""
        #version 450
        layout(local_size_x=8,local_size_y=8) in;
        layout(set=0,binding=0) uniform sampler2D opaqueColor;
        layout(set=0,binding=1) uniform sampler2D finalColor;
        layout(set=0,binding=2) uniform sampler2D foregroundDepth;
        layout(r32f,set=0,binding=3) writeonly uniform image2D reactive;
        layout(r32f,set=0,binding=4) writeonly uniform image2D composition;
        layout(set=0,binding=5) uniform sampler2D materialCoverage;
        layout(push_constant) uniform Frame {int foreground;} frame;
        float maximum(vec3 value){return max(value.x,max(value.y,value.z));}
        void main(){ivec2 p=ivec2(gl_GlobalInvocationID.xy);if(any(greaterThanEqual(p,imageSize(reactive))))return;
            vec3 base=texelFetch(opaqueColor,p,0).rgb,final=texelFetch(finalColor,p,0).rgb;
            float difference=maximum(abs(final-base));
            float r=min(.9,difference),t=clamp(difference/max(.04,maximum(max(base,final))),0,1);
            vec2 material=texelFetch(materialCoverage,p,0).rg;r=max(r,min(.9,material.r));t=max(t,material.g);
            if(frame.foreground!=0&&texelFetch(foregroundDepth,p,0).r<1){r=0;t=0;}
            imageStore(reactive,p,vec4(r));imageStore(composition,p,vec4(t));}
        """;
}
