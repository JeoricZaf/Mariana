package com.fifthtide.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import com.fifthtide.model.VillageLayout;
import static org.lwjgl.opengl.GL43.*;

/** Tidewater's crest transects, ballistic overhanging curtains and impact spray, plus swash on the beach. */
final class WaterBreakers implements Disposable {
    private final WaterCoast coast;
    private final int compute,stations=glGenBuffers(),crests=glGenBuffers(),vao=glGenVertexArrays(),count;
    private final ShaderProgram draw,swash;
    private final Mesh beach=beachMesh(),dressing=landDressingMesh();
    WaterBreakers(WaterCoast coast) {
        this.coast=coast;count=coast.stations.length/4;
        String shore=Gdx.files.internal("shaders/coast.glsl").readString();
        String source=Gdx.files.internal("shaders/breakers.comp").readString().replace("#include coast.glsl",shore);
        compute=SpectralOcean.computeSource(source);
        draw=new ShaderProgram(Gdx.files.internal("shaders/breakers.vert").readString(),Gdx.files.internal("shaders/breakers.frag").readString().replace("#include atmosphere.glsl",Gdx.files.internal("shaders/atmosphere.glsl").readString()));
        if(!draw.isCompiled())throw new IllegalStateException(draw.getLog());
        swash=new ShaderProgram(Gdx.files.internal("shaders/swash.vert").readString().replace("#include coast.glsl",shore),Gdx.files.internal("shaders/swash.frag").readString().replace("#include coast.glsl",shore).replace("#include surf.glsl",Gdx.files.internal("shaders/surf.glsl").readString()));
        if(!swash.isCompiled())throw new IllegalStateException(swash.getLog());
        glBindBuffer(GL_SHADER_STORAGE_BUFFER,stations);glBufferData(GL_SHADER_STORAGE_BUFFER,coast.stations,GL_STATIC_DRAW);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER,crests);glBufferData(GL_SHADER_STORAGE_BUFFER,count*6L*16,GL_DYNAMIC_COPY);glBindBuffer(GL_SHADER_STORAGE_BUFFER,0);
    }
    void draw(PerspectiveCamera camera,SceneState scene,Vector3 sun,float roughness,float storm,SpectralOcean ocean,OceanMaterial material,boolean spray) {
        int old=glGetInteger(GL_CURRENT_PROGRAM),oldVao=glGetInteger(GL_VERTEX_ARRAY_BINDING);
        int foamTexture=material.foamTexture();
        drawSwash(camera,scene,sun,roughness,storm,foamTexture,ocean,material);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER,0,stations);glBindBufferBase(GL_SHADER_STORAGE_BUFFER,1,crests);
        glUseProgram(compute);glUniform1i(glGetUniformLocation(compute,"u_count"),count);
        glUniform1f(glGetUniformLocation(compute,"u_time"),scene.time);glUniform1f(glGetUniformLocation(compute,"u_roughness"),roughness);
        glActiveTexture(GL_TEXTURE0+11);glBindTexture(GL_TEXTURE_2D,coast.texture);glUniform1i(glGetUniformLocation(compute,"u_coast"),11);
        glActiveTexture(GL_TEXTURE0+4);glBindTexture(GL_TEXTURE_2D_ARRAY,ocean.displacement);glUniform1i(glGetUniformLocation(compute,"u_displacement"),4);
        glDispatchCompute((count+63)/64,1,1);glMemoryBarrier(GL_SHADER_STORAGE_BARRIER_BIT);
        draw.bind();draw.setUniformMatrix("u_projectionView",camera.combined);draw.setUniformf("u_cameraPosition",camera.position);draw.setUniformf("u_sunDirection",sun);
        draw.setUniformf("u_time",scene.time);draw.setUniformf("u_storm",storm);
        draw.setUniformf("u_dayProgress",scene.dayProgress);draw.setUniformf("u_heat",scene.heat);draw.setUniformf("u_fogAmount",scene.fogAmount);draw.setUniformf("u_lightning",scene.lightning);
        glActiveTexture(GL_TEXTURE0+8);glBindTexture(GL_TEXTURE_2D,foamTexture);draw.setUniformi("u_pattern",8);
        glBindVertexArray(vao);glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);glDisable(GL_CULL_FACE);glEnable(GL_DEPTH_TEST);glDepthMask(false);
        // Neighbouring stations must describe the same wave; the shader also rejects disconnected edges.
        draw.setUniformi("u_spray",0);glDrawArrays(GL_TRIANGLES,0,(count-1)*2*19*6);
        if(spray){glEnable(GL_PROGRAM_POINT_SIZE);draw.setUniformi("u_spray",1);glDrawArrays(GL_POINTS,0,count*24);glDisable(GL_PROGRAM_POINT_SIZE);}
        glDisable(GL_BLEND);glDepthMask(true);glBindVertexArray(oldVao);glActiveTexture(GL_TEXTURE0);glUseProgram(old);
    }
    private void drawSwash(PerspectiveCamera camera,SceneState scene,Vector3 sun,float roughness,float storm,int foamTexture,SpectralOcean ocean,OceanMaterial material) {
        material.capture(swash);
        swash.setUniformMatrix("u_projectionView",camera.combined);swash.setUniformf("u_cameraPosition",camera.position);swash.setUniformf("u_sunDirection",sun);
        swash.setUniformf("u_time",scene.time);swash.setUniformf("u_storm",storm);swash.setUniformf("u_roughness",roughness);swash.setUniformf("u_dayProgress",scene.dayProgress);
        glActiveTexture(GL_TEXTURE0+8);glBindTexture(GL_TEXTURE_2D,foamTexture);swash.setUniformi("u_foamPattern",8);
        glActiveTexture(GL_TEXTURE0+4);glBindTexture(GL_TEXTURE_2D_ARRAY,ocean.displacement);swash.setUniformi("u_displacement",4);
        glActiveTexture(GL_TEXTURE0+11);glBindTexture(GL_TEXTURE_2D,coast.texture);swash.setUniformi("u_coast",11);glActiveTexture(GL_TEXTURE0);
        glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);glDisable(GL_CULL_FACE);glEnable(GL_DEPTH_TEST);glDepthMask(false);
        // Bias the coplanar land decals in depth; the stencil keeps it off samples the sea won.
        glEnable(GL_POLYGON_OFFSET_FILL);glPolygonOffset(-.25f,-1);
        glEnable(GL_STENCIL_TEST);glStencilFunc(GL_EQUAL,0,255);glStencilOp(GL_KEEP,GL_KEEP,GL_KEEP);
        beach.render(swash,GL_TRIANGLES);
        dressing.render(swash,GL_TRIANGLES);
        glDisable(GL_STENCIL_TEST);glDisable(GL_POLYGON_OFFSET_FILL);
        glDisable(GL_BLEND);glDepthMask(true);
    }
    /** Follows make_village.py's terrain strips from the submerged shelf across the beach lip. */
    private static Mesh beachMesh() {
        float[] across={8.5f,7,6,5.3f,4.6f,4.1f,3.6f,2.6f,1.5f,.75f,0,-1.1f,-3.2f,-7};
        var along=new java.util.TreeSet<Float>();along.add(-82f);along.add(82f);
        for(int z=-80;z<=80;z+=2)along.add((float)z);
        for(var p:VillageLayout.SHORE)along.add(p.z());
        Float[] zs=along.toArray(Float[]::new);
        int rows=zs.length,w=across.length,v=0,t=0;
        float[] vertices=new float[rows*w*6];short[] indices=new short[(rows-1)*(w-1)*6];
        for(int r=0;r<rows;r++) {
            float z=zs[r],shore=VillageLayout.shoreX(z);
            for(float d:across) {
                float x=shore+d;
                if(d==-1.1f||d==-3.2f||d==-7f)x+=.28f*(float)Math.sin(z*.31f+d);
                vertices[v++]=x;vertices[v++]=VillageLayout.foreshoreHeight(x-shore,z);vertices[v++]=z;
                vertices[v++]=shore+VillageLayout.FORESHORE_WIDTH+.6f;vertices[v++]=z;vertices[v++]=x-shore;
            }
        }
        for(int r=0;r<rows-1;r++)for(int c=0;c<w-1;c++) {
            short a=(short)(r*w+c),b=(short)(a+1),e=(short)(a+w),f=(short)(e+1);
            indices[t++]=a;indices[t++]=e;indices[t++]=b;indices[t++]=b;indices[t++]=e;indices[t++]=f;
        }
        Mesh mesh=new Mesh(true,rows*w,indices.length,new VertexAttribute(VertexAttributes.Usage.Position,3,"a_position"),new VertexAttribute(VertexAttributes.Usage.Generic,2,"a_shore"),new VertexAttribute(VertexAttributes.Usage.Generic,1,"a_dist"));
        mesh.setVertices(vertices);mesh.setIndices(indices);
        return mesh;
    }
    /**
     * Only the flat path/aprons from make_village.py, never concrete steps or post footings.
     * Swash is depth-tested: a flat surface added above the sand within its reach (foreshore d>-.5)
     * hides the foam unless it is also listed here at its real height. Upright props stay out so they occlude foam.
     * ShoreFoamGpuChecks verifies only the quads listed here; it cannot detect a new surface that is missing.
     */
    static Mesh landDressingMesh() {
        float[] vertices=new float[72*4*6];short[] indices=new short[72*6];
        for(int strip=0;strip<72;strip++) {
            for(int corner=0;corner<4;corner++) {
                boolean far=corner==1||corner==2,right=corner>=2;
                float x,z,lift;
                if(strip<70) {
                    z=-36+strip+(far?.985f:.012f);
                    x=-4.05f+.42f*(float)Math.sin(z*.21)+(right?.5f:-.5f)*(1.75f+.13f*(float)Math.cos(z*.16));
                    lift=.015f;
                } else {
                    boolean landing=strip==70;
                    z=(landing?11:-1)+(far?.5f:-.5f)*(landing?2.6f:2.35f);
                    x=(landing?-1.95f:-2.55f)+(right?.5f:-.5f)*(landing?3.05f:1.55f);
                    lift=.021f;
                }
                float shore=VillageLayout.shoreX(z);int v=(strip*4+corner)*6;
                vertices[v]=x;vertices[v+1]=VillageLayout.ground(x,z)+lift;vertices[v+2]=z;
                vertices[v+3]=shore+VillageLayout.FORESHORE_WIDTH+.6f;vertices[v+4]=z;vertices[v+5]=x-shore;
            }
            int t=strip*6;short a=(short)(strip*4);
            indices[t]=a;indices[t+1]=(short)(a+1);indices[t+2]=(short)(a+2);
            indices[t+3]=a;indices[t+4]=(short)(a+2);indices[t+5]=(short)(a+3);
        }
        // The opaque dressing rejects the sand carrier beneath it; depth still hides both behind props.
        Mesh mesh=new Mesh(true,vertices.length/6,indices.length,new VertexAttribute(VertexAttributes.Usage.Position,3,"a_position"),new VertexAttribute(VertexAttributes.Usage.Generic,2,"a_shore"),new VertexAttribute(VertexAttributes.Usage.Generic,1,"a_dist"));
        mesh.setVertices(vertices);mesh.setIndices(indices);
        return mesh;
    }
    @Override public void dispose(){glDeleteProgram(compute);draw.dispose();swash.dispose();beach.dispose();dressing.dispose();glDeleteBuffers(stations);glDeleteBuffers(crests);glDeleteVertexArrays(vao);}
}
