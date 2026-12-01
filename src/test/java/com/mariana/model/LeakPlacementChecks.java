package com.mariana.model;

import com.mariana.render.FloodSurface;
import java.util.HashSet;

/** Seeded leak placement stays inside the hull and within the walking repair route. */
public final class LeakPlacementChecks {
    private static void check(boolean value,String message) { if(!value)throw new AssertionError(message); }

    public static void verify() {
        var positions=new HashSet<String>();
        for(int day=1;day<=5;day++) for(int seed=0;seed<120;seed++) {
            GameSession game=new GameSession(seed*0x9E3779B97F4A7C15L);
            game.startPracticeDay(day);game.startDay();
            for(int count=0;count<game.day().maxHazards();count++)game.developerSpawn(Hazard.Type.LEAK);
            var dawnLeaks=game.hazards();
            check(dawnLeaks.size()==Math.min(GameSession.MAX_LEAKS,game.day().maxHazards()),"Daily and leak caps both apply");
            for(int index=0;index<dawnLeaks.size();index++) {
                HazardView leak=dawnLeaks.get(index);
                positions.add(leak.x()+"/"+leak.z());
                float standingX=Math.copySign(.35f,leak.x());
                check(BoatDeck.contains(standingX,leak.z()),"Leak has an unobstructed standing position");
                check(Math.abs(leak.x()-standingX)<BoatDeck.REPAIR_REACH,"Repair is reachable from the measured deck");
                check(Math.abs(leak.x())<FloodSurface.halfWidth(leak.z(),.85f),"Leak target stays inside the measured hull section");
                for(int other=0;other<index;other++) {
                    HazardView previous=dawnLeaks.get(other);
                    check(Math.hypot(leak.x()-previous.x(),leak.z()-previous.z())>=.85f,"Concurrent leaks have distinct separated targets");
                }
            }
            boolean rejected=false;
            try {game.developerSpawn(Hazard.Type.LEAK);} catch(IllegalArgumentException expected) {rejected=true;}
            check(rejected,"A full emergency period rejects another leak");
            game.retryDay();game.startDay();
            for(int count=0;count<dawnLeaks.size();count++)game.developerSpawn(Hazard.Type.LEAK);
            check(game.hazards().equals(dawnLeaks),"Retry reproduces randomized leak locations");
        }
        check(positions.size()>1000,"Leak locations vary across seeds and across the interior rails");
    }
}
