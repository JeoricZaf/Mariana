package com.fifthtide.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import static org.lwjgl.opengl.GL43.*;

/** Tidewater's crest transects, ballistic overhanging curtains and impact spray on the existing coasts. */
final class WaterBreakers implements Disposable {
    private final WaterCoast coast;
    private final int compute,stations=glGenBuffers(),crests=glGenBuffers(),vao=glGenVertexArrays(),count;
    private final ShaderProgram draw;
    WaterBreakers(WaterCoast coast) {
        this.coast=coast;count=coast.stations.length/4;
        String source=Gdx.files.internal("shaders/breakers.comp").readString().replace("#include coast.glsl",Gdx.files.internal("shaders/coast.glsl").readString());
        compute=SpectralOcean.computeSource(source);
        draw=new ShaderProgram(Gdx.files.internal("shaders/breakers.vert"),Gdx.files.internal("shaders/breakers.frag"));
        if(!draw.isCompiled())throw new IllegalStateException(draw.getLog());
        glBindBuffer(GL_SHADER_STORAGE_BUFFER,stations);glBufferData(GL_SHADER_STORAGE_BUFFER,coast.stations,GL_STATIC_DRAW);
        glBindBuffer(GL_SHADER_STORAGE_BUFFER,crests);glBufferData(GL_SHADER_STORAGE_BUFFER,count*6L*16,GL_DYNAMIC_COPY);glBindBuffer(GL_SHADER_STORAGE_BUFFER,0);
    }
    void draw(PerspectiveCamera camera,SceneState scene,Vector3 sun,float roughness,float storm,SpectralOcean ocean,int foamTexture,boolean spray) {
        int old=glGetInteger(GL_CURRENT_PROGRAM),oldVao=glGetInteger(GL_VERTEX_ARRAY_BINDING);
        glBindBufferBase(GL_SHADER_STORAGE_BUFFER,0,stations);glBindBufferBase(GL_SHADER_STORAGE_BUFFER,1,crests);
        glUseProgram(compute);glUniform1i(glGetUniformLocation(compute,"u_count"),count);
        glUniform1f(glGetUniformLocation(compute,"u_time"),scene.time);glUniform1f(glGetUniformLocation(compute,"u_roughness"),roughness);
        glActiveTexture(GL_TEXTURE0+11);glBindTexture(GL_TEXTURE_2D,coast.texture);glUniform1i(glGetUniformLocation(compute,"u_coast"),11);
        glActiveTexture(GL_TEXTURE0+4);glBindTexture(GL_TEXTURE_2D_ARRAY,ocean.displacement);glUniform1i(glGetUniformLocation(compute,"u_displacement"),4);
        glDispatchCompute((count+63)/64,1,1);glMemoryBarrier(GL_SHADER_STORAGE_BARRIER_BIT);
        draw.bind();draw.setUniformMatrix("u_projectionView",camera.combined);draw.setUniformf("u_cameraPosition",camera.position);draw.setUniformf("u_sunDirection",sun);
        draw.setUniformf("u_time",scene.time);draw.setUniformf("u_storm",storm);
        glActiveTexture(GL_TEXTURE0+8);glBindTexture(GL_TEXTURE_2D,foamTexture);draw.setUniformi("u_pattern",8);
        glBindVertexArray(vao);glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);glDisable(GL_CULL_FACE);glEnable(GL_DEPTH_TEST);glDepthMask(false);
        // Neighbouring stations must describe the same wave; the shader also rejects disconnected edges.
        draw.setUniformi("u_spray",0);glDrawArrays(GL_TRIANGLES,0,(count-1)*2*19*6);
        if(spray){glEnable(GL_PROGRAM_POINT_SIZE);draw.setUniformi("u_spray",1);glDrawArrays(GL_POINTS,0,count*24);glDisable(GL_PROGRAM_POINT_SIZE);}
        glDisable(GL_BLEND);glDepthMask(true);glBindVertexArray(oldVao);glActiveTexture(GL_TEXTURE0);glUseProgram(old);
    }
    @Override public void dispose(){glDeleteProgram(compute);draw.dispose();glDeleteBuffers(stations);glDeleteBuffers(crests);glDeleteVertexArrays(vao);}
}
