package com.fifthtide.render.vulkan;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.GdxNativesLoader;
import java.awt.image.BufferedImage;
import java.nio.*;
import java.util.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;

/** Actual rigid/camera motion rendered through production commands; explicit CPU ICD only. */
public final class VulkanMotionChecks {
    public static void main(String[] args)throws Exception {
        VulkanSoftwareChecks.requireCpuDriver();GdxNativesLoader.load();
        try(var c=new VulkanContext(256,192,false);var renderer=new VulkanRenderer(c)) {
            int errors=c.validationErrors;software(renderer);
            if(c.validationErrors!=errors)throw new AssertionError("Motion API/sync errors: "+c.validationMessages);
            System.out.println("PASS actual rigid/camera/reset/frozen motion; validation="+c.validationEnabled+" pre-existing loader errors="+errors);
        }
    }
    static void software(VulkanRenderer renderer)throws Exception {
        java.lang.reflect.Method output;
        try{output=VulkanRenderer.class.getMethod("temporalMotion");}catch(NoSuchMethodException e){throw new AssertionError("Production frames have no motion target",e);}
        try(var texture=VulkanResources.texture(renderer.context,new BufferedImage(1,1,BufferedImage.TYPE_INT_RGB));
            var mesh=new VulkanResources.Mesh(renderer.context,new float[]{-.5f,-.5f,0,0,0,1,0,0, .5f,-.5f,0,0,0,1,1,0, 0,.5f,0,0,0,1,.5f,1},new int[]{0,1,2},true)) {
            long set=renderer.texture(texture);var camera=new PerspectiveCamera(60,renderer.width,renderer.height);camera.near=.08f;camera.far=100;camera.position.set(0,0,2);camera.lookAt(0,0,0);camera.update();
            var frames=new VulkanFrameHistory();var objects=new VulkanObjectHistory();
            class Pass implements VulkanRenderer.WorldPass {
                VulkanFrameHistory.Frame frame;VulkanObjectHistory.Frame poses;
                public void prepare(VkCommandBuffer cmd){}public void sky(VkCommandBuffer cmd){}public void capture(VkCommandBuffer cmd,long color,long depth,int w,int h){}public void water(VkCommandBuffer cmd){}
                public VulkanFrameHistory.Frame temporalFrame(){return frame;}public VulkanObjectHistory.Frame objectFrame(){return poses;}
                public void submitted(){frames.submitted(frame);objects.submitted(poses);}
            }
            var pass=new Pass();renderer.worldPass=pass;
            try {
                float[] moving=null;
                for(int step=1;step<=6;step++) {
                    if(step==3){camera.position.x+=.1f;camera.update();}if(step==4)frames.invalidate();
                    if(step==5)mesh.updateVertices(new float[]{-.5f,-.5f,0,0,0,1,0,0, .5f,-.5f,0,0,0,1,1,0, .3f,.5f,0,0,0,1,.5f,1});
                    var model=new Matrix4().translate(step>=2?.15f:0,0,0);
                    var draw=new VulkanRenderer.Draw(mesh,set,new Matrix4(camera.combined).mul(model),new Matrix4(),1,1,1,1,false).identified("triangle");
                    pass.frame=frames.prepare(step,0,step/60f,1/60f,camera,renderer.worldWidth(),renderer.worldHeight(),renderer.width,renderer.height,renderer.generation);
                    pass.poses=objects.prepare(step,pass.frame.reset(),List.of(new VulkanObjectHistory.Input(draw.historyKey(),draw.mvp(),false)));
                    renderer.render(List.of(draw),true);float[] data=read(renderer,(VulkanResources.Image)output.invoke(renderer));
                    int nonzero=0;for(int i=0;i<data.length;i+=2){if(!Float.isFinite(data[i])||!Float.isFinite(data[i+1]))throw new AssertionError("Non-finite motion");if(Math.abs(data[i])+Math.abs(data[i+1])>.00001f){nonzero++;if(step==2&&(data[i]>=0||Math.abs(data[i+1])>.00001f))throw new AssertionError("Wrong previous-minus-current UV motion");}}
                    if((step==1||step==4||step==6)&&nonzero!=0)throw new AssertionError("Reset/stopped deformation leaves old motion: "+nonzero);
                    if((step==2||step==3||step==5)&&nonzero<100)throw new AssertionError("Object/camera/deformation motion absent at step "+step+": "+nonzero);
                    if(step==3&&(Math.abs(data[0])+Math.abs(data[1])>.00001f))throw new AssertionError("Camera translation incorrectly moves infinite sky");
                    renderer.render(List.of(draw),true);if(!Arrays.equals(data,read(renderer,(VulkanResources.Image)output.invoke(renderer))))throw new AssertionError("Frozen capture changed motion history");
                    if(step==2)moving=data;System.out.println("PASS production motion step="+step+" moving pixels="+nonzero);
                }
                if(moving==null)throw new AssertionError("No moving frame");
            }finally{renderer.worldPass=null;renderer.releaseTexture(set);}
        }
    }
    public static float[] read(VulkanRenderer renderer,VulkanResources.Image image) {
        if(image==null||image.format!=VK_FORMAT_R32G32_SFLOAT||image.samples!=1)throw new AssertionError("Motion target contract");renderer.awaitFrame();
        try(var buffer=new VulkanResources.Buffer(renderer.context,(long)image.width*image.height*8,VK_BUFFER_USAGE_TRANSFER_DST_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT)) {
            renderer.context.immediate(cmd->{
                VulkanResources.transition(cmd,image.handle,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_ACCESS_SHADER_READ_BIT|VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT,VK_ACCESS_TRANSFER_READ_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
                try(MemoryStack s=MemoryStack.stackPush()) {
                    var copy=VkBufferImageCopy.calloc(1,s);copy.imageSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);copy.imageExtent().set(image.width,image.height,1);vkCmdCopyImageToBuffer(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,buffer.handle,copy);
                    var barrier=VkBufferMemoryBarrier.calloc(1,s).sType$Default().buffer(buffer.handle).size(VK_WHOLE_SIZE).srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_HOST_READ_BIT).srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED);vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,null,barrier,null);
                }
                VulkanResources.transition(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_READ_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
            });
            float[] result=new float[image.width*image.height*2];ByteBuffer.wrap(buffer.read()).order(ByteOrder.nativeOrder()).asFloatBuffer().get(result);return result;
        }
    }
}
