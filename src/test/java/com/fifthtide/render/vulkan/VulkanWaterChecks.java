package com.fifthtide.render.vulkan;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Vector3;
import com.fifthtide.render.SceneState;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Native original-material water, wave motion, CPU aim and measured boat obstruction. */
public final class VulkanWaterChecks {
    public static void main(String[] args)throws Exception {
        com.badlogic.gdx.utils.GdxNativesLoader.load();
        Path output=Path.of(args.length>0?args[0]:"build/verification/2026-11-03-vulkan-world/water");Files.createDirectories(output);
        try(var c=new VulkanContext(960,640,false);var renderer=new VulkanRenderer(c)) {
            var draws=new ArrayList<VulkanRenderer.Draw>();var world=new VulkanWorldView(renderer,draws);
            try {
                var camera=new PerspectiveCamera(67,960,640);camera.near=.08f;camera.far=600;
                camera.position.set(14,9,18);camera.lookAt(0,0,0);camera.update();
                var scene=new SceneState();scene.cinematic=true;scene.time=2;scene.dayProgress=.35f;
                world.render(camera,scene,1/60f);var first=renderer.render(draws,true);
                if(first==null)throw new AssertionError("No native water frame");ImageIO.write(first,"PNG",output.resolve("calm.png").toFile());
                var pass=renderer.worldPass;
                renderer.worldPass=new VulkanRenderer.WorldPass(){
                    public void prepare(org.lwjgl.vulkan.VkCommandBuffer cmd){pass.prepare(cmd);}
                    public void sky(org.lwjgl.vulkan.VkCommandBuffer cmd){pass.sky(cmd);}
                    public void capture(org.lwjgl.vulkan.VkCommandBuffer cmd,long color,long depth,int w,int h){pass.capture(cmd,color,depth,w,h);}
                    public void water(org.lwjgl.vulkan.VkCommandBuffer cmd){}
                    public void finish(org.lwjgl.vulkan.VkCommandBuffer cmd){pass.finish(cmd);}
                };
                ImageIO.write(renderer.render(draws,true),"PNG",output.resolve("without-water.png").toFile());renderer.worldPass=pass;
                float start=world.water.height(8,6);boolean moved=false;
                for(int i=0;i<24;i++) {
                    scene.time+=1/60f;scene.fishing=i>=2;scene.castFlight=i<4?.5f:1;scene.baitX=8;scene.baitZ=6;
                    scene.storm=i/23f;world.render(camera,scene,1/60f);renderer.render(draws,false);
                    float h=world.water.height(8,6);if(!Float.isFinite(h))throw new AssertionError("Nonfinite sea sample");moved|=Math.abs(h-start)>.001f;
                }
                var storm=renderer.render(draws,true);ImageIO.write(storm,"PNG",output.resolve("storm.png").toFile());
                if(!moved)throw new AssertionError("Native water samples did not move");
                if(!world.waterQueriesAvailable())throw new AssertionError("Native targeting still disabled");
                Vector3 aim=new Vector3();world.aimAtWater(camera,8,6,0,aim);
                if(!Float.isFinite(aim.x)||Math.abs(aim.len()-1)>.001f)throw new AssertionError("Invalid sea aim");
                var repeat=renderer.render(draws,true);
                long difference=0,repeatDifference=0;
                for(int y=0;y<640;y++)for(int x=0;x<960;x++){if(first.getRGB(x,y)!=storm.getRGB(x,y))difference++;if(repeat.getRGB(x,y)!=storm.getRGB(x,y))repeatDifference++;}
                if(difference<50000||repeatDifference!=0)throw new AssertionError("Water motion/repeat mismatch "+difference+"/"+repeatDifference);
                System.out.println("PASS native water device="+c.deviceName+" movingPixels="+difference+" repeatDifference="+repeatDifference+" initialHeight="+start+" finalHeight="+world.water.height(8,6)+" validationAvailable="+c.validationEnabled);
                if(c.validationErrors!=0)throw new AssertionError(c.validationMessages.toString());
            }finally{world.dispose();}
        }
    }
}
