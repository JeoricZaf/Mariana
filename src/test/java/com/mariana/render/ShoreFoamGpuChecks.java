package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.mariana.model.VillageLayout;
import static org.lwjgl.opengl.GL43.*;

/** Real foam texture/profile: both spatial axes survive, and wet foam crosses onto higher sand. */
public final class ShoreFoamGpuChecks extends ApplicationAdapter {
    @Override public void create() {
        checkLandDressing();
        WaterCoast coast=new WaterCoast();OceanMaterial material=new OceanMaterial();
        checkSwashLimits(coast,material);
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
                        throw new AssertionError("Foam fails to continue through the moving sea/sand contact: i="+i+", frame="+frame+", rough="+rough+", values="+java.util.Arrays.toString(java.util.Arrays.copyOfRange(data,k,k+8)));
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
    private static void checkSwashLimits(WaterCoast coast,OceanMaterial material) {
        String vertex="#version 430\nin vec3 a_position;uniform vec3 test_world;uniform float test_dist,test_phase,test_sea;"
            +"out vec3 world;out float phase,dist,fade,sea;out vec2 lag;"
            +"void main(){world=test_world;phase=test_phase;dist=test_dist;fade=1;sea=test_sea;lag=world.xz;gl_Position=vec4(a_position,1);}";
        String fragment=Gdx.files.internal("shaders/swash.frag").readString()
            .replace("#include coast.glsl",Gdx.files.internal("shaders/coast.glsl").readString())
            .replace("#include surf.glsl",Gdx.files.internal("shaders/surf.glsl").readString());
        var shader=new com.badlogic.gdx.graphics.glutils.ShaderProgram(vertex,fragment);
        var mesh=new com.badlogic.gdx.graphics.Mesh(true,3,0,new com.badlogic.gdx.graphics.VertexAttribute(com.badlogic.gdx.graphics.VertexAttributes.Usage.Position,3,"a_position"));
        int scene=glGenTextures();
        try {
            if(!shader.isCompiled())throw new AssertionError(shader.getLog());
            mesh.setVertices(new float[]{-1,-1,0,3,-1,0,-1,3,0});
            glActiveTexture(GL_TEXTURE2);glBindTexture(GL_TEXTURE_2D,scene);
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,1,1,0,GL_RGBA,GL_UNSIGNED_BYTE,org.lwjgl.BufferUtils.createByteBuffer(4).put(new byte[]{100,100,100,-1}).flip());
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
            glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,coast.texture);
            glActiveTexture(GL_TEXTURE1);glBindTexture(GL_TEXTURE_2D,material.foamTexture());
            shader.bind();shader.setUniformi("u_coast",0);shader.setUniformi("u_foamPattern",1);shader.setUniformi("u_sceneColor",2);
            shader.setUniformf("u_resolution",64,64);shader.setUniformf("u_cameraPosition",-3,2,11);shader.setUniformf("u_sunDirection",0,1,0);shader.setUniformf("u_dayProgress",.4f);
            glViewport(0,0,64,64);glDisable(GL_DEPTH_TEST);glDisable(GL_BLEND);
            var pixel=org.lwjgl.BufferUtils.createByteBuffer(4);int beach=0,checks=0;
            for(float sea:new float[]{-.13f,.5f})for(float rough:new float[]{.12f,.95f})for(int wave:new int[]{3,6})for(int frame=0;frame<=36;frame++) {
                float time=wave*9+frame*.25f;
                shader.setUniformf("u_time",time);shader.setUniformf("test_phase",time/9);shader.setUniformf("u_roughness",rough);shader.setUniformf("u_storm",rough);
                for(float z:new float[]{-22,-1,11})for(float d:new float[]{-6,-3,-1,-.5f,0,.75f,4.1f}) {
                    float x=VillageLayout.shoreX(z)+d;
                    shader.setUniformf("test_world",x,VillageLayout.foreshoreHeight(d,z),z);shader.setUniformf("test_dist",d);shader.setUniformf("test_sea",sea);
                    glClearColor(1,0,1,1);glClear(GL_COLOR_BUFFER_BIT);mesh.render(shader,GL_TRIANGLES);
                    pixel.clear();glReadPixels(32,32,1,1,GL_RGBA,GL_UNSIGNED_BYTE,pixel);
                    boolean hidden=(pixel.get(0)&255)==255&&(pixel.get(1)&255)==0&&(pixel.get(2)&255)==255;
                    if(d<=-.5f&&!hidden)throw new AssertionError("Swash reaches dry land: d="+d+" z="+z+" time="+time+" rough="+rough+" sea="+sea);
                    if(d>=0&&!hidden)beach++;
                    checks++;
                }
            }
            if(beach<100)throw new AssertionError("Beach swash disappeared: "+beach);
            if(glGetError()!=GL_NO_ERROR)throw new AssertionError("Swash fragment GPU error");
            System.out.println("PASS production swash inland limit: "+checks+" samples, beach visible="+beach);
        } finally {glActiveTexture(GL_TEXTURE0);glDeleteTextures(scene);mesh.dispose();shader.dispose();}
    }
    private static void checkLandDressing() {
        var mesh=WaterBreakers.landDressingMesh();
        try {
            float[] vertices=new float[mesh.getNumVertices()*6];mesh.getVertices(vertices);
            var model=new com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader(new com.badlogic.gdx.utils.UBJsonReader())
                .loadModelData(Gdx.files.internal("models/malitbog/village.g3db"));
            var terrain=new java.util.ArrayList<float[]>();
            for(var node:model.nodes)if(node.id.startsWith("terrain_"))for(var part:node.parts)
                for(var data:model.meshes) {
                    int stride=0;for(var attribute:data.attributes)stride+=attribute.numComponents;
                    for(var meshPart:data.parts)if(meshPart.id.equals(part.meshPartId))
                        for(int j=0;j<meshPart.indices.length;j+=3) {
                            float[] triangle=new float[9];
                            for(int k=0;k<3;k++)System.arraycopy(data.vertices,(meshPart.indices[j+k]&65535)*stride,triangle,k*3,3);
                            terrain.add(triangle);
                        }
                }
            if(terrain.isEmpty()||mesh.getNumIndices()<1000)throw new AssertionError("Missing packaged terrain/carrier");
            int contacts=0;
            for(int i=0;i<vertices.length;i+=6) {
                float x=vertices[i],y=vertices[i+1],z=vertices[i+2],shore=VillageLayout.shoreX(z);
                if(Math.abs(vertices[i+5]-(x-shore))>.00001f
                    ||Math.abs(vertices[i+3]-(shore+VillageLayout.FORESHORE_WIDTH+.6f))>.00001f||vertices[i+4]!=z)
                    throw new AssertionError("Incorrect carrier shore coordinates");
                if(z < -46 || z > 46 || x-shore < -.501f || x-shore > 4.1f)continue;
                float height=Float.NaN;
                for(float[] t:terrain) {
                    float den=(t[5]-t[8])*(t[0]-t[6])+(t[6]-t[3])*(t[2]-t[8]);
                    if(Math.abs(den)<1e-8f)continue;
                    float a=((t[5]-t[8])*(x-t[6])+(t[6]-t[3])*(z-t[8]))/den;
                    float b=((t[8]-t[2])*(x-t[6])+(t[0]-t[6])*(z-t[8]))/den;
                    if(a>=-.0001f&&b>=-.0001f&&a+b<=1.0001f) {height=a*t[1]+b*t[4]+(1-a-b)*t[7];break;}
                }
                if(!Float.isFinite(height)||Math.abs(y-height)>.035f)
                    throw new AssertionError("Carrier differs from final terrain at "+x+","+z+": carrier="+y+", terrain="+height);
                contacts++;
            }
            if(contacts<1000)throw new AssertionError("Insufficient beach contact samples: "+contacts);
            boolean pathFound=false;
            for(var node:model.nodes)if(node.id.equals("ground_detail_path_concrete")) {
                pathFound=true;
                // The replacement path is inland; it needs no foam carrier.
                for(var part:node.parts)for(var data:model.meshes) {
                    int stride=0;for(var attribute:data.attributes)stride+=attribute.numComponents;
                    for(var meshPart:data.parts)if(meshPart.id.equals(part.meshPartId))
                        for(short index:meshPart.indices) {
                            int j=(index&65535)*stride;
                            if(data.vertices[j]>=VillageLayout.shoreX(data.vertices[j+2])-.5f)
                                throw new AssertionError("Concrete path now enters swash reach");
                        }
                }
            }
            if(!pathFound)throw new AssertionError("Packaged concrete path missing");
            System.out.println("PASS shore-derived carrier: "+contacts+" contacts match packaged binary terrain within 0.035m; concrete path outside swash");
        } finally {mesh.dispose();}
    }
    public static void main(String[] args) {
        var c=new Lwjgl3ApplicationConfiguration();c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,4,3);
        c.setWindowedMode(64,64);c.setInitialVisible(false);c.disableAudio(true);c.useVsync(false);
        new Lwjgl3Application(new ShoreFoamGpuChecks(),c);
    }
}
