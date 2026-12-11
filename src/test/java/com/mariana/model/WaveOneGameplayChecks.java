package com.mariana.model;

import java.lang.reflect.Method;
import java.util.EnumMap;
import java.util.Map;

import com.mariana.debug.DeveloperCommands;

/** Hotkey gating (#27), Morning Skip and sprint (#28), Finish Day gating and skip day (#30), bailing over the rail (#31). */
public final class WaveOneGameplayChecks {
    private WaveOneGameplayChecks() {}

    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void verify() throws Exception {
        hotkeys();
        sprint();
        finishDayGate();
        skipDay();
        for (int day = 1; day <= 5; day++) morningSkip(day);
        morningSkipMidCutscene();
        morningSkipFromCard();
        bailing();
    }

    private static final int K = 39, M = 41, SPACE = 62, A = 29, D = 32, S = 47;

    private static Map<FishingChallenge.Control, Integer> codes() {
        var codes = new EnumMap<FishingChallenge.Control, Integer>(FishingChallenge.Control.class);
        int[] letters = {A, S, D, 34, 35, 36, 38, K, 40, 74, 75, 73};
        for (int i = 0; i < FishingChallenge.REACTION_KEYS.size(); i++) codes.put(FishingChallenge.REACTION_KEYS.get(i), letters[i]);
        return codes;
    }

    private static void hotkeys() {
        var free = new HotkeyGate.Context(FishingChallenge.Mode.NONE, false, false);
        for (var key : HotkeyGate.Hotkey.values()) {
            check(HotkeyGate.allows(key, free), key + " fires on a free deck");
            for (var mode : FishingChallenge.Mode.values()) {
                if (mode == FishingChallenge.Mode.NONE) continue;
                check(!HotkeyGate.allows(key, new HotkeyGate.Context(mode, false, false)), key + " is quiet during a " + mode + " challenge");
            }
            check(!HotkeyGate.allows(key, new HotkeyGate.Context(null, true, false)), key + " is quiet while hammering, bailing or braced");
            check(!HotkeyGate.allows(key, new HotkeyGate.Context(null, false, true)), key + " is quiet over menus, dialogs and the console");
        }
        check(HotkeyGate.minigame(FishingState.HOOKED, false, false) && HotkeyGate.minigame(FishingState.CHARGING, false, false)
            && HotkeyGate.minigame(FishingState.NONE, true, false) && HotkeyGate.minigame(FishingState.NONE, false, true)
            && !HotkeyGate.minigame(FishingState.NONE, false, false), "Hooked, charging, braced and working count as minigames");
        var codes = codes();
        check(HotkeyGate.challengeOwns(FishingChallenge.Mode.RANDOM_KEY, K, codes, SPACE, A, D),
            "K is a reaction key, so the reaction challenge owns it (the performance reader stays off)");
        check(HotkeyGate.challengeOwns(FishingChallenge.Mode.RANDOM_KEY, S, codes, SPACE, A, D),
            "Backward (S) does not walk Carlo off a reaction challenge");
        check(!HotkeyGate.challengeOwns(FishingChallenge.Mode.RANDOM_KEY, M, codes, SPACE, A, D), "M is not a reaction key");
        check(HotkeyGate.challengeOwns(FishingChallenge.Mode.SINGLE_TAP, SPACE, codes, SPACE, A, D)
            && HotkeyGate.challengeOwns(FishingChallenge.Mode.MASH, -1, codes, SPACE, A, D)
            && HotkeyGate.challengeOwns(FishingChallenge.Mode.ALTERNATE, D, codes, SPACE, A, D)
            && !HotkeyGate.challengeOwns(FishingChallenge.Mode.NONE, K, codes, SPACE, A, D), "Each challenge claims only its own keys");
    }

    private static void sprint() {
        check(Stride.WALK == 2.6f, "Walking speed is unchanged");
        check(Math.abs(Stride.SPRINT - 3.5f * 1.25f) < 1e-6f && Math.abs(Stride.SPRINT / Stride.BASE_SPRINT - 1.25f) < 1e-6f,
            "Sprinting is 25% faster than before");
        check(Stride.speed(true) == Stride.SPRINT && Stride.speed(false) == Stride.WALK, "Sprint key picks the speed");
    }

    private static void land(GameSession game, Fish.Species species, int count) throws ReflectiveOperationException {
        Method landCatch = GameSession.class.getDeclaredMethod("landCatch", Fish.class);
        landCatch.setAccessible(true);
        for (int i = 0; i < count; i++) landCatch.invoke(game, new Fish(9000 + game.catchCount(), species));
    }

    private static void finishDayGate() throws Exception {
        GameSession practice = new GameSession(41);
        practice.startPracticeDay(3);
        practice.startDay();
        check(practice.finishDayShortfall().isEmpty() && practice.finishDayEarly(), "Practice finishes with M at any time");

        GameSession endless = GameSession.startEndless(42, EndlessDifficulty.EASY);
        check(endless.finishDayShortfall().isEmpty() && endless.finishDayEarly(), "Endless finishes with M at any time");

        GameSession story = GameSession.startStory(43, 2);
        story.skipMorning();
        check(story.phase() == GameSession.Phase.PLAYING, "Day 2 at sea");
        check(story.finishDayShortfall().equals("Catch 600 g more for the family before heading home."), "Unmet provision names the weight still needed");
        check(!story.finishDayEarly() && story.phase() == GameSession.Phase.PLAYING, "M is refused while the goal is unmet");
        land(story, Fish.Species.SARDINE, 6);
        check(story.finishDayShortfall().equals("Catch 60 g more for the family before heading home."), "The weight follows the catch");
        land(story, Fish.Species.SARDINE, 1);
        check(story.finishDayShortfall().isEmpty() && story.finishDayEarly() && story.awaitingShoreChoice(),
            "Once the provision is covered, M heads ashore to keep or sell");
        story.settle();
        check(story.phase() == GameSession.Phase.SHOP, "The choice settles the day");

        GameSession three = GameSession.startStory(44, 3);
        three.skipMorning();
        land(three, Fish.Species.SARDINE, (three.need().foodGrams() + Fish.Species.SARDINE.typicalGrams() - 1) / Fish.Species.SARDINE.typicalGrams());
        check(three.finishDayShortfall().isEmpty(), "The Day 3 tuna stays optional");

        GameSession four = GameSession.startStory(45, 4);
        four.skipMorning();
        land(four, Fish.Species.SARDINE, (four.need().foodGrams() + Fish.Species.SARDINE.typicalGrams() - 1) / Fish.Species.SARDINE.typicalGrams());
        check(four.finishDayShortfall().equals("Catch the strange fish before heading home."), "Day 4 waits for the fish without a name");
        check(!four.finishDayEarly(), "Day 4 M is refused without the strange fish");
        land(four, Fish.Species.UNIDENTIFIED, 1);
        check(four.finishDayEarly(), "Day 4 finishes with its goal and the strange fish aboard");
    }

    private static void skipDay() throws Exception {
        check(DeveloperCommands.skip("fishing") == DeveloperCommands.Skip.FISHING, "skip fishing keeps its meaning");
        check(DeveloperCommands.skip("day") == DeveloperCommands.Skip.DAY && DeveloperCommands.skip(" fishing   force ") == DeveloperCommands.Skip.DAY,
            "skip day and its alias parse");
        boolean refused = false;
        try { DeveloperCommands.skip("week"); } catch (IllegalArgumentException e) { refused = true; }
        check(refused, "Unknown skip targets are refused");
        check(DeveloperCommands.HELP.get("skip").contains("skip day"), "Help documents skip day");

        GameSession story = GameSession.startStory(46, 3);
        story.skipMorning();
        check(!story.finishDayShortfall().isEmpty(), "Day 3 starts short of its goal");
        check(story.forceFinishDay() && story.awaitingShoreChoice(), "skip day ends the day past an unmet goal");
        story.settle();
        check(story.phase() == GameSession.Phase.SHOP && story.settlement() != null, "skip day settles with the suggested keep-or-sell split");

        GameSession morning = GameSession.startStory(47, 2);
        check(morning.forceFinishDay() && morning.awaitingShoreChoice(), "skip day from the Morning skips it to the shore");
    }

    private static void morningSkip(int day) throws Exception {
        GameSession game = GameSession.startStory(500 + day, day);
        check(game.wakeForMorning(), "Day " + day + " wakes into its Morning");
        var morning = game.morning();
        var tasks = morning.tasks();
        StoryRunner story = game.story();
        check(game.skipMorning(), "Day " + day + " Morning skips");
        check(game.phase() == GameSession.Phase.PLAYING && game.morning() == null && game.morningPlayed(), "Day " + day + " is at sea");
        for (var task : tasks)
            if (task.required()) check(story.anyCompletedFor(task.trigger()), "Day " + day + " required Task " + task.id() + " counts as done");
        check(story.completed(MorningDirector.WAKE), "Day " + day + " wake scene counts as done");
        check(story.kind() == null || !story.sceneId().startsWith("morning-")
                && tasks.stream().noneMatch(task -> task.id().equals(story.sceneId())),
            "Day " + day + " nothing from the Morning plays at sea");
        check(!game.skipMorning(), "Day " + day + " Skip does nothing at sea");

        game.finishDay();
        if (day == 5) {
            check(game.phase() == GameSession.Phase.WON, "Day 5 still reaches its ending");
            return;
        }
        check(game.phase() == GameSession.Phase.SHOP || day >= 2 && game.awaitingShoreChoice(), "Day " + day + " settles or waits to keep or sell");
        if (game.awaitingShoreChoice()) game.settle();
        check(game.phase() == GameSession.Phase.SHOP, "Day " + day + " settles");
        game.reachShore();
        var ashore = game.ashore();
        check(ashore != null, "Day " + day + " lands ashore");
        if (day == 1) return; // Day 1's evening is the walk home with Papa and its films
        for (var task : ashore.tasks()) {
            if (!task.required()) continue;
            check(ashore.use(task), "Day " + day + " Ashore Task " + task.id() + " is usable after a skipped Morning");
            for (int i = 0; i < 400 && game.story().kind() != null; i++) ashore.advance(1f);
        }
        check(ashore.bedReady(), "Day " + day + " bed is ready after the evening");
        check(game.sleep(AshoreDirector.toWorld(HousePlan.WAKE_X, HousePlan.WAKE_Z)) && game.dayNumber() == day + 1
            && game.phase() == GameSession.Phase.STORY, "Day " + day + " sleeps into the next Morning");
    }

    private static void morningSkipMidCutscene() {
        GameSession game = GameSession.startStory(61, 3);
        game.wakeForMorning();
        var morning = game.morning();
        var breakfast = morning.tasks().stream().filter(task -> task.id().equals("breakfast")).findFirst().orElseThrow();
        while (game.story().kind() != null) game.story().advanceLine(); // the wake monologue
        game.story().fire(breakfast.trigger());
        check(morning.cutsceneActive(), "Breakfast cutscene is playing");
        check(game.skipMorning() && game.phase() == GameSession.Phase.PLAYING
            && !game.story().sceneId().equals("breakfast") && game.story().kind() != StoryRunner.Kind.CUTSCENE,
            "Skip ends a playing Morning cutscene cleanly");
    }

    private static void morningSkipFromCard() {
        GameSession game = GameSession.startStory(62, 1);
        check(game.morning() == null && !game.morningPlayed(), "The Morning card is up");
        check(game.skipMorning() && game.phase() == GameSession.Phase.PLAYING, "Skip works from the Morning card");
        GameSession practice = new GameSession(63);
        practice.startPracticeDay(2);
        check(!practice.skipMorning(), "Practice has no Morning to skip");
    }

    private static void bailing() {
        float rail = .40f, mid = 0f;
        check(BoatDeck.facingWater(rail, mid, 90), "Starboard rail, facing starboard");
        check(BoatDeck.facingWater(-rail, mid, 270), "Port rail, facing port");
        check(BoatDeck.facingWater(rail, mid, 0) && BoatDeck.facingWater(rail, mid, 180), "Along the rail toward bow or stern still works");
        check(BoatDeck.facingWater(rail, mid, 90 + 100) && !BoatDeck.facingWater(rail, mid, 90 + 110), "The cone ends about 15 degrees past the rail");
        check(!BoatDeck.facingWater(rail, mid, 270) && !BoatDeck.facingWater(-rail, mid, 90), "Facing back across the bangka does not bail");
        check(BoatDeck.facingWater(0, -2.8f, 0) && BoatDeck.facingWater(0, -2.8f, 90), "At the bow, over the bow or a side");
        check(!BoatDeck.facingWater(0, -2.8f, 180) && !BoatDeck.facingWater(0, -2.8f, 135), "At the bow, facing aft does not bail");
        check(BoatDeck.facingWater(rail, 3.2f, 180), "Near the stern, over the stern");

        GameSession game = new GameSession(64);
        game.startDay();
        game.boat().addWater(40);
        float before = game.flood();
        check(!game.bailOverRail(.5f, rail, mid, 270) && game.flood() == before, "Facing inward leaves the water aboard");
        check(BoatDeck.bailingPoint(0, mid) && BoatDeck.bailingPoint(0, 1.4f), "Mid-deck is a bailing point");
        check(BoatDeck.facingWater(0, mid, 90) && BoatDeck.facingWater(0, mid, 270), "Mid-deck, either side counts as out");
        check(!BoatDeck.facingWater(0, mid, 0) && !BoatDeck.facingWater(0, mid, 180) && !BoatDeck.facingWater(0, mid, 10), "Mid-deck, looking along the bangka does not bail");
        float midBefore = game.flood();
        check(game.bailOverRail(.5f, 0, mid, 90) && game.flood() < midBefore, "Mid-deck, facing a side drains the bilge");
        before = game.flood();
        check(game.bailOverRail(.5f, rail, mid, 90) && game.flood() < before, "Facing out over the rail drains the bilge");
    }
}
