package com.fifthtide.render.vulkan;

import java.nio.*;
import java.util.List;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Native unjittered previous-minus-current UV velocity. Final depth rejects water/foreground
 * occluded rigid surfaces. Water/effect deformation has separate producer requirements.
 * Repeated captures reuse the successfully submitted motion image instead of advancing history. */
final class VulkanMotion implements AutoCloseable {
    private final VulkanContext c;
    final VulkanResources.Image image;
    private final VulkanResources.Buffer uniforms;
    private long descriptors,pool,set,layout,pass,framebuffer,cameraPipeline,meshPipeline,sampler;
    private VulkanFrameHistory.Frame recordedFrame,submittedFrame;
    VulkanMotion(VulkanRenderer renderer,VulkanResources.Image depth) {
        c=renderer.context;
        image=new VulkanResources.Image(c,depth.width,depth.height,VK_FORMAT_R32G32_SFLOAT,VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT|VK_IMAGE_USAGE_SAMPLED_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
        VulkanResources.Buffer allocated=null;
        try(MemoryStack s=MemoryStack.stackPush()) {
            allocated=new VulkanResources.Buffer(c,144,VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);uniforms=allocated;
            LongBuffer p=s.mallocLong(1);
            var bindings=VkDescriptorSetLayoutBinding.calloc(2,s);
            bindings.get(0).binding(0).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1).stageFlags(VK_SHADER_STAGE_FRAGMENT_BIT);
            bindings.get(1).binding(1).descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1).stageFlags(VK_SHADER_STAGE_FRAGMENT_BIT);
            check(vkCreateDescriptorSetLayout(c.device,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(bindings),null,p),"motion descriptor layout");descriptors=p.get(0);
            var sizes=VkDescriptorPoolSize.calloc(2,s);sizes.get(0).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1);sizes.get(1).type(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1);
            check(vkCreateDescriptorPool(c.device,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(1).pPoolSizes(sizes),null,p),"motion pool");pool=p.get(0);
            check(vkAllocateDescriptorSets(c.device,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(descriptors)),p),"motion set");set=p.get(0);
            check(vkCreateSampler(c.device,VkSamplerCreateInfo.calloc(s).sType$Default().minFilter(VK_FILTER_NEAREST).magFilter(VK_FILTER_NEAREST).addressModeU(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeV(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeW(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).maxAnisotropy(1),null,p),"motion depth sampler");sampler=p.get(0);
            var writes=VkWriteDescriptorSet.calloc(2,s);
            writes.get(0).sType$Default().dstSet(set).dstBinding(0).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1).pImageInfo(VkDescriptorImageInfo.calloc(1,s).imageView(depth.view).sampler(sampler).imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL));
            writes.get(1).sType$Default().dstSet(set).dstBinding(1).descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1).pBufferInfo(VkDescriptorBufferInfo.calloc(1,s).buffer(uniforms.handle).range(144));vkUpdateDescriptorSets(c.device,writes,null);
            check(vkCreatePipelineLayout(c.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(descriptors)).pPushConstantRanges(VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT).size(128)),null,p),"motion pipeline layout");layout=p.get(0);
            var attachments=VkAttachmentDescription.calloc(1,s).format(image.format).samples(VK_SAMPLE_COUNT_1_BIT).loadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE).storeOp(VK_ATTACHMENT_STORE_OP_STORE).stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE).stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE).initialLayout(VK_IMAGE_LAYOUT_UNDEFINED).finalLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL);
            var color=VkAttachmentReference.calloc(1,s).attachment(0).layout(VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL);
            var subpass=VkSubpassDescription.calloc(1,s).pipelineBindPoint(VK_PIPELINE_BIND_POINT_GRAPHICS).colorAttachmentCount(1).pColorAttachments(color);
            var deps=VkSubpassDependency.calloc(2,s);
            deps.get(0).srcSubpass(VK_SUBPASS_EXTERNAL).dstSubpass(0).srcStageMask(VK_PIPELINE_STAGE_ALL_COMMANDS_BIT).srcAccessMask(VK_ACCESS_MEMORY_READ_BIT|VK_ACCESS_MEMORY_WRITE_BIT).dstStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT).dstAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT);
            deps.get(1).srcSubpass(0).dstSubpass(VK_SUBPASS_EXTERNAL).srcStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT).srcAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT).dstStageMask(VK_PIPELINE_STAGE_ALL_COMMANDS_BIT).dstAccessMask(VK_ACCESS_SHADER_READ_BIT);
            check(vkCreateRenderPass(c.device,VkRenderPassCreateInfo.calloc(s).sType$Default().pAttachments(attachments).pSubpasses(subpass).pDependencies(deps),null,p),"motion render pass");pass=p.get(0);
            check(vkCreateFramebuffer(c.device,VkFramebufferCreateInfo.calloc(s).sType$Default().renderPass(pass).pAttachments(s.longs(image.view)).width(image.width).height(image.height).layers(1),null,p),"motion framebuffer");framebuffer=p.get(0);
            cameraPipeline=VulkanPipeline.graphics(c,pass,layout,CAMERA_VERTEX,CAMERA_FRAGMENT,false,false,false,false,VulkanPipeline.VertexInput.NONE,false);
            meshPipeline=VulkanPipeline.graphics(c,pass,layout,MESH_VERTEX,MESH_FRAGMENT,false,false,false,false,VulkanPipeline.VertexInput.MOTION,false);
        }catch(RuntimeException|Error e){if(allocated!=null)allocated.close();closeHandles();image.close();throw e;}
    }
    long renderPass(){return pass;}
    void record(VkCommandBuffer cmd,VulkanFrameHistory.Frame frame,VulkanObjectHistory.Frame objects,List<VulkanRenderer.Draw> draws,VulkanRenderer.WorldPass world) {
        if(submittedFrame==frame)return;
        var motionDraws=new java.util.ArrayList<VulkanRenderer.Draw>(draws);motionDraws.addAll(world.temporalDraws());
        try(MemoryStack s=MemoryStack.stackPush()) {
            var currentCamera=frame.viewProjection();var previousCamera=frame.previousViewProjection();
            ByteBuffer values=s.malloc(144);for(float f:new com.badlogic.gdx.math.Matrix4(currentCamera).inv().val)values.putFloat(f);for(float f:previousCamera.val)values.putFloat(f);var eye=frame.position();values.putFloat(eye.x).putFloat(eye.y).putFloat(eye.z).putFloat(java.util.Arrays.equals(currentCamera.val,previousCamera.val)?1:0);values.flip();uniforms.write(values);
            var begin=VkRenderPassBeginInfo.calloc(s).sType$Default().renderPass(pass).framebuffer(framebuffer);begin.renderArea().extent().set(image.width,image.height);vkCmdBeginRenderPass(cmd,begin,VK_SUBPASS_CONTENTS_INLINE);
            vkCmdSetViewport(cmd,0,VkViewport.calloc(1,s).width(image.width).height(image.height).minDepth(0).maxDepth(1));var scissor=VkRect2D.calloc(1,s);scissor.extent().set(image.width,image.height);vkCmdSetScissor(cmd,0,scissor);
            vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(set),null);
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,cameraPipeline);vkCmdDraw(cmd,3,1,0,0);
            world.motion(cmd);
            vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(set),null);
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,meshPipeline);
            ByteBuffer push=s.malloc(128);
            // Preserve explicit opaque-before-foreground draw order in case depths coincide.
            for(boolean foreground:new boolean[]{false,true}) {
            if(foreground){world.transparentMotion(cmd);vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(set),null);vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,meshPipeline);}
            for(var draw:motionDraws)if(!draw.overlay()&&draw.foreground()==foreground) {
                var motion=objects.motion(draw.historyKey());push.clear();for(float f:motion.current().val)push.putFloat(f);for(float f:motion.previous().val)push.putFloat(f);push.flip();
                vkCmdPushConstants(cmd,layout,VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT,0,push);
                vkCmdBindVertexBuffers(cmd,0,s.longs(draw.mesh().vertices.handle,draw.mesh().motionVertices(motion.reset())),s.longs(0,0));vkCmdBindIndexBuffer(cmd,draw.mesh().indices.handle,0,VK_INDEX_TYPE_UINT32);vkCmdDrawIndexed(cmd,draw.count(),1,draw.firstIndex(),0,0);
            }
            }
            vkCmdEndRenderPass(cmd);
            world.motionComplete(cmd);
            java.util.Set<VulkanResources.Mesh> published=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            for(var draw:motionDraws)if(!draw.overlay()&&published.add(draw.mesh()))draw.mesh().recordPrevious(cmd);
            recordedFrame=frame;
        }
    }
    void submitted(){submittedFrame=recordedFrame;}
    private void closeHandles() {
        if(meshPipeline!=0){vkDestroyPipeline(c.device,meshPipeline,null);meshPipeline=0;}if(cameraPipeline!=0){vkDestroyPipeline(c.device,cameraPipeline,null);cameraPipeline=0;}
        if(framebuffer!=0){vkDestroyFramebuffer(c.device,framebuffer,null);framebuffer=0;}if(pass!=0){vkDestroyRenderPass(c.device,pass,null);pass=0;}
        if(layout!=0){vkDestroyPipelineLayout(c.device,layout,null);layout=0;}if(pool!=0){vkDestroyDescriptorPool(c.device,pool,null);pool=0;}if(descriptors!=0){vkDestroyDescriptorSetLayout(c.device,descriptors,null);descriptors=0;}if(sampler!=0){vkDestroySampler(c.device,sampler,null);sampler=0;}
    }
    public void close(){closeHandles();uniforms.close();image.close();}
    private static final String COMMON="""
        layout(set=0,binding=0) uniform sampler2D finalDepth;
        layout(std140,set=0,binding=1) uniform Camera {mat4 inverseCurrent;mat4 previous;vec4 position;} camera;
        """;
    private static final String CAMERA_VERTEX="""
        #version 450
        void main(){vec2 uv=vec2((gl_VertexIndex<<1)&2,gl_VertexIndex&2);gl_Position=vec4(uv*2-1,0,1);}
        """;
    private static final String CAMERA_FRAGMENT="#version 450\n"+COMMON+"""
        layout(location=0) out vec2 velocity;
        void main(){if(camera.position.w>.5){velocity=vec2(0);return;}
            ivec2 p=ivec2(gl_FragCoord.xy);vec2 uv=gl_FragCoord.xy/vec2(textureSize(finalDepth,0));float depth=texelFetch(finalDepth,p,0).r;
            vec4 world=camera.inverseCurrent*vec4(uv.x*2-1,1-uv.y*2,depth*2-1,1);
            if(depth>=1.0){world.xyz-=camera.position.xyz*world.w;world.w=0.0;}
            vec4 previous=camera.previous*world;vec2 previousUV=vec2(previous.x,-previous.y)/previous.w*.5+.5;
            velocity=abs(previous.w)>1e-7?previousUV-uv:vec2(0);}
        """;
    private static final String MESH_VERTEX="""
        #version 450
        layout(location=0) in vec3 position;
        layout(location=4) in vec3 previousPosition;
        layout(push_constant) uniform Object {mat4 current;mat4 previous;} object;
        layout(location=0) out vec4 currentClip;
        layout(location=1) out vec4 previousClip;
        void main(){currentClip=object.current*vec4(position,1);previousClip=object.previous*vec4(previousPosition,1);
            gl_Position=vec4(currentClip.x,-currentClip.y,(currentClip.z+currentClip.w)*.5,currentClip.w);}
        """;
    private static final String MESH_FRAGMENT="#version 450\n"+COMMON+"""
        layout(location=0) in vec4 currentClip;
        layout(location=1) in vec4 previousClip;
        layout(location=0) out vec2 velocity;
        void main(){float depth=texelFetch(finalDepth,ivec2(gl_FragCoord.xy),0).r;
            if(abs(depth-gl_FragCoord.z)>max(0.00001,abs(fwidth(gl_FragCoord.z))*2))discard;
            if(abs(previousClip.w)<1e-7||abs(currentClip.w)<1e-7){velocity=vec2(0);return;}
            velocity=(vec2(previousClip.x,-previousClip.y)/previousClip.w-vec2(currentClip.x,-currentClip.y)/currentClip.w)*.5;}
        """;
}
