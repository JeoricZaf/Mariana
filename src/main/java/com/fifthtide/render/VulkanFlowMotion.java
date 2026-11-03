package com.fifthtide.render;

import com.fifthtide.render.vulkan.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;

/** Submission-owned original sheet/splash triangles with the color material's actual opacity.
 * The pre-flow depth is retained: a later fluid capture must not change soft intersection alpha. */
final class VulkanFlowMotion implements AutoCloseable {
    final long renderPass;
    private final VulkanRibbonHistory history=new VulkanRibbonHistory();
    private VulkanRibbonHistory.Frame prepared;
    private final VulkanResources.Image sourceDepth;
    private final VulkanRibbonMotion motion;
    private boolean initialized;
    VulkanFlowMotion(VulkanRenderer renderer,long pass,VulkanResources.Image depth,VulkanResources.Buffer uniform) {
        renderPass=pass;
        sourceDepth=new VulkanResources.Image(renderer.context,depth.width,depth.height,VK_FORMAT_D32_SFLOAT,VK_IMAGE_USAGE_TRANSFER_DST_BIT|VK_IMAGE_USAGE_SAMPLED_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
        try{motion=new VulkanRibbonMotion(renderer.context,pass,depth,WaterFlowGeometry.CAPACITY/6,VERTEX,FRAGMENT,uniform,sourceDepth);}
        catch(RuntimeException|Error e){sourceDepth.close();throw e;}
    }
    void prepare(VulkanFrameHistory.Frame frame,WaterFlowGeometry geometry) {
        int count=geometry.bucketStart;float[] vertices=new float[count*7];
        for(int i=0;i<count;i++){System.arraycopy(geometry.vertices,i*12,vertices,i*7,3);vertices[i*7+6]=geometry.vertices[i*12+9];}
        prepared=history.prepare(frame.revision(),frame.reset(),geometry.flowIdentities,vertices,count/6);
        float[] stream=prepared.packed();
        for(int i=0;i<count;i++){stream[i*12+6]=geometry.vertices[i*12+6];stream[i*12+7]=geometry.vertices[i*12+7];stream[i*12+9]=geometry.vertices[i*12+8];}
        motion.prepare(frame,stream);
    }
    void capture(VkCommandBuffer cmd,VulkanResources.Image depth) {
        int read=VK_ACCESS_SHADER_READ_BIT,transfer=VK_PIPELINE_STAGE_TRANSFER_BIT;
        VulkanResources.transition(cmd,depth.handle,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,read,VK_ACCESS_TRANSFER_READ_BIT,VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,transfer,VK_IMAGE_ASPECT_DEPTH_BIT);
        VulkanResources.transition(cmd,sourceDepth.handle,initialized?VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL:VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,initialized?read:0,VK_ACCESS_TRANSFER_WRITE_BIT,initialized?VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT:VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,transfer,VK_IMAGE_ASPECT_DEPTH_BIT);
        try(MemoryStack s=MemoryStack.stackPush()) {
            var copy=VkImageCopy.calloc(1,s);copy.srcSubresource().aspectMask(VK_IMAGE_ASPECT_DEPTH_BIT).layerCount(1);copy.dstSubresource().aspectMask(VK_IMAGE_ASPECT_DEPTH_BIT).layerCount(1);copy.extent().set(depth.width,depth.height,1);
            vkCmdCopyImage(cmd,depth.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,sourceDepth.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,copy);
        }
        VulkanResources.transition(cmd,depth.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_READ_BIT,read,transfer,VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
        VulkanResources.transition(cmd,sourceDepth.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_WRITE_BIT,read,transfer,VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
        initialized=true;
    }
    void draw(VkCommandBuffer cmd){motion.draw(cmd);}
    void masks(VkCommandBuffer cmd){motion.masks(cmd);}
    void submitted(){if(prepared!=null)history.submitted(prepared);}
    public void close(){motion.close();sourceDepth.close();}
    private static final String VERTEX="""
        #version 450
        layout(location=0) in vec3 position;
        layout(location=1) in vec3 previousPosition;
        layout(location=2) in vec2 uv;
        layout(location=3) in vec4 material;
        layout(push_constant) uniform Cameras {mat4 current;mat4 previous;} camera;
        layout(location=0) out vec4 currentClip;
        layout(location=1) out vec4 previousClip;
        layout(location=2) out vec2 surfaceUV;
        layout(location=3) out vec3 world;
        layout(location=4) out vec2 typeAlpha;
        void main(){currentClip=camera.current*vec4(position,1);previousClip=material.x>.5?camera.previous*vec4(previousPosition,1):currentClip;
            surfaceUV=uv;world=position;typeAlpha=vec2(material.y,material.w);
            gl_Position=vec4(currentClip.x,-currentClip.y,(currentClip.z+currentClip.w)*.5,currentClip.w);}
        """;
    private static final String FRAGMENT="""
        #version 450
        layout(set=0,binding=0) uniform sampler2D finalDepth;
        layout(set=0,binding=2) uniform sampler2D sourceDepth;
        layout(std140,set=0,binding=1) uniform Frame {
            layout(offset=64) mat4 inverseProjectionView;
            layout(offset=256) vec3 eye;
            layout(offset=304) vec2 resolution;
        } frame;
        layout(location=0) in vec4 currentClip;
        layout(location=1) in vec4 previousClip;
        layout(location=2) in vec2 surfaceUV;
        layout(location=3) in vec3 world;
        layout(location=4) in vec2 typeAlpha;
        layout(location=0) out vec4 velocity;
        void main(){
            float depth=texelFetch(finalDepth,ivec2(gl_FragCoord.xy),0).r;
            if(gl_FragCoord.z>depth+max(.00001,abs(fwidth(gl_FragCoord.z))*2))discard;
            float type=typeAlpha.x,mask=1;
            if(type>1.5&&type<2.5){vec2 p=surfaceUV*2-1;mask=1-smoothstep(.55,1.0,dot(p,p));if(mask<.01)discard;}
            else {if(type>.5)mask=1-smoothstep(.58,1.0,surfaceUV.y);if(type>2.5)mask*=smoothstep(0.0,.22,surfaceUV.y);}
            vec2 uv=gl_FragCoord.xy/frame.resolution;
            float backgroundDepth=texture(sourceDepth,uv).r;
            vec4 back=frame.inverseProjectionView*vec4(uv.x*2-1,1-uv.y*2,backgroundDepth*2-1,1);
            float gap=length(back.xyz/back.w-frame.eye)-length(world-frame.eye);
            mask*=smoothstep(0.0,type>1.5?.015:.003,gap);
            vec2 value=vec2(0);if(previousClip.w>1e-7&&currentClip.w>1e-7)value=(vec2(previousClip.x,-previousClip.y)/previousClip.w-vec2(currentClip.x,-currentClip.y)/currentClip.w)*.5;
            velocity=vec4(temporalValue(value),0,clamp(mask*typeAlpha.y,0,1));}
        """;
}
