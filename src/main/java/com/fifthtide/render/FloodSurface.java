package com.fifthtide.render;

/** Measured hull sections; bounded presentation of the single authoritative flood value. */
public final class FloodSurface {
    private FloodSurface() { }
    // Hull 0103 cuts every .5 m at Y=.70 and 1.00, inset .035 m for slosh.
    public static final float MIN_Z=-4f, MAX_Z=4.5f;
    private static final float[] LOW={.366f,.429f,.482f,.525f,.560f,.586f,.607f,.621f,.630f,.633f,.631f,.622f,.606f,.581f,.546f,.501f,.442f,.370f};
    private static final float[] HIGH={.504f,.570f,.626f,.672f,.708f,.737f,.758f,.772f,.780f,.781f,.776f,.763f,.742f,.712f,.673f,.622f,.560f,.484f};
    /** Linear footprint scale, so the wetted area grows with flood rather than jumping full-size. */
    public static float poolRadius(float flood) {
        float f=clamp(flood);
        return f==0?0:Math.min(1,.10f+.90f*(float)Math.sqrt(f/.65f));
    }
    public static float halfWidth(float z,float flood) {
        if(!Float.isFinite(z)||z<MIN_Z||z>MAX_Z)return 0;
        float section=(z-MIN_Z)*2;int i=Math.min(LOW.length-2,(int)section);float t=section-i;
        float lo=LOW[i]+t*(LOW[i+1]-LOW[i]),hi=HIGH[i]+t*(HIGH[i+1]-HIGH[i]);
        return lo+(hi-lo)*Math.min(1,clamp(flood)*.46f/.30f);
    }
    public static float height(float flood,float time,float tilt,float x,float z) {
        float f=clamp(flood);
        return .700f+.46f*f+f*(.012f*(float)Math.sin(time*2+x*3+z)-Math.max(-.012f,Math.min(.012f,tilt*x*.015f)));
    }
    private static float clamp(float v) {return Float.isFinite(v)?Math.max(0,Math.min(1,v)):0;}
}
