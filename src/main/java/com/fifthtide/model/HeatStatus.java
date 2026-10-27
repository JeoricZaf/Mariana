package com.fifthtide.model;

public final class HeatStatus extends StatusEffect {
    @Override public String name() { return "Heat exposure"; }
    void expose(float amount) { increase(amount); }
    void cool(float dt, boolean inShade, BoatRoof roof) {
        if (fatal()) return; // A fatal transition belongs to retry, not a subsequent cooling tick.
        decrease(dt * (inShade ? roof.coolingPerSecond() : .55f));
    }
}
