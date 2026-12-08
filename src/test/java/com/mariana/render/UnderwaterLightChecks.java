package com.mariana.render;

import com.badlogic.gdx.math.Vector3;

public final class UnderwaterLightChecks {
    public static void verify() {
        var light = new UnderwaterLight();
        var noon = new Vector3(.3f,.9f,-.3f).nor();
        light.update(noon,0,0,0);
        float clearShafts = light.shafts, clearHaze = light.haze.y, clearMurk = light.murk;
        if (clearShafts < .9f) throw new AssertionError("a clear high sun must cast strong shafts: "+clearShafts);
        // Snell's window: the sun seen from under the water stands steeper than in the air.
        if (light.towardSun.y <= noon.y) throw new AssertionError("refracted sun is not steeper");
        if (Math.abs(light.towardSun.len()-1) > 1e-3f) throw new AssertionError("refracted sun is not a unit direction");
        var low = new Vector3(1,.05f,-.2f).nor();
        light.update(low,0,0,0);
        float critical = (float)Math.cos(Math.asin(1/UnderwaterLight.WATER_IOR));
        if (light.towardSun.y < critical-.01f) throw new AssertionError("a low sun must stay inside the 48.6 degree window");

        light.update(noon,.9f,0,0);
        if (light.shafts > clearShafts*.3f) throw new AssertionError("the Day 5 storm must leave only faint shafts: "+light.shafts);
        if (light.haze.y >= clearHaze) throw new AssertionError("storm water must be darker");
        if (light.murk <= clearMurk) throw new AssertionError("storm water must be murkier");

        light.update(new Vector3(.4f,-.3f,-.2f).nor(),0,0,0);
        if (light.shafts != 0) throw new AssertionError("no shafts without the sun");
        if (light.haze.y >= clearHaze*.5f) throw new AssertionError("night water must be dark");
    }
}
