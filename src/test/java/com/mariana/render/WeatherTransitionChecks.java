package com.mariana.render;

public final class WeatherTransitionChecks {
    private static void check(boolean value,String message) { if(!value)throw new AssertionError(message); }

    public static void verify() {
        WeatherTransition weather=new WeatherTransition();
        check(!weather.update(.05f,.2f,0f,false)&&weather.flash()==0f,"Initial fair weather has no false thunder cue");
        check(weather.update(.05f,.98f,.95f,true),"Entering typhoon rain starts one thunder cue");
        check(weather.flash()>0f&&weather.storm()==.2f&&weather.rain()==0f,"Lightning leads typhoon weather change");
        for(int i=0;i<3;i++)check(!weather.update(.05f,.98f,.95f,true),"Typhoon lead-in never repeats thunder");
        float flash=weather.flash(),storm=weather.storm();
        check(!weather.update(0f,.98f,.95f,true)&&weather.flash()==flash&&weather.storm()==storm,"Pause freezes transition");
        for(int i=0;i<30;i++) {
            float previous=weather.storm();
            check(!weather.update(.05f,.98f,.95f,true),"Typhoon cue fires only once");
            check(weather.storm()>=previous&&weather.storm()-previous<.07f,"Weather blends smoothly into typhoon rain");
        }
        check(Math.abs(weather.storm()-.98f)<.001f&&weather.flash()==0f,"Typhoon transition finishes under a clear screen");
        check(weather.update(.05f,.2f,0f,false)&&weather.flash()>0,"Leaving typhoon rain also starts a flash");
        for(int i=0;i<30;i++)check(!weather.update(.05f,.2f,0f,false),"Typhoon clearing thunder fires only once");
        check(weather.storm()<.201f&&weather.rain()<.001f&&weather.flash()==0f,"Typhoon rain and flash finish fading");

        weather.reset();weather.update(.05f,.3f,0f,false);
        check(!weather.update(.05f,.3f,.5f,false)&&weather.flash()==0f,"Fair rain starting never flashes or plays thunder");
        check(weather.rain()<.01f,"Fair rain transition eases in from the clear state");
        for(int i=0;i<30;i++)weather.update(.05f,.3f,.5f,false);
        check(weather.rain()>.49f&&weather.flash()==0f,"Fair rain blends in without lightning");
        check(!weather.update(.05f,.3f,0f,false)&&weather.flash()==0f,"Fair rain clearing never flashes or plays thunder");
        check(weather.rain()>.49f,"Fair rain stays visible as it starts clearing");
        float previousRain=weather.rain();
        for(int i=0;i<30;i++) {
            check(!weather.update(.05f,.3f,0f,false)&&weather.flash()==0f,"Fair weather remains free of lightning cues");
            check(weather.rain()<=previousRain&&previousRain-weather.rain()<.05f,"Fair rain fades smoothly rather than disappearing abruptly");
            previousRain=weather.rain();
        }
        check(weather.rain()<.001f,"Fair rain settles after its smooth fade");
        weather.reset();
        check(!weather.update(.05f,.98f,.95f,true)&&weather.flash()==0f,"A new day's first typhoon frame does not flash");
    }
}
