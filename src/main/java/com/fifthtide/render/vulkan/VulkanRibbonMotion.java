package com.fifthtide.render.vulkan;

import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.vulkan.VK10.*;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Fence-owned native transparent-ribbon motion. Alpha matches the original color contribution.
 * Rigid world motion is written first, this producer blends over it, held-tool motion is last.
 */
public final class VulkanRibbonMotion implements AutoCloseable {
    private final VulkanContext c;
    private final VulkanResources.Buffer vertices;
    private final ByteBuffer bytes;
    private long descriptors,pool,set,sampler,layout,pipeline,coveragePipeline;
    private int count;
    private VulkanFrameHistory.Frame frame;
    public VulkanRibbonMotion(VulkanContext c,long pass,VulkanResources.Image depth,int maximumRibbons) {
        this(c,pass,depth,maximumRibbons,VERTEX,FRAGMENT,null,null);
    }
    /** Material-specific opacity can borrow a frame uniform and a pre-transparency depth snapshot. */
    public VulkanRibbonMotion(VulkanContext c,long pass,VulkanResources.Image depth,int maximumRibbons,String vertexShader,String fragmentShader,VulkanResources.Buffer uniform,VulkanResources.Image sourceDepth) {
        this.c=c;bytes=memAlloc(Math.multiplyExact(maximumRibbons,6*48));
        VulkanResources.Buffer allocated=null;
        try(MemoryStack s=MemoryStack.stackPush()) {
            allocated=new VulkanResources.Buffer(c,bytes.capacity(),VK_BUFFER_USAGE_VERTEX_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);vertices=allocated;
            var p=s.mallocLong(1);
            int bindings=uniform==null?1:3;
            var binding=VkDescriptorSetLayoutBinding.calloc(bindings,s);
            for(int i=0;i<bindings;i++)binding.get(i).binding(i).descriptorType(i==1?VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER:VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1).stageFlags(VK_SHADER_STAGE_FRAGMENT_BIT);
            check(vkCreateDescriptorSetLayout(c.device,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(binding),null,p),"ribbon motion descriptors");descriptors=p.get(0);
            var sizes=VkDescriptorPoolSize.calloc(uniform==null?1:2,s);sizes.get(0).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(uniform==null?1:2);
            if(uniform!=null)sizes.get(1).type(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1);
            check(vkCreateDescriptorPool(c.device,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(1).pPoolSizes(sizes),null,p),"ribbon motion pool");pool=p.get(0);
            check(vkAllocateDescriptorSets(c.device,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(descriptors)),p),"ribbon motion set");set=p.get(0);
            check(vkCreateSampler(c.device,VkSamplerCreateInfo.calloc(s).sType$Default().minFilter(VK_FILTER_NEAREST).magFilter(VK_FILTER_NEAREST).addressModeU(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeV(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeW(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).maxAnisotropy(1),null,p),"ribbon depth sampler");sampler=p.get(0);
            vkUpdateDescriptorSets(c.device,VkWriteDescriptorSet.calloc(1,s).sType$Default().dstSet(set).dstBinding(0).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1).pImageInfo(VkDescriptorImageInfo.calloc(1,s).imageView(depth.view).sampler(sampler).imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL)),null);
            if(uniform!=null) {
                var writes=VkWriteDescriptorSet.calloc(2,s);
                writes.get(0).sType$Default().dstSet(set).dstBinding(1).descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1).pBufferInfo(VkDescriptorBufferInfo.calloc(1,s).buffer(uniform.handle).range(uniform.size));
                writes.get(1).sType$Default().dstSet(set).dstBinding(2).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1).pImageInfo(VkDescriptorImageInfo.calloc(1,s).imageView(sourceDepth.view).sampler(sampler).imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL));
                vkUpdateDescriptorSets(c.device,writes,null);
            }
            check(vkCreatePipelineLayout(c.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(descriptors)).pPushConstantRanges(VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT).size(128)),null,p),"ribbon motion layout");layout=p.get(0);
            var input=uniform==null?VulkanPipeline.VertexInput.RIBBON:VulkanPipeline.VertexInput.MESH;
            pipeline=VulkanPipeline.graphics(c,pass,layout,vertexShader,fragmentShader.replace("#version 450","#version 450\n#define temporalValue(v) v"),false,false,false,false,input,true);
            coveragePipeline=VulkanPipeline.graphics(c,pass,layout,vertexShader,fragmentShader.replace("#version 450","#version 450\n#define temporalValue(v) vec2(1)"),false,false,false,false,input,true);
        }catch(RuntimeException|Error e){if(allocated!=null)allocated.close();closeHandles();memFree(bytes);throw e;}
    }
    public void prepare(VulkanFrameHistory.Frame frame,VulkanRibbonHistory.Frame ribbons) {
        prepare(frame,ribbons.packed());
    }
    public void prepare(VulkanFrameHistory.Frame frame,float[] stream) {
        if(stream.length%72!=0||stream.length*4L>bytes.capacity())throw new IllegalArgumentException("Invalid ribbon stream");
        this.frame=frame;count=stream.length/12;
        bytes.clear();bytes.asFloatBuffer().put(stream);bytes.limit(stream.length*4);if(count>0)vertices.write(bytes);
    }
    public void draw(VkCommandBuffer cmd) {
        draw(cmd,pipeline);
    }
    /** Compatible RG32 pass accumulates alpha coverage independently of background color. */
    public void masks(VkCommandBuffer cmd){draw(cmd,coveragePipeline);}
    private void draw(VkCommandBuffer cmd,long selected) {
        if(count==0)return;
        try(MemoryStack s=MemoryStack.stackPush()) {
            var push=s.mallocFloat(32).put(frame.viewProjection().val).put(frame.previousViewProjection().val).flip();
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,selected);vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(set),null);
            vkCmdPushConstants(cmd,layout,VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT,0,push);
            vkCmdBindVertexBuffers(cmd,0,s.longs(vertices.handle),s.longs(0));vkCmdDraw(cmd,count,1,0,0);
        }
    }
    private void closeHandles(){if(coveragePipeline!=0)vkDestroyPipeline(c.device,coveragePipeline,null);if(pipeline!=0)vkDestroyPipeline(c.device,pipeline,null);if(layout!=0)vkDestroyPipelineLayout(c.device,layout,null);if(pool!=0)vkDestroyDescriptorPool(c.device,pool,null);if(descriptors!=0)vkDestroyDescriptorSetLayout(c.device,descriptors,null);if(sampler!=0)vkDestroySampler(c.device,sampler,null);}
    public void close(){closeHandles();vertices.close();memFree(bytes);}
    private static final String VERTEX="""
        #version 450
        layout(location=0) in vec3 position;
        layout(location=1) in vec3 previousPosition;

        layout(location=3) in vec4 historyAndAlpha;
        layout(push_constant) uniform Cameras {mat4 current;mat4 previous;} camera;
        layout(location=0) out vec4 currentClip;
        layout(location=1) out vec4 previousClip;
        layout(location=2) out float opacity;
        void main(){currentClip=camera.current*vec4(position,1);
            previousClip=historyAndAlpha.x>.5?camera.previous*vec4(previousPosition,1):currentClip;
            opacity=historyAndAlpha.w;gl_Position=vec4(currentClip.x,-currentClip.y,(currentClip.z+currentClip.w)*.5,currentClip.w);}
        """;
    private static final String FRAGMENT="""
        #version 450
        layout(set=0,binding=0) uniform sampler2D finalDepth;
        layout(location=0) in vec4 currentClip;
        layout(location=1) in vec4 previousClip;
        layout(location=2) in float opacity;
        layout(location=0) out vec4 velocity;
        void main(){float depth=texelFetch(finalDepth,ivec2(gl_FragCoord.xy),0).r;
            if(gl_FragCoord.z>depth+max(.00001,abs(fwidth(gl_FragCoord.z))*2))discard;
            vec2 motion=vec2(0);
            if(previousClip.w>1e-7&&currentClip.w>1e-7)motion=(vec2(previousClip.x,-previousClip.y)/previousClip.w-vec2(currentClip.x,-currentClip.y)/currentClip.w)*.5;
            velocity=vec4(temporalValue(motion),0,opacity);}
        """;
}
