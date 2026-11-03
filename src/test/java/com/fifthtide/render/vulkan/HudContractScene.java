package com.fifthtide.render.vulkan;
import com.fifthtide.ui.GameHud;
import static com.fifthtide.ui.GameHud.*;
/** Same deterministic shared policy exercised against both real GPUs/backends. */
public final class HudContractScene {
    public static void draw(GameHud h){
        h.horizontalGradient(0,0,1280,720,INK,.92f,0);
        h.hudPanel(35,35,1210,650,.9f);
        h.text("display","Fifth Tide",70,645,52,PAPER);
        h.text("bold","Original BMFont / shared immediate UI",70,565,24,GOLD);
        h.wrap("Five days. A family waiting ashore.\nNathaniel Ryan Ponce / Jeoric Iden Zafra",70,510,560,22,PAPER);
        h.centered("body","Centered body font",950,510,20,TEAL);
        h.button("Begin voyage","Step onto the deck",70,270,510,85,true,true);
        h.button("Disabled","Desired quality retained",660,270,510,85,false,false);
        h.bar(70,220,500,18,.6f,GOLD);h.daylight(950,180,80,.4f);
        h.fishIcon(100,150,35,TEAL);h.stormIcon(220,150,35,TEAL);h.key("E",350,130,PAPER);
        h.line(450,150,610,190,4,GOLD,.7f);h.circle(710,160,25,RED,.6f);h.waves(820,110,240,TEAL);
        h.rect(70,75,480,22,RED,.4f);h.horizontalGradient(660,60,510,50,TEAL,0,.8f);
    }
}
