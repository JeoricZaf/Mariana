package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import java.nio.ByteBuffer;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL43.*;

/** Exercises the actual ocean fragment shader in a hidden GL window. */
public final class OceanHullMaskGpuChecks extends ApplicationAdapter {
    private void sample(ShaderProgram shader, Mesh mesh, Matrix4 boat, Vector3 local, int hull, boolean hidden) {
        Vector3 world=new Vector3(local).mul(boat);
        glClearColor(1,0,1,1);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        shader.bind();shader.setUniformMatrix("u_hullTransform",boat);
        int inverse=shader.getUniformLocation("u_inverseHullTransform");
        if(inverse>=0)shader.setUniformMatrix(inverse,new Matrix4(boat).inv());
        shader.setUniformf("test_world",world);shader.setUniformi("u_hull",hull);
        mesh.render(shader,GL_TRIANGLES);glFinish();
        ByteBuffer pixel=BufferUtils.createByteBuffer(4);glReadPixels(16,16,1,1,GL_RGBA,GL_UNSIGNED_BYTE,pixel);
        boolean clear=(pixel.get(0)&255)>250&&(pixel.get(1)&255)<5&&(pixel.get(2)&255)>250;
        if(clear!=hidden)throw new AssertionError("ocean visibility wrong local="+local+" hull="+hull+" expectedHidden="+hidden+" pixel="+(pixel.get(0)&255)+","+(pixel.get(1)&255)+","+(pixel.get(2)&255));
    }
    @Override public void create() {
        String vertex="#version 430\nin vec3 a_position; uniform vec3 test_world; out vec3 v_world; out vec2 v_lag; out float v_foam; out vec3 v_surfaceNormal; out vec3 v_shoreN; out vec4 v_shoreData; out vec3 v_shoreExtra; void main(){v_surfaceNormal=vec3(0,1,0);v_world=test_world;v_lag=test_world.xz;v_foam=0.0;v_shoreN=vec3(0,1,0);v_shoreData=vec4(0,0,0,500);v_shoreExtra=vec3(0,0,-500);gl_Position=vec4(a_position,1.0);}";
        String fragment=Gdx.files.internal("shaders/ocean.frag").readString()
            .replace("#include balance-waves.glsl",Gdx.files.internal("shaders/balance-waves.glsl").readString()).replace("#include coast.glsl",Gdx.files.internal("shaders/coast.glsl").readString())
            .replace("#include surf.glsl",Gdx.files.internal("shaders/surf.glsl").readString())
            .replace("#include atmosphere.glsl",Gdx.files.internal("shaders/atmosphere.glsl").readString());
        // Retain the production fragment path, but turn any surviving fragment green.
        fragment=fragment.replace("void main() {","void oceanMain() {")+"\nvoid main(){oceanMain();fragColor=vec4(0,1,0,1);}\n";
        ShaderProgram.pedantic=false;ShaderProgram shader=new ShaderProgram(vertex,fragment);
        if(!shader.isCompiled())throw new AssertionError(shader.getLog());
        Mesh mesh=new Mesh(true,3,0,new VertexAttribute(VertexAttributes.Usage.Position,3,"a_position"));
        mesh.setVertices(new float[]{-1,-1,0,3,-1,0,-1,3,0});
        shader.bind();shader.setUniformi("u_derivatives",0);shader.setUniformi("u_caustics",0);
        shader.setUniformi("u_sceneColor",1);shader.setUniformi("u_sceneDepth",1);shader.setUniformi("u_foamPattern",1);
        shader.setUniformi("u_wake",1);shader.setUniformi("u_shoreField",1);shader.setUniformi("u_terrainTex",1);shader.setUniformi("u_shoreSim",1);
        shader.setUniformf("u_shoreEnabled",0f);shader.setUniformf("u_shoreSimEnabled",0f);shader.setUniformf("u_effectsTier",2f);
        shader.setUniformf("u_cameraPosition",0,5,0);shader.setUniformf("u_sunDirection",0,1,0);
        shader.setUniformf("u_resolution",32,32);shader.setUniformMatrix("u_projectionView",new Matrix4());shader.setUniformMatrix("u_invProjectionView",new Matrix4());
        int array=glGenTextures();glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D_ARRAY,array);glTexImage3D(GL_TEXTURE_2D_ARRAY,0,GL_RGBA8,1,1,4,0,GL_RGBA,GL_UNSIGNED_BYTE,(ByteBuffer)null);
        int tex=glGenTextures();glActiveTexture(GL_TEXTURE1);glBindTexture(GL_TEXTURE_2D,tex);glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,1,1,0,GL_RGBA,GL_UNSIGNED_BYTE,(ByteBuffer)null);
        glViewport(0,0,32,32);glDisable(GL_DEPTH_TEST);glDisable(GL_BLEND);
        Matrix4 identity=new Matrix4();
        sample(shader,mesh,identity,new Vector3(0,.8f,0),0,true);
        sample(shader,mesh,identity,new Vector3(1.3f,.8f,0),0,false);
        sample(shader,mesh,identity,new Vector3(0,.8f,0),1,false);
        sample(shader,mesh,identity,new Vector3(0,.6f,0),0,false);
        sample(shader,mesh,identity,new Vector3(0,1,7),0,false);
        // Probe near the actual hull triangles, not only the center of the boat.
        var files=new com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files();
        var model=new com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader(new com.badlogic.gdx.utils.JsonReader()).loadModelData(files.classpath(BoatAsset.PATH));
        var hullMesh=model.meshes.get(80);
        var ray=new com.badlogic.gdx.math.collision.Ray();Vector3 hit=new Vector3();
        for(float y:new float[]{.70f,1.0f})for(float z=-5;z<=5;z+=.5f) {
            ray.set(0,y,-z,1,0,0);
            if(!com.badlogic.gdx.math.Intersector.intersectRayTriangles(ray,hullMesh.vertices,hullMesh.parts[0].indices,8,hit))
                throw new AssertionError("missing hull section y="+y+" z="+z);
            sample(shader,mesh,identity,new Vector3(hit.x-.06f,y,z),0,true);
            sample(shader,mesh,identity,new Vector3(hit.x+.02f,y,z),0,false);
        }
        Matrix4 tilted=new Matrix4().setToTranslation(4,-.53f,-3).rotate(Vector3.Y,31).rotate(Vector3.Z,18).rotate(Vector3.X,-9);
        sample(shader,mesh,tilted,new Vector3(.2f,1,2),0,true);
        sample(shader,mesh,tilted,new Vector3(1.4f,1,2),0,false);
        System.out.println("PASS production ocean shader: interior hidden, outside/flood visible, transformed hull");
        glDeleteTextures(array);glDeleteTextures(tex);mesh.dispose();shader.dispose();Gdx.app.exit();
    }
    public static void main(String[] args) {
        var c=new Lwjgl3ApplicationConfiguration();c.setWindowedMode(32,32);c.setInitialVisible(false);c.disableAudio(true);c.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new OceanHullMaskGpuChecks(),c);
    }
}
