package com.mariana.render;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import java.nio.file.Files;
import java.nio.file.Path;

public final class BoatBalanceChecks {
    private static void check(boolean value,String message) { if(!value)throw new AssertionError(message); }
    public static void verify() throws Exception {
        var meshes=new JsonReader().parse(new FileHandle("src/main/resources/"+BoatAsset.PATH)).get("meshes");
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
        check(WaterHazard.height(0,0,0,1)==0,"Incoming swell starts away from the hull");
        check(WaterHazard.height(26.9f,0,0,1)>2.8f,"First crest starts offshore");
        check(WaterHazard.height(54.9f,0,0,1)>2.3f && WaterHazard.height(82.9f,0,0,1)>1.8f,
            "Two more offshore crests travel behind the first");
        check(WaterHazard.height(2.4f,0,3.5f,1)>2.8f,"First crest reaches the boat");
        check(WaterHazard.height(2.4f,0,7.5f,1)>2.6f,"Second crest hits the same rail");
        check(WaterHazard.height(2.4f,0,11.5f,1)>2.4f,"Third crest hits the same rail");
        check(WaterHazard.height(2.4f,0,15f,1)==0,"All three crests dissipate after impact");
        for(float age=0;age<=14;age+=.10f) for(float x=-55;x<55;x+=.25f) {
            float h=WaterHazard.height(x,0,age,1);
            check(Float.isFinite(h)&&h>=0&&h<4,"Bounded swell profile");
            check(Math.abs(h-WaterHazard.height(-x,0,age,-1))<.0001f,"Incoming side mirrors water profile");
            check(Math.abs(h-WaterHazard.height(x+.01f,0,age,1))<.04f,"Continuous broad wave slopes");
        }
        String vertex=Files.readString(Path.of("src/main/resources/shaders/ocean.vert"));
        String fragment=Files.readString(Path.of("src/main/resources/shaders/ocean.frag"));
        check(vertex.contains("#include balance-waves.glsl")&&fragment.contains("#include balance-waves.glsl"),
            "Vertex displacement and fragment normals share the wave shader");
    }
}
