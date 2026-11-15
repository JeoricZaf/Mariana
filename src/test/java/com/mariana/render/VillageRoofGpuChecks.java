package com.mariana.render;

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

/** Check the packaged boathouse roof from below and above, using its authored two-sided material. */
public final class VillageRoofGpuChecks extends ApplicationAdapter {
    @Override public void create() {
        var scene=new VillageScene((com.badlogic.gdx.files.FileHandle)null);
        if(scene.isFallback())throw new AssertionError("Packaged binary village missing");
        String vertex="attribute vec3 a_position;uniform mat4 u_projViewTrans,u_worldTrans;"
            +"void main(){gl_Position=u_projViewTrans*u_worldTrans*vec4(a_position,1);}";
        String fragment="#ifdef GL_ES\nprecision mediump float;\n#endif\n"
            +"void main(){gl_FragColor=gl_FrontFacing?vec4(0,1,0,1):vec4(1,0,0,1);}";
        var batch=new ModelBatch(new DefaultShaderProvider(vertex,fragment));
        var target=new FrameBuffer(Pixmap.Format.RGBA8888,128,128,true);
        try {
            var village=new ModelInstance(scene.instance().model,"boathouse/LOD0");
            if(village.nodes.size!=1)throw new AssertionError("Packaged boathouse roof missing");
            for(var material:village.materials) {
                var cull=(com.badlogic.gdx.graphics.g3d.attributes.IntAttribute)material.get(com.badlogic.gdx.graphics.g3d.attributes.IntAttribute.CullFace);
                if(cull==null||cull.value!=GL20.GL_NONE)throw new AssertionError("Boathouse must retain authored two-sided roof");
            }
            var camera=new PerspectiveCamera(65,128,128);camera.near=.1f;camera.far=40;
            for(float eye:new float[]{4,11})for(float x:new float[]{-29,-26,-23}) {
                camera.position.set(x,eye,0);camera.up.set(0,0,-1);
                camera.lookAt(x,7,0);camera.update();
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
                if(front+back<10000)throw new AssertionError("Packaged roof disappears at "
                    +x+","+eye+": front="+front+", back="+back);
            }
            System.out.println("PASS village roof: packaged binary boathouse visible from six inside/outside views with authored two-sided material");
        } finally {target.dispose();batch.dispose();scene.dispose();}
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
