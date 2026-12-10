package com.mariana.model;

/**
 * Carlo holding an Artifact close to his eyes and turning it over. Pure state: which Artifact he holds, how far it
 * is turned and how close he has brought it. Input moves the targets; {@link #update} eases the shown values toward
 * them so the Artifact has a little weight in his hands.
 *
 * <p>Signs follow the screen, as if Carlo's hand follows the mouse: dragging right turns the Artifact's front to
 * the right (yaw up), dragging down tips its top toward him (pitch up). Yaw is unbounded, so he can turn it all the
 * way round to see its back; pitch stops at {@value #MAX_PITCH} degrees either way.
 */
public final class ArtifactInspection {
    /** Seconds the Artifact takes to come up to Carlo's eyes. */
    public static final float OPEN_SECONDS = .22f;
    /** Pitch limits, in degrees. */
    public static final float MIN_PITCH = -75f, MAX_PITCH = 75f;
    /** Zoom limits: 1 frames the whole Artifact, higher brings it closer. */
    public static final float MIN_ZOOM = .65f, MAX_ZOOM = 2.75f;
    /** Degrees turned per pixel of mouse drag. */
    public static final float DEGREES_PER_PIXEL = .4f;
    /** Degrees turned per second while a rotate key is held fully. */
    public static final float KEY_DEGREES_PER_SECOND = 150f;
    /** How fast the shown turn and zoom close on their targets, per second (exponential). */
    public static final float TURN_RATE = 13f, ZOOM_RATE = 11f;
    /** How dark the world behind the held Artifact gets once it is fully up, for the HUD. */
    public static final float BACKDROP = .55f;

    private boolean active;
    private String artifactId = "", title = "";
    private float open;
    private float yaw, pitch, zoom = 1f;
    private float targetYaw, targetPitch, targetZoom = 1f;

    /** Picks up an Artifact Carlo can inspect. Returns false, and changes nothing, for any other Artifact. */
    public boolean open(Artifact artifact) {
        if (artifact == null || !artifact.inspectable()) return false;
        return open(artifact.id(), artifact.title());
    }

    /**
     * Picks up the Artifact with this id, shown under this title (its configured title when blank). Returns false,
     * and changes nothing, unless the id is an Artifact Carlo can inspect.
     */
    public boolean open(String artifactId, String title) {
        if (artifactId == null || !Artifact.ids().contains(artifactId) || !Artifact.inspectable(artifactId)) return false;
        this.artifactId = artifactId;
        this.title = title == null || title.isBlank() ? Artifact.title(artifactId) : title;
        active = true;
        open = 0;
        yaw = pitch = targetYaw = targetPitch = 0;
        zoom = targetZoom = 1f;
        return true;
    }

    /** Puts the Artifact down. */
    public void close() {
        active = false;
        artifactId = "";
        title = "";
        open = 0;
        yaw = pitch = targetYaw = targetPitch = 0;
        zoom = targetZoom = 1f;
    }

    /** Turns the Artifact by a mouse drag, in screen pixels (x right, y down). */
    public void drag(float deltaX, float deltaY) {
        if (!active || !Float.isFinite(deltaX) || !Float.isFinite(deltaY)) return;
        targetYaw += deltaX * DEGREES_PER_PIXEL;
        targetPitch = clamp(targetPitch + deltaY * DEGREES_PER_PIXEL, MIN_PITCH, MAX_PITCH);
    }

    /**
     * Turns the Artifact from held keys. Each input runs from -1 to 1 with the same signs as {@link #drag}:
     * yaw +1 is like dragging right, pitch +1 like dragging down (so the Up key or W should pass pitch -1).
     */
    public void rotateKeys(float yawInput, float pitchInput, float dt) {
        if (!active || !(dt > 0) || !Float.isFinite(yawInput) || !Float.isFinite(pitchInput)) return;
        float step = KEY_DEGREES_PER_SECOND * Math.min(dt, .1f);
        targetYaw += clamp(yawInput, -1, 1) * step;
        targetPitch = clamp(targetPitch + clamp(pitchInput, -1, 1) * step, MIN_PITCH, MAX_PITCH);
    }

    /**
     * Brings the Artifact closer (positive) or moves it back (negative). The change is proportional, so each
     * mouse-wheel notch feels the same at every distance: a delta of .15 is about 16% closer.
     */
    public void zoomBy(float delta) {
        if (!active || !Float.isFinite(delta)) return;
        targetZoom = clamp(targetZoom * (float) Math.exp(clamp(delta, -10, 10)), MIN_ZOOM, MAX_ZOOM);
    }

    /** Turns the Artifact back to face Carlo at the usual distance, by the shortest way round. */
    public void resetView() {
        if (!active) return;
        float turns = Math.round(yaw / 360f) * 360f;
        yaw -= turns;
        targetYaw = 0;
        targetPitch = 0;
        targetZoom = 1f;
    }

    /** Advances the pick-up and eases the shown turn and zoom toward their targets. */
    public void update(float dt) {
        if (!active || !(dt > 0)) return;
        dt = Math.min(dt, .25f);
        open = Math.min(1f, open + dt / OPEN_SECONDS);
        float turn = 1f - (float) Math.exp(-TURN_RATE * dt), near = 1f - (float) Math.exp(-ZOOM_RATE * dt);
        yaw = settle(yaw + (targetYaw - yaw) * turn, targetYaw, .001f);
        pitch = settle(pitch + (targetPitch - pitch) * turn, targetPitch, .001f);
        zoom = settle(zoom + (targetZoom - zoom) * near, targetZoom, .00001f);
        // Keep yaw small over a long look without changing what is shown.
        if (Math.abs(yaw) > 3600f && Math.abs(targetYaw) > 3600f) {
            float turns = Math.round(yaw / 360f) * 360f;
            yaw -= turns;
            targetYaw -= turns;
        }
    }

    public boolean active() { return active; }
    public String artifactId() { return artifactId; }
    public String title() { return title; }
    /** How far the Artifact has come up to Carlo's eyes, eased from 0 to 1. */
    public float openProgress() { return open * open * (3f - 2f * open); }
    /** How dark the HUD should make the world behind the held Artifact, from 0 to {@value #BACKDROP}. */
    public float backdrop() { return active ? BACKDROP * openProgress() : 0f; }
    /** Shown turn about the screen's vertical axis, in degrees; unbounded. */
    public float yaw() { return yaw; }
    /** Shown tip about the screen's horizontal axis, in degrees. */
    public float pitch() { return pitch; }
    public float zoom() { return zoom; }
    public float targetYaw() { return targetYaw; }
    public float targetPitch() { return targetPitch; }
    public float targetZoom() { return targetZoom; }

    private static float settle(float value, float target, float epsilon) {
        return Math.abs(target - value) < epsilon ? target : value;
    }

    private static float clamp(float value, float min, float max) { return Math.max(min, Math.min(max, value)); }
}
