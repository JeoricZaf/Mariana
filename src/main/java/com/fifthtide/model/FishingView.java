package com.fifthtide.model;

/** Immutable snapshot of the actual bait and identified fish. Range is meters; timers are seconds. */
public record FishingView(FishingState state,float charge,float castProgress,float baitX,float baitZ,int fishId,
                          Fish.Species species,float biteSeconds,float tension,float pull,float distance,String feedback) { }
