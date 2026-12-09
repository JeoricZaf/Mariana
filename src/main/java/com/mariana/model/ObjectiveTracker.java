package com.mariana.model;

import java.util.ArrayList;
import java.util.List;

/**
 * What the objective tracker lists right now: the day's goals for the Morning, at sea and Ashore.
 * Pure rules, no drawing. Only the Day 2 optional bangka upgrades entry carries a world waypoint.
 */
public final class ObjectiveTracker {
    public enum Part { MORNING, AT_SEA, ASHORE }

    /** One tracker line. A status line (Endless) has no tick box. */
    public record Objective(String text, boolean optional, boolean done, boolean status) {
        static Objective task(String text, boolean done) { return new Objective(text, false, done, false); }
        static Objective optional(String text, boolean done) { return new Objective(text, true, done, false); }
        static Objective status(String text) { return new Objective(text, false, false, true); }
    }

    /** A point in the village (world metres) the HUD marks on screen. */
    public record Waypoint(VillageLayout.Point at, String label) {}

    public record Snapshot(Part part, String heading, List<Objective> objectives, Waypoint waypoint) {
        public Snapshot { objectives = List.copyOf(objectives); }
        public boolean empty() { return objectives.isEmpty(); }
    }

    public static final String UPGRADES = "Check the bangka upgrades";
    public static final String UPGRADES_MARKER = "Bangka upgrades";
    /** The day the optional upgrades entry (and its waypoint) belongs to. */
    public static final int UPGRADES_DAY = 2;

    private ObjectiveTracker() {}

    /** The part of the day the session is in, or null when no tracker belongs on screen. */
    public static Part part(GameSession session) {
        if (session == null) return null;
        if (session.morning() != null) return Part.MORNING;
        if (session.phase() == GameSession.Phase.PLAYING) return Part.AT_SEA;
        if (session.phase() == GameSession.Phase.SHOP && session.ashore() != null && !session.endlessMode()) return Part.ASHORE;
        return null;
    }

    /**
     * @param position where Carlo stands (world metres); only Morning and Ashore read it.
     * @param upgradesSeen whether Carlo has already opened the bangka upgrades this evening.
     */
    public static Snapshot of(GameSession session, VillageLayout.Point position, boolean upgradesSeen) {
        Part part = part(session);
        if (part == null) return new Snapshot(null, "", List.of(), null);
        return switch (part) {
            case MORNING -> morning(session);
            case AT_SEA -> atSea(session);
            case ASHORE -> ashore(session, position, upgradesSeen);
        };
    }

    private static Snapshot morning(GameSession session) {
        MorningDirector morning = session.morning();
        StoryRunner story = session.story();
        List<Objective> lines = new ArrayList<>();
        boolean ready = true;
        for (AshoreDirector.Spot spot : morning.spots()) {
            if (!spot.required()) continue;
            boolean done = story.anyCompletedFor(spot.trigger());
            ready &= done;
            lines.add(Objective.task(spot.prompt(), done));
        }
        if (ready) lines.add(Objective.task(morning.withPapa() ? "Meet Papa at the shore" : "Walk down to the bangka", false));
        lines.add(Objective.status(tonight(session.need())));
        return new Snapshot(Part.MORNING, "Morning", lines, null);
    }

    /** What the household needs from today's catch, as the Morning shows it. */
    static String tonight(Household.Need need) {
        return "Tonight: " + Fish.weightLabel(need.foodGrams()) + " for the family"
            + (need.bills() > 0 ? "   /   bills PHP " + need.bills() : "");
    }

    private static Snapshot atSea(GameSession session) {
        List<Objective> lines = new ArrayList<>();
        if (session.endlessMode()) {
            lines.add(Objective.status("Catch  " + session.catchCount() + "   /   PHP " + session.catchValue()));
            return new Snapshot(Part.AT_SEA, "At sea", lines, null);
        }
        int target = session.need().foodGrams(), caught = session.catchGrams();
        boolean covered = session.provisionCovered();
        lines.add(Objective.task("Family provision  " + Fish.weightLabel(Math.min(caught, target)) + " / " + Fish.weightLabel(target), covered));
        if (session.need().bills() > 0)
            lines.add(Objective.status("Catch worth PHP " + session.catchValue() + "   /   bills PHP " + session.need().bills()));
        if (session.dayNumber() == 3 && !session.practiceMode())
            lines.add(Objective.optional("Tuna for Vincent", session.tunaCaughtOnDayThree()));
        if (session.dayNumber() == 4 && !session.practiceMode())
            lines.add(Objective.task("Catch the strange fish", session.strangeFishAboard()));
        if (covered && session.finishDayShortfall().isEmpty())
            lines.add(Objective.task("Head home when you're ready", false));
        return new Snapshot(Part.AT_SEA, "At sea", lines, null);
    }

    private static Snapshot ashore(GameSession session, VillageLayout.Point position, boolean upgradesSeen) {
        AshoreDirector home = session.ashore();
        StoryRunner story = session.story();
        boolean indoors = position != null && AshoreDirector.indoors(position);
        List<Objective> lines = new ArrayList<>();
        if (home.walkingHome()) {
            lines.add(Objective.task("Walk home with Papa", false));
        } else if (session.dayNumber() != 1 || home.dayOneFinished()) {
            boolean ready = true;
            List<Objective> spots = new ArrayList<>();
            for (AshoreDirector.Spot spot : home.spots()) {
                if (!spot.required()) continue;
                boolean done = !story.hasUnfiredSceneFor(spot.trigger());
                ready &= done;
                spots.add(Objective.task(spot.prompt(), done));
            }
            // Day 3 the village gathers outside: the way home is the house with Vincent's banner.
            boolean banner = !indoors && home.village();
            if (banner) lines.add(Objective.task("Go home to the house with Vincent's banner", false));
            else if (!indoors && !ready) lines.add(Objective.task("Go home to your family", false));
            lines.addAll(spots);
            if (home.bedReady() && !banner) lines.add(Objective.task(indoors ? "Get some sleep" : "Go home and get some sleep", false));
        }
        Waypoint waypoint = null;
        if (upgradesOffered(session)) {
            lines.add(Objective.optional(UPGRADES, upgradesSeen));
            if (!upgradesSeen && !indoors) waypoint = new Waypoint(VillageLayout.SHOP, UPGRADES_MARKER);
        }
        return new Snapshot(Part.ASHORE, "Ashore", lines, waypoint);
    }

    /** Day 2's evening only, on a Story voyage: later days already know the way to the boathouse. */
    public static boolean upgradesOffered(GameSession session) {
        return session.dayNumber() == UPGRADES_DAY && session.phase() == GameSession.Phase.SHOP
            && session.ashore() != null && !session.practiceMode() && !session.endlessMode();
    }
}
