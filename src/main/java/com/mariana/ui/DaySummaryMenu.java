package com.mariana.ui;

import com.badlogic.gdx.graphics.Color;
import static com.mariana.ui.GameHud.*;

/** A single logbook sheet, leaving the boat at sunset visible around its edges. */
public final class DaySummaryMenu {
    private static final Color PEN=Color.valueOf("293D44"), FAINT=Color.valueOf("60716D");
    public boolean draw(GameHud h, DaySummary tally, int day, boolean practice, boolean inputReady) {
        h.paper(75,55,1128,609);
        h.text("hand","Day "+day+" / Today's haul",107,637,35,PEN);
        h.text(practice?"Practice catch / separate from your voyage":"A day's work on the water",110,584,16,FAINT);
        h.text("bold","Fish",220,550,15,PEN);
        h.centered("bold","Caught",710,550,15,PEN);

        h.centered("bold","Family share",885,550,15,PEN);
        h.centered("bold","Surplus",1060,550,15,PEN);
        h.inkRule(110,528,1045,PEN,.25f);
        if(tally.rows().isEmpty())h.text("hand","No fish aboard today.",220,441,30,FAINT);
        for(int i=0;i<tally.rows().size();i++) {
            var row=tally.displayedRow(i);
            float y=490-i*47;
            Color ink=tally.rowProgress(i)>0?PEN:FAINT;
            h.fishSketch(row.species(),112,y-8,86,ink);
            h.text("hand",row.species().displayName(),220,y+9,23,ink);
            h.centered("hand",Integer.toString(row.caught()),710,y+11,26,ink);
            h.centered("hand",Integer.toString(row.home()),885,y+11,26,ink);
            h.centered("hand",Integer.toString(row.surplus()),1060,y+11,26,ink);
        }
        h.inkRule(110,215,1045,PEN,.25f);
        h.text("bold","Total caught",110,190,14,PEN);
        h.text("hand",Integer.toString(tally.displayedCaught()),110,164,28,PEN);

        h.text("bold","Family share",350,190,14,PEN);
        h.text("hand",tally.displayedHome()+" / "+tally.settlement().foodRequired(),350,164,28,PEN);
        h.text("bold","Expected earnings",760,190,14,PEN);
        h.text("hand","PHP "+tally.displayedIncome(),760,164,32,PEN);
        if(!practice) {
            h.text("bold","Savings",1000,190,14,PEN);
            h.text("hand","PHP "+(tally.settlement().balance()-tally.settlement().saleIncome()+tally.displayedIncome()),1000,164,32,PEN);
        }
        String message=tally.settlement().saleIncome()>0?"Family fish set aside. The surplus will help prepare the boat."
            :tally.settlement().success()?"All fish reserved for home. No surplus to sell today."
            :"Tonight's meal is short. Every fish goes home; the voyage continues.";
        h.wrap(message,110,107,715,15,FAINT);
        return h.button(tally.complete()?"Head home":"Show totals","Enter / Space",928,78,230,54,inputReady,true);
    }
}
