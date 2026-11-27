package com.mariana.render;

public final class WeatherTransitionChecks {
    private static void check(boolean value,String message) { if(!value)throw new AssertionError(message); }

    public static void verify() {
        WeatherTransition weather=new WeatherTransition();
        check(!weather.update(.05f,.2f,0f)&&weather.flash()==0f,"Initial weather has no false thunder cue");
        check(weather.update(.05f,.98f,.95f),"Entering storm starts one thunder cue");
        check(weather.flash()>0f&&weather.storm()==.2f&&weather.rain()==0f,"Lightning leads weather change");
        for(int i=0;i<3;i++)check(!weather.update(.05f,.98f,.95f),"Lead-in never repeats thunder");
        float flash=weather.flash(),storm=weather.storm();
        check(!weather.update(0f,.98f,.95f)&&weather.flash()==flash&&weather.storm()==storm,"Pause freezes transition");
        for(int i=0;i<30;i++) {
            float previous=weather.storm();
            check(!weather.update(.05f,.98f,.95f),"Storm cue fires only once");
            check(weather.storm()>=previous&&weather.storm()-previous<.07f,"Weather blends smoothly into the storm");
        }
        check(Math.abs(weather.storm()-.98f)<.001f&&weather.flash()==0f,"Storm finishes under a clear screen");
        check(weather.update(.05f,.2f,0f)&&weather.rain()>.94f,"Clearing storm flashes before rain disappears");
        for(int i=0;i<30;i++)check(!weather.update(.05f,.2f,0f),"Clearing thunder fires only once");
        check(weather.storm()<.201f&&weather.rain()<.001f&&weather.flash()==0f,"Clear weather settles after the flash");
        weather.reset();
        check(!weather.update(.05f,.98f,.95f)&&weather.flash()==0f,"A new day resets transition state");
    }
}
