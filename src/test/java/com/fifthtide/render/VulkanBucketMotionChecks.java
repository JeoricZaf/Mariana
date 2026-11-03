package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.*;
import com.fifthtide.model.GameSettings;
import com.fifthtide.render.vulkan.*;
import java.util.*;
import org.lwjgl.vulkan.VkCommandBuffer;

/** Actual volume-correct bucket geometry, not a proxy disk. Entry point requires a CPU ICD. */
public final class VulkanBucketMotionChecks {
    public static void software(VulkanRenderer renderer)throws Exception {
        var camera=new PerspectiveCamera(60,renderer.width,renderer.height);camera.near=.05f;camera.far=100;
        camera.position.set(0,2,1.5f);camera.lookAt(0,1.4f,0);camera.update();
        var frames=new VulkanFrameHistory();var objects=new VulkanObjectHistory();
        var scene=new SceneState();scene.flood=.6f;scene.bailing=true;scene.dayProgress=.5f;
        var bucket=CpuRig.load("models/realistic/bucket.g3dj");bucket.transform.setToTranslation(0,1.5f,0);
        var hull=new Matrix4();
        try(var water=new VulkanWater(renderer);var shapes=new VulkanShapes(renderer)) {
            water.configure(new GameSettings().with(GameSettings.Key.CAUSTICS,0).with(GameSettings.Key.REFLECTIONS,0).with(GameSettings.Key.WATER,0));
            water.initializeSamples(scene,0);
            var wall=shapes.build(b->b.rect(new Vector3(-1,-1,.9999f),new Vector3(1,-1,.9999f),new Vector3(1,1,.9999f),new Vector3(-1,1,.9999f),Vector3.Z));
            var held=shapes.draw(wall,new Matrix4(),new Matrix4(),.3f,.4f,.5f).inForeground().identified("bucket-held-coverage");
            class Pass implements VulkanRenderer.WorldPass {
                VulkanFrameHistory.Frame frame;VulkanObjectHistory.Frame poses;
                public void prepare(VkCommandBuffer cmd){water.prepare(cmd);}public void sky(VkCommandBuffer cmd){}
                public void capture(VkCommandBuffer cmd,long color,long depth,int w,int h){water.capture(cmd,color,depth,w,h);}public void water(VkCommandBuffer cmd){}
                public int liquidPasses(){return water.liquidPasses()>1?1:0;}
                public void prepareLiquid(VkCommandBuffer cmd,int i,long color,long depth,int w,int h){water.prepareLiquid(cmd,1,color,depth,w,h);}
                public void liquid(VkCommandBuffer cmd,int i){water.liquid(cmd,1);}
                public VulkanFrameHistory.Frame temporalFrame(){return frame;}public VulkanObjectHistory.Frame objectFrame(){return poses;}
                public List<VulkanRenderer.Draw> temporalDraws(){return water.temporalDraws();}
                public void submitted(){frames.submitted(frame);objects.submitted(poses);water.submitted();}
            }
            var pass=new Pass();renderer.worldPass=pass;
            try {
                for(int step=1;step<=9;step++) {
                    renderer.awaitFrame();
                    if(step==3||step==7||step==8||step==9)bucket.transform.translate(.08f,0,0);
                    if(step==4)frames.invalidate();if(step==5)scene.bailing=false;if(step==6)scene.bailing=true;
                    if(step==7){camera.position.x+=.04f;camera.update();}
                    scene.time=10+step/60f;float phase=step==1?.12f:.30f;
                    water.update(camera,scene,1/60f,0,0,0,0,hull);water.liquids(camera,scene,1/60f,phase,true,bucket,hull,List.of());
                    pass.frame=frames.prepare(step,0,scene.time,1/60f,camera,renderer.worldWidth(),renderer.worldHeight(),renderer.width,renderer.height,renderer.generation);
                    List<VulkanRenderer.Draw> draws=step==8?List.of(held):List.of();
                    var inputs=new ArrayList<VulkanObjectHistory.Input>();for(var draw:pass.temporalDraws())inputs.add(new VulkanObjectHistory.Input(draw.historyKey(),draw.mvp(),false));
                    if(step==8)inputs.add(new VulkanObjectHistory.Input(held.historyKey(),held.mvp(),true));
                    pass.poses=objects.prepare(step,pass.frame.reset(),inputs);
                    renderer.render(draws,true);float[] motion=VulkanMotionChecks.read(renderer,renderer.temporalMotion());int moving=0,negativeX=0;
                    for(int i=0;i<motion.length;i+=2){if(!Float.isFinite(motion[i])||!Float.isFinite(motion[i+1]))throw new AssertionError("Non-finite bucket velocity");if(Math.abs(motion[i])+Math.abs(motion[i+1])>.000001f){moving++;if(motion[i]<0)negativeX++;}}
                    if((step==1||step==4||step==5||step==6||step==8)&&moving!=0)throw new AssertionError("Bucket reset/dry/new/held surface retained history step="+step+" moving="+moving);
                    if((step==2||step==3||step==9)&&moving<10)throw new AssertionError("Original bucket volume/rigid deformation missing step="+step+" moving="+moving);
                    if((step==3||step==9)&&negativeX<moving*9/10)throw new AssertionError("Bucket translation velocity has wrong direction");
                    float[] reactive=VulkanTemporalMaskChecks.read(renderer,"temporalReactive"),composition=VulkanTemporalMaskChecks.read(renderer,"temporalComposition");
                    if(step==7) {
                        float[] depth=VulkanTemporalMaskChecks.read(renderer,"temporalDepth");int checked=0;
                        for(int p=0;p<reactive.length;p++)if(reactive[p]>.001f) {
                            float u=(p%renderer.worldWidth()+.5f)/renderer.worldWidth(),v=(p/renderer.worldWidth()+.5f)/renderer.worldHeight();
                            var world=new Vector3(u*2-1,1-v*2,depth[p]*2-1).prj(camera.invProjectionView);world.x-=.08f;
                            var previous=world.prj(pass.frame.previousViewProjection());
                            if(Math.abs(motion[p*2]-(previous.x*.5f+.5f-u))>.00002f||Math.abs(motion[p*2+1]-(-previous.y*.5f+.5f-v))>.00002f)throw new AssertionError("Bucket moving camera/rigid reprojection differs at "+p);
                            checked++;
                        }
                        if(checked<10)throw new AssertionError("Moving-camera bucket had no tested coverage");
                    }
                    if(step==5||step==8){for(float f:reactive)if(f!=0)throw new AssertionError("Dry/held bucket retained reactive mask");for(float f:composition)if(f!=0)throw new AssertionError("Dry/held bucket retained composition mask");}
                    else VulkanTemporalMaskChecks.scene(renderer,"isolated bucket",10);
                    renderer.render(draws,true);
                    if(!Arrays.equals(motion,VulkanMotionChecks.read(renderer,renderer.temporalMotion())))throw new AssertionError("Frozen bucket advanced vertices");
                    if(!Arrays.equals(reactive,VulkanTemporalMaskChecks.read(renderer,"temporalReactive"))||!Arrays.equals(composition,VulkanTemporalMaskChecks.read(renderer,"temporalComposition")))throw new AssertionError("Frozen bucket changed masks");
                    System.out.println("PASS original bucket temporal step="+step+" moving="+moving+" negativeX="+negativeX);
                }
            }finally{renderer.awaitFrame();renderer.worldPass=null;}
        }finally{bucket.model.dispose();}
    }
}
