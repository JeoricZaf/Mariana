package com.fifthtide.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import java.nio.file.Path;
import java.util.ArrayList;

/** Save-free GPU proof of authored tool clips and production camera framing. */
public final class ViewmodelRenderChecks extends ApplicationAdapter {
    private final String[] poses={"rod-idle","rod-charge","rod-cast","rod-reel","bucket-idle","bucket-bail",
            "hammer-idle","hammer-work","spear-idle","spear-thrust"};
    private final RealisticAssets assets=new RealisticAssets();
    private final ArrayList<Model> models=new ArrayList<>();
    private final ModelInstance[] tools=new ModelInstance[4];
    private Viewmodel viewmodel;
    private ModelBatch batch;
    private PerspectiveCamera camera;
    private Environment light;
    private int frame;
    private float closestImpact=Float.POSITIVE_INFINITY;
    private final Path output=Path.of(System.getProperty("assets.output","build/verification/2026-11-02-viewmodels/studio"));
    private ModelInstance load(String name) {Model m=assets.load(name);models.add(m);return new ModelInstance(m);}
    @Override public void create() {
        camera=new PerspectiveCamera(75,Gdx.graphics.getWidth(),Gdx.graphics.getHeight());camera.near=.08f;camera.far=20;
        float pitch=Float.parseFloat(System.getProperty("assets.pitch","0"));
        camera.direction.set(0,com.badlogic.gdx.math.MathUtils.sinDeg(pitch),-com.badlogic.gdx.math.MathUtils.cosDeg(pitch));camera.update();
        light=new Environment();light.set(ColorAttribute.createAmbientLight(.6f,.6f,.6f,1));
        light.add(new DirectionalLight().set(1f,.93f,.83f,-.6f,-.8f,-.4f));
        batch=new ModelBatch(new DefaultShaderProvider(RealisticAssets.shaderConfig()));
        viewmodel=new Viewmodel(load("tool-motion"));
        tools[0]=load("rod-0");tools[1]=load("bucket");tools[2]=load("hammer");tools[3]=load("spear");
        System.out.println("Viewmodel GPU="+Gdx.gl.glGetString(GL20.GL_RENDERER));
    }
    @Override public void render() {
        int p=frame/120,local=frame%120;
        String name=poses[p];int tool=name.startsWith("rod")?0:name.startsWith("bucket")?1:name.startsWith("hammer")?2:3;
        SceneState s=new SceneState();s.equippedTool=new String[]{"ROD","BUCKET","HAMMER","SPEAR"}[tool];
        s.time=frame/60f;
        if(name.endsWith("charge")){s.charging=true;s.castCharge=Math.min(1,local/90f);}
        if(name.endsWith("cast"))s.castKick=local>=55?Math.max(0,1-(local-55)/24f):0;
        s.reeling=name.endsWith("reel");s.bailing=name.endsWith("bail");s.workAmount=name.endsWith("work")?1:0;
        if(name.equals("hammer-work")){s.toolTarget=true;s.toolTargetX=.1f;s.toolTargetY=-.55f;s.toolTargetZ=-.8f;}
        if(name.endsWith("thrust"))s.spearKick=local>=55?Math.max(0,1-(local-55)/24f):0;
        viewmodel.update(camera,s,1/60f,(local/60f/1.25f)%1,new Matrix4());
        int shown=switch(viewmodel.tool()){case "BUCKET"->1;case "HAMMER"->2;case "SPEAR"->3;default->0;};
        ModelInstance item=tools[shown];viewmodel.place(item);
        if(name.equals("hammer-work")) {
            Vector3 impact=new Vector3().mul(item.getNode("impact").globalTransform).mul(item.transform);
            closestImpact=Math.min(closestImpact,impact.dst(.1f,-.55f,-.8f));
        }
        Gdx.gl.glClearColor(.17f,.21f,.24f,1);Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT|GL20.GL_DEPTH_BUFFER_BIT);
        batch.begin(camera);batch.render(item,light);batch.end();
        if(Gdx.gl.glGetError()!=GL20.GL_NO_ERROR)throw new AssertionError("GPU error "+name);
        if(local==59||local==74||local==89||local==119) {
            Pixmap image=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
            PixmapIO.writePNG(Gdx.files.absolute(output.resolve(name+"-"+local+".png").toAbsolutePath().toString()),image,-1,true);image.dispose();
        }
        if(++frame==poses.length*120){
            if(closestImpact>.002f)throw new AssertionError("Hammer missed repair target: "+closestImpact);
            System.out.println("PASS 1200 tool animation frames; repair contact="+closestImpact+" m");Gdx.app.exit();
        }
    }
    @Override public void dispose(){batch.dispose();for(Model m:models)m.dispose();assets.dispose();}
    public static void main(String[] args) {
        var config=new Lwjgl3ApplicationConfiguration();config.setTitle("Fifth Tide viewmodel checks");
        config.setWindowedMode(Integer.getInteger("assets.width",1280),720);config.setInitialVisible(false);config.disableAudio(true);config.useVsync(false);config.setForegroundFPS(0);
        new Lwjgl3Application(new ViewmodelRenderChecks(),config);
    }
}
