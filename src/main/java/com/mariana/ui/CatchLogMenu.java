package com.mariana.ui;

import com.badlogic.gdx.graphics.Color;
import com.mariana.model.*;
import java.util.ArrayList;
import java.util.List;
import static com.mariana.ui.GameHud.*;

/** Presentation-only notebook. Opening and reading never changes catch records. */
public final class CatchLogMenu {
    private static final Color PEN=CoastalStyle.NOTEBOOK_INK, FAINT=CoastalStyle.NOTEBOOK_PENCIL;
    private Fish.Species selected=Fish.Species.SARDINE;
    private boolean sources;
    public void open(CatchLog log) {
        if(log.latestDiscovery()!=null)selected=log.latestDiscovery();
        else if(!log.entries().isEmpty())selected=log.entries().get(0).species();
        sources=false;
    }

    public int initialFocus(){return selected==Fish.Species.UNIDENTIFIED?Fish.Species.active().size():Math.max(0,Fish.Species.active().indexOf(selected));}
    public boolean draw(GameHud h, GameSession session) {
        h.journal(40,35,1200,650);
        h.text("hand","Mariana / Catch log",118,626,32,PEN);
        long discovered=Fish.Species.active().stream().filter(s->session.catchLog().entry(s)!=null).count();
        h.text("Fish groups found  "+discovered+" / "+Fish.Species.active().size(),120,578,15,PEN);
        h.inkRule(120,552,459,PEN,.22f);
        List<Fish.Species> list=new ArrayList<>(Fish.Species.active());
        for(var e:session.catchLog().entries())if(!list.contains(e.species()))list.add(e.species());
        // Six active groups, followed by preserved legacy records on a separate page.
        boolean legacy=!Fish.Species.active().contains(selected);
        List<Fish.Species> visible=list.stream().filter(s->legacy?!Fish.Species.active().contains(s):Fish.Species.active().contains(s)).toList();
        for(int i=0;i<visible.size();i++) {
            var species=visible.get(i);boolean known=session.catchLog().entry(species)!=null;
            float y=500-i*57;
            if(h.journalChoice(known?species.displayName():"Undiscovered fish",118,y,470,49,selected==species)){selected=species;sources=false;}
            h.fishSketch(known?species:Fish.Species.SARDINE,129,y+25,70,known?PEN:new Color(1,1,1,.2f));
        }
        if(list.size()>6&&h.button(legacy?"Current fish groups":"Earlier voyage records","",118,139,470,36,true,false)) {
            selected=legacy?list.get(0):list.get(6);sources=false;
        }
        if(h.button("Close catch log","Esc / Back",118,76,470,49,true,false))return true;
        CatchLog.Entry entry=session.catchLog().entry(selected);
        h.text("hand",entry==null?"Still to discover":selected.displayName(),695,626,33,PEN);
        if(entry==null) {
            h.fishSketch(Fish.Species.SARDINE,704,465,430,new Color(1,1,1,.22f));
            h.handWrap("A blank page, waiting for a catch. Land this fish to add its story to your field guide.",704,318,438,22,PEN);
        } else if(selected==Fish.Species.UNIDENTIFIED) {
            h.fishSketch(selected,696,472,458,PEN);
            h.handWrap("I've never seen one of these in Sogod Bay.",704,351,438,22,PEN);
            h.text("First catch: Day "+entry.firstDay(),704,113,13,PEN);
        } else {
            FishGuide.Page page=FishGuide.page(selected);
            h.text(page.group(),700,581,14,FAINT);
            if(sources) {
                h.text("hand","Reading and sources",704,533,26,PEN);
                float y=484;
                for(var source:page.sources()) {
                    y-=h.wrap(source.title(),704,y,438,16,PEN)+14;
                    y-=h.wrap(source.url(),704,y,438,12,FAINT)+25;
                }
                if(page.sources().isEmpty())h.wrap("This older game label has no species-level identification.",704,466,438,18,PEN);
                h.wrap("These entries describe fish groups. The sketches are field-guide studies, not identification keys.",704,233,438,15,FAINT);
            } else {
                h.fishSketch(selected,696,472,458,PEN);
                h.text("A field-guide study",704,374,12,FAINT);
                float y=351;
                String[] labels={"Habitat", "Diet", "Field note"};
                String[] copy={page.habitat(),page.diet(),page.note()};
                for(int i=0;i<3;i++) {
                    h.text("bold",labels[i],704,y,14,PEN);
                    float height=h.handWrap(copy[i],704,y-21,438,18,PEN);
                    y-=height+33;
                }
                h.inkRule(704,128,438,PEN,.22f);
                h.text("First catch: "+(entry.firstDay()==0?"unknown (earlier save)":"Day "+entry.firstDay())+"   /   Recorded: "+entry.count(),704,113,13,PEN);
            }
            if(h.button(sources?"Back to field notes":"Sources and reading","",917,65,230,34,true,false))sources=!sources;
        }
        if(session.practiceMode())h.text("Practice notes / separate from your voyage",120,176,12,FAINT);
        return false;
    }
}
