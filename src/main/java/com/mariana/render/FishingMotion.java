package com.mariana.render;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

final class FishingMotion {
    private FishingMotion() { }

    static Vector3 struggle(float x, float z, float seconds, Vector3 out) {
        float distance = (float)Math.hypot(x,z);
        if(distance<.01f)return out.set(x,0,z);
        float lateral = .32f * MathUtils.sin(seconds * 5.8f);
        float outward = .17f * (1 - MathUtils.cos(seconds * 4.1f));
        return out.set(x + (x*outward - z*lateral)/distance, 0,
                       z + (z*outward + x*lateral)/distance);
    }

    /** A continuous water-to-hand pull, followed by a brief stationary display. */
    static Vector3 landing(float x,float y,float z,Vector3 hand,float age,Vector3 out) {
        float progress=ease(age/SceneState.CATCH_REEL_SECONDS);
        out.set(x,y,z).lerp(hand,progress);
        out.y+=MathUtils.sin(progress*MathUtils.PI)*.65f;
        return out;
    }

    static float ease(float progress) {
        float t = MathUtils.clamp(progress,0,1);
        return t*t*(3-2*t);
    }
}
