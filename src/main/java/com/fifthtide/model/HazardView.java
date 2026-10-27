package com.fifthtide.model;

public record HazardView(int id, Hazard.Type type, float x, float z,
                         float severity, float progress, float timeRemaining) {}
