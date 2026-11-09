package com.fifthtide.render;

import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

/** Level liquid in the measured tapered bucket; finite scoop and momentum-driven rim release. */
final class BucketWater {
    static final float BOTTOM=-.28f, RIM=.046f, BASE_RADIUS=.14f, RIM_RADIUS=.195f;
    static final float CAPACITY=(float)(Math.PI*(RIM-BOTTOM)*(BASE_RADIUS*BASE_RADIUS+BASE_RADIUS*RIM_RADIUS+RIM_RADIUS*RIM_RADIUS)/3);
    private final Vector3 axis=new Vector3();
    float volume, height, discharge, head;
    private float previousPhase;

    void advance(float dt,float phase,boolean active,Matrix4 frame) {
        discharge=0;
        if(!active){volume=0;previousPhase=0;return;}
        if(dt>0) {
            if(phase<previousPhase)volume=0;
            if(phase<.32f)volume=Math.max(volume,CAPACITY*.82f*BucketCycle.ramp(phase,.08f,.28f));
        }
        height=surfaceHeight(frame,volume);
        mouth(axis,frame);
        head=Math.max(0,height-axis.y);
        // The rushed scoop ejects the held volume even with an upright, pressure-free rim.
        if(dt>0&&phase>BucketCycle.POUR_START&&phase<BucketCycle.POUR_END) {
            float out=CAPACITY*.82f/((BucketCycle.POUR_END-BucketCycle.POUR_START)*BucketCycle.PERIOD);
            float spilled=Math.min(volume,out*Math.min(dt,.1f));
            volume-=spilled;discharge=spilled/Math.min(dt,.1f);
            height=surfaceHeight(frame,volume);
        }
        previousPhase=phase;
    }
    static Vector3 launchVelocity(Vector3 out,Matrix4 frame) {
        // shortcut: authored scoop impulse; use measured liquid inertia if the scoop path becomes player-driven.
        return out.set(0,3.3f,-2.2f).rot(frame);
    }
    static Vector3 mouth(Vector3 out,Matrix4 frame) {
        // Keep the throwing edge fixed: the lowest rim flips sides as an upright bucket rocks.
        return out.set(0,RIM,-RIM_RADIUS).mul(frame);
    }
    static float surfaceHeight(Matrix4 frame,float volume) {
        float center=frame.val[Matrix4.M13],extent=.4f,lo=center-extent,hi=center+extent;
        for(int i=0;i<24;i++){float mid=(lo+hi)*.5f;if(volumeBelow(frame,mid)<volume)lo=mid;else hi=mid;}
        return (lo+hi)*.5f;
    }
    static float volumeBelow(Matrix4 frame,float level) {
        float[] m=frame.val;float slope=(float)Math.hypot(m[Matrix4.M10],m[Matrix4.M12]),sum=0,dy=(RIM-BOTTOM)/64;
        if(slope<.00001f) {
            float y=Math.max(BOTTOM,Math.min(RIM,(level-m[Matrix4.M13])/m[Matrix4.M11]));
            float r=BASE_RADIUS+(RIM_RADIUS-BASE_RADIUS)*(y-BOTTOM)/(RIM-BOTTOM);
            float part=(float)(Math.PI*(y-BOTTOM)*(BASE_RADIUS*BASE_RADIUS+BASE_RADIUS*r+r*r)/3);
            return m[Matrix4.M11]>0?part:CAPACITY-part;
        }
        for(int i=0;i<64;i++) {
            float y=BOTTOM+(i+.5f)*dy,r=BASE_RADIUS+(RIM_RADIUS-BASE_RADIUS)*(y-BOTTOM)/(RIM-BOTTOM);
            float delta=level-m[Matrix4.M13]-m[Matrix4.M11]*y,range=slope*r;
            float t=range>.000001f?Math.max(-1,Math.min(1,delta/range)):(delta>=0?1:-1);
            float area=.5f+(float)((Math.asin(t)+t*Math.sqrt(Math.max(0,1-t*t)))/Math.PI);
            sum+=Math.PI*r*r*area*dy;
        }
        return sum;
    }
}
