package com.fifthtide.render;

/** Damped presentation-only response to the boat's actual roll and pitch. */
public final class HullWaterMotion {
    private float x,z,vx,vz;
    public float slopeX() { return x; }
    public float slopeZ() { return z; }
    public void advance(float dt,float tiltX,float tiltZ) {
        if(!Float.isFinite(dt)||!Float.isFinite(tiltX)||!Float.isFinite(tiltZ)||dt<=0)return;
        int steps=Math.max(1,(int)Math.ceil(Math.min(dt,.1f)*120));
        float h=Math.min(dt,.1f)/steps;
        float tx=-Math.max(-.25f,Math.min(.25f,tiltX));
        float tz=-Math.max(-.25f,Math.min(.25f,tiltZ));
        for(int i=0;i<steps;i++) {
            vx+=(18*(tx-x)-6*vx)*h; x+=vx*h;
            vz+=(18*(tz-z)-6*vz)*h; z+=vz*h;
        }
    }
}
