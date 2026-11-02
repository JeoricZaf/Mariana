package com.fifthtide.render;

import com.badlogic.gdx.math.Vector3;

/** SI-unit kinematics for visual water; never changes the game's flood accounting. */
public final class WaterFlowMath {
    public static final float GRAVITY=9.81f;
    private WaterFlowMath() { }

    public static float speed(float head) {
        return Float.isFinite(head)&&head>0?(float)Math.sqrt(2*GRAVITY*head):0;
    }

    /** Q = pi r^2 v: a falling, accelerating stream becomes thinner. */
    public static float radius(float discharge,float speed) {
        if(!Float.isFinite(discharge)||!Float.isFinite(speed)||discharge<=0||speed<=0)return 0;
        return (float)Math.sqrt(discharge/(Math.PI*speed));
    }

    public static Vector3 position(Vector3 out,Vector3 start,Vector3 velocity,Vector3 gravity,float age) {
        return out.set(start).mulAdd(velocity,age).mulAdd(gravity,.5f*age*age);
    }

    /** Remove velocity into a unit contact normal, retaining most tangential momentum. */
    public static Vector3 slide(Vector3 velocity,Vector3 normal) {
        return velocity.mulAdd(normal,-velocity.dot(normal)).scl(.92f);
    }

    /** Positive ballistic intersection with a horizontal receiving surface, or -1. */
    public static float fallTime(float height,float verticalSpeed) {
        float d=verticalSpeed*verticalSpeed+2*GRAVITY*height;
        if(!Float.isFinite(d)||d<0)return -1;
        float t=(verticalSpeed+(float)Math.sqrt(d))/GRAVITY;
        return t>=0?t:-1;
    }
}
