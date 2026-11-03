package com.fifthtide.render.vulkan;

import com.badlogic.gdx.graphics.OrthographicCamera;
import com.fifthtide.render.ToolIconPose;
import com.fifthtide.ui.HudCanvas;
import java.util.*;

/** One native render-to-texture atlas of the six original tools, at original thumbnail resolution. */
public final class VulkanToolIcons implements AutoCloseable {
    private final VulkanRenderer renderer;
    private final VulkanResources.Image atlas;
    private final long texture;
    private final HudCanvas.Image[] regions;
    public VulkanToolIcons(VulkanRenderer renderer,VulkanModel... models) {
        this.renderer=renderer;renderer.awaitFrame();renderer.materials.thumbnailLighting();
        var camera=new OrthographicCamera(2.4f,2.4f);camera.position.set(0,0,6);camera.lookAt(0,0,0);camera.near=.1f;camera.far=20;camera.update();
        List<List<VulkanRenderer.Draw>> cells=new ArrayList<>();
        for(int i=0;i<models.length;i++)cells.add(models[i].thumbnailDraws(camera.combined,i));
        atlas=renderer.thumbnailAtlas(cells,128);
        try{texture=renderer.texture(atlas);}catch(RuntimeException|Error e){atlas.close();throw e;}
        regions=new HudCanvas.Image[models.length];
        for(int i=0;i<regions.length;i++)regions[i]=new HudCanvas.Image(new VulkanHudCanvas.Region(texture,i/(float)models.length,0,(i+1f)/models.length,1));
    }
    public HudCanvas.Image get(int tool,int rodLevel){return regions[ToolIconPose.index(tool,rodLevel)];}
    public void close(){renderer.awaitDisposal();renderer.releaseTexture(texture);atlas.close();}
}
