package com.fifthtide.render;

import java.util.Locale;

/** Rendering detail only; the wave simulation keeps its fixed resolution. */
public enum WaterLod {
    LOW(120, 10, 30), NORMAL(240, 20, 60), HIGH(254, 40, 120);

    final int segments;
    final float near, far;

    WaterLod(int segments, float near, float far) {
        this.segments = segments;
        this.near = near;
        this.far = far;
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
