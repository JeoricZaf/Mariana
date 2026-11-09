package com.fifthtide.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider;

/** The authored roof has reverse faces: only the camera-facing layer may draw. */
public final class VillageRoofGpuChecks extends ApplicationAdapter {
    @Override public void create() {
        var assets=new RealisticAssets();
        var model=assets.loadPath("models/malitbog/village.g3dj");
        String vertex="attribute vec3 a_position;uniform mat4 u_projViewTrans,u_worldTrans;"
            +"void main(){gl_Position=u_projViewTrans*u_worldTrans*vec4(a_position,1);}";
        String fragment="#ifdef GL_ES\nprecision mediump float;\n#endif\n"
            +"void main(){gl_FragColor=gl_FrontFacing?vec4(0,1,0,1):vec4(1,0,0,1);}";
        var batch=new ModelBatch(new DefaultShaderProvider(vertex,fragment));
        var target=new FrameBuffer(Pixmap.Format.RGBA8888,128,128,true);
        try {
            var village=new ModelInstance(model);
            var camera=new PerspectiveCamera(65,128,128);camera.near=.1f;camera.far=40;
            for(float eye:new float[]{2,9})for(float x:new float[]{-3,4,11}) {
                camera.position.set(x,eye,-7);camera.up.set(0,0,-1);
                camera.lookAt(x,5.2f,-5);camera.update();
                target.begin();
                Gdx.gl.glClearColor(0,0,0,1);
                Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT|GL20.GL_DEPTH_BUFFER_BIT);
                batch.begin(camera);batch.render(village);batch.end();
                var pixels=Pixmap.createFromFrameBuffer(0,0,128,128);
                target.end();
                int front=0,back=0;
                try {
                    for(int py=0;py<128;py++)for(int px=0;px<128;px++) {
                        int color=pixels.getPixel(px,py);
                        if((color>>>24)>200)back++;
                        if(((color>>>16)&255)>200)front++;
                    }
                } finally {pixels.dispose();}
                if(back!=0||front<1000)throw new AssertionError("Roof layers compete or disappear at "
                    +x+","+eye+": front="+front+", back="+back);
            }
            System.out.println("PASS village roof: no competing reverse faces from six inside/outside views");
        } finally {target.dispose();batch.dispose();model.dispose();assets.dispose();}
        Gdx.app.exit();
    }

    public static void main(String[] args) {
        ShaderProgram.pedantic=false;
        var config=new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(128,128);config.setInitialVisible(false);
        config.disableAudio(true);config.useVsync(false);
        new Lwjgl3Application(new VillageRoofGpuChecks(),config);
    }
}
