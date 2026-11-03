package com.fifthtide.render.vulkan;

import java.nio.*;
import java.util.*;
import java.util.function.Consumer;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.glfw.GLFWVulkan.*;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.vulkan.KHRSurface.*;
import static org.lwjgl.vulkan.KHRSwapchain.*;
import static org.lwjgl.vulkan.EXTDebugUtils.*;
import static org.lwjgl.vulkan.EXTSwapchainMaintenance1.*;
import static org.lwjgl.vulkan.EXTSurfaceMaintenance1.*;
import static org.lwjgl.vulkan.KHRGetSurfaceCapabilities2.*;
import static org.lwjgl.vulkan.KHRGetPhysicalDeviceProperties2.*;

/** Owns a NO_API window and native Vulkan device. Thread confined; no LibGDX/GL backend. */
public final class VulkanContext implements AutoCloseable {
    public long window, surface, commandPool;
    public VkInstance instance;
    public VkPhysicalDevice physical;
    public VkDevice device;
    public VkQueue graphics, present;
    public int graphicsFamily = -1, presentFamily = -1;
    public String deviceName, apiVersion;
    public boolean validationEnabled;
    public boolean presentFencesEnabled;
    public boolean fsrFeaturesEnabled;
    public float maxAnisotropy=1;
    public int depthResolveMode,sampleCounts=VK_SAMPLE_COUNT_1_BIT;
    public boolean deviceLost;
    private int requestedApi;
    private boolean maintenanceInstanceExtensions;
    public final List<String> validationMessages = new ArrayList<>();
    public int validationErrors;
    private long messenger;
    private VkDebugUtilsMessengerCallbackEXT debugCallback;
    private GLFWErrorCallback errorCallback, previousErrorCallback;
    private boolean glfwOwned, closed;

    public VulkanContext(int width, int height, boolean visible) {
        try {
            errorCallback = GLFWErrorCallback.createPrint(System.err);
            previousErrorCallback = glfwSetErrorCallback(errorCallback);
            if (!glfwInit()) throw new IllegalStateException("GLFW initialization failed");
            glfwOwned = true;
            if (!glfwVulkanSupported()) throw new IllegalStateException("Vulkan loader/ICD unavailable");
            glfwDefaultWindowHints();
            glfwWindowHint(GLFW_CLIENT_API, GLFW_NO_API);
            glfwWindowHint(GLFW_VISIBLE, visible ? GLFW_TRUE : GLFW_FALSE);
            window = glfwCreateWindow(width, height, "Fifth Tide | Vulkan", NULL, NULL);
            if (window == NULL) throw new IllegalStateException("NO_API window creation failed");
            createInstance();
            try (MemoryStack s = MemoryStack.stackPush()) {
                LongBuffer p = s.mallocLong(1);
                check(glfwCreateWindowSurface(instance, window, null, p), "create GLFW Vulkan surface");
                surface = p.get(0);
            }
            selectDevice();
            try (MemoryStack s = MemoryStack.stackPush()) {
                int[] families = graphicsFamily == presentFamily ? new int[]{graphicsFamily} : new int[]{graphicsFamily,presentFamily};
                var queues = VkDeviceQueueCreateInfo.calloc(families.length,s);
                for (int i=0;i<families.length;i++) queues.get(i).sType$Default().queueFamilyIndex(families[i]).pQueuePriorities(s.floats(1));
                var info = VkDeviceCreateInfo.calloc(s).sType$Default().pQueueCreateInfos(queues)
                    .ppEnabledExtensionNames(s.pointers(s.UTF8(VK_KHR_SWAPCHAIN_EXTENSION_NAME)));
                var supported=VkPhysicalDeviceFeatures.calloc(s);vkGetPhysicalDeviceFeatures(physical,supported);
                var enabled=VkPhysicalDeviceFeatures.calloc(s)
                    .samplerAnisotropy(supported.samplerAnisotropy())
                    .depthClamp(supported.depthClamp())
                    .shaderStorageImageExtendedFormats(supported.shaderStorageImageExtendedFormats())
                    .shaderStorageImageWriteWithoutFormat(supported.shaderStorageImageWriteWithoutFormat())
                    .shaderImageGatherExtended(supported.shaderImageGatherExtended())
                    .shaderInt16(supported.shaderInt16());
                info.pEnabledFeatures(enabled);
                var properties=VkPhysicalDeviceProperties.calloc(s);vkGetPhysicalDeviceProperties(physical,properties);
                maxAnisotropy=supported.samplerAnisotropy()?properties.limits().maxSamplerAnisotropy():1;
                if(requestedApi>=VK_MAKE_VERSION(1,2,0)&&properties.apiVersion()>=VK_MAKE_VERSION(1,2,0)) {
                    var resolve=VkPhysicalDeviceDepthStencilResolveProperties.calloc(s).sType$Default();
                    org.lwjgl.vulkan.VK11.vkGetPhysicalDeviceProperties2(physical,VkPhysicalDeviceProperties2.calloc(s).sType$Default().pNext(resolve));
                    depthResolveMode=(resolve.supportedDepthResolveModes()&org.lwjgl.vulkan.VK12.VK_RESOLVE_MODE_MIN_BIT)!=0?org.lwjgl.vulkan.VK12.VK_RESOLVE_MODE_MIN_BIT:org.lwjgl.vulkan.VK12.VK_RESOLVE_MODE_SAMPLE_ZERO_BIT;
                    sampleCounts=properties.limits().framebufferColorSampleCounts()&properties.limits().framebufferDepthSampleCounts();
                    var f11=VkPhysicalDeviceVulkan11Features.calloc(s).sType$Default();
                    var f12=VkPhysicalDeviceVulkan12Features.calloc(s).sType$Default();
                    org.lwjgl.vulkan.VK11.vkGetPhysicalDeviceFeatures2(physical,VkPhysicalDeviceFeatures2.calloc(s).sType$Default().pNext(f11.pNext(f12.address()).address()));
                    fsrFeaturesEnabled=enabled.shaderStorageImageExtendedFormats()&&enabled.shaderStorageImageWriteWithoutFormat()&&enabled.shaderImageGatherExtended();
                    var e12=VkPhysicalDeviceVulkan12Features.calloc(s).sType$Default().shaderFloat16(f12.shaderFloat16());
                    var e11=VkPhysicalDeviceVulkan11Features.calloc(s).sType$Default().storageBuffer16BitAccess(f11.storageBuffer16BitAccess()).pNext(e12.address());
                    info.pNext(e11);
                }
                if(presentFencesEnabled) info.ppEnabledExtensionNames(s.pointers(s.UTF8(VK_KHR_SWAPCHAIN_EXTENSION_NAME),s.UTF8(VK_EXT_SWAPCHAIN_MAINTENANCE_1_EXTENSION_NAME)))
                    .pNext(VkPhysicalDeviceSwapchainMaintenance1FeaturesEXT.calloc(s).sType$Default().swapchainMaintenance1(true).pNext(info.pNext()));
                PointerBuffer p=s.mallocPointer(1);
                check(vkCreateDevice(physical,info,null,p),"create device");
                device=new VkDevice(p.get(0),physical,info);
                vkGetDeviceQueue(device,graphicsFamily,0,p); graphics=new VkQueue(p.get(0),device);
                vkGetDeviceQueue(device,presentFamily,0,p); present=new VkQueue(p.get(0),device);
                var pool=VkCommandPoolCreateInfo.calloc(s).sType$Default().queueFamilyIndex(graphicsFamily)
                    .flags(VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT);
                LongBuffer h=s.mallocLong(1); check(vkCreateCommandPool(device,pool,null,h),"create command pool"); commandPool=h.get(0);
            }
        } catch (RuntimeException | Error e) { close(); throw e; }
    }

    private void createInstance() {
        try (MemoryStack s=MemoryStack.stackPush()) {
            IntBuffer count=s.ints(0); check(vkEnumerateInstanceLayerProperties(count,null),"enumerate layers");
            var layers=VkLayerProperties.calloc(count.get(0),s); check(vkEnumerateInstanceLayerProperties(count,layers),"enumerate layers");
            for (var layer:layers) if (layer.layerNameString().equals("VK_LAYER_KHRONOS_validation")) validationEnabled=true;
            check(vkEnumerateInstanceExtensionProperties((String)null,count,null),"enumerate instance extensions");
            var props=VkExtensionProperties.calloc(count.get(0),s); check(vkEnumerateInstanceExtensionProperties((String)null,count,props),"enumerate instance extensions");
            boolean debug=false; for(var p:props) if(p.extensionNameString().equals(VK_EXT_DEBUG_UTILS_EXTENSION_NAME)) debug=true;
            Set<String> supported=new HashSet<>();for(var p:props)supported.add(p.extensionNameString());
            String[] maintenance={VK_KHR_GET_PHYSICAL_DEVICE_PROPERTIES_2_EXTENSION_NAME,VK_KHR_GET_SURFACE_CAPABILITIES_2_EXTENSION_NAME,VK_EXT_SURFACE_MAINTENANCE_1_EXTENSION_NAME};
            maintenanceInstanceExtensions=supported.containsAll(Arrays.asList(maintenance));
            // Validation is useful only if its diagnostics can be captured.
            validationEnabled &= debug;
            PointerBuffer required=glfwGetRequiredInstanceExtensions();
            if(required==null) throw new IllegalStateException("GLFW has no Vulkan surface extensions");
            PointerBuffer extensions=s.mallocPointer(required.remaining()+(validationEnabled?1:0)+(maintenanceInstanceExtensions?maintenance.length:0));
            extensions.put(required); if(validationEnabled) extensions.put(s.UTF8(VK_EXT_DEBUG_UTILS_EXTENSION_NAME));
            if(maintenanceInstanceExtensions)for(String ext:maintenance)extensions.put(s.UTF8(ext));extensions.flip();
            requestedApi=Math.min(VK.getInstanceVersionSupported(),VK_MAKE_VERSION(1,2,0));
            var app=VkApplicationInfo.calloc(s).sType$Default().pApplicationName(s.UTF8("Fifth Tide"))
                .applicationVersion(1).pEngineName(s.UTF8("Fifth Tide Java Vulkan")).apiVersion(requestedApi);
            var info=VkInstanceCreateInfo.calloc(s).sType$Default().pApplicationInfo(app).ppEnabledExtensionNames(extensions);
            VkDebugUtilsMessengerCreateInfoEXT debugInfo=null;
            if(validationEnabled) {
                debugCallback=VkDebugUtilsMessengerCallbackEXT.create((severity,type,data,user)->{
                    String message=VkDebugUtilsMessengerCallbackDataEXT.create(data).pMessageString();
                    validationMessages.add(message);
                    if((severity&VK_DEBUG_UTILS_MESSAGE_SEVERITY_ERROR_BIT_EXT)!=0) validationErrors++;
                    System.err.println("VULKAN VALIDATION: "+message); return VK_FALSE;
                });
                debugInfo=VkDebugUtilsMessengerCreateInfoEXT.calloc(s).sType$Default()
                    .messageSeverity(VK_DEBUG_UTILS_MESSAGE_SEVERITY_WARNING_BIT_EXT|VK_DEBUG_UTILS_MESSAGE_SEVERITY_ERROR_BIT_EXT)
                    .messageType(VK_DEBUG_UTILS_MESSAGE_TYPE_GENERAL_BIT_EXT|VK_DEBUG_UTILS_MESSAGE_TYPE_VALIDATION_BIT_EXT|VK_DEBUG_UTILS_MESSAGE_TYPE_PERFORMANCE_BIT_EXT)
                    .pfnUserCallback(debugCallback);
                info.ppEnabledLayerNames(s.pointers(s.UTF8("VK_LAYER_KHRONOS_validation"))).pNext(debugInfo.address());
            }
            PointerBuffer p=s.mallocPointer(1); check(vkCreateInstance(info,null,p),"create instance"); instance=new VkInstance(p.get(0),info);
            if(validationEnabled) {LongBuffer h=s.mallocLong(1);check(vkCreateDebugUtilsMessengerEXT(instance,debugInfo,null,h),"create debug messenger");messenger=h.get(0);}
        }
    }

    private void selectDevice() {
        try(MemoryStack s=MemoryStack.stackPush()) {
            IntBuffer count=s.ints(0); check(vkEnumeratePhysicalDevices(instance,count,null),"enumerate devices");
            PointerBuffer devices=s.mallocPointer(count.get(0));check(vkEnumeratePhysicalDevices(instance,count,devices),"enumerate devices");
            List<String> rejected=new ArrayList<>();
            for(int i=0;i<devices.limit();i++) {
                var candidate=new VkPhysicalDevice(devices.get(i),instance);
                var properties=VkPhysicalDeviceProperties.calloc(s);vkGetPhysicalDeviceProperties(candidate,properties);
                check(vkEnumerateDeviceExtensionProperties(candidate,(String)null,count,null),"device extensions");
                // Extension lists can exceed the default native stack on modern ICDs.
                try(var exts=VkExtensionProperties.calloc(count.get(0))) {
                check(vkEnumerateDeviceExtensionProperties(candidate,(String)null,count,exts),"device extensions");
                boolean swap=false,maintenance=false;for(var ext:exts) {
                    if(ext.extensionNameString().equals(VK_KHR_SWAPCHAIN_EXTENSION_NAME)) swap=true;
                    if(ext.extensionNameString().equals(VK_EXT_SWAPCHAIN_MAINTENANCE_1_EXTENSION_NAME))maintenance=true;
                }
                maintenance &= maintenanceInstanceExtensions;
                if(maintenance){var feature=VkPhysicalDeviceSwapchainMaintenance1FeaturesEXT.calloc(s).sType$Default();
                    vkGetPhysicalDeviceFeatures2KHR(candidate,VkPhysicalDeviceFeatures2.calloc(s).sType$Default().pNext(feature));maintenance=feature.swapchainMaintenance1();}
                vkGetPhysicalDeviceQueueFamilyProperties(candidate,count,null);
                var qs=VkQueueFamilyProperties.calloc(count.get(0),s);vkGetPhysicalDeviceQueueFamilyProperties(candidate,count,qs);
                int g=-1,p=-1; IntBuffer support=s.ints(0);
                for(int q=0;q<qs.limit();q++) {
                    if((qs.get(q).queueFlags()&(VK_QUEUE_GRAPHICS_BIT|VK_QUEUE_COMPUTE_BIT))==(VK_QUEUE_GRAPHICS_BIT|VK_QUEUE_COMPUTE_BIT))g=q;
                    check(vkGetPhysicalDeviceSurfaceSupportKHR(candidate,q,surface,support),"present support"); if(support.get(0)!=0)p=q;
                    if(g>=0&&g==p)break;
                }
                var depth=VkFormatProperties.calloc(s);vkGetPhysicalDeviceFormatProperties(candidate,VK_FORMAT_D32_SFLOAT,depth);
                var caps=VkSurfaceCapabilitiesKHR.calloc(s);check(vkGetPhysicalDeviceSurfaceCapabilitiesKHR(candidate,surface,caps),"surface capabilities");
                check(vkGetPhysicalDeviceSurfaceFormatsKHR(candidate,surface,count,null),"surface formats");boolean formats=count.get(0)>0;
                boolean transfer=(caps.supportedUsageFlags()&VK_IMAGE_USAGE_TRANSFER_SRC_BIT)!=0;
                if(!swap||g<0||p<0||!formats||!transfer||(depth.optimalTilingFeatures()&VK_FORMAT_FEATURE_DEPTH_STENCIL_ATTACHMENT_BIT)==0) {
                    rejected.add(properties.deviceNameString()+": swapchain="+swap+", graphics="+g+", present="+p+", formats="+formats+", transferSrc="+transfer);continue;
                }
                physical=candidate;graphicsFamily=g;presentFamily=p;deviceName=properties.deviceNameString();int v=properties.apiVersion();
                presentFencesEnabled=maintenance;
                apiVersion=VK_VERSION_MAJOR(v)+"."+VK_VERSION_MINOR(v)+"."+VK_VERSION_PATCH(v);return;
                }
            }
            throw new IllegalStateException("No Vulkan graphics/presentation device with D32 depth and screenshot transfer support: "+rejected);
        }
    }

    public int memoryType(int bits,int flags) {
        try(MemoryStack s=MemoryStack.stackPush()) {var p=VkPhysicalDeviceMemoryProperties.calloc(s);vkGetPhysicalDeviceMemoryProperties(physical,p);
            for(int i=0;i<p.memoryTypeCount();i++) if((bits&(1<<i))!=0&&(p.memoryTypes(i).propertyFlags()&flags)==flags)return i;
        } throw new IllegalStateException("No Vulkan memory type for flags "+flags);
    }
    public int imageSampleCounts(int format,int usage) {
        try(MemoryStack s=MemoryStack.stackPush()) {
            var properties=VkImageFormatProperties.calloc(s);
            int result=vkGetPhysicalDeviceImageFormatProperties(physical,format,VK_IMAGE_TYPE_2D,VK_IMAGE_TILING_OPTIMAL,usage,0,properties);
            if(result==VK_ERROR_FORMAT_NOT_SUPPORTED)return VK_SAMPLE_COUNT_1_BIT;
            check(result,"image sample capabilities");return sampleCounts&properties.sampleCounts();
        }
    }
    public VkCommandBuffer allocateCommands() {
        try(MemoryStack s=MemoryStack.stackPush()) {var info=VkCommandBufferAllocateInfo.calloc(s).sType$Default().commandPool(commandPool).level(VK_COMMAND_BUFFER_LEVEL_PRIMARY).commandBufferCount(1);
            PointerBuffer p=s.mallocPointer(1);check(vkAllocateCommandBuffers(device,info,p),"allocate commands");return new VkCommandBuffer(p.get(0),device);}
    }
    public void immediate(Consumer<VkCommandBuffer> commands) {
        VkCommandBuffer cmd=allocateCommands();long fence=0;
        try(MemoryStack s=MemoryStack.stackPush()) {
            check(vkBeginCommandBuffer(cmd,VkCommandBufferBeginInfo.calloc(s).sType$Default().flags(VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT)),"begin upload");
            commands.accept(cmd);check(vkEndCommandBuffer(cmd),"end upload");LongBuffer p=s.mallocLong(1);
            check(vkCreateFence(device,VkFenceCreateInfo.calloc(s).sType$Default(),null,p),"upload fence");fence=p.get(0);
            checkDevice(vkQueueSubmit(graphics,VkSubmitInfo.calloc(s).sType$Default().pCommandBuffers(s.pointers(cmd.address())),fence),"upload submit");
            checkDevice(vkWaitForFences(device,fence,true,Long.MAX_VALUE),"upload wait");
        } finally {if(fence!=0)vkDestroyFence(device,fence,null);vkFreeCommandBuffers(device,commandPool,cmd);}
    }
    public static void check(int result,String operation) {if(result!=VK_SUCCESS)throw new IllegalStateException(operation+" failed: VkResult="+result);}
    public void checkDevice(int result,String operation){if(result==VK_ERROR_DEVICE_LOST)deviceLost=true;check(result,operation);}
    public boolean closed(){return closed;}
    @Override public void close() {
        if(closed)return;closed=true;
        if(device!=null){if(!deviceLost)vkDeviceWaitIdle(device);if(commandPool!=0)vkDestroyCommandPool(device,commandPool,null);vkDestroyDevice(device,null);device=null;commandPool=0;graphics=null;present=null;}
        if(surface!=0){vkDestroySurfaceKHR(instance,surface,null);surface=0;}
        if(messenger!=0){vkDestroyDebugUtilsMessengerEXT(instance,messenger,null);messenger=0;}
        if(instance!=null){vkDestroyInstance(instance,null);instance=null;physical=null;}
        if(debugCallback!=null)debugCallback.free();
        if(window!=0){glfwDestroyWindow(window);window=0;}
        if(glfwOwned)glfwTerminate();
        if(errorCallback!=null){glfwSetErrorCallback(previousErrorCallback);errorCallback.free();}
    }
}
