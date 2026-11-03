package com.fifthtide.render.vulkan;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.GdxNativesLoader;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.util.shaderc.Shaderc.*;

/** Real hidden WSI fixture. Invoke via VulkanGpuTests; never runs in the pure model suite. */
public final class VulkanBoatFixture {
    private static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void verify(Path evidence) throws Exception {
        Files.createDirectories(evidence);GdxNativesLoader.load();List<String> log=new ArrayList<>();
        VulkanContext context=new VulkanContext(960,640,false);
        try {
            log.add("device="+context.deviceName+" api="+context.apiVersion+" graphicsFamily="+context.graphicsFamily+" presentFamily="+context.presentFamily);
            log.add("validationLayer="+context.validationEnabled);
            log.add("presentFencesSupported="+context.presentFencesEnabled);
            if(Boolean.getBoolean("fifthtide.vulkan.requirePresentFences"))require(context.presentFencesEnabled,"Device lacks swapchain maintenance1 present fences");
            require(glfwGetCurrentContext()==0,"An OpenGL context must not exist");
            require(glfwGetWindowAttrib(context.window,GLFW_CLIENT_API)==GLFW_NO_API,"Window must be NO_API");
            require(glfwGetWindowAttrib(context.window,GLFW_VISIBLE)==GLFW_FALSE,"Fixture must stay hidden");
            require(Gdx.gl==null&&Gdx.gl20==null&&Gdx.gl30==null,"LibGDX GL must remain uninitialized");
            try(VulkanRenderer renderer=new VulkanRenderer(context)) {
                log.add("presentationRetirement="+renderer.presentationRetirement());
                try {long module=VulkanPipeline.compileModule(context,"#version 450\nnot valid GLSL",shaderc_glsl_vertex_shader,"intentional-invalid.vert");throw new AssertionError("Invalid shader compiled to "+module);}
                catch(IllegalArgumentException expected){require(expected.getMessage().contains("compilation failed"),"Missing shader diagnostic");log.add("invalidShaderRejected=true diagnostic="+expected.getMessage().replace('\n',' '));}
                try(VulkanModel boat=new VulkanModel(renderer,"models/boat/boat.g3dj");VulkanHud hud=new VulkanHud(renderer,"assets/body.fnt","assets/hud-panel.png")) {
                    require(boat.nodeCount==184&&boat.parts.size()==184,"Incomplete boat nodes/parts");
                    require(boat.materialCount==11&&boat.textures.size()==1,"Lost material slots or atlas sharing");
                    require(boat.vertexCount==247440&&boat.indexCount==247440,"Boat geometry changed");
                    require(hud.glyphCount==95,"Incomplete existing font");
                    java.lang.reflect.Method release;
                    try {release=renderer.getClass().getMethod("releaseTexture",long.class);}catch(NoSuchMethodException absent){throw new AssertionError("Texture descriptors cannot be reclaimed for scene reload",absent);}
                    for(int reload=0;reload<600;reload++)release.invoke(renderer,renderer.texture(boat.textures.values().iterator().next()));
                    log.add("descriptorAllocateFreeCycles=600");
                    require(boat.minimum.epsilonEquals(new Vector3(-3.87f,.089496553f,-6.513557434f),.0001f),"Boat minimum transformed incorrectly: "+boat.minimum);
                    require(boat.maximum.epsilonEquals(new Vector3(3.87f,4.060685635f,6.513557434f),.0001f),"Boat maximum transformed incorrectly: "+boat.maximum);
                    log.add("boat nodes="+boat.nodeCount+" parts="+boat.parts.size()+" materials="+boat.materialCount+" vertices="+boat.vertexCount+" indices="+boat.indexCount+" textures="+boat.textures.size());
                    log.add("boat bounds="+boat.minimum+".."+boat.maximum+" fontGlyphs="+hud.glyphCount);
                    var panel=hud.panel(38,552,1204,132);
                    var title=hud.text("FIFTH TIDE | VULKAN",68,659,1.1f);
                    var status=hud.text("DAY 1    |    Existing boat mesh + material atlas    |    Native HUD",68,612,.8f);
                    List<VulkanRenderer.Draw> overlay=List.of(hud.drawPanel(panel,1280,720),hud.drawText(title,1280,720),hud.drawText(status,1280,720));
                    BufferedImage empty=capture(renderer,List.of()),onlyBoat=capture(renderer,scene(renderer,boat));
                    List<VulkanRenderer.Draw> withPanel=scene(renderer,boat);withPanel.add(overlay.get(0));BufferedImage panelOnly=capture(renderer,withPanel);
                    List<VulkanRenderer.Draw> full=scene(renderer,boat);full.addAll(overlay);BufferedImage complete=capture(renderer,full),duplicate=capture(renderer,full);
                    long boatPixels=different(empty,onlyBoat),hudPixels=different(onlyBoat,complete);
                    long fontPixels=different(panelOnly,complete);require(fontPixels>1500,"Font atlas glyph draw missing: "+fontPixels);
                    require(boatPixels>12000,"Boat draw missing/too small: "+boatPixels);require(hudPixels>8000,"Textured HUD missing: "+hudPixels);
                    require(different(complete,duplicate)==0,"Identical draw is not deterministic");
                    Set<Integer> colors=new HashSet<>();for(int y=180;y<640;y++)for(int x=0;x<960;x++)if(empty.getRGB(x,y)!=onlyBoat.getRGB(x,y))colors.add(onlyBoat.getRGB(x,y));
                    require(colors.size()>500,"Atlas appears flat/substituted: "+colors.size());
                    ImageIO.write(empty,"PNG",evidence.resolve("clear.png").toFile());ImageIO.write(onlyBoat,"PNG",evidence.resolve("boat-only.png").toFile());ImageIO.write(complete,"PNG",evidence.resolve("boat-hud-960x640.png").toFile());
                    log.add("boatChangedPixels="+boatPixels+" hudChangedPixels="+hudPixels+" fontChangedPixels="+fontPixels+" boatUniqueColors="+colors.size()+" deterministicDifference=0");
                    for(int[] size:new int[][]{{1152,720},{800,600},{960,640}}) {
                        int before=renderer.generation;glfwSetWindowSize(context.window,size[0],size[1]);
                        for(int poll=0;poll<100;poll++){glfwPollEvents();if(renderer.recreate()&&renderer.width==size[0]&&renderer.height==size[1])break;Thread.sleep(10);}
                        require(renderer.width==size[0]&&renderer.height==size[1],"Framebuffer resize not observed");require(renderer.generation>before,"Swapchain not recreated");
                        for(int frame=0;frame<9;frame++){var draws=scene(renderer,boat);draws.addAll(overlay);renderer.render(draws,false);}
                        var draws=scene(renderer,boat);draws.addAll(overlay);BufferedImage resized=capture(renderer,draws);
                        require(resized.getWidth()==size[0]&&resized.getHeight()==size[1],"Wrong readback dimensions after resize");
                        require(nonBackground(resized)>12000,"Scene disappeared after resize");
                        ImageIO.write(resized,"PNG",evidence.resolve("resized-"+size[0]+"x"+size[1]+".png").toFile());
                        log.add("resize="+size[0]+"x"+size[1]+" generation="+renderer.generation+" nonBackground="+nonBackground(resized));
                    }
                    require(renderer.submittedFrames>=34&&renderer.presentedFrames==renderer.submittedFrames,"Not all Vulkan frames presented");
                    log.add("submittedFrames="+renderer.submittedFrames+" presentedFrames="+renderer.presentedFrames+" generations="+renderer.generation+" surfaceFormat="+renderer.format);
                    boat.close();hud.close();
                    for(var part:boat.parts)require(part.mesh().vertices.handle==0&&part.mesh().vertices.memory==0&&part.mesh().indices.handle==0&&part.mesh().indices.memory==0,"Mesh allocation survived close");
                    for(var image:boat.textures.values())require(image.handle==0&&image.memory==0&&image.view==0&&image.sampler==0,"Texture allocation survived close");
                    require(panel.vertices.handle==0&&title.vertices.handle==0&&status.vertices.handle==0,"HUD geometry survived close");
                    log.add("ownedMeshAndTextureHandlesReleased=true");
                    require(renderer.pipeline.liveDescriptors()==0,"Descriptor survived model/HUD close");
                }
                renderer.close(); // idempotent; automatic close repeats below
                if(context.presentFencesEnabled)require(renderer.retiredPresentFences==renderer.presentedFrames,"Outstanding presentation fences at shutdown");
                log.add("retiredPresentFences="+renderer.retiredPresentFences);
            }
        } finally {context.close();context.close();log.add("shutdownClosed="+context.closed()+" window="+context.window+" validationErrors="+context.validationErrors+" validationMessages="+context.validationMessages.size());Files.write(evidence.resolve("gpu-results.log"),log);}
        require(context.validationErrors==0,"Vulkan validation errors: "+context.validationMessages);
        require(context.device==null&&context.instance==null&&context.surface==0&&context.commandPool==0&&context.window==0,"Native owner handles survived shutdown");
        // Reinitialize the complete owned stack after teardown, not just a no-op close.
        VulkanContext second=new VulkanContext(320,240,false);
        try(VulkanRenderer r=new VulkanRenderer(second)){require(capture(r,List.of()).getWidth()==320,"Second lifecycle failed");}finally{second.close();}
        require(second.validationErrors==0,"Validation errors during second lifecycle");
        log.add("secondLifecycle=PASS validationErrors="+second.validationErrors);
        log.add("PASS native Vulkan boat + textured/font HUD; resize; presentation; deterministic capture; shutdown; no OpenGL");
        Files.write(evidence.resolve("gpu-results.log"),log);for(String line:log)System.out.println(line);
    }
    private static List<VulkanRenderer.Draw> scene(VulkanRenderer renderer,VulkanModel boat) {
        var camera=new PerspectiveCamera(48,renderer.width,renderer.height);camera.position.set(13,11,16);camera.lookAt(0,1.6f,0);camera.near=.1f;camera.far=100;camera.update();
        return new ArrayList<>(boat.draws(camera.combined,new Matrix4().rotate(Vector3.Y,180)));
    }
    private static BufferedImage capture(VulkanRenderer r,List<VulkanRenderer.Draw> draws){for(int i=0;i<4;i++){BufferedImage image=r.render(draws,true);if(image!=null)return image;}throw new AssertionError("No screenshot after four acquisitions");}
    private static long different(BufferedImage a,BufferedImage b){require(a.getWidth()==b.getWidth()&&a.getHeight()==b.getHeight(),"Image dimensions differ");long n=0;for(int y=0;y<a.getHeight();y++)for(int x=0;x<a.getWidth();x++)if(a.getRGB(x,y)!=b.getRGB(x,y))n++;return n;}
    private static long nonBackground(BufferedImage a){int background=a.getRGB(a.getWidth()-1,a.getHeight()-1);long n=0;for(int y=0;y<a.getHeight();y++)for(int x=0;x<a.getWidth();x++)if(a.getRGB(x,y)!=background)n++;return n;}
}
