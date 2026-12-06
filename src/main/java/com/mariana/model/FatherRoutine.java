package com.mariana.model;

import java.util.ArrayDeque;
import java.util.Random;

/**
 * Day 1's father on the bangka: where he stands on the cockpit floor, which way he faces and which clip his body plays.
 * He keeps busy in the bow bay between talks: looks out ahead, crouches to check the bow, kneels at the floorboards,
 * looks over the side, and comes back to watch the child fish. The bay runs from under the boarding plank to the
 * bamboo crossbeam that spans the cockpit at thigh height, so he never walks through the beam, and the floor is one
 * plank-walk wide, so he never passes the child: he gives way when the child comes forward. He stops for speeches and gestures, turns to
 * face whoever he talks to, and turns to watch the float when a fish comes.
 * Headings are degrees about +Y in boat space; 0 faces +Z (aft, toward the engine), 180 faces the bow.
 */
public final class FatherRoutine {
    /** Every body clip he plays. Lengths are the retargeted Mesh2Motion clips, checked against the model by tests. */
    public enum Clip {
        STAND("idle-a", 3.0667f, true, 0), TALK("idle-talking", 3.6333f, true, 0), WALK("walk", 1.6333f, true, 0),
        TURN_LEFT("turn-left-90", 2f, false, 90), TURN_RIGHT("turn-right-90", 2f, false, -90),
        TURN_AROUND("turn-left-180", 2.4667f, false, 180),
        CROUCH("farm-plantseed", 2.7333f, false, 0), KNEEL("fixing-kneeling", 6.4667f, false, 0),
        THUMBS("yes", 2.4667f, false, 0), NOD("head-nod", .8f, false, 0), EASY("reject", 3.7f, false, 0),
        SHRUG("confused", 2.8333f, false, 0), CLAP("clapping", 1.4667f, false, 0),
        CAST("fishing-cast", 2.9333f, false, 0), REEL("fishing-reel", 1.4333f, false, 0),
        SIT("sitting-idle", 2.0333f, true, 0);

        public final String id;
        public final float seconds;
        public final boolean loops;
        /** Degrees the clip turns him (counter-clockwise from above), 0 for clips that keep his facing. */
        public final int turn;

        Clip(String id, float seconds, boolean loops, int turn) {
            this.id = id; this.seconds = seconds; this.loops = loops; this.turn = turn;
        }

        public static Clip of(String id) {
            for (Clip clip : values()) if (clip.id.equals(id)) return clip;
            return null;
        }
        public boolean gesture() { return ordinal() >= THUMBS.ordinal() && this != SIT; }
    }

    /**
     * Where his feet may stand. The boarding plank overhangs the floor from z -2.78 at .71-.89 m, and the bamboo
     * crossbeam spans the cockpit at z -1.26..-1.14 at .47-.59 m (boat.blend's spar 3). Measured on the skinned mesh
     * through every clip: standing, walking and turning clear the plank from BOW_Z, a stride's knee clears the beam
     * up to AFT_Z, and bending over to crouch or kneel toward the bow clears the plank from CHORE_Z.
     */
    public static final float BOW_Z = -2.32f, AFT_Z = -1.62f, START_Z = AFT_Z, CHORE_Z = -2.10f;
    /** He keeps about this far forward of the child, and the child can't come closer than CONTACT. */
    public static final float GAP = 1.05f, CONTACT = .62f;
    /** Floor speed that matches the walk clip's stride, so his planted foot stays put. */
    public static final float WALK_SPEED = .73f;
    /** He gathers speed as the walk clip blends in, so the blended stride and the floor move together. */
    static final float WALK_EASE = .3f;
    /**
     * Seconds into the walk cycle a walk starts, so it steps off from the end of a turn and, over the bow bay's
     * length, lands close to the standing stance: measured from the clip's ball-of-foot positions.
     */
    public static final float WALK_FROM = .4f;
    /** Shorter moves are skipped rather than shuffled. */
    static final float SHORTEST_WALK = .45f;
    /** A turn starts only when the one he faces is this far off his heading: his head covers the rest. */
    private static final float TURN_AT = 100f;
    /** Gestures are dropped if he can't start them this soon after the line asks for them (time for one turn). */
    private static final float GESTURE_WAIT = 3.2f;
    /** After turning to answer someone he waits at least this long before starting a chore. */
    private static final float SETTLE = 5f;

    private enum Kind { FACE, WALK, DO, HOLD }
    private record Step(Kind kind, float x, float z, float heading, Clip clip, float seconds) {}

    private final ArrayDeque<Step> plan = new ArrayDeque<>();
    private final Random random;
    private final long seed;
    private Step walkStep;
    private float x, z = START_Z, heading;
    private Clip clip = Clip.STAND;
    private float clipTime, holdLeft, idle;
    private int clips, seenActs = -1, lastErrand = -1;
    private Clip pendingGesture;
    private float pendingAge;
    private boolean attentive, speaking, lookout;
    private GameSession seen;
    private GameSession.Phase lastPhase;

    public FatherRoutine() { this(11); }
    public FatherRoutine(long seed) { this.seed = seed; random = new Random(seed); reset(); }

    /** Back to the start of the day: standing just forward of the child, facing aft toward them. */
    public void reset() {
        plan.clear();
        random.setSeed(seed);
        x = 0; z = START_Z; heading = 0;
        walkStep = null;
        play(Clip.STAND);
        holdLeft = 0; idle = 3f; lastErrand = -1; pendingGesture = null; seenActs = -1; lookout = false;
    }

    public float x() { return x; }
    public float z() { return z; }
    public float heading() { return heading; }
    public Clip clip() { return clip; }
    /** Seconds into the current clip (a walk starts at WALK_FROM), and how many clips have started. */
    public float clipTime() { return clipTime; }
    public int clips() { return clips; }
    /** How much his head follows the gaze target: a chore or a turn leaves the head to the clip. */
    public float gazeWeight() {
        return switch (clip) {
            case STAND, TALK, SIT -> 1f;
            case WALK -> .45f;
            case THUMBS, NOD, EASY, SHRUG, CLAP, REEL -> .8f;
            default -> 0f;
        };
    }
    /** True when he looks where he is going or out ahead, rather than where the voice's gaze says. */
    public boolean ownGaze() { return !speaking && !attentive && (clip == Clip.WALK || lookout); }
    /** What the renderer needs for one frame. */
    public record Pose(float x, float z, float heading, Clip clip, float clipTime, int clips, float gazeWeight,
                       boolean ownGaze) {}
    public Pose pose() { return new Pose(x, z, heading, clip, clipTime, clips, gazeWeight(), ownGaze()); }
    /** Roughly how high his eyes are above the floor: lower while he crouches or kneels. */
    public float eyeHeight() { return clip == Clip.CROUCH || clip == Clip.KNEEL ? .95f : 1.55f; }
    /** The child can't walk into him: the smallest z the child's feet may reach. */
    public float childLimitZ() { return z + CONTACT; }

    /** Follows the Day 1 session and his voice; the child's boat-space floor position bounds where he can go. */
    public void update(float dt, GameSession session, FatherVoice voice, float childX, float childZ) {
        GameSession.Phase phase = session.phase();
        if (session != seen || phase == GameSession.Phase.STORY && lastPhase != GameSession.Phase.STORY) {
            seen = session;
            reset();
        }
        lastPhase = phase;
        if (phase != GameSession.Phase.PLAYING) return;
        FishingView fishing = session.fishing();
        FishingState state = fishing.state();
        boolean fish = state == FishingState.APPROACH || state == FishingState.BITE || state == FishingState.HOOKED;
        boolean leaking = session.hazards().stream().anyMatch(h -> h.type() == Hazard.Type.LEAK);
        float tx = childX, tz = childZ;
        boolean turnFor = true;
        switch (voice.gaze()) {
            case FLOAT -> { tx = fishing.baitX(); tz = fishing.baitZ(); }
            case LEAK -> {
                var leak = session.hazards().stream().filter(h -> h.type() == Hazard.Type.LEAK).findFirst();
                if (leak.isPresent()) { tx = leak.get().x(); tz = leak.get().z(); }
            }
            case SEA -> turnFor = false;
            case CHILD -> { }
        }
        // A leak, like a fish, keeps him off his chores: he watches the child deal with it.
        update(dt, childZ, tx, tz, turnFor && (voice.speaking() || fish), fish || leaking, voice.speaking(), voice.act(),
            voice.acts());
    }

    /**
     * @param face true when he should turn toward (targetX, targetZ); @param attentive a fish or a leak: no chores
     * @param act the voice's acting clip id and its counter: a new count asks for that gesture
     */
    void update(float dt, float childZ, float targetX, float targetZ, boolean face, boolean attentive, boolean speaking,
                String act, int acts) {
        if (!(dt > 0)) return;
        this.speaking = speaking;
        this.attentive = attentive;
        if (acts != seenActs) {
            Clip asked = seenActs >= 0 ? Clip.of(act) : null;
            pendingGesture = asked != null && asked.gesture() ? asked : null;
            pendingAge = 0;
            seenActs = acts;
        }
        if (pendingGesture != null && (pendingAge += dt) > GESTURE_WAIT) pendingGesture = null;
        clipTime += dt;
        float limit = childZ - CONTACT;
        switch (clip) {
            case WALK -> walk(dt, limit);
            case TURN_LEFT, TURN_RIGHT, TURN_AROUND -> {
                if (clipTime >= clip.seconds) { heading = wrap(heading + clip.turn); next(); }
            }
            default -> {
                if (!clip.loops && clipTime >= clip.seconds) next();
                else if (clip.loops && holdLeft > 0 && (holdLeft -= dt) <= 0) { lookout = false; next(); }
            }
        }
        z = Math.min(z, Math.min(AFT_Z, Math.max(BOW_Z, limit))); // never in the beam or the child
        if (clip == Clip.STAND || clip == Clip.TALK || clip == Clip.WALK) react(childZ, targetX, targetZ, face);
        if (clip == Clip.STAND || clip == Clip.TALK) {
            boolean free = !speaking && !attentive && pendingGesture == null;
            if (free && plan.isEmpty() && holdLeft <= 0 && (idle -= dt) <= 0) errand(childZ);
            Clip rest = speaking ? Clip.TALK : Clip.STAND;
            if ((clip == Clip.STAND || clip == Clip.TALK) && clip != rest) {
                float left = holdLeft;
                play(rest);
                holdLeft = left;
            }
        }
    }

    // ------------------------------------------------------------------ steps

    /** Speeches, gestures, a fish and a child stepping close all come before chores. */
    private void react(float childZ, float targetX, float targetZ, boolean face) {
        boolean forward = clip == Clip.WALK && walkStep != null && walkStep.z() < z;
        if (childZ - z < GAP - .2f && z - BOW_Z >= SHORTEST_WALK && !forward) {
            plan.clear();
            lookout = false;
            goTo(0, BOW_Z);
            next();
            return;
        }
        if (!(face || pendingGesture != null)) return;
        if (clip == Clip.WALK) stand(); // stop where he is
        plan.clear();
        lookout = false;
        holdLeft = 0;
        float want = bearing(targetX - x, targetZ - z);
        if (face && Math.abs(wrap(want - heading)) > TURN_AT) {
            idle = Math.max(idle, SETTLE); // having turned to someone, he stays with them a while
            face(quantize(want));
            next();
            return;
        }
        if (pendingGesture != null) {
            play(pendingGesture);
            pendingGesture = null;
            return;
        }
        idle = Math.max(idle, 2f);
    }

    /** Picks his next chore, never the same one twice running. */
    private void errand(float childZ) {
        float front = childZ - AFT_Z >= GAP ? AFT_Z : BOW_Z; // back to the beam, unless the child stands there
        boolean room = z >= CHORE_Z - 1e-3f; // under the plank's edge there is no room to bend over
        int choice;
        do choice = random.nextInt(5); while (choice == lastErrand || !room && (choice == 1 || choice == 2));
        lastErrand = choice;
        switch (choice) {
            case 0 -> { goTo(0, BOW_Z); face(180); hold(Clip.STAND, 4f + random.nextFloat() * 4f, true); }
            case 1 -> { face(180); doClip(Clip.CROUCH); }
            case 2 -> { face(180); doClip(Clip.KNEEL); }
            case 3 -> { face(random.nextBoolean() ? 90 : -90); hold(Clip.STAND, 4f + random.nextFloat() * 3f, true); }
            default -> { goTo(0, front); face(0); hold(Clip.STAND, 5f + random.nextFloat() * 4f); }
        }
        idle = 1f + random.nextFloat() * 2f;
        next();
    }

    /** Walks to z facing the way he walks. */
    private void goTo(float tx, float tz) {
        if (Math.abs(tz - z) < SHORTEST_WALK) return;
        float walkHeading = tz < z ? 180 : 0;
        face(walkHeading);
        plan.add(new Step(Kind.WALK, tx, tz, walkHeading, Clip.WALK, 0));
    }
    private void face(float to) { plan.add(new Step(Kind.FACE, 0, 0, to, null, 0)); }
    private void doClip(Clip c) { plan.add(new Step(Kind.DO, 0, 0, 0, c, c.seconds)); }
    private void hold(Clip c, float seconds) { hold(c, seconds, false); }
    /** Stands a while; a lookout looks out ahead rather than at the child. */
    private void hold(Clip c, float seconds, boolean lookout) {
        plan.add(new Step(Kind.HOLD, lookout ? 1 : 0, 0, 0, c, seconds));
    }

    private void next() {
        lookout = false;
        while (!plan.isEmpty()) {
            Step step = plan.poll();
            switch (step.kind()) {
                case FACE -> {
                    float turn = wrap(step.heading() - heading);
                    if (Math.abs(turn) < 1) continue;
                    play(Math.abs(turn) > 135 ? Clip.TURN_AROUND : turn > 0 ? Clip.TURN_LEFT : Clip.TURN_RIGHT);
                    return;
                }
                case WALK -> { walkStep = step; play(Clip.WALK); return; }
                case DO -> { play(step.clip()); return; }
                case HOLD -> { play(step.clip()); holdLeft = step.seconds(); lookout = step.x() != 0; return; }
            }
        }
        stand();
    }

    private void stand() {
        walkStep = null;
        holdLeft = 0;
        Clip rest = speaking ? Clip.TALK : Clip.STAND;
        if (clip != rest) play(rest);
    }

    private void walk(float dt, float limit) {
        if (walkStep == null) { next(); return; }
        float tz = walkStep.z(), tx = walkStep.x();
        if (tz > z) tz = Math.min(tz, Math.min(AFT_Z, Math.max(BOW_Z, limit - (GAP - CONTACT))));
        float dz = tz - z, step = WALK_SPEED * Math.min(1f, (clipTime - WALK_FROM) / WALK_EASE) * dt;
        boolean ahead = Math.abs(wrap(heading)) < 90; // facing aft walks toward +z
        if (Math.abs(dz) <= step || dz != 0 && (dz > 0) != ahead) {
            if ((dz > 0) == ahead) { z = tz; x = tx; }
            walkStep = null;
            next();
            return;
        }
        x += (tx - x) * step / Math.abs(dz);
        z += Math.signum(dz) * step;
    }

    private void play(Clip next) {
        clip = next;
        clipTime = next == Clip.WALK ? WALK_FROM : 0;
        clips++;
    }

    static float bearing(float dx, float dz) { return (float)Math.toDegrees(Math.atan2(dx, dz)); }
    static float quantize(float degrees) { return wrap(Math.round(degrees / 90f) * 90f); }
    static float wrap(float degrees) {
        float d = (degrees + 180f) % 360f;
        if (d < 0) d += 360f;
        return d - 180f;
    }
}
