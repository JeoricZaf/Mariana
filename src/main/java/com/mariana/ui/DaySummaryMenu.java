package com.mariana.ui;

import com.badlogic.gdx.graphics.Color;

import static com.mariana.ui.GameHud.*;

/** The daily catch and sale record shown before the return trip. */
public final class DaySummaryMenu {
    public boolean draw(GameHud h, DaySummary tally, int day, boolean practice, boolean inputReady) {
        h.sheet(72,55,1136,610);
        h.text("bold","Day "+day,110,637,16,TEAL);
        if(practice)h.centered("bold","Practice",1095,637,16,MUTED);
        h.text("display","Daily catch report",110,608,42,PAPER);

        h.text("bold","Species",182,530,16,TEAL);
        h.centered("bold","On board",706,530,16,TEAL);
        h.centered("bold","Reserved",892,530,16,TEAL);
        h.centered("bold","Sold",1078,530,16,TEAL);
        h.rect(110,504,1060,1,TEAL,.42f);
        drawRows(h,tally);
        h.rect(110,222,1060,1,TEAL,.42f);

        int income=tally.displayedIncome();
        int required=tally.settlement().foodRequired();
        int balance=tally.settlement().balance()-tally.settlement().saleIncome()+income;
        float gap=14, width=practice?344:254.5f;
        float step=width+gap;
        h.statusMetric("Catch retained",Integer.toString(tally.displayedCaught()),110,128,width);
        h.statusMetric(practice?"Fish reserved":"Family provision",tally.displayedHome()+" of "+required,110+step,128,width);
        h.statusMetric("Sale proceeds","PHP "+income,110+2*step,128,width);
        if(!practice)h.statusMetric("Balance after sale","PHP "+balance,110+3*step,128,width);

        if(practice)h.text("Practice earnings apply to this session.",110,104,16,MUTED);
        else if(tally.complete()&&!tally.settlement().success()) {
            int missing=required-tally.settlement().foodReserved();
            h.text("The family provision was "+missing+" fish below the target.",110,104,16,MUTED);
        }
        h.panel(902,69,268,46,.9f);
        return h.button(tally.complete()?"Begin return trip":"Show totals","",902,69,268,46,inputReady,true);
    }

    private static void drawRows(GameHud h, DaySummary tally) {
        if(tally.rows().isEmpty()) {
            h.centered("body","No catch remained at the end of the day.",640,395,23,MUTED);
            return;
        }
        float stride=Math.min(39f,272f/tally.rows().size());
        float size=Math.min(19f,stride*.58f);
        for(int i=0;i<tally.rows().size();i++) {
            var row=tally.displayedRow(i);
            float top=500-i*stride;
            float labelTop=top-(stride-size)/2;
            Color ink=tally.rowProgress(i)>0?PAPER:MUTED;
            if(i%2==0)h.rect(110,top-stride,1060,stride,INK,.46f);
            h.fishSketch(row.species(),118,top-stride/2,Math.min(51f,stride*1.4f),ink);
            h.text("body",row.species().displayName(),182,labelTop,size,ink);
            h.centered("bold",Integer.toString(row.caught()),706,labelTop,size,ink);
            h.centered("bold",Integer.toString(row.home()),892,labelTop,size,ink);
            h.centered("bold",Integer.toString(row.surplus()),1078,labelTop,size,ink);
        }
    }
}
