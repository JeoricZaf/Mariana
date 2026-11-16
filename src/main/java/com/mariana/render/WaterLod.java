package com.mariana.render;

import java.util.Locale;

public enum WaterLod {
    LOW(120), NORMAL(240), HIGH(254);

    /** Base water LOD band in metres at 100% LOD distance; the LOD setting scales it. */
    static final float NEAR = 20, FAR = 60;

    final int segments;

    WaterLod(int segments) {
        this.segments = segments;
    }

    public static WaterLod parse(String value) {
        if (value == null || value.isBlank()) return NORMAL;
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return NORMAL;
        }
    }
}
