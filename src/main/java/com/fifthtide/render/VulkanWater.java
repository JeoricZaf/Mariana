package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.*;
import com.fifthtide.render.vulkan.*;
import com.fifthtide.model.GameSettings;
import java.nio.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;
import static com.fifthtide.render.vulkan.VulkanContext.check;
import static org.lwjgl.system.MemoryUtil.*;

/** Original ocean material, FFT, bathymetry, foam and sky in native Vulkan passes. */
public final class VulkanWater implements VulkanRenderer.WorldPass,AutoCloseable {
    private final VulkanRenderer renderer;
    private final VulkanContext c;
    private final CoastField coast=new CoastField();
    public VulkanOcean ocean;
    public VulkanWake wake;
    private VulkanResources.Image coastTexture,foam,sceneColor,sceneDepth;
    private VulkanResources.Image renderedDisplacement,renderedDerivatives,renderedWake;
    private VulkanCaustics caustics;
    private VulkanRain rain;
    private VulkanBreakers breakers;
    private VulkanWaterMotion motion;
    private final VulkanResources.Buffer[] uniforms=new VulkanResources.Buffer[4];
    private final long[] sets=new long[4];
    private VulkanLiquids liquids;
    private long hullPipeline,flowPipeline;
    private VulkanResources.Mesh mesh,quad;
    private long descriptorLayout,pool,set,layout,waterPipeline,skyPipeline;
    private final ByteBuffer parameters=memCalloc(496);
    private SceneState scene;
    private PerspectiveCamera camera;
    private float dt,roughness,warning,active;
    private int side;
    private boolean sceneInitialized,closed;
    private float recordedTime=Float.NaN,recordedRoughness=Float.NaN;
    private int publishedGeneration;
    private GameSettings quality=new GameSettings();
    private boolean descriptorsDirty;
    private WaterLod detail=WaterLod.NORMAL;
    public VulkanWater(VulkanRenderer renderer) {
        this.renderer=renderer;c=renderer.context;
        try(MemoryStack s=MemoryStack.stackPush()) {
            ocean=new VulkanOcean(c,coast);wake=new VulkanWake(c);
            renderedDisplacement=VulkanResources.sampledImage(c,256,256,VK_FORMAT_R32G32B32A32_SFLOAT,VK_IMAGE_USAGE_TRANSFER_DST_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT,4,9,true);
            renderedDerivatives=VulkanResources.sampledImage(c,256,256,VK_FORMAT_R16G16B16A16_SFLOAT,VK_IMAGE_USAGE_TRANSFER_DST_BIT,4,9,true);
            renderedWake=VulkanResources.sampledImage(c,512,512,VK_FORMAT_R32G32B32A32_SFLOAT,VK_IMAGE_USAGE_TRANSFER_DST_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT,1,10,false);
            coastTexture=VulkanResources.floatTexture(c,1024,1024,coast.data);
            foam=VulkanResources.sampledImage(c,1024,1024,VK_FORMAT_R16G16B16A16_SFLOAT,VK_IMAGE_USAGE_STORAGE_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT|VK_IMAGE_USAGE_TRANSFER_DST_BIT,1,11,true);
            try(var generator=new VulkanCompute(c,"foam-vulkan.comp",VulkanModel.resource("shaders/foam.comp").readString().replace("#version 430","#version 450"),0,new VulkanResources.Buffer[0],foam)) {
                c.immediate(cmd->{VulkanResources.imageBarrier(cmd,foam,0,11,VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_GENERAL,0,VK_ACCESS_SHADER_WRITE_BIT,VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT);
                    generator.record(cmd,null,128,128,1);VulkanResources.generateMips(cmd,foam,VK_ACCESS_SHADER_WRITE_BIT,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT);});
            }
            caustics=new VulkanCaustics(c,renderedDerivatives,320,160);
            rain=new VulkanRain(renderer);
            breakers=new VulkanBreakers(renderer,coast,coastTexture,renderedDisplacement,foam);
            for(int i=0;i<4;i++)uniforms[i]=new VulkanResources.Buffer(c,496,VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            liquids=new VulkanLiquids(renderer);
            var bindings=VkDescriptorSetLayoutBinding.calloc(9,s);
            for(int i=0;i<9;i++)bindings.get(i).binding(i).descriptorCount(1).descriptorType(i==0?VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER:VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).stageFlags(VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT);
            LongBuffer p=s.mallocLong(1);check(vkCreateDescriptorSetLayout(c.device,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(bindings),null,p),"water descriptors");descriptorLayout=p.get(0);
            var sizes=VkDescriptorPoolSize.calloc(2,s);sizes.get(0).type(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(4);sizes.get(1).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(32);
            check(vkCreateDescriptorPool(c.device,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(4).pPoolSizes(sizes),null,p),"water pool");pool=p.get(0);
            LongBuffer allocated=s.mallocLong(4);check(vkAllocateDescriptorSets(c.device,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(pool).pSetLayouts(s.longs(descriptorLayout,descriptorLayout,descriptorLayout,descriptorLayout)),allocated),"water sets");
            for(int i=0;i<4;i++)sets[i]=allocated.get(i);set=sets[0];
            check(vkCreatePipelineLayout(c.device,VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(descriptorLayout)),null,p),"water layout");layout=p.get(0);
            waterPipeline=VulkanPipeline.graphics(c,renderer.renderPass(),layout,vertex(),fragment(),true,true,false,true,VulkanPipeline.VertexInput.POSITION,false,VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST,renderer.samples);
            skyPipeline=VulkanPipeline.graphics(c,renderer.renderPass(),layout,SKY_VERTEX,skyFragment(),false,false,false,false,VulkanPipeline.VertexInput.POSITION,true,VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST,renderer.samples);
            hullPipeline=VulkanPipeline.graphics(c,renderer.renderPass(),layout,hullVertex(),fragment(),true,true,false,false,VulkanPipeline.VertexInput.POSITION_NORMAL,false,VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST,renderer.samples);
            flowPipeline=VulkanPipeline.graphics(c,renderer.renderPass(),layout,flowShader(true),flowShader(false),true,false,false,false,VulkanPipeline.VertexInput.MESH,true,VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST,renderer.samples);
            mesh=grid(detail);
            quad=new VulkanResources.Mesh(c,new float[]{-1,-1,0,0,0,1,0,0, 1,-1,0,0,0,1,1,0, 1,1,0,0,0,1,1,1, -1,1,0,0,0,1,0,1},new int[]{0,1,2,2,3,0});
        }catch(RuntimeException|Error e){close();throw e;}
    }
    public void update(PerspectiveCamera camera,SceneState scene,float dt,float roughness,float warning,int side,float active,Matrix4 hull) {
        renderer.awaitFrame();ocean.collectSamples();wake.collectSamples();
        this.camera=camera;this.scene=scene;this.dt=dt;this.roughness=roughness;this.warning=warning;this.side=side;this.active=active;
        wake.prepare(scene,dt);
        putMatrix(0,camera.combined);putMatrix(64,camera.invProjectionView);putMatrix(128,hull);putMatrix(192,new Matrix4(hull).inv());
        parameters.putFloat(256,camera.position.x).putFloat(260,camera.position.y).putFloat(264,camera.position.z).putFloat(268,ocean.sampleTime());
        float progress=MathUtils.clamp(scene.dayProgress,0,1),angle=.055f+progress*(MathUtils.PI-.11f);
        Vector3 sun=new Vector3(MathUtils.cos(angle),MathUtils.sin(angle),-.35f).nor();
        parameters.putFloat(272,sun.x).putFloat(276,sun.y).putFloat(280,sun.z).putFloat(284,MathUtils.clamp(Math.max(scene.storm,scene.rain*.65f),0,1))
            .putFloat(288,warning).putFloat(292,side).putFloat(296,active).putFloat(300,ocean.sampleRoughness())
            .putFloat(304,renderer.worldWidth()).putFloat(308,renderer.worldHeight()).putFloat(312,detail.near).putFloat(316,detail.far)
            .putFloat(320,progress).putFloat(324,MathUtils.clamp(scene.lightning,0,1)).putFloat(328,MathUtils.clamp(scene.heatwave?Math.max(.55f,scene.heat):scene.heat*.38f,0,1))
            .putFloat(332,MathUtils.clamp(scene.fogAmount,0,1)).putInt(336,0).putInt(340,0).putFloat(344,OceanSpectrum.wind(roughness))
            .putInt(348,new int[]{0,12,24}[quality.get(GameSettings.Key.REFLECTIONS)]).putInt(352,quality.get(GameSettings.Key.CAUSTICS)>0?1:0);
        breakers.update(camera,sun,ocean.sampleTime(),ocean.sampleRoughness(),parameters.getFloat(284),quality.get(GameSettings.Key.EFFECTS),renderer.worldWidth(),renderer.worldHeight());
    }
    public void configure(GameSettings next) {
        renderer.awaitFrame();WaterLod requested=WaterLod.values()[next.get(GameSettings.Key.WATER)];
        if(requested!=detail){var replacement=grid(requested);mesh.close();mesh=replacement;detail=requested;}
        if(next.get(GameSettings.Key.CAUSTICS)!=quality.get(GameSettings.Key.CAUSTICS)) {
            var replacement=next.get(GameSettings.Key.CAUSTICS)==2?new VulkanCaustics(c,renderedDerivatives,320,160):new VulkanCaustics(c,renderedDerivatives,80,40);
            caustics.close();caustics=replacement;descriptorsDirty=true;publishedGeneration=0;
        }
        liquids.configure(next);quality=next;
    }
    public void initializeSamples(SceneState scene,float roughness) {
        wake.prepare(scene,0);
        c.immediate(cmd->{ocean.record(cmd,scene.time,0,roughness);ocean.recordSamples(cmd,scene.time,roughness);wake.record(cmd,scene,0,0);});
        ocean.collectSamples();wake.collectSamples();recordedTime=scene.time;recordedRoughness=roughness;
    }
    public float height(float x,float z){return ocean.height(x,z)+wake.height(x,z)+WaterHazard.height(x,z,warning,side)*active;}
    public void waveState(float warning,int side,float active){this.warning=warning;this.side=side;this.active=active;}
    public void weatherSurfaces(java.util.List<WeatherSurfaces.Placed> surfaces){rain.update(camera,scene,quality.get(GameSettings.Key.WEATHER),surfaces,ocean.maximumHeight,this::height);}
    private void putMatrix(int offset,Matrix4 m){for(int i=0;i<16;i++)parameters.putFloat(offset+i*4,m.val[i]);}
    public void prepare(VkCommandBuffer cmd) {
        resizeTargets();
        for(int slot=0;slot<4;slot++) {
            try(MemoryStack s=MemoryStack.stackPush()) {
                ByteBuffer values=s.malloc(496);values.put(parameters.duplicate()).flip();
                boolean hull=slot==1;
                values.putInt(336,slot==1||slot==2?1:0);
                if(slot>0)values.putFloat(268,scene.time);
                if(slot==2){Matrix4 identity=new Matrix4();for(int i=0;i<16;i++)values.putFloat(128+i*4,identity.val[i]);}
                if(slot==3)values.putFloat(284,scene.storm);
                var geometry=liquids.geometry;
                values.putInt(340,slot==2?0:Math.min(8,hull?geometry.hullCount:geometry.seaCount));
                float[] impacts=hull?geometry.hullImpacts:geometry.seaImpacts;
                for(int i=0;i<32;i++)values.putFloat(368+i*4,impacts[i]);
                uniforms[slot].write(values);
            }
        }
        if(publishedGeneration!=ocean.sampleGeneration()) {
            VulkanResources.copySampled(cmd,ocean.displacement,renderedDisplacement);
            VulkanResources.copySampled(cmd,ocean.derivatives,renderedDerivatives);
            VulkanResources.copySampled(cmd,wake.texture,renderedWake);
            caustics.record(cmd,new Vector3(parameters.getFloat(272),parameters.getFloat(276),parameters.getFloat(280)));
            publishedGeneration=ocean.sampleGeneration();
        }
        breakers.prepare(cmd);
    }
    public boolean ready(){return scene!=null;}
    public java.util.List<VulkanRenderer.Draw> temporalDraws(){return liquids.temporalDraws();}
    public void prepareMotion(VkCommandBuffer cmd,long pass,VulkanResources.Image depth,VulkanFrameHistory.Frame frame) {
        if(motion==null||motion.renderPass!=pass) {
            if(motion!=null)motion.close();
            motion=new VulkanWaterMotion(c,pass,depth,uniforms[0],renderedDisplacement,renderedWake,coastTexture);
        }
        motion.prepare(parameters,frame.reset());
        rain.prepareMotion(pass,depth,frame);
        liquids.prepareMotion(pass,depth,frame,uniforms[3]);
    }
    public void motion(VkCommandBuffer cmd){if(motion!=null)motion.draw(cmd,mesh);}
    public void transparentMotion(VkCommandBuffer cmd){liquids.motion(cmd);rain.motion(cmd);}
    public void materialMasks(VkCommandBuffer cmd){liquids.masks(cmd);rain.masks(cmd);}
    public void motionComplete(VkCommandBuffer cmd){if(motion!=null)motion.complete(cmd);}
    public void submitted(){if(motion!=null)motion.submitted();liquids.submitted();rain.submitted();}
    /** Next frame consumes these completed fields for both rendering and CPU queries. */
    public void finish(VkCommandBuffer cmd) {
        if(scene.time==recordedTime&&roughness==recordedRoughness)return;
        float hullAverage=(ocean.height(-4,0)+ocean.height(4,0)+ocean.height(0,6.5f)+ocean.height(0,-6.5f))*.25f;
        ocean.record(cmd,scene.time,dt,roughness);ocean.recordSamples(cmd,scene.time,roughness);
        wake.record(cmd,scene,dt,ocean.height(0,0)-hullAverage);
        recordedTime=scene.time;recordedRoughness=roughness;
    }
    public void sky(VkCommandBuffer cmd){draw(cmd,skyPipeline,quad);}
    public void water(VkCommandBuffer cmd){draw(cmd,waterPipeline,mesh);breakers.draw(cmd);}
    public void weather(VkCommandBuffer cmd){rain.draw(cmd);}
    void liquids(PerspectiveCamera camera,SceneState state,float dt,float phase,boolean bucketVisible,com.badlogic.gdx.graphics.g3d.ModelInstance bucket,Matrix4 hull,java.util.List<WeatherSurfaces.Placed> obstacles) {
        liquids.update(camera,state,dt,phase,bucketVisible,bucket,hull,obstacles,this);
    }
    private int layer(int index) {
        for(int type=0;type<4;type++)if(switch(type){case 0->liquids.flooded;case 1->liquids.bucket();case 2->liquids.flow();default->liquids.fluid();}) {
            if(index--==0)return type;
        }
        throw new IndexOutOfBoundsException("Liquid pass");
    }
    public int liquidPasses(){return (liquids.flooded?1:0)+(liquids.bucket()?1:0)+(liquids.flow()?1:0)+(liquids.fluid()?1:0);}
    public void prepareLiquid(VkCommandBuffer cmd,int index,long color,long depth,int width,int height) {
        capture(cmd,color,depth,width,height);
        if(layer(index)==2)liquids.captureFlowDepth(cmd,sceneDepth);
        if(layer(index)==3)liquids.prepareFluid(cmd,sceneColor,sceneDepth,foam);
    }
    public void liquid(VkCommandBuffer cmd,int index) {
        int type=layer(index);if(type==3){liquids.drawFluid(cmd);return;}
        try(MemoryStack s=MemoryStack.stackPush()) {
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,type==2?flowPipeline:hullPipeline);
            vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(sets[type+1]),null);
            if(type==0)liquids.drawFlood(cmd);else liquids.drawFlow(cmd,type==1);
        }
    }
    private void draw(VkCommandBuffer cmd,long pipeline,VulkanResources.Mesh mesh) {
        try(MemoryStack s=MemoryStack.stackPush()) {
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,pipeline);vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(set),null);
            vkCmdBindVertexBuffers(cmd,0,s.longs(mesh.vertices.handle),s.longs(0));vkCmdBindIndexBuffer(cmd,mesh.indices.handle,0,VK_INDEX_TYPE_UINT32);vkCmdDrawIndexed(cmd,mesh.indexCount,1,0,0,0);
        }
    }
    private void resizeTargets() {
        boolean resized=sceneColor==null||sceneColor.width!=renderer.worldWidth()||sceneColor.height!=renderer.worldHeight();
        if(!resized&&!descriptorsDirty)return;
        if(resized) {
        if(sceneColor!=null)sceneColor.close();if(sceneDepth!=null)sceneDepth.close();sceneInitialized=false;
        sceneColor=VulkanResources.sampledImage(c,renderer.worldWidth(),renderer.worldHeight(),renderer.format,VK_IMAGE_USAGE_TRANSFER_DST_BIT,1,1,false);
        sceneDepth=new VulkanResources.Image(c,renderer.worldWidth(),renderer.worldHeight(),VK_FORMAT_D32_SFLOAT,VK_IMAGE_USAGE_TRANSFER_DST_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT|VK_IMAGE_USAGE_SAMPLED_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
        try(MemoryStack s=MemoryStack.stackPush()) {
            LongBuffer p=s.mallocLong(1);check(vkCreateSampler(c.device,VkSamplerCreateInfo.calloc(s).sType$Default().minFilter(VK_FILTER_NEAREST).magFilter(VK_FILTER_NEAREST)
                .addressModeU(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeV(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).addressModeW(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE).maxAnisotropy(1),null,p),"depth sampler");sceneDepth.sampler=p.get(0);
        }
        }
        try(MemoryStack s=MemoryStack.stackPush()) {
            var images=new VulkanResources.Image[]{renderedDisplacement,renderedDerivatives,coastTexture,renderedWake,foam,sceneColor,sceneDepth,caustics.texture};
            for(int slot=0;slot<4;slot++) {long set=sets[slot];
            var writes=VkWriteDescriptorSet.calloc(9,s);writes.get(0).sType$Default().dstSet(set).dstBinding(0).descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1).pBufferInfo(VkDescriptorBufferInfo.calloc(1,s).buffer(uniforms[slot].handle).range(496));
            for(int i=0;i<images.length;i++)writes.get(i+1).sType$Default().dstSet(set).dstBinding(i+1).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1)
                .pImageInfo(VkDescriptorImageInfo.calloc(1,s).sampler(images[i].sampler).imageView(images[i].view).imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL));
            vkUpdateDescriptorSets(c.device,writes,null);
            }
            descriptorsDirty=false;
        }
    }
    public void capture(VkCommandBuffer cmd,long color,long depth,int w,int h) {
        copy(cmd,color,sceneColor,VK_IMAGE_ASPECT_COLOR_BIT);
        // Fixed-function depth resolve writes at COLOR_ATTACHMENT_OUTPUT, unlike depth testing.
        VulkanResources.transition(cmd,depth,VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT|VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT,VK_ACCESS_TRANSFER_READ_BIT,VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT|VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT|VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
        copy(cmd,depth,sceneDepth,VK_IMAGE_ASPECT_DEPTH_BIT);
        VulkanResources.transition(cmd,depth,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL,VK_ACCESS_TRANSFER_READ_BIT,VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_READ_BIT|VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
        sceneInitialized=true;
    }
    private void copy(VkCommandBuffer cmd,long from,VulkanResources.Image to,int aspect) {
        VulkanResources.transition(cmd,to.handle,sceneInitialized?VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL:VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,sceneInitialized?VK_ACCESS_SHADER_READ_BIT:0,VK_ACCESS_TRANSFER_WRITE_BIT,sceneInitialized?VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT:VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,aspect);
        try(MemoryStack s=MemoryStack.stackPush()) {
            var copy=VkImageCopy.calloc(1,s);copy.srcSubresource().aspectMask(aspect).layerCount(1);copy.dstSubresource().aspectMask(aspect).layerCount(1);copy.extent().set(to.width,to.height,1);
            vkCmdCopyImage(cmd,from,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,to.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,copy);
        }
        VulkanResources.transition(cmd,to.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_TRANSFER_WRITE_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,aspect);
    }
    private VulkanResources.Mesh grid(WaterLod lod) {
        int n=lod.segments,side=n+1,vertices=side*side;float[] v=new float[(vertices+16)*8];int[] indices=new int[n*n*6+24];int p=0;
        for(int z=0;z<=n;z++)for(int x=0;x<=n;x++) {
            float u=x/(float)n*2-1,w=z/(float)n*2-1;
            v[p]=Math.signum(u)*(float)Math.pow(Math.abs(u),2.35f)*700;
            v[p+1]=Math.max(.03f,700*2.35f*(float)Math.pow(Math.max(Math.abs(u),Math.abs(w)),1.35f)*2/n);
            v[p+2]=Math.signum(w)*(float)Math.pow(Math.abs(w),2.35f)*700;v[p+4]=1;p+=8;
        }
        int t=0;for(int z=0;z<n;z++)for(int x=0;x<n;x++){int a=z*side+x,b=a+1,d=a+side,e=d+1;for(int i:new int[]{a,d,b,b,d,e})indices[t++]=i;}
        float[][] quads={{-20000,-20000,20000,-700},{-20000,700,20000,20000},{-20000,-700,-700,700},{700,-700,20000,700}};
        for(int q=0;q<4;q++){float[] b=quads[q],points={b[0],b[1],b[2],b[1],b[2],b[3],b[0],b[3]};for(int j=0;j<4;j++){v[p]=points[j*2];v[p+1]=200;v[p+2]=points[j*2+1];v[p+4]=1;p+=8;}for(int i:new int[]{0,1,2,2,3,0})indices[t++]=vertices+q*4+i;}
        return new VulkanResources.Mesh(c,v,indices);
    }
    private static final String PARAMETERS="""
        layout(std140,set=0,binding=0) uniform Water {
            layout(offset=0) mat4 u_projectionView;
            layout(offset=64) mat4 u_invProjectionView;
            layout(offset=128) mat4 u_hullTransform;
            layout(offset=192) mat4 u_inverseHullTransform;
            layout(offset=256) vec3 u_cameraPosition; layout(offset=268) float u_time;
            layout(offset=272) vec3 u_sunDirection; layout(offset=284) float u_storm;
            layout(offset=288) vec3 u_wave; layout(offset=300) float u_roughness;
            layout(offset=304) vec2 u_resolution; layout(offset=312) vec2 u_waterLod;
            layout(offset=320) float u_dayProgress; float u_lightning; float u_heat; float u_fogAmount;
            layout(offset=336) int u_hull; int u_flowCount; float u_windSpeed; int u_reflectionSteps;
            layout(offset=352) int u_causticsEnabled;
            layout(offset=368) vec4 u_flowImpacts[8];
        };
        layout(set=0,binding=1) uniform sampler2DArray u_displacement;
        layout(set=0,binding=2) uniform sampler2DArray u_derivatives;
        layout(set=0,binding=3) uniform sampler2D u_coast;
        layout(set=0,binding=4) uniform sampler2D u_wake;
        layout(set=0,binding=5) uniform sampler2D u_foamPattern;
        layout(set=0,binding=6) uniform sampler2D u_sceneColor;
        layout(set=0,binding=7) uniform sampler2D u_sceneDepth;
        layout(set=0,binding=8) uniform sampler2DArray u_caustics;
        """;
    private static String source(String name) {
        return VulkanModel.resource("shaders/"+name).readString().replace("#include coast.glsl",VulkanModel.resource("shaders/coast.glsl").readString())
            .replaceAll("(?m)^#version.*$", "").replaceAll("(?m)^uniform [^;]+;", "");
    }
    private static String vertex() {
        return "#version 450\n"+PARAMETERS+source("ocean.vert").replace("attribute vec3 a_position;","layout(location=0) in vec3 a_position;")
            .replace("varying vec3 v_world;","layout(location=0) out vec3 v_world;").replace("varying vec2 v_lag;","layout(location=1) out vec2 v_lag;")
            .replace("varying float v_foam;","layout(location=2) out float v_foam;").replace("varying vec3 v_surfaceNormal;","layout(location=3) out vec3 v_surfaceNormal;")
            .replace("gl_Position=u_projectionView*vec4(v_world,1);","gl_Position=u_projectionView*vec4(v_world,1);gl_Position.y=-gl_Position.y;gl_Position.z=(gl_Position.z+gl_Position.w)*.5;");
    }
    /** Evaluate the SAME authored displacement/coast/hazard/wake vertex algorithm twice.
     * Previous resources and all presentation parameters come from the last submitted frame. */
    static String motionVertex() {
        String original=source("ocean.vert").replaceAll("(?m)^attribute [^;]+;","").replaceAll("(?m)^varying [^;]+;","");
        String current=original.replace("void main()","void currentSurface()").replace("gl_Position=u_projectionView*vec4(v_world,1);","currentClip=u_projectionView*vec4(v_world,1);");
        String prior=original.replace("void main()","void previousSurface()").replace("gl_Position=u_projectionView*vec4(v_world,1);","previousClip=u_projectionView*vec4(v_world,1);");
        var functions=java.util.regex.Pattern.compile("\\b(?:float|vec[234])\\s+(\\w+)\\s*\\(").matcher(original);
        var names=new java.util.LinkedHashSet<String>();names.add("sizes");names.add("v_world");names.add("v_lag");names.add("v_foam");names.add("v_surfaceNormal");
        while(functions.find())names.add(functions.group(1));
        for(String name:names)prior=prior.replaceAll("\\b"+name+"\\b","previous_"+name);
        var uniforms=java.util.regex.Pattern.compile("\\bu_(\\w+)\\b").matcher(prior);
        prior=uniforms.replaceAll(match->switch(match.group(1)){case "displacement"->"previousDisplacement";case "wake"->"previousWake";case "coast"->"u_coast";default->"previous.u_"+match.group(1);});
        String block=PARAMETERS.substring(0,PARAMETERS.indexOf("layout(set=0,binding=1)"));
        String previousBlock=block.replace("binding=0","binding=1").replace("uniform Water","uniform PreviousWater").replace("};","} previous;");
        return "#version 450\n"+block+previousBlock+"""
            layout(location=0) in vec3 a_position;
            layout(location=0) out vec4 currentClip;
            layout(location=1) out vec4 previousClip;
            layout(set=0,binding=2) uniform sampler2DArray u_displacement;
            layout(set=0,binding=3) uniform sampler2DArray previousDisplacement;
            layout(set=0,binding=4) uniform sampler2D u_coast;
            layout(set=0,binding=5) uniform sampler2D u_wake;
            layout(set=0,binding=6) uniform sampler2D previousWake;
            vec3 v_world,v_surfaceNormal,previous_v_world,previous_v_surfaceNormal;
            vec2 v_lag,previous_v_lag;
            float v_foam,previous_v_foam;
            """+current+prior+"""
            void main(){currentSurface();previousSurface();gl_Position=vec4(currentClip.x,-currentClip.y,(currentClip.z+currentClip.w)*.5,currentClip.w);}
            """;
    }
    static String hullVertex() {
        return "#version 450\n"+PARAMETERS+source("hullwater.vert")
            .replace("attribute vec3 a_position,a_normal;","layout(location=0) in vec3 a_position;layout(location=1) in vec3 a_normal;")
            .replace("varying vec3 v_world;","layout(location=0) out vec3 v_world;").replace("varying vec2 v_lag;","layout(location=1) out vec2 v_lag;")
            .replace("varying float v_foam;","layout(location=2) out float v_foam;").replace("varying vec3 v_surfaceNormal;","layout(location=3) out vec3 v_surfaceNormal;")
            .replace("gl_Position=u_projectionView*vec4(v_world,1.0);","gl_Position=u_projectionView*vec4(v_world,1.0);gl_Position.y=-gl_Position.y;gl_Position.z=(gl_Position.z+gl_Position.w)*.5;");
    }
    static String flowShader(boolean vertex) {
        String direction=vertex?"out":"in";
        return "#version 450\n"+PARAMETERS+(vertex?"":"layout(location=0) out vec4 outputColor;\n")+source(vertex?"flow.vert":"flow.frag")
            .replace("attribute vec3 a_position,a_normal;","layout(location=0) in vec3 a_position;layout(location=1) in vec3 a_normal;")
            .replace("attribute vec2 a_texCoord0;","layout(location=2) in vec2 a_texCoord0;").replace("attribute vec4 a_water;","layout(location=3) in vec4 a_water;")
            .replace("varying vec3 v_world,v_normal;","layout(location=0) "+direction+" vec3 v_world;layout(location=1) "+direction+" vec3 v_normal;")
            .replace("varying vec2 v_uv;","layout(location=2) "+direction+" vec2 v_uv;").replace("varying vec4 v_water;","layout(location=3) "+direction+" vec4 v_water;")
            .replace("gl_Position=u_projectionView*vec4(a_position,1.0);","gl_Position=u_projectionView*vec4(a_position,1.0);gl_Position.y=-gl_Position.y;gl_Position.z=(gl_Position.z+gl_Position.w)*.5;")
            .replace("vec4(uv*2.0-1.0,depth*2.0-1.0,1)","vec4(vec2(uv.x,1.0-uv.y)*2.0-1.0,depth*2.0-1.0,1)")
            .replace("vec2 sampleUV=clip.xy/clip.w*.5+.5;","vec2 sampleUV=vec2(clip.x,-clip.y)/clip.w*.5+.5;")
            .replace("normalize(dFdy(v_world))","normalize(-dFdy(v_world))")
            .replace("vec2 refractedUV=clamp(uv+offset", "offset.y=-offset.y;vec2 refractedUV=clamp(uv+offset")
            .replace("gl_FragColor","outputColor");
    }
    private static String fragment() {
        return "#version 450\n"+PARAMETERS+"layout(location=0) out vec4 color;\n"+source("ocean.frag")
            .replace("varying vec3 v_world;","layout(location=0) in vec3 v_world;").replace("varying vec2 v_lag;","layout(location=1) in vec2 v_lag;")
            .replace("varying float v_foam;","layout(location=2) in float v_foam;").replace("varying vec3 v_surfaceNormal;","layout(location=3) in vec3 v_surfaceNormal;")
            .replace("vec4(uv*2.0-1.0,depth*2.0-1.0,1)","vec4(vec2(uv.x,1.0-uv.y)*2.0-1.0,depth*2.0-1.0,1)")
            .replace("return q.xy/q.w*.5+.5;","return vec2(q.x/q.w,-q.y/q.w)*.5+.5;").replace("gl_FragColor","color");
    }
    private static final String SKY_VERTEX="""
        #version 450
        layout(location=0) in vec3 position;
        layout(location=0) out vec2 v_uv;
        void main(){gl_Position=vec4(position.x,-position.y,0,1);v_uv=position.xy*.5+.5;}
        """;
    private static String skyFragment(){return "#version 450\n"+PARAMETERS+"layout(location=0) out vec4 outputColor;\n"+source("sky.frag").replace("varying vec2 v_uv;","layout(location=0) in vec2 v_uv;").replace("gl_FragColor","outputColor");}
    @Override public void close() {
        if(closed)return;closed=true;renderer.awaitDisposal();
        if(motion!=null)motion.close();
        if(liquids!=null)liquids.close();
        if(hullPipeline!=0)vkDestroyPipeline(c.device,hullPipeline,null);if(flowPipeline!=0)vkDestroyPipeline(c.device,flowPipeline,null);
        if(waterPipeline!=0)vkDestroyPipeline(c.device,waterPipeline,null);if(skyPipeline!=0)vkDestroyPipeline(c.device,skyPipeline,null);
        if(layout!=0)vkDestroyPipelineLayout(c.device,layout,null);if(pool!=0)vkDestroyDescriptorPool(c.device,pool,null);if(descriptorLayout!=0)vkDestroyDescriptorSetLayout(c.device,descriptorLayout,null);
        if(mesh!=null)mesh.close();if(quad!=null)quad.close();for(var uniform:uniforms)if(uniform!=null)uniform.close();if(sceneDepth!=null)sceneDepth.close();if(sceneColor!=null)sceneColor.close();
        if(breakers!=null)breakers.close();if(rain!=null)rain.close();if(caustics!=null)caustics.close();if(foam!=null)foam.close();if(coastTexture!=null)coastTexture.close();if(wake!=null)wake.close();if(ocean!=null)ocean.close();memFree(parameters);
        if(renderedWake!=null)renderedWake.close();if(renderedDerivatives!=null)renderedDerivatives.close();if(renderedDisplacement!=null)renderedDisplacement.close();
    }
}
