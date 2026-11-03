package com.fifthtide.render;

import com.badlogic.gdx.math.Vector3;
import com.fifthtide.render.vulkan.*;
import java.nio.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.system.MemoryUtil.*;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Original two-layer, four-focal-depth refracted photon splats. */
public final class VulkanCaustics implements AutoCloseable {
    private final VulkanContext c;
    public VulkanResources.Image texture;
    private final long[] views=new long[2],framebuffers=new long[2];
    private final VulkanResources.Buffer[] indices=new VulkanResources.Buffer[2];
    private final int[] grids,counts=new int[2];
    private long renderPass,descriptorLayout,pool,set,layout,pipeline;
    private boolean initialized,closed;
    public VulkanCaustics(VulkanContext c,VulkanResources.Image derivatives,int fine,int broad) {
        this.c=c;grids=new int[]{fine,broad};
        try(MemoryStack s=MemoryStack.stackPush()) {
            texture=VulkanResources.sampledImage(c,512,512,VK_FORMAT_R16G16B16A16_SFLOAT,VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT|VK_IMAGE_USAGE_TRANSFER_DST_BIT,2,10,true);
            var attachment=VkAttachmentDescription.calloc(1,s).format(texture.format).samples(VK_SAMPLE_COUNT_1_BIT).loadOp(VK_ATTACHMENT_LOAD_OP_CLEAR).storeOp(VK_ATTACHMENT_STORE_OP_STORE)
                .stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE).stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE).initialLayout(VK_IMAGE_LAYOUT_GENERAL).finalLayout(VK_IMAGE_LAYOUT_GENERAL);
            var reference=VkAttachmentReference.calloc(1,s).attachment(0).layout(VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL);
            var subpass=VkSubpassDescription.calloc(1,s).pipelineBindPoint(VK_PIPELINE_BIND_POINT_GRAPHICS).colorAttachmentCount(1).pColorAttachments(reference);
            var dependencies=VkSubpassDependency.calloc(2,s);
            dependencies.get(0).srcSubpass(VK_SUBPASS_EXTERNAL).dstSubpass(0).srcStageMask(VK_PIPELINE_STAGE_ALL_COMMANDS_BIT).dstStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT).dstAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT);
            dependencies.get(1).srcSubpass(0).dstSubpass(VK_SUBPASS_EXTERNAL).srcStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT).srcAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT).dstStageMask(VK_PIPELINE_STAGE_TRANSFER_BIT).dstAccessMask(VK_ACCESS_TRANSFER_READ_BIT);
            LongBuffer p=s.mallocLong(1);check(vkCreateRenderPass(c.device,VkRenderPassCreateInfo.calloc(s).sType$Default().pAttachments(attachment).pSubpasses(subpass).pDependencies(dependencies),null,p),"caustics render pass");renderPass=p.get(0);
            for(int layer=0;layer<2;layer++) {
                var view=VkImageViewCreateInfo.calloc(s).sType$Default().image(texture.handle).viewType(VK_IMAGE_VIEW_TYPE_2D).format(texture.format);
                view.subresourceRange().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).levelCount(1).baseArrayLayer(layer).layerCount(1);
                check(vkCreateImageView(c.device,view,null,p),"caustics layer view");views[layer]=p.get(0);
                check(vkCreateFramebuffer(c.device,VkFramebufferCreateInfo.calloc(s).sType$Default().renderPass(renderPass).pAttachments(s.longs(views[layer])).width(512).height(512).layers(1),null,p),"caustics framebuffer");framebuffers[layer]=p.get(0);
                int grid=grids[layer];counts[layer]=grid*grid*6;ByteBuffer data=memAlloc(counts[layer]*4);
                try {for(int z=0;z<grid;z++)for(int x=0;x<grid;x++){int a=z*(grid+1)+x;data.putInt(a).putInt(a+1).putInt(a+grid+1).putInt(a+grid+1).putInt(a+1).putInt(a+grid+2);}data.flip();indices[layer]=VulkanResources.upload(c,data,VK_BUFFER_USAGE_INDEX_BUFFER_BIT);}finally{memFree(data);}
            }
            var binding=VkDescriptorSetLayoutBinding.calloc(1,s).binding(0).descriptorCount(1).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).stageFlags(VK_SHADER_STAGE_VERTEX_BIT);
            check(vkCreateDescriptorSetLayout(c.device,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(binding),null,p),"caustics descriptors");descriptorLayout=p.get(0);
            check(vkCreateDescriptorPool(c.device,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(1).pPoolSizes(VkDescriptorPoolSize.calloc(1,s).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1)),null,p),"caustics pool");pool=p.get(0);
            check(vkAllocateDescriptorSets(c.device,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(descriptorLayout)),p),"caustics set");set=p.get(0);
            var write=VkWriteDescriptorSet.calloc(1,s).sType$Default().dstSet(set).dstBinding(0).descriptorCount(1).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                .pImageInfo(VkDescriptorImageInfo.calloc(1,s).imageView(derivatives.view).sampler(derivatives.sampler).imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL));vkUpdateDescriptorSets(c.device,write,null);
            check(vkCreatePipelineLayout(c.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(descriptorLayout)).pPushConstantRanges(VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT).size(48)),null,p),"caustics layout");layout=p.get(0);
            String vertex=shader("caustics.vert").replace("gl_VertexID","gl_VertexIndex").replace("out vec2 oldPosition,newPosition;","layout(location=0) out vec2 oldPosition;layout(location=1) out vec2 newPosition;");
            String fragment=shader("caustics.frag").replace("in vec2 oldPosition,newPosition;","layout(location=0) in vec2 oldPosition;layout(location=1) in vec2 newPosition;").replace("out vec4 color;","layout(location=0) out vec4 color;");
            pipeline=VulkanPipeline.graphics(c,renderPass,layout,vertex,fragment,false,true,false,VulkanPipeline.VertexInput.NONE);
        }catch(RuntimeException|Error e){close();throw e;}
    }
    private static String shader(String name) {
        return "#version 450\nlayout(set=0,binding=0) uniform sampler2DArray u_derivatives;\n"+
            "layout(push_constant) uniform Parameters { int u_grid,u_cascade; float u_tile,u_depth,u_slopeLevel; int u_channel; layout(offset=32) vec3 u_sunDirection; };\n"+
            VulkanModel.resource("shaders/"+name).readString().replaceAll("(?m)^#version.*$", "").replaceAll("(?m)^uniform [^;]+;", "");
    }
    public void record(VkCommandBuffer cmd,Vector3 sun) {
        VulkanResources.imageBarrier(cmd,texture,0,10,initialized?VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL:VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_GENERAL,initialized?VK_ACCESS_SHADER_READ_BIT:0,VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT,initialized?VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT:VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT);
        try(MemoryStack s=MemoryStack.stackPush()) {
            var begin=VkRenderPassBeginInfo.calloc(s).sType$Default().renderPass(renderPass).pClearValues(VkClearValue.calloc(1,s));begin.renderArea().extent().set(512,512);
            var viewport=VkViewport.calloc(1,s).width(512).height(512).minDepth(0).maxDepth(1);vkCmdSetViewport(cmd,0,viewport);
            var scissor=VkRect2D.calloc(1,s);scissor.extent().set(512,512);vkCmdSetScissor(cmd,0,scissor);
            ByteBuffer push=s.calloc(48);
            for(int layer=0;layer<2;layer++) {
                vkCmdBeginRenderPass(cmd,begin.framebuffer(framebuffers[layer]),VK_SUBPASS_CONTENTS_INLINE);
                vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,pipeline);vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(set),null);vkCmdBindIndexBuffer(cmd,indices[layer].handle,0,VK_INDEX_TYPE_UINT32);
                for(int plane=0;plane<2;plane++) {
                    push.putInt(0,grids[layer]).putInt(4,3-layer).putFloat(8,OceanSpectrum.SIZES[3-layer]).putFloat(12,layer==0?(plane==0?1.2f:4):(plane==0?3:9)).putFloat(16,layer==0?1:.5f).putInt(20,plane)
                        .putFloat(32,sun.x).putFloat(36,sun.y).putFloat(40,sun.z);
                    vkCmdPushConstants(cmd,layout,VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT,0,push);vkCmdDrawIndexed(cmd,counts[layer],1,0,0,0);
                }
                vkCmdEndRenderPass(cmd);
            }
        }
        VulkanResources.generateMips(cmd,texture,VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT,VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT);initialized=true;
    }
    @Override public void close() {
        if(closed)return;closed=true;
        if(pipeline!=0)vkDestroyPipeline(c.device,pipeline,null);if(layout!=0)vkDestroyPipelineLayout(c.device,layout,null);if(pool!=0)vkDestroyDescriptorPool(c.device,pool,null);if(descriptorLayout!=0)vkDestroyDescriptorSetLayout(c.device,descriptorLayout,null);
        for(long fb:framebuffers)if(fb!=0)vkDestroyFramebuffer(c.device,fb,null);for(long view:views)if(view!=0)vkDestroyImageView(c.device,view,null);
        if(renderPass!=0)vkDestroyRenderPass(c.device,renderPass,null);for(var buffer:indices)if(buffer!=null)buffer.close();if(texture!=null)texture.close();
    }
}
