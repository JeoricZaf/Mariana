package com.fifthtide.render;

/** Presentation-only swells. Keep these phases/amplitudes in sync with ocean.vert. */
final class OceanSwell {
    private OceanSwell() {}

    static float height(float x, float z, float time, float roughness) {
        float radius = (float)Math.sqrt(x*x+z*z*.2704f);
        float offshore = Math.max(0,Math.min(1,(radius-4f)/12f));
        offshore = offshore*offshore*(3-2*offshore);
        float amplitude = (.16f+roughness*1.05f)*(.20f+offshore*.80f);
        float a = x*.18f+z*.09f+time*.72f;
        float b = -x*.10f+z*.20f+time*.89f+1.7f;
        // A second harmonic gives rounded troughs and narrower crests, without a speed jump.
        return -.13f+amplitude*((float)Math.sin(a)+roughness*.16f*(float)Math.sin(2*a)
                +.48f*(float)Math.sin(b))
                +(.025f+roughness*.035f)*(float)Math.sin(x*.67f-z*.42f+time*1.23f);
    }
}
