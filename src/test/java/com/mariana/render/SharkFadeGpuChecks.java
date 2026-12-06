package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.Renderable;
import com.badlogic.gdx.graphics.g3d.Shader;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute;
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** Verifies that a fading underwater shark loses its refraction depth silhouette. */
public final class SharkFadeGpuChecks extends ApplicationAdapter {
    @Override public void create() {
        RealisticAssets assets=new RealisticAssets();
        Model model=assets.load("shark");
        ModelBatch batch=new ModelBatch(new DefaultShaderProvider() {
            @Override protected Shader createShader(Renderable renderable) {
                return new RealisticAssets.AssetShader(renderable,config);
            }
        });
        FrameBuffer buffer=new FrameBuffer(Pixmap.Format.RGBA8888,128,128,true);
        try {
            ModelInstance shark=new ModelInstance(model);
            for(var material:shark.materials) {
                material.id="real-shark-retreat";
                material.set(new BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA,1f),
                    new DepthTestAttribute(GL20.GL_LEQUAL,true));
            }
            PerspectiveCamera camera=new PerspectiveCamera(55,128,128);
            camera.near=.05f;camera.far=20;
            camera.position.set(2,1.5f,3);camera.lookAt(0,0,0);camera.update();
            Environment environment=new Environment();
            environment.set(new ColorAttribute(ColorAttribute.AmbientLight,.7f,.7f,.7f,1));
            int full=depthSamples(buffer,batch,camera,environment,shark,1f);
            int half=depthSamples(buffer,batch,camera,environment,shark,.5f);
            int gone=depthSamples(buffer,batch,camera,environment,shark,0f);
            if(full<100||half<full*.35f||half>full*.65f||gone!=0)
                throw new AssertionError("Depth silhouette must fade with the shark: "+full+" / "+half+" / "+gone);
            if(Gdx.gl.glGetError()!=GL20.GL_NO_ERROR)throw new AssertionError("Shark fade generated a GPU error");
            System.out.println("PASS shark color and underwater depth coverage fade together: "+full+" / "+half+" / "+gone);
        } finally {buffer.dispose();batch.dispose();model.dispose();assets.dispose();}
        Gdx.app.exit();
    }

    private static int depthSamples(FrameBuffer buffer,ModelBatch batch,PerspectiveCamera camera,
                                    Environment environment,ModelInstance shark,float opacity) {
        for(var material:shark.materials)
            material.get(BlendingAttribute.class,BlendingAttribute.Type).opacity=opacity;
        buffer.begin();
        Gdx.gl.glDepthMask(true);Gdx.gl.glClearDepthf(1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT|GL20.GL_DEPTH_BUFFER_BIT);
        batch.begin(camera);batch.render(shark,environment);batch.end();
        var pixels=BufferUtils.createFloatBuffer(128*128);
        GL11.glReadPixels(0,0,128,128,GL11.GL_DEPTH_COMPONENT,GL11.GL_FLOAT,pixels);
        int samples=0;
        for(int i=0;i<pixels.capacity();i++)if(pixels.get(i)<.999f)samples++;
        buffer.end();
        return samples;
    }

    public static void main(String[] args) {
        var config=new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(128,128);config.setInitialVisible(false);config.disableAudio(true);
        config.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new SharkFadeGpuChecks(),config);
    }
}
