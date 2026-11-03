package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Vector3;
import com.fifthtide.render.vulkan.*;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_compute_shader;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Original Tidewater shore transects, ballistic curtains and spray on native resources. */
final class VulkanBreakers implements AutoCloseable {
    private final VulkanContext c;
    private final int count;
    private VulkanResources.Buffer stations,crests,uniform;
    private long descriptorLayout,pool,set,layout,compute,draw;
    private final ByteBuffer parameters=memCalloc(112);
    private boolean enabled,spray,closed;
    VulkanBreakers(VulkanRenderer renderer,CoastField coast,VulkanResources.Image coastTexture,VulkanResources.Image displacement,VulkanResources.Image foam) {
        c=renderer.context;count=coast.stations.length/4;
        try(MemoryStack s=MemoryStack.stackPush()) {
            ByteBuffer data=memAlloc(coast.stations.length*4);
            try{data.asFloatBuffer().put(coast.stations);stations=VulkanResources.upload(c,data,VK_BUFFER_USAGE_STORAGE_BUFFER_BIT);}finally{memFree(data);}
            crests=new VulkanResources.Buffer(c,count*6L*16,VK_BUFFER_USAGE_STORAGE_BUFFER_BIT|VK_BUFFER_USAGE_TRANSFER_SRC_BIT,VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);
            uniform=new VulkanResources.Buffer(c,112,VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            int stages=VK_SHADER_STAGE_COMPUTE_BIT|VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT;
            var bindings=VkDescriptorSetLayoutBinding.calloc(6,s);
            for(int i=0;i<6;i++)bindings.get(i).binding(i).descriptorCount(1).stageFlags(stages)
                .descriptorType(i<2?VK_DESCRIPTOR_TYPE_STORAGE_BUFFER:i==5?VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER:VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER);
            var p=s.mallocLong(1);check(vkCreateDescriptorSetLayout(c.device,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(bindings),null,p),"breaker descriptors");descriptorLayout=p.get(0);
            var sizes=VkDescriptorPoolSize.calloc(3,s);sizes.get(0).type(VK_DESCRIPTOR_TYPE_STORAGE_BUFFER).descriptorCount(2);sizes.get(1).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(3);sizes.get(2).type(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1);
            check(vkCreateDescriptorPool(c.device,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(1).pPoolSizes(sizes),null,p),"breaker pool");pool=p.get(0);
            check(vkAllocateDescriptorSets(c.device,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(descriptorLayout)),p),"breaker set");set=p.get(0);
            var writes=VkWriteDescriptorSet.calloc(6,s);var buffers=new VulkanResources.Buffer[]{stations,crests,uniform};var images=new VulkanResources.Image[]{coastTexture,displacement,foam};
            for(int i=0;i<6;i++) {
                var write=writes.get(i).sType$Default().dstSet(set).dstBinding(i).descriptorCount(1).descriptorType(bindings.get(i).descriptorType());
                if(i<2||i==5)write.pBufferInfo(VkDescriptorBufferInfo.calloc(1,s).buffer(buffers[i==5?2:i].handle).range(VK_WHOLE_SIZE));
                else {var image=images[i-2];write.pImageInfo(VkDescriptorImageInfo.calloc(1,s).imageView(image.view).sampler(image.sampler).imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL));}
            }
            vkUpdateDescriptorSets(c.device,writes,null);
            check(vkCreatePipelineLayout(c.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(descriptorLayout))
                .pPushConstantRanges(VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT).size(4)),null,p),"breaker layout");layout=p.get(0);
            long module=VulkanPipeline.compileModule(c,shader("comp"),shaderc_glsl_compute_shader,"breakers-vulkan.comp");
            try {var info=VkComputePipelineCreateInfo.calloc(1,s).sType$Default().layout(layout);info.stage().sType$Default().stage(VK_SHADER_STAGE_COMPUTE_BIT).module(module).pName(s.UTF8("main"));
                check(vkCreateComputePipelines(c.device,0,info,null,p),"breaker compute");compute=p.get(0);
            }finally{vkDestroyShaderModule(c.device,module,null);}
            draw=VulkanPipeline.graphics(c,renderer.renderPass(),layout,shader("vert"),shader("frag"),true,false,false,false,VulkanPipeline.VertexInput.NONE,true,VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST,renderer.samples);
        }catch(RuntimeException|Error e){close();throw e;}
    }
    void update(PerspectiveCamera camera,Vector3 sun,float time,float roughness,float storm,int quality,int width,int height) {
        enabled=quality>0;spray=quality==2;
        for(int i=0;i<16;i++)parameters.putFloat(i*4,camera.combined.val[i]);
        parameters.putFloat(64,camera.position.x).putFloat(68,camera.position.y).putFloat(72,camera.position.z).putFloat(76,storm)
            .putFloat(80,sun.x).putFloat(84,sun.y).putFloat(88,sun.z).putFloat(92,time)
            .putFloat(96,roughness).putInt(100,count).putFloat(104,width).putFloat(108,height);
        uniform.write(parameters);
    }
    void prepare(VkCommandBuffer cmd) {
        if(!enabled)return;
        try(MemoryStack s=MemoryStack.stackPush()) {
            var barrier=VkBufferMemoryBarrier.calloc(1,s).sType$Default().buffer(crests.handle).size(VK_WHOLE_SIZE)
                .srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).srcAccessMask(VK_ACCESS_SHADER_READ_BIT).dstAccessMask(VK_ACCESS_SHADER_WRITE_BIT);
            vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_VERTEX_SHADER_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,0,null,barrier,null);
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,compute);vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,layout,0,s.longs(set),null);vkCmdDispatch(cmd,(count+63)/64,1,1);
            barrier.srcAccessMask(VK_ACCESS_SHADER_WRITE_BIT).dstAccessMask(VK_ACCESS_SHADER_READ_BIT);
            vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_PIPELINE_STAGE_VERTEX_SHADER_BIT,0,null,barrier,null);
        }
    }
    void draw(VkCommandBuffer cmd) {
        if(!enabled)return;
        try(MemoryStack s=MemoryStack.stackPush()) {
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,draw);vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(set),null);
            vkCmdPushConstants(cmd,layout,VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT,0,s.ints(0));vkCmdDraw(cmd,(count-1)*2*19*6,1,0,0);
            if(spray){vkCmdPushConstants(cmd,layout,VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT,0,s.ints(1));vkCmdDraw(cmd,count*24*6,1,0,0);}
        }
    }
    private static final String PARAMETERS="""
        layout(std140,set=0,binding=5) uniform Parameters {
            mat4 u_projectionView;
            layout(offset=64) vec3 u_cameraPosition; float u_storm;
            layout(offset=80) vec3 u_sunDirection; float u_time;
            layout(offset=96) float u_roughness; int u_count; vec2 u_resolution;
        };
        layout(set=0,binding=2) uniform sampler2D u_coast;
        layout(set=0,binding=3) uniform sampler2DArray u_displacement;
        layout(set=0,binding=4) uniform sampler2D u_pattern;
        """;
    static String shader(String stage) {
        String source=VulkanModel.resource("shaders/breakers."+stage).readString()
            .replace("#include coast.glsl",VulkanModel.resource("shaders/coast.glsl").readString())
            .replaceAll("(?m)^#version.*$", "").replaceAll("(?m)^uniform [^;]+;", "").replace("gl_VertexID","gl_VertexIndex");
        // Invalid slots still run vertex math before clipping; keep their inputs defined.
        if(stage.equals("comp"))source=source.replace("crests[base+2u]=vec4(0);crests[base+5u]=vec4(0);","for(uint j=0u;j<6u;j++)crests[base+j]=vec4(0);");
        if(!stage.equals("comp"))source="layout(push_constant) uniform Draw {int u_spray;};\n"+source;
        if(stage.equals("vert")) {
            source=source.replace("out vec3 world,normalV;","layout(location=0) out vec3 world;layout(location=1) out vec3 normalV;")
                .replace("out vec4 lip;","layout(location=2) out vec4 lip;").replace("out float fade;","layout(location=3) out float fade;layout(location=4) out vec2 sprayCoord;")
                .replace("uint id=uint(gl_VertexIndex);","uint id=uint(gl_VertexIndex)/6u;")
                .replace("gl_PointSize=clamp(height.w*10.0/max(gl_Position.w,1.0),1.0,9.0);","""
                    float pointSize=clamp(height.w*10.0/max(gl_Position.w,1.0),1.0,9.0);
                    uint corner=uint(gl_VertexIndex)%6u;
                    sprayCoord=vec2(corner==1u||corner==2u||corner==4u?1:0,corner==2u||corner==4u||corner==5u?1:0);
                    gl_Position.xy+=(sprayCoord*2.0-1.0)*pointSize/u_resolution*gl_Position.w;
                    """);
            // Triangle billboards preserve the original point footprint without requiring largePoints.
            int end=source.lastIndexOf('}');source=source.substring(0,end)+"\nif(u_spray==0)sprayCoord=vec2(.5);gl_Position.y=-gl_Position.y;gl_Position.z=(gl_Position.z+gl_Position.w)*.5;\n"+source.substring(end);
        }
        if(stage.equals("frag"))source=source.replace("in vec3 world,normalV;","layout(location=0) in vec3 world;layout(location=1) in vec3 normalV;")
            .replace("in vec4 lip;","layout(location=2) in vec4 lip;").replace("in float fade;","layout(location=3) in float fade;layout(location=4) in vec2 sprayCoord;")
            .replace("out vec4 color;","layout(location=0) out vec4 color;").replace("gl_PointCoord","sprayCoord");
        return "#version 450\n"+PARAMETERS+source;
    }
    public void close() {
        if(closed)return;closed=true;
        if(draw!=0)vkDestroyPipeline(c.device,draw,null);if(compute!=0)vkDestroyPipeline(c.device,compute,null);if(layout!=0)vkDestroyPipelineLayout(c.device,layout,null);
        if(pool!=0)vkDestroyDescriptorPool(c.device,pool,null);if(descriptorLayout!=0)vkDestroyDescriptorSetLayout(c.device,descriptorLayout,null);
        if(uniform!=null)uniform.close();if(crests!=null)crests.close();if(stations!=null)stations.close();memFree(parameters);
    }
}
