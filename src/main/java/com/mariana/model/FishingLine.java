package com.mariana.model;

/** Authoritative cast and fish ownership; presentation only samples its immutable view. */
public final class FishingLine {
    public static final float BAIT_DEPTH=.07f;
    private final Ocean ocean;
    private final FishingRod rod;
    private FishingState state=FishingState.NONE;
    private float charge,originX,originZ,baitX,baitZ,flight,age,biteSeconds,pull,distance;
    private float fightSeconds;
    private FishingChallenge challenge;
    private Ocean.Swimmer fish;
    private Fish landed;
    private int grams;
    private boolean reeling;
    private String feedback="";
    private FishingView.Outcome outcome=FishingView.Outcome.NONE;
    private int outcomes;
    public FishingLine(Ocean ocean,FishingRod rod) {this.ocean=ocean;this.rod=rod;}
    public FishingView view() {return new FishingView(state,charge,state==FishingState.CASTING?Math.min(1,age/flight):1,baitX,baitZ,
        fish==null?-1:fish.id,fish==null?Fish.Species.SMALL:fish.species,biteSeconds,
        challenge==null?0:challenge.tension(),pull,challenge==null?distance:challenge.lineOut(distance),feedback,
        challenge==null?FishingChallenge.inactive():challenge.view(),fightSeconds,outcome,outcomes,
        state==FishingState.HOOKED?grams:0);}
    public boolean begin(float x,float z) {
        if(state!=FishingState.NONE||!BoatDeck.contains(x,z))return false;
        originX=x;originZ=z;charge=age=0;state=FishingState.CHARGING;return true;
    }
    public boolean release(float dx,float dy,float dz,boolean waterAim) {
        if(state!=FishingState.CHARGING)return false;
        float horizontal=(float)Math.hypot(dx,dz);
        if(!waterAim||!Float.isFinite(horizontal)||!Float.isFinite(dy)||(horizontal<.01f&&dy<0)) {
            end(FishingView.Outcome.BAD_AIM,"Aim at clear water beyond the hull, then hold and release again.");return false;
        }
        // A vertical sky view still throws forward; pitch never shortens the cast.
        if(horizontal<.01f) {dx=0;dz=-1;horizontal=1;}
        float range=4.5f+7f*charge;
        baitX=originX+dx/horizontal*range;baitZ=originZ+dz/horizontal*range;
        if(Math.abs(baitX)<4.2f&&Math.abs(baitZ)<6.8f) {
            end(FishingView.Outcome.SHORT,"More charge is needed to clear the boat and floats.");return false;
        }
        flight=.65f+range*.025f;age=0;state=FishingState.CASTING;distance=range;
        feedback="Watch the bait and nearby fish.";return true;
    }
    public void update(float dt) {
        if(!Float.isFinite(dt)||dt<=0||dt>3600)return;
        if(state==FishingState.CHARGING)charge=Math.min(1,charge+dt/1.2f);
        else for(float left=dt;left>.00001f&&state!=FishingState.NONE;left-=.05f)step(Math.min(.05f,left));
    }
    private void step(float dt) {
        age+=dt;
        if(state==FishingState.CASTING&&age>=flight) {state=FishingState.WAITING;age=0;}
        if(state==FishingState.WAITING&&age>=.4f) {
            fish=ocean.nearby(baitX,baitZ,rod.attractionRadius());
            if(fish!=null) {state=FishingState.APPROACH;fish.activity=FishView.Activity.APPROACHING;}
            else if(age>=14) end(FishingView.Outcome.NO_BITE,"No fish came to the bait. Try a visible group.");
        }
        if(state==FishingState.APPROACH) {
            float dx=baitX-fish.x,dz=baitZ-fish.z,d=(float)Math.hypot(dx,dz);
            float move=Math.min(d,(.85f+rod.level()*.08f)*dt);
            fish.heading=(float)Math.toDegrees(Math.atan2(dx,-dz));
            if(d>0) {fish.x+=dx/d*move;fish.z+=dz/d*move;}
            if(d-move<=.025f) {
                state=FishingState.BITE;fish.activity=FishView.Activity.BITING;
                biteSeconds=rod.strikeWindow()*fish.species.hookWindowMultiplier();
                feedback="The float dips!";
            }
        }
        else if(state==FishingState.BITE) {
            biteSeconds-=dt;
            if(biteSeconds<=0) end(FishingView.Outcome.MISSED,"Missed bite. The fish swims away.");
        }
        if(state==FishingState.HOOKED) {
            fightSeconds+=dt;
            pull=challenge.pull(fightSeconds,fish.id);
            apply(challenge.step(dt,fightSeconds,pull,reeling,rod));
        }
    }
    /** Hooks a typical-weight fish; tests and tools use this to pick the fight. */
    boolean hook(FishingChallenge.Mode mode, int reactionSeed) {
        return state==FishingState.BITE&&hook(mode,reactionSeed,fish.species.typicalGrams());
    }
    /** Hooks the biting fish at the given weight; its size and species set how hard it fights. */
    boolean hook(FishingChallenge.Mode mode, int reactionSeed, int grams) {
        if(state!=FishingState.BITE)return false;
        Fish.Species species=fish.species;
        if(!species.validGrams(grams))throw new IllegalArgumentException("Fish weight outside its species range");
        state=FishingState.HOOKED;fish.activity=FishView.Activity.HOOKED;age=0;this.grams=grams;
        challenge=FishingChallenge.of(mode,rod.level(),reactionSeed,species.effort(grams),species.fight().runs());
        challenge.hooked(distance);
        feedback=challenge.instruction();return true;
    }
    boolean press(FishingChallenge.Control control) {
        if(state!=FishingState.HOOKED)return false;
        apply(challenge.press(control));
        return landed!=null;
    }
    private void apply(FishingChallenge.Outcome outcome) {
        switch(outcome) {
            case WAITING -> { }
            case WON -> landFish();
            case WRONG_KEY -> fail("Wrong control. The fish slipped away.");
            case MISSED -> fail(challenge.mode()==FishingChallenge.Mode.RHYTHM
                ? "Missed beat. The fish slipped away." : "Missed the band. The fish slipped away.");
            case TIMEOUT -> fail("Too slow. The fish slipped away.");
            case SNAPPED -> fail("The strained line broke. Release sooner.");
            case SLACKED -> fail("Slack line: the fish shook the hook.");
        }
    }
    private void fail(String reason) {
        end(FishingView.Outcome.SLACK,reason);
    }
    private void end(FishingView.Outcome result, String text) {
        cancel(); outcome=result; outcomes++; feedback=text;
    }
    private void landFish() {
        landed=new Fish(fish.id,fish.species,grams);
        ocean.remove(fish.id);fish=null;
        end(FishingView.Outcome.LANDED,landed.name()+" landed, "+landed.weightLabel()+".");
    }
    public void reel(boolean held) {reeling=held;}
    public Fish takeCatch() {Fish result=landed;landed=null;return result;}
    public void cancel() {
        if(fish!=null)fish.activity=FishView.Activity.SWIMMING;
        fish=null;challenge=null;state=FishingState.NONE;
        biteSeconds=distance=charge=age=pull=fightSeconds=0;grams=0;reeling=false;
    }
}
