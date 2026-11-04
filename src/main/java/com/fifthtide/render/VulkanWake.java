package com.fifthtide.render;

import com.fifthtide.render.vulkan.*;
import java.nio.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.system.MemoryUtil.*;

/** Production WakeSim compute, with fence-owned CPU sampling and shared event generation. */
public final class VulkanWake extends WakeEvents implements AutoCloseable {
    private final VulkanContext c;
    private VulkanResources.Buffer state,tmp,input,samples;
    public VulkanResources.Image texture;
    private VulkanCompute compute;
    private boolean initialized,pending;
    private float recordedTime=Float.NaN;
    private final float[] height=new float[512*512];
    public VulkanWake(VulkanContext c) {
        this.c=c;
        try {
            state=new VulkanResources.Buffer(c,512L*512*16,VK_BUFFER_USAGE_STORAGE_BUFFER_BIT|VK_BUFFER_USAGE_TRANSFER_DST_BIT,VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);
            tmp=new VulkanResources.Buffer(c,512L*512*8,VK_BUFFER_USAGE_STORAGE_BUFFER_BIT,VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);
            input=new VulkanResources.Buffer(c,128,VK_BUFFER_USAGE_STORAGE_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            samples=new VulkanResources.Buffer(c,512L*512*16,VK_BUFFER_USAGE_TRANSFER_DST_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            texture=VulkanResources.sampledImage(c,512,512,VK_FORMAT_R32G32B32A32_SFLOAT,VK_IMAGE_USAGE_STORAGE_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT|VK_IMAGE_USAGE_TRANSFER_DST_BIT,1,10,false);
            String source=shaderSource();
            compute=new VulkanCompute(c,"wake-vulkan.comp",source,20,new VulkanResources.Buffer[]{state,tmp,input},texture);
        }catch(RuntimeException|Error e){close();throw e;}
    }
    static String shaderSource() {
        return VulkanModel.resource("shaders/wake.comp").readString().replace("#version 430","#version 450")
            .replace("rgba32f,binding=0","rgba32f,binding=3")
            .replace("uniform int pass;\nuniform float dt, hullPressure, startup;\nuniform vec4 impulses[8];",
                "layout(push_constant) uniform Parameters { int pass; float dt, hullPressure, startup, impulseScale; };\nlayout(std430,binding=2) readonly buffer Impulses { vec4 impulses[]; };")
            .replace("impulses[j].z*exp", "impulses[j].z*impulseScale*exp");
    }
    public void collectSamples() {
        if(!pending)return;
        FloatBuffer data=ByteBuffer.wrap(samples.read()).order(ByteOrder.nativeOrder()).asFloatBuffer();
        for(int i=0;i<height.length;i++)height[i]=data.get(i*4);pending=false;
    }
    public float height(float x,float z) {
        float u=x/.4f+255.5f,v=z/.4f+255.5f;if(u<0||v<0||u>=511||v>=511)return 0;
        int a=(int)u,b=(int)v;float fx=u-a,fz=v-b;
        return (height[b*512+a]*(1-fx)+height[b*512+a+1]*fx)*(1-fz)+(height[(b+1)*512+a]*(1-fx)+height[(b+1)*512+a+1]*fx)*fz;
    }
    /** Call after the frame fence, before recording/submission; no per-frame transfer submission. */
    public void prepare(SceneState scene,float dt) {
        if(!updateEvents(scene))java.util.Arrays.fill(impulses,0);
        float stepDt=Math.min(.1f,Math.max(0,dt))/Math.max(1,(int)Math.ceil(Math.min(.1f,dt)*60));
        for(int i=2;i<impulses.length;i+=4)impulses[i]*=stepDt>0?(1/60f)/stepDt:0;
        try(MemoryStack s=MemoryStack.stackPush()){ByteBuffer data=s.malloc(128);data.asFloatBuffer().put(impulses);input.write(data);}
    }
    public void record(VkCommandBuffer cmd,SceneState scene,float dt,float seaHeight) {
        if(initialized&&scene.time==recordedTime)return;
        try(MemoryStack s=MemoryStack.stackPush()) {
            VulkanResources.imageBarrier(cmd,texture,0,10,initialized?VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL:VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_GENERAL,initialized?VK_ACCESS_SHADER_READ_BIT:0,VK_ACCESS_SHADER_WRITE_BIT,initialized?VK_PIPELINE_STAGE_ALL_COMMANDS_BIT:VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT);
            if(!initialized) {
                vkCmdFillBuffer(cmd,state.handle,0,VK_WHOLE_SIZE,0);
                var memory=VkMemoryBarrier.calloc(1,s).sType$Default().srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_SHADER_READ_BIT|VK_ACCESS_SHADER_WRITE_BIT);
                vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,0,memory,null,null);
            }
            int steps=Math.max(1,(int)Math.ceil(Math.min(.1f,dt)*60));float stepDt=Math.min(.1f,Math.max(0,dt))/steps;
            ByteBuffer params=s.malloc(20);
            for(int step=0;step<steps;step++)for(int pass=0;pass<3;pass++) {
                params.clear().putInt(pass).putFloat(stepDt).putFloat(Math.max(.05f,Math.min(.65f,.2f+seaHeight))).putFloat(Math.min(1,Math.max(0,scene.time*.5f))).putFloat(step==0?1:0).flip();
                compute.record(cmd,params,512,1,1);
                var memory=VkMemoryBarrier.calloc(1,s).sType$Default().srcAccessMask(VK_ACCESS_SHADER_WRITE_BIT).dstAccessMask(VK_ACCESS_SHADER_READ_BIT|VK_ACCESS_SHADER_WRITE_BIT);
                vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,0,memory,null,null);
            }
            VulkanResources.generateMips(cmd,texture,VK_ACCESS_SHADER_WRITE_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT);
            VulkanResources.imageBarrier(cmd,texture,0,1,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_ACCESS_SHADER_READ_BIT,VK_ACCESS_TRANSFER_READ_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT);
            var copy=VkBufferImageCopy.calloc(1,s);copy.imageSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);copy.imageExtent().set(512,512,1);
            vkCmdCopyImageToBuffer(cmd,texture.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,samples.handle,copy);
            var host=VkMemoryBarrier.calloc(1,s).sType$Default().srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_HOST_READ_BIT);
            vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,host,null,null);
            VulkanResources.imageBarrier(cmd,texture,0,1,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_READ_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT);
            pending=initialized=true;recordedTime=scene.time;
        }
    }
    @Override public void close(){if(compute!=null)compute.close();if(texture!=null)texture.close();if(samples!=null)samples.close();if(input!=null)input.close();if(tmp!=null)tmp.close();if(state!=null)state.close();}
}
