package com.fifthtide.model;

/** A read-only presentation snapshot; callers cannot mutate live spots. */
public record SpotView(int id, float x, float z, float lifeFraction, boolean locked) {}
