package com.fifthtide.model;

/** Mouth position in ocean X/Z; identity persists from swimming through contact and landing. */
public record FishView(int id,Fish.Species species,float x,float z,float heading,Activity activity) {
    public enum Activity { SWIMMING, APPROACHING, BITING, HOOKED }
}
