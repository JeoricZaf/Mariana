package com.mariana.render;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.mariana.model.WaveHazard;
import java.nio.file.Files;
import java.nio.file.Path;

public final class BoatBalanceChecks {
    private static void check(boolean value,String message) { if(!value)throw new AssertionError(message); }
    public static void verify() throws Exception {
        var meshes=new MeshUBJsonReader().parse(new FileHandle("src/main/resources/"+BoatAsset.PATH)).get("meshes");
        for(int index:new int[]{105,137}) {
            float[] vertices=meshes.get(index).get("vertices").asFloatArray();
            float minX=Float.POSITIVE_INFINITY,maxX=0,minY=minX,maxY=0;
            // Exported coordinates precede the renderer's 180-degree yaw.
            for(int i=0;i<vertices.length;i+=8) if(Math.abs(vertices[i+2]+1.10f)<.20f) {
                minX=Math.min(minX,Math.abs(vertices[i]));maxX=Math.max(maxX,Math.abs(vertices[i]));
                minY=Math.min(minY,vertices[i+1]);maxY=Math.max(maxY,vertices[i+1]);
            }
            check(minX<.91f&&maxX>.91f&&minY<1.28f&&maxY>1.23f,"Grip overlaps actual inside rail section");
        }
        int portMask=0b10101, mirroredPortMask=0b01010;
        check(WaterHazard.height(0,0,0,portMask)==0,"Incoming swell starts away from the hull");
        for(int crest=0;crest<5;crest++) {
            int side=WaveHazard.crestSide(portMask,crest);
            float peak=WaveHazard.impactTime(crest);
            check(WaterHazard.height(side*9.4f,0,peak-1,portMask)>2f,"Crest approaches from its scheduled side");
            check(WaterHazard.height(side*2.4f,0,peak,portMask)>2f,"Crest reaches its scheduled rail");
            check(WaterHazard.height(-side*2.4f,0,peak,portMask)<.5f,"Opposite rail is clear of that crest");
        }
        check(WaterHazard.height(2.4f,0,19f,portMask)==0,"All five crests dissipate after impact");
        for(float age=0;age<=19;age+=.10f) for(float x=-55;x<55;x+=.25f) {
            float h=WaterHazard.height(x,0,age,portMask);
            check(Float.isFinite(h)&&h>=0&&h<4,"Bounded swell profile");
            check(Math.abs(h-WaterHazard.height(-x,0,age,mirroredPortMask))<.0001f,"Incoming side mirrors water profile");
            check(Math.abs(h-WaterHazard.height(x+.01f,0,age,portMask))<.04f,"Continuous broad wave slopes");
        }
        String vertex=Files.readString(Path.of("src/main/resources/shaders/ocean.vert"));
        String fragment=Files.readString(Path.of("src/main/resources/shaders/ocean.frag"));
        check(vertex.contains("#include balance-waves.glsl")&&fragment.contains("#include balance-waves.glsl"),
            "Vertex displacement and fragment normals share the wave shader");
    }
}
