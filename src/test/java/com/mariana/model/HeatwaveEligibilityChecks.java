package com.mariana.model;

import java.lang.reflect.Method;
import java.util.List;

/** Calendar eligibility and the immediate dry-weather contract of active heatwaves. */
public final class HeatwaveEligibilityChecks {
    private static void check(boolean value,String message) {if(!value)throw new AssertionError(message);}

    @SuppressWarnings("unchecked") public static void verify() throws Exception {
        Method choices=GameSession.class.getDeclaredMethod("hazardChoices");
        choices.setAccessible(true);
        for(int day=1;day<=5;day++) {
            GameSession game=stage(day);
            List<Hazard.Type> available=(List<Hazard.Type>)choices.invoke(game);
            check(available.contains(Hazard.Type.HEATWAVE)==(day<=4),
                "Natural heatwave eligibility follows Days 1 through 4");
            if(day<=4) {
                for(int i=0;i<650&&game.rainIntensity()<.1f;i++)game.tick(.05f,0,1.4f,true);
                check(game.rainIntensity()>=.1f,"Rain fixture starts wet on Day "+day);
                game.developerSpawn(Hazard.Type.HEATWAVE);
                check(game.rainIntensity()==0f&&game.storm()==.06f&&game.weatherLabel().equals("Hot and clear"),
                    "Active heatwave immediately suppresses rain on Day "+day);
            }
            if(day==5) {
                reject(()->game.developerSpawn(Hazard.Type.HEATWAVE));
                reject(()->game.developerPreviewHazard(Hazard.Type.HEATWAVE));
                check(game.hazards().isEmpty()&&game.rainIntensity()==.95f,
                    "Day 5 preview rejection preserves the typhoon weather");
            }
        }
        GameSession preview=stage(4);
        preview.developerPreviewHazard(Hazard.Type.TYPHOON);
        preview.developerPreviewHazard(Hazard.Type.HEATWAVE);
        check(preview.rainIntensity()==0f&&preview.storm()==.06f,
            "Heat preview also suppresses an overlapping weather preview");
    }

    private static GameSession stage(int day) {
        GameSession game=new GameSession(5234);game.startPracticeDay(day);game.startDay();return game;
    }

    private static void reject(Runnable action) {
        try {action.run();throw new AssertionError("Day 5 heatwave should be rejected");}
        catch(IllegalArgumentException expected) { }
    }
}
