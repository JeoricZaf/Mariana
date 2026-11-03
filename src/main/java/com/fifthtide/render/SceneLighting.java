package com.fifthtide.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.*;

/** Original day/weather lighting, independent of graphics resource ownership. */
public final class SceneLighting {
    public final Color ambient=new Color(),sunlight=new Color(),fog=new Color();
    public final Vector3 sunDirection=new Vector3();
    public float porchIntensity,fogDensity;
    public void update(PerspectiveCamera camera,SceneState state) {
        float storm=MathUtils.clamp(Math.max(state.storm,state.rain*.65f),0,1);
        float progress=MathUtils.clamp(state.dayProgress,0,1),flash=MathUtils.clamp(state.lightning,0,1);
        float heat=MathUtils.clamp(state.heatwave?Math.max(.55f,state.heat):state.heat*.38f,0,1)*(1-storm*.70f);
        float angle=.055f+progress*(MathUtils.PI-.11f),daylight=.40f+.60f*MathUtils.sin(angle),warmth=1-MathUtils.sin(angle);
        sunDirection.set(MathUtils.cos(angle),MathUtils.sin(angle),-.35f).nor();
        ambient.set(.53f-storm*.30f+flash*.25f+heat*.07f,.58f-storm*.31f+flash*.25f+heat*.025f,.58f-storm*.25f+flash*.25f-heat*.035f,1).mul(daylight,daylight,daylight,1);
        sunlight.set(1.02f-storm*.84f+flash*.55f+heat*.10f,.88f-storm*.66f+flash*.58f+heat*.035f,.66f-storm*.37f+flash*.65f-heat*.06f,1)
            .mul(1,.94f-warmth*.18f,.92f-warmth*.30f,1).mul(daylight,daylight,daylight,1);
        porchIntensity=.65f+storm*2.25f+warmth*.75f;
        float typhoonFog=MathUtils.clamp(state.fogAmount,0,1);
        fog.set(.75f-storm*.41f,.79f-storm*.37f,.74f-storm*.28f,1).lerp(.43f,.51f,.53f,1,typhoonFog);
        fogDensity=1.1881f/(camera.far*camera.far)+typhoonFog*typhoonFog*.006f;
    }
}
