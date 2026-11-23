package com.mariana.model;

/** Immutable snapshot of the actual bait and identified fish. Range is meters; timers are seconds. */
public record FishingView(FishingState state,float charge,float castProgress,float baitX,float baitZ,int fishId,
                          Fish.Species species,float biteSeconds,float tension,float pull,float distance,String feedback,
                          FishingChallenge.View challenge,float fightSeconds,Outcome outcome,int outcomes) {
    /** How the last cast ended; {@code outcomes} counts endings so repeats are visible. */
    public enum Outcome { NONE, BAD_AIM, SHORT, NO_BITE, MISSED, BROKE, SLACK, LANDED }
}
