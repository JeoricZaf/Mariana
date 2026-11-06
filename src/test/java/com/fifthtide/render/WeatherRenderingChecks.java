package com.fifthtide.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;

/** Hidden-window regression: wind and storms alone do not submit weather geometry; rain does. */
public final class WeatherRenderingChecks extends ApplicationAdapter {
    private WorldRenderer renderer;
    private PerspectiveCamera camera;
    private final SceneState scene = new SceneState();
    private Mesh weatherMesh;
    private int frame;

    @Override public void create() {
        verifyRefit();
        renderer = new WorldRenderer();
        renderer.resize(960, 540);
        camera = new PerspectiveCamera(70, 960, 540);
        camera.near = .08f; camera.far = 180;
        camera.position.set(0, 3, 3); camera.lookAt(0, 3, -5); camera.update();
        scene.cinematic = true; scene.rodVisible = false; scene.dayProgress = .45f;
        try {
            var field = WorldRenderer.class.getDeclaredField("rainMesh");
            field.setAccessible(true);
            weatherMesh = (Mesh) field.get(renderer);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private static void verifyRefit() {
        var mesh=new Mesh(false,6,9,com.badlogic.gdx.graphics.VertexAttribute.Position());
        float[] vertices={0,2,0, 0,2,2, 2,2,0, 0,3,0, 0,3,2, 2,3,0};
        try {
            mesh.setVertices(vertices);
            mesh.setIndices(new short[]{3,4,5, 0,1,2, 3,4,5});
            var part=new com.badlogic.gdx.graphics.g3d.model.MeshPart("refit",mesh,3,6,com.badlogic.gdx.graphics.GL20.GL_TRIANGLES);
            var pose=new com.badlogic.gdx.math.Matrix4().scale(2,1,.5f);
            var refit=new WeatherSurfaces.Refittable(part,vertices);
            for(int i=0;i<vertices.length;i+=3)vertices[i]+=4;
            mesh.setVertices(vertices);
            refit.refit();
            var updated=new WeatherSurfaces.Placed(refit.surface,pose);
            var rebuilt=new WeatherSurfaces.Placed(WeatherSurfaces.from(part),pose);
            var start=new com.badlogic.gdx.math.Vector3(8.1f,8,.1f);
            var end=new com.badlogic.gdx.math.Vector3(8.1f,0,.1f);
            float hit=updated.hit(start,end,.04f,null);
            if(hit<=0||hit!=rebuilt.hit(start,end,.04f,null))
                throw new AssertionError("Refit missed the moved triangles or changed the first rain contact");
            start.x=end.x=.1f;
            if(updated.hit(start,end,.04f,null)>=0)
                throw new AssertionError("Refit retained a stale rain contact");
        } finally {mesh.dispose();}
        System.out.println("PASS refit preserves swept rain contact with moved indexed geometry");
    }

    @Override public void render() {
        scene.time = frame / 60f;
        scene.wind = frame == 0 ? 1 : 0;
        scene.storm = frame == 1 ? 1 : 0;
        scene.rain = frame == 2 ? 1 : 0;
        renderer.render(camera, scene, 1 / 60f);
        int vertices = weatherMesh.getNumVertices();
        if (frame < 2 && vertices != 0) throw new AssertionError((frame == 0 ? "Wind" : "Storm") + " submitted weather geometry: " + vertices);
        if (frame == 2) {
            if (vertices == 0) throw new AssertionError("Rain did not submit weather geometry");
            System.out.println("Weather rendering checks passed: wind and storm submit no strokes; rain submits " + vertices + " vertices.");
            Gdx.app.exit();
        }
        frame++;
    }

    @Override public void dispose() { if (renderer != null) renderer.dispose(); }
    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(960, 540); config.setInitialVisible(false); config.disableAudio(true);
        config.useVsync(false); config.setForegroundFPS(0);
        new Lwjgl3Application(new WeatherRenderingChecks(), config);
    }
}
