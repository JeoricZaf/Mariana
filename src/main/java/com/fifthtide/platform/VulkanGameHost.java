package com.fifthtide.platform;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.backends.lwjgl3.audio.OpenALLwjgl3Audio;
import com.badlogic.gdx.utils.*;
import com.fifthtide.FifthTideGame;
import com.fifthtide.debug.DebugOptions;
import com.fifthtide.debug.DebugScript;
import com.fifthtide.debug.DebugEvidence;
import com.fifthtide.model.*;
import com.fifthtide.render.vulkan.*;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import static org.lwjgl.glfw.GLFW.*;

/** Owns a NO_API window and runs the original coordinator. No Lwjgl3Application or GL initialization. */
public final class VulkanGameHost implements Application,AutoCloseable {
    public final VulkanContext context;
    public final VulkanRenderer renderer;
    public final GlfwGameGraphics graphics;
    public final GlfwGameInput input;
    public final VulkanGamePlatform platform;
    public final FifthTideGame game;
    private final Lwjgl3Files files=new Lwjgl3Files();
    private OpenALLwjgl3Audio audio;
    private final Path preferenceDirectory;
    private final ConcurrentLinkedQueue<Runnable> runnables=new ConcurrentLinkedQueue<>();
    private final List<LifecycleListener> lifecycle=new ArrayList<>();
    private ApplicationLogger logger=new Lwjgl3ApplicationLogger();private int logLevel=LOG_INFO;
    private boolean exiting,closed,created;
    public VulkanGameHost(Path save,Path captures,SettingsStore store,GameSettings desired,int width,int height,boolean visible,boolean muted){
        this(save,captures,store,desired,width,height,visible,muted,false,null);
    }
    public VulkanGameHost(Path save,Path captures,SettingsStore store,GameSettings desired,int width,int height,boolean visible,boolean muted,boolean debug,DebugScript script){
        GdxNativesLoader.load();preferenceDirectory=save.toAbsolutePath().getParent();
        context=new VulkanContext(width,height,visible);
        VulkanRenderer builtRenderer=null;GlfwGameGraphics builtGraphics=null;GlfwGameInput builtInput=null;
        try{
            builtRenderer=new VulkanRenderer(context,desired.get(GameSettings.Key.MSAA));renderer=builtRenderer;
            renderer.textureQuality=desired.get(GameSettings.Key.TEXTURES);
            builtGraphics=new GlfwGameGraphics(context.window,renderer);graphics=builtGraphics;
            builtInput=new GlfwGameInput(context.window);input=builtInput;
            Gdx.app=this;Gdx.graphics=graphics;Gdx.input=input;Gdx.files=files;Gdx.gl=null;Gdx.gl20=null;Gdx.gl30=null;Gdx.gl31=null;Gdx.gl32=null;
            if(!muted){try{audio=new OpenALLwjgl3Audio();}catch(RuntimeException e){System.err.println("Audio unavailable; continuing silently: "+e.getMessage());}}
            Gdx.audio=audio;
            platform=new VulkanGamePlatform(renderer);
            game=new FifthTideGame(save,captures,false,muted||audio==null,debug,script,store,desired,platform);
            graphics.resizeListener((w,h)->{if(created)game.resize(w,h);});
            graphics.setTitle("FIFTH TIDE | Vulkan");
            glfwSetWindowSizeLimits(context.window,960,540,GLFW_DONT_CARE,GLFW_DONT_CARE);
            input.focusListener(focused->{if(!focused&&created){for(var l:lifecycle)l.pause();game.pause();}else if(focused&&created){for(var l:lifecycle)l.resume();game.resume();}});
            game.create();created=true;game.resize(graphics.getWidth(),graphics.getHeight());
        }catch(RuntimeException|Error e){try{if(builtInput!=null)builtInput.close();if(builtGraphics!=null)builtGraphics.close();if(audio!=null)audio.dispose();if(builtRenderer!=null)builtRenderer.close();}finally{context.close();}throw e;}
    }
    public static void launch(DebugOptions options)throws Exception {
        if(options.smoke())throw new IllegalArgumentException("Native full-campaign smoke verification remains pending. Use tools/verify-vulkan-integration.py for the native coordinator suite.");
        DebugScript script=options.script()==null?null:DebugScript.parse(options.script());
        Path captures=options.debug()?DebugEvidence.createRun():options.captures();
        Path settings=options.settings()==null?(options.debug()?captures:options.save().toAbsolutePath().getParent()).resolve("settings.properties"):options.settings();
        SettingsStore store=new SettingsStore(settings);GameSettings desired=store.load();
        int width=options.sizeOverride()?options.width():desired.display().windowWidth(),height=options.sizeOverride()?options.height():desired.display().windowHeight();
        try(VulkanGameHost host=new VulkanGameHost(options.save(),captures,store,desired,width,height,script==null,options.muted(),options.debug(),script)){
            if(!options.debug()&&!options.sizeOverride()&&desired.display().fullscreen())new com.fifthtide.SettingsRuntime(false,host.platform).display(desired);
            while(!host.exiting&&!glfwWindowShouldClose(host.context.window)){host.frame();host.graphics.pace();}
        }catch(RuntimeException|Error failure){throw new IllegalStateException("Vulkan could not run: "+failure.getMessage()+". A compatible Vulkan device and driver are required.",failure);}
    }
    public void frame(){glfwPollEvents();input.beginFrame();for(Runnable r;(r=runnables.poll())!=null;)r.run();graphics.nextFrame();if(graphics.getBackBufferWidth()>0&&graphics.getBackBufferHeight()>0&&graphics.shouldRender())game.render();else glfwWaitEventsTimeout(.05);if(audio!=null)audio.update();}
    public void close(){
        if(closed)return;closed=true;
        try{if(created){for(var l:lifecycle)l.pause();game.pause();game.dispose();for(var l:lifecycle)l.dispose();}}
        finally{try{input.close();graphics.close();if(audio!=null)audio.dispose();renderer.close();}
            finally{try{context.close();}finally{Gdx.app=null;Gdx.graphics=null;Gdx.input=null;Gdx.audio=null;Gdx.files=null;}}}
    }
    public ApplicationListener getApplicationListener(){return game;}public Graphics getGraphics(){return graphics;}public Input getInput(){return input;}public Audio getAudio(){return audio;}public com.badlogic.gdx.Files getFiles(){return files;}public Net getNet(){throw new UnsupportedOperationException("Fifth Tide is offline; no network service is installed");}
    public ApplicationType getType(){return ApplicationType.Desktop;}public int getVersion(){return 0;}public long getJavaHeap(){return Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory();}public long getNativeHeap(){throw new UnsupportedOperationException("Total native heap accounting is unavailable; Vulkan allocations are owned explicitly");}
    public Preferences getPreferences(String name){if(name.contains("/")||name.contains("\\")||name.equals(".."))throw new IllegalArgumentException("Invalid preference name");return new Lwjgl3Preferences(files.absolute(preferenceDirectory.resolve(name+".xml").toString()));}
    public Clipboard getClipboard(){return new Clipboard(){public String getContents(){String value=glfwGetClipboardString(context.window);return value==null?"":value;}public boolean hasContents(){return !getContents().isEmpty();}public void setContents(String text){glfwSetClipboardString(context.window,text);}};}
    public void postRunnable(Runnable r){runnables.add(Objects.requireNonNull(r));glfwPostEmptyEvent();}public void exit(){exiting=true;glfwSetWindowShouldClose(context.window,true);}public void addLifecycleListener(LifecycleListener l){lifecycle.add(l);}public void removeLifecycleListener(LifecycleListener l){lifecycle.remove(l);}
    public void setApplicationLogger(ApplicationLogger l){logger=l;}public ApplicationLogger getApplicationLogger(){return logger;}public void setLogLevel(int v){logLevel=v;}public int getLogLevel(){return logLevel;}
    public void log(String tag,String text){if(logLevel>=LOG_INFO)logger.log(tag,text);}public void log(String tag,String text,Throwable t){if(logLevel>=LOG_INFO)logger.log(tag,text,t);}public void error(String tag,String text){if(logLevel>=LOG_ERROR)logger.error(tag,text);}public void error(String tag,String text,Throwable t){if(logLevel>=LOG_ERROR)logger.error(tag,text,t);}public void debug(String tag,String text){if(logLevel>=LOG_DEBUG)logger.debug(tag,text);}public void debug(String tag,String text,Throwable t){if(logLevel>=LOG_DEBUG)logger.debug(tag,text,t);}
}
