package com.mariana.model;

/** Authoritative cast and fish ownership; presentation only samples its immutable view. */
public final class FishingLine {
    public static final float BAIT_DEPTH=.07f;
    private final Ocean ocean;
    private final FishingRod rod;
    private FishingState state=FishingState.NONE;
    private float charge,originX,originZ,baitX,baitZ,flight,age,biteSeconds,tension,pull,distance,over,slack;
    private float fightSeconds;
    private FishingChallenge challenge;
    private Ocean.Swimmer fish;
    private Fish landed;
    private boolean reeling;
    private String feedback="";
    private FishingView.Outcome outcome=FishingView.Outcome.NONE;
    private int outcomes;
    public FishingLine(Ocean ocean,FishingRod rod) {this.ocean=ocean;this.rod=rod;}
    public FishingView view() {return new FishingView(state,charge,state==FishingState.CASTING?Math.min(1,age/flight):1,baitX,baitZ,
        fish==null?-1:fish.id,fish==null?Fish.Species.SMALL:fish.species,biteSeconds,tension,pull,distance,feedback,
        challenge==null?FishingChallenge.inactive():challenge.view(),fightSeconds,outcome,outcomes);}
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
            pull=.5f+.5f*(float)Math.sin(fightSeconds*2.1f+fish.id*.83f);
            if(challenge.mode().usesTension()) updateTension(dt);
            else apply(challenge.update(dt));
        }
    }
    private void updateTension(float dt) {
        challenge.update(dt);
        boolean fine = challenge.mode()==FishingChallenge.Mode.FINE_TENSION;
        float rate = reeling ? (.24f+.24f*pull)*(1-rod.level()*.1f) : -.50f+.12f*pull;
        tension=Math.max(0,Math.min(1,tension+dt*rate*(fine?.60f:1f)));
        float upperLimit=challenge.targetEnd();
        float lowerLimit=challenge.targetStart();
        over=tension>upperLimit?over+dt:0;
        slack=tension<lowerLimit?slack+dt:0;
        float strainGrace=fine?2.8f:.8f, slackGrace=fine?3.8f:1.8f;
        if(over>=strainGrace||slack>=slackGrace) {
            fail(over>=strainGrace?"The strained line broke. Release sooner.":"Slack line: the fish shook the hook.");
            return;
        }
        distance=Math.max(1.35f,distance+dt*(reeling?-rod.reelSpeed():.18f*pull));
        if(distance<=1.35f) landFish();
    }
    boolean hook(FishingChallenge.Mode mode, int reactionSeed) {
        if(state!=FishingState.BITE)return false;
        state=FishingState.HOOKED;fish.activity=FishView.Activity.HOOKED;tension=.32f;age=0;
        challenge=new FishingChallenge(mode,rod.level(),reactionSeed);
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
        }
    }
    private void fail(String reason) {
        end(FishingView.Outcome.SLACK,reason);
    }
    private void end(FishingView.Outcome result, String text) {
        cancel(); outcome=result; outcomes++; feedback=text;
    }
    private void landFish() {
        landed=new Fish(fish.id,fish.species);
        ocean.remove(fish.id);fish=null;
        end(FishingView.Outcome.LANDED,landed.name()+" landed.");
    }
    public void reel(boolean held) {reeling=held;}
    public Fish takeCatch() {Fish result=landed;landed=null;return result;}
    public void cancel() {
        if(fish!=null)fish.activity=FishView.Activity.SWIMMING;
        fish=null;challenge=null;state=FishingState.NONE;
        biteSeconds=distance=charge=age=tension=pull=over=slack=fightSeconds=0;reeling=false;
    }
}
