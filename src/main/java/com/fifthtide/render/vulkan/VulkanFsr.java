package com.fifthtide.render.vulkan;

import java.io.IOException;
import java.nio.*;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
import org.lwjgl.system.*;
import org.lwjgl.system.windows.WindowsLibrary;
import org.lwjgl.vulkan.*;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.system.JNI.*;
import static org.lwjgl.vulkan.VK10.*;

/** AMD FSR SDK 2.4 x64 C ABI. Records into the caller's Vulkan command buffer. */
public final class VulkanFsr implements AutoCloseable {
    private final VulkanContext c;
    private WindowsLibrary loader,upscaler;
    private long create,destroy,query,dispatch;
    // The API requires creation descriptors to outlive the context, including pNext pointers.
    private final ByteBuffer context=memCalloc(8),creation=memCalloc(48),backend=memCalloc(40),version=memCalloc(24);
    public final int renderWidth,renderHeight,outputWidth,outputHeight;
    public String provider;
    public long providerId,requiredResources,optionalResources;
    private boolean closed;

    public VulkanFsr(VulkanContext c,Path directory,int rw,int rh,int ow,int oh) {
        this.c=c;
        renderWidth=rw;renderHeight=rh;outputWidth=ow;outputHeight=oh;
        try {
            if(Platform.get()!=Platform.WINDOWS||Pointer.POINTER_SIZE!=8)throw new UnsupportedOperationException("AMD's signed FSR Vulkan runtime requires Windows x64");
            if(!c.fsrFeaturesEnabled)throw new UnsupportedOperationException("FSR requires Vulkan 1.2 and storage-image/gather features");
            if(rw<=0||rh<=0||ow<rw||oh<rh)throw new IllegalArgumentException("Invalid FSR extents");
            Path effect=verified(directory,"amd_fidelityfx_upscaler_vk.dll","4a7e895af6e0b615d40a84d59eb8c2b1054ad91cdd0c739567940270d51bdab7");
            Path api=verified(directory,"amd_fidelityfx_loader_vk.dll","38a56a01fb3565c0757d9f5c1e4e69de4b65e5f2e5769b323b200dc1f142bab9");
            upscaler=new WindowsLibrary(effect.toString());loader=new WindowsLibrary(api.toString());
            create=function("ffxCreateContext");destroy=function("ffxDestroyContext");query=function("ffxQuery");dispatch=function("ffxDispatch");
            header(backend,0x01000003L);backend.putLong(16,c.device.address()).putLong(24,c.physical.address()).putLong(32,vkGetInstanceProcAddr(c.instance,"vkGetDeviceProcAddr"));
            header(version,0x1000bL);version.putInt(16,(4<<22)|(1<<12)|2);
            header(creation,0x10000L);creation.putLong(8,memAddress(backend));backend.putLong(8,memAddress(version));
            creation.putInt(16,0).putInt(20,rw).putInt(24,rh).putInt(28,ow).putInt(32,oh);
            checkFsr(invokePPPI(memAddress(context),memAddress(creation),0L,create),"create context");
            try(MemoryStack s=MemoryStack.stackPush()) {
                var selected=s.calloc(32);header(selected,6);
                checkFsr(invokePPI(memAddress(context),memAddress(selected),query),"query selected provider");
                providerId=selected.getLong(16);provider=selected.getLong(24)==0?"unknown":memUTF8(selected.getLong(24));
                var resources=s.calloc(32);header(resources,0x1000aL);
                checkFsr(invokePPI(memAddress(context),memAddress(resources),query),"query required inputs");
                requiredResources=resources.getLong(16);optionalResources=resources.getLong(24);
            }
        }catch(RuntimeException|Error e){close();throw e;}
    }
    private static Path verified(Path directory,String filename,String expected) {
        Path path=directory.resolve(filename).toAbsolutePath().normalize();
        try {
            String actual=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
            if(!actual.equals(expected))throw new IllegalStateException("FSR runtime checksum mismatch: "+path);
            return path;
        }catch(IOException|NoSuchAlgorithmException e){throw new IllegalStateException("Cannot verify FSR runtime: "+path,e);}
    }
    private long function(String name){long address=loader.getFunctionAddress(name);if(address==0)throw new IllegalStateException("Missing AMD FSR entry: "+name);return address;}
    private static void header(ByteBuffer b,long type){b.putLong(0,type);}
    private static void checkFsr(int code,String operation){if(code!=0)throw new IllegalStateException("AMD FSR "+operation+" failed: ffxReturnCode="+code);}

    public record Jitter(float x,float y) { }
    public Jitter jitter(int frame) {
        if(closed)throw new IllegalStateException("FSR closed");
        try(MemoryStack s=MemoryStack.stackPush()) {
            IntBuffer phases=s.ints(0);var count=s.calloc(32);header(count,0x10004L);
            count.putInt(16,renderWidth).putInt(20,outputWidth).putLong(24,memAddress(phases));
            checkFsr(invokePPI(memAddress(context),memAddress(count),query),"jitter phase count");
            FloatBuffer x=s.floats(0),y=s.floats(0);var offset=s.calloc(40);header(offset,0x10005L);
            offset.putInt(16,Math.floorMod(frame,phases.get(0))).putInt(20,phases.get(0)).putLong(24,memAddress(x)).putLong(32,memAddress(y));
            checkFsr(invokePPI(memAddress(context),memAddress(offset),query),"jitter offset");return new Jitter(x.get(0),y.get(0));
        }
    }
    /** Inputs must be shader-read-only, output GENERAL; the SDK restores their entry states.
     * Motion is previous minus current, in unjittered UV coordinates. dt is seconds. */
    public void record(VkCommandBuffer cmd,VulkanResources.Image color,VulkanResources.Image depth,VulkanResources.Image motion,
                       VulkanResources.Image exposure,VulkanResources.Image reactive,VulkanResources.Image composition,VulkanResources.Image output,
                       Jitter jitter,float dt,float near,float far,float fovRadians,boolean reset) {
        if(closed)throw new IllegalStateException("FSR closed");
        if(!Float.isFinite(dt)||dt<0||!Float.isFinite(near)||near<=0||!Float.isFinite(far)||far<=near||!Float.isFinite(fovRadians)||fovRadians<=0||fovRadians>=Math.PI
            ||jitter==null||!Float.isFinite(jitter.x())||!Float.isFinite(jitter.y()))throw new IllegalArgumentException("Invalid temporal FSR parameters");
        requireSize(color,renderWidth,renderHeight);requireSize(depth,renderWidth,renderHeight);requireSize(motion,renderWidth,renderHeight);
        requireSize(exposure,1,1);
        requireSize(output,outputWidth,outputHeight);if(reactive!=null)requireSize(reactive,renderWidth,renderHeight);if(composition!=null)requireSize(composition,renderWidth,renderHeight);
        if(cmd.getDevice()!=c.device||(output.usage&VK_IMAGE_USAGE_STORAGE_BIT)==0||exposure.format!=VK_FORMAT_R32_SFLOAT
            ||depth.format!=VK_FORMAT_R32_SFLOAT&&depth.format!=VK_FORMAT_D32_SFLOAT||motion.format!=VK_FORMAT_R16G16_SFLOAT&&motion.format!=VK_FORMAT_R32G32_SFLOAT
            ||reactive!=null&&reactive.format!=VK_FORMAT_R8_UNORM||composition!=null&&composition.format!=VK_FORMAT_R8_UNORM)throw new IllegalArgumentException("Invalid FSR device/format/usage");
        if((requiredResources&16)!=0&&reactive==null||(requiredResources&32)!=0&&composition==null)throw new IllegalArgumentException("Provider requires masks");
        try(MemoryStack s=MemoryStack.stackPush()) {
            var d=s.calloc(432);header(d,0x10001L);d.putLong(16,cmd.address());
            resource(d,24,color,4,false);resource(d,72,depth,4,true);resource(d,120,motion,4,false);
            resource(d,168,exposure,4,false);
            if(reactive!=null)resource(d,216,reactive,4,false);if(composition!=null)resource(d,264,composition,4,false);
            resource(d,312,output,2,false);
            d.putFloat(360,jitter.x()).putFloat(364,jitter.y()).putFloat(368,renderWidth).putFloat(372,renderHeight)
                .putInt(376,renderWidth).putInt(380,renderHeight).putInt(384,outputWidth).putInt(388,outputHeight)
                .putFloat(400,dt*1000).putFloat(404,1).put(408,(byte)(reset?1:0)).putFloat(412,near).putFloat(416,far)
                .putFloat(420,fovRadians).putFloat(424,1);
            checkFsr(invokePPI(memAddress(context),memAddress(d),dispatch),"dispatch");
        }
    }
    private void requireSize(VulkanResources.Image image,int w,int h){if(image==null||image.context!=c||image.width!=w||image.height!=h||image.layers!=1||image.levels!=1||image.samples!=1||image.handle==0||(image.usage&VK_IMAGE_USAGE_SAMPLED_BIT)==0)throw new IllegalArgumentException("FSR image extent/lifetime/usage mismatch");}
    private static void resource(ByteBuffer d,int o,VulkanResources.Image i,int state,boolean depth) {
        int format=switch(i.format) {
            case VK_FORMAT_R16G16B16A16_SFLOAT -> 4;case VK_FORMAT_R8G8B8A8_UNORM -> 10;
            case VK_FORMAT_R16G16_SFLOAT -> 18;case VK_FORMAT_R32G32_SFLOAT -> 6;
            case VK_FORMAT_R8_UNORM -> 25;case VK_FORMAT_R32_SFLOAT,VK_FORMAT_D32_SFLOAT -> 28;
            default -> throw new IllegalArgumentException("Unsupported FSR input format: "+i.format);
        };
        d.putLong(o,i.handle).putInt(o+8,2).putInt(o+12,format).putInt(o+16,i.width).putInt(o+20,i.height)
            .putInt(o+24,1).putInt(o+28,1).putInt(o+36,(depth?4:0)|(state==2?2:0)).putInt(o+40,state);
    }
    /** Caller must retire all submitted dispatches before close. */
    @Override public void close() {
        if(closed)return;closed=true;
        try{if(context.getLong(0)!=0&&destroy!=0)checkFsr(invokePPI(memAddress(context),0L,destroy),"destroy context");}
        finally{if(loader!=null)loader.free();if(upscaler!=null)upscaler.free();memFree(version);memFree(backend);memFree(creation);memFree(context);}
    }
}
