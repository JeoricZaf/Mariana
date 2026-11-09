package com.fifthtide.render;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import java.nio.file.Files;
import java.nio.file.Path;

/** CPU resource checks; GPU appearance and first-person comfort still need a playtest. */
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
        check(WaterHazard.height(0,0,0,1)==0,"Ordinary sea receives no emergency height");
        check(WaterHazard.height(0,0,1,1)>3,"Emergency crest dramatically exceeds baseline calibration");
        check(WaterHazard.height(1.5f,0,1,1)>1,"Crest has broad shoulders");
        for(float strength=0;strength<=1;strength+=.025f) for(float x=-15;x<15;x+=.25f) {
            float h=WaterHazard.height(x,0,strength,1);
            check(Float.isFinite(h)&&h>=0&&h<4,"Bounded believable crest profile");
            check(Math.abs(h-WaterHazard.height(-x,0,strength,-1))<.0001f,"Incoming side mirrors water profile");
            check(Math.abs(h-WaterHazard.height(x+.01f,0,strength,1))<.04f,"Continuous broad wave slopes");
        }
        String vertex=Files.readString(Path.of("src/main/resources/shaders/ocean.vert"));
        String fragment=Files.readString(Path.of("src/main/resources/shaders/ocean.frag"));
        String profile=vertex.substring(vertex.indexOf("float hazard("),vertex.indexOf("void main()"));
        check(fragment.contains(profile.trim()),"Vertex displacement and fragment normals share hazard profile");
    }
}
