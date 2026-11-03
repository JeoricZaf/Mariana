package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import com.fifthtide.render.vulkan.*;
import java.util.*;
import org.lwjgl.vulkan.VkCommandBuffer;

/** Actual original rain ribbons, isolated from ocean/boat motion. CPU ICD only (guard in entry point). */
public final class VulkanRainMotionChecks {
    public static void software(VulkanRenderer renderer)throws Exception {
        var camera=new PerspectiveCamera(60,renderer.width,renderer.height);camera.near=.08f;camera.far=100;
        camera.position.set(0,10,30);camera.lookAt(0,10,0);camera.update();
        var frames=new VulkanFrameHistory();var poses=new VulkanObjectHistory();
        try(var rain=new VulkanRain(renderer);var shapes=new VulkanShapes(renderer)) {
            var wall=shapes.build(b->b.rect(new com.badlogic.gdx.math.Vector3(-1,-1,.9999f),new com.badlogic.gdx.math.Vector3(1,-1,.9999f),new com.badlogic.gdx.math.Vector3(1,1,.9999f),new com.badlogic.gdx.math.Vector3(-1,1,.9999f),com.badlogic.gdx.math.Vector3.Z));
            var foreground=shapes.draw(wall,new Matrix4(),new Matrix4(),.3f,.4f,.5f).inForeground().identified("far-held-coverage");
            class Pass implements VulkanRenderer.WorldPass {
                VulkanFrameHistory.Frame frame;VulkanObjectHistory.Frame objects;
                public void prepare(VkCommandBuffer cmd){}public void sky(VkCommandBuffer cmd){}public void capture(VkCommandBuffer cmd,long color,long depth,int w,int h){}public void water(VkCommandBuffer cmd){}
                public void weather(VkCommandBuffer cmd){rain.draw(cmd);}
                public VulkanFrameHistory.Frame temporalFrame(){return frame;}public VulkanObjectHistory.Frame objectFrame(){return objects;}
                public void prepareMotion(VkCommandBuffer cmd,long pass,VulkanResources.Image depth,VulkanFrameHistory.Frame f){
                    rain.prepareMotion(pass,depth,f);
                }
                public void transparentMotion(VkCommandBuffer cmd){
                    rain.motion(cmd);
                }
                public void materialMasks(VkCommandBuffer cmd){rain.masks(cmd);}
                public void submitted(){frames.submitted(frame);poses.submitted(objects);rain.submitted();}
            }
            var pass=new Pass();renderer.worldPass=pass;var scene=new SceneState();scene.rain=1;
            try {
                for(int step=1;step<=8;step++) {
                    renderer.awaitFrame();if(step==3){camera.position.x+=.1f;camera.update();}
                    if(step==4)frames.invalidate();if(step==5)scene.rain=0;if(step==6)scene.rain=1;
                    List<VulkanRenderer.Draw> draws=step==7?List.of(foreground):List.of();
                    scene.time=2+step/60f;rain.update(camera,scene,2,List.of(),0,(x,z)->-.13f);
                    pass.frame=frames.prepare(step,0,scene.time,1/60f,camera,renderer.worldWidth(),renderer.worldHeight(),renderer.width,renderer.height,renderer.generation);
                    pass.objects=poses.prepare(step,pass.frame.reset(),step==7?List.of(new VulkanObjectHistory.Input(foreground.historyKey(),foreground.mvp(),true)):List.of());
                    renderer.render(draws,true);float[] data=VulkanMotionChecks.read(renderer,renderer.temporalMotion());
                    int moving=0,negativeY=0;for(int i=0;i<data.length;i+=2){if(!Float.isFinite(data[i])||!Float.isFinite(data[i+1]))throw new AssertionError("Non-finite rain motion");if(Math.abs(data[i])+Math.abs(data[i+1])>.00001f){moving++;if(data[i+1]<0)negativeY++;}}
                    if((step==1||step==4||step==5||step==6||step==7)&&moving!=0)throw new AssertionError("Rain reset/dry/respawn/foreground frame retained velocity: "+moving);
                    if((step==2||step==3||step==8)&&(moving<20||negativeY<moving*9/10))throw new AssertionError("Original falling rain has no correct temporal deformation: moving="+moving+" negativeY="+negativeY);
                    var reactive=VulkanTemporalMaskChecks.read(renderer,"temporalReactive");var composition=VulkanTemporalMaskChecks.read(renderer,"temporalComposition");
                    if(step==5||step==7){for(float f:reactive)if(f!=0)throw new AssertionError("Dry/held coverage retained reactive rain");for(float f:composition)if(f!=0)throw new AssertionError("Dry/held coverage retained composition rain");}
                    else VulkanTemporalMaskChecks.scene(renderer,"isolated rain",20);
                    renderer.render(draws,true);if(!Arrays.equals(data,VulkanMotionChecks.read(renderer,renderer.temporalMotion())))throw new AssertionError("Frozen rain advances history");
                    if(!Arrays.equals(reactive,VulkanTemporalMaskChecks.read(renderer,"temporalReactive"))||!Arrays.equals(composition,VulkanTemporalMaskChecks.read(renderer,"temporalComposition")))throw new AssertionError("Frozen rain masks changed");
                    System.out.println("PASS original rain temporal step="+step+" moving="+moving+" negativeY="+negativeY);
                }
            }finally{renderer.awaitFrame();renderer.worldPass=null;}
        }
    }
}
