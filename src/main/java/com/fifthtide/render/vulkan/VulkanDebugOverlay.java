package com.fifthtide.render.vulkan;

import com.badlogic.gdx.math.Matrix4;
import com.fifthtide.render.DebugWorldOverlay;
import java.nio.ByteBuffer;
import java.util.List;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.vulkan.VK10.*;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Same measured debug segments and colors, rendered as native one-pixel lines over the world. */
final class VulkanDebugOverlay implements AutoCloseable {
    private final VulkanRenderer renderer;
    private VulkanResources.Buffer vertices;
    private ByteBuffer data;
    private long layout,pipeline;
    private int count;
    private final Matrix4 projection=new Matrix4();
    VulkanDebugOverlay(VulkanRenderer renderer) {
        this.renderer=renderer;
        try(MemoryStack s=MemoryStack.stackPush()) {
            var pointer=s.mallocLong(1);
            check(vkCreatePipelineLayout(renderer.context.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default()
                .pPushConstantRanges(VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_VERTEX_BIT).size(64)),null,pointer),"debug overlay layout");layout=pointer.get(0);
            pipeline=VulkanPipeline.graphics(renderer.context,renderer.outputPass(),layout,vertex(),fragment(),false,false,false,false,VulkanPipeline.VertexInput.POSITION_COLOR,false,VK_PRIMITIVE_TOPOLOGY_LINE_LIST);
        }catch(RuntimeException|Error e){close();throw e;}
    }
    void update(Matrix4 projection,List<DebugWorldOverlay.Segment> segments) {
        renderer.awaitFrame();this.projection.set(projection);count=segments.size()*2;
        if(count==0)return;
        long size=Math.multiplyExact(count,48);
        if(vertices==null||vertices.size<size){if(vertices!=null)vertices.close();if(data!=null)memFree(data);data=null;vertices=null;
            vertices=new VulkanResources.Buffer(renderer.context,size,VK_BUFFER_USAGE_VERTEX_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);data=memAlloc((int)size);}
        data.clear();
        for(var segment:segments) {
            int color=DebugWorldOverlay.color(segment.family());
            point(data,segment.ax(),segment.ay(),segment.az(),color);point(data,segment.bx(),segment.by(),segment.bz(),color);
        }
        vertices.write(data.flip());
    }
    private static void point(ByteBuffer bytes,float x,float y,float z,int color) {
        bytes.putFloat(x).putFloat(y).putFloat(z);for(int i=0;i<5;i++)bytes.putFloat(0);
        for(int shift=24;shift>=0;shift-=8)bytes.putFloat((color>>>shift&255)/255f);
    }
    void draw(VkCommandBuffer command) {
        if(count==0)return;
        try(MemoryStack s=MemoryStack.stackPush()) {
            vkCmdBindPipeline(command,VK_PIPELINE_BIND_POINT_GRAPHICS,pipeline);vkCmdBindVertexBuffers(command,0,s.longs(vertices.handle),s.longs(0));
            vkCmdPushConstants(command,layout,VK_SHADER_STAGE_VERTEX_BIT,0,s.floats(projection.val));vkCmdDraw(command,count,1,0,0);
        }
    }
    static String vertex(){return """
        #version 450
        layout(push_constant) uniform Camera {mat4 projection;};
        layout(location=0) in vec3 position;
        layout(location=3) in vec4 tint;
        layout(location=0) out vec4 color;
        void main(){gl_Position=projection*vec4(position,1);gl_Position.y=-gl_Position.y;gl_Position.z=(gl_Position.z+gl_Position.w)*.5;color=tint;}
        """;}
    static String fragment(){return """
        #version 450
        layout(location=0) in vec4 color;
        layout(location=0) out vec4 outputColor;
        void main(){outputColor=color;}
        """;}
    public void close(){renderer.awaitDisposal();if(vertices!=null)vertices.close();if(data!=null)memFree(data);if(pipeline!=0)vkDestroyPipeline(renderer.context.device,pipeline,null);if(layout!=0)vkDestroyPipelineLayout(renderer.context.device,layout,null);}
}
