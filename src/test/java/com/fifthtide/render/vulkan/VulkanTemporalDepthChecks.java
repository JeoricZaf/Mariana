package com.fifthtide.render.vulkan;

import com.badlogic.gdx.math.Matrix4;
import java.awt.image.BufferedImage;
import java.nio.*;
import java.util.List;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;

/** Explicit CPU-driver-only checks of actual final world/foreground depth, not invented inputs. */
public final class VulkanTemporalDepthChecks {
    public static void main(String[] args)throws Exception {
        VulkanSoftwareChecks.requireCpuDriver();
        try(var c=new VulkanContext(256,192,false)) {
            int errors=c.validationErrors;
            for(int samples:new int[]{0,4})try(var renderer=new VulkanRenderer(c,samples)) {
                software(renderer);
            }
            if(c.validationErrors!=errors)throw new AssertionError("Temporal depth API/sync errors: "+c.validationMessages);
            System.out.println("PASS final post-water/foreground depth, single/MSAA, frozen repeat/retirement; validation="+c.validationEnabled+" pre-existing loader errors="+errors);
        }
    }
    static void software(VulkanRenderer renderer)throws Exception {
        java.lang.reflect.Method depth;
        try{depth=VulkanRenderer.class.getMethod("temporalDepth");}
        catch(NoSuchMethodException e){throw new AssertionError("Production renderer discards final post-water depth at foreground clear",e);}
        try(var texture=VulkanResources.texture(renderer.context,new BufferedImage(1,1,BufferedImage.TYPE_INT_RGB));
            var mesh=new VulkanResources.Mesh(renderer.context,new float[]{-.9f,-.8f,0,0,0,1,0,0, .9f,-.8f,0,0,0,1,1,0, 0,.9f,0,0,0,1,.5f,1},new int[]{0,1,2})) {
            long set=renderer.texture(texture);
            try {
                var world=new VulkanRenderer.Draw(mesh,set,new Matrix4().translate(0,0,-.6f),new Matrix4(),1,1,1,1,false);
                var held=new VulkanRenderer.Draw(mesh,set,new Matrix4().translate(0,0,.6f).scale(.45f,.45f,1),new Matrix4(),1,1,1,1,false).inForeground();
                renderer.render(List.of(world),true);float[] base=read(renderer,(VulkanResources.Image)depth.invoke(renderer));
                renderer.render(List.of(world,held),true);float[] composed=read(renderer,(VulkanResources.Image)depth.invoke(renderer));
                int foreground=0,preserved=0;
                for(int i=0;i<base.length;i++) {
                    if(Math.abs(composed[i]-.8f)<.0001f){foreground++;if(Math.abs(base[i]-.2f)>.0001f)throw new AssertionError("Fixture foreground not over original world");}
                    else if(Math.abs(base[i]-.2f)<.0001f&&Math.abs(composed[i]-base[i])<.0001f)preserved++;
                    else if(!Float.isFinite(composed[i])||composed[i]<0||composed[i]>1)throw new AssertionError("Invalid final depth");
                }
                if(foreground<100||preserved<1000)throw new AssertionError("Depth erased or foreground incorrectly MIN-composed: "+foreground+" / "+preserved);
                renderer.render(List.of(world,held),true);
                if(!java.util.Arrays.equals(composed,read(renderer,(VulkanResources.Image)depth.invoke(renderer))))throw new AssertionError("Frozen depth advanced");
                renderer.render(List.of(world),true);
                if(!java.util.Arrays.equals(base,read(renderer,(VulkanResources.Image)depth.invoke(renderer))))throw new AssertionError("Stale foreground depth survived retirement");
                System.out.println("PASS temporal depth samples="+renderer.samples+" foreground="+foreground+" preserved world="+preserved);
            }finally{renderer.releaseTexture(set);}
        }
    }
    private static float[] read(VulkanRenderer renderer,VulkanResources.Image image) {
        if(image==null||image.format!=VK_FORMAT_R32_SFLOAT||image.samples!=1||image.width!=renderer.worldWidth()||image.height!=renderer.worldHeight())throw new AssertionError("Temporal depth contract");
        renderer.awaitFrame();
        try(var buffer=new VulkanResources.Buffer(renderer.context,(long)image.width*image.height*4,VK_BUFFER_USAGE_TRANSFER_DST_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT)) {
            renderer.context.immediate(cmd->{
                VulkanResources.transition(cmd,image.handle,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_ACCESS_SHADER_READ_BIT|VK_ACCESS_SHADER_WRITE_BIT,VK_ACCESS_TRANSFER_READ_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
                try(MemoryStack s=MemoryStack.stackPush()) {
                    var copy=VkBufferImageCopy.calloc(1,s);copy.imageSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);copy.imageExtent().set(image.width,image.height,1);vkCmdCopyImageToBuffer(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,buffer.handle,copy);
                    var barrier=VkBufferMemoryBarrier.calloc(1,s).sType$Default().buffer(buffer.handle).size(VK_WHOLE_SIZE).srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_HOST_READ_BIT).srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED);
                    vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,null,barrier,null);
                }
                VulkanResources.transition(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_READ_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
            });
            float[] result=new float[image.width*image.height];ByteBuffer.wrap(buffer.read()).order(ByteOrder.nativeOrder()).asFloatBuffer().get(result);return result;
        }
    }
}
