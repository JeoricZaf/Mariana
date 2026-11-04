package com.fifthtide.render;

import com.fifthtide.render.vulkan.*;
import java.nio.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_compute_shader;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Native four-cascade FFT using the production spectrum and shader, recorded into caller commands. */
public final class VulkanOcean implements AutoCloseable {
    private final VulkanContext c;
    public VulkanResources.Image displacement,derivatives;
    private VulkanResources.Buffer initial,waves,temporary;
    private VulkanResources.Buffer samples;
    private final float[] surface=new float[4*256*256*4];
    private final CoastField coast;
    private final OceanSurface sampled;
    private boolean samplesPending;
    private float sampleTime,sampleRoughness;
    private float pendingTime,pendingRoughness;
    private int sampleGeneration;
    public float maximumHeight=-.13f;
    private long descriptorLayout,pool,set,layout,pipeline;
    private long displacementBase,derivativesBase;
    private boolean initialized,closed;
    public VulkanOcean(VulkanContext context) {
        this(context,null);
    }
    VulkanOcean(VulkanContext context,CoastField coast) {
        c=context;
        this.coast=coast;sampled=new OceanSurface(surface,coast);
        try(MemoryStack s=MemoryStack.stackPush()) {
            OceanSpectrum spectrum=new OceanSpectrum();
            OceanSpectrum[] presets={new OceanSpectrum(3.5,40,.28),spectrum,new OceanSpectrum(12,300,.68),new OceanSpectrum(20,900,1)};
            float[] strengths={.55f,1,1.4f,1.8f},bank=new float[spectrum.initial.length*4];
            for(int i=0;i<4;i++) {
                float scale=i==1?1:(float)(spectrum.rms()*strengths[i]/presets[i].rms());
                for(int j=0;j<spectrum.initial.length;j++)bank[i*spectrum.initial.length+j]=presets[i].initial[j]*scale;
            }
            initial=buffer(bank);waves=buffer(spectrum.waves);
            temporary=new VulkanResources.Buffer(c,4L*256*256*8*4,VK_BUFFER_USAGE_STORAGE_BUFFER_BIT,VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);
            samples=new VulkanResources.Buffer(c,(long)surface.length*4,VK_BUFFER_USAGE_TRANSFER_DST_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            displacement=image(VK_FORMAT_R32G32B32A32_SFLOAT);derivatives=image(VK_FORMAT_R16G16B16A16_SFLOAT);
            displacementBase=VulkanResources.createView(c,displacement.handle,displacement.format,VK_IMAGE_ASPECT_COLOR_BIT,4,1);
            derivativesBase=VulkanResources.createView(c,derivatives.handle,derivatives.format,VK_IMAGE_ASPECT_COLOR_BIT,4,1);
            var bindings=VkDescriptorSetLayoutBinding.calloc(5,s);
            for(int i=0;i<5;i++)bindings.get(i).binding(i).descriptorType(i<3?VK_DESCRIPTOR_TYPE_STORAGE_BUFFER:VK_DESCRIPTOR_TYPE_STORAGE_IMAGE).descriptorCount(1).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT);
            LongBuffer p=s.mallocLong(1);
            check(vkCreateDescriptorSetLayout(c.device,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(bindings),null,p),"ocean descriptor layout");descriptorLayout=p.get(0);
            var sizes=VkDescriptorPoolSize.calloc(2,s);sizes.get(0).type(VK_DESCRIPTOR_TYPE_STORAGE_BUFFER).descriptorCount(3);sizes.get(1).type(VK_DESCRIPTOR_TYPE_STORAGE_IMAGE).descriptorCount(2);
            check(vkCreateDescriptorPool(c.device,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(1).pPoolSizes(sizes),null,p),"ocean descriptor pool");pool=p.get(0);
            check(vkAllocateDescriptorSets(c.device,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(descriptorLayout)),p),"ocean descriptor set");set=p.get(0);
            var writes=VkWriteDescriptorSet.calloc(5,s);VulkanResources.Buffer[] buffers={initial,waves,temporary};
            for(int i=0;i<5;i++) {
                var write=writes.get(i).sType$Default().dstSet(set).dstBinding(i).descriptorCount(1).descriptorType(i<3?VK_DESCRIPTOR_TYPE_STORAGE_BUFFER:VK_DESCRIPTOR_TYPE_STORAGE_IMAGE);
                if(i<3)write.pBufferInfo(VkDescriptorBufferInfo.calloc(1,s).buffer(buffers[i].handle).offset(0).range(VK_WHOLE_SIZE));
                else write.pImageInfo(VkDescriptorImageInfo.calloc(1,s).imageView(i==3?displacementBase:derivativesBase).imageLayout(VK_IMAGE_LAYOUT_GENERAL));
            }
            vkUpdateDescriptorSets(c.device,writes,null);
            var push=VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT).size(28);
            check(vkCreatePipelineLayout(c.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(descriptorLayout)).pPushConstantRanges(push),null,p),"ocean pipeline layout");layout=p.get(0);
            String source=shaderSource();
            long module=VulkanPipeline.compileModule(c,source,shaderc_glsl_compute_shader,"fft-vulkan.comp");
            try {
                var info=VkComputePipelineCreateInfo.calloc(1,s).sType$Default().layout(layout);
                info.stage().sType$Default().stage(VK_SHADER_STAGE_COMPUTE_BIT).module(module).pName(s.UTF8("main"));
                check(vkCreateComputePipelines(c.device,0,info,null,p),"ocean compute pipeline");pipeline=p.get(0);
            } finally {vkDestroyShaderModule(c.device,module,null);}
        } catch(RuntimeException|Error e){close();throw e;}
    }
    static String shaderSource() {
        return VulkanModel.resource("shaders/fft.comp").readString().replace("#version 430","#version 450")
            .replace("rgba32f,binding=0","rgba32f,binding=3").replace("rgba16f,binding=1","rgba16f,binding=4")
            .replace("uniform int columnPass;\nuniform float time, dt, seaState, choppiness, foamBias, foamDecay;",
                "layout(push_constant) uniform Parameters { int columnPass; float time, dt, seaState, choppiness, foamBias, foamDecay; };");
    }
    /** Call only after the owning frame fence has signalled; mapping adds no GPU wait. */
    public void collectSamples() {
        if(!samplesPending)return;
        ByteBuffer.wrap(samples.read()).order(ByteOrder.nativeOrder()).asFloatBuffer().get(surface);samplesPending=false;
        sampleTime=pendingTime;sampleRoughness=pendingRoughness;sampleGeneration++;
        maximumHeight=sampled.maximumHeight();
    }
    public float height(float x,float z){return sampled.height(x,z,sampleTime,sampleRoughness);}
    public float sampleTime(){return sampleTime;}
    public float sampleRoughness(){return sampleRoughness;}
    public int sampleGeneration(){return sampleGeneration;}
    /** Asynchronous copy; the caller owns the completion fence and calls collectSamples next frame. */
    public void recordSamples(VkCommandBuffer cmd,float time,float roughness) {
        if(samplesPending)throw new IllegalStateException("Previous ocean samples have not been collected");
        barrier(cmd,displacement,0,1,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_ACCESS_SHADER_READ_BIT,VK_ACCESS_TRANSFER_READ_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT);
        try(MemoryStack s=MemoryStack.stackPush()) {
            var copy=VkBufferImageCopy.calloc(1,s);copy.imageSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(4);copy.imageExtent().set(256,256,1);
            vkCmdCopyImageToBuffer(cmd,displacement.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,samples.handle,copy);
            var host=VkMemoryBarrier.calloc(1,s).sType$Default().srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_HOST_READ_BIT);
            vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,host,null,null);
        }
        barrier(cmd,displacement,0,1,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_READ_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT);
        samplesPending=true;pendingTime=time;pendingRoughness=roughness;
    }
    private VulkanResources.Buffer buffer(float[] values) {
        ByteBuffer data=memAlloc(values.length*4);
        try{data.asFloatBuffer().put(values);return VulkanResources.upload(c,data,VK_BUFFER_USAGE_STORAGE_BUFFER_BIT);}finally{memFree(data);}
    }
    private VulkanResources.Image image(int format) {
        try(MemoryStack s=MemoryStack.stackPush()) {
            var props=VkFormatProperties.calloc(s);vkGetPhysicalDeviceFormatProperties(c.physical,format,props);
            int required=VK_FORMAT_FEATURE_STORAGE_IMAGE_BIT|VK_FORMAT_FEATURE_SAMPLED_IMAGE_FILTER_LINEAR_BIT|VK_FORMAT_FEATURE_BLIT_SRC_BIT|VK_FORMAT_FEATURE_BLIT_DST_BIT;
            if((props.optimalTilingFeatures()&required)!=required)throw new IllegalStateException("Ocean format lacks storage/filter/blit support: "+format);
            var result=new VulkanResources.Image(c,256,256,format,VK_IMAGE_USAGE_STORAGE_BIT|VK_IMAGE_USAGE_SAMPLED_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT|VK_IMAGE_USAGE_TRANSFER_DST_BIT,VK_IMAGE_ASPECT_COLOR_BIT,4,9);
            try {
                var sampler=VkSamplerCreateInfo.calloc(s).sType$Default().minFilter(VK_FILTER_LINEAR).magFilter(VK_FILTER_LINEAR).mipmapMode(VK_SAMPLER_MIPMAP_MODE_LINEAR)
                    .addressModeU(VK_SAMPLER_ADDRESS_MODE_REPEAT).addressModeV(VK_SAMPLER_ADDRESS_MODE_REPEAT).addressModeW(VK_SAMPLER_ADDRESS_MODE_REPEAT).maxLod(8).maxAnisotropy(1);
                LongBuffer p=s.mallocLong(1);check(vkCreateSampler(c.device,sampler,null,p),"ocean sampler");result.sampler=p.get(0);return result;
            }catch(RuntimeException|Error e){result.close();throw e;}
        }
    }
    private static void barrier(VkCommandBuffer cmd,VulkanResources.Image image,int base,int levels,int oldLayout,int next,int from,int to,int srcStage,int dstStage) {
        try(MemoryStack s=MemoryStack.stackPush()) {
            var b=VkImageMemoryBarrier.calloc(1,s).sType$Default().image(image.handle).oldLayout(oldLayout).newLayout(next).srcAccessMask(from).dstAccessMask(to)
                .srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED);
            b.subresourceRange().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).baseMipLevel(base).levelCount(levels).layerCount(4);
            vkCmdPipelineBarrier(cmd,srcStage,dstStage,0,null,null,b);
        }
    }
    /** Ends with every mip shader-readable; no submission, readback or device-idle wait here. */
    public void record(VkCommandBuffer cmd,float time,float dt,float roughness) {
        if(closed)throw new IllegalStateException("Ocean closed");
        if(!Float.isFinite(time)||!Float.isFinite(dt)||!Float.isFinite(roughness)||dt<0)throw new IllegalArgumentException("Invalid ocean step");
        try(MemoryStack s=MemoryStack.stackPush()) {
            for(var image:new VulkanResources.Image[]{displacement,derivatives}) {
                barrier(cmd,image,0,9,initialized?VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL:VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_GENERAL,
                    initialized?VK_ACCESS_SHADER_READ_BIT:0,VK_ACCESS_SHADER_READ_BIT|VK_ACCESS_SHADER_WRITE_BIT|VK_ACCESS_TRANSFER_WRITE_BIT,
                    initialized?VK_PIPELINE_STAGE_ALL_COMMANDS_BIT:VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT|VK_PIPELINE_STAGE_TRANSFER_BIT);
                if(!initialized) {
                    var range=VkImageSubresourceRange.calloc(1,s).aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).levelCount(1).layerCount(4);
                    vkCmdClearColorImage(cmd,image.handle,VK_IMAGE_LAYOUT_GENERAL,VkClearColorValue.calloc(s),range);
                    barrier(cmd,image,0,1,VK_IMAGE_LAYOUT_GENERAL,VK_IMAGE_LAYOUT_GENERAL,VK_ACCESS_TRANSFER_WRITE_BIT,VK_ACCESS_SHADER_READ_BIT|VK_ACCESS_SHADER_WRITE_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT);
                }
            }
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,pipeline);
            vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,layout,0,s.longs(set),null);
            ByteBuffer parameters=s.malloc(28).order(ByteOrder.nativeOrder());
            float r=Math.max(0,Math.min(1,roughness)),whitecaps=.2f+r*.8f,wind=OceanSpectrum.wind(r);
            for(int pass=0;pass<2;pass++) {
                parameters.clear().putInt(pass).putFloat(time).putFloat(Math.min(dt,.1f)).putFloat(r*3).putFloat(.75f+r*.45f)
                    .putFloat(.5f+.16f*whitecaps+.01f*Math.max(-5,Math.min(12,wind-7))).putFloat(.6f-.35f*whitecaps).flip();
                vkCmdPushConstants(cmd,layout,VK_SHADER_STAGE_COMPUTE_BIT,0,parameters);vkCmdDispatch(cmd,256,4,1);
                var memory=VkMemoryBarrier.calloc(1,s).sType$Default().srcAccessMask(VK_ACCESS_SHADER_WRITE_BIT).dstAccessMask(VK_ACCESS_SHADER_READ_BIT|VK_ACCESS_SHADER_WRITE_BIT);
                vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,0,memory,null,null);
            }
            for(var image:new VulkanResources.Image[]{displacement,derivatives})VulkanResources.generateMips(cmd,image,VK_ACCESS_SHADER_WRITE_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT);
            initialized=true;
        }
    }
    /** Explicit verification readback only. The production recorder never waits for the GPU. */
    public float[][] readFields() {
        if(!initialized)throw new IllegalStateException("No completed ocean frame");
        float[][] fields=new float[2][];int index=0;
        for(var image:new VulkanResources.Image[]{displacement,derivatives}) {
            int bytes=image==displacement?4:2;
            try(var readback=new VulkanResources.Buffer(c,4L*256*256*4*bytes,VK_BUFFER_USAGE_TRANSFER_DST_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT)) {
                c.immediate(cmd->{
                    barrier(cmd,image,0,1,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_ACCESS_SHADER_READ_BIT,VK_ACCESS_TRANSFER_READ_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT);
                    try(MemoryStack s=MemoryStack.stackPush()) {
                        var copy=VkBufferImageCopy.calloc(1,s);copy.imageSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(4);copy.imageExtent().set(256,256,1);
                        vkCmdCopyImageToBuffer(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,readback.handle,copy);
                        var host=VkMemoryBarrier.calloc(1,s).sType$Default().srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_HOST_READ_BIT);
                        vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,host,null,null);
                    }
                    barrier(cmd,image,0,1,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_READ_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT);
                });
                ByteBuffer data=ByteBuffer.wrap(readback.read()).order(ByteOrder.nativeOrder());float[] output=new float[4*256*256*4];
                for(int i=0;i<output.length;i++)output[i]=bytes==4?data.getFloat():half(data.getShort());fields[index++]=output;
            }
        }
        return fields;
    }
    private static float half(short bits) {
        int h=Short.toUnsignedInt(bits),sign=(h&0x8000)<<16,exponent=(h>>>10)&31,mantissa=h&1023;
        if(exponent==0)return (h&0x8000)==0?Math.scalb((float)mantissa,-24):-Math.scalb((float)mantissa,-24);
        return Float.intBitsToFloat(sign|((exponent==31?255:exponent+112)<<23)|(mantissa<<13));
    }
    @Override public void close() {
        if(closed)return;closed=true;
        if(pipeline!=0)vkDestroyPipeline(c.device,pipeline,null);if(layout!=0)vkDestroyPipelineLayout(c.device,layout,null);
        if(pool!=0)vkDestroyDescriptorPool(c.device,pool,null);if(descriptorLayout!=0)vkDestroyDescriptorSetLayout(c.device,descriptorLayout,null);
        if(displacementBase!=0)vkDestroyImageView(c.device,displacementBase,null);if(derivativesBase!=0)vkDestroyImageView(c.device,derivativesBase,null);
        if(displacement!=null)displacement.close();if(derivatives!=null)derivatives.close();
        if(temporary!=null)temporary.close();if(waves!=null)waves.close();if(initial!=null)initial.close();
        if(samples!=null)samples.close();
    }
}
