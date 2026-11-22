package com.mariana.ui;

import com.badlogic.gdx.graphics.Color;
import com.mariana.model.*;
import java.util.ArrayList;
import java.util.List;
import static com.mariana.ui.GameHud.*;

/** Presentation-only notebook. Opening and reading never changes catch records. */
public final class CatchLogMenu {
    private static final Color PEN=Color.valueOf("293D44"), FAINT=Color.valueOf("60716D");
    private Fish.Species selected=Fish.Species.SARDINE;
    private boolean sources;
    public void open(CatchLog log) {
        if(log.latestDiscovery()!=null)selected=log.latestDiscovery();
        else if(!log.entries().isEmpty())selected=log.entries().get(0).species();
        sources=false;
    }
    public boolean draw(GameHud h, GameSession session) {
        h.sheet(58,36,1164,648);
        h.paper(75,55,1128,609);
        h.rect(517,55,22,609,PEN,.13f);
        h.line(529,72,529,644,1,PEN,.2f);
        h.text("hand","Mariana / Catch log",106,644,30,PEN);
        long discovered=Fish.Species.active().stream().filter(s->session.catchLog().entry(s)!=null).count();
        h.text("Fish groups found  "+discovered+" / "+Fish.Species.active().size(),107,595,16,PEN);
        List<Fish.Species> list=new ArrayList<>(Fish.Species.active());
        for(var e:session.catchLog().entries())if(!list.contains(e.species()))list.add(e.species());
        // Six active groups, followed by preserved legacy records on a separate page.
        boolean legacy=!Fish.Species.active().contains(selected);
        List<Fish.Species> visible=list.stream().filter(s->legacy?!Fish.Species.active().contains(s):Fish.Species.active().contains(s)).toList();
        for(int i=0;i<visible.size();i++) {
            var species=visible.get(i);boolean known=session.catchLog().entry(species)!=null;
            float y=508-i*58;
            if(h.button(known?species.displayName():"Undiscovered fish","",103,y,383,47,true,selected==species)){selected=species;sources=false;}
        }
        if(list.size()>6&&h.button(legacy?"Current fish groups":"Earlier voyage records","",103,119,383,36,true,false)) {
            selected=legacy?list.get(0):list.get(6);sources=false;
        }
        if(h.button("Close catch log","Esc / Back",103,66,383,48,true,false))return true;
        CatchLog.Entry entry=session.catchLog().entry(selected);
        h.text("hand",entry==null?"Still to discover":selected.displayName(),568,640,30,PEN);
        if(entry==null) {
            h.fishSketch(selected,636,448,440,FAINT);
            h.handWrap("A blank page, waiting for a catch. Land this fish to add its story to your field guide.",580,295,560,23,PEN);
        } else {
            FishGuide.Page page=FishGuide.page(selected);
            h.text(page.group(),570,592,15,FAINT);
            if(sources) {
                h.text("hand","Reading and sources",574,537,26,PEN);
                float y=484;
                for(var source:page.sources()) {
                    y-=h.wrap(source.title(),575,y,570,17,PEN)+14;
                    y-=h.wrap(source.url(),575,y,570,13,FAINT)+25;
                }
                if(page.sources().isEmpty())h.wrap("This older game label has no species-level identification.",575,466,560,20,PEN);
                h.wrap("These entries describe fish groups. The sketches are field-guide studies, not identification keys.",575,224,560,17,FAINT);
            } else {
                h.fishSketch(selected,605,476,510,PEN);
                h.text("Schematic group study",575,374,12,FAINT);
                float y=342;
                String[] labels={"Habitat", "Diet", "Field note"};
                String[] copy={page.habitat(),page.diet(),page.note()};
                for(int i=0;i<3;i++) {
                    h.text("bold",labels[i],575,y,15,PEN);
                    float height=h.handWrap(copy[i],687,y+3,460,18,PEN);
                    y-=Math.max(46,height+20);
                }
                h.inkRule(575,133,574,PEN,.22f);
                h.text("First catch: "+(entry.firstDay()==0?"unknown (earlier save)":"Day "+entry.firstDay())+"   /   Recorded: "+entry.count(),575,119,15,PEN);
            }
            if(h.button(sources?"Back to field notes":"Sources and reading","",914,66,251,36,true,false))sources=!sources;
        }
        if(session.practiceMode())h.text("Practice notes / separate from your voyage",107,175,13,FAINT);
        return false;
    }
}
