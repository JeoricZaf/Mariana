package com.mariana.model;

import java.lang.reflect.*;
import java.util.*;

/** Exercises full scheduled bursts after the introductory hazards have already appeared. */
public final class EmergencyQueueChecks {
    private static void check(boolean value,String message) {if(!value)throw new AssertionError(message);}
    private static Field field(String name)throws Exception {Field f=GameSession.class.getDeclaredField(name);f.setAccessible(true);return f;}
    @SuppressWarnings("unchecked") public static void verify()throws Exception {
        Field queued=field("queuedHazards"),introduced=field("introduced"),used=field("queuedTypes");
        Method dispatch=GameSession.class.getDeclaredMethod("dispatchQueuedHazards",float.class);dispatch.setAccessible(true);
        EnumSet<Hazard.Type> coverage=EnumSet.noneOf(Hazard.Type.class);
        boolean fullFinalDay=false,heatMix=false,sharkWaveMix=false;
        for(int day=1;day<=5;day++)for(int seed=1;seed<=400;seed++) {
            GameSession game=new GameSession(seed*0x9E3779B97F4A7C15L);game.startPracticeDay(day);game.startDay();
            List<String> original=null;
            for(int retry=0;retry<2;retry++) {
                ((Set<Hazard.Type>)introduced.get(game)).addAll(EnumSet.allOf(Hazard.Type.class));
                if(day==5)field("elapsed").setFloat(game,DayConfig.DAY_FIVE_STORM+1);
                ((List<Fish>)field("catches").get(game)).addAll(List.of(new Fish(1,Fish.Species.SARDINE),new Fish(2,Fish.Species.SARDINE)));
                queued.setInt(game,game.day().maxHazards());
                for(int step=0;step<8&&queued.getInt(game)>0;step++)dispatch.invoke(game,5f);
                check(queued.getInt(game)==0,"Burst finishes or stops when eligible types run out");
                var hazards=game.hazards();
                check(!hazards.isEmpty()&&hazards.size()<=game.day().maxHazards(),"Burst respects the active limit");
                var rawTypes=hazards.stream().map(HazardView::type).toList();
                long birdCount=rawTypes.stream().filter(type->type==Hazard.Type.BIRD).count();
                var types=rawTypes.stream().filter(type->type!=Hazard.Type.BIRD).toList();
                check(new HashSet<>(types).size()==types.size(),"Each queued non-bird emergency has a distinct type: "+types);
                check(birdCount<=3,"A single queued flock contains no more than three birds");
                List<Hazard.Type> emergencyTypes=new ArrayList<>(types);
                if(birdCount>0)emergencyTypes.add(Hazard.Type.BIRD);
                check(day!=5||!types.contains(Hazard.Type.HEATWAVE),"Day 5 never queues heatwaves");
                check(!(types.contains(Hazard.Type.HEATWAVE)&&types.contains(Hazard.Type.TYPHOON)),"Conflicting weather remains ineligible");
                var snapshot=game.hazards().stream().map(h->h.type()+"/"+h.x()+"/"+h.z()).toList();
                if(original==null)original=snapshot;else check(original.equals(snapshot),"Retry reproduces the queued mix and positions");
                coverage.addAll(emergencyTypes);
                fullFinalDay|=day==5&&emergencyTypes.size()==4;
                heatMix|=emergencyTypes.contains(Hazard.Type.HEATWAVE)&&emergencyTypes.size()>1;
                sharkWaveMix|=emergencyTypes.contains(Hazard.Type.SHARK)&&emergencyTypes.contains(Hazard.Type.WAVE);
                game.retryDay();game.startDay();
                check(((Set<?>)used.get(game)).isEmpty()&&queued.getInt(game)==0,"Retry clears burst history and pending count");
            }
        }
        check(coverage.equals(EnumSet.allOf(Hazard.Type.class)),"Queue covers leaks, heatwaves, typhoons, sharks and waves");
        check(fullFinalDay&&heatMix&&sharkWaveMix,"Queue supports four distinct Day 5 emergencies, mixed heat events and occasional shark/wave overlap");
    }
}
