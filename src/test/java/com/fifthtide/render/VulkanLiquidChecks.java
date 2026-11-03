package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.fifthtide.model.GameSettings;
import com.fifthtide.render.vulkan.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.lwjgl.vulkan.VkCommandBuffer;

/** Called only after the software fixture has rejected every non-CPU physical device. */
public final class VulkanLiquidChecks {
    public static void software(VulkanRenderer renderer,VulkanWater water,Path output)throws Exception {
        var camera=new PerspectiveCamera(60,renderer.width,renderer.height);camera.near=.05f;camera.far=100;camera.position.set(2,3,6);camera.lookAt(0,1,0);camera.update();
        var state=new SceneState();state.time=30;state.dayProgress=.5f;state.flood=.6f;state.bailing=true;
        var hull=new Matrix4();var bucket=CpuRig.load("models/realistic/bucket.g3dj");bucket.transform.setToTranslation(0,1.5f,0);
        var original=renderer.worldPass;boolean[] show={true};int[] omit={-1};
        renderer.worldPass=new VulkanRenderer.WorldPass(){
            public void prepare(VkCommandBuffer cmd){water.prepare(cmd);}
            public void sky(VkCommandBuffer cmd){}
            public void capture(VkCommandBuffer cmd,long color,long depth,int w,int h){water.capture(cmd,color,depth,w,h);}
            public void water(VkCommandBuffer cmd){}
            public int liquidPasses(){return show[0]?water.liquidPasses()-(omit[0]>=0?1:0):0;}
            private int layer(int pass){return omit[0]>=0&&pass>=omit[0]?pass+1:pass;}
            public void prepareLiquid(VkCommandBuffer cmd,int pass,long color,long depth,int w,int h){water.prepareLiquid(cmd,layer(pass),color,depth,w,h);}
            public void liquid(VkCommandBuffer cmd,int pass){water.liquid(cmd,layer(pass));}
        };
        try(var shapes=new VulkanShapes(renderer)) {
            water.configure(new GameSettings().with(GameSettings.Key.CAUSTICS,0).with(GameSettings.Key.REFLECTIONS,0).with(GameSettings.Key.EFFECTS,0));
            var floor=shapes.build(b->b.rect(new Vector3(-4,.65f,-5),new Vector3(4,.65f,-5),new Vector3(4,.65f,5),new Vector3(-4,.65f,5),Vector3.Y));
            var draws=List.of(shapes.draw(floor,camera.combined,new Matrix4(),.43f,.31f,.2f));
            water.update(camera,state,1/60f,0,0,0,0,hull);water.liquids(camera,state,1/60f,.30f,true,bucket,hull,List.of());
            var poolAndBucket=renderer.render(draws,true);require(difference(poolAndBucket,renderer.render(draws,true))==0,"pool/bucket frozen repeat");
            show[0]=false;var floorOnly=renderer.render(draws,true);show[0]=true;
            int surfacePixels=difference(poolAndBucket,floorOnly);require(surfacePixels>0,"pool/bucket have no native contribution");
            require(water.liquidPasses()==2,"pool and bucket require separate captures");
            omit[0]=0;int poolPixels=difference(poolAndBucket,renderer.render(draws,true));
            omit[0]=1;int bucketPixels=difference(poolAndBucket,renderer.render(draws,true));omit[0]=-1;
            require(poolPixels>0&&bucketPixels>0,"missing individual pool/bucket draw: "+poolPixels+"/"+bucketPixels);
            ImageIO.write(poolAndBucket,"PNG",output.resolve("liquid-pool-bucket.png").toFile());
            // Same hull, gravity and collision-fed particles as the production game path.
            bucket.getNode("body").rotation.set(Vector3.X,-105);bucket.calculateTransforms();state.time+=1/60f;
            water.update(camera,state,1/60f,0,0,0,0,hull);water.liquids(camera,state,1/60f,.6f,true,bucket,hull,List.of());
            var firstPour=renderer.render(draws,true);
            state.time+=1/60f;state.waveImpact=1;state.leaks.add(new SceneState.LeakVisual(-.7f,0,.9f));
            water.update(camera,state,1/60f,0,0,0,0,hull);water.liquids(camera,state,1/60f,.6f,true,bucket,hull,List.of());
            var flow=renderer.render(draws,true);var repeat=renderer.render(draws,true);
            int motionPixels=difference(firstPour,flow);require(motionPixels>0&&difference(flow,repeat)==0,"fluid motion or frozen repeat");
            require(water.liquidPasses()==4,"pool, bucket, flow and fluid must all execute");
            omit[0]=2;int sheetPixels=difference(flow,renderer.render(draws,true));
            omit[0]=3;int fluidPixels=difference(flow,renderer.render(draws,true));omit[0]=-1;
            require(sheetPixels>0&&fluidPixels>0,"missing individual sheet/fluid draw: "+sheetPixels+"/"+fluidPixels);
            ImageIO.write(flow,"PNG",output.resolve("liquid-flows.png").toFile());
            // A near opaque wall must hide every liquid, including reconstructed sphere depth.
            var wall=shapes.build(b->b.rect(new Vector3(-1,-1,-.99f),new Vector3(1,-1,-.99f),new Vector3(1,1,-.99f),new Vector3(-1,1,-.99f),Vector3.Z));
            var wallDraw=List.of(shapes.draw(wall,new Matrix4(),new Matrix4(),.3f,.4f,.5f));
            show[0]=false;var opaque=renderer.render(wallDraw,true);show[0]=true;require(difference(opaque,renderer.render(wallDraw,true))==0,"liquids ignored opaque depth");
            // Exercise the lower-resolution two-pass reconstruction and retired effect layers.
            renderer.awaitFrame();water.configure(new GameSettings().with(GameSettings.Key.FLUID,0).with(GameSettings.Key.CAUSTICS,0).with(GameSettings.Key.REFLECTIONS,0));
            state.time+=1/60f;water.update(camera,state,1/60f,0,0,0,0,hull);water.liquids(camera,state,1/60f,.6f,true,bucket,hull,List.of());
            require(renderer.render(draws,true)!=null,"scaled liquid reconstruction");
            state.time+=2;state.flood=0;state.bailing=false;state.waveImpact=0;state.leaks.clear();water.update(camera,state,0,0,0,0,0,hull);water.liquids(camera,state,0,0,false,bucket,hull,List.of());
            require(water.liquidPasses()==0,"drained/patched liquid passes remain active");
            System.out.println("PASS software native liquids pool/bucket/sheet/fluid pixels="+poolPixels+"/"+bucketPixels+"/"+sheetPixels+"/"+fluidPixels+" motion pixels="+motionPixels+" frozen repeat, opaque occlusion, scaled reconstruction and retirement");
        } finally {renderer.worldPass=original;bucket.model.dispose();}
    }
    private static int difference(BufferedImage a,BufferedImage b){int n=0;for(int y=0;y<a.getHeight();y++)for(int x=0;x<a.getWidth();x++)if(a.getRGB(x,y)!=b.getRGB(x,y))n++;return n;}
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
