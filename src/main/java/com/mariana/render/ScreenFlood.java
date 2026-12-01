package com.mariana.render;

/** Smoothed presentation of water rising over the lower half of the player's view. */
public final class ScreenFlood {
    private float level;

    public float level() { return level; }
    public void reset() { level=0f; }

    public void update(float flood,float dt) {
        if(!Float.isFinite(flood)||!Float.isFinite(dt)||dt<=0f)return;
        float target=Math.max(0f,Math.min(1f,(flood-.75f)/.25f));
        float step=.5f*dt;
        level+=Math.max(-step,Math.min(step,target-level));
    }
}
