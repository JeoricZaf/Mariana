package com.fifthtide.model;

import java.util.Properties;
import static com.fifthtide.model.GameSettings.Key.*;

/** Pure preference/dimension checks; GPU fallback is exercised by FsrGpuChecks. */
public final class FsrSettingsChecks {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void verify(){
        GameSettings defaults=new GameSettings();
        check(defaults.get(FSR)==0&&defaults.worldPixels(1919)==1919,"FSR defaults Off/native");
        int[] expected={1919,1476,1279,1128,959};
        for(int i=0;i<expected.length;i++){
            GameSettings s=defaults.with(FSR,i);
            check(s.worldPixels(1919)==expected[i],"Exact preset divisor on odd width: "+i);
            check(s.worldPixels(1)==1&&s.worldPixels(0)==1,"Dimensions stay positive");
            check(GameSettings.from(s.properties()).equals(s),"FSR preference survives restart");
            if(i>0){
                check(s.with(SCALE,50).worldPixels(1919)==expected[i],"FSR overrides SCALE");
                check(s.preset().equals("Custom"),"FSR changes graphics preset coherence");
            }
            for(int tier=0;tier<3;tier++)check(s.preset(tier).get(FSR)==0,"Existing graphics tiers keep FSR Off");
        }
        check(defaults.with(SCALE,67).worldPixels(1919)==1285,"Off retains original integer SCALE math");
        for(String invalid:new String[]{"-1","5","NaN"}){
            Properties p=new Properties();p.setProperty("FSR",invalid);
            check(GameSettings.from(p).get(FSR)==0,"Invalid FSR preference defaults Off");
        }
        check(GameSettings.from(new Properties()).get(FSR)==0,"Old preferences default Off");
    }
}
