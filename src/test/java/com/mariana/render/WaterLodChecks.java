package com.mariana.render;

import com.mariana.model.GameSettings;
import java.util.Properties;
import static com.mariana.model.GameSettings.Key.LOD_DISTANCE;

public final class WaterLodChecks {
    public static void verify() {
        if (WaterLod.parse(null) != WaterLod.NORMAL || WaterLod.parse(" ") != WaterLod.NORMAL
                || WaterLod.parse(" LoW ") != WaterLod.LOW || WaterLod.parse("HIGH") != WaterLod.HIGH)
            throw new AssertionError("Water LOD preset selection");
        for (WaterLod lod : WaterLod.values()) {
            if (lod.segments < 1 || lod.segments > 254 || WaterLod.NEAR < 0 || WaterLod.FAR <= WaterLod.NEAR)
                throw new AssertionError("Invalid water LOD bounds: " + lod);
        }
        if (WaterLod.parse("invalid") != WaterLod.NORMAL)
            throw new AssertionError("Invalid saved setting must use normal detail");
        GameSettings defaults=new GameSettings();
        if(defaults.lodDistanceScale()!=1f||GameSettings.from(new Properties()).lodDistanceScale()!=1f)
            throw new AssertionError("Current and legacy LOD distances stay unchanged by default");
        for(int percent:LOD_DISTANCE.choices()) {
            GameSettings settings=defaults.with(LOD_DISTANCE,percent);
            if(settings.lodDistanceScale()!=percent/100f||!GameSettings.from(settings.properties()).equals(settings))
                throw new AssertionError("LOD distance multiplier and persistence: "+percent);
        }
        for(String invalid:new String[]{"0","-50","101","NaN"}) {
            Properties p=new Properties();p.setProperty("LOD_DISTANCE",invalid);
            if(GameSettings.from(p).lodDistanceScale()!=1f)throw new AssertionError("Invalid LOD distance uses default");
        }
        for(int tier=0;tier<3;tier++)
            if(defaults.preset(tier).get(LOD_DISTANCE)!=new int[]{50,75,100}[tier])
                throw new AssertionError("LOD distance follows graphics preset");
    }
}
