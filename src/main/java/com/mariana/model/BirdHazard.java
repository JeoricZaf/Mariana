package com.mariana.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** An overhead bird circles the catch bucket, lands, steals fish, then leaves. */
public final class BirdHazard extends Hazard {
    public enum Phase { CIRCLING, LANDED, DEPARTING }
    public record View(int id, Phase phase, float x, float y, float z, float yaw,
                       List<Fish.Species> stolenFish, float phaseTimeRemaining, int shooPresses) {
        public View { stolenFish = List.copyOf(stolenFish); }
    }

    private static final float CIRCLE_RADIUS = 2.85f;
    private static final float HEIGHT = 3.4f;
    // The bucket rim is .565 m above its base and the feet sit below the model origin.
    private static final float PERCH_HEIGHT = BoatDeck.CATCH_BUCKET_Y + .64f;
    private final Random random;
    private final float circleStart;
    private final float circleDuration;
    private final float landingDuration;
    private final float landingX, landingZ;
    private final float departureDuration = 2.2f;
    private final List<Fish.Species> stolenFish = new ArrayList<>();
    private Phase phase = Phase.CIRCLING;
    private float phaseElapsed;
    private float x, y = HEIGHT, z, yaw;
    private int shooPresses;

    BirdHazard(int id, Random random, int slot) {
        super(id, Type.BIRD, BoatDeck.CATCH_BUCKET_X, BoatDeck.CATCH_BUCKET_Z);
        this.random = random;
        circleStart = random.nextFloat() * (float)(Math.PI * 2);
        circleDuration = 3.5f + random.nextFloat() * 2.5f;
        landingDuration = 5f + random.nextFloat() * 5f;
        landingX = BoatDeck.CATCH_BUCKET_X + (slot % 2 == 0 ? -.27f : .27f);
        landingZ = BoatDeck.CATCH_BUCKET_Z + (slot == 2 ? -.22f : .22f);
        updatePosition();
    }

    @Override public float severity() { return phase == Phase.LANDED ? 1f : phase == Phase.CIRCLING ? .25f : 0f; }
    @Override public float progress() {
        return switch (phase) {
            case CIRCLING -> Math.min(1f, phaseElapsed / circleDuration);
            case LANDED -> Math.min(1f, phaseElapsed / landingDuration);
            case DEPARTING -> Math.min(1f, phaseElapsed / departureDuration);
        };
    }
    @Override public float timeRemaining() { return phaseTimeRemaining(); }

    public Phase phase() { return phase; }
    public float phaseTimeRemaining() {
        return Math.max(0f, switch (phase) {
            case CIRCLING -> circleDuration - phaseElapsed;
            case LANDED -> landingDuration - phaseElapsed;
            case DEPARTING -> departureDuration - phaseElapsed;
        });
    }
    public List<Fish.Species> stolenFish() { return List.copyOf(stolenFish); }
    public View birdView() { return new View(id(), phase, x, y, z, yaw, stolenFish, phaseTimeRemaining(), shooPresses); }

    @Override void update(float dt, HazardContext context, boolean braced) {
        if (resolved()) return;
        phaseElapsed += dt;
        switch (phase) {
            case CIRCLING -> {
                updatePosition();
                if (phaseElapsed >= circleDuration) {
                    phase = Phase.LANDED;
                    phaseElapsed = 0f;
                    x = landingX;
                    y = PERCH_HEIGHT;
                    z = landingZ;
                    yaw = (float)Math.toDegrees(Math.atan2(BoatDeck.CATCH_BUCKET_X - landingX,
                        landingZ - BoatDeck.CATCH_BUCKET_Z));
                    context.announce("A hungry bird landed by your catch! Shoo it before it takes fish.");
                }
            }
            case LANDED -> {
                x = landingX;
                y = PERCH_HEIGHT;
                z = landingZ;
                if (phaseElapsed >= landingDuration) {
                    stolenFish.addAll(context.stealCatch(random.nextInt(3) == 0 ? 2 : 1));
                    phase = Phase.DEPARTING;
                    phaseElapsed = 0f;
                    context.announce(stolenFish.isEmpty() ? "The bird found no fish and flew away."
                        : "The bird took " + stolenFish.size() + " fish and flew away.");
                }
            }
            case DEPARTING -> {
                updatePosition();
                float lift = Math.min(1f, phaseElapsed / departureDuration);
                y = PERCH_HEIGHT + (HEIGHT - PERCH_HEIGHT) * lift + 1.5f * lift;
                if (phaseElapsed >= departureDuration) resolve();
            }
        }
    }

    /** Each accepted press advances the landed bird; the second starts its safe departure. */
    boolean pressShoo() {
        if (resolved() || phase != Phase.LANDED || shooPresses >= 2) return false;
        shooPresses++;
        if (shooPresses == 2) {
            phase = Phase.DEPARTING;
            phaseElapsed = 0f;
        }
        return true;
    }

    private void updatePosition() {
        float angle = circleStart + Math.min(1f, phaseElapsed / circleDuration) * (float)(Math.PI * 2);
        float radius = phase == Phase.DEPARTING ? phaseElapsed * 1.2f : CIRCLE_RADIUS;
        if (phase == Phase.DEPARTING) {
            x = landingX + (float)Math.cos(circleStart) * radius;
            z = landingZ + (float)Math.sin(circleStart) * radius;
        } else {
            x = BoatDeck.CATCH_BUCKET_X + (float)Math.cos(angle) * radius;
            z = BoatDeck.CATCH_BUCKET_Z - 2.1f + (float)Math.sin(angle) * radius;
        }
        float headingX = phase == Phase.DEPARTING ? (float)Math.cos(circleStart) : -(float)Math.sin(angle);
        float headingZ = phase == Phase.DEPARTING ? (float)Math.sin(circleStart) : (float)Math.cos(angle);
        yaw = (float)Math.toDegrees(Math.atan2(headingX, -headingZ));
    }
}
