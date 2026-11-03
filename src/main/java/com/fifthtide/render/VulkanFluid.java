package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.fifthtide.model.GameSettings;
import com.fifthtide.render.vulkan.*;
import java.nio.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.system.MemoryUtil.*;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Original Babylon-derived sphere depth/thickness, bilateral blur and optical composition. */
final class VulkanFluid implements AutoCloseable {
    private final VulkanRenderer renderer;
    private final VulkanContext c;
    private VulkanResources.Buffer particles,uniform;
    private final VulkanResources.Image[] images=new VulkanResources.Image[3];
    private VulkanResources.Image z;
    private final long[] framebuffers=new long[3],sets=new long[2];
    private long pass,descriptorLayout,pool,layout,splat,thickness,blur,compose;
    private final ByteBuffer parameters=memCalloc(464),packed=memAlloc(FluidGeometry.LIMIT*6*48);
    private int width,height,count,passes=4,reflectionSteps=16;
    private float scale=1;
    private FluidGeometry geometry;
    VulkanFluid(VulkanRenderer renderer) {
        this.renderer=renderer;c=renderer.context;
        try(MemoryStack s=MemoryStack.stackPush()) {
            particles=new VulkanResources.Buffer(c,packed.capacity(),VK_BUFFER_USAGE_VERTEX_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            uniform=new VulkanResources.Buffer(c,parameters.capacity(),VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            var bindings=VkDescriptorSetLayoutBinding.calloc(6,s);
            for(int i=0;i<6;i++)bindings.get(i).binding(i).descriptorCount(1).descriptorType(i==0?VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER:VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).stageFlags(VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT);
            LongBuffer p=s.mallocLong(1);check(vkCreateDescriptorSetLayout(c.device,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(bindings),null,p),"fluid descriptors");descriptorLayout=p.get(0);
            var sizes=VkDescriptorPoolSize.calloc(2,s);sizes.get(0).type(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(2);sizes.get(1).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(10);
            check(vkCreateDescriptorPool(c.device,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(2).pPoolSizes(sizes),null,p),"fluid pool");pool=p.get(0);
            LongBuffer allocated=s.mallocLong(2);check(vkAllocateDescriptorSets(c.device,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(descriptorLayout,descriptorLayout)),allocated),"fluid sets");sets[0]=allocated.get(0);sets[1]=allocated.get(1);
            var push=VkPushConstantRange.calloc(1,s).stageFlags(VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT).size(16);
            check(vkCreatePipelineLayout(c.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(descriptorLayout)).pPushConstantRanges(push),null,p),"fluid layout");layout=p.get(0);
            check(vkCreateRenderPass(c.device,passInfo(s),null,p),"fluid render pass");pass=p.get(0);
            splat=VulkanPipeline.graphics(c,pass,layout,shader("fluid-particle.vert"),shader("fluid-particle.frag"),true,true,false,false,VulkanPipeline.VertexInput.FLUID,false);
            thickness=VulkanPipeline.graphics(c,pass,layout,shader("fluid-particle.vert"),shader("fluid-particle.frag"),false,false,true,false,VulkanPipeline.VertexInput.FLUID,true);
            blur=VulkanPipeline.graphics(c,pass,layout,shader("fluid-screen.vert"),shader("fluid-blur.frag"),false,false,false,false,VulkanPipeline.VertexInput.NONE,false);
            compose=VulkanPipeline.graphics(c,renderer.renderPass(),layout,shader("fluid-screen.vert"),shader("fluid-compose.frag"),true,true,false,false,VulkanPipeline.VertexInput.NONE,false,VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST,renderer.samples);
        }catch(RuntimeException|Error e){close();throw e;}
    }
    void configure(GameSettings settings){int level=settings.get(GameSettings.Key.FLUID);scale=new float[]{.5f,.75f,1}[level];passes=level==0?2:4;reflectionSteps=new int[]{0,8,16}[settings.get(GameSettings.Key.REFLECTIONS)];}
    void update(PerspectiveCamera camera,SceneState scene,FluidGeometry geometry) {
        this.geometry=geometry;width=Math.max(1,(int)(renderer.worldWidth()*scale));height=Math.max(1,(int)(renderer.worldHeight()*scale));
        count=geometry.count()>0&&geometry.visibleRegion(camera,width,height)?geometry.used/7:0;
        if(count==0)return;
        packed.clear();for(int i=0;i<geometry.used;i+=7) {
            for(int k=0;k<3;k++)packed.putFloat(geometry.vertices[i+k]);
            packed.putFloat(0).putFloat(0).putFloat(0);
            for(int k=3;k<7;k++)packed.putFloat(geometry.vertices[i+k]);packed.putFloat(0).putFloat(0);
        }
        packed.flip();particles.write(packed);
        matrix(0,camera.view);matrix(64,camera.projection);matrix(128,new Matrix4(camera.projection).inv());matrix(192,new Matrix4(camera.view).inv());matrix(256,camera.combined);matrix(320,camera.invProjectionView);
        float progress=Math.max(0,Math.min(1,scene.dayProgress)),angle=.055f+progress*((float)Math.PI-.11f);
        Vector3 sun=new Vector3((float)Math.cos(angle),(float)Math.sin(angle),-.35f).nor();
        parameters.putFloat(384,camera.position.x).putFloat(388,camera.position.y).putFloat(392,camera.position.z).putFloat(396,scene.time)
            .putFloat(400,sun.x).putFloat(404,sun.y).putFloat(408,sun.z).putFloat(412,scene.storm)
            .putFloat(416,width).putFloat(420,height).putFloat(424,width).putFloat(428,height)
            .putFloat(432,scene.dayProgress).putFloat(436,scene.lightning).putFloat(440,height*.012f/(2*(float)Math.tan(Math.toRadians(camera.fieldOfView*.5))))
            .putInt(444,reflectionSteps).putInt(448,Integer.getInteger("hull.fluidDebug",0));
        uniform.write(parameters);
    }
    boolean visible(){return count>0;}
    private void matrix(int offset,Matrix4 m){for(int i=0;i<16;i++)parameters.putFloat(offset+i*4,m.val[i]);}
    private static VkRenderPassCreateInfo passInfo(MemoryStack s) {
        var a=VkAttachmentDescription.calloc(2,s);
        a.get(0).format(VK_FORMAT_R32_SFLOAT).samples(VK_SAMPLE_COUNT_1_BIT).loadOp(VK_ATTACHMENT_LOAD_OP_CLEAR).storeOp(VK_ATTACHMENT_STORE_OP_STORE).stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE).stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE).initialLayout(VK_IMAGE_LAYOUT_UNDEFINED).finalLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL);
        a.get(1).format(VK_FORMAT_D32_SFLOAT).samples(VK_SAMPLE_COUNT_1_BIT).loadOp(VK_ATTACHMENT_LOAD_OP_CLEAR).storeOp(VK_ATTACHMENT_STORE_OP_DONT_CARE).stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE).stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE).initialLayout(VK_IMAGE_LAYOUT_UNDEFINED).finalLayout(VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL);
        var color=VkAttachmentReference.calloc(1,s).attachment(0).layout(VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL);
        var depth=VkAttachmentReference.calloc(s).attachment(1).layout(VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL);
        var sub=VkSubpassDescription.calloc(1,s).pipelineBindPoint(VK_PIPELINE_BIND_POINT_GRAPHICS).colorAttachmentCount(1).pColorAttachments(color).pDepthStencilAttachment(depth);
        var deps=VkSubpassDependency.calloc(2,s);
        deps.get(0).srcSubpass(VK_SUBPASS_EXTERNAL).dstSubpass(0).srcStageMask(VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT|VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT|VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT|VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT)
            .srcAccessMask(VK_ACCESS_SHADER_READ_BIT|VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT|VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT).dstStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT|VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT|VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT).dstAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT|VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT);
        deps.get(1).srcSubpass(0).dstSubpass(VK_SUBPASS_EXTERNAL).srcStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT).srcAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT).dstStageMask(VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT).dstAccessMask(VK_ACCESS_SHADER_READ_BIT);
        return VkRenderPassCreateInfo.calloc(s).sType$Default().pAttachments(a).pSubpasses(sub).pDependencies(deps);
    }
    private void resize() {
        if(images[0]!=null&&images[0].width==width&&images[0].height==height)return;
        releaseTargets();z=new VulkanResources.Image(c,width,height,VK_FORMAT_D32_SFLOAT,VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
        try(MemoryStack s=MemoryStack.stackPush()) {
            LongBuffer p=s.mallocLong(1);
            for(int i=0;i<3;i++) {
                images[i]=new VulkanResources.Image(c,width,height,VK_FORMAT_R32_SFLOAT,VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT|VK_IMAGE_USAGE_SAMPLED_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
                check(vkCreateSampler(c.device,VkSamplerCreateInfo.calloc(s).sType$Default().minFilter(VK_FILTER_NEAREST).magFilter(VK_FILTER_NEAREST).addressModeU(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeV(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeW(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).maxAnisotropy(1),null,p),"fluid sampler");images[i].sampler=p.get(0);
                check(vkCreateFramebuffer(c.device,VkFramebufferCreateInfo.calloc(s).sType$Default().renderPass(pass).pAttachments(s.longs(images[i].view,z.view)).width(width).height(height).layers(1),null,p),"fluid framebuffer");framebuffers[i]=p.get(0);
            }
        }
    }
    void prepare(VkCommandBuffer cmd,VulkanResources.Image color,VulkanResources.Image depth,VulkanResources.Image foam) {
        if(!visible())return;resize();
        try(MemoryStack s=MemoryStack.stackPush()) {
            for(int i=0;i<2;i++) {
                var writes=VkWriteDescriptorSet.calloc(6,s);writes.get(0).sType$Default().dstSet(sets[i]).dstBinding(0).descriptorCount(1).descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).pBufferInfo(VkDescriptorBufferInfo.calloc(1,s).buffer(uniform.handle).range(464));
                var textures=new VulkanResources.Image[]{color,depth,foam,images[i],images[2]};
                for(int j=0;j<textures.length;j++)writes.get(j+1).sType$Default().dstSet(sets[i]).dstBinding(j+1).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1).pImageInfo(VkDescriptorImageInfo.calloc(1,s).sampler(textures[j].sampler).imageView(textures[j].view).imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL));
                vkUpdateDescriptorSets(c.device,writes,null);
            }
            offscreen(cmd,0,10000,splat,0,0,0,false);offscreen(cmd,2,0,thickness,1,0,0,false);
            // Every bilateral pass reads the other image; no attachment samples itself.
            for(int i=0;i<passes;i++)offscreen(cmd,1-i%2,10000,blur,0,i%2==0?1f/width:0,i%2==1?1f/height:0,true);
        }
    }
    private void offscreen(VkCommandBuffer cmd,int target,float clear,long pipeline,int mode,float dx,float dy,boolean screen) {
        try(MemoryStack s=MemoryStack.stackPush()) {
            var values=VkClearValue.calloc(2,s);values.get(0).color().float32(0,clear);values.get(1).depthStencil().depth(1);
            var begin=VkRenderPassBeginInfo.calloc(s).sType$Default().renderPass(pass).framebuffer(framebuffers[target]).pClearValues(values);begin.renderArea().extent().set(width,height);
            vkCmdBeginRenderPass(cmd,begin,VK_SUBPASS_CONTENTS_INLINE);
            vkCmdSetViewport(cmd,0,VkViewport.calloc(1,s).width(width).height(height).minDepth(0).maxDepth(1));
            var scissor=VkRect2D.calloc(1,s);scissor.offset().set(geometry.region[0],height-geometry.region[1]-geometry.region[3]);scissor.extent().set(geometry.region[2],geometry.region[3]);vkCmdSetScissor(cmd,0,scissor);
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,pipeline);
            vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(sets[screen?1-target:0]),null);
            ByteBuffer push=s.malloc(16);push.putFloat(mode).putFloat(dx).putFloat(dy).putFloat(0).flip();vkCmdPushConstants(cmd,layout,VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT,0,push);
            if(!screen)vkCmdBindVertexBuffers(cmd,0,s.longs(particles.handle),s.longs(0));
            vkCmdDraw(cmd,screen?3:count,1,0,0);vkCmdEndRenderPass(cmd);
        }
    }
    void draw(VkCommandBuffer cmd) {
        if(!visible())return;
        try(MemoryStack s=MemoryStack.stackPush()) {
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,compose);vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(sets[0]),null);vkCmdDraw(cmd,3,1,0,0);
        }
    }
    private static final String PARAMETERS="""
        layout(std140,set=0,binding=0) uniform FluidFrame {
            mat4 u_view,u_projection,u_inverseProjection,u_inverseView,u_projectionView,u_invProjectionView;
            vec3 u_cameraPosition;float u_time;vec3 u_sunDirection;float u_storm;
            vec2 u_fluidResolution,u_resolution;float u_dayProgress,u_lightning,u_projectedRadius;int u_reflectionSteps;int u_debug;
        };
        layout(push_constant) uniform Controls { vec4 controls; };
        #define u_thicknessMode int(controls.x)
        #define u_direction controls.yz
        layout(set=0,binding=1) uniform sampler2D u_sceneColor;
        layout(set=0,binding=2) uniform sampler2D u_sceneDepth;
        layout(set=0,binding=3) uniform sampler2D u_foamPattern;
        layout(set=0,binding=4) uniform sampler2D u_fluidDepth;
        layout(set=0,binding=5) uniform sampler2D u_thickness;
        #define u_depth u_fluidDepth
        """;
    static String shader(String name) {
        boolean vertex=name.endsWith(".vert");
        if(name.equals("fluid-screen.vert"))return "#version 450\nlayout(location=0) out vec2 v_uv;\nvoid main(){vec2 p=vec2((gl_VertexIndex<<1)&2,gl_VertexIndex&2)*2.0-1.0;v_uv=p*.5+.5;gl_Position=vec4(p,0,1);}";
        String source=VulkanModel.resource("shaders/"+name).readString().replaceAll("(?m)^#version.*$","").replaceAll("(?m)^uniform [^;]+;","");
        if(name.startsWith("fluid-particle")) {
            source=source.replace("attribute vec3 a_position;","layout(location=0) in vec3 a_position;").replace("attribute vec2 a_texCoord0,a_fluid;","layout(location=2) in vec2 a_texCoord0;layout(location=3) in vec4 fluidData;\n#define a_fluid fluidData.xy\n")
                .replace("varying vec2 v_uv;","layout(location=0) "+(vertex?"out":"in")+" vec2 v_uv;").replace("varying vec3 v_center;","layout(location=1) "+(vertex?"out":"in")+" vec3 v_center;").replace("varying vec2 v_fluid;","layout(location=2) "+(vertex?"out":"in")+" vec2 v_fluid;")
                .replace("u_thickness==1","u_thicknessMode==1");
        }else source=source.replace("varying vec2 v_uv;","layout(location=0) in vec2 v_uv;");
        if(vertex)source=source.replace("gl_Position=u_projection*vec4(v_center+vec3(v_uv*a_fluid.x,0),1);","gl_Position=u_projection*vec4(v_center+vec3(v_uv*a_fluid.x,0),1);gl_Position.y=-gl_Position.y;gl_Position.z=(gl_Position.z+gl_Position.w)*.5;");
        source=source.replace("vec4(uv*2.0-1.0,1,1)","vec4(vec2(uv.x,1.0-uv.y)*2.0-1.0,1,1)")
            .replace("vec4(uv*2.0-1.0,depth*2.0-1.0,1)","vec4(vec2(uv.x,1.0-uv.y)*2.0-1.0,depth*2.0-1.0,1)")
            .replace("normalize(cross(right,up))","normalize(cross(up,right))")
            .replace("vec2 offset=T.xy*","vec2 offset=vec2(T.x,-T.y)*")
            .replace("vec2 uv=projected.xy/projected.w*.5+.5;","vec2 uv=vec2(projected.x,-projected.y)/projected.w*.5+.5;")
            .replace("gl_FragColor","outputColor");
        return "#version 450\n"+PARAMETERS+(vertex?"":"layout(location=0) out vec4 outputColor;\n")+source;
    }
    private void releaseTargets(){for(int i=0;i<3;i++){if(framebuffers[i]!=0){vkDestroyFramebuffer(c.device,framebuffers[i],null);framebuffers[i]=0;}if(images[i]!=null){images[i].close();images[i]=null;}}if(z!=null){z.close();z=null;}}
    public void close(){renderer.awaitDisposal();releaseTargets();for(long pipeline:new long[]{splat,thickness,blur,compose})if(pipeline!=0)vkDestroyPipeline(c.device,pipeline,null);if(pass!=0)vkDestroyRenderPass(c.device,pass,null);if(layout!=0)vkDestroyPipelineLayout(c.device,layout,null);if(pool!=0)vkDestroyDescriptorPool(c.device,pool,null);if(descriptorLayout!=0)vkDestroyDescriptorSetLayout(c.device,descriptorLayout,null);if(uniform!=null)uniform.close();if(particles!=null)particles.close();memFree(parameters);memFree(packed);}
}
