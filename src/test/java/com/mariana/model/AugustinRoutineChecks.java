package com.mariana.model;

import com.mariana.model.AugustinRoutine.Clip;
import java.util.EnumSet;
import java.util.Set;

final class AugustinRoutineChecks {
    private AugustinRoutineChecks() {}
    private static final float DT = 1 / 30f;

    /** Left alone, he moves between chores: walks, turns and works, and only slides while the walk clip plays. */
    static void keepsBusy() {
        AugustinRoutine dad = new AugustinRoutine(3);
        check(dad.z() == AugustinRoutine.START_Z && dad.heading() == 0 && dad.clip() == Clip.STAND,
            "He starts standing forward of the child, facing aft toward them");
        Set<Clip> played = EnumSet.noneOf(Clip.class);
        float walked = 0, heading = dad.heading(), lastTurn = -99;
        Clip clip = dad.clip();
        for (int i = 0; i < 30 * 240; i++) {
            float x = dad.x(), z = dad.z();
            dad.update(DT, .4f, .4f, .4f, false, false, false, "", 0);
            float moved = (float) Math.hypot(dad.x() - x, dad.z() - z);
            if (dad.clip().turn != 0 && clip.turn == 0) {
                check(i * DT - lastTurn >= 5.5f, "He doesn't spin from turn to turn: " + (i * DT - lastTurn) + " s apart");
                lastTurn = i * DT;
            }
            check(moved <= AugustinRoutine.WALK_SPEED * DT + 1e-4f, "He never moves faster than his stride");
            check(moved == 0 || dad.clip() == Clip.WALK || clip == Clip.WALK, "He only moves while walking, not " + dad.clip());
            walked += moved;
            if (dad.heading() != heading) {
                check(clip.turn != 0 && Math.abs(AugustinRoutine.wrap(dad.heading() - heading - clip.turn)) < 1e-3f,
                    "His heading changes only by the turn clip he just finished");
                check(Math.abs(dad.heading() % 90) < 1e-3f, "He faces along or across the boat");
            }
            check(dad.z() >= AugustinRoutine.BOW_Z - 1e-4f && dad.z() <= AugustinRoutine.AFT_Z + 1e-4f,
                "He stays in the bow bay, clear of the plank overhead and the crossbeam: " + dad.z());
            if (dad.clip() == Clip.CROUCH || dad.clip() == Clip.KNEEL)
                check(dad.z() >= AugustinRoutine.CHORE_Z - 1e-4f && Math.abs(dad.heading()) == 180,
                    "He bends over toward the bow only where his head clears the boarding plank: " + dad.z());
            heading = dad.heading();
            clip = dad.clip();
            played.add(clip);
        }
        check(walked > 3, "In four minutes he walks around, not just stands: " + walked + " m");
        check(played.containsAll(Set.of(Clip.WALK, Clip.CROUCH, Clip.KNEEL, Clip.TURN_AROUND)),
            "He walks, turns around, crouches and kneels at his chores: " + played);
        check(!played.contains(Clip.SIT), "He doesn't sit down at sea");
    }

    /** The deck is one plank wide: he gives way to the child and the child can't walk through him. */
    static void givesWay() {
        AugustinRoutine dad = new AugustinRoutine(5);
        float child = .4f;
        for (int i = 0; i < 30 * 60; i++) {
            if (i > 30 * 10) child = Math.max(dad.childLimitZ(), child - .9f * DT); // the child keeps walking forward
            dad.update(DT, child, 0, child, false, false, false, "", 0);
            check(child - dad.z() >= AugustinRoutine.CONTACT - 1e-4f, "He is never inside the child");
        }
        check(dad.z() < AugustinRoutine.BOW_Z + .1f, "Walked toward, he makes room up to the bow toward the bow: " + dad.z());
        check(Math.abs(dad.childLimitZ() - (dad.z() + AugustinRoutine.CONTACT)) < 1e-5f, "The child stops at arm's length");
    }

    /** Speaking to the child behind him, he turns to face them and talks; a gesture cue plays its clip. */
    static void facesWhoHeTalksTo() {
        AugustinRoutine dad = new AugustinRoutine(1);
        // Get him facing the bow first.
        for (int i = 0; i < 30 * 240 && Math.abs(dad.heading()) != 180; i++) dad.update(DT, .4f, .4f, .4f, false, false, false, "", 0);
        check(Math.abs(dad.heading()) == 180, "Some chore faces him toward the bow");
        while (dad.clip() != Clip.STAND && dad.clip() != Clip.WALK)
            dad.update(DT, .4f, 0, .4f, false, false, false, "", 0);
        for (int i = 0; i < 30 * 4; i++) dad.update(DT, .4f, 0, .4f, true, false, true, "", 0);
        check(dad.heading() == 0 && dad.clip() == Clip.STAND, "He turns around to talk to the child: " + dad.heading() + " " + dad.clip());
        dad.update(DT, .4f, 0, .4f, true, false, true, "", 0);
        dad.update(DT, .4f, 0, .4f, true, false, true, "clapping", 1);
        check(dad.clip() == Clip.CLAP, "A cue for a gesture plays it");
        for (int i = 0; i < 30 * 2; i++) dad.update(DT, .4f, 0, .4f, false, false, false, "clapping", 1);
        check(dad.clip() == Clip.STAND, "...and he settles back to standing");
        dad.update(DT, .4f, 0, .4f, false, false, false, "wink", 2);
        check(dad.clip() == Clip.STAND, "A cue with no body clip leaves him standing");
    }

    /** A fish on the way: he stops his chores and watches. */
    static void watchesTheFish() {
        AugustinRoutine dad = new AugustinRoutine(9);
        for (int i = 0; i < 30 * 60; i++) {
            dad.update(DT, .4f, 3, -3.5f, true, true, false, "", 0);
            check(dad.clip() != Clip.CROUCH && dad.clip() != Clip.KNEEL && dad.clip() != Clip.WALK,
                "With a fish near, he does no chores: " + dad.clip());
        }
        check(dad.heading() == 90, "He turns to face the float behind his shoulder: " + dad.heading());
    }

    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
}
