package com.fifthtide.benchmark;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.JsonWriter;
import com.badlogic.gdx.utils.ScreenUtils;
import com.fifthtide.model.GameSettings;
import com.fifthtide.render.SceneState;
import com.fifthtide.render.TextureSettings;
import com.fifthtide.render.WorldRenderer;
import java.io.BufferedWriter;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import static org.lwjgl.opengl.GL33.*;

/** Isolated production-world benchmark. Never opens campaign saves or personal settings. */
public final class BenchmarkMain extends ApplicationAdapter {
    private final BenchmarkSpec spec;
    private final long launch=System.nanoTime();
    private final java.lang.management.ThreadMXBean cpu=ManagementFactory.getThreadMXBean();
    private final SceneState state=new SceneState();
    private PerspectiveCamera camera;
    private WorldRenderer world;
    private BufferedWriter frames,gpu;
    private GpuTimer timer;
    private long firstRender=-1,contextReady=-1,worldReady=-1,previousStart,previousFrame=-1,previousSim,measuredStart;
    private long frame,warmupFrames;
    private double previousCpu,previousUpdate,previousRender;
    private String previousPhase,firstFrameUtc,measurementStartUtc,measurementEndUtc;
    private static long mainEntryEpochMs;
    private boolean complete,closed;

    private BenchmarkMain(BenchmarkSpec spec){this.spec=spec;}
    public static void main(String[] args)throws Exception {
        mainEntryEpochMs=System.currentTimeMillis();
        var spec=BenchmarkSpec.parse(args);
        Files.createDirectories(spec.output);
        if(Files.exists(spec.output.resolve("identity.json"))||Files.exists(spec.output.resolve("frames.csv")))
            throw new IllegalArgumentException("Benchmark output already contains a run");
        var app=new BenchmarkMain(spec);
        var config=new Lwjgl3ApplicationConfiguration();
        config.setTitle("Fifth Tide | OpenGL benchmark");config.setWindowedMode(spec.width,spec.height);
        config.setResizable(false);config.setInitialVisible(true);config.disableAudio(true);
        config.useVsync(spec.vsync);config.setForegroundFPS(0);config.setIdleFPS(0);
        config.setBackBufferConfig(8,8,8,8,24,8,spec.settings().get(GameSettings.Key.MSAA));
        // Preserve DesktopLauncher's compatibility context and LibGDX GL20 path.
        try {new Lwjgl3Application(app,config);}
        catch(Throwable failure){failure.printStackTrace();app.failed(failure);System.exit(1);}
    }
    @Override public void create(){
        try {
            if(cpu.isThreadCpuTimeSupported()&&!cpu.isThreadCpuTimeEnabled())cpu.setThreadCpuTimeEnabled(true);
            warmupFrames=(long)Math.ceil(spec.warmup*60);
            frames=Files.newBufferedWriter(spec.output.resolve("frames.csv"));
            frames.write("frame,phase,simulation_s,frame_ms,main_cpu_ms,update_ms,render_ms,wait_ms,gpu_ms,draws,dispatches,capture\n");frames.flush();
            gpu=Files.newBufferedWriter(spec.output.resolve("gpu.csv"));gpu.write("frame,gpu_ms\n");gpu.flush();
            contextReady=System.nanoTime();identity("context-ready",null);
            if(spec.stage.equals("init")){complete=true;identity("complete",null);Gdx.app.exit();return;}
            MathUtils.random.setSeed(BenchmarkSpec.SEED);
            TextureSettings.quality(spec.settings().get(GameSettings.Key.TEXTURES));
            world=new WorldRenderer();world.configure(spec.settings());
            world.resize(Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
            camera=new PerspectiveCamera(BenchmarkSpec.CAMERA_FOV,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());camera.near=BenchmarkSpec.CAMERA_NEAR;camera.far=BenchmarkSpec.CAMERA_FAR;
            if(spec.instrument)timer=new GpuTimer();
            worldReady=System.nanoTime();identity("world-ready",null);
        }catch(Throwable failure){throw new IllegalStateException("Benchmark initialization failed",failure);}
    }
    @Override public void render(){
        if(world==null)return;
        try {
            long start=System.nanoTime();
            if(previousFrame>=0){
                frames.write(String.format(Locale.ROOT,"%d,%s,%.8f,%.6f,%.6f,%.6f,%.6f,,,,,%s%n",previousFrame,previousPhase,previousSim*BenchmarkSpec.STEP,(start-previousStart)/1e6,previousCpu,previousUpdate,previousRender,spec.capture));frames.flush();
                if(firstRender<0){firstRender=start;firstFrameUtc=java.time.Instant.now().toString();identity("rendering",null);}
            }
            if(timer!=null)timer.collect(gpu);
            boolean measured=frame>=warmupFrames;
            if(measured&&measuredStart==0){measuredStart=start;measurementStartUtc=java.time.Instant.now().toString();}
            if((spec.frames>0&&frame>=spec.frames)||(measured&&start-measuredStart>=spec.seconds*1e9)){
                measurementEndUtc=java.time.Instant.now().toString();complete=true;identity("complete",null);Gdx.app.exit();return;
            }
            long cpuStart=cpuTime(),updateStart=System.nanoTime();
            spec.update(state,camera,frame);
            long renderStart=System.nanoTime();
            int query=timer==null?-1:timer.begin(frame);
            world.render(camera,state,BenchmarkSpec.STEP);
            if(timer!=null)timer.end(query);
            if(org.lwjgl.opengl.GL.getCapabilities().glGetGraphicsResetStatus!=0&&org.lwjgl.opengl.GL45.glGetGraphicsResetStatus()!=GL_NO_ERROR)
                throw new IllegalStateException("OpenGL driver reset");
            int error=glGetError();if(error!=GL_NO_ERROR)throw new IllegalStateException("OpenGL error 0x"+Integer.toHexString(error));
            long end=System.nanoTime(),cpuEnd=cpuTime();
            if(spec.capture&&(frame==0||frame==60||frame==120))capture(frame);
            previousStart=start;previousFrame=frame;previousSim=frame;
            previousPhase=spec.capture?"capture":measured?"measure":"warmup";
            previousUpdate=(renderStart-updateStart)/1e6;previousRender=(end-renderStart)/1e6;
            previousCpu=cpuStart<0||cpuEnd<0?Double.NaN:(cpuEnd-cpuStart)/1e6;
            frame++;
        }catch(Throwable failure){failed(failure);throw new IllegalStateException("Benchmark frame failed",failure);}
    }
    private long cpuTime(){return cpu.isCurrentThreadCpuTimeSupported()?cpu.getCurrentThreadCpuTime():-1;}
    private void capture(long frame)throws Exception {
        String name=String.format(Locale.ROOT,"frame-%06d",frame);
        Pixmap pixels=ScreenUtils.getFrameBufferPixmap(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try{PixmapIO.writePNG(Gdx.files.absolute(spec.output.resolve(name+".png").toString()),pixels,-1,true);}finally{pixels.dispose();}
        try(var json=new JsonWriter(Files.newBufferedWriter(spec.output.resolve(name+".json")))){
            json.setOutputType(JsonWriter.OutputType.json);json.object().set("frame",frame).set("simulation_s",state.time).set("scenario",spec.scenario)
                .set("camera_x",camera.position.x).set("camera_y",camera.position.y).set("camera_z",camera.position.z)
                .set("direction_x",camera.direction.x).set("direction_y",camera.direction.y).set("direction_z",camera.direction.z)
                .set("storm",state.storm).set("rain",state.rain).set("flood",state.flood).set("equipped_tool",state.equippedTool).pop();
        }
    }
    private void identity(String status,String failure)throws Exception {
        Path target=spec.output.resolve("identity.json");
        try(var json=new JsonWriter(Files.newBufferedWriter(target))){
            json.setOutputType(JsonWriter.OutputType.json);
            json.object().set("backend","opengl").set("preserved_commit","382cb4e5e5c4caf4e5feec71be6b0fae13f20939")
                .set("status",status).set("failure",failure).set("device",glGetString(GL_RENDERER)).set("vendor",glGetString(GL_VENDOR)).set("api",glGetString(GL_VERSION))
                .set("output_width",Gdx.graphics.getBackBufferWidth()).set("output_height",Gdx.graphics.getBackBufferHeight())
                .set("internal_width",world==null?null:Gdx.graphics.getBackBufferWidth()*spec.settings().get(GameSettings.Key.SCALE)/100)
                .set("internal_height",world==null?null:Gdx.graphics.getBackBufferHeight()*spec.settings().get(GameSettings.Key.SCALE)/100)
                .set("samples",glGetInteger(GL_SAMPLES)).set("requested_msaa",spec.settings().get(GameSettings.Key.MSAA))
                .set("scenario",spec.scenario).set("quality",spec.quality).set("vsync",spec.vsync).set("instrument",spec.instrument)
                .set("capture",spec.capture).set("seed",BenchmarkSpec.SEED)
                .set("spec_version",BenchmarkSpec.VERSION).set("fixture_version",BenchmarkSpec.FIXTURE_VERSION).set("fixed_step_s",BenchmarkSpec.STEP)
                .set("camera_near",camera==null?null:camera.near).set("camera_far",camera==null?null:camera.far).set("camera_fov",camera==null?null:camera.fieldOfView)
                .set("texture_quality",spec.settings().get(GameSettings.Key.TEXTURES)).set("anisotropy",spec.settings().get(GameSettings.Key.ANISOTROPY)).set("scale_percent",spec.settings().get(GameSettings.Key.SCALE)).set("visible",true)
                .set("jvm_start_epoch_ms",ManagementFactory.getRuntimeMXBean().getStartTime()).set("main_entry_epoch_ms",mainEntryEpochMs)
                .set("first_frame_utc",firstFrameUtc).set("measurement_start_utc",measurementStartUtc).set("measurement_end_utc",measurementEndUtc).set("warmup_frames",warmupFrames).set("rendered_frames",frame)
                .set("startup_ms",(contextReady-launch)/1e6).set("world_ready_ms",worldReady<0?null:(worldReady-launch)/1e6)
                .set("first_frame_ms",firstRender<0?null:(firstRender-launch)/1e6).set("elapsed_ms",(System.nanoTime()-launch)/1e6)
                .set("gpu_timing","GL_TIMESTAMP ring; world-render GPU timeline envelope including submission bubbles; no forced query waits")
                .set("cpu_timing","main_cpu_ms is thread execution in scene update/render, render_ms wall time; frame_ms includes automatic swap/pacing to next callback")
                .set("wait_ms",(String)null).set("draws",(String)null).set("dispatches",(String)null)
                .set("scope","production world renderer without gameplay coordinator, HUD or audio; presentation snapshots do not benchmark gameplay simulation")
                .set("complete",complete).object("graphics_settings");
            for(var key:new GameSettings.Key[]{GameSettings.Key.MSAA,GameSettings.Key.SCALE,GameSettings.Key.ANISOTROPY,GameSettings.Key.TEXTURES,GameSettings.Key.WATER,GameSettings.Key.REFLECTIONS,GameSettings.Key.CAUSTICS,GameSettings.Key.FLUID,GameSettings.Key.WEATHER,GameSettings.Key.EFFECTS})json.set(key.name(),spec.settings().get(key));
            json.pop().pop();
        }
    }
    private void failed(Throwable failure){try{if(Gdx.gl!=null)identity("failed",failure.toString());}catch(Exception reporting){failure.addSuppressed(reporting);}}
    @Override public void dispose(){
        if(closed)return;closed=true;
        try{if(timer!=null){timer.collect(gpu);timer.close();}if(world!=null)world.dispose();}
        catch(Exception failure){failed(failure);throw new IllegalStateException(failure);}
        finally{try{if(frames!=null)frames.close();if(gpu!=null)gpu.close();}catch(Exception failure){throw new IllegalStateException(failure);}}
    }
    /** Slots are reused only after availability; a saturated ring drops a timing rather than stalling. */
    private static final class GpuTimer implements AutoCloseable {
        private final int[] begin=new int[16],end=new int[16];
        private final long[] frame=new long[16];
        private int cursor;
        GpuTimer(){for(int i=0;i<16;i++){begin[i]=glGenQueries();end[i]=glGenQueries();frame[i]=-1;}}
        int begin(long index){int slot=cursor;cursor=(cursor+1)%16;if(frame[slot]>=0)return -1;frame[slot]=index;glQueryCounter(begin[slot],GL_TIMESTAMP);return slot;}
        void end(int slot){if(slot>=0)glQueryCounter(end[slot],GL_TIMESTAMP);}
        void collect(BufferedWriter output)throws Exception {
            for(int i=0;i<16;i++)if(frame[i]>=0&&glGetQueryObjecti(end[i],GL_QUERY_RESULT_AVAILABLE)!=0){
                long a=glGetQueryObjectui64(begin[i],GL_QUERY_RESULT),b=glGetQueryObjectui64(end[i],GL_QUERY_RESULT);
                output.write(String.format(Locale.ROOT,"%d,%.6f%n",frame[i],(b-a)/1e6));frame[i]=-1;
            }
            output.flush();
        }
        public void close(){for(int query:begin)glDeleteQueries(query);for(int query:end)glDeleteQueries(query);}
    }
}
