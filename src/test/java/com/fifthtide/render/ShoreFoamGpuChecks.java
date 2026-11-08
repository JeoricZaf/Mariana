package com.fifthtide.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.fifthtide.model.VillageLayout;
import static org.lwjgl.opengl.GL43.*;

/** Real foam texture/profile: both spatial axes survive, and wet foam crosses onto higher sand. */
public final class ShoreFoamGpuChecks extends ApplicationAdapter {
    @Override public void create() {
        checkLandDressing();
        WaterCoast coast=new WaterCoast();OceanMaterial material=new OceanMaterial();
        String source="#version 430\nlayout(local_size_x=64)in;uniform float u_time;uniform sampler2D u_foamPattern;"
            +"const float sizes[4]=float[4](733,157,33.3,7.1);\n"
            +Gdx.files.internal("shaders/coast.glsl").readString()
            +Gdx.files.internal("shaders/surf.glsl").readString()
            +"layout(std430,binding=0)readonly buffer P{vec2 p[];};layout(std430,binding=1)buffer R{vec4 r[];};"
            +"void main(){uint i=gl_GlobalInvocationID.x;vec2 q=p[i];float sea=-.13+coastWave(q).y;"
            +"float foam=surfFoam(q,q);r[i*2u]=vec4(foam,foam*surfRunout(q,sea+.03,sea),"
            +"foam*surfRunout(q,sea+.25,sea),surfRunout(q,sea,sea));"
            +"r[i*2u+1u]=vec4(surfPattern(q).x,surfPattern(q+vec2(.15,0)).x,"
            +"surfPattern(q+vec2(0,.15)).x,sea);}";
        int program=SpectralOcean.computeSource(source),input=glGenBuffers(),output=glGenBuffers();
        try {
            float[] points=new float[128];
            for(int i=0;i<64;i++){float z=-30+i;points[i*2]=VillageLayout.shoreX(z)+3.0f+(i%8)*.45f;points[i*2+1]=z;}
            glBindBuffer(GL_SHADER_STORAGE_BUFFER,input);glBufferData(GL_SHADER_STORAGE_BUFFER,points,GL_STATIC_DRAW);glBindBufferBase(GL_SHADER_STORAGE_BUFFER,0,input);
            glBindBuffer(GL_SHADER_STORAGE_BUFFER,output);glBufferData(GL_SHADER_STORAGE_BUFFER,64*32L,GL_DYNAMIC_READ);glBindBufferBase(GL_SHADER_STORAGE_BUFFER,1,output);
            glUseProgram(program);glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,coast.texture);glUniform1i(glGetUniformLocation(program,"u_coast"),0);
            glActiveTexture(GL_TEXTURE1);glBindTexture(GL_TEXTURE_2D,material.foamTexture());glUniform1i(glGetUniformLocation(program,"u_foamPattern"),1);
            int extended=0;double dx=0,dz=0;
            for(float rough:new float[]{.12f,.95f})for(int frame=0;frame<=36;frame++) {
                glUniform1f(glGetUniformLocation(program,"u_time"),5+frame*.25f);glUniform1f(glGetUniformLocation(program,"u_roughness"),rough);
                glDispatchCompute(1,1,1);glMemoryBarrier(GL_BUFFER_UPDATE_BARRIER_BIT);
                float[] data=new float[512];glGetBufferSubData(GL_SHADER_STORAGE_BUFFER,0,data);
                for(int i=0;i<64;i++) {
                    int k=i*8;for(int j=0;j<8;j++)if(!Float.isFinite(data[k+j]))throw new AssertionError("Nonfinite foam");
                    if(Math.abs(data[k]-data[k+1])>.0001f||data[k+2]!=0||data[k+3]<.999f)
                        throw new AssertionError("Foam fails to continue through the moving sea/sand contact");
                    if(data[k+1]>.2f)extended++;
                    dx+=Math.abs(data[k+5]-data[k+4]);dz+=Math.abs(data[k+6]-data[k+4]);
                }
            }
            if(extended<100||dx<1||dz<1||dx/dz<.25||dx/dz>4)throw new AssertionError("Missing land foam or collapsed UV axis: "+extended+" "+dx+" "+dz);
            if(glGetError()!=GL_NO_ERROR)throw new AssertionError("Foam GPU error");
            System.out.println("PASS shoreline foam 74 phases/states; landward samples="+extended+", spatial variation x/z="+dx/dz);
        } finally {glUseProgram(0);glDeleteProgram(program);glDeleteBuffers(input);glDeleteBuffers(output);material.dispose();coast.dispose();}
        Gdx.app.exit();
    }
    private static void checkLandDressing() {
        var mesh=WaterBreakers.landDressingMesh();
        try {
            float[] vertices=new float[mesh.getNumVertices()*6];mesh.getVertices(vertices);
            var model=new com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader(new com.badlogic.gdx.utils.JsonReader())
                .loadModelData(Gdx.files.internal("models/malitbog/village.g3dj"));
            if(vertices.length!=72*4*6||mesh.getNumIndices()!=72*6)throw new AssertionError("Incomplete path/apron carrier");
            for(int i=0;i<vertices.length;i+=6) {
                float x=vertices[i],y=vertices[i+1],z=vertices[i+2],shore=VillageLayout.shoreX(z);
                if(Math.abs(vertices[i+5]-(x-shore))>.00001f
                    ||Math.abs(vertices[i+3]-(shore+VillageLayout.FORESHORE_WIDTH+.6f))>.00001f||vertices[i+4]!=z)
                    throw new AssertionError("Incorrect dressing shore coordinates: "+java.util.Arrays.toString(java.util.Arrays.copyOfRange(vertices,i,i+6))+" shore="+shore);
                float lift=y-VillageLayout.ground(x,z);
                if(Math.abs(lift-(i<70*4*6?.015f:.021f))>.00001f)throw new AssertionError("Incorrect dressing lift");
                boolean found=false;
                for(var part:model.meshes) {
                    int stride=0;for(var attribute:part.attributes)stride+=attribute.numComponents;
                    for(int j=0;j<part.vertices.length;j+=stride)
                        if(Math.abs(x-part.vertices[j])<.00001f&&Math.abs(y-part.vertices[j+1])<.00001f&&Math.abs(z-part.vertices[j+2])<.00001f){found=true;break;}
                    if(found)break;
                }
                if(!found)throw new AssertionError("Carrier no longer matches packaged dressing: "+x+","+y+","+z);
            }
            System.out.println("PASS 72 path/apron quads match packaged land dressing and shore coordinates");
        } finally {mesh.dispose();}
    }
    public static void main(String[] args) {
        var c=new Lwjgl3ApplicationConfiguration();c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,4,3);
        c.setWindowedMode(64,64);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);
        new Lwjgl3Application(new ShoreFoamGpuChecks(),c);
    }
}
