package com.fifthtide.render;

/** Measured hull sections; bounded presentation of the single authoritative flood value. */
public final class FloodSurface {
    private FloodSurface() { }
    // Hull 0103 triangle cuts at Y=.70 and 1.00, minus .035 m for slosh and shell thickness.
    private static final float[] LOW={.482f,.559f,.607f,.630f,.631f,.605f,.546f,.441f};
    private static final float[] HIGH={.626f,.708f,.758f,.780f,.776f,.742f,.672f,.559f};
    /** Linear footprint scale, so the wetted area grows with flood rather than jumping full-size. */
    public static float poolRadius(float flood) {
        float f=clamp(flood);
        return f==0?0:.10f+.90f*(float)Math.sqrt(f);
    }
    public static float halfWidth(float z,float flood) {
        if(!Float.isFinite(z)||z< -3||z>4)return 0;
        float section=z+3;int i=Math.min(6,(int)section);float t=section-i;
        float lo=LOW[i]+t*(LOW[i+1]-LOW[i]),hi=HIGH[i]+t*(HIGH[i+1]-HIGH[i]);
        return lo+(hi-lo)*Math.min(1,clamp(flood)*.46f/.30f);
    }
    public static float height(float flood,float time,float tilt,float x,float z) {
        float f=clamp(flood);
        return .700f+.46f*f+f*(.012f*(float)Math.sin(time*2+x*3+z)-Math.max(-.012f,Math.min(.012f,tilt*x*.015f)));
    }
    private static float clamp(float v) {return Float.isFinite(v)?Math.max(0,Math.min(1,v)):0;}
}
