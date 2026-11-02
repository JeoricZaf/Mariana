package com.fifthtide.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL43.*;

/** Actual fluid FBO/composite occlusion and resize checks, including multisampled scene resolve. */
public final class FluidGpuChecks extends ApplicationAdapter {
    private ScreenSpaceFluid fluid;
    private OceanMaterial material;
    private ShaderProgram wallShader;
    private Mesh wall;
    private int frame;
    private String previousDebug;
    @Override public void create() {
        previousDebug=System.getProperty("hull.fluidDebug");System.setProperty("hull.fluidDebug","1");
        fluid=new ScreenSpaceFluid();material=new OceanMaterial();
        wallShader=new ShaderProgram("#version 130\nattribute vec3 a_position;uniform mat4 u_projectionView;void main(){gl_Position=u_projectionView*vec4(a_position,1);}",
            "#version 130\nvoid main(){gl_FragColor=vec4(.24,.32,.4,1);}");
        if(!wallShader.isCompiled())throw new AssertionError(wallShader.getLog());
        wall=new Mesh(true,4,6,VertexAttribute.Position());
        wall.setVertices(new float[]{-2,-2,-2,2,-2,-2,2,2,-2,-2,2,-2});wall.setIndices(new short[]{0,1,2,2,3,0});
    }
    @Override public void render() {
        int w=Gdx.graphics.getBackBufferWidth(),h=Gdx.graphics.getBackBufferHeight();
        PerspectiveCamera camera=new PerspectiveCamera(60,w,h);camera.near=.08f;camera.far=20;camera.update();
        glViewport(0,0,w,h);glDisable(GL_BLEND);glEnable(GL_DEPTH_TEST);glDepthMask(true);glDisable(GL_CULL_FACE);
        glClearColor(.1f,.1f,.1f,1);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        wallShader.bind();wallShader.setUniformMatrix("u_projectionView",camera.combined);wall.render(wallShader,GL_TRIANGLES);
        Vector3 front=new Vector3(-.35f,0,-1.5f),behind=new Vector3(.35f,0,-2.5f);
        Vector3 frontPixel=new Vector3(front);camera.project(frontPixel);
        Vector3 behindPixel=new Vector3(behind);camera.project(behindPixel);
        int fx=(int)frontPixel.x,fy=(int)frontPixel.y,bx=(int)behindPixel.x,by=(int)behindPixel.y;
        int original=color(bx,by);
        fluid.clear();fluid.particle(front,.15f,1);fluid.particle(behind,.15f,1);
        SceneState state=new SceneState();state.dayProgress=.5f;
        fluid.draw(camera,state,new Vector3(0,1,0),material);glFinish();
        if(color(bx,by)!=original)throw new AssertionError("Fluid appeared through the opaque wall");
        if(color(fx,fy)==original)throw new AssertionError("Unoccluded reconstructed surface did not render");
        var depth=BufferUtils.createFloatBuffer(1);glReadPixels(fx,fy,1,1,GL_DEPTH_COMPONENT,GL_FLOAT,depth);
        if(!(depth.get(0)<frontPixel.z))throw new AssertionError("Sphere front did not write nearer surface depth");
        if(glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING)!=0||glGetInteger(GL_READ_FRAMEBUFFER_BINDING)!=0)
            throw new AssertionError("Fluid pass did not restore the caller's framebuffer");
        if(glGetError()!=GL_NO_ERROR)throw new AssertionError("Fluid GPU error");
        System.out.println("Fluid front visible / solid occlusion retained / sphere depth / framebuffer restored at "+w+"x"+h);
        if(frame++==0)Gdx.graphics.setWindowedMode(800,450);else Gdx.app.exit();
    }
    private static int color(int x,int y) {
        var pixel=BufferUtils.createByteBuffer(4);glReadPixels(x,y,1,1,GL_RGBA,GL_UNSIGNED_BYTE,pixel);return pixel.getInt(0);
    }
    @Override public void dispose() {
        if(fluid!=null)fluid.dispose();if(material!=null)material.dispose();if(wall!=null)wall.dispose();if(wallShader!=null)wallShader.dispose();
        if(previousDebug==null)System.clearProperty("hull.fluidDebug");else System.setProperty("hull.fluidDebug",previousDebug);
    }
    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fluid GPU verification");
        c.setWindowedMode(640,360);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);
        c.setBackBufferConfig(8,8,8,8,24,8,Integer.getInteger("fluid.samples",4));
        new Lwjgl3Application(new FluidGpuChecks(),c);
    }
}
