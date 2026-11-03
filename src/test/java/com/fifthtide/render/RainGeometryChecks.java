package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import java.util.Arrays;
import java.util.List;

/** CPU-only coverage of the real shared ribbons, including hidden trajectories under a roof. */
public final class RainGeometryChecks {
    public static void verify() {
        var camera=new PerspectiveCamera();camera.position.set(4,4,4);
        var rain=new RainGeometry();var open=new WeatherSurfaces.Index(List.of());
        int full=rain.build(camera,2,1,2,open,0,(x,z)->-.13f);
        if(full!=RainGeometry.LIMIT*6*7)throw new AssertionError("Original full rain density");
        float[] frozen=Arrays.copyOf(rain.vertices,full);
        if(rain.build(camera,2,1,2,open,0,(x,z)->-.13f)!=full||!Arrays.equals(frozen,Arrays.copyOf(rain.vertices,full)))throw new AssertionError("Frozen rain changed");
        if(rain.build(camera,2,1,0,open,0,(x,z)->-.13f)!=283*6*7)throw new AssertionError("Weather quality density");
        rain.build(camera,2.1f,1,2,open,0,(x,z)->-.13f);
        if(Arrays.equals(frozen,Arrays.copyOf(rain.vertices,full)))throw new AssertionError("Rain motion stopped");
        float[] roof={-100,30,-100,0,1,0,0,0, 100,30,-100,0,1,0,0,0, 100,30,100,0,1,0,0,0, -100,30,100,0,1,0,0,0};
        var covered=new WeatherSurfaces.Index(List.of(new WeatherSurfaces.Placed(WeatherSurfaces.from(roof,new int[]{0,1,2,0,2,3}),new Matrix4())));
        if(rain.build(camera,2,1,2,covered,0,(x,z)->-.13f)!=0)throw new AssertionError("Rain respawned below roof");
        int clipped=rain.build(camera,2,1,2,open,24,(x,z)->8);
        if(clipped<=0||clipped>=full)throw new AssertionError("Sea clipping did not remove submerged ribbons");
        for(int i=0;i<clipped;i+=7)if(rain.vertices[i+1]<8.05f)throw new AssertionError("Rain extends below sea");
        if(rain.build(camera,2,0,2,open,0,(x,z)->0)!=0)throw new AssertionError("Dry weather has rain");
        temporalIdentities(rain,camera,open);
        System.out.println("PASS shared rain density, deterministic motion, sky/roof occlusion, sea clipping and stable lifetime identities (CPU)");
    }
    private static void temporalIdentities(RainGeometry rain,PerspectiveCamera camera,WeatherSurfaces.Index open) {
        java.lang.reflect.Field field;
        try{field=RainGeometry.class.getField("identities");}catch(NoSuchFieldException e){throw new AssertionError("Rain compaction/respawn has no stable temporal lifetime identity",e);}
        try {
            int used=rain.build(camera,2,1,2,open,0,(x,z)->-.13f)/42;
            long[] ids=Arrays.copyOf((long[])field.get(rain),used);
            int shortCount=rain.build(camera,2,1,2,open,24,(x,z)->8)/42;
            long[] compact=(long[])field.get(rain);
            var visible=new java.util.HashSet<Long>();for(long id:ids)if(!visible.add(id))throw new AssertionError("Duplicate rain identity");
            for(int i=0;i<shortCount;i++)if(!visible.contains(compact[i]))throw new AssertionError("Clipping renumbered stable rain seed");
            rain.build(camera,2.001f,1,2,open,0,(x,z)->-.13f);
            long[] close=(long[])field.get(rain);int same=0;for(int i=0;i<used;i++)if(close[i]==ids[i])same++;
            if(same<used*9/10)throw new AssertionError("Ordinary fall changed lifetime identity");
            rain.build(camera,3.1f,1,2,open,0,(x,z)->-.13f);
            long[] respawn=(long[])field.get(rain);for(int i=0;i<used;i++)if(respawn[i]==ids[i])throw new AssertionError("Wrapped rain reused previous incarnation");
        }catch(IllegalAccessException e){throw new AssertionError(e);}
    }
    public static void main(String[] args){verify();}
}
