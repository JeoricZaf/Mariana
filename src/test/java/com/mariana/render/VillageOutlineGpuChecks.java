package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.Renderable;
import com.badlogic.gdx.graphics.g3d.Shader;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.shaders.DefaultShader;
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;

/** Save-free MSAA regression for the detached palm-card contours, using production shader selection. */
public final class VillageOutlineGpuChecks extends ApplicationAdapter {
    @Override public void create() {
        var scene=new VillageScene((com.badlogic.gdx.files.FileHandle)null);
        boolean baseline=Boolean.getBoolean("outline.baseline");
        var provider=new DefaultShaderProvider() {
            @Override protected Shader createShader(Renderable renderable) {
                return baseline?new DefaultShader(renderable,RealisticAssets.shaderConfig()):
                    new RealisticAssets.AssetShader(renderable,config);
            }
        };
        var batch=new ModelBatch(provider);
        try {
            var samples=com.badlogic.gdx.utils.BufferUtils.newIntBuffer(1);
            Gdx.gl.glGetIntegerv(GL20.GL_SAMPLES,samples);
            check(samples.get(0)>=2,"Regression needs a multisampled framebuffer");
            check(!scene.isFallback(),"Packaged barangay required");
            var palm=new ModelInstance(scene.instance().model,"trunk_low/LOD1_cutout",true);
            for(var material:palm.materials)material.id="real-village-"+material.id;
            var environment=new Environment();
            environment.set(new ColorAttribute(ColorAttribute.AmbientLight,1,1,1,1));
            var renderable=palm.getRenderable(new Renderable());
            renderable.environment=environment;
            if(!baseline) {
                Shader village=provider.getShader(renderable);
                var ordinary=new Renderable().set(renderable);
                ordinary.material=renderable.material.copy();ordinary.material.id="real-bucket";
                check(!village.canRender(ordinary),"Village shader leaked into ordinary assets");
                Shader regular=provider.getShader(ordinary);
                check(!regular.canRender(renderable),"Ordinary shader reused for village");
                check(provider.getShader(renderable)==village,"Village shader not reused");
                check(provider.getShader(ordinary)==regular,"Ordinary shader not reused");
            }
            BoundingBox bounds=palm.calculateBoundingBox(new BoundingBox());
            Vector3 center=bounds.getCenter(new Vector3());
            float radius=bounds.getDimensions(new Vector3()).len()*.5f;
            var camera=new PerspectiveCamera(45,1000,1000);camera.near=.1f;camera.far=1000;
            camera.position.set(center.x,center.y-radius,center.z+radius*1.8f);
            camera.lookAt(center);camera.update();
            Gdx.gl.glClearColor(.6f,.7f,.8f,1);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT|GL20.GL_DEPTH_BUFFER_BIT);
            batch.begin(camera);batch.render(palm,environment);batch.end();
            Pixmap pixels=Pixmap.createFromFrameBuffer(0,0,1000,1000);
            try {
                String label=baseline?"ordinary-uv":"village-centroid-uv";
                var output=Gdx.files.local("build/barangay-outline/fixed-gpu/"+label+"-msaa"+samples.get(0)+"-angle1.png");
                output.parent().mkdirs();PixmapIO.writePNG(output,pixels,-1,true);
                int top=count(pixels,230,145,800,205),left=count(pixels,75,425,140,560);
                int detail=count(pixels,180,250,850,850);
                System.out.println(label+" MSAA="+samples.get(0)+" top="+top+" left="+left+" palm="+detail);
                check(detail>130000&&detail<145000,"Palm detail or alpha cutouts changed");
                check(top<=5&&left<=5,"Detached palm-card MSAA contours present");
            } finally {pixels.dispose();}
        } finally {batch.dispose();scene.dispose();Gdx.app.exit();}
    }

    private static int count(Pixmap pixels,int x0,int y0,int x1,int y1) {
        int background=pixels.getPixel(0,0),count=0;
        // Reference regions use PNG's top-left origin; framebuffer readback is bottom-up.
        for(int y=y0;y<y1;y++)for(int x=x0;x<x1;x++) {
            int color=pixels.getPixel(x,pixels.getHeight()-1-y);
            for(int shift=24;shift>=8;shift-=8)if(Math.abs(((color>>>shift)&255)-((background>>>shift)&255))>2) {
                count++;break;
            }
        }
        return count;
    }

    private static void check(boolean condition,String message) {
        if(!condition)throw new AssertionError(message);
    }

    public static void main(String[] args) {
        ShaderProgram.pedantic=false;
        var config=new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(1000,1000);config.setInitialVisible(false);
        config.disableAudio(true);config.useVsync(false);
        config.setBackBufferConfig(8,8,8,8,24,8,Integer.getInteger("outline.samples",8));
        new Lwjgl3Application(new VillageOutlineGpuChecks(),config);
    }
}
