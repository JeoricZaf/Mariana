package com.fifthtide.render.vulkan;

import java.nio.*;
import java.nio.file.*;
import org.lwjgl.system.MemoryStack;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.vulkan.VK10.*;
import org.lwjgl.vulkan.*;

/** Hidden native dispatch, provider, jitter, reset and output checks. No GL backend. */
public final class VulkanFsrChecks {
    public static void main(String[] args) {
        Path sdk=Path.of("lib/fsr/windows-x86_64");
        try(var c=new VulkanContext(320,240,false)) {
            for(int size:new int[]{64,80}) {
                int out=size*3/2;
                try(var fsr=new VulkanFsr(c,sdk,size,size,out,out);
                    var color=image(c,size,VK_FORMAT_R8G8B8A8_UNORM,false);
                    var depth=image(c,size,VK_FORMAT_R32_SFLOAT,false);
                    var motion=image(c,size,VK_FORMAT_R32G32_SFLOAT,false);
                    var exposure=image(c,1,VK_FORMAT_R32_SFLOAT,false);
                    var reactive=image(c,size,VK_FORMAT_R8_UNORM,false);
                    var composition=image(c,size,VK_FORMAT_R8_UNORM,false);
                    var output=image(c,out,VK_FORMAT_R8G8B8A8_UNORM,true)) {
                    if(fsr.provider==null||fsr.provider.equals("unknown")||fsr.providerId==0)throw new AssertionError("No actual provider selected");
                    if((fsr.requiredResources&7)!=7)throw new AssertionError("Invalid required resources "+fsr.requiredResources);
                    var first=fsr.jitter(0);boolean changed=false;
                    for(int frame=0;frame<12;frame++) {
                        var jitter=fsr.jitter(frame);changed|=jitter.x()!=first.x()||jitter.y()!=first.y();
                        final boolean initial=frame==0,reset=frame==0||frame==8;final float red=frame<8?.2f:.8f;
                        c.immediate(cmd->{
                            clear(cmd,color,initial,red,.4f,.6f);clear(cmd,depth,initial,.5f,0,0);
                            clear(cmd,motion,initial,0,0,0);clear(cmd,reactive,initial,0,0,0);clear(cmd,composition,initial,0,0,0);
                            clear(cmd,exposure,initial,1,0,0);
                            if(initial)VulkanResources.transition(cmd,output.handle,VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_GENERAL,0,VK_ACCESS_SHADER_WRITE_BIT,VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
                            fsr.record(cmd,color,depth,motion,exposure,reactive,composition,output,jitter,1/60f,.1f,500,1.2f,reset);
                        });
                        byte[] pixels=read(c,output);int center=(out/2*out+out/2)*4;
                        for(int channel=0;channel<3;channel++) {
                            float expected=channel==0?red:channel==1?.4f:.6f;
                            if(Math.abs((pixels[center+channel]&255)/255f-expected)>.025f)throw new AssertionError("FSR output frame="+frame+" channel="+channel+" value="+(pixels[center+channel]&255)+" expected="+expected);
                        }
                    }
                    if(!changed)throw new AssertionError("No jitter sequence");
                    System.out.println("PASS FSR device="+c.deviceName+" provider="+fsr.provider+" id="+fsr.providerId+" required="+fsr.requiredResources+" optional="+fsr.optionalResources+" size="+size+" -> "+out+" frames=12 reset=8 validationAvailable="+c.validationEnabled);
                }
            }
            if(c.validationErrors!=0)throw new AssertionError(c.validationMessages.toString());
        }
    }
    private static VulkanResources.Image image(VulkanContext c,int size,int format,boolean storage) {
        return new VulkanResources.Image(c,size,size,format,VK_IMAGE_USAGE_TRANSFER_DST_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT|VK_IMAGE_USAGE_SAMPLED_BIT|(storage?VK_IMAGE_USAGE_STORAGE_BIT:0),VK_IMAGE_ASPECT_COLOR_BIT);
    }
    private static void clear(VkCommandBuffer cmd,VulkanResources.Image image,boolean initial,float r,float g,float b) {
        VulkanResources.transition(cmd,image.handle,initial?VK_IMAGE_LAYOUT_UNDEFINED:VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,initial?0:VK_ACCESS_SHADER_READ_BIT,VK_ACCESS_TRANSFER_WRITE_BIT,initial?VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT:VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
        try(MemoryStack s=MemoryStack.stackPush()) {
            var value=VkClearColorValue.calloc(s).float32(0,r).float32(1,g).float32(2,b).float32(3,1);
            var range=VkImageSubresourceRange.calloc(1,s).aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).levelCount(1).layerCount(1);
            vkCmdClearColorImage(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,value,range);
        }
        VulkanResources.transition(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_WRITE_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
    }
    private static byte[] read(VulkanContext c,VulkanResources.Image image) {
        try(var buffer=new VulkanResources.Buffer(c,(long)image.width*image.height*4,VK_BUFFER_USAGE_TRANSFER_DST_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT)) {
            c.immediate(cmd->{
                VulkanResources.transition(cmd,image.handle,VK_IMAGE_LAYOUT_GENERAL,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_ACCESS_SHADER_WRITE_BIT,VK_ACCESS_TRANSFER_READ_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
                try(MemoryStack s=MemoryStack.stackPush()) {
                    var copy=VkBufferImageCopy.calloc(1,s);copy.imageSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);copy.imageExtent().set(image.width,image.height,1);
                    vkCmdCopyImageToBuffer(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,buffer.handle,copy);
                    var barrier=VkMemoryBarrier.calloc(1,s).sType$Default().srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_HOST_READ_BIT);
                    vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,barrier,null,null);
                }
                VulkanResources.transition(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_GENERAL,VK_ACCESS_TRANSFER_READ_BIT,VK_ACCESS_SHADER_WRITE_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
            });return buffer.read();
        }
    }
}
