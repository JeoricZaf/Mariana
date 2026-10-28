package com.fifthtide.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.MeshPart;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

/** Real-OpenGL regression for the collapsed line on the first frame of a cast.
 * Runs in a hidden window, without desktop input or campaign save access. */
public final class FishingCastRenderChecks extends ApplicationAdapter {
    private static final float[] CAST_KICKS={1f,Math.nextDown(1f),.99f,.75f,.5f,.25f,.01f,0f};
    private final SceneState scene=new SceneState();
    private WorldRenderer renderer;
    private PerspectiveCamera camera;
    private Field obstaclesField,surfacesField,lineField;
    private int frames;

    @Override public void create() {
        renderer=new WorldRenderer();
        renderer.resize(960,540);
        camera=new PerspectiveCamera(75,960,540);
        camera.near=.08f;camera.far=180;
        camera.position.set(-3.4f,2.65f,0);
        camera.lookAt(-6,0,0);camera.update();
        scene.fishing=true;scene.targetSpotId=7;scene.dayProgress=.4f;
        scene.spots.add(new SceneState.SpotVisual(7,-6,0,1));
        try {
            obstaclesField=WorldRenderer.class.getDeclaredField("weatherObstacles");
            obstaclesField.setAccessible(true);
            surfacesField=WorldRenderer.class.getDeclaredField("weatherSurfaces");
            surfacesField.setAccessible(true);
            lineField=WorldRenderer.class.getDeclaredField("line");
            lineField.setAccessible(true);
        } catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
        System.out.println("Fishing cast renderer: "+Gdx.gl.glGetString(GL20.GL_RENDERER));
    }

    @SuppressWarnings("unchecked") @Override public void render() {
        int pose=frames%CAST_KICKS.length;
        int weather=(frames/CAST_KICKS.length)%4;
        scene.rodLevel=frames/(CAST_KICKS.length*4);
        scene.castKick=CAST_KICKS[pose];
        scene.rain=(weather&1)!=0?.65f:0;
        scene.wind=(weather&2)!=0?.65f:0;
        scene.time=frames/60f;
        System.out.println("Render cast: rod="+scene.rodLevel+" weather="+weather+" kick="+scene.castKick);
        renderer.render(camera,scene,1/60f);
        try {
            List<WeatherSurfaces.Placed> obstacles=(List<WeatherSurfaces.Placed>)obstaclesField.get(renderer);
            if(obstacles.isEmpty())throw new AssertionError("physical weather surfaces were removed");
            ModelInstance line=(ModelInstance)lineField.get(renderer);
            Map<MeshPart,WeatherSurfaces> surfaces=(Map<MeshPart,WeatherSurfaces>)surfacesField.get(renderer);
            WeatherSurfaces lineSurface=surfaces.get(line.nodes.first().parts.first().meshPart);
            long segments=obstacles.stream().filter(p->p.surfaces==lineSurface).count();
            if(pose==0&&(segments<1||segments>=5))
                throw new AssertionError("cast start must retain real segments and omit the collapsed one: "+segments);
            if(pose==CAST_KICKS.length-1&&segments!=5)
                throw new AssertionError("fully cast line must keep all five physical segments: "+segments);
            for(WeatherSurfaces.Placed obstacle:obstacles) {
                float determinant=obstacle.transform.det();
                if(!Float.isFinite(determinant)||determinant==0)
                    throw new AssertionError("cast submitted a singular weather transform");
            }
        } catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
        frames++;
        if(frames==3*4*CAST_KICKS.length) {
            System.out.println("PASS: "+frames+" casting frames across all three rods and clear/rain/wind/combined weather");
            Gdx.app.exit();
        }
    }

    @Override public void dispose() { if(renderer!=null)renderer.dispose(); }

    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration config=new Lwjgl3ApplicationConfiguration();
        config.setTitle("Fifth Tide - fishing cast regression");
        config.setWindowedMode(960,540);config.setInitialVisible(false);
        config.disableAudio(true);config.useVsync(false);config.setForegroundFPS(0);
        config.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new FishingCastRenderChecks(),config);
    }
}
