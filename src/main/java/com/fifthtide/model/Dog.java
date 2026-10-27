package com.fifthtide.model;

/** A companion that gives timed, actionable alerts and a small balance assist. */
public final class Dog {
    private String alert = "";
    private float alertRemaining;
    private float spotCooldown;
    private float happyRemaining;

    public float happyRemaining() { return happyRemaining; }
    boolean pet() {
        if (happyRemaining > 1f) return false;
        happyRemaining = 3f;
        return true;
    }
    private int spottedSpotId = -1;

    public String alert() { return alert; }
    public float alertRemaining() { return alertRemaining; }
    public int spottedSpotId() { return spottedSpotId; }
    public float balanceAssist() { return .10f; }

    void update(float dt) {
        happyRemaining = Math.max(0f, happyRemaining - dt);
        alertRemaining = Math.max(0f, alertRemaining - dt);
        spotCooldown = Math.max(0f, spotCooldown - dt);
        if (alertRemaining == 0f) { alert = ""; spottedSpotId = -1; }
    }
    void warn(String message) {
        alert = "Bantay barks: " + message;
        alertRemaining = 6f;
        spotCooldown = 12f;
        spottedSpotId = -1;
    }
    void spot(int id, float x, float z) {
        if (spotCooldown > 0f || alertRemaining > 0f) return;
        String side = z < -7f ? "off the bow" : x < 0f ? "on the port side" : "on the starboard side";
        alert = "Bantay spots a shoal " + side + ".";
        alertRemaining = 5f;
        spotCooldown = 13f;
        spottedSpotId = id;
    }
    void reset() { happyRemaining = 0f; alert = ""; alertRemaining = 0f; spotCooldown = 4f; spottedSpotId = -1; }
}
