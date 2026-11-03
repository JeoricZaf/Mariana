package com.fifthtide.platform;
import com.fifthtide.render.*;
import com.fifthtide.render.vulkan.*;
import com.fifthtide.ui.GameHud;
import com.fifthtide.model.GameSettings;
import java.nio.IntBuffer;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.ImageIO;
import static org.lwjgl.glfw.GLFW.*;

public final class VulkanGamePlatform implements GamePlatform {
    public final VulkanRenderer renderer;
    public VulkanHudCanvas canvas;
    private final List<VulkanRenderer.Draw> draws=new ArrayList<>();
    public VulkanGamePlatform(VulkanRenderer renderer){this.renderer=renderer;}
    public WorldView createWorld(){return new VulkanWorldView(renderer,draws);}
    public GameHud createHud(){canvas=new VulkanHudCanvas(renderer);return new GameHud(canvas);}
    public long window(){return renderer.context.window;}
    public String renderer(){return "Vulkan | "+renderer.context.deviceName;}
    public String vendor(){return "Vulkan physical device";}
    public String version(){return renderer.context.apiVersion;}
    public void beforeHud(){} // Native HUD pipeline independently disables depth, no global GPU state.
    public void present(){canvas.appendDraws(draws);renderer.render(draws,false);}
    public void capture(Path target)throws Exception {for(int retry=0;retry<4;retry++){var image=renderer.render(draws,true);if(image!=null){ImageIO.write(image,"PNG",target.toFile());return;}}throw new IllegalStateException("Vulkan surface unavailable for screenshot");}
    public void viewport(IntBuffer out){out.put(0,0).put(1,0).put(2,renderer.width).put(3,renderer.height);}
    public int maxSamples(){return renderer.maxSamples();}public int actualSamples(){return renderer.samples==1?0:renderer.samples;}public int maxAnisotropy(){return (int)renderer.context.maxAnisotropy;}
    public boolean supportsSamples(int count){return renderer.supportsSamples(count);}
    public void positionWindow(int x,int y){glfwSetWindowPos(window(),x,y);}
    public boolean preserveDesiredQuality(){return true;}
}
