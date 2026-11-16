package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.MathUtils;
import com.mariana.model.BoatDeck;
import java.util.Arrays;

/** Hidden real-GL fixture, independent of campaign saves. */
public final class DebugRenderChecks extends ApplicationAdapter {
    private WorldRenderer world;
    private final SceneState scene=new SceneState();
    private PerspectiveCamera camera;
    private int stage;
    private byte[] baseline;
    private WorldRenderer.Diagnostics first;
    private static void checkGl(String where) {
        int error=Gdx.gl.glGetError();
        if(error!=GL20.GL_NO_ERROR)throw new AssertionError(where+": OpenGL error 0x"+Integer.toHexString(error));
    }
    @Override public void create() {
        world=new WorldRenderer();world.resize(640,360);
        camera=new PerspectiveCamera(70,640,360);camera.near=.08f;camera.far=180;
        camera.position.set(BoatDeck.SPAWN_X,BoatDeck.EYE_Y,BoatDeck.SPAWN_Z);
        camera.direction.set(MathUtils.sinDeg(-170)*MathUtils.cosDeg(-10),MathUtils.sinDeg(-10),-MathUtils.cosDeg(-170)*MathUtils.cosDeg(-10));camera.update();
        scene.playerX=0;scene.playerZ=.4f;
        if(world.diagnostics()!=null)throw new AssertionError("sample before render");
        checkGl("renderer initialization");
        world.render(camera,scene,0);checkGl("normal world render without diagnostics");
        world.setDebugEnabled(true);
    }
    @Override public void render() {
        try {
            checkGl("before stage "+stage);
            boolean clear=world.clearCastAim(camera);
            checkGl("cast check stage "+stage);
            world.setDebugOverlays(false,false,false);
            world.render(camera,scene,0);
            checkGl("world render without overlays stage "+stage);
            if(stage>0) {
                world.setDebugOverlays(stage==1,stage==2,stage==3);
                world.render(camera,scene,0);
                checkGl("world render with overlay stage "+stage);
            }
            WorldRenderer.Diagnostics data=world.diagnostics();
            if(data==null||data.samples().size()!=5||data.matrix().size()!=16)throw new AssertionError("missing samples");
            if(stage==0) {
                first=data;
                try { data.matrix().set(0,99f);throw new AssertionError("mutable matrix"); }
                catch(UnsupportedOperationException expected) { }
                Matrix4 transform=new Matrix4();for(int i=0;i<16;i++)transform.val[i]=data.matrix().get(i);
                if(!DebugWorldOverlay.geometry(transform,scene,data,false,false,false).isEmpty())
                    throw new AssertionError("disabled geometry");
                var leak=new SceneState.LeakVisual(BoatDeck.LEAK_X,2.5f,.8f);
                scene.leaks.add(leak);
                var spatial=DebugWorldOverlay.geometry(transform,scene,data,true,false,false);
                scene.leaks.clear();
                if(spatial.size()!=25 || !spatial.get(0).family().equals("deck") ||
                        !spatial.get(4).family().equals("catch bucket exclusion"))throw new AssertionError("deck geometry");
                Vector3 corner=new Vector3(BoatDeck.MIN_X,BoatDeck.FLOOR_Y,BoatDeck.MIN_Z).mul(transform);
                var edge=spatial.get(0);
                if(Math.abs(corner.x-edge.ax())>1e-6f||Math.abs(corner.y-edge.ay())>1e-6f||
                        Math.abs(corner.z-edge.az())>1e-6f)throw new AssertionError("deck transform");
                Vector3 reach=new Vector3(leak.x+BoatDeck.REPAIR_REACH,BoatDeck.FLOOR_Y,leak.z).mul(transform);
                var ring=spatial.get(9);
                if(Math.abs(reach.x-ring.ax())>1e-6f||Math.abs(reach.y-ring.ay())>1e-6f||Math.abs(reach.z-ring.az())>1e-6f)
                    throw new AssertionError("interaction reach transform");
                if(DebugWorldOverlay.geometry(transform,scene,data,false,true,false).size()!=13)
                    throw new AssertionError("water geometry");
                if(DebugWorldOverlay.geometry(transform,scene,data,false,false,true).size()!=3)
                    throw new AssertionError("fishing geometry");
            } else if(data.time()!=first.time()||!data.samples().equals(first.samples())||!data.matrix().equals(first.matrix()))
                throw new AssertionError("frozen presentation changed");
            if(stage>0&&!clear)throw new AssertionError("fishing preset is obstructed");
            Pixmap pixels=Pixmap.createFromFrameBuffer(0,0,640,360);
            byte[] image=new byte[pixels.getPixels().remaining()];pixels.getPixels().get(image);pixels.dispose();
            if(stage==0)baseline=image;
            else if(Arrays.equals(baseline,image))throw new AssertionError("overlay produced no visible pixels: "+stage);
            System.out.println("PASS renderer stage "+stage);
            if(++stage==4) {
                scene.time=1f/60f;world.setDebugOverlays(false,false,false);world.render(camera,scene,1f/60f);
                if(world.diagnostics().frame()!=data.frame()+1||world.diagnostics().time()!=scene.time||first.time()!=0)
                    throw new AssertionError("step/render correspondence");
                System.out.println("PASS renderer fixed step and fishing preset");Gdx.app.exit();
            }
        } catch(Throwable failure) { failure.printStackTrace();System.exit(1); }
    }
    @Override public void dispose(){if(world!=null)world.dispose();}
    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration config=new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(640,360);config.setInitialVisible(false);config.disableAudio(true);
        config.setBackBufferConfig(8,8,8,8,24,8,4);
        new Lwjgl3Application(new DebugRenderChecks(),config);
    }
}
