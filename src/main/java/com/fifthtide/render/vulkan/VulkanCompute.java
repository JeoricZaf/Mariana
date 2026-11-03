package com.fifthtide.render.vulkan;

import java.nio.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_compute_shader;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Storage buffers followed by storage images; reusable native compute ownership. */
public final class VulkanCompute implements AutoCloseable {
    private final VulkanContext c;
    private long descriptorLayout,pool,set,layout,pipeline;
    private final long[] baseViews;
    public VulkanCompute(VulkanContext c,String name,String source,int pushBytes,VulkanResources.Buffer[] buffers,VulkanResources.Image... images) {
        this.c=c;baseViews=new long[images.length];
        try(MemoryStack s=MemoryStack.stackPush()) {
            var bindings=VkDescriptorSetLayoutBinding.calloc(buffers.length+images.length,s);
            for(int i=0;i<bindings.limit();i++)bindings.get(i).binding(i).descriptorCount(1).descriptorType(i<buffers.length?VK_DESCRIPTOR_TYPE_STORAGE_BUFFER:VK_DESCRIPTOR_TYPE_STORAGE_IMAGE).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT);
            LongBuffer p=s.mallocLong(1);check(vkCreateDescriptorSetLayout(c.device,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(bindings),null,p),"compute descriptors");descriptorLayout=p.get(0);
            var sizes=VkDescriptorPoolSize.calloc((buffers.length>0?1:0)+(images.length>0?1:0),s);int index=0;
            if(buffers.length>0)sizes.get(index++).type(VK_DESCRIPTOR_TYPE_STORAGE_BUFFER).descriptorCount(buffers.length);
            if(images.length>0)sizes.get(index).type(VK_DESCRIPTOR_TYPE_STORAGE_IMAGE).descriptorCount(images.length);
            check(vkCreateDescriptorPool(c.device,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(1).pPoolSizes(sizes),null,p),"compute pool");pool=p.get(0);
            check(vkAllocateDescriptorSets(c.device,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(descriptorLayout)),p),"compute set");set=p.get(0);
            var writes=VkWriteDescriptorSet.calloc(bindings.limit(),s);
            for(int i=0;i<writes.limit();i++) {
                var write=writes.get(i).sType$Default().dstSet(set).dstBinding(i).descriptorCount(1).descriptorType(bindings.get(i).descriptorType());
                if(i<buffers.length)write.pBufferInfo(VkDescriptorBufferInfo.calloc(1,s).buffer(buffers[i].handle).range(VK_WHOLE_SIZE));
                else {var image=images[i-buffers.length];long view=image.view;
                    if(image.levels>1){view=VulkanResources.createView(c,image.handle,image.format,VK_IMAGE_ASPECT_COLOR_BIT,image.layers,1);baseViews[i-buffers.length]=view;}
                    write.pImageInfo(VkDescriptorImageInfo.calloc(1,s).imageView(view).imageLayout(VK_IMAGE_LAYOUT_GENERAL));}
            }
            vkUpdateDescriptorSets(c.device,writes,null);
            var info=VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(descriptorLayout));
            if(pushBytes>0)info.pPushConstantRanges(VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT).size(pushBytes));
            check(vkCreatePipelineLayout(c.device,info,null,p),"compute layout");layout=p.get(0);
            long module=VulkanPipeline.compileModule(c,source,shaderc_glsl_compute_shader,name);
            try {var ci=VkComputePipelineCreateInfo.calloc(1,s).sType$Default().layout(layout);ci.stage().sType$Default().stage(VK_SHADER_STAGE_COMPUTE_BIT).module(module).pName(s.UTF8("main"));
                check(vkCreateComputePipelines(c.device,0,ci,null,p),"compute pipeline "+name);pipeline=p.get(0);
            }finally{vkDestroyShaderModule(c.device,module,null);}
        }catch(RuntimeException|Error e){close();throw e;}
    }
    public void record(VkCommandBuffer cmd,ByteBuffer push,int x,int y,int z) {
        vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,pipeline);
        try(MemoryStack s=MemoryStack.stackPush()){vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,layout,0,s.longs(set),null);}
        if(push!=null)vkCmdPushConstants(cmd,layout,VK_SHADER_STAGE_COMPUTE_BIT,0,push);vkCmdDispatch(cmd,x,y,z);
    }
    @Override public void close() {
        if(pipeline!=0){vkDestroyPipeline(c.device,pipeline,null);pipeline=0;}if(layout!=0){vkDestroyPipelineLayout(c.device,layout,null);layout=0;}
        if(pool!=0){vkDestroyDescriptorPool(c.device,pool,null);pool=0;}if(descriptorLayout!=0){vkDestroyDescriptorSetLayout(c.device,descriptorLayout,null);descriptorLayout=0;}
        for(int i=0;i<baseViews.length;i++)if(baseViews[i]!=0){vkDestroyImageView(c.device,baseViews[i],null);baseViews[i]=0;}
    }
}
