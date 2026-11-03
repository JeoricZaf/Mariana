package com.fifthtide.render.vulkan;

import java.nio.*;
import java.util.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;

/** Readback of production masks only; software runner performs the CPU ICD preflight. */
public final class VulkanTemporalMaskChecks {
    public static void software(VulkanRenderer renderer)throws Exception {
        renderer.worldPass=null;renderer.render(List.of(),true);
        for(String name:new String[]{"temporalReactive","temporalComposition"})for(float f:read(renderer,name))if(f!=0)throw new AssertionError("Unchanged opaque world is reactive");
        System.out.println("PASS production masks clear unchanged opaque world");
    }
    public static void scene(VulkanRenderer renderer,String label,int minimum)throws Exception {
        for(String name:new String[]{"temporalReactive","temporalComposition"}) {
            float[] first=read(renderer,name);int changed=0;float maximum=0;
            for(float value:first){if(!Float.isFinite(value)||value<0||value>1)throw new AssertionError("Invalid "+name);if(value>0)changed++;maximum=Math.max(maximum,value);}
            if(changed<minimum)throw new AssertionError(label+" has no meaningful "+name+": "+changed);
            if(name.equals("temporalReactive")&&maximum>.901f)throw new AssertionError("Reactive heuristic exceeds .9 clamp");
            System.out.println("PASS actual "+label+" "+name+" pixels="+changed+" max="+maximum);
        }
    }
    public static float[] read(VulkanRenderer renderer,String accessor)throws Exception {
        VulkanResources.Image image;
        try{image=(VulkanResources.Image)VulkanRenderer.class.getMethod(accessor).invoke(renderer);}
        catch(NoSuchMethodException e){throw new AssertionError("Production frames have no actual color-derived reactive/composition masks",e);}
        if(image==null||image.samples!=1||(image.format!=VK_FORMAT_R32_SFLOAT&&image.format!=VK_FORMAT_R8_UNORM))throw new AssertionError("Missing/incompatible mask output");
        renderer.awaitFrame();int bytes=image.format==VK_FORMAT_R8_UNORM?1:4;
        try(var buffer=new VulkanResources.Buffer(renderer.context,(long)image.width*image.height*bytes,VK_BUFFER_USAGE_TRANSFER_DST_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT)) {
            renderer.context.immediate(cmd->{
                VulkanResources.transition(cmd,image.handle,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_ACCESS_MEMORY_WRITE_BIT|VK_ACCESS_MEMORY_READ_BIT,VK_ACCESS_TRANSFER_READ_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
                try(MemoryStack s=MemoryStack.stackPush()) {
                    var copy=VkBufferImageCopy.calloc(1,s);copy.imageSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);copy.imageExtent().set(image.width,image.height,1);vkCmdCopyImageToBuffer(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,buffer.handle,copy);
                    var b=VkBufferMemoryBarrier.calloc(1,s).sType$Default().buffer(buffer.handle).size(VK_WHOLE_SIZE).srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_HOST_READ_BIT).srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED);vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,null,b,null);
                }
                VulkanResources.transition(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_READ_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
            });
            byte[] raw=buffer.read();float[] values=new float[image.width*image.height];if(bytes==4)ByteBuffer.wrap(raw).order(ByteOrder.nativeOrder()).asFloatBuffer().get(values);else for(int i=0;i<raw.length;i++)values[i]=(raw[i]&255)/255f;return values;
        }
    }
}
