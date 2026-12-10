package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g3d.*;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.RenderContext;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;
import java.nio.ByteBuffer;
import static org.lwjgl.opengl.GL43.*;

/** Occluder over a plane: each shadow tier darkens the plane under it; Off is byte-identical to no shadow code. */
public final class SunShadowGpuChecks extends ApplicationAdapter {
    private static final int W=320,H=240;
    private static Throwable failure;
    private final SunShadow shadow=new SunShadow();
    private boolean shadowsBound;
    private ModelBatch batch;
    private com.badlogic.gdx.graphics.glutils.FrameBuffer target;
    private Model floor,box;
    private ModelInstance floorInstance,boxInstance;
    private Mesh skinnedMesh;
    private Renderable skinnedCaster;
    private Texture diffuse,surface,normal;
    private final Environment environment=new Environment();
    private PerspectiveCamera camera;
    private final Vector3 light=new Vector3(1,1,0).nor();
    private static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
    private static Texture pixel(float r,float g,float b){var p=new Pixmap(1,1,Pixmap.Format.RGBA8888);p.setColor(r,g,b,1);p.fill();var t=new Texture(p);p.dispose();return t;}

    @Override public void create(){
        try {
            diffuse=pixel(.8f,.8f,.8f);surface=pixel(.8f,0,1);normal=pixel(.5f,.5f,1);
            var material=new Material("real-shadow-test",TextureAttribute.createDiffuse(diffuse),TextureAttribute.createSpecular(surface),TextureAttribute.createNormal(normal));
            long attributes=VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal|VertexAttributes.Usage.TextureCoordinates;
            var builder=new ModelBuilder();
            floor=builder.createBox(10,.1f,10,material,attributes);box=builder.createBox(1,1,1,material,attributes);
            floorInstance=new ModelInstance(floor);floorInstance.transform.setToTranslation(0,-.05f,0);
            boxInstance=new ModelInstance(box);boxInstance.transform.setToTranslation(0,1,0);
            // A one-influence quad uses the last slot of the 36-bone palette.
            skinnedMesh=new Mesh(true,4,6,VertexAttribute.Position(),VertexAttribute.BoneWeight(0));
            skinnedMesh.setVertices(new float[]{
                -.5f,0,-.5f,35,1, .5f,0,-.5f,35,1,
                 .5f,0, .5f,35,1,-.5f,0, .5f,35,1
            });
            skinnedMesh.setIndices(new short[]{0,1,2,2,3,0});
            skinnedCaster=new Renderable();
            skinnedCaster.material=material;
            skinnedCaster.meshPart.set("skinned caster",skinnedMesh,0,6,GL_TRIANGLES);
            skinnedCaster.worldTransform.setToTranslation(2,0,0);
            skinnedCaster.bones=new Matrix4[36];
            for(int i=0;i<36;i++)skinnedCaster.bones[i]=new Matrix4();
            skinnedCaster.bones[35].setToTranslation(-2,1,0);
            environment.set(new ColorAttribute(ColorAttribute.AmbientLight,.3f,.3f,.3f,1));
            environment.add(new DirectionalLight().set(1,1,1,-light.x,-light.y,-light.z));
            batch=new ModelBatch(new DefaultShaderProvider(){
                @Override protected Shader createShader(Renderable r){
                    return new RealisticAssets.AssetShader(r,config){
                        @Override public void begin(Camera c,RenderContext context){super.begin(c,context);if(shadowsBound)shadow.bindAsset(program,true);}
                    };
                }
            });
            target=new com.badlogic.gdx.graphics.glutils.FrameBuffer(Pixmap.Format.RGBA8888,W,H,true);
            camera=new PerspectiveCamera(60,W,H);camera.near=.1f;camera.far=50;camera.position.set(0,9,4);camera.lookAt(0,0,0);camera.update();
        } catch(Throwable e){failure=e;Gdx.app.exit();}
    }

    private byte[] frame(int tier){return frame(tier, false);}
    private byte[] frame(int tier, boolean skinned){
        target.begin();
        try { return frameInto(tier,skinned); } finally { target.end(); }
    }
    private byte[] frameInto(int tier, boolean skinned){
        shadowsBound=tier>=0;
        if(tier>=0){
            shadow.configure(tier);
            if(shadow.begin(light,new Vector3(),6,false)){
                var pool=new Pool<Renderable>(){@Override protected Renderable newObject(){return new Renderable();}};
                var casters=new Array<Renderable>();floorInstance.getRenderables(casters,pool);
                if(skinned)casters.add(skinnedCaster);else boxInstance.getRenderables(casters,pool);
                int fbo=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);int[] vp=new int[4];glGetIntegerv(GL_VIEWPORT,vp);
                shadow.draw(casters);
                int[] after=new int[4];glGetIntegerv(GL_VIEWPORT,after);
                check(glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING)==fbo&&java.util.Arrays.equals(vp,after),"Shadow pass restores framebuffer and viewport");
                check(glGetBoolean(GL_DEPTH_WRITEMASK)&&glGetInteger(GL_ACTIVE_TEXTURE)==GL_TEXTURE0,"Shadow pass restores depth mask and active unit");
            }
        }
        glViewport(0,0,W,H);glClearColor(.1f,.2f,.3f,1);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        batch.begin(camera);batch.render(floorInstance,environment);batch.render(boxInstance,environment);batch.end();
        check(glGetError()==GL_NO_ERROR,"GL error at tier "+tier);
        ByteBuffer pixels=org.lwjgl.BufferUtils.createByteBuffer(W*H*4);
        glReadPixels(0,0,W,H,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
        byte[] out=new byte[W*H*4];pixels.get(out);return out;
    }
    private int luma(byte[] image,float x,float y,float z){
        Vector3 p=new Vector3(x,y,z).prj(camera.combined);
        int i=((int)((p.y+1)*.5f*H)*W+(int)((p.x+1)*.5f*W))*4;
        return (image[i]&255)+(image[i+1]&255)+(image[i+2]&255);
    }

    @Override public void render(){
        if(failure!=null)return;
        try {
            byte[] baseline=frame(-1);
            byte[] off=frame(0);
            check(java.util.Arrays.equals(baseline,off),"Off must be byte-identical to rendering without shadows");
            // L=(1,1,0): the unit box at y 0.5..1.5 shades the floor from x=-2 to x=0.
            int litBase=luma(baseline,2.5f,0,0),shadedBase=luma(baseline,-1.2f,0,0);
            check(Math.abs(litBase-shadedBase)<6,"Baseline floor is evenly lit");
            for(int tier=1;tier<=3;tier++){
                byte[] image=frame(tier);
                int lit=luma(image,2.5f,0,0),shaded=luma(image,-1.2f,0,0);
                System.out.println("tier "+tier+": lit="+lit+" shaded="+shaded+" baseline="+litBase);
                check(shaded<lit-60,"Tier "+tier+" darkens the plane under the occluder");
                check(Math.abs(lit-litBase)<=3,"Tier "+tier+" leaves lit floor unchanged (no acne)");
                check(shaded>40,"Ambient survives in shadow");
            }
            byte[] skinned=frame(2,true);
            check(luma(skinned,-1.2f,0,0)<shadedBase-60,"Bone and world transforms place the skinned shadow");
            check(Math.abs(luma(skinned,2.5f,0,0)-litBase)<=3,"Skinned shadow stays clear of the lit floor");
            System.out.println("PASS sun shadow GPU: rigid and skinned casters, Off byte-identical, GL state restored");
        } catch(Throwable e){failure=e;}
        Gdx.app.exit();
    }
    @Override public void dispose(){shadow.dispose();if(target!=null)target.dispose();if(batch!=null)batch.dispose();if(floor!=null)floor.dispose();if(box!=null)box.dispose();
        if(skinnedMesh!=null)skinnedMesh.dispose();
        for(Texture t:new Texture[]{diffuse,surface,normal})if(t!=null)t.dispose();}
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();c.setTitle("Sun shadow GPU verification");c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,4,3);
        c.setWindowedMode(W,H);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);
        new Lwjgl3Application(new SunShadowGpuChecks(),c);
        if(failure!=null){failure.printStackTrace();System.exit(1);}
    }
}
