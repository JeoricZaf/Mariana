package com.fifthtide.render;

/** Presentation of the existing marked wave threat; domain timing and damage remain WaveHazard's. */
final class WaterHazard {
    private WaterHazard() {}
    static float height(float x,float z,float warning,int balanceSide) {
        if(warning<=0)return 0;
        float side=balanceSide<0?-1:1,center=13-warning*6,q=(x*side-center);
        float crest=(float)Math.exp(-Math.pow((q-.15)/.72,2));
        float shoulder=(float)Math.exp(-Math.pow((q+1)/1.6,2));
        float end=1-smooth(9,13,Math.abs(z+1));
        return (crest*1.38f+shoulder*.27f)*(.45f+warning*.85f)*end*smooth(0,.12f,warning);
    }
    private static float smooth(float a,float b,float x) { float t=Math.max(0,Math.min(1,(x-a)/(b-a)));return t*t*(3-2*t); }
}
