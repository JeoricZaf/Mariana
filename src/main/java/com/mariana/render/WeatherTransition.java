package com.mariana.render;

/** Lightning lead-in followed by a continuous blend of the visible weather. */
public final class WeatherTransition {
    private static final float LEAD_SECONDS=.25f, BLEND_SECONDS=1f, DURATION=1.25f;
    private boolean initialized, stormy, raining, typhoonRain, flashActive;
    private float age=DURATION, storm, rain, fromStorm, fromRain;

    public void reset() { initialized=false;age=DURATION;flashActive=false;typhoonRain=false; }
    public float storm() { return storm; }
    public float rain() { return rain; }
    public float flash() {
        if(!flashActive||age>=DURATION)return 0f;
        if(age<LEAD_SECONDS)return ease(age/LEAD_SECONDS);
        return 1f-ease((age-LEAD_SECONDS)/BLEND_SECONDS);
    }

    /** Returns true once when a change needs its thunder cue. */
    public boolean update(float dt,float targetStorm,float targetRain,boolean targetTyphoonRain) {
        if(!initialized) {
            initialized=true;
            storm=targetStorm;rain=targetRain;stormy=targetStorm>=.60f;raining=targetRain>.10f;typhoonRain=targetTyphoonRain;
            return false;
        }
        if(dt<=0f)return false;
        boolean nextStormy=stormy?targetStorm>.45f:targetStorm>=.60f;
        boolean nextRaining=raining?targetRain>.03f:targetRain>.10f;
        boolean typhoonChanged=targetTyphoonRain!=typhoonRain;
        boolean started=nextStormy!=stormy || nextRaining!=raining || typhoonChanged;
        if(started) {
            stormy=nextStormy;raining=nextRaining;typhoonRain=targetTyphoonRain;fromStorm=storm;fromRain=rain;age=0f;flashActive=typhoonChanged;
        }
        age=Math.min(DURATION,age+dt);
        float blend=ease((age-LEAD_SECONDS)/BLEND_SECONDS);
        if(age<DURATION) {
            storm=fromStorm+(targetStorm-fromStorm)*blend;
            rain=fromRain+(targetRain-fromRain)*blend;
        } else {
            float follow=1f-(float)Math.exp(-dt*3f);
            storm+=(targetStorm-storm)*follow;
            rain+=(targetRain-rain)*follow;
        }
        return typhoonChanged;
    }

    private static float ease(float value) {
        float t=Math.max(0f,Math.min(1f,value));
        return t*t*(3f-2f*t);
    }
}
