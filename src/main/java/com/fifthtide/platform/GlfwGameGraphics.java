package com.fifthtide.platform;

import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.glutils.GLVersion;
import com.fifthtide.render.vulkan.VulkanRenderer;
import java.nio.IntBuffer;
import org.lwjgl.glfw.*;
import org.lwjgl.system.MemoryStack;
import static org.lwjgl.glfw.GLFW.*;

/** Real GLFW window/display operations; null GL interfaces explicitly mean no GL backend. */
public final class GlfwGameGraphics implements Graphics,AutoCloseable {
    public static final class Monitor extends Graphics.Monitor {public final long handle;Monitor(long handle,int x,int y,String name){super(x,y,name);this.handle=handle;}}
    public static final class Mode extends Graphics.DisplayMode {public final long monitor;Mode(long monitor,GLFWVidMode mode){super(mode.width(),mode.height(),mode.refreshRate(),mode.redBits()+mode.greenBits()+mode.blueBits());this.monitor=monitor;}}
    private final long window;private final VulkanRenderer renderer;
    private int fpsLimit,fps,frames,logWidth,logHeight;private long frame=-1,last=System.nanoTime(),counter=last;private float delta=1/60f;
    private boolean continuous=true,requested=true;
    private final GLFWWindowSizeCallback resize;
    private java.util.function.BiConsumer<Integer,Integer> listener=(w,h)->{};
    public GlfwGameGraphics(long window,VulkanRenderer renderer){this.window=window;this.renderer=renderer;
        resize=GLFWWindowSizeCallback.create((win,w,h)->{if(w>0&&h>0)listener.accept(w,h);});glfwSetWindowSizeCallback(window,resize);
    }
    public void resizeListener(java.util.function.BiConsumer<Integer,Integer> listener){this.listener=listener;}
    public void nextFrame(){long now=System.nanoTime();delta=(now-last)/1_000_000_000f;last=now;frame++;frames++;if(now-counter>=1_000_000_000L){fps=frames;frames=0;counter=now;}}
    public void pace(){if(fpsLimit>0){long left=(long)(1_000_000_000.0/fpsLimit)-(System.nanoTime()-last);if(left>0)java.util.concurrent.locks.LockSupport.parkNanos(left);}}
    private int dimension(boolean framebuffer,boolean width){try(MemoryStack s=MemoryStack.stackPush()){IntBuffer w=s.ints(0),h=s.ints(0);if(framebuffer)glfwGetFramebufferSize(window,w,h);else glfwGetWindowSize(window,w,h);return width?w.get(0):h.get(0);}}
    public int getWidth(){return dimension(false,true);}public int getHeight(){return dimension(false,false);}public int getBackBufferWidth(){return dimension(true,true);}public int getBackBufferHeight(){return dimension(true,false);}public float getBackBufferScale(){return getBackBufferWidth()/(float)Math.max(1,getWidth());}
    public boolean isGL30Available(){return false;}public boolean isGL31Available(){return false;}public boolean isGL32Available(){return false;}public GL20 getGL20(){return null;}public GL30 getGL30(){return null;}public GL31 getGL31(){return null;}public GL32 getGL32(){return null;}
    private void noGl(){throw new UnsupportedOperationException("Vulkan window: OpenGL is unavailable");}public void setGL20(GL20 v){noGl();}public void setGL30(GL30 v){noGl();}public void setGL31(GL31 v){noGl();}public void setGL32(GL32 v){noGl();}public GLVersion getGLVersion(){throw new UnsupportedOperationException("Vulkan has no GLVersion; use GamePlatform.version");}
    public int getSafeInsetLeft(){return 0;}public int getSafeInsetTop(){return 0;}public int getSafeInsetBottom(){return 0;}public int getSafeInsetRight(){return 0;}
    public long getFrameId(){return frame;}public float getDeltaTime(){return delta;}public float getRawDeltaTime(){return delta;}public int getFramesPerSecond(){return fps;}public GraphicsType getType(){return GraphicsType.LWJGL3;}
    private Monitor monitor(long id){try(MemoryStack s=MemoryStack.stackPush()){IntBuffer x=s.ints(0),y=s.ints(0);glfwGetMonitorPos(id,x,y);return new Monitor(id,x.get(0),y.get(0),glfwGetMonitorName(id));}}
    public Monitor getPrimaryMonitor(){return monitor(glfwGetPrimaryMonitor());}
    public Monitor[] getMonitors(){var ids=glfwGetMonitors();if(ids==null||!ids.hasRemaining())throw new IllegalStateException("No GLFW displays available");Monitor[] result=new Monitor[ids.remaining()];long primary=glfwGetPrimaryMonitor();int n=0;result[n++]=monitor(primary);for(int i=ids.position();i<ids.limit();i++)if(ids.get(i)!=primary)result[n++]=monitor(ids.get(i));return result;}
    public Monitor getMonitor(){long id=glfwGetWindowMonitor(window);if(id!=0)return monitor(id);try(MemoryStack s=MemoryStack.stackPush()){IntBuffer x=s.ints(0),y=s.ints(0);glfwGetWindowPos(window,x,y);long best=-1;Monitor chosen=getPrimaryMonitor();for(Monitor m:getMonitors()){Mode mode=getDisplayMode(m);long overlap=(long)Math.max(0,Math.min(x.get(0)+getWidth(),m.virtualX+mode.width)-Math.max(x.get(0),m.virtualX))*Math.max(0,Math.min(y.get(0)+getHeight(),m.virtualY+mode.height)-Math.max(y.get(0),m.virtualY));if(overlap>best){best=overlap;chosen=m;}}return chosen;}}
    public Mode getDisplayMode(){return getDisplayMode(getMonitor());}public Mode getDisplayMode(Graphics.Monitor monitor){long id=((Monitor)monitor).handle;GLFWVidMode mode=glfwGetVideoMode(id);if(mode==null)throw new IllegalStateException("Monitor disconnected");return new Mode(id,mode);}
    public Mode[] getDisplayModes(){return getDisplayModes(getMonitor());}public Mode[] getDisplayModes(Graphics.Monitor monitor){long id=((Monitor)monitor).handle;var modes=glfwGetVideoModes(id);if(modes==null)throw new IllegalStateException("Monitor disconnected");Mode[] result=new Mode[modes.remaining()];for(int i=0;i<result.length;i++)result[i]=new Mode(id,modes.get(i));return result;}
    public boolean supportsDisplayModeChange(){return true;}
    public boolean setFullscreenMode(DisplayMode mode){Mode m=(Mode)mode;glfwSetWindowMonitor(window,m.monitor,0,0,m.width,m.height,m.refreshRate);glfwPollEvents();return glfwGetWindowMonitor(window)==m.monitor&&getWidth()==m.width&&getHeight()==m.height;}
    public boolean setWindowedMode(int w,int h){if(w<=0||h<=0)return false;if(isFullscreen()){Monitor m=getMonitor();glfwSetWindowMonitor(window,0,m.virtualX+32,m.virtualY+32,w,h,GLFW_DONT_CARE);}else glfwSetWindowSize(window,w,h);glfwPollEvents();return !isFullscreen()&&getWidth()==w&&getHeight()==h;}
    public boolean isFullscreen(){return glfwGetWindowMonitor(window)!=0;}public void setTitle(String title){glfwSetWindowTitle(window,title);}public void setUndecorated(boolean v){glfwSetWindowAttrib(window,GLFW_DECORATED,v?GLFW_FALSE:GLFW_TRUE);}public void setResizable(boolean v){glfwSetWindowAttrib(window,GLFW_RESIZABLE,v?GLFW_TRUE:GLFW_FALSE);}
    public void setVSync(boolean value){renderer.vsync(value);}public void setForegroundFPS(int fps){fpsLimit=Math.max(0,fps);}
    public BufferFormat getBufferFormat(){return new BufferFormat(8,8,8,8,32,0,0,false);}public boolean supportsExtension(String name){return false;}
    public void setContinuousRendering(boolean value){continuous=value;}public boolean isContinuousRendering(){return continuous;}public void requestRendering(){requested=true;}public boolean shouldRender(){boolean value=continuous||requested;requested=false;return value;}
    private float ppi(boolean horizontal){Monitor m=getMonitor();try(MemoryStack s=MemoryStack.stackPush()){IntBuffer w=s.ints(0),h=s.ints(0);glfwGetMonitorPhysicalSize(m.handle,w,h);int mm=horizontal?w.get(0):h.get(0);return mm<=0?96:(horizontal?getDisplayMode(m).width:getDisplayMode(m).height)*25.4f/mm;}}
    public float getPpiX(){return ppi(true);}public float getPpiY(){return ppi(false);}public float getPpcX(){return getPpiX()/2.54f;}public float getPpcY(){return getPpiY()/2.54f;}public float getDensity(){return getPpiX()/160f;}
    private final java.util.Map<Cursor.SystemCursor,Long> cursors=new java.util.HashMap<>();
    private final class NativeCursor implements Cursor {long handle;NativeCursor(long handle){if(handle==0)throw new IllegalStateException("GLFW cursor creation failed");this.handle=handle;}public void dispose(){if(handle!=0){glfwDestroyCursor(handle);handle=0;}}}
    public Cursor newCursor(Pixmap pixels,int x,int y){if(pixels.getFormat()!=Pixmap.Format.RGBA8888)throw new IllegalArgumentException("Cursor requires RGBA8888");try(MemoryStack s=MemoryStack.stackPush()){var image=GLFWImage.calloc(s).width(pixels.getWidth()).height(pixels.getHeight()).pixels(pixels.getPixels());return new NativeCursor(glfwCreateCursor(image,x,y));}}
    public void setCursor(Cursor cursor){glfwSetCursor(window,cursor==null?0:((NativeCursor)cursor).handle);}
    public void setSystemCursor(Cursor.SystemCursor cursor){int shape=switch(cursor){case Arrow->GLFW_ARROW_CURSOR;case Ibeam->GLFW_IBEAM_CURSOR;case Crosshair->GLFW_CROSSHAIR_CURSOR;case Hand->GLFW_HAND_CURSOR;case HorizontalResize->GLFW_HRESIZE_CURSOR;case VerticalResize->GLFW_VRESIZE_CURSOR;default->GLFW_ARROW_CURSOR;};glfwSetCursor(window,cursors.computeIfAbsent(cursor,c->glfwCreateStandardCursor(shape)));}
    public void close(){glfwSetWindowSizeCallback(window,null);resize.free();for(long c:cursors.values())if(c!=0)glfwDestroyCursor(c);}
}
