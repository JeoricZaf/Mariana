package com.fifthtide.render.vulkan;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.GdxNativesLoader;
import com.fifthtide.model.GameSettings;
import com.fifthtide.render.SceneState;
import java.awt.image.BufferedImage;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Small native API diagnostic that rejects non-CPU devices before any device/window/submission. */
public final class VulkanSoftwareChecks {
    public static void requireCpuDriver() {
        String driver=System.getenv("VK_DRIVER_FILES");
        if(driver==null||driver.isBlank())throw new IllegalStateException("Explicit CPU driver manifest required; refusing default device discovery");
        try(MemoryStack s=MemoryStack.stackPush()) {
            var info=VkInstanceCreateInfo.calloc(s).sType$Default().pApplicationInfo(VkApplicationInfo.calloc(s).sType$Default().apiVersion(VK_API_VERSION_1_0));
            var pointer=s.mallocPointer(1);check(vkCreateInstance(info,null,pointer),"CPU probe instance");var instance=new VkInstance(pointer.get(0),info);
            try {
                IntBuffer count=s.ints(0);check(vkEnumeratePhysicalDevices(instance,count,null),"CPU device count");
                if(count.get(0)==0)throw new IllegalStateException("No CPU Vulkan device");
                var devices=s.mallocPointer(count.get(0));check(vkEnumeratePhysicalDevices(instance,count,devices),"CPU devices");
                for(int i=0;i<devices.limit();i++) {
                    var properties=VkPhysicalDeviceProperties.calloc(s);vkGetPhysicalDeviceProperties(new VkPhysicalDevice(devices.get(i),instance),properties);
                    if(properties.deviceType()!=VK_PHYSICAL_DEVICE_TYPE_CPU)throw new IllegalStateException("Hardware ICD rejected before logical device: "+properties.deviceNameString());
                    System.out.println("CPU-only Vulkan preflight: "+properties.deviceNameString());
                }
            } finally {vkDestroyInstance(instance,null);}
        }
    }
    public static void main(String[] args)throws Exception {
        requireCpuDriver();GdxNativesLoader.load();Path output=Path.of(args[0]);Files.createDirectories(output);
        try(var context=new VulkanContext(256,192,false)) {
            int initialErrors=context.validationErrors;
            try(var renderer=new VulkanRenderer(context)) {
                textures(renderer,output);
                VulkanTemporalDepthChecks.software(renderer);
                VulkanMotionChecks.software(renderer);
                VulkanWaterMotionChecks.software(renderer);
                com.fifthtide.render.VulkanRainMotionChecks.software(renderer);
                com.fifthtide.render.VulkanFloodMotionChecks.software(renderer);
                com.fifthtide.render.VulkanBucketMotionChecks.software(renderer);
                com.fifthtide.render.VulkanFlowMotionChecks.software(renderer);
                VulkanTemporalMaskChecks.software(renderer);
                // A failed queue submission leaves its reset fence unsignalled with no work to wait for.
                var fence=VulkanRenderer.class.getDeclaredField("fence");fence.setAccessible(true);
                check(vkResetFences(context.device,fence.getLong(renderer)),"reset unsubmitted frame fence");renderer.awaitDisposal();
                var draws=new ArrayList<VulkanRenderer.Draw>();var world=new VulkanWorldView(renderer,draws);
                try {
                    thumbnails(renderer,world,output);
                    world.configure(new GameSettings().with(GameSettings.Key.WATER,0).with(GameSettings.Key.CAUSTICS,0).with(GameSettings.Key.REFLECTIONS,0));
                    var camera=new PerspectiveCamera(67,renderer.width,renderer.height);camera.near=.08f;camera.far=600;camera.position.set(14,9,18);camera.lookAt(0,0,0);camera.update();
                    var scene=new SceneState();scene.cinematic=true;scene.time=2;scene.dayProgress=.35f;scene.rain=.9f;
                    world.render(camera,scene,1/60f);var first=renderer.render(draws,true);var repeat=renderer.render(draws,true);
                    VulkanTemporalMaskChecks.scene(renderer,"ocean/rain world",100);
                    if(difference(first,repeat)!=0)throw new AssertionError("Frozen water/world changed");
                    ImageIO.write(first,"PNG",output.resolve("world.png").toFile());
                    var pass=renderer.worldPass;
                    renderer.worldPass=new VulkanRenderer.WorldPass(){
                        public void prepare(VkCommandBuffer cmd){pass.prepare(cmd);}
                        public void sky(VkCommandBuffer cmd){pass.sky(cmd);}
                        public void capture(VkCommandBuffer cmd,long color,long depth,int w,int h){pass.capture(cmd,color,depth,w,h);}
                        public void water(VkCommandBuffer cmd){pass.water(cmd);}
                    };
                    var withoutRain=renderer.render(draws,true);renderer.worldPass=pass;
                    int rainPixels=difference(first,withoutRain);if(rainPixels==0)throw new AssertionError("Native rain has no contribution");
                    ImageIO.write(withoutRain,"PNG",output.resolve("without-rain.png").toFile());
                    System.out.println("PASS software native rain changed pixels="+rainPixels+" frozen repeat exact");
                    diagnostics(renderer,world,draws,camera,scene,output);
                    scales(renderer,world,draws,camera,scene,output);
                    com.fifthtide.render.VulkanEffectsChecks.software(renderer,world.water,output);
                    camera.position.set(0,2,1.5f);camera.lookAt(-1,.8f,-.7f);camera.update();
                    scene.cinematic=false;scene.equippedTool="BUCKET";scene.bailing=true;scene.flood=.55f;scene.rain=.4f;
                    scene.leaks.add(new SceneState.LeakVisual(-.7f,0,.9f));
                    BufferedImage wet=null;
                    for(int frame=0;frame<8;frame++){scene.time+=.1f;world.render(camera,scene,.1f);wet=renderer.render(draws,true);}
                    if(world.water.liquidPasses()<2||difference(wet,renderer.render(draws,true))!=0)throw new AssertionError("Actual wet scene liquid integration/frozen repeat");
                    ImageIO.write(wet,"PNG",output.resolve("world-wet-bucket.png").toFile());
                    VulkanTemporalMaskChecks.scene(renderer,"wet bucket/leak world",100);
                    System.out.println("PASS software actual boat/bucket/rain/leak scene liquid passes="+world.water.liquidPasses()+" frozen repeat exact");
                    com.fifthtide.render.VulkanLiquidChecks.software(renderer,world.water,output);
                    renderer.awaitFrame();context.deviceLost=true;
                } finally {try{world.dispose();}finally{context.deviceLost=false;}}
                System.out.println("PASS software world frozen repeat and recognized-loss resource cleanup (fault injection only)");
                try(var textures=new VulkanModel.TextureCache(renderer,true)) {
                    for(int level=0;level<3;level++)try(var rod=new VulkanModel(renderer,"models/realistic/rod-"+level+".g3dj",textures,true)) {
                        Vector3 center=new Vector3(rod.minimum).add(rod.maximum).scl(.5f);float size=new Vector3(rod.maximum).sub(rod.minimum).len();
                        var camera=new PerspectiveCamera(50,renderer.width,renderer.height);camera.near=.02f;camera.far=600;camera.position.set(center).add(size*.5f,size*.3f,size*.7f);camera.lookAt(center);camera.update();
                        var scene=new SceneState();scene.dayProgress=.5f;renderer.materials.update(camera,scene,new Matrix4());
                        rod.flex(0,0);var rest=renderer.render(rod.posedDraws(camera.combined),true);
                        rod.flex(.70f,.045f);var bent=renderer.render(rod.posedDraws(camera.combined),true);
                        rod.flex(0,0);var restored=renderer.render(rod.posedDraws(camera.combined),true);
                        int changed=difference(rest,bent);
                        if(changed==0||difference(rest,restored)!=0)throw new AssertionError("Native rod bend/reset failed at level "+level);
                        ImageIO.write(bent,"PNG",output.resolve("rod-"+level+"-bent.png").toFile());
                        System.out.println("PASS software native rod level="+level+" changed pixels="+changed+" exact rest restoration");
                    }
                }
            }
            try(var renderer=new VulkanRenderer(context,4)) {
                if(renderer.samples<=1)throw new AssertionError("CPU diagnostic driver lacks requested MSAA coverage");
                VulkanTemporalDepthChecks.software(renderer);
                VulkanMsaaChecks.software(renderer);
                var draws=new ArrayList<VulkanRenderer.Draw>();var world=new VulkanWorldView(renderer,draws);
                try {
                    thumbnails(renderer,world,output);
                    world.configure(new GameSettings().with(GameSettings.Key.WATER,0).with(GameSettings.Key.CAUSTICS,0).with(GameSettings.Key.REFLECTIONS,0).with(GameSettings.Key.SCALE,67));
                    var camera=new PerspectiveCamera(67,renderer.width,renderer.height);camera.near=.08f;camera.far=600;camera.position.set(0,2,1.5f);camera.lookAt(-1,.8f,-.7f);camera.update();
                    var scene=new SceneState();scene.time=2;scene.dayProgress=.35f;scene.equippedTool="BUCKET";scene.bailing=true;scene.flood=.55f;scene.rain=.4f;scene.leaks.add(new SceneState.LeakVisual(-.7f,0,.9f));
                    BufferedImage frame=null;
                    for(int step=0;step<8;step++){scene.time+=.1f;world.render(camera,scene,.1f);frame=renderer.render(draws,true);}
                    if(world.water.liquidPasses()!=4||difference(frame,renderer.render(draws,true))!=0)throw new AssertionError("MSAA wet scene/pass preservation");
                    ImageIO.write(frame,"PNG",output.resolve("msaa-wet-scale67.png").toFile());
                    diagnostics(renderer,world,draws,camera,scene,output);
                    com.fifthtide.render.VulkanLiquidChecks.software(renderer,world.water,output);
                    System.out.println("PASS software MSAA samples="+renderer.samples+" resolved color/depth across four liquid passes, 67% scale, foreground, thumbnails, native overlays and frozen repeat");
                }finally{world.dispose();}
            }
            if(context.validationErrors!=initialErrors)throw new AssertionError("New API errors: "+context.validationMessages);
            for(String message:context.validationMessages)if(message.contains("not consumed by vertex shader"))throw new AssertionError(message);
            System.out.println("PASS software-only native Vulkan checks; validation="+context.validationEnabled+" pre-existing loader errors="+initialErrors+" (not hardware certification)");
        }
    }
    private static void textures(VulkanRenderer renderer,Path output)throws Exception {
        var camera=new PerspectiveCamera(55,renderer.width,renderer.height);camera.near=.02f;camera.far=100;camera.position.set(2,2,3);camera.lookAt(0,0,0);camera.update();
        int before=renderer.pipeline.liveDescriptors();
        for(int tier=0;tier<3;tier++) {
            renderer.textureQuality=tier;
            try(var cache=new VulkanModel.TextureCache(renderer,true);var model=new VulkanModel(renderer,"models/realistic/crate.g3dj",cache)) {
                for(var entry:model.textures.entrySet()) {
                    var original=VulkanModel.image(entry.getKey());var image=entry.getValue();int divisor=tier==0?4:tier==1?2:1;
                    if(image.width!=Math.max(1,original.getWidth()/divisor)||image.height!=Math.max(1,original.getHeight()/divisor)||image.levels!=32-Integer.numberOfLeadingZeros(Math.max(image.width,image.height)))throw new AssertionError("Native texture allocation tier "+tier);
                    if(tier<2) {
                        var expected=com.fifthtide.render.TextureSettings.pixels(VulkanModel.resource(entry.getKey()),tier);var actual=VulkanModel.image(entry.getKey(),tier);
                        try{for(int y=0;y<expected.getHeight();y++)for(int x=0;x<expected.getWidth();x++){int p=expected.getPixel(x,y);if(actual.getRGB(x,y)!=((p>>>8)|(p<<24)))throw new AssertionError("Texture reduction differs from GL");}}finally{expected.dispose();}
                    }
                }
                cache.anisotropy(1);var draws=model.draws(camera.combined,new Matrix4());var first=renderer.render(draws,true);
                long sampler=model.textures.values().iterator().next().sampler;
                cache.anisotropy(16);var filtered=renderer.render(draws,true);cache.anisotropy(1);var restored=renderer.render(draws,true);
                if(difference(first,restored)!=0||filtered==null)throw new AssertionError("Sampler replacement/restoration failed");
                if(renderer.context.maxAnisotropy>1&&sampler==model.textures.values().iterator().next().sampler)throw new AssertionError("Sampler was not replaced");
                ImageIO.write(filtered,"PNG",output.resolve("texture-tier-"+tier+".png").toFile());
            }
        }
        renderer.textureQuality=2;
        // The first render creates one renderer-owned world descriptor.
        if(renderer.pipeline.liveDescriptors()!=before+1)throw new AssertionError("Texture descriptor leak");
        System.out.println("PASS software all texture allocation tiers/original GL reduction, anisotropy clamp/rebind/exact restore and descriptor retirement; limit="+renderer.context.maxAnisotropy);
    }
    private static void scales(VulkanRenderer renderer,VulkanWorldView world,List<VulkanRenderer.Draw> draws,PerspectiveCamera camera,SceneState scene,Path output)throws Exception {
        var canvas=new VulkanHudCanvas(renderer);
        try {
            canvas.resize(renderer.width,renderer.height);canvas.begin();canvas.color(1,1,1,1);canvas.rect(20,600,600,80);canvas.color(0,0,0,1);
            var font=canvas.font("bold");font.setColor(com.badlogic.gdx.graphics.Color.BLACK);canvas.text(font,new com.badlogic.gdx.graphics.g2d.GlyphLayout(font,"SCALE HUD"),30,660);canvas.end();
            BufferedImage original=null;int changes=0;
            for(int scale:new int[]{100,50,67,75,100}) {
                world.configure(new GameSettings().with(GameSettings.Key.WATER,0).with(GameSettings.Key.CAUSTICS,0).with(GameSettings.Key.REFLECTIONS,0).with(GameSettings.Key.SCALE,scale));
                world.render(camera,scene,0);canvas.appendDraws(draws);var frame=renderer.render(draws,true);
                if(renderer.worldWidth()!=Math.max(1,renderer.width*scale/100)||renderer.worldHeight()!=Math.max(1,renderer.height*scale/100))throw new AssertionError("World scale extent");
                if(original==null)original=frame;
                else if(scale==100&&difference(original,frame)!=0)throw new AssertionError("Scale restore changed frozen world");
                else if(scale!=100){changes+=difference(original,frame);ImageIO.write(frame,"PNG",output.resolve("scale-"+scale+".png").toFile());}
                // Opaque HUD panel/text region must be byte-identical at every world scale.
                float fit=Math.min(renderer.width/1280f,renderer.height/720f);
                int left=(renderer.width-Math.round(1280*fit))/2,top=(renderer.height-Math.round(720*fit))/2;
                for(int y=top+Math.round(40*fit)+2;y<top+Math.round(120*fit)-2;y++)for(int x=left+Math.round(20*fit)+2;x<left+Math.round(620*fit)-2;x++)
                    if(frame.getRGB(x,y)!=original.getRGB(x,y))throw new AssertionError("HUD was scaled with world at "+x+","+y);
                if(difference(frame,renderer.render(draws,true))!=0)throw new AssertionError("Frozen scaled frame changed");
            }
            if(changes==0)throw new AssertionError("Scale did not affect world pixels");
            System.out.println("PASS software 50/67/75/100 world scale, exact 100% restoration, frozen repeats, native-resolution HUD; changed pixels="+changes);
        }finally{canvas.dispose();}
    }
    private static void diagnostics(VulkanRenderer renderer,VulkanWorldView world,List<VulkanRenderer.Draw> draws,PerspectiveCamera camera,SceneState scene,Path output)throws Exception {
        if(world.diagnostics()!=null)throw new AssertionError("Diagnostics enabled by default");
        world.setDebugEnabled(true);world.clearCastAim(camera);world.render(camera,scene,0);
        var first=world.diagnostics();var baseline=renderer.render(draws,true);
        if(first==null||first.matrix().size()!=16||first.samples().size()!=5||first.castOrigin()==null||first.castDirection()==null)throw new AssertionError("Missing native diagnostics");
        try{first.matrix().set(0,99f);throw new AssertionError("Mutable diagnostics");}catch(UnsupportedOperationException expected){}
        int[] changed=new int[3];
        for(int layer=0;layer<3;layer++) {
            world.setDebugOverlays(layer==0,layer==1,layer==2);world.render(camera,scene,0);var frame=renderer.render(draws,true);
            changed[layer]=difference(baseline,frame);if(changed[layer]==0)throw new AssertionError("Native overlay missing "+layer);
            if(difference(frame,renderer.render(draws,true))!=0)throw new AssertionError("Frozen overlay changed");
            var current=world.diagnostics();
            if(current.time()!=first.time()||!current.samples().equals(first.samples())||!current.matrix().equals(first.matrix()))throw new AssertionError("Frozen diagnostic state advanced");
            ImageIO.write(frame,"PNG",output.resolve("debug-overlay-"+layer+".png").toFile());
        }
        world.setDebugOverlays(false,false,false);world.render(camera,scene,0);
        if(difference(baseline,renderer.render(draws,true))!=0)throw new AssertionError("Overlay state leaked");
        world.setDebugEnabled(false);if(world.diagnostics()!=null)throw new AssertionError("Diagnostics not disabled");
        System.out.println("PASS software native spatial/water/fishing overlays pixels="+Arrays.toString(changed)+" immutable matching frozen diagnostics and retirement");
    }
    private static void thumbnails(VulkanRenderer renderer,VulkanWorldView world,Path output)throws Exception {
        var pass=renderer.worldPass;renderer.worldPass=null;
        var canvas=new VulkanHudCanvas(renderer);
        try {
            canvas.resize(renderer.width,renderer.height);canvas.begin();canvas.color(1,1,1,1);
            for(int i=0;i<6;i++)canvas.image(world.toolIcon(i<3?0:i-2,i<3?i:0),i*210+10,260,190,190);
            canvas.end();var draws=new ArrayList<VulkanRenderer.Draw>();canvas.appendDraws(draws);
            var image=renderer.render(draws,true);ImageIO.write(image,"PNG",output.resolve("tool-thumbnails.png").toFile());
            var blank=renderer.render(List.of(),true);int total=0;
            for(int i=0;i<6;i++) {
                int pixels=0;int left=Math.round((i*210+10)*renderer.width/1280f),right=Math.round((i*210+200)*renderer.width/1280f);
                for(int y=0;y<image.getHeight();y++)for(int x=left;x<right;x++)if(image.getRGB(x,y)!=blank.getRGB(x,y))pixels++;
                if(pixels<5)throw new AssertionError("Missing tool thumbnail "+i+": "+pixels);total+=pixels;
            }
            if(difference(image,renderer.render(draws,true))!=0)throw new AssertionError("Thumbnail repeat changed");
            System.out.println("PASS software actual six tool thumbnails pixels="+total+" transparent atlas/frozen repeat");
        }finally{canvas.dispose();renderer.worldPass=pass;}
    }
    private static int difference(BufferedImage a,BufferedImage b) {
        if(a==null||b==null||a.getWidth()!=b.getWidth()||a.getHeight()!=b.getHeight())throw new AssertionError("Missing/mismatched frame");
        int count=0;for(int y=0;y<a.getHeight();y++)for(int x=0;x<a.getWidth();x++)if(a.getRGB(x,y)!=b.getRGB(x,y))count++;return count;
    }
}
