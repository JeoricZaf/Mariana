package com.mariana.model;

/** Authoritative cast and fish ownership; presentation only samples its immutable view. */
public final class FishingLine {
    public static final float BAIT_DEPTH=.07f;
    private final Ocean ocean;
    private final FishingRod rod;
    private FishingState state=FishingState.NONE;
    private float charge,originX,originZ,baitX,baitZ,flight,age,biteSeconds,tension,pull,distance,over,slack;
    private Ocean.Swimmer fish;
    private Fish landed;
    private boolean reeling;
    private String feedback="";
    private FishingView.Outcome outcome=FishingView.Outcome.NONE;
    private int outcomes;
    public FishingLine(Ocean ocean,FishingRod rod) {this.ocean=ocean;this.rod=rod;}
    public FishingView view() {return new FishingView(state,charge,state==FishingState.CASTING?Math.min(1,age/flight):1,baitX,baitZ,
        fish==null?-1:fish.id,fish==null?Fish.Species.SMALL:fish.species,biteSeconds,tension,pull,distance,feedback,outcome,outcomes);}
    public boolean begin(float x,float z) {
        if(state!=FishingState.NONE||!BoatDeck.contains(x,z))return false;
        originX=x;originZ=z;charge=age=0;state=FishingState.CHARGING;return true;
    }
    public boolean release(float dx,float dy,float dz,boolean waterAim) {
        if(state!=FishingState.CHARGING)return false;
        float horizontal=(float)Math.hypot(dx,dz);
        if(!waterAim||!Float.isFinite(horizontal)||!Float.isFinite(dy)||dy>=-.035f||horizontal<.01f) {
            end(FishingView.Outcome.BAD_AIM,"Aim at clear water beyond the hull, then hold and release again.");return false;
        }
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
                feedback="The float dips! Click once to set the hook.";
            }
        }
        else if(state==FishingState.BITE) {
            biteSeconds-=dt;
            if(biteSeconds<=0) end(FishingView.Outcome.MISSED,"Missed bite. The fish swims away.");
        }
        if(state==FishingState.HOOKED) {
            pull=.5f+.5f*(float)Math.sin(age*2.1f+fish.id*.83f);
            tension=Math.max(0,Math.min(1,tension+dt*(reeling?(.24f+.24f*pull)*(1-rod.level()*.1f):-.50f+.12f*pull)));
            over=tension>.95f?over+dt:0;slack=tension<.08f?slack+dt:0;
            if(over>=.8f||slack>=1.8f) {
                boolean broke=over>=.8f;end(broke?FishingView.Outcome.BROKE:FishingView.Outcome.SLACK,broke?"The strained line broke. Release sooner.":"Slack line: the fish shook the hook.");return;
            }
            distance=Math.max(1.35f,distance+dt*(reeling?-rod.reelSpeed():.18f*pull));
            float dx=baitX-originX,dz=baitZ-originZ,d=(float)Math.hypot(dx,dz);
            if(d>0) {baitX=originX+dx/d*distance;baitZ=originZ+dz/d*distance;}
            fish.heading=(float)Math.toDegrees(Math.atan2(originX-fish.x,-(originZ-fish.z)));
            fish.x=baitX;fish.z=baitZ;
            if(distance<=1.35f) {
                landed=new Fish(fish.id,fish.species);ocean.remove(fish.id);fish=null;
                end(FishingView.Outcome.LANDED,landed.name()+" landed.");
            }
        }
    }
    public boolean hook() {
        if(state!=FishingState.BITE)return false;
        state=FishingState.HOOKED;fish.activity=FishView.Activity.HOOKED;tension=.32f;age=0;
        feedback="Hold to reel; release when the line strains. Keep some tension.";return true;
    }
    public void reel(boolean held) {reeling=held;}
    private void end(FishingView.Outcome result,String text) {cancel();outcome=result;outcomes++;feedback=text;}
    public Fish takeCatch() {Fish result=landed;landed=null;return result;}
    public void cancel() {
        if(fish!=null)fish.activity=FishView.Activity.SWIMMING;
        fish=null;state=FishingState.NONE;biteSeconds=distance=charge=age=tension=pull=over=slack=0;reeling=false;
    }
}
