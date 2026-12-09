package com.mariana.model;

/** Immutable snapshot of the actual bait and identified fish. Range is meters; timers are seconds; grams is the hooked fish's weight, 0 when none. */
public record FishingView(FishingState state,float charge,float castProgress,float baitX,float baitZ,int fishId,
                          Fish.Species species,float biteSeconds,float tension,float pull,float distance,String feedback,
                          FishingChallenge.View challenge,float fightSeconds,Outcome outcome,int outcomes,
                          int grams) {
    public enum Outcome { NONE, BAD_AIM, SHORT, NO_BITE, MISSED, BROKE, SLACK, LANDED }
}
