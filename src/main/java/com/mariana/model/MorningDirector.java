package com.mariana.model;

import java.util.List;

import com.mariana.model.AshoreDirector.Spot;
import com.mariana.model.VillageLayout.Point;

/** Day 1's walk to the bangka. Its progress lasts until Carlo heads out to sea. */
public final class MorningDirector {
    public static final Point FATHER_AT_SHORE = new Point(VillageLayout.LANDING.x() + .45f, VillageLayout.LANDING.z());
    public static final float BUCKET_X = 2.98f, BUCKET_Z = -4.53f;
    private static final String WAKE = "morning-wake", SHORE = "morning-shore";
    private static final float FATHER_EXIT_SECONDS = 3.6f;

    private final StoryRunner story;
    private final List<Spot> spots;
    private float sceneTime, beatTime, fatherExitTime;

    MorningDirector(StoryRunner story, List<Spot> spots) {
        this.story = story;
        this.spots = spots;
        story.fire(WAKE);
    }

    public Spot nearbySpot(Point position) {
        if (cutsceneActive() || story.kind() != null || !AshoreDirector.indoors(position)
                || AshoreDirector.houseX(position) > HousePlan.Room.LIVING.area.right()) return null;
        Spot closest = null;
        double reach = AshoreDirector.SPOT_REACH;
        for (Spot spot : spots) {
            Point at = spot.world();
            double distance = Math.hypot(at.x() - position.x(), at.z() - position.z());
            if (distance <= reach && story.hasUnfiredSceneFor(spot.trigger())) {
                closest = spot;
                reach = distance;
            }
        }
        return closest;
    }

    public boolean useSpot(Point position) {
        Spot spot = nearbySpot(position);
        if (spot == null) return false;
        start(spot.trigger());
        return true;
    }

    public Point useFrontDoor(Point position) {
        Point destination = AshoreDirector.frontDoorDestination(position);
        if (destination == null || cutsceneActive()) return null;
        Spot missing = firstMissingSpot();
        if (AshoreDirector.indoors(position) && missing != null) {
            story.repeatMonologue("door-" + missing.id());
            return null;
        }
        return destination;
    }

    private Spot firstMissingSpot() {
        for (Spot spot : spots) {
            if (story.cutsceneFor(spot.trigger()) && !story.anyCompletedFor(spot.trigger()))
                return spot;
        }
        return null;
    }

    public boolean meetAtShore(Point position) {
        if (cutsceneActive() || story.kind() != null || firstMissingSpot() != null || story.completed(SHORE)
                || !position.near(FATHER_AT_SHORE, VillageLayout.REACH)) return false;
        start(SHORE);
        return true;
    }

    private void start(String trigger) {
        sceneTime = beatTime = 0;
        story.fire(trigger);
    }

    public boolean cutsceneActive() { return !scene().isEmpty(); }
    public String scene() {
        if (story.cutsceneActive()) return story.sceneId();
        return fatherLeaving() ? WAKE : "";
    }

    public boolean fatherLeaving() { return story.completed(WAKE) && fatherExitTime < FATHER_EXIT_SECONDS; }
    public float fatherExitProgress() { return fatherExitTime / FATHER_EXIT_SECONDS; }
    public float sceneTime() { return sceneTime; }
    public boolean readyForSea() { return story.completed(SHORE); }
    public boolean bucketInKitchen() { return !story.completed("bucket"); }
    boolean speaking(NpcStaging.Cast cast) { return story.speaker().equalsIgnoreCase(cast.name()); }

    public void advance(float seconds) {
        if (!Float.isFinite(seconds) || seconds <= 0) return;
        while (story.cutsceneActive()) {
            float duration = 3.4f + story.line().length() * .09f;
            float step = Math.min(seconds, duration - beatTime);
            beatTime += step;
            sceneTime += step;
            seconds -= step;
            if (beatTime < duration) return;
            story.advanceLine();
            beatTime = 0;
        }
        if (fatherLeaving()) {
            float step = Math.min(seconds, FATHER_EXIT_SECONDS - fatherExitTime);
            fatherExitTime += step;
            seconds -= step;
        }
        story.update(seconds);
    }
}
