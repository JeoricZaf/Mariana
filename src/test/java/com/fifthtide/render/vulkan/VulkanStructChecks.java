package com.fifthtide.render.vulkan;

import org.lwjgl.system.MemoryStack;
import static org.lwjgl.vulkan.VK10.*;

/** CPU-only regression checks for submission counts and compatible world render passes. */
public final class VulkanStructChecks {
    public static void main(String[] args) {
        try(MemoryStack s=MemoryStack.stackPush()) {
            if(VulkanRenderer.chooseSamples(1|4,2)!=1||VulkanRenderer.chooseSamples(1|4,8)!=4||VulkanRenderer.chooseSamples(1|2|4|8,0)!=1)throw new AssertionError("MSAA capability fallback ignores holes");
            for(int samples:new int[]{2,4,8}) {
                var clear=VulkanRenderer.multisamplePassInfo(s,VK_FORMAT_B8G8R8A8_UNORM,samples,org.lwjgl.vulkan.VK12.VK_RESOLVE_MODE_MIN_BIT,false);
                var load=VulkanRenderer.multisamplePassInfo(s,VK_FORMAT_B8G8R8A8_UNORM,samples,org.lwjgl.vulkan.VK12.VK_RESOLVE_MODE_MIN_BIT,true);
                if(clear.attachmentCount()!=4||load.attachmentCount()!=4)throw new AssertionError("MSAA color/depth resolve attachment count");
                for(int i=0;i<4;i++)if(clear.pAttachments().get(i).samples()!=(i<2?samples:1)||load.pAttachments().get(i).samples()!=clear.pAttachments().get(i).samples())throw new AssertionError("MSAA attachments/pipelines disagree");
                var subpass=clear.pSubpasses().get(0);var resolve=org.lwjgl.vulkan.VkSubpassDescriptionDepthStencilResolve.create(subpass.pNext());
                if(subpass.pResolveAttachments().get(0).attachment()!=2||resolve.pDepthStencilResolveAttachment().attachment()!=3||resolve.depthResolveMode()!=org.lwjgl.vulkan.VK12.VK_RESOLVE_MODE_MIN_BIT)throw new AssertionError("Missing current color/depth resolve");
                for(int i=0;i<2;i++)if(load.pAttachments().get(i).loadOp()!=VK_ATTACHMENT_LOAD_OP_LOAD||clear.pAttachments().get(i).storeOp()!=VK_ATTACHMENT_STORE_OP_STORE)throw new AssertionError("Liquid pass loses multisample history");
                for(int i=0;i<clear.dependencyCount();i++) {
                    var a=clear.pDependencies().get(i);var b=load.pDependencies().get(i);
                    if(a.srcStageMask()!=b.srcStageMask()||a.dstStageMask()!=b.dstStageMask()||a.srcAccessMask()!=b.srcAccessMask()||a.dstAccessMask()!=b.dstAccessMask())throw new AssertionError("Incompatible MSAA render passes");
                }
            }
            for(int level=1;level<=4;level++)for(boolean repeat:new boolean[]{false,true})for(int anisotropy:new int[]{1,2,16}) {
                var sampler=VulkanResources.textureSamplerInfo(s,true,level,repeat,anisotropy);
                if(sampler.maxLod()!=level-1||sampler.minLod()!=0||sampler.anisotropyEnable()!=(anisotropy>1)||sampler.maxAnisotropy()!=anisotropy
                    ||sampler.addressModeU()!=(repeat?VK_SAMPLER_ADDRESS_MODE_REPEAT:VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)||sampler.minFilter()!=VK_FILTER_LINEAR)throw new AssertionError("Incorrect texture sampler policy");
            }
            for(var vertices:VulkanPipeline.VertexInput.values()) {
                var input=VulkanPipeline.vertexInput(s,vertices);
                int expected=switch(vertices){case NONE->0;case POSITION->1;case POSITION_COLOR,POSITION_NORMAL,MOTION->2;case MODEL,FLUID,RIBBON->3;case MESH->4;};
                if(input.vertexAttributeDescriptionCount()!=expected||input.vertexBindingDescriptionCount()!=(vertices==VulkanPipeline.VertexInput.MOTION?2:expected==0?0:1))throw new AssertionError("Incorrect shader vertex input: "+vertices);
                if(vertices==VulkanPipeline.VertexInput.MOTION&&(input.pVertexAttributeDescriptions().get(1).binding()!=1||input.pVertexAttributeDescriptions().get(1).location()!=4||input.pVertexBindingDescriptions().get(1).stride()!=48))throw new AssertionError("Previous deformation is not an independent vertex stream");
                if(expected>0&&input.pVertexBindingDescriptions().get(0).stride()!=48)throw new AssertionError("Mesh stride changed");
            }
            var submit=VulkanRenderer.frameSubmission(s,101,102,103);
            if(submit.waitSemaphoreCount()!=1||submit.commandBufferCount()!=1||submit.signalSemaphoreCount()!=1
                ||submit.pWaitSemaphores().get(0)!=102||submit.pCommandBuffers().get(0)!=101||submit.pSignalSemaphores().get(0)!=103
                ||submit.pWaitDstStageMask().get(0)!=VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT)throw new AssertionError("Frame does not wait for the acquired image");
            var clear=VulkanRenderer.renderPassInfo(s,VK_FORMAT_B8G8R8A8_UNORM,false);
            var load=VulkanRenderer.renderPassInfo(s,VK_FORMAT_B8G8R8A8_UNORM,true);
            if(clear.attachmentCount()!=2||load.attachmentCount()!=2||clear.dependencyCount()!=load.dependencyCount())throw new AssertionError("Render pass attachment/dependency count changed");
            for(int i=0;i<clear.dependencyCount();i++) {
                var a=clear.pDependencies().get(i);var b=load.pDependencies().get(i);
                if(a.srcSubpass()!=b.srcSubpass()||a.dstSubpass()!=b.dstSubpass()||a.srcStageMask()!=b.srcStageMask()||a.dstStageMask()!=b.dstStageMask()
                    ||a.srcAccessMask()!=b.srcAccessMask()||a.dstAccessMask()!=b.dstAccessMask()||a.dependencyFlags()!=b.dependencyFlags())throw new AssertionError("Incompatible render-pass dependencies");
            }
            if(clear.pAttachments().get(1).storeOp()!=VK_ATTACHMENT_STORE_OP_STORE||load.pAttachments().get(1).loadOp()!=VK_ATTACHMENT_LOAD_OP_LOAD)throw new AssertionError("Water loses opaque scene depth");
            System.out.println("PASS CPU Vulkan vertex input, frame submission and render-pass contracts (no device/window)");
        }
    }
}
