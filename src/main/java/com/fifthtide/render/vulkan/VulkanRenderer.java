package com.fifthtide.render.vulkan;

import com.badlogic.gdx.math.Matrix4;
import java.awt.image.BufferedImage;
import java.nio.*;
import java.util.List;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.vulkan.KHRSurface.*;
import static org.lwjgl.vulkan.KHRSwapchain.*;
import static com.fifthtide.render.vulkan.VulkanContext.check;

/** Native indexed scene/HUD draws into WSI images. No gameplay or asset-specific placement. */
public final class VulkanRenderer implements AutoCloseable {
    public interface WorldPass {
        default boolean ready(){return true;}
        void prepare(VkCommandBuffer command);
        void sky(VkCommandBuffer command);
        void capture(VkCommandBuffer command,long color,long depth,int width,int height);
        void water(VkCommandBuffer command);
        default int liquidPasses(){return 0;}
        default void prepareLiquid(VkCommandBuffer command,int pass,long color,long depth,int width,int height){}
        default void liquid(VkCommandBuffer command,int pass){}
        default void weather(VkCommandBuffer command){}
        default void overlay(VkCommandBuffer command){}
        default void finish(VkCommandBuffer command){}
        /** Publication follows successful queue submission, even if presentation is out of date. */
        default void submitted(){}
        default VulkanFrameHistory.Frame temporalFrame(){return null;}
        default VulkanObjectHistory.Frame objectFrame(){return null;}
        /** Depth-writing effect geometry already colored by its own material pass. Motion-only. */
        default List<Draw> temporalDraws(){return List.of();}
        default void prepareMotion(VkCommandBuffer command,long pass,VulkanResources.Image finalDepth,VulkanFrameHistory.Frame frame){}
        default void motion(VkCommandBuffer command){}
        /** Transparent effects blend after opaque motion and before independent held-tool coverage. */
        default void transparentMotion(VkCommandBuffer command){}
        /** Authored opacity in a compatible RG32 coverage pass, before final mask combination. */
        default void materialMasks(VkCommandBuffer command){}
        default void motionComplete(VkCommandBuffer command){}
    }
    public WorldPass worldPass;
    public long renderPass(){return worldRenderPass;}
    public long outputPass(){return renderPass;}
    public record Draw(VulkanResources.Mesh mesh,long texture,Matrix4 mvp,Matrix4 normal,
                       float red,float green,float blue,float alpha,boolean overlay,int firstIndex,int count,boolean foreground,VulkanMaterials.Surface surface,Matrix4 model,Object historyKey) {
        private record InstanceKey(VulkanResources.Mesh mesh,Object instance){}
        public Draw(VulkanResources.Mesh mesh,long texture,Matrix4 mvp,Matrix4 normal,float r,float g,float b,float a,boolean overlay,int first,int count,boolean foreground){this(mesh,texture,mvp,normal,r,g,b,a,overlay,first,count,foreground,null,null,null);}
        public Draw(VulkanResources.Mesh mesh,long texture,Matrix4 mvp,Matrix4 normal,float r,float g,float b,float a,boolean overlay,int first,int count){this(mesh,texture,mvp,normal,r,g,b,a,overlay,first,count,false);}
        public Draw(VulkanResources.Mesh mesh,long texture,Matrix4 mvp,Matrix4 normal,float r,float g,float b,float a,boolean overlay){this(mesh,texture,mvp,normal,r,g,b,a,overlay,0,mesh.indexCount);}
        public Draw inForeground(){return new Draw(mesh,texture,mvp,normal,red,green,blue,alpha,false,firstIndex,count,true,surface,model,historyKey);}
        public Draw shaded(VulkanMaterials.Surface surface,Matrix4 model){return new Draw(mesh,texture,mvp,normal,red,green,blue,alpha,overlay,firstIndex,count,foreground,surface,model,historyKey);}
        public Draw identified(Object instance){return new Draw(mesh,texture,mvp,normal,red,green,blue,alpha,overlay,firstIndex,count,foreground,surface,model,new InstanceKey(mesh,java.util.Objects.requireNonNull(instance)));}
    }
    public final VulkanContext context;
    public VulkanBenchmarkTiming benchmarkTiming;
    public VulkanPipeline pipeline;
    public VulkanMaterials materials;
    public int textureQuality=2;
    private int scale=100;
    private VulkanResources.Image worldColor,worldDepth,multicolor,multidepth,foregroundDepth,multiforegroundDepth;
    private VulkanTemporalDepth temporalDepth;
    private VulkanMotion temporalMotion;
    private VulkanTemporalMasks temporalMasks;
    /** Color-difference heuristic intermediates; not yet consumed by game-frame FSR. */
    public VulkanResources.Image temporalReactive(){return temporalMasks==null?null:temporalMasks.reactive;}
    public VulkanResources.Image temporalMaterialCoverage(){return temporalMasks==null?null:temporalMasks.coverage;}
    public VulkanResources.Image temporalComposition(){return temporalMasks==null?null:temporalMasks.composition;}
    /** Current unjittered previous-minus-current UV velocities; effect producers are still required. */
    public VulkanResources.Image temporalMotion(){return temporalMotion==null?null:temporalMotion.image;}
    /** Single-sample final world + held-tool depth, shader-readable after successful rendering. */
    public VulkanResources.Image temporalDepth(){return temporalDepth==null?null:temporalDepth.image;}
    private long worldFramebuffer,foregroundFramebuffer,worldSet,composite;
    private long worldRenderPass,worldLoadPass;
    private final int requestedSamples;
    public int samples=1,supportedSamples=1;
    public boolean supportsSamples(int count){return count==0||(count==2||count==4||count==8)&&(supportedSamples&count)!=0;}
    public int maxSamples(){return Integer.highestOneBit(supportedSamples&14);}
    public int worldWidth(){return Math.max(1,width*scale/100);}
    public int worldHeight(){return Math.max(1,height*scale/100);}
    public void scale(int percent){if(!com.fifthtide.model.GameSettings.Key.SCALE.accepts(percent))throw new IllegalArgumentException("Invalid world scale");scale=percent;}
    public int width,height,generation,submittedFrames,presentedFrames;
    public int retiredPresentFences;
    public int format;
    private long swapchain,renderPass,loadPass,acquired,fence;
    private long[] images=new long[0],views=new long[0],framebuffers=new long[0],finished=new long[0];
    private long[] presentFences=new long[0];
    private boolean[] presentPending=new boolean[0];
    private VulkanResources.Image[] depths=new VulkanResources.Image[0];
    private VulkanResources.Buffer readback;
    private VkCommandBuffer command;
    private boolean closed;
    private boolean framePending;
    private boolean vsync=true;
    public int presentMode=VK_PRESENT_MODE_FIFO_KHR;
    public void vsync(boolean enabled){if(vsync!=enabled){vsync=enabled;recreate();}}
    public VulkanRenderer(VulkanContext c) {
        this(c,0);
    }
    public VulkanRenderer(VulkanContext c,int requestedSamples) {
        context=c;
        if(!com.fifthtide.model.GameSettings.Key.MSAA.accepts(requestedSamples))throw new IllegalArgumentException("Invalid MSAA setting");this.requestedSamples=requestedSamples;

        try(MemoryStack s=MemoryStack.stackPush()) {
            LongBuffer p=s.mallocLong(1);check(vkCreateSemaphore(c.device,VkSemaphoreCreateInfo.calloc(s).sType$Default(),null,p),"acquire semaphore");acquired=p.get(0);
            check(vkCreateFence(c.device,VkFenceCreateInfo.calloc(s).sType$Default().flags(VK_FENCE_CREATE_SIGNALED_BIT),null,p),"frame fence");fence=p.get(0);
            command=c.allocateCommands();recreate();pipeline=new VulkanPipeline(c,worldRenderPass,renderPass,512,samples);materials=new VulkanMaterials(c,worldRenderPass,renderPass,samples);
            composite=VulkanPipeline.graphics(c,renderPass,pipeline.layout,COMPOSITE_VERTEX,COMPOSITE_FRAGMENT,false,false,false,false,VulkanPipeline.VertexInput.NONE,false);
        }catch(RuntimeException|Error e){close();throw e;}
    }
    public long texture(VulkanResources.Image texture){return pipeline.descriptor(texture);}
    /** Synchronizes before releasing a descriptor that may occur in submitted draws. Does not own its image. */
    public void releaseTexture(long descriptor){awaitDisposal();pipeline.releaseDescriptor(descriptor);}
    public void awaitIdle(){if(!context.deviceLost)context.checkDevice(vkDeviceWaitIdle(context.device),"device idle");}
    public void awaitFrame(){
        if(context.deviceLost)context.checkDevice(VK_ERROR_DEVICE_LOST,"wait reusable frame buffers");
        if(framePending){context.checkDevice(vkWaitForFences(context.device,fence,true,Long.MAX_VALUE),"wait reusable frame buffers");framePending=false;if(benchmarkTiming!=null)benchmarkTiming.collect();}
    }
    /** Lost devices cannot resume rendering, but their resources must still be destroyed. */
    public void awaitDisposal(){if(context.deviceLost)return;try{awaitFrame();}catch(IllegalStateException e){if(!context.deviceLost)throw e;}}
    /** Returns false for minimized surfaces; never allocates a zero-sized swapchain. */
    public boolean recreate() {
        try(MemoryStack s=MemoryStack.stackPush()) {
            IntBuffer w=s.ints(0),h=s.ints(0);glfwGetFramebufferSize(context.window,w,h);if(w.get(0)==0||h.get(0)==0)return false;
            awaitIdle();check(vkQueueWaitIdle(context.present),"present queue idle");
            retireAllPresents();
            var caps=VkSurfaceCapabilitiesKHR.calloc(s);check(vkGetPhysicalDeviceSurfaceCapabilitiesKHR(context.physical,context.surface,caps),"surface capabilities");
            IntBuffer n=s.ints(0);check(vkGetPhysicalDeviceSurfaceFormatsKHR(context.physical,context.surface,n,null),"formats");
            var formats=VkSurfaceFormatKHR.calloc(n.get(0),s);check(vkGetPhysicalDeviceSurfaceFormatsKHR(context.physical,context.surface,n,formats),"formats");
            int chosen=-1;for(int i=0;i<formats.limit();i++) if(formats.get(i).format()==VK_FORMAT_B8G8R8A8_UNORM&&formats.get(i).colorSpace()==VK_COLOR_SPACE_SRGB_NONLINEAR_KHR)chosen=i;
            if(chosen<0)for(int i=0;i<formats.limit();i++)if(formats.get(i).format()==VK_FORMAT_R8G8B8A8_UNORM)chosen=i;
            if(chosen<0)throw new IllegalStateException("This renderer requires RGBA8/BGRA8 UNORM surface format; available="+formats.limit());
            int nextFormat=formats.get(chosen).format();if(format!=0&&format!=nextFormat)throw new IllegalStateException("Surface format changed; recreate renderer/pipelines explicitly");format=nextFormat;
            int nw=caps.currentExtent().width()==-1?Math.max(caps.minImageExtent().width(),Math.min(caps.maxImageExtent().width(),w.get(0))):caps.currentExtent().width();
            int nh=caps.currentExtent().height()==-1?Math.max(caps.minImageExtent().height(),Math.min(caps.maxImageExtent().height(),h.get(0))):caps.currentExtent().height();
            int count=caps.minImageCount()+1;if(caps.maxImageCount()>0)count=Math.min(count,caps.maxImageCount());
            int alpha=Integer.lowestOneBit(caps.supportedCompositeAlpha());
            presentMode=VK_PRESENT_MODE_FIFO_KHR;
            if(!vsync){check(vkGetPhysicalDeviceSurfacePresentModesKHR(context.physical,context.surface,n,null),"present modes");IntBuffer modes=s.mallocInt(n.get(0));check(vkGetPhysicalDeviceSurfacePresentModesKHR(context.physical,context.surface,n,modes),"present modes");for(int m=0;m<modes.limit();m++)if(modes.get(m)==VK_PRESENT_MODE_IMMEDIATE_KHR)presentMode=VK_PRESENT_MODE_IMMEDIATE_KHR;for(int m=0;m<modes.limit();m++)if(modes.get(m)==VK_PRESENT_MODE_MAILBOX_KHR)presentMode=VK_PRESENT_MODE_MAILBOX_KHR; }
            var info=VkSwapchainCreateInfoKHR.calloc(s).sType$Default().surface(context.surface).minImageCount(count).imageFormat(format)
                .imageColorSpace(formats.get(chosen).colorSpace()).imageArrayLayers(1).imageUsage(VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT)
                .preTransform(caps.currentTransform()).compositeAlpha(alpha).presentMode(presentMode).clipped(true).oldSwapchain(swapchain);
            info.imageExtent().set(nw,nh);
            if(context.graphicsFamily!=context.presentFamily)info.imageSharingMode(VK_SHARING_MODE_CONCURRENT).pQueueFamilyIndices(s.ints(context.graphicsFamily,context.presentFamily));
            else info.imageSharingMode(VK_SHARING_MODE_EXCLUSIVE);
            LongBuffer p=s.mallocLong(1);check(vkCreateSwapchainKHR(context.device,info,null,p),"create swapchain");long next=p.get(0);
            destroyTargets();if(swapchain!=0)vkDestroySwapchainKHR(context.device,swapchain,null);swapchain=next;width=nw;height=nh;
            if(renderPass==0)createRenderPass();
            check(vkGetSwapchainImagesKHR(context.device,swapchain,n,null),"swapchain images");LongBuffer raw=s.mallocLong(n.get(0));check(vkGetSwapchainImagesKHR(context.device,swapchain,n,raw),"swapchain images");
            images=new long[n.get(0)];views=new long[images.length];framebuffers=new long[images.length];finished=new long[images.length];depths=new VulkanResources.Image[images.length];
            presentFences=new long[images.length];presentPending=new boolean[images.length];
            for(int i=0;i<images.length;i++) {
                images[i]=raw.get(i);views[i]=VulkanResources.createView(context,images[i],format,VK_IMAGE_ASPECT_COLOR_BIT);
                depths[i]=new VulkanResources.Image(context,width,height,VK_FORMAT_D32_SFLOAT,VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
                var fb=VkFramebufferCreateInfo.calloc(s).sType$Default().renderPass(renderPass).pAttachments(s.longs(views[i],depths[i].view)).width(width).height(height).layers(1);
                check(vkCreateFramebuffer(context.device,fb,null,p),"framebuffer");framebuffers[i]=p.get(0);
                check(vkCreateSemaphore(context.device,VkSemaphoreCreateInfo.calloc(s).sType$Default(),null,p),"per-image present semaphore");finished[i]=p.get(0);
                if(context.presentFencesEnabled){check(vkCreateFence(context.device,VkFenceCreateInfo.calloc(s).sType$Default(),null,p),"present retirement fence");presentFences[i]=p.get(0);}
            }
            readback=new VulkanResources.Buffer(context,(long)width*height*4,VK_BUFFER_USAGE_TRANSFER_DST_BIT,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            generation++;return true;
        }
    }
    private void createRenderPass() {
        try(MemoryStack s=MemoryStack.stackPush()) {
            LongBuffer p=s.mallocLong(1);
            check(vkCreateRenderPass(context.device,renderPassInfo(s,format,false),null,p),"render pass");renderPass=p.get(0);
            check(vkCreateRenderPass(context.device,renderPassInfo(s,format,true),null,p),"load render pass");loadPass=p.get(0);
            supportedSamples=context.imageSampleCounts(format,VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT)&context.imageSampleCounts(VK_FORMAT_D32_SFLOAT,VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT);
            samples=chooseSamples(supportedSamples,requestedSamples);
            if(samples==1){worldRenderPass=renderPass;worldLoadPass=loadPass;}
            else {
                check(org.lwjgl.vulkan.VK12.vkCreateRenderPass2(context.device,multisamplePassInfo(s,format,samples,context.depthResolveMode,false),null,p),"multisample world pass");worldRenderPass=p.get(0);
                check(org.lwjgl.vulkan.VK12.vkCreateRenderPass2(context.device,multisamplePassInfo(s,format,samples,context.depthResolveMode,true),null,p),"multisample world load pass");worldLoadPass=p.get(0);
            }
        }
    }
    static int chooseSamples(int supported,int requested) {
        int result=1;for(int count:new int[]{2,4,8})if(count<=requested&&(supported&count)!=0)result=count;return result;
    }
    static VkRenderPassCreateInfo2 multisamplePassInfo(MemoryStack s,int format,int samples,int depthResolve,boolean load) {
        var attachments=VkAttachmentDescription2.calloc(4,s);
        for(int i=0;i<4;i++) {
            boolean depth=i%2==1;
            attachments.get(i).sType$Default().format(depth?VK_FORMAT_D32_SFLOAT:format).samples(i<2?samples:VK_SAMPLE_COUNT_1_BIT)
                .loadOp(i<2?(load?VK_ATTACHMENT_LOAD_OP_LOAD:VK_ATTACHMENT_LOAD_OP_CLEAR):VK_ATTACHMENT_LOAD_OP_DONT_CARE).storeOp(VK_ATTACHMENT_STORE_OP_STORE)
                .stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE).stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE)
                .initialLayout(load?(depth?VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL:i==0?VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL:VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL):VK_IMAGE_LAYOUT_UNDEFINED)
                .finalLayout(depth?VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL:i==0?VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL:VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL);
        }
        var color=VkAttachmentReference2.calloc(1,s).sType$Default().attachment(0).layout(VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL).aspectMask(VK_IMAGE_ASPECT_COLOR_BIT);
        var depth=VkAttachmentReference2.calloc(s).sType$Default().attachment(1).layout(VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL).aspectMask(VK_IMAGE_ASPECT_DEPTH_BIT);
        var resolvedColor=VkAttachmentReference2.calloc(1,s).sType$Default().attachment(2).layout(VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL).aspectMask(VK_IMAGE_ASPECT_COLOR_BIT);
        var resolvedDepth=VkAttachmentReference2.calloc(s).sType$Default().attachment(3).layout(VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL).aspectMask(VK_IMAGE_ASPECT_DEPTH_BIT);
        var resolve=VkSubpassDescriptionDepthStencilResolve.calloc(s).sType$Default().depthResolveMode(depthResolve).stencilResolveMode(org.lwjgl.vulkan.VK12.VK_RESOLVE_MODE_NONE).pDepthStencilResolveAttachment(resolvedDepth);
        var subpass=VkSubpassDescription2.calloc(1,s).sType$Default().pipelineBindPoint(VK_PIPELINE_BIND_POINT_GRAPHICS).colorAttachmentCount(1).pColorAttachments(color).pDepthStencilAttachment(depth).pResolveAttachments(resolvedColor).pNext(resolve);
        var old=renderPassInfo(s,format,false).pDependencies();var dependencies=VkSubpassDependency2.calloc(old.remaining(),s);
        for(int i=0;i<old.remaining();i++) {var d=old.get(i);dependencies.get(i).sType$Default().srcSubpass(d.srcSubpass()).dstSubpass(d.dstSubpass()).srcStageMask(d.srcStageMask()).dstStageMask(d.dstStageMask()).srcAccessMask(d.srcAccessMask()).dstAccessMask(d.dstAccessMask()).dependencyFlags(d.dependencyFlags());}
        return VkRenderPassCreateInfo2.calloc(s).sType$Default().pAttachments(attachments).pSubpasses(subpass).pDependencies(dependencies);
    }
    static VkRenderPassCreateInfo renderPassInfo(MemoryStack s,int format,boolean load) {
            var a=VkAttachmentDescription.calloc(2,s);
            a.get(0).format(format).samples(VK_SAMPLE_COUNT_1_BIT).loadOp(VK_ATTACHMENT_LOAD_OP_CLEAR).storeOp(VK_ATTACHMENT_STORE_OP_STORE)
                .stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE).stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE).initialLayout(VK_IMAGE_LAYOUT_UNDEFINED).finalLayout(VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL);
            a.get(1).format(VK_FORMAT_D32_SFLOAT).samples(VK_SAMPLE_COUNT_1_BIT).loadOp(VK_ATTACHMENT_LOAD_OP_CLEAR).storeOp(VK_ATTACHMENT_STORE_OP_STORE)
                .stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE).stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE).initialLayout(VK_IMAGE_LAYOUT_UNDEFINED).finalLayout(VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL);
            var color=VkAttachmentReference.calloc(1,s).attachment(0).layout(VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL);
            var depth=VkAttachmentReference.calloc(s).attachment(1).layout(VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL);
            var sub=VkSubpassDescription.calloc(1,s).pipelineBindPoint(VK_PIPELINE_BIND_POINT_GRAPHICS).colorAttachmentCount(1).pColorAttachments(color).pDepthStencilAttachment(depth);
            var deps=VkSubpassDependency.calloc(2,s);
            deps.get(0).srcSubpass(VK_SUBPASS_EXTERNAL).dstSubpass(0).srcStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT|VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT|VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT|VK_PIPELINE_STAGE_TRANSFER_BIT)
                .srcAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT|VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT|VK_ACCESS_TRANSFER_READ_BIT)
                .dstStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT|VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT|VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT)
                .dstAccessMask(VK_ACCESS_COLOR_ATTACHMENT_READ_BIT|VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT|VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_READ_BIT|VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT);
            deps.get(1).srcSubpass(0).dstSubpass(VK_SUBPASS_EXTERNAL).srcStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT).srcAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT)
                .dstStageMask(VK_PIPELINE_STAGE_TRANSFER_BIT).dstAccessMask(VK_ACCESS_TRANSFER_READ_BIT);
            if(load){a.get(0).loadOp(VK_ATTACHMENT_LOAD_OP_LOAD).initialLayout(VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL);
                a.get(1).loadOp(VK_ATTACHMENT_LOAD_OP_LOAD).initialLayout(VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL);}
            return VkRenderPassCreateInfo.calloc(s).sType$Default().pAttachments(a).pSubpasses(sub).pDependencies(deps);
    }
    private void worldTarget() {
        if(worldColor!=null&&worldColor.width==worldWidth()&&worldColor.height==worldHeight())return;
        destroyWorldTarget();
        try(MemoryStack s=MemoryStack.stackPush()) {
            worldColor=VulkanResources.sampledImage(context,worldWidth(),worldHeight(),format,VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT,1,1,false);
            worldSet=texture(worldColor);
            int depthUsage=VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT|VK_IMAGE_USAGE_SAMPLED_BIT;
            worldDepth=new VulkanResources.Image(context,worldWidth(),worldHeight(),VK_FORMAT_D32_SFLOAT,depthUsage,VK_IMAGE_ASPECT_DEPTH_BIT);
            foregroundDepth=new VulkanResources.Image(context,worldWidth(),worldHeight(),VK_FORMAT_D32_SFLOAT,depthUsage,VK_IMAGE_ASPECT_DEPTH_BIT);
            LongBuffer p=s.mallocLong(1);
            if(samples>1) {
                multicolor=new VulkanResources.Image(context,worldWidth(),worldHeight(),format,VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT,VK_IMAGE_ASPECT_COLOR_BIT,1,1,samples);
                multidepth=new VulkanResources.Image(context,worldWidth(),worldHeight(),VK_FORMAT_D32_SFLOAT,VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT,VK_IMAGE_ASPECT_DEPTH_BIT,1,1,samples);
                multiforegroundDepth=new VulkanResources.Image(context,worldWidth(),worldHeight(),VK_FORMAT_D32_SFLOAT,VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT,VK_IMAGE_ASPECT_DEPTH_BIT,1,1,samples);
            }
            check(vkCreateFramebuffer(context.device,VkFramebufferCreateInfo.calloc(s).sType$Default().renderPass(worldRenderPass).pAttachments(samples==1?s.longs(worldColor.view,worldDepth.view):s.longs(multicolor.view,multidepth.view,worldColor.view,worldDepth.view)).width(worldWidth()).height(worldHeight()).layers(1),null,p),"world framebuffer");worldFramebuffer=p.get(0);
            check(vkCreateFramebuffer(context.device,VkFramebufferCreateInfo.calloc(s).sType$Default().renderPass(worldRenderPass).pAttachments(samples==1?s.longs(worldColor.view,foregroundDepth.view):s.longs(multicolor.view,multiforegroundDepth.view,worldColor.view,foregroundDepth.view)).width(worldWidth()).height(worldHeight()).layers(1),null,p),"foreground framebuffer");foregroundFramebuffer=p.get(0);
            temporalDepth=new VulkanTemporalDepth(context,worldDepth,foregroundDepth);
            temporalMasks=new VulkanTemporalMasks(context,worldColor,foregroundDepth);
        }catch(RuntimeException|Error e){destroyWorldTarget();throw e;}
    }
    private void destroyWorldTarget() {
        if(temporalMotion!=null){temporalMotion.close();temporalMotion=null;}
        if(temporalMasks!=null){temporalMasks.close();temporalMasks=null;}
        if(temporalDepth!=null){temporalDepth.close();temporalDepth=null;}
        if(foregroundFramebuffer!=0){vkDestroyFramebuffer(context.device,foregroundFramebuffer,null);foregroundFramebuffer=0;}
        if(worldFramebuffer!=0){vkDestroyFramebuffer(context.device,worldFramebuffer,null);worldFramebuffer=0;}
        if(worldSet!=0){pipeline.releaseDescriptor(worldSet);worldSet=0;}
        if(multicolor!=null){multicolor.close();multicolor=null;}if(multidepth!=null){multidepth.close();multidepth=null;}
        if(multiforegroundDepth!=null){multiforegroundDepth.close();multiforegroundDepth=null;}
        if(foregroundDepth!=null){foregroundDepth.close();foregroundDepth=null;}
        if(worldDepth!=null){worldDepth.close();worldDepth=null;}if(worldColor!=null){worldColor.close();worldColor=null;}
    }
    /** Draw order is explicit. HUD uses alpha blending and no depth writes/tests. Screenshot is opt-in. */
    public BufferedImage render(List<Draw> draws,boolean screenshot) {
        if(closed)throw new IllegalStateException("Renderer closed");
        WorldPass frameWorld=worldPass!=null&&worldPass.ready()?worldPass:null;
        try(MemoryStack s=MemoryStack.stackPush()) {
            glfwPollEvents();IntBuffer fw=s.ints(0),fh=s.ints(0);glfwGetFramebufferSize(context.window,fw,fh);
            if(fw.get(0)==0||fh.get(0)==0)return null;
            if(fw.get(0)!=width||fh.get(0)!=height){recreate();return null;} // caller rebuilds aspect-dependent matrices
            awaitFrame();
            worldTarget();
            if(frameWorld!=null&&frameWorld.temporalFrame()!=null&&frameWorld.objectFrame()!=null&&temporalMotion==null)temporalMotion=new VulkanMotion(this,temporalDepth.image);
            IntBuffer index=s.ints(0);int acquiredResult=vkAcquireNextImageKHR(context.device,swapchain,Long.MAX_VALUE,acquired,VK_NULL_HANDLE,index);
            if(acquiredResult==VK_ERROR_OUT_OF_DATE_KHR){recreate();return null;}
            if(acquiredResult!=VK_SUCCESS&&acquiredResult!=VK_SUBOPTIMAL_KHR)context.checkDevice(acquiredResult,"acquire image");
            int i=index.get(0);retirePresent(i);check(vkResetCommandBuffer(command,0),"reset commands");
            check(vkBeginCommandBuffer(command,VkCommandBufferBeginInfo.calloc(s).sType$Default()),"begin frame");
            if(benchmarkTiming!=null)benchmarkTiming.begin(command);
            if(frameWorld!=null)frameWorld.prepare(command);
            if(frameWorld!=null&&frameWorld.temporalFrame()!=null&&frameWorld.objectFrame()!=null)frameWorld.prepareMotion(command,temporalMotion.renderPass(),temporalDepth.image,frameWorld.temporalFrame());
            if(benchmarkTiming!=null)benchmarkTiming.mark(command,1);
            var clears=VkClearValue.calloc(2,s);clears.get(0).color().float32(0,0.045f).float32(1,0.105f).float32(2,0.14f).float32(3,1);clears.get(1).depthStencil().depth(1);
            int ww=worldWidth(),wh=worldHeight();
            var begin=VkRenderPassBeginInfo.calloc(s).sType$Default().renderPass(worldRenderPass).framebuffer(worldFramebuffer).pClearValues(clears);begin.renderArea().extent().set(ww,wh);
            vkCmdBeginRenderPass(command,begin,VK_SUBPASS_CONTENTS_INLINE);
            var vp=VkViewport.calloc(1,s).x(0).y(0).width(ww).height(wh).minDepth(0).maxDepth(1);vkCmdSetViewport(command,0,vp);
            var scissor=VkRect2D.calloc(1,s);scissor.extent().set(ww,wh);vkCmdSetScissor(command,0,scissor);
            if(frameWorld!=null)frameWorld.sky(command);
            drawMeshes(draws,draw->!draw.overlay()&&!draw.foreground());
            vkCmdEndRenderPass(command);
            if(benchmarkTiming!=null)benchmarkTiming.mark(command,2);
            temporalMasks.captureOpaque(command);
            if(frameWorld!=null) {
                frameWorld.capture(command,worldColor.handle,worldDepth.handle,ww,wh);
                begin.renderPass(worldLoadPass);vkCmdBeginRenderPass(command,begin,VK_SUBPASS_CONTENTS_INLINE);
                frameWorld.water(command);
                for(int layer=0;layer<frameWorld.liquidPasses();layer++) {
                    vkCmdEndRenderPass(command);
                    frameWorld.prepareLiquid(command,layer,worldColor.handle,worldDepth.handle,ww,wh);
                    vkCmdBeginRenderPass(command,begin,VK_SUBPASS_CONTENTS_INLINE);
                    vkCmdSetViewport(command,0,vp);vkCmdSetScissor(command,0,scissor);
                    frameWorld.liquid(command,layer);
                }
                frameWorld.weather(command);
            }
            if(frameWorld!=null)vkCmdEndRenderPass(command);
            boolean foreground=draws.stream().anyMatch(Draw::foreground);
            if(foreground) {
                // Retain final post-water depth. Held tools have their own clearable depth attachment.
                // Also order both fixed-function color/depth resolves before the compatible load pass.
                vkCmdPipelineBarrier(command,VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT|VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT|VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT,0,
                    VkMemoryBarrier.calloc(1,s).sType$Default().srcAccessMask(VK_ACCESS_MEMORY_WRITE_BIT).dstAccessMask(VK_ACCESS_COLOR_ATTACHMENT_READ_BIT|VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT|VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_READ_BIT|VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT),null,null);
                // Load color, but depth has not yet been used this frame. Initialize its attachment
                // layout explicitly; vkCmdClearAttachments then preserves the original foreground rule.
                VulkanResources.transition(command,foregroundDepth.handle,VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL,0,VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT,VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
                if(samples>1)VulkanResources.transition(command,multiforegroundDepth.handle,VK_IMAGE_LAYOUT_UNDEFINED,VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL,0,VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT,VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
                begin.renderPass(worldLoadPass).framebuffer(foregroundFramebuffer);vkCmdBeginRenderPass(command,begin,VK_SUBPASS_CONTENTS_INLINE);
                var clear=VkClearAttachment.calloc(1,s).aspectMask(VK_IMAGE_ASPECT_DEPTH_BIT);clear.clearValue().depthStencil().depth(1);
                var rect=VkClearRect.calloc(1,s).layerCount(1);rect.rect().extent().set(ww,wh);vkCmdClearAttachments(command,clear,rect);
                drawMeshes(draws,Draw::foreground);
                vkCmdEndRenderPass(command);
            }
            if(benchmarkTiming!=null)benchmarkTiming.mark(command,3);
            temporalDepth.record(command,foreground);
            if(frameWorld!=null&&frameWorld.temporalFrame()!=null&&frameWorld.objectFrame()!=null) {
                temporalMotion.record(command,frameWorld.temporalFrame(),frameWorld.objectFrame(),draws,frameWorld);
            }
            VulkanResources.transition(command,worldColor.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT,VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT,VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT|VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
            temporalMasks.record(command,foreground,frameWorld);
            if(benchmarkTiming!=null)benchmarkTiming.mark(command,4);
            begin.renderPass(renderPass).framebuffer(framebuffers[i]);begin.renderArea().extent().set(width,height);
            vkCmdBeginRenderPass(command,begin,VK_SUBPASS_CONTENTS_INLINE);
            vp.width(width).height(height);scissor.extent().set(width,height);vkCmdSetViewport(command,0,vp);vkCmdSetScissor(command,0,scissor);
            vkCmdBindPipeline(command,VK_PIPELINE_BIND_POINT_GRAPHICS,composite);vkCmdBindDescriptorSets(command,VK_PIPELINE_BIND_POINT_GRAPHICS,pipeline.layout,0,s.longs(worldSet),null);vkCmdDraw(command,3,1,0,0);
            if(frameWorld!=null)frameWorld.overlay(command);drawMeshes(draws,Draw::overlay);
            vkCmdEndRenderPass(command);
            if(frameWorld!=null)frameWorld.finish(command);
            if(benchmarkTiming!=null)benchmarkTiming.mark(command,5);
            if(screenshot) {
                var copy=VkBufferImageCopy.calloc(1,s);copy.imageSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);copy.imageExtent().set(width,height,1);
                vkCmdCopyImageToBuffer(command,images[i],VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,readback.handle,copy);
                var host=VkBufferMemoryBarrier.calloc(1,s).sType$Default().srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_HOST_READ_BIT)
                    .srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).buffer(readback.handle).size(VK_WHOLE_SIZE);
                vkCmdPipelineBarrier(command,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,null,host,null);
            }
            VulkanResources.transition(command,images[i],VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_PRESENT_SRC_KHR,VK_ACCESS_TRANSFER_READ_BIT,0,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
            if(benchmarkTiming!=null)benchmarkTiming.mark(command,6);
            check(vkEndCommandBuffer(command),"end frame");check(vkResetFences(context.device,fence),"reset frame fence");
            var submit=frameSubmission(s,command.address(),acquired,finished[i]);
            context.checkDevice(vkQueueSubmit(context.graphics,submit,fence),"submit frame");framePending=true;submittedFrames++;if(benchmarkTiming!=null)benchmarkTiming.submitted(submittedFrames);
            if(frameWorld!=null)frameWorld.submitted();
            if(temporalMotion!=null)temporalMotion.submitted();
            var present=VkPresentInfoKHR.calloc(s).sType$Default().pWaitSemaphores(s.longs(finished[i])).swapchainCount(1).pSwapchains(s.longs(swapchain)).pImageIndices(index);
            if(context.presentFencesEnabled)present.pNext(VkSwapchainPresentFenceInfoEXT.calloc(s).sType$Default().pFences(s.longs(presentFences[i])));
            int result=vkQueuePresentKHR(context.present,present);if(result==VK_SUCCESS||result==VK_SUBOPTIMAL_KHR)presentedFrames++;
            else if(result!=VK_ERROR_OUT_OF_DATE_KHR)context.checkDevice(result,"present");
            presentPending[i]=context.presentFencesEnabled;
            BufferedImage image=null;
            if(screenshot){awaitFrame();image=decode(readback.read());}
            if(result==VK_ERROR_OUT_OF_DATE_KHR||result==VK_SUBOPTIMAL_KHR||acquiredResult==VK_SUBOPTIMAL_KHR)recreate();
            return image;
        }
    }
    static VkSubmitInfo frameSubmission(MemoryStack s,long command,long acquired,long finished) {
        return VkSubmitInfo.calloc(s).sType$Default().waitSemaphoreCount(1).pWaitSemaphores(s.longs(acquired))
            .pWaitDstStageMask(s.ints(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT)).pCommandBuffers(s.pointers(command)).pSignalSemaphores(s.longs(finished));
    }
    private void drawMeshes(List<Draw> draws,java.util.function.Predicate<Draw> filter) {
        drawMeshes(command,draws,filter);
    }
    private void drawMeshes(VkCommandBuffer command,List<Draw> draws,java.util.function.Predicate<Draw> filter) {
        drawMeshes(command,draws,filter,false);
    }
    private void drawMeshes(VkCommandBuffer command,List<Draw> draws,java.util.function.Predicate<Draw> filter,boolean thumbnail) {
        try(MemoryStack s=MemoryStack.stackPush()) {
            ByteBuffer push=s.malloc(PUSH_SIZE).order(ByteOrder.nativeOrder());long bound=0;
            for(Draw draw:draws) {
                if(!filter.test(draw))continue;
                long next=draw.surface()!=null?(draw.surface().realistic()?(thumbnail?materials.thumbnailRealistic:materials.realistic):(thumbnail?materials.thumbnailBoat:materials.boat)):draw.overlay()?pipeline.hud:thumbnail?pipeline.thumbnailWorld:pipeline.world;
                if(bound!=next){vkCmdBindPipeline(command,VK_PIPELINE_BIND_POINT_GRAPHICS,next);bound=next;}
                vkCmdBindVertexBuffers(command,0,s.longs(draw.mesh().vertices.handle),s.longs(0));vkCmdBindIndexBuffer(command,draw.mesh().indices.handle,0,VK_INDEX_TYPE_UINT32);
                if(draw.surface()!=null) {
                    materials.bind(command,draw.surface());push.clear();for(float f:draw.mvp().val)push.putFloat(f);for(float f:draw.model().val)push.putFloat(f);push.flip();
                    vkCmdPushConstants(command,materials.layout,VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT,0,push);
                    vkCmdDrawIndexed(command,draw.count(),1,draw.firstIndex(),0,0);continue;
                }
                vkCmdBindDescriptorSets(command,VK_PIPELINE_BIND_POINT_GRAPHICS,pipeline.layout,0,s.longs(draw.texture()),null);
                push.clear();for(float f:draw.mvp().val)push.putFloat(f);
                float[] normal=draw.normal().val;
                for(int col=0;col<3;col++){for(int row=0;row<3;row++)push.putFloat(normal[col*4+row]);push.putFloat(col==0&&!draw.overlay()?1:0);}
                push.putFloat(draw.red()).putFloat(draw.green()).putFloat(draw.blue()).putFloat(draw.alpha()).flip();
                vkCmdPushConstants(command,pipeline.layout,VK_SHADER_STAGE_VERTEX_BIT|VK_SHADER_STAGE_FRAGMENT_BIT,0,push);
                vkCmdDrawIndexed(command,draw.count(),1,draw.firstIndex(),0,0);
            }
        }
    }
    /** One-time native photographs; uses the world pipelines and never touches WSI or gameplay. */
    public VulkanResources.Image thumbnailAtlas(List<List<Draw>> cells,int size) {
        if(cells.isEmpty()||size<=0)throw new IllegalArgumentException("Empty thumbnail atlas");
        awaitFrame();
        var image=VulkanResources.sampledImage(context,Math.multiplyExact(size,cells.size()),size,format,VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT,1,1,false);
        long framebuffer=0;VulkanResources.Image depth=null;boolean complete=false;
        try(MemoryStack s=MemoryStack.stackPush()) {
            depth=new VulkanResources.Image(context,image.width,image.height,VK_FORMAT_D32_SFLOAT,VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
            LongBuffer pointer=s.mallocLong(1);
            check(vkCreateFramebuffer(context.device,VkFramebufferCreateInfo.calloc(s).sType$Default().renderPass(renderPass).pAttachments(s.longs(image.view,depth.view)).width(image.width).height(image.height).layers(1),null,pointer),"thumbnail framebuffer");
            framebuffer=pointer.get(0);long target=framebuffer;
            context.immediate(cmd->{try(MemoryStack stack=MemoryStack.stackPush()) {
                var clears=VkClearValue.calloc(2,stack);clears.get(0).color().float32(3,0);clears.get(1).depthStencil().depth(1);
                var begin=VkRenderPassBeginInfo.calloc(stack).sType$Default().renderPass(renderPass).framebuffer(target).pClearValues(clears);begin.renderArea().extent().set(image.width,image.height);
                vkCmdBeginRenderPass(cmd,begin,VK_SUBPASS_CONTENTS_INLINE);
                var viewport=VkViewport.calloc(1,stack).y(0).width(size).height(size).minDepth(0).maxDepth(1);
                var scissor=VkRect2D.calloc(1,stack);scissor.extent().set(size,size);
                for(int i=0;i<cells.size();i++) {
                    viewport.x(i*size);scissor.offset().set(i*size,0);vkCmdSetViewport(cmd,0,viewport);vkCmdSetScissor(cmd,0,scissor);
                    drawMeshes(cmd,cells.get(i),draw->true,true);
                }
                vkCmdEndRenderPass(cmd);
                VulkanResources.transition(cmd,image.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT, VK_ACCESS_SHADER_READ_BIT,VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT,VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
            }});
            complete=true;return image;
        }finally{if(framebuffer!=0)vkDestroyFramebuffer(context.device,framebuffer,null);if(depth!=null)depth.close();if(!complete)image.close();}
    }
    private static final int PUSH_SIZE=VulkanPipeline.PUSH_BYTES;
    private void retirePresent(int index) {
        if(!presentPending[index])return;
        check(vkWaitForFences(context.device,presentFences[index],true,10_000_000_000L),"retire presentation resources");
        check(vkResetFences(context.device,presentFences[index]),"reset presentation fence");
        presentPending[index]=false;retiredPresentFences++;
    }
    private void retireAllPresents(){for(int i=0;i<presentPending.length;i++)retirePresent(i);}
    /** Unextended WSI cannot formally fence final presentation; report the conventional fallback honestly. */
    public String presentationRetirement(){return context.presentFencesEnabled?"maintenance1-present-fences":"queue-idle-fallback (no formal final-present fence)";}
    private BufferedImage decode(byte[] bytes) {
        BufferedImage image=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);boolean bgra=format==VK_FORMAT_B8G8R8A8_UNORM;
        for(int y=0;y<height;y++)for(int x=0;x<width;x++){int o=(y*width+x)*4;int r=bytes[o+(bgra?2:0)]&255,g=bytes[o+1]&255,b=bytes[o+(bgra?0:2)]&255,a=bytes[o+3]&255;
            image.setRGB(x,y,(a<<24)|(r<<16)|(g<<8)|b);}return image;
    }
    private void destroyTargets() {
        if(readback!=null){readback.close();readback=null;}
        for(long fb:framebuffers)if(fb!=0)vkDestroyFramebuffer(context.device,fb,null);
        for(var d:depths)if(d!=null)d.close();for(long v:views)if(v!=0)vkDestroyImageView(context.device,v,null);
        for(long sem:finished)if(sem!=0)vkDestroySemaphore(context.device,sem,null);
        for(long presentFence:presentFences)if(presentFence!=0)vkDestroyFence(context.device,presentFence,null);
        presentFences=new long[0];presentPending=new boolean[0];
        framebuffers=new long[0];depths=new VulkanResources.Image[0];views=new long[0];finished=new long[0];images=new long[0];
    }
    @Override public void close() {
        if(closed)return;closed=true;
        try{awaitIdle();}catch(IllegalStateException e){if(!context.deviceLost)throw e;}
        if(!context.deviceLost){context.checkDevice(vkQueueWaitIdle(context.present),"close present queue");retireAllPresents();}
        if(command!=null){vkFreeCommandBuffers(context.device,context.commandPool,command);command=null;}
        destroyWorldTarget();if(composite!=0){vkDestroyPipeline(context.device,composite,null);composite=0;}
        if(materials!=null){materials.close();materials=null;}if(pipeline!=null){pipeline.close();pipeline=null;}destroyTargets();
        if(swapchain!=0){vkDestroySwapchainKHR(context.device,swapchain,null);swapchain=0;}
        if(worldRenderPass!=0&&worldRenderPass!=renderPass)vkDestroyRenderPass(context.device,worldRenderPass,null);worldRenderPass=0;
        if(worldLoadPass!=0&&worldLoadPass!=loadPass)vkDestroyRenderPass(context.device,worldLoadPass,null);worldLoadPass=0;
        if(renderPass!=0){vkDestroyRenderPass(context.device,renderPass,null);renderPass=0;}
        if(loadPass!=0){vkDestroyRenderPass(context.device,loadPass,null);loadPass=0;}
        if(acquired!=0){vkDestroySemaphore(context.device,acquired,null);acquired=0;}if(fence!=0){vkDestroyFence(context.device,fence,null);fence=0;}
    }
    private static final String COMPOSITE_VERTEX="""
        #version 450
        layout(location=0) out vec2 uv;
        void main(){uv=vec2((gl_VertexIndex<<1)&2,gl_VertexIndex&2);gl_Position=vec4(uv*2-1,0,1);}
        """;
    private static final String COMPOSITE_FRAGMENT="""
        #version 450
        layout(set=0,binding=0) uniform sampler2D image;
        layout(location=0) in vec2 uv;
        layout(location=0) out vec4 color;
        void main(){color=texture(image,uv);}
        """;
}
