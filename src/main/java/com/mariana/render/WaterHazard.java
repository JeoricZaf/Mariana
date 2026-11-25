package com.mariana.render;

import com.mariana.model.WaveHazard;

/** CPU surface samples mirror balance-waves.glsl. */
final class WaterHazard {
    private WaterHazard() {}

    static float height(float x, float z, float age, int portMask) {
        return height(x, z, age, portMask, WaveHazard.CREST_COUNT);
    }

    static float height(float x, float z, float age, int portMask, int crestCount) {
        float height=0;
        for(int crest=0;crest<crestCount;crest++) {
            float center=2.4f+7*(WaveHazard.impactTime(crest)-age);
            float q=x*WaveHazard.crestSide(portMask,crest)-center;
            if(Math.abs(q)>11)continue;
            float width=2.25f+crest*.38f;
            height+=(float)Math.exp(-q*q/(width*width))*(2.9f-crest*.20f)*smooth(-5,.5f,center);
        }
        return height*(1-smooth(13,23,Math.abs(z+2.5f)));
    }

    private static float smooth(float a,float b,float x) {
        float t=Math.max(0,Math.min(1,(x-a)/(b-a)));
        return t*t*(3-2*t);
    }
}
