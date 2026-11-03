package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import com.fifthtide.model.GameSettings;
import com.fifthtide.render.vulkan.*;
import java.util.*;
import org.lwjgl.vulkan.VkCommandBuffer;

/** Fixed-camera original flood deformation, rigid hull motion, retirement and reset. CPU ICD only. */
public final class VulkanFloodMotionChecks {
    public static void software(VulkanRenderer renderer)throws Exception {
        var camera=new PerspectiveCamera(60,renderer.width,renderer.height);camera.near=.05f;camera.far=100;
        camera.position.set(2,3,6);camera.lookAt(0,1,0);camera.update();
        var frames=new VulkanFrameHistory();var objects=new VulkanObjectHistory();var state=new SceneState();state.flood=.6f;state.dayProgress=.5f;
        var hull=new Matrix4();
        try(var water=new VulkanWater(renderer)) {
            water.configure(new GameSettings().with(GameSettings.Key.CAUSTICS,0).with(GameSettings.Key.REFLECTIONS,0).with(GameSettings.Key.WATER,0));
            water.initializeSamples(state,0);
            class Pass implements VulkanRenderer.WorldPass {
                VulkanFrameHistory.Frame frame;VulkanObjectHistory.Frame poses;
                public void prepare(VkCommandBuffer cmd){water.prepare(cmd);}public void sky(VkCommandBuffer cmd){}public void capture(VkCommandBuffer cmd,long color,long depth,int w,int h){water.capture(cmd,color,depth,w,h);}public void water(VkCommandBuffer cmd){}
                public int liquidPasses(){return water.liquidPasses();}
                public void prepareLiquid(VkCommandBuffer cmd,int i,long color,long depth,int w,int h){water.prepareLiquid(cmd,i,color,depth,w,h);}
                public void liquid(VkCommandBuffer cmd,int i){water.liquid(cmd,i);}
                public VulkanFrameHistory.Frame temporalFrame(){return frame;}public VulkanObjectHistory.Frame objectFrame(){return poses;}
                @SuppressWarnings("unchecked") public List<VulkanRenderer.Draw> temporalDraws(){try{return (List<VulkanRenderer.Draw>)VulkanWater.class.getMethod("temporalDraws").invoke(water);}catch(NoSuchMethodException missing){return List.of();}catch(ReflectiveOperationException e){throw new AssertionError(e);}}
                public void submitted(){frames.submitted(frame);objects.submitted(poses);}
            }
            var pass=new Pass();renderer.worldPass=pass;
            try {
                for(int step=1;step<=7;step++) {
                    renderer.awaitFrame();if(step==3)hull.setToTranslation(.15f,0,0);if(step==4)frames.invalidate();if(step==5)state.flood=0;if(step==6)state.flood=.6f;
                    state.time=10+step/60f;if(step==2)state.flood=.65f;if(step==7)state.flood=.7f;
                    water.update(camera,state,1/60f,0,0,0,0,hull);water.liquids(camera,state,1/60f,0,false,null,hull,List.of());
                    pass.frame=frames.prepare(step,0,state.time,1/60f,camera,renderer.worldWidth(),renderer.worldHeight(),renderer.width,renderer.height,renderer.generation);
                    var inputs=new ArrayList<VulkanObjectHistory.Input>();for(var draw:pass.temporalDraws())inputs.add(new VulkanObjectHistory.Input(draw.historyKey(),draw.mvp(),false));
                    pass.poses=objects.prepare(step,pass.frame.reset(),inputs);
                    renderer.render(List.of(),true);float[] data=VulkanMotionChecks.read(renderer,renderer.temporalMotion());int changed=0;
                    for(float f:data){if(!Float.isFinite(f))throw new AssertionError("Non-finite flood motion");if(Math.abs(f)>.000001f)changed++;}
                    if((step==1||step==4||step==5||step==6)&&changed!=0)throw new AssertionError("Flood new/reset/retired surface retained history: "+changed);
                    if((step==2||step==3||step==7)&&changed<20)throw new AssertionError("Original flood has no deformation/rigid motion step="+step+" changed="+changed);
                    renderer.render(List.of(),true);if(!Arrays.equals(data,VulkanMotionChecks.read(renderer,renderer.temporalMotion())))throw new AssertionError("Frozen flood advanced previous vertices");
                    System.out.println("PASS original flood temporal step="+step+" moving components="+changed);
                }
            }finally{renderer.awaitFrame();renderer.worldPass=null;}
        }
    }
}
