package com.mariana.model;

import java.lang.reflect.Field;
import java.util.EnumSet;
import java.util.Random;

/** Exercises queued reaction keys through normal casts, wins, losses and dawn retry. */
public final class ReactionKeyQueueChecks {
    private static final class ReactionOnlyRandom extends Random {
        private int choices;
        @Override public int nextInt(int bound) { return choices++ % 2 == 0 ? 0 : 1; }
        @Override public int nextInt() { return 0; }
    }

    private static void check(boolean value,String message) {if(!value)throw new AssertionError(message);}

    public static void verify() throws Exception {
        GameSession game=new GameSession(9157);
        game.startDay();
        forceReactionChallenges(game);
        FishingChallenge.Control first=awaitReaction(game);
        game.cancelFishing();
        check(awaitReaction(game)==first,"Cancelled reaction keeps its pending key");
        FishingChallenge.Control wrong=FishingChallenge.REACTION_KEYS.stream().filter(key->key!=first).findFirst().orElseThrow();
        check(!game.pressFishingControl(wrong)&&game.fishing().state()==FishingState.NONE,"Wrong key releases the fish");
        check(awaitReaction(game)==first,"Failed reaction keeps its pending key");
        game.tick(3f,0,.4f,true);
        check(game.fishing().state()==FishingState.NONE,"Reaction timeout releases the fish");
        check(awaitReaction(game)==first,"Timed-out reaction keeps its pending key");

        FishingChallenge.Control previous=null;
        for(int cycle=0;cycle<2;cycle++) {
            EnumSet<FishingChallenge.Control> seen=EnumSet.noneOf(FishingChallenge.Control.class);
            for(int index=0;index<FishingChallenge.REACTION_KEYS.size();index++) {
                FishingChallenge.Control key=cycle==0&&index==0?first:awaitReaction(game);
                check(key!=previous,"Adjacent reaction keys never repeat, including a queue refill");
                check(seen.add(key),"Every key is used once before the queue refills");
                int catches=game.catchCount();
                check(game.pressFishingControl(key)&&game.catchCount()==catches+1,"Correct queued key lands exactly one fish");
                previous=key;
            }
            check(seen.containsAll(FishingChallenge.REACTION_KEYS),"A complete queue covers the whole home row");
        }

        game.retryDay();game.startDay();forceReactionChallenges(game);
        check(awaitReaction(game)==first,"Dawn retry restores the same initial shuffled key");
    }

    private static void forceReactionChallenges(GameSession game) throws Exception {
        field("fishingRandom").set(game,new ReactionOnlyRandom());
        field("hazardCountdown").setFloat(game,Float.MAX_VALUE);
    }

    private static FishingChallenge.Control awaitReaction(GameSession game) throws Exception {
        // Keep this queue-focused fixture independent of sunset and unrelated disaster timing.
        field("elapsed").setFloat(game,0f);
        FishView fish=game.fish().get(0);
        float originZ=Math.max(BoatDeck.MIN_Z,Math.min(BoatDeck.ENGINE_Z-BoatDeck.ENGINE_HALF_Z-.04f,fish.z()));
        float distance=(float)Math.hypot(fish.x(),fish.z()-originZ);
        check(game.beginCast(0,originZ,BoatDeck.shade(0,originZ)),"Reaction fixture starts a cast");
        game.tick(Math.max(.001f,(distance-4.5f)/7f*1.2f),0,originZ,true);
        check(game.releaseCast(fish.x(),-.3f,fish.z()-originZ,true),"Reaction fixture casts toward a visible fish");
        for(int i=0;i<300&&game.fishing().state()!=FishingState.HOOKED;i++)game.tick(.05f,0,originZ,true);
        check(game.fishing().challenge().mode()==FishingChallenge.Mode.RANDOM_KEY,"Bite starts a reaction-key challenge");
        return game.fishing().challenge().nextInput();
    }

    private static Field field(String name) throws Exception {
        Field field=GameSession.class.getDeclaredField(name);field.setAccessible(true);return field;
    }

    public static void main(String[] args) throws Exception {
        verify();
        System.out.println("PASS reaction queue covers all twelve keys, retains losses, avoids boundary repeats and resets at dawn");
    }
}
