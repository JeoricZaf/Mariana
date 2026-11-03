package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.Matrix4;
import com.fifthtide.render.vulkan.*;
import java.awt.image.BufferedImage;
import java.nio.*;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.util.shaderc.Shaderc.*;

/** Compiles the production effect adaptations on CPU, with no Vulkan instance or window. */
public final class VulkanEffectsChecks {
    /** Called only inside the explicit CPU-driver fixture, reusing its existing world resources. */
    public static void software(VulkanRenderer renderer,VulkanWater water,Path output)throws Exception {
        var field=VulkanWater.class.getDeclaredField("breakers");field.setAccessible(true);var effect=(VulkanBreakers)field.get(water);
        field=VulkanBreakers.class.getDeclaredField("crests");field.setAccessible(true);var crests=(VulkanResources.Buffer)field.get(effect);
        var camera=new PerspectiveCamera(60,renderer.width,renderer.height);camera.near=.05f;camera.far=120;
        Vector3 sun=new Vector3(.4f,.8f,-.3f).nor();renderer.awaitFrame();
        effect.update(camera,sun,20,1,0,2,renderer.width,renderer.height);
        float[] values=new float[Math.toIntExact(crests.size/4)];
        try(var copy=new VulkanResources.Buffer(renderer.context,crests.size,VK_BUFFER_USAGE_TRANSFER_DST_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT)) {
            renderer.context.immediate(cmd->{effect.prepare(cmd);try(MemoryStack s=MemoryStack.stackPush()) {
                var barrier=VkBufferMemoryBarrier.calloc(1,s).sType$Default().buffer(crests.handle).size(VK_WHOLE_SIZE)
                    .srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).srcAccessMask(VK_ACCESS_SHADER_WRITE_BIT).dstAccessMask(VK_ACCESS_TRANSFER_READ_BIT);
                vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,0,null,barrier,null);
                vkCmdCopyBuffer(cmd,crests.handle,copy.handle,VkBufferCopy.calloc(1,s).size(crests.size));
                barrier.buffer(copy.handle).srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_HOST_READ_BIT);
                vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,null,barrier,null);
            }});
            ByteBuffer.wrap(copy.read()).order(ByteOrder.nativeOrder()).asFloatBuffer().get(values);
        }
        int active=0,target=-1;
        for(float value:values)if(!Float.isFinite(value))throw new AssertionError("Nonfinite breaker data");
        for(int i=0;i<values.length;i+=12)if(values[i+11]>.5f){active++;if(values[i+3]>.9f&&values[i+3]<1.2f)target=i;}
        if(active==0||target<0)throw new AssertionError("No active curtains/spray from original coastal compute");
        camera.position.set(values[target]+4,values[target+1]+2,values[target+2]+6);camera.lookAt(values[target],values[target+10]+.5f,values[target+2]);camera.update();
        var original=renderer.worldPass;boolean[] visible={true};
        renderer.worldPass=new VulkanRenderer.WorldPass(){
            public void prepare(VkCommandBuffer cmd){effect.prepare(cmd);}
            public void sky(VkCommandBuffer cmd){}
            public void capture(VkCommandBuffer cmd,long color,long depth,int w,int h){}
            public void water(VkCommandBuffer cmd){if(visible[0])effect.draw(cmd);}
        };
        try {
            effect.update(camera,sun,20,1,0,1,renderer.width,renderer.height);var curtain=renderer.render(List.of(),true);
            visible[0]=false;var clear=renderer.render(List.of(),true);visible[0]=true;
            effect.update(camera,sun,20,1,0,2,renderer.width,renderer.height);var spray=renderer.render(List.of(),true);
            var repeat=renderer.render(List.of(),true);
            int curtainPixels=difference(curtain,clear),sprayPixels=difference(curtain,spray);
            if(curtainPixels==0||sprayPixels==0||difference(spray,repeat)!=0)throw new AssertionError("Breaker raster contribution/repeat: "+curtainPixels+"/"+sprayPixels);
            effect.update(camera,sun,20.1f,1,0,2,renderer.width,renderer.height);var moving=renderer.render(List.of(),true);
            if(difference(spray,moving)==0)throw new AssertionError("Breaker motion stopped");
            try(var shapes=new VulkanShapes(renderer)) {
                var wall=shapes.build(b->b.rect(new Vector3(-1,-1,-.99f),new Vector3(1,-1,-.99f),new Vector3(1,1,-.99f),new Vector3(-1,1,-.99f),Vector3.Z));
                var wallDraw=List.of(shapes.draw(wall,new Matrix4(),new Matrix4(),.3f,.4f,.5f));
                visible[0]=false;var opaque=renderer.render(wallDraw,true);visible[0]=true;
                if(difference(opaque,renderer.render(wallDraw,true))!=0)throw new AssertionError("Transparent breakers ignored opaque depth");
            }
            ImageIO.write(curtain,"PNG",output.resolve("curtains.png").toFile());ImageIO.write(spray,"PNG",output.resolve("curtains-spray.png").toFile());
            System.out.println("PASS software original breakers active="+active+" curtain pixels="+curtainPixels+" spray pixels="+sprayPixels+" motion, opaque depth occlusion and exact frozen repeat");
        }finally{renderer.worldPass=original;}
    }
    private static int difference(BufferedImage a,BufferedImage b){int n=0;for(int y=0;y<a.getHeight();y++)for(int x=0;x<a.getWidth();x++)if(a.getRGB(x,y)!=b.getRGB(x,y))n++;return n;}
    public static void main(String[] args) {
        long compiler=shaderc_compiler_initialize(),options=shaderc_compile_options_initialize();
        if(compiler==0||options==0)throw new AssertionError("Shader compiler unavailable");
        try {
            shaderc_compile_options_set_target_env(options,shaderc_target_env_vulkan,shaderc_env_version_vulkan_1_0);
            String[] names={"rain.vert","rain.frag","breakers.comp","breakers.vert","breakers.frag","hullwater.vert","flow.vert","flow.frag","fluid-particle.vert","fluid-particle.frag","fluid-screen.vert","fluid-blur.frag","fluid-compose.frag","water-motion.vert","water-motion.frag"};
            String[] sources={VulkanRain.vertex(),VulkanRain.fragment(),VulkanBreakers.shader("comp"),VulkanBreakers.shader("vert"),VulkanBreakers.shader("frag"),VulkanWater.hullVertex(),VulkanWater.flowShader(true),VulkanWater.flowShader(false),VulkanFluid.shader("fluid-particle.vert"),VulkanFluid.shader("fluid-particle.frag"),VulkanFluid.shader("fluid-screen.vert"),VulkanFluid.shader("fluid-blur.frag"),VulkanFluid.shader("fluid-compose.frag"),VulkanWater.motionVertex(),VulkanWaterMotion.FRAGMENT};
            for(int i=0;i<names.length;i++) {
                int kind=names[i].endsWith(".comp")?shaderc_glsl_compute_shader:names[i].endsWith(".vert")?shaderc_glsl_vertex_shader:shaderc_glsl_fragment_shader;
                long result=shaderc_compile_into_spv(compiler,sources[i],kind,names[i],"main",options);
                try{if(result==0||shaderc_result_get_compilation_status(result)!=shaderc_compilation_status_success)throw new AssertionError(names[i]+": "+(result==0?"no result":shaderc_result_get_error_message(result)));}
                finally{if(result!=0)shaderc_result_release(result);}
            }
            if(sources[3].contains("gl_PointSize")||sources[3].contains("gl_VertexID")||!sources[3].contains("uint(gl_VertexIndex)/6u"))throw new AssertionError("Spray requires unsupported point rasterization");
            System.out.println("PASS CPU original rain/breaker/liquid Vulkan shaders="+names.length+" (no device/window)");
        }finally{shaderc_compile_options_release(options);shaderc_compiler_release(compiler);}
    }
}
