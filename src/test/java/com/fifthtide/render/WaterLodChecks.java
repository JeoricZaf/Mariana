package com.fifthtide.render;

public final class WaterLodChecks {
    public static void verify() {
        if (WaterLod.parse(null) != WaterLod.NORMAL || WaterLod.parse(" ") != WaterLod.NORMAL
                || WaterLod.parse(" LoW ") != WaterLod.LOW || WaterLod.parse("HIGH") != WaterLod.HIGH)
            throw new AssertionError("Water LOD preset selection");
        for (WaterLod lod : WaterLod.values()) {
            if (lod.segments < 1 || lod.segments > 254 || lod.near < 0 || lod.far <= lod.near)
                throw new AssertionError("Invalid water LOD bounds: " + lod);
        }
        if (WaterLod.parse("invalid") != WaterLod.NORMAL)
            throw new AssertionError("Invalid saved setting must use normal detail");
    }
}
