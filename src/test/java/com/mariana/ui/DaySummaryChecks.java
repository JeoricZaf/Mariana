package com.mariana.ui;

import com.mariana.model.*;
import java.util.ArrayList;
import java.util.List;

public final class DaySummaryChecks {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static Settlement fixture() {
        List<Fish> fish=new ArrayList<>();int id=1;
        for(var species:Fish.Species.active())for(int i=0;i<3;i++)fish.add(new Fish(id++,species));
        return SettlementPlanner.plan(fish,5,120);
    }
    private static DaySummary start(Settlement settlement){var tally=new DaySummary();tally.start(settlement);return tally;}
    public static void verify() {
        Settlement result=fixture();DaySummary tally=start(result);
        check(tally.rows().size()==6,"All six caught groups appear");
        check(tally.rows().stream().mapToInt(DaySummary.Row::caught).sum()==18,"Catch grouped without loss");
        check(tally.rows().stream().mapToInt(DaySummary.Row::home).sum()==result.reservedFish().size(),"Home fish match settlement");
        check(tally.rows().stream().mapToInt(DaySummary.Row::surplus).sum()==result.soldFish().size(),"Surplus fish match settlement");
        int caught=0,home=0,income=0,ticks=0,completions=0;double lastTick=-1;
        for(int i=0;i<700;i++) {
            var cue=tally.update(1f/120);
            check(tally.displayedCaught()>=caught&&tally.displayedHome()>=home&&tally.displayedIncome()>=income,"Counts rise monotonically");
            caught=tally.displayedCaught();home=tally.displayedHome();income=tally.displayedIncome();
            check(caught<=18&&home<=result.foodReserved()&&income<=result.saleIncome(),"No overshoot");
            if(cue.tick()){
                check(lastTick<0||tally.elapsed()-lastTick>=.1-1e-6,"Ticks bounded to ten per second");
                check(cue.pitch()>=.95f&&cue.pitch()<=1.31f,"Gentle pitch rise");
                ticks++;lastTick=tally.elapsed();
            }
            if(cue.complete())completions++;
        }
        check(tally.complete()&&caught==18&&home==result.foodReserved()&&income==result.saleIncome(),"Exact totals at completion");
        check(ticks>0&&completions==1,"Positive earnings finish once");
        for(int i=0;i<tally.rows().size();i++)check(tally.displayedRow(i).equals(tally.rows().get(i)),"Final row exact");
        check(result.balance()==120+result.saleIncome(),"Presentation leaves settlement unchanged");

        var reference=start(result);reference.update(3.813f);
        for(float step:new float[]{1f/20,1f/30,1f/60,1f/144}){
            var other=start(result);float left=3.813f;
            while(left>0){float dt=Math.min(step,left);other.update(dt);left-=dt;}
            check(other.displayedCaught()==reference.displayedCaught()&&other.displayedHome()==reference.displayedHome()
                &&other.displayedIncome()==reference.displayedIncome(),"Counts independent of frame rate");
        }
        var skipped=start(result);skipped.update(.31f);skipped.revealAll();
        check(skipped.complete()&&skipped.displayedIncome()==result.saleIncome(),"Skip shows exact totals");
        check(!skipped.update(10).tick()&&!skipped.update(10).complete(),"Skip discards pending audio");
        var paused=start(result);paused.update(.2f);double elapsed=paused.elapsed();paused.update(0);
        check(paused.elapsed()==elapsed,"Zero clock delta freezes the reveal");
        var slow=start(result);slow.update(2);check(!slow.update(0).tick(),"Slow frames do not queue ticks");
        for(int quantity:new int[]{0,2,5}) {
            List<Fish> fish=new ArrayList<>();for(int i=0;i<quantity;i++)fish.add(new Fish(i,Fish.Species.SARDINE));
            var noSale=start(SettlementPlanner.plan(fish,5_000,0));
            check(noSale.duration()<4.5,"Shorter zero-income reveal");
            check(!noSale.update(10).complete()&&noSale.complete()&&noSale.displayedIncome()==0,"No celebratory cash sound without earnings");
        }
        tally.start(result);check(!tally.complete()&&tally.displayedCaught()==0,"Fresh day resets animation");
        boolean rejected=false;try{tally.update(Float.NaN);}catch(IllegalArgumentException e){rejected=true;}
        check(rejected,"Invalid deltas rejected");
    }
}
