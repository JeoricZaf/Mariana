package com.mariana.render;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Light below the sea surface, shared by every pass that draws Carlo's view when he is under:
 * the sky behind the water, the underside of the surface, the asset haze and the light shafts.
 * Colors are display-space, like the sky and asset fog they blend with.
 */
final class UnderwaterLight {
    static final float WATER_IOR = 1.333f;

    /** Haze looking straight down into the deep, and looking up toward the surface. */
    final Vector3 deep = new Vector3(), haze = new Vector3();
    /** Direction toward the sun as seen from under the surface (bent steeper by refraction). */
    final Vector3 towardSun = new Vector3(0,1,0);
    /** 0 at night or under a full storm, 1 for a high clear sun. */
    float shafts;
    /** Extinction per metre: how quickly things fade into the haze. */
    float murk;

    UnderwaterLight update(Vector3 sunDirection, float storm, float fog, float predawn) {
        storm = MathUtils.clamp(storm,0,1);
        float sunY = MathUtils.clamp(sunDirection.y,-1,1);
        float day = smooth(-.06f,.32f,sunY) * (1-.85f*MathUtils.clamp(predawn,0,1));
        float overcast = Math.max(storm, MathUtils.clamp(fog,0,1));
        float light = MathUtils.lerp(.16f,1f,day) * (1-.42f*overcast);
        // Clear tropical water is blue-teal; storm water is churned green-grey and murkier.
        haze.set(MathUtils.lerp(.08f,.13f,overcast), MathUtils.lerp(.38f,.27f,overcast), MathUtils.lerp(.47f,.27f,overcast)).scl(light);
        deep.set(MathUtils.lerp(.010f,.022f,overcast), MathUtils.lerp(.075f,.085f,overcast), MathUtils.lerp(.115f,.085f,overcast)).scl(light);
        shafts = smooth(.04f,.34f,sunY) * (1-.80f*storm) * (1-MathUtils.clamp(fog,0,1)) * (1-MathUtils.clamp(predawn,0,1));
        murk = MathUtils.lerp(.065f,.15f,overcast);
        // Snell: a ray toward the sun leaves the water closer to vertical than the sun itself.
        float horizontal = (float)Math.sqrt(Math.max(0,1-sunY*sunY));
        float bent = Math.min(horizontal/WATER_IOR, .999f);
        float hx = sunDirection.x, hz = sunDirection.z, hl = (float)Math.sqrt(hx*hx+hz*hz);
        if (hl < 1e-5f) towardSun.set(0,1,0);
        else towardSun.set(hx/hl*bent,(float)Math.sqrt(1-bent*bent),hz/hl*bent);
        return this;
    }

    private static float smooth(float a, float b, float x) {
        float t = MathUtils.clamp((x-a)/(b-a),0,1);
        return t*t*(3-2*t);
    }
}
