package com.fifthtide.render.vulkan;

import java.awt.image.BufferedImage;
import java.nio.*;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.vulkan.VK10.*;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Owned Vulkan allocations; staging and image layout transitions never touch OpenGL. */
public final class VulkanResources {
    private VulkanResources() { }
    public static final class Buffer implements AutoCloseable {
        public final VulkanContext context;
        public long handle, memory;
        public final long size;
        public Buffer(VulkanContext c,long size,int usage,int flags) {
            context=c;this.size=size;
            try(MemoryStack s=MemoryStack.stackPush()) {
                LongBuffer out=s.mallocLong(1);
                var info=VkBufferCreateInfo.calloc(s).sType$Default().size(size).usage(usage).sharingMode(VK_SHARING_MODE_EXCLUSIVE);
                check(vkCreateBuffer(c.device,info,null,out),"create buffer");handle=out.get(0);
                var req=VkMemoryRequirements.calloc(s);vkGetBufferMemoryRequirements(c.device,handle,req);
                var alloc=VkMemoryAllocateInfo.calloc(s).sType$Default().allocationSize(req.size()).memoryTypeIndex(c.memoryType(req.memoryTypeBits(),flags));
                check(vkAllocateMemory(c.device,alloc,null,out),"allocate buffer memory");memory=out.get(0);
                check(vkBindBufferMemory(c.device,handle,memory,0),"bind buffer memory");
            }catch(RuntimeException|Error e){close();throw e;}
        }
        public void write(ByteBuffer bytes) {
            if(bytes.remaining()>size)throw new IllegalArgumentException("Buffer overflow");
            try(MemoryStack s=MemoryStack.stackPush()) {PointerBuffer p=s.mallocPointer(1);check(vkMapMemory(context.device,memory,0,size,0,p),"map buffer");
                try{memCopy(memAddress(bytes),p.get(0),bytes.remaining());}finally{vkUnmapMemory(context.device,memory);}}
        }
        public byte[] read() {
            byte[] bytes=new byte[Math.toIntExact(size)];
            try(MemoryStack s=MemoryStack.stackPush()){PointerBuffer p=s.mallocPointer(1);check(vkMapMemory(context.device,memory,0,size,0,p),"map readback");
                try{memByteBuffer(p.get(0),bytes.length).get(bytes);}finally{vkUnmapMemory(context.device,memory);}}
            return bytes;
        }
        @Override public void close(){if(handle!=0){vkDestroyBuffer(context.device,handle,null);handle=0;}if(memory!=0){vkFreeMemory(context.device,memory,null);memory=0;}}
    }
    public static Buffer upload(VulkanContext c,ByteBuffer data,int usage) {
        try(Buffer staging=new Buffer(c,data.remaining(),VK_BUFFER_USAGE_TRANSFER_SRC_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT)) {
            staging.write(data);Buffer gpu=new Buffer(c,data.remaining(),usage|VK_BUFFER_USAGE_TRANSFER_DST_BIT,VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);
            try{c.immediate(cmd->{try(MemoryStack s=MemoryStack.stackPush()) {var copy=VkBufferCopy.calloc(1,s).size(data.remaining());vkCmdCopyBuffer(cmd,staging.handle,gpu.handle,copy);
                var barrier=VkBufferMemoryBarrier.calloc(1,s).sType$Default().srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT)
                    .dstAccessMask((usage&VK_BUFFER_USAGE_STORAGE_BUFFER_BIT)!=0?VK_ACCESS_SHADER_READ_BIT:VK_ACCESS_VERTEX_ATTRIBUTE_READ_BIT|VK_ACCESS_INDEX_READ_BIT).srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED)
                    .buffer(gpu.handle).offset(0).size(VK_WHOLE_SIZE);
                vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,(usage&VK_BUFFER_USAGE_STORAGE_BUFFER_BIT)!=0?VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT|VK_PIPELINE_STAGE_VERTEX_SHADER_BIT:VK_PIPELINE_STAGE_VERTEX_INPUT_BIT,0,null,barrier,null);
            }});return gpu;}catch(RuntimeException|Error e){gpu.close();throw e;}
        }
    }
    public static final class Image implements AutoCloseable {
        public final VulkanContext context;
        public final int width,height,format,layers,levels,usage,samples;
        public long handle,memory,view,sampler;
        public Image(VulkanContext c,int w,int h,int format,int usage,int aspect) {
            this(c,w,h,format,usage,aspect,1,1);
        }
        public Image(VulkanContext c,int w,int h,int format,int usage,int aspect,int layers,int levels) {
            this(c,w,h,format,usage,aspect,layers,levels,VK_SAMPLE_COUNT_1_BIT);
        }
        public Image(VulkanContext c,int w,int h,int format,int usage,int aspect,int layers,int levels,int samples) {
            if(w<=0||h<=0||layers<=0||levels<=0||levels>32-Integer.numberOfLeadingZeros(Math.max(w,h)))throw new IllegalArgumentException("Invalid image extent/layers/mips");
            if(samples<=0||Integer.bitCount(samples)!=1||samples>64||samples>1&&levels!=1)throw new IllegalArgumentException("Invalid image sample count");
            context=c;width=w;height=h;this.format=format;this.layers=layers;this.levels=levels;this.usage=usage;this.samples=samples;
            try(MemoryStack s=MemoryStack.stackPush()) {
                var info=VkImageCreateInfo.calloc(s).sType$Default().imageType(VK_IMAGE_TYPE_2D).format(format).mipLevels(levels).arrayLayers(layers)
                    .samples(samples).tiling(VK_IMAGE_TILING_OPTIMAL).usage(usage).sharingMode(VK_SHARING_MODE_EXCLUSIVE).initialLayout(VK_IMAGE_LAYOUT_UNDEFINED);
                info.extent().set(w,h,1);LongBuffer p=s.mallocLong(1);check(vkCreateImage(c.device,info,null,p),"create image");handle=p.get(0);
                var req=VkMemoryRequirements.calloc(s);vkGetImageMemoryRequirements(c.device,handle,req);
                var alloc=VkMemoryAllocateInfo.calloc(s).sType$Default().allocationSize(req.size()).memoryTypeIndex(c.memoryType(req.memoryTypeBits(),VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT));
                check(vkAllocateMemory(c.device,alloc,null,p),"allocate image");memory=p.get(0);check(vkBindImageMemory(c.device,handle,memory,0),"bind image");
                view=createView(c,handle,format,aspect,layers,levels);
            }catch(RuntimeException|Error e){close();throw e;}
        }
        @Override public void close(){if(sampler!=0){vkDestroySampler(context.device,sampler,null);sampler=0;}if(view!=0){vkDestroyImageView(context.device,view,null);view=0;}
            if(handle!=0){vkDestroyImage(context.device,handle,null);handle=0;}if(memory!=0){vkFreeMemory(context.device,memory,null);memory=0;}}
    }
    public static long createView(VulkanContext c,long image,int format,int aspect) {
        return createView(c,image,format,aspect,1,1);
    }
    public static Image sampledImage(VulkanContext c,int w,int h,int format,int usage,int layers,int levels,boolean repeat) {
        Image image=new Image(c,w,h,format,usage|VK_IMAGE_USAGE_SAMPLED_BIT,VK_IMAGE_ASPECT_COLOR_BIT,layers,levels);
        try(MemoryStack s=MemoryStack.stackPush()) {
            var info=VkSamplerCreateInfo.calloc(s).sType$Default().magFilter(VK_FILTER_LINEAR).minFilter(VK_FILTER_LINEAR).mipmapMode(VK_SAMPLER_MIPMAP_MODE_LINEAR)
                .addressModeU(repeat?VK_SAMPLER_ADDRESS_MODE_REPEAT:VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
                .addressModeV(repeat?VK_SAMPLER_ADDRESS_MODE_REPEAT:VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
                .addressModeW(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).maxLod(levels-1).maxAnisotropy(1);
            LongBuffer p=s.mallocLong(1);check(vkCreateSampler(c.device,info,null,p),"image sampler");image.sampler=p.get(0);return image;
        }catch(RuntimeException|Error e){image.close();throw e;}
    }
    public static Image floatTexture(VulkanContext c,int width,int height,float[] data) {
        if(data.length!=width*height*4)throw new IllegalArgumentException("RGBA float texture size mismatch");
        ByteBuffer bytes=memAlloc(data.length*4);
        try(Buffer staging=new Buffer(c,bytes.capacity(),VK_BUFFER_USAGE_TRANSFER_SRC_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT)) {
            bytes.asFloatBuffer().put(data);staging.write(bytes);
            Image image=sampledImage(c,width,height,VK_FORMAT_R32G32B32A32_SFLOAT,VK_IMAGE_USAGE_TRANSFER_DST_BIT,1,1,false);
            try{c.immediate(cmd->{
                transition(cmd,image.handle,VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,0,VK_ACCESS_TRANSFER_WRITE_BIT,VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
                try(MemoryStack s=MemoryStack.stackPush()) {
                    var copy=VkBufferImageCopy.calloc(1,s);copy.imageSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);copy.imageExtent().set(width,height,1);
                    vkCmdCopyBufferToImage(cmd,staging.handle,image.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,copy);
                }
                transition(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_WRITE_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
            });return image;}catch(RuntimeException|Error e){image.close();throw e;}
        }finally{memFree(bytes);}
    }
    public static long createView(VulkanContext c,long image,int format,int aspect,int layers,int levels) {
        try(MemoryStack s=MemoryStack.stackPush()){var info=VkImageViewCreateInfo.calloc(s).sType$Default().image(image).viewType(layers==1?VK_IMAGE_VIEW_TYPE_2D:VK_IMAGE_VIEW_TYPE_2D_ARRAY).format(format);
            info.subresourceRange().aspectMask(aspect).baseMipLevel(0).levelCount(levels).baseArrayLayer(0).layerCount(layers);
            LongBuffer p=s.mallocLong(1);check(vkCreateImageView(c.device,info,null,p),"create image view");return p.get(0);}
    }
    public static void transition(VkCommandBuffer cmd,long image,int oldLayout,int newLayout,int srcAccess,int dstAccess,int srcStage,int dstStage,int aspect) {
        try(MemoryStack s=MemoryStack.stackPush()){var b=VkImageMemoryBarrier.calloc(1,s).sType$Default().oldLayout(oldLayout).newLayout(newLayout)
            .srcAccessMask(srcAccess).dstAccessMask(dstAccess).srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).image(image);
            b.subresourceRange().aspectMask(aspect).levelCount(1).layerCount(1);vkCmdPipelineBarrier(cmd,srcStage,dstStage,0,null,null,b);}
    }
    public static void imageBarrier(VkCommandBuffer cmd,Image image,int base,int levels,int oldLayout,int next,int from,int to,int srcStage,int dstStage) {
        try(MemoryStack s=MemoryStack.stackPush()) {
            var barrier=VkImageMemoryBarrier.calloc(1,s).sType$Default().image(image.handle).oldLayout(oldLayout).newLayout(next).srcAccessMask(from).dstAccessMask(to)
                .srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED);
            barrier.subresourceRange().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).baseMipLevel(base).levelCount(levels).layerCount(image.layers);
            vkCmdPipelineBarrier(cmd,srcStage,dstStage,0,null,null,barrier);
        }
    }
    /** Base and uninitialized lower mips start GENERAL; all levels finish shader-readable. */
    public static void generateMips(VkCommandBuffer cmd,Image image,int sourceAccess,int sourceStage) {
        imageBarrier(cmd,image,0,1,VK_IMAGE_LAYOUT_GENERAL,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,sourceAccess,VK_ACCESS_TRANSFER_READ_BIT,sourceStage,VK_PIPELINE_STAGE_TRANSFER_BIT);
        try(MemoryStack s=MemoryStack.stackPush()) {
            for(int level=1;level<image.levels;level++) {
                imageBarrier(cmd,image,level,1,VK_IMAGE_LAYOUT_GENERAL,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,0,VK_ACCESS_TRANSFER_WRITE_BIT,VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT);
                var blit=VkImageBlit.calloc(1,s);blit.srcSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).mipLevel(level-1).layerCount(image.layers);
                blit.dstSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).mipLevel(level).layerCount(image.layers);
                blit.srcOffsets(1).set(Math.max(1,image.width>>(level-1)),Math.max(1,image.height>>(level-1)),1);
                blit.dstOffsets(1).set(Math.max(1,image.width>>level),Math.max(1,image.height>>level),1);
                vkCmdBlitImage(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,image.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,blit,VK_FILTER_LINEAR);
                imageBarrier(cmd,image,level,1,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_ACCESS_TRANSFER_WRITE_BIT,VK_ACCESS_TRANSFER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT);
            }
        }
        imageBarrier(cmd,image,0,image.levels,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_READ_BIT|VK_ACCESS_TRANSFER_WRITE_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT);
    }
    /** Publish a completed simulation field without overwriting the field sampled by this frame. */
    public static void copySampled(VkCommandBuffer cmd,Image source,Image destination) {
        if(source.width!=destination.width||source.height!=destination.height||source.format!=destination.format||source.layers!=destination.layers||source.levels!=destination.levels)throw new IllegalArgumentException("Field copy mismatch");
        imageBarrier(cmd,source,0,source.levels,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_ACCESS_SHADER_READ_BIT,VK_ACCESS_TRANSFER_READ_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT);
        imageBarrier(cmd,destination,0,destination.levels,VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,0,VK_ACCESS_TRANSFER_WRITE_BIT,VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT);
        try(MemoryStack s=MemoryStack.stackPush()) {
            var copies=VkImageCopy.calloc(source.levels,s);
            for(int i=0;i<source.levels;i++){var copy=copies.get(i);copy.srcSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).mipLevel(i).layerCount(source.layers);copy.dstSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).mipLevel(i).layerCount(source.layers);copy.extent().set(Math.max(1,source.width>>i),Math.max(1,source.height>>i),1);}
            vkCmdCopyImage(cmd,source.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,destination.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,copies);
        }
        imageBarrier(cmd,source,0,source.levels,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_READ_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT);
        imageBarrier(cmd,destination,0,destination.levels,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_WRITE_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT);
    }
    public static Image texture(VulkanContext c,BufferedImage pixels) {return texture(c,pixels,true);}
    public static Image texture(VulkanContext c,BufferedImage pixels,boolean linear) {
        return texture(c,pixels,linear,1,false);
    }
    public static Image texture(VulkanContext c,BufferedImage pixels,boolean linear,int levels,boolean repeat) {
        return texture(c,pixels,linear,levels,repeat,1);
    }
    public static Image texture(VulkanContext c,BufferedImage pixels,boolean linear,int levels,boolean repeat,float anisotropy) {
        int w=pixels.getWidth(),h=pixels.getHeight();ByteBuffer rgba=memAlloc(Math.multiplyExact(Math.multiplyExact(w,h),4));
        try{for(int y=0;y<h;y++)for(int x=0;x<w;x++){int p=pixels.getRGB(x,y);rgba.put((byte)(p>>16)).put((byte)(p>>8)).put((byte)p).put((byte)(p>>24));}rgba.flip();
            try(Buffer staging=new Buffer(c,rgba.remaining(),VK_BUFFER_USAGE_TRANSFER_SRC_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT)) {
                staging.write(rgba);Image image=new Image(c,w,h,VK_FORMAT_R8G8B8A8_UNORM,VK_IMAGE_USAGE_TRANSFER_DST_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT|VK_IMAGE_USAGE_SAMPLED_BIT,VK_IMAGE_ASPECT_COLOR_BIT,1,levels);
                try{c.immediate(cmd->{imageBarrier(cmd,image,0,levels,VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_GENERAL,0,VK_ACCESS_TRANSFER_WRITE_BIT,VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT);
                    try(MemoryStack s=MemoryStack.stackPush()){var copy=VkBufferImageCopy.calloc(1,s);copy.imageSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);copy.imageExtent().set(w,h,1);
                        vkCmdCopyBufferToImage(cmd,staging.handle,image.handle,VK_IMAGE_LAYOUT_GENERAL,copy);}
                    if(levels>1)generateMips(cmd,image,VK_ACCESS_TRANSFER_WRITE_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT);
                    else imageBarrier(cmd,image,0,1,VK_IMAGE_LAYOUT_GENERAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_WRITE_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT);
                });
                image.sampler=textureSampler(c,linear,levels,repeat,anisotropy);
                return image;}catch(RuntimeException|Error e){image.close();throw e;}
            }
        }finally{memFree(rgba);}
    }
    static VkSamplerCreateInfo textureSamplerInfo(MemoryStack s,boolean linear,int levels,boolean repeat,float anisotropy) {
        if(levels<=0||!Float.isFinite(anisotropy)||anisotropy<1)throw new IllegalArgumentException("Invalid texture sampler");
        return VkSamplerCreateInfo.calloc(s).sType$Default().magFilter(linear?VK_FILTER_LINEAR:VK_FILTER_NEAREST).minFilter(linear?VK_FILTER_LINEAR:VK_FILTER_NEAREST)
            .mipmapMode(VK_SAMPLER_MIPMAP_MODE_LINEAR).addressModeU(repeat?VK_SAMPLER_ADDRESS_MODE_REPEAT:VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeV(repeat?VK_SAMPLER_ADDRESS_MODE_REPEAT:VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
            .addressModeW(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).minLod(0).maxLod(levels-1).anisotropyEnable(anisotropy>1).maxAnisotropy(anisotropy);
    }
    static long textureSampler(VulkanContext c,boolean linear,int levels,boolean repeat,float anisotropy) {
        if(anisotropy>c.maxAnisotropy)throw new IllegalArgumentException("Texture anisotropy exceeds enabled device limit");
        try(MemoryStack s=MemoryStack.stackPush()) {
            LongBuffer p=s.mallocLong(1);check(vkCreateSampler(c.device,textureSamplerInfo(s,linear,levels,repeat,anisotropy),null,p),"create texture sampler");return p.get(0);
        }
    }
    public static final class Mesh implements AutoCloseable {
        public final Buffer vertices,indices;
        private Buffer previousVertices;
        public int indexCount;
        public final boolean dynamic;
        public Mesh(VulkanContext c,float[] v,int[] i) {
            this(c,v,i,false);
        }
        /** Mutable scene vertices are host-coherent and written only after the frame fence. */
        public Mesh(VulkanContext c,float[] v,int[] i,boolean mutable) {
            dynamic=mutable;
            if(v.length==0||v.length%8!=0||i.length==0||i.length%3!=0)throw new IllegalArgumentException("Expected indexed position/normal/UV triangles");
            for(int index:i)if(index<0||index>=v.length/8)throw new IllegalArgumentException("Index out of bounds");
            ByteBuffer vb=memAlloc(v.length/8*48),ib=memAlloc(i.length*4);Buffer vertex=null;
            try{packVertices(vb,v);ib.asIntBuffer().put(i);
                if(mutable){vertex=new Buffer(c,vb.remaining(),VK_BUFFER_USAGE_VERTEX_BUFFER_BIT|VK_BUFFER_USAGE_TRANSFER_SRC_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);vertex.write(vb);previousVertices=upload(c,vb,VK_BUFFER_USAGE_VERTEX_BUFFER_BIT);}
                else vertex=upload(c,vb,VK_BUFFER_USAGE_VERTEX_BUFFER_BIT);
                indices=upload(c,ib,VK_BUFFER_USAGE_INDEX_BUFFER_BIT);vertices=vertex;indexCount=i.length;}
            catch(RuntimeException|Error e){if(previousVertices!=null)previousVertices.close();if(vertex!=null)vertex.close();throw e;}finally{memFree(vb);memFree(ib);}
        }
        /** Persistent host-coherent UI storage; update only after awaitFrame. */
        public Mesh(VulkanContext c,int maxQuads) {
            dynamic=true;vertices=new Buffer(c,(long)maxQuads*4*48,VK_BUFFER_USAGE_VERTEX_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            indices=new Buffer(c,(long)maxQuads*6*4,VK_BUFFER_USAGE_INDEX_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            ByteBuffer data=memAlloc(maxQuads*6*4);try{for(int q=0;q<maxQuads;q++){int v=q*4;data.putInt(v).putInt(v+1).putInt(v+2).putInt(v).putInt(v+2).putInt(v+3);}data.flip();indices.write(data);}finally{memFree(data);}
        }
        public void update(ByteBuffer data,int quads){if(!dynamic)throw new IllegalStateException("Static mesh");vertices.write(data);indexCount=quads*6;}
        public void updateVertices(float[] data) {
            if(!dynamic)throw new IllegalStateException("Static mesh");
            if(data.length%8!=0||data.length/8L*48!=vertices.size)throw new IllegalArgumentException("Scene vertex count changed");
            ByteBuffer bytes=memAlloc(Math.toIntExact(vertices.size));
            try{packVertices(bytes,data);vertices.write(bytes);}finally{memFree(bytes);}
        }
        private static void packVertices(ByteBuffer bytes,float[] vertices) {
            for(int n=0;n<vertices.length;n+=8){for(int k=0;k<8;k++)bytes.putFloat(vertices[n+k]);for(int k=0;k<4;k++)bytes.putFloat(1);}bytes.flip();
        }
        long motionVertices(boolean reset){return reset||previousVertices==null?vertices.handle:previousVertices.handle;}
        /** GPU-to-GPU publication after motion consumers, inside the same successful frame submission.
         * Never shift history on updateVertices: multiple preparations can precede an acquired frame. */
        void recordPrevious(VkCommandBuffer command) {
            if(previousVertices==null)return;
            try(MemoryStack s=MemoryStack.stackPush()) {
                var barriers=VkBufferMemoryBarrier.calloc(2,s);
                barriers.get(0).sType$Default().buffer(vertices.handle).size(VK_WHOLE_SIZE).srcAccessMask(VK_ACCESS_VERTEX_ATTRIBUTE_READ_BIT|VK_ACCESS_HOST_WRITE_BIT).dstAccessMask(VK_ACCESS_TRANSFER_READ_BIT).srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED);
                barriers.get(1).sType$Default().buffer(previousVertices.handle).size(VK_WHOLE_SIZE).srcAccessMask(VK_ACCESS_VERTEX_ATTRIBUTE_READ_BIT).dstAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED);
                vkCmdPipelineBarrier(command,VK_PIPELINE_STAGE_VERTEX_INPUT_BIT|VK_PIPELINE_STAGE_HOST_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,0,null,barriers,null);
                vkCmdCopyBuffer(command,vertices.handle,previousVertices.handle,VkBufferCopy.calloc(1,s).size(vertices.size));
                var ready=VkBufferMemoryBarrier.calloc(1,s).sType$Default().buffer(previousVertices.handle).size(VK_WHOLE_SIZE).srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_VERTEX_ATTRIBUTE_READ_BIT).srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED);
                vkCmdPipelineBarrier(command,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_VERTEX_INPUT_BIT,0,null,ready,null);
            }
        }
        @Override public void close(){if(previousVertices!=null){previousVertices.close();previousVertices=null;}indices.close();vertices.close();}
    }
}
