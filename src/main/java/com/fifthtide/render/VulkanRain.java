package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.fifthtide.render.vulkan.*;
import java.nio.ByteBuffer;
import java.util.List;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.vulkan.VK10.*;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Fence-owned rain ribbons; original alpha shading after liquids and before held tools. */
final class VulkanRain implements AutoCloseable {
    private final VulkanContext c;
    private final VulkanRibbonHistory history=new VulkanRibbonHistory();
    private VulkanRibbonHistory.Frame prepared;
    private VulkanRibbonMotion motion;
    private long motionPass;
    private final RainGeometry geometry=new RainGeometry();
    private final ByteBuffer bytes=memAlloc(RainGeometry.LIMIT*6*48);
    private VulkanResources.Buffer vertices;
    private long layout,pipeline;
    private int count;
    private final float[] projection=new float[16];
    VulkanRain(VulkanRenderer renderer) {
        c=renderer.context;
        try(MemoryStack s=MemoryStack.stackPush()) {
            vertices=new VulkanResources.Buffer(c,bytes.capacity(),VK_BUFFER_USAGE_VERTEX_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            var push=VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_VERTEX_BIT).size(64);var p=s.mallocLong(1);
            check(vkCreatePipelineLayout(c.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pPushConstantRanges(push),null,p),"rain layout");layout=p.get(0);
            pipeline=VulkanPipeline.graphics(c,renderer.renderPass(),layout,vertex(),fragment(),true,false,false,false,VulkanPipeline.VertexInput.POSITION_COLOR,true,VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST,renderer.samples);
        }catch(RuntimeException|Error e){close();throw e;}
    }
    void update(PerspectiveCamera camera,SceneState scene,int quality,List<WeatherSurfaces.Placed> obstacles,float maximumHeight,RainGeometry.Sea sea) {
        count=scene.rain>.03f?geometry.build(camera,scene.time,scene.rain,quality,new WeatherSurfaces.Index(obstacles),maximumHeight,sea)/7:0;
        System.arraycopy(camera.combined.val,0,projection,0,16);bytes.clear();
        for(int i=0;i<count*7;i+=7) {
            bytes.putFloat(geometry.vertices[i]).putFloat(geometry.vertices[i+1]).putFloat(geometry.vertices[i+2]);
            for(int j=0;j<5;j++)bytes.putFloat(0);
            for(int j=3;j<7;j++)bytes.putFloat(geometry.vertices[i+j]);
        }
        bytes.flip();if(count>0)vertices.write(bytes);
    }
    void prepareMotion(long pass,VulkanResources.Image depth,VulkanFrameHistory.Frame frame) {
        if(motion==null||motionPass!=pass){if(motion!=null)motion.close();motion=new VulkanRibbonMotion(c,pass,depth,RainGeometry.LIMIT);motionPass=pass;}
        prepared=history.prepare(frame.revision(),frame.reset(),geometry.identities,geometry.vertices,count/6);
        motion.prepare(frame,prepared);
    }
    void motion(VkCommandBuffer command){if(motion!=null)motion.draw(command);}
    void masks(VkCommandBuffer command){if(motion!=null)motion.masks(command);}
    void submitted(){if(prepared!=null)history.submitted(prepared);}
    void draw(VkCommandBuffer command) {
        if(count==0)return;
        try(MemoryStack s=MemoryStack.stackPush()) {
            var matrix=s.mallocFloat(16).put(projection).flip();
            vkCmdBindPipeline(command,VK_PIPELINE_BIND_POINT_GRAPHICS,pipeline);vkCmdBindVertexBuffers(command,0,s.longs(vertices.handle),s.longs(0));
            vkCmdPushConstants(command,layout,VK_SHADER_STAGE_VERTEX_BIT,0,matrix);vkCmdDraw(command,count,1,0,0);
        }
    }
    static String vertex(){return "#version 450\nlayout(push_constant) uniform Camera {mat4 u_projectionView;};\n"+VulkanModel.resource("shaders/rain.vert").readString()
        .replace("attribute vec3 a_position;","layout(location=0) in vec3 a_position;")
        .replace("attribute vec4 a_color;","layout(location=3) in vec4 a_color;")
        .replace("uniform mat4 u_projectionView;","").replace("varying vec4 v_color;","layout(location=0) out vec4 v_color;")
        .replace("gl_Position=u_projectionView*vec4(a_position,1.0);","gl_Position=u_projectionView*vec4(a_position,1.0);gl_Position.y=-gl_Position.y;gl_Position.z=(gl_Position.z+gl_Position.w)*.5;");}
    static String fragment(){return "#version 450\nlayout(location=0) out vec4 color;\n"+VulkanModel.resource("shaders/rain.frag").readString()
        .replace("varying vec4 v_color;","layout(location=0) in vec4 v_color;").replace("gl_FragColor","color");}
    public void close(){if(motion!=null)motion.close();if(pipeline!=0)vkDestroyPipeline(c.device,pipeline,null);if(layout!=0)vkDestroyPipelineLayout(c.device,layout,null);if(vertices!=null)vertices.close();memFree(bytes);}
}
