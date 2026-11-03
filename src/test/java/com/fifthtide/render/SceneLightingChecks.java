package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;

/** Pinned original noon lighting, storm attenuation, typhoon fog and lamp response. */
public final class SceneLightingChecks {
    public static void main(String[] args) {
        var camera=new PerspectiveCamera();camera.far=600;
        var scene=new SceneState();scene.dayProgress=.5f;var light=new SceneLighting();light.update(camera,scene);
        near(light.ambient.r,.53f);near(light.ambient.g,.58f);near(light.ambient.b,.58f);
        near(light.sunlight.r,1);near(light.sunlight.g,.8272f);near(light.sunlight.b,.6072f);
        near(light.porchIntensity,.65f);near(light.sunDirection.len(),1);near(light.fogDensity,1.1881f/360000);
        scene.storm=1;scene.fogAmount=1;light.update(camera,scene);
        near(light.ambient.r,.23f);near(light.ambient.g,.27f);near(light.ambient.b,.33f);
        near(light.sunlight.r,.18f);near(light.sunlight.g,.2068f);near(light.sunlight.b,.2668f);
        near(light.porchIntensity,2.9f);near(light.fog.r,.43f);near(light.fog.g,.51f);near(light.fog.b,.53f);near(light.fogDensity,.006f+1.1881f/360000);
        System.out.println("PASS CPU shared original scene lighting (calm/storm/fog/lamp)");
    }
    private static void near(float actual,float expected){if(!Float.isFinite(actual)||Math.abs(actual-expected)>2e-6f)throw new AssertionError(actual+" != "+expected);}
}
