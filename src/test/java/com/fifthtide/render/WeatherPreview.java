package com.fifthtide.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.List;

/** Isolated interactive rendering fixture, never reads/writes a campaign save. */
public final class WeatherPreview extends ApplicationAdapter {
    private static boolean scripted;
    private WorldRenderer renderer;
    private final SceneState scene=new SceneState();
    private PerspectiveCamera camera;
    private Model prop;
    private ModelInstance obstacle;
    private SpriteBatch text;
    private BitmapFont font;
    private int mode=3,view=0,frames;
    private boolean tilt,moving=true,paused;
    private long renderNanos;
    private Field meshField,verticesField,indexField;
    private long checkedRibbons;
    @SuppressWarnings("unchecked") @Override public void create() {
        renderer=new WorldRenderer();
        camera=new PerspectiveCamera(70,960,540); camera.near=.08f;camera.far=180;
        scene.cinematic=true;scene.rodVisible=false;scene.dayProgress=.45f;scene.storm=.65f;
        prop=new ModelBuilder().createBox(1.5f,4,1.5f,new Material(ColorAttribute.createDiffuse(Color.ORANGE)),VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);
        obstacle=new ModelInstance(prop);
        try {
            Field scenery=WorldRenderer.class.getDeclaredField("scenery");scenery.setAccessible(true);
            ((List<ModelInstance>)scenery.get(renderer)).add(obstacle);
            meshField=WorldRenderer.class.getDeclaredField("rainMesh");meshField.setAccessible(true);
            verticesField=WorldRenderer.class.getDeclaredField("rainVertices");verticesField.setAccessible(true);
            indexField=WorldRenderer.class.getDeclaredField("weatherIndex");indexField.setAccessible(true);
        } catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
        text=new SpriteBatch();font=new BitmapFont();setView();
        System.out.println("WeatherPreview: 1 rain, 2 wind, 3 both, Space views, T tilt, M moving prop, P pause, C capture, Esc exit");
    }
    private void setView() {
        switch(view) {
            case 0 -> {camera.position.set(0,3,2.9f);camera.lookAt(0,3,-5);}
            case 1 -> {camera.position.set(0,3,-4);camera.lookAt(0,4,5);}
            case 2 -> {camera.position.set(11,5,0);camera.lookAt(0,3,2);}
            case 3 -> {camera.position.set(-12,5,-6);camera.lookAt(0,3,1);}
            default -> {camera.position.set(0,13,-12);camera.lookAt(0,2,1);}
        }
        camera.up.set(0,1,0);camera.update();
    }
    @Override public void render() {
        if(Gdx.input.isKeyJustPressed(Input.Keys.NUM_1))mode=1;
        if(Gdx.input.isKeyJustPressed(Input.Keys.NUM_2))mode=2;
        if(Gdx.input.isKeyJustPressed(Input.Keys.NUM_3))mode=3;
        if(Gdx.input.isKeyJustPressed(Input.Keys.SPACE)){view=(view+1)%5;setView();}
        if(Gdx.input.isKeyJustPressed(Input.Keys.T))tilt=!tilt;
        if(Gdx.input.isKeyJustPressed(Input.Keys.M))moving=!moving;
        if(Gdx.input.isKeyJustPressed(Input.Keys.P))paused=!paused;
        if(Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE))Gdx.app.exit();
        if(scripted) {
            int stage=frames/120;
            mode=stage==0?0:stage==1?1:stage==2?2:3;
            view=stage<3?0:(stage-3)%5;
            tilt=stage>=8;
            setView();
            if(stage>=13){Gdx.app.exit();return;}
        }
        float dt=scripted?1/30f:Math.min(.05f,Gdx.graphics.getDeltaTime());
        if(!paused)scene.time+=dt;
        scene.rain=mode==0||mode==2?0:1;scene.wind=mode==0||mode==1?0:1;
        // Keep rain-only free of the storm's fallback wind.
        scene.storm=mode<=1?.65f:.8f;
        scene.boatTilt=tilt?MathUtils.sin(scene.time*.7f)*.38f:0;
        obstacle.transform.setToTranslation(-7+(moving?MathUtils.sin(scene.time*.5f)*3:0),3.5f,0).rotate(0,0,1,moving?MathUtils.sin(scene.time*.7f)*25:0);
        long started=System.nanoTime();renderer.render(camera,scene,dt);renderNanos+=System.nanoTime()-started;
        if(scripted && mode>0 && frames%20==0)verifySubmittedRibbons();
        text.begin();font.draw(text,"1 rain / 2 wind / 3 both   Space view="+view+"   T tilt="+tilt+"   M prop="+moving+"   P pause="+paused+"   C capture",15,Gdx.graphics.getHeight()-15);text.end();
        frames++;
        if(frames%120==0){System.out.println("render average ms="+renderNanos/120_000_000.0+" mode="+mode+" view="+view+" tilt="+tilt+" checkedRibbons="+checkedRibbons);renderNanos=0;}
        if(Gdx.input.isKeyJustPressed(Input.Keys.C)||(scripted&&(frames%120==60||frames%120==90||frames%120==119))) {
            Pixmap image=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
            Path out=Path.of("build","weather-preview","mode-"+mode+"-view-"+view+"-tilt-"+tilt+"-"+frames+".png");
            PixmapIO.writePNG(Gdx.files.absolute(out.toAbsolutePath().toString()),image,-1,true);image.dispose();System.out.println("Captured "+out);
        }
    }
    private void verifySubmittedRibbons() {
        try {
            Mesh mesh=(Mesh)meshField.get(renderer);
            float[] v=(float[])verticesField.get(renderer);
            WeatherSurfaces.Index index=(WeatherSurfaces.Index)indexField.get(renderer);
            Vector3 a=new Vector3(),b=new Vector3(),sky=new Vector3();
            for(int offset=0;offset<mesh.getNumVertices()*7;offset+=42) {
                a.set((v[offset]+v[offset+7])*.5f,(v[offset+1]+v[offset+8])*.5f,(v[offset+2]+v[offset+9])*.5f);
                b.set((v[offset+14]+v[offset+35])*.5f,(v[offset+15]+v[offset+36])*.5f,(v[offset+16]+v[offset+37])*.5f);
                float radius=mode==1?.025f:.09f;
                if(index.hit(a,b,radius,null)>=0)throw new AssertionError("submitted ribbon intersects physical surface, mode="+mode+" frame="+frames);
                if(mode==1) {
                    sky.set(a).mulAdd(new Vector3(.58f,1,-.12f),35-a.y);
                    if(index.hit(sky,a,.025f,null)>=0)throw new AssertionError("rain reappeared downstream of a physical surface");
                }
                checkedRibbons++;
            }
        } catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    @Override public void resize(int width,int height){if(renderer!=null){renderer.resize(width,height);camera.viewportWidth=width;camera.viewportHeight=height;camera.update();}}
    @Override public void dispose(){renderer.dispose();prop.dispose();font.dispose();text.dispose();}
    public static void main(String[] args) {
        scripted=args.length>0&&args[0].equals("--scripted");
        Lwjgl3ApplicationConfiguration config=new Lwjgl3ApplicationConfiguration();
        config.setTitle("Fifth Tide - weather geometry preview");config.setWindowedMode(960,540);config.disableAudio(true);config.setForegroundFPS(60);
        new Lwjgl3Application(new WeatherPreview(),config);
    }
}
