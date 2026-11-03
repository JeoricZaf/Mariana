package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.Matrix4;
import com.fifthtide.model.GameSettings;
import com.fifthtide.render.vulkan.*;
import java.nio.ByteBuffer;
import java.util.List;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkCommandBuffer;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.vulkan.VK10.*;

/** Native storage for the original flood pool, bucket surface and collision-fed liquid effects. */
final class VulkanLiquids implements AutoCloseable {
    final WaterFlowGeometry geometry=new WaterFlowGeometry();
    private final HullWaterMotion slosh=new HullWaterMotion();
    private final HullRipples ripples=new HullRipples();
    private final VulkanRenderer renderer;
    private VulkanResources.Mesh flood,bucketMotion;
    private final float[] bucketVertices=new float[64*3*3*8];
    private VulkanResources.Buffer flows;
    private VulkanFluid fluid;
    private VulkanFlowMotion flowMotion;
    private final float[] original=new float[68*16*4*8],vertices=new float[original.length];
    private final ByteBuffer packed=memAlloc(WaterFlowGeometry.CAPACITY*48);
    boolean flooded;
    private List<VulkanRenderer.Draw> temporalDraws=List.of();
    List<VulkanRenderer.Draw> temporalDraws(){return temporalDraws;}
    VulkanLiquids(VulkanRenderer renderer) {
        this.renderer=renderer;
        try {
            int[] indices=new int[68*16*6];int v=0,t=0;
            for(int iz=0;iz<68;iz++)for(int ix=0;ix<16;ix++) {
                float z=FloodSurface.MIN_Z+iz*.125f,x=-1+ix*.125f;
                for(float[] p:new float[][]{{x,z},{x,z+.125f},{x+.125f,z+.125f},{x+.125f,z}}) {
                    int o=v*8;original[o]=p[0];original[o+2]=p[1];original[o+4]=1;v++;
                }
                for(int i:new int[]{0,1,2,2,3,0})indices[t++]=v-4+i;
            }
            flood=new VulkanResources.Mesh(renderer.context,original,indices,true);
            int[] bucketIndices=new int[bucketVertices.length/8];for(int i=0;i<bucketIndices.length;i++)bucketIndices[i]=i;
            bucketMotion=new VulkanResources.Mesh(renderer.context,bucketVertices,bucketIndices,true);
            flows=new VulkanResources.Buffer(renderer.context,packed.capacity(),VK_BUFFER_USAGE_VERTEX_BUFFER_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            fluid=new VulkanFluid(renderer);
        }catch(RuntimeException|Error e){close();throw e;}
    }
    void configure(GameSettings settings){geometry.configure(settings);fluid.configure(settings);}
    void update(PerspectiveCamera camera,SceneState state,float dt,float phase,boolean bucketVisible,ModelInstance bucket,Matrix4 hull,List<WeatherSurfaces.Placed> obstacles,VulkanWater water) {
        float[] m=hull.val;
        slosh.advance(dt,m[Matrix4.M10]/Math.max(.1f,m[Matrix4.M11]),m[Matrix4.M12]/Math.max(.1f,m[Matrix4.M11]));
        ripples.advance(dt,state.flood);flooded=state.flood>.0001f;
        if(flooded){FloodGeometry.deform(vertices,original,8,Math.max(0,Math.min(1,state.flood)),state.time,slosh,ripples);flood.updateVertices(vertices);}
        geometry.prepare(state,dt,phase,bucketVisible,bucket,hull,slosh,ripples,obstacles,water::height,water.wake,camera);
        var draws=new java.util.ArrayList<VulkanRenderer.Draw>(2);
        if(flooded)draws.add(new VulkanRenderer.Draw(flood,0,new Matrix4(camera.combined).mul(hull),new Matrix4(),1,1,1,1,false).identified("hull-flood"));
        if(bucket()) {
            int count=geometry.used/WaterFlowGeometry.STRIDE-geometry.bucketStart;
            for(int i=0;i<count;i++)System.arraycopy(geometry.vertices,(geometry.bucketStart+i)*WaterFlowGeometry.STRIDE,bucketVertices,i*8,8);
            bucketMotion.updateVertices(bucketVertices);bucketMotion.indexCount=count;
            draws.add(new VulkanRenderer.Draw(bucketMotion,0,new Matrix4(camera.combined),new Matrix4(),1,1,1,1,false).identified(geometry.bucketTopology));
        }
        temporalDraws=List.copyOf(draws);
        if(geometry.used>0){packed.clear();packed.asFloatBuffer().put(geometry.vertices,0,geometry.used);packed.limit(geometry.used*4);flows.write(packed);}
        fluid.update(camera,state,geometry.fluid);
    }
    boolean bucket(){return geometry.used/12>geometry.bucketStart;}
    boolean flow(){return geometry.bucketStart>0;}
    boolean fluid(){return fluid.visible();}
    void prepareMotion(long pass,VulkanResources.Image depth,VulkanFrameHistory.Frame frame,VulkanResources.Buffer uniform) {
        if(flowMotion==null||flowMotion.renderPass!=pass){if(flowMotion!=null)flowMotion.close();flowMotion=new VulkanFlowMotion(renderer,pass,depth,uniform);}
        flowMotion.prepare(frame,geometry);
    }
    void captureFlowDepth(VkCommandBuffer cmd,VulkanResources.Image depth){if(flowMotion!=null)flowMotion.capture(cmd,depth);}
    void motion(VkCommandBuffer cmd){if(flowMotion!=null)flowMotion.draw(cmd);}
    void masks(VkCommandBuffer cmd){if(flowMotion!=null)flowMotion.masks(cmd);}
    void submitted(){if(flowMotion!=null)flowMotion.submitted();}
    void prepareFluid(VkCommandBuffer cmd,VulkanResources.Image color,VulkanResources.Image depth,VulkanResources.Image foam){fluid.prepare(cmd,color,depth,foam);}
    void drawFluid(VkCommandBuffer cmd){fluid.draw(cmd);}
    void drawFlood(VkCommandBuffer cmd){
        try(MemoryStack s=MemoryStack.stackPush()) {
            vkCmdBindVertexBuffers(cmd,0,s.longs(flood.vertices.handle),s.longs(0));vkCmdBindIndexBuffer(cmd,flood.indices.handle,0,VK_INDEX_TYPE_UINT32);
            vkCmdDrawIndexed(cmd,flood.indexCount,1,0,0,0);
        }
    }
    void drawFlow(VkCommandBuffer cmd,boolean bucket){
        try(MemoryStack s=MemoryStack.stackPush()) {
            vkCmdBindVertexBuffers(cmd,0,s.longs(flows.handle),s.longs(0));
            vkCmdDraw(cmd,bucket?geometry.used/12-geometry.bucketStart:geometry.bucketStart,1,bucket?geometry.bucketStart:0,0);
        }
    }
    public void close(){renderer.awaitDisposal();if(flowMotion!=null)flowMotion.close();if(fluid!=null)fluid.close();if(flows!=null)flows.close();if(bucketMotion!=null)bucketMotion.close();if(flood!=null)flood.close();memFree(packed);}
}
