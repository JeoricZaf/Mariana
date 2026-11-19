package com.mariana;

public final class RainSplashChecks {
    public static void verify() {
        float w=MarianaGame.stepWetness(0f,.95f,.1f);
        if(w<=0f||w>.95f)throw new AssertionError("Wetness rises toward rain without overshooting");
        if(MarianaGame.stepWetness(.9f,.95f,1f)!=.95f)throw new AssertionError("Wetness settles exactly on the target");
        float dry=.95f;for(int i=0;i<60;i++)dry=MarianaGame.stepWetness(dry,0f,1/60f);
        if(dry<=0f)throw new AssertionError("Drying is slower than one second");
        for(int i=0;i<600;i++)dry=MarianaGame.stepWetness(dry,0f,1/60f);
        if(dry!=0f)throw new AssertionError("Wetness reaches exactly zero so the overlay stops drawing");
    }
}
