package com.fifthtide.render;

import com.fifthtide.render.vulkan.*;
import java.nio.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.vulkan.VK10.*;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Motion of the exact authored ocean grid, evaluated against current and submitted fields.
 * Previous spectral/wake mip chains remain GPU-owned; no CPU field readback is introduced. */
final class VulkanWaterMotion implements AutoCloseable {
    private final VulkanContext c;
    final long renderPass;
    private final VulkanResources.Buffer currentUniform;
    private VulkanResources.Buffer previousUniform;
    private final VulkanResources.Image displacement,wake,coast,depth;
    private VulkanResources.Image previousDisplacement,previousWake;
    private final ByteBuffer previous=memCalloc(496),pending=memCalloc(496);
    private long descriptors,pool,set,layout,pipeline,sampler;
    private boolean published,recorded,closed;
    VulkanWaterMotion(VulkanContext c,long pass,VulkanResources.Image depth,VulkanResources.Buffer currentUniform,VulkanResources.Image displacement,VulkanResources.Image wake,VulkanResources.Image coast) {
        this.c=c;renderPass=pass;this.depth=depth;this.currentUniform=currentUniform;this.displacement=displacement;this.wake=wake;this.coast=coast;
        try(MemoryStack s=MemoryStack.stackPush()) {
            previousUniform=new VulkanResources.Buffer(c,496,VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            previousDisplacement=VulkanResources.sampledImage(c,displacement.width,displacement.height,displacement.format,VK_IMAGE_USAGE_TRANSFER_DST_BIT,displacement.layers,displacement.levels,true);
            previousWake=VulkanResources.sampledImage(c,wake.width,wake.height,wake.format,VK_IMAGE_USAGE_TRANSFER_DST_BIT,wake.layers,wake.levels,false);
            var bindings=VkDescriptorSetLayoutBinding.calloc(8,s);
            for(int i=0;i<8;i++)bindings.get(i).binding(i).descriptorCount(1).descriptorType(i<2?VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER:VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).stageFlags(i==7?VK_SHADER_STAGE_FRAGMENT_BIT:VK_SHADER_STAGE_VERTEX_BIT);
            LongBuffer p=s.mallocLong(1);check(vkCreateDescriptorSetLayout(c.device,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(bindings),null,p),"water motion descriptors");descriptors=p.get(0);
            var sizes=VkDescriptorPoolSize.calloc(2,s);sizes.get(0).type(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(2);sizes.get(1).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(6);
            check(vkCreateDescriptorPool(c.device,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(1).pPoolSizes(sizes),null,p),"water motion pool");pool=p.get(0);
            check(vkAllocateDescriptorSets(c.device,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(descriptors)),p),"water motion set");set=p.get(0);
            check(vkCreateSampler(c.device,VkSamplerCreateInfo.calloc(s).sType$Default().minFilter(VK_FILTER_NEAREST).magFilter(VK_FILTER_NEAREST).addressModeU(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeV(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeW(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).maxAnisotropy(1),null,p),"water motion depth sampler");sampler=p.get(0);
            check(vkCreatePipelineLayout(c.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(descriptors)),null,p),"water motion layout");layout=p.get(0);
            pipeline=VulkanPipeline.graphics(c,pass,layout,VulkanWater.motionVertex(),FRAGMENT,false,false,false,true,VulkanPipeline.VertexInput.POSITION,false);
        }catch(RuntimeException|Error e){close();throw e;}
    }
    void prepare(ByteBuffer parameters,boolean reset) {
        pending.clear();pending.put(parameters.duplicate().position(0).limit(496)).flip();
        boolean useCurrent=reset||!published;
        previousUniform.write(useCurrent?pending:previous);
        try(MemoryStack s=MemoryStack.stackPush()) {
            var images=new VulkanResources.Image[]{displacement,useCurrent?displacement:previousDisplacement,coast,wake,useCurrent?wake:previousWake,depth};
            var writes=VkWriteDescriptorSet.calloc(8,s);
            for(int i=0;i<8;i++) {
                var write=writes.get(i).sType$Default().dstSet(set).dstBinding(i).descriptorCount(1);
                if(i<2)write.descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).pBufferInfo(VkDescriptorBufferInfo.calloc(1,s).buffer(i==0?currentUniform.handle:previousUniform.handle).range(496));
                else {var image=images[i-2];write.descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).pImageInfo(VkDescriptorImageInfo.calloc(1,s).imageView(image.view).sampler(i==7?sampler:image.sampler).imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL));}
            }
            vkUpdateDescriptorSets(c.device,writes,null);
        }
        recorded=false;
    }
    void draw(VkCommandBuffer cmd,VulkanResources.Mesh mesh) {
        try(MemoryStack s=MemoryStack.stackPush()) {
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,pipeline);vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(set),null);
            vkCmdBindVertexBuffers(cmd,0,s.longs(mesh.vertices.handle),s.longs(0));vkCmdBindIndexBuffer(cmd,mesh.indices.handle,0,VK_INDEX_TYPE_UINT32);vkCmdDrawIndexed(cmd,mesh.indexCount,1,0,0,0);
        }
    }
    void complete(VkCommandBuffer cmd) {
        // Discarding old contents does not remove the read-before-overwrite execution dependency.
        try(MemoryStack s=MemoryStack.stackPush()) {
            vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_VERTEX_SHADER_BIT|VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,0,VkMemoryBarrier.calloc(1,s).sType$Default().srcAccessMask(VK_ACCESS_SHADER_READ_BIT).dstAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT),null,null);
        }
        VulkanResources.copySampled(cmd,displacement,previousDisplacement);VulkanResources.copySampled(cmd,wake,previousWake);recorded=true;
    }
    void submitted(){if(recorded){previous.clear();previous.put(pending.duplicate()).flip();published=true;recorded=false;}}
    public void close() {
        if(closed)return;closed=true;
        if(pipeline!=0)vkDestroyPipeline(c.device,pipeline,null);if(layout!=0)vkDestroyPipelineLayout(c.device,layout,null);if(pool!=0)vkDestroyDescriptorPool(c.device,pool,null);if(descriptors!=0)vkDestroyDescriptorSetLayout(c.device,descriptors,null);if(sampler!=0)vkDestroySampler(c.device,sampler,null);
        if(previousUniform!=null)previousUniform.close();if(previousDisplacement!=null)previousDisplacement.close();if(previousWake!=null)previousWake.close();memFree(previous);memFree(pending);
    }
    static final String FRAGMENT="""
        #version 450
        layout(set=0,binding=7) uniform sampler2D finalDepth;
        layout(location=0) in vec4 currentClip;
        layout(location=1) in vec4 previousClip;
        layout(location=0) out vec2 velocity;
        void main(){float depth=texelFetch(finalDepth,ivec2(gl_FragCoord.xy),0).r;
            if(abs(depth-gl_FragCoord.z)>max(0.00001,abs(fwidth(gl_FragCoord.z))*2))discard;
            if(abs(currentClip.w)<1e-7||abs(previousClip.w)<1e-7){velocity=vec2(0);return;}
            velocity=(vec2(previousClip.x,-previousClip.y)/previousClip.w-vec2(currentClip.x,-currentClip.y)/currentClip.w)*.5;}
        """;
}
