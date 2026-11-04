package com.fifthtide.benchmark;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.*;
import com.fifthtide.model.GameSettings;
import com.fifthtide.render.SceneState;
import com.fifthtide.render.vulkan.*;
import java.io.*;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import static org.lwjgl.vulkan.VK10.*;

/** Isolated native production-world benchmark, without menus, audio or campaign I/O. */
public final class BenchmarkMain {
    static JsonValue value(Object value) {
        if(value==null)return new JsonValue(JsonValue.ValueType.nullValue);
        if(value instanceof Map<?,?> map){var json=new JsonValue(JsonValue.ValueType.object);map.forEach((key,item)->json.addChild(key.toString(),value(item)));return json;}
        if(value instanceof Iterable<?> list){var json=new JsonValue(JsonValue.ValueType.array);for(Object item:list)json.addChild(value(item));return json;}
        if(value instanceof Boolean b)return new JsonValue(b);
        if(value instanceof Float||value instanceof Double)return new JsonValue(((Number)value).doubleValue());
        if(value instanceof Number n)return new JsonValue(n.longValue());
        return new JsonValue(value.toString());
    }
    private static void identity(Path output,Map<String,Object> info)throws IOException {
        Files.writeString(output.resolve("identity.json"),value(info).prettyPrint(JsonWriter.OutputType.json,100));
    }
    static void requireSubmission(long frame,int submitted,int presented) {
        if(submitted!=frame+1||presented!=frame+1)throw new IllegalStateException("Benchmark frame was not rendered/presented (surface minimized, resized or out of date)");
    }
    private static Map<String,Object> capabilities(VulkanContext c) {
        var result=new LinkedHashMap<String,Object>();
        try(var stack=MemoryStack.stackPush()) {
            var p=VkPhysicalDeviceProperties.calloc(stack);vkGetPhysicalDeviceProperties(c.physical,p);
            result.put("vendor_id",p.vendorID());result.put("device_id",p.deviceID());result.put("device_type",p.deviceType());result.put("driver_version_raw",p.driverVersion());result.put("timestamp_period_ns",p.limits().timestampPeriod());result.put("max_image_dimension_2d",p.limits().maxImageDimension2D());
            result.put("fsr_features_enabled",c.fsrFeaturesEnabled);var format=VkFormatProperties.calloc(stack);vkGetPhysicalDeviceFormatProperties(c.physical,VK_FORMAT_R16G16B16A16_UNORM,format);result.put("r16g16b16a16_unorm_optimal_features",format.optimalTilingFeatures());result.put("r16g16b16a16_unorm_storage",(format.optimalTilingFeatures()&VK_FORMAT_FEATURE_STORAGE_IMAGE_BIT)!=0);
            var memory=VkPhysicalDeviceMemoryProperties.calloc(stack);vkGetPhysicalDeviceMemoryProperties(c.physical,memory);
            var heaps=new ArrayList<Map<String,Object>>();for(int i=0;i<memory.memoryHeapCount();i++)heaps.add(Map.of("bytes",memory.memoryHeaps(i).size(),"flags",memory.memoryHeaps(i).flags()));result.put("memory_heaps",heaps);
        }
        return result;
    }
    public static void main(String[] args)throws Exception {
        long mainEntryEpochMillis=System.currentTimeMillis(),startup=System.nanoTime();var spec=BenchmarkSpec.parse(args);Files.createDirectories(spec.output);
        if(Files.exists(spec.output.resolve("frames.csv")))throw new IllegalArgumentException("Refusing to overwrite samples");
        var info=new LinkedHashMap<String,Object>();info.put("backend","vulkan");info.put("preserved_commit","f6e186c0c82487c947f9b554404186ffc2ecb5f1");info.put("scenario",spec.scenario);info.put("seed",BenchmarkSpec.SEED);info.put("status","initializing");info.put("jdk",System.getProperty("java.runtime.version"));info.put("workload","production world, no HUD/audio/gameplay simulation");info.put("warmup_simulation_seconds",spec.warmup);info.put("requested_measurement_wall_seconds",spec.seconds);info.put("instrument",spec.instrument);info.put("capture",spec.capture);identity(spec.output,info);
        info.put("spec_version",BenchmarkSpec.VERSION);info.put("fixture_version",BenchmarkSpec.FIXTURE_VERSION);info.put("camera_near",BenchmarkSpec.CAMERA_NEAR);info.put("camera_far",BenchmarkSpec.CAMERA_FAR);info.put("camera_fov",BenchmarkSpec.CAMERA_FOV);info.put("fixed_step_s",BenchmarkSpec.STEP);info.put("warmup_frames",(long)Math.ceil(spec.warmup*60));info.put("visible",true);info.put("quality",spec.quality);info.put("vsync",spec.vsync);info.put("jvm_start_epoch_ms",ManagementFactory.getRuntimeMXBean().getStartTime());info.put("main_entry_epoch_ms",mainEntryEpochMillis);info.put("variant","Vulkan + Windows shader newline portability fix");info.put("benchmark_entry_utc",java.time.Instant.now().toString());identity(spec.output,info);
        GdxNativesLoader.load();Gdx.files=new Lwjgl3Files();MathUtils.random.setSeed(BenchmarkSpec.SEED);
        try(var c=new VulkanContext(spec.width,spec.height,true)) {
            info.put("device",c.deviceName);info.put("api",c.apiVersion);info.put("validation",c.validationEnabled);info.put("capabilities",capabilities(c));info.put("context_ms",(System.nanoTime()-startup)/1e6);info.put("status","context_ready");identity(spec.output,info);
            if(spec.stage.equals("init")){info.put("status","complete");identity(spec.output,info);return;}
            var settings=spec.settings();var settingValues=new TreeMap<String,Integer>();for(var k:GameSettings.Key.values())settingValues.put(k.name(),settings.get(k));info.put("settings",settingValues);var graphics=new TreeMap<String,Integer>();for(var k:new GameSettings.Key[]{GameSettings.Key.MSAA,GameSettings.Key.SCALE,GameSettings.Key.ANISOTROPY,GameSettings.Key.TEXTURES,GameSettings.Key.WATER,GameSettings.Key.REFLECTIONS,GameSettings.Key.CAUSTICS,GameSettings.Key.FLUID,GameSettings.Key.WEATHER,GameSettings.Key.EFFECTS})graphics.put(k.name(),settings.get(k));info.put("graphics_settings",graphics);info.put("texture_quality",settings.get(GameSettings.Key.TEXTURES));info.put("anisotropy",settings.get(GameSettings.Key.ANISOTROPY));info.put("scale_percent",settings.get(GameSettings.Key.SCALE));
            try(var renderer=new VulkanRenderer(c,settings.get(GameSettings.Key.MSAA));
                var frames=new PrintWriter(Files.newBufferedWriter(spec.output.resolve("frames.csv")));
                var gpu=new PrintWriter(Files.newBufferedWriter(spec.output.resolve("gpu.csv")))) {
                renderer.vsync(spec.vsync);renderer.textureQuality=settings.get(GameSettings.Key.TEXTURES);
                VulkanBenchmarkTiming timing=spec.instrument?new VulkanBenchmarkTiming(c,gpu):null;renderer.benchmarkTiming=timing;
                var draws=new ArrayList<VulkanRenderer.Draw>();var world=new VulkanWorldView(renderer,draws);
                try {
                    world.configure(settings);var state=new SceneState();var camera=new PerspectiveCamera(75,renderer.width,renderer.height);camera.near=BenchmarkSpec.CAMERA_NEAR;camera.far=BenchmarkSpec.CAMERA_FAR;camera.update();info.put("camera_near",camera.near);info.put("camera_far",camera.far);info.put("camera_fov",camera.fieldOfView);
                    info.put("output_width",renderer.width);info.put("output_height",renderer.height);info.put("internal_width",renderer.worldWidth());info.put("internal_height",renderer.worldHeight());info.put("native_msaa",renderer.samples);info.put("actual_msaa",Math.max(1,renderer.samples));info.put("present_mode",renderer.presentMode);info.put("timestamp_valid_bits",timing==null?null:timing.validBits);info.put("gpu_timing_scope","submitted frame command buffer: FFT/wake prepare, opaque, water/foreground, temporal depth/motion/masks, composite; excludes standalone initialization/upload submissions, CPU preparation, fence/acquire/present waits");info.put("ready_ms",(System.nanoTime()-startup)/1e6);info.put("status","running");identity(spec.output,info);
                    frames.println("frame,phase,simulation_s,frame_ms,main_cpu_ms,update_ms,render_ms,wait_ms,gpu_ms,draws,dispatches,capture,prepare_ms,submission_ms");frames.flush();
                    var bean=ManagementFactory.getThreadMXBean();boolean cpu=bean.isCurrentThreadCpuTimeSupported();if(cpu&&!bean.isThreadCpuTimeEnabled())bean.setThreadCpuTimeEnabled(true);
                    long warmupFrames=(long)Math.ceil(spec.warmup*60),frame=0,measureStart=0,previousStart=0;String pending=null;
                    while(true) {
                        long start=System.nanoTime();if(pending!=null){frames.println(pending.replace("{frame_ms}",Double.toString((start-previousStart)/1e6)));frames.flush();}
                        if(spec.frames>0&&frame>=spec.frames)break;
                        boolean measuring=frame>=warmupFrames;if(measuring&&measureStart==0){measureStart=start;info.put("measurement_start_utc",java.time.Instant.now().toString());}
                        if(measuring&&(start-measureStart)/1e9>=spec.seconds)break;
                        long cpuStart=cpu?bean.getCurrentThreadCpuTime():0;
                        long updateStart=System.nanoTime();spec.update(state,camera,frame);long updated=System.nanoTime();
                        renderer.awaitFrame();long waited=System.nanoTime();
                        world.render(camera,state,BenchmarkSpec.STEP);long prepared=System.nanoTime();
                        boolean capture=spec.capture&&(frame==0||frame==60||frame==120);
                        var image=renderer.render(draws,capture);long end=System.nanoTime();
                        requireSubmission(frame,renderer.submittedFrames,renderer.presentedFrames);
                        if(frame==0){info.put("first_frame_ms",(end-startup)/1e6);info.put("first_frame_utc",java.time.Instant.now().toString());identity(spec.output,info);}
                        if(image!=null&&capture)ImageIO.write(image,"PNG",spec.output.resolve(String.format(Locale.ROOT,"frame-%06d.png",frame)).toFile());
                        String phase=spec.capture?"capture":measuring?"measure":"warmup";
                        pending=String.format(Locale.ROOT,"%d,%s,%.9f,{frame_ms},%s,%.6f,%.6f,%.6f,,,,%s,%.6f,%.6f",frame,phase,state.time,cpu?Double.toString((bean.getCurrentThreadCpuTime()-cpuStart)/1e6):"",(updated-updateStart)/1e6,(end-waited)/1e6,(waited-updated)/1e6,capture,(prepared-waited)/1e6,(end-prepared)/1e6);
                        previousStart=start;frame++;
                    }
                    info.put("measurement_end_utc",java.time.Instant.now().toString());renderer.awaitFrame();info.put("frames",frame);info.put("submitted_frames",renderer.submittedFrames);info.put("presented_frames",renderer.presentedFrames);info.put("validation_errors",c.validationErrors);info.put("status",c.validationErrors==0?"complete":"validation_failed");identity(spec.output,info);
                    if(c.validationErrors>0)throw new IllegalStateException("Vulkan validation errors: "+c.validationErrors);
                } finally {renderer.awaitDisposal();world.dispose();if(timing!=null){timing.close();renderer.benchmarkTiming=null;}}
            }
        } catch(Throwable error) {info.put("status","failed");info.put("error",error.toString());identity(spec.output,info);throw error;}
        System.out.println("BENCHMARK_RESULT "+spec.output);
    }
}
