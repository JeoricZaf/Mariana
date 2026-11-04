package com.fifthtide.render.vulkan;

import java.io.*;
import java.nio.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;

/** Opt-in timestamps, read only after the renderer's existing reusable-frame fence. */
public final class VulkanBenchmarkTiming implements AutoCloseable {
    private final VulkanContext context;
    private final PrintWriter output;
    private long pool;
    private int pendingFrame;
    public final float period;
    public final int validBits;
    public VulkanBenchmarkTiming(VulkanContext context,PrintWriter output) {
        this.context=context;this.output=output;
        try(var stack=MemoryStack.stackPush()) {
            var p=VkPhysicalDeviceProperties.calloc(stack);vkGetPhysicalDeviceProperties(context.physical,p);period=p.limits().timestampPeriod();
            var count=stack.ints(0);vkGetPhysicalDeviceQueueFamilyProperties(context.physical,count,null);
            var queues=VkQueueFamilyProperties.calloc(count.get(0),stack);vkGetPhysicalDeviceQueueFamilyProperties(context.physical,count,queues);validBits=queues.get(context.graphicsFamily).timestampValidBits();
            if(validBits>0){var handle=stack.mallocLong(1);VulkanContext.check(vkCreateQueryPool(context.device,VkQueryPoolCreateInfo.calloc(stack).sType$Default().queryType(VK_QUERY_TYPE_TIMESTAMP).queryCount(7),null,handle),"benchmark timestamp pool");pool=handle.get(0);}
        }
        output.println("frame,gpu_ms,prepare_ms,opaque_ms,water_foreground_ms,temporal_ms,composite_ms");output.flush();
    }
    void begin(VkCommandBuffer command){if(pool!=0){vkCmdResetQueryPool(command,pool,0,7);mark(command,0);}}
    void mark(VkCommandBuffer command,int point){if(pool!=0)vkCmdWriteTimestamp(command,VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT,pool,point);}
    void submitted(int frame){pendingFrame=frame;}
    void collect() {
        if(pool==0||pendingFrame==0||context.deviceLost)return;
        try(var stack=MemoryStack.stackPush()) {
            LongBuffer values=stack.callocLong(14);
            int result=vkGetQueryPoolResults(context.device,pool,0,7,values,16,VK_QUERY_RESULT_64_BIT|VK_QUERY_RESULT_WITH_AVAILABILITY_BIT);
            if(result!=VK_SUCCESS&&result!=VK_NOT_READY)context.checkDevice(result,"benchmark query results");
            boolean available=true;for(int i=0;i<7;i++)available&=values.get(i*2+1)!=0;
            if(available){output.print(pendingFrame-1);output.print(","+elapsed(values.get(0),values.get(12)));for(int i=1;i<=5;i++)output.print(","+elapsed(values.get((i-1)*2),values.get(i*2)));output.println();output.flush();}
            pendingFrame=0;
        }
    }
    private double elapsed(long a,long b){long delta=b-a;if(validBits<64)delta&=(1L<<validBits)-1;return delta*period/1e6;}
    public void close(){if(pool!=0){vkDestroyQueryPool(context.device,pool,null);pool=0;}}
}
