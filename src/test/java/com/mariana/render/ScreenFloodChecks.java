package com.mariana.render;

public final class ScreenFloodChecks {
    private static void check(boolean value,String message) {if(!value)throw new AssertionError(message);}
    public static void verify() {
        ScreenFlood flood=new ScreenFlood();
        flood.update(.75f,2f);check(flood.level()==0f,"No overlay at or below seventy-five percent");
        flood.update(1f,.1f);check(Math.abs(flood.level()-.05f)<.0001f,"Water rises gradually after a flood jump");
        flood.update(1f,0f);check(Math.abs(flood.level()-.05f)<.0001f,"Pause freezes the water line");
        for(int i=0;i<50;i++)flood.update(1f,.05f);
        check(flood.level()==1f,"Full flooding reaches exactly the half-screen target");
        flood.update(.875f,2f);check(flood.level()==.5f,"Intermediate flooding maps proportionally to screen height");
        flood.update(.7f,.1f);check(Math.abs(flood.level()-.45f)<.0001f,"Bailing lowers the water line smoothly");
        flood.update(.7f,2f);check(flood.level()==0f,"Bailing below the threshold clears the overlay");
        flood.update(1f,2f);flood.reset();check(flood.level()==0f,"Retry resets the water line");
    }
    public static void main(String[] args) {verify();System.out.println("PASS screen flood threshold, smoothing, pause and reset");}
}
