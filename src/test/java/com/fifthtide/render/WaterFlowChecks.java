package com.fifthtide.render;

import com.badlogic.gdx.math.Vector3;

public final class WaterFlowChecks {
    public static void verify() {
        require(BucketCycle.ramp(0,.2f,.4f)==0&&BucketCycle.ramp(1,.2f,.4f)==1,
            "bucket motion is bounded outside each action phase");
        float previous=0;
        for(int i=0;i<=100;i++) {
            float value=BucketCycle.ramp(i/100f,.2f,.4f);
            require(value>=previous&&value-previous<.08f,"bucket phase ramps remain smooth and monotonic");
            previous=value;
        }
        float speed=WaterFlowMath.speed(.2f);
        require(Math.abs(speed-1.9809f)<.001f,"pressure head uses metres and gravity");
        require(WaterFlowMath.speed(-1)==0&&WaterFlowMath.speed(Float.NaN)==0,"invalid head cannot emit");
        float r=WaterFlowMath.radius(.001f,speed),r2=WaterFlowMath.radius(.001f,speed*4);
        require(Math.abs(r*.5f-r2)<.00001f,"continuity narrows accelerating stream");
        Vector3 start=new Vector3(0,1,0),velocity=new Vector3(2,.3f,0),gravity=new Vector3(0,-9.81f,0),p=new Vector3();
        float t=WaterFlowMath.fallTime(1,.3f);
        WaterFlowMath.position(p,start,velocity,gravity,t);
        require(Math.abs(p.y)<.00001f&&Math.abs(p.x-2*t)<.00001f,"ballistic hit agrees with trajectory");
        require(start.y==1&&velocity.y==.3f,"sampling never moves emitter or launch velocity");
        require(WaterFlowMath.fallTime(-1,0)<0,"no imaginary impact");
        require(WaterFlowMath.radius(0,1)==0&&WaterFlowMath.radius(1,0)==0,"zero flow is bounded");
        velocity.set(3,-2,1);float energy=velocity.len2();
        WaterFlowMath.slide(velocity,Vector3.Y);
        require(velocity.y==0&&velocity.x>2.7f&&velocity.z>.9f&&velocity.len2()<energy,
            "wood contact removes penetration without losing forward runoff or adding energy");
        rippleChecks();bucketChecks();
    }
    private static void rippleChecks() {
        HullRipples water=new HullRipples();water.advance(1/60f,.75f);
        require(water.energy()==0,"undisturbed hull water stays still");
        water.disturb(0,1.4f,.12f,-.1f);
        for(int i=0;i<30;i++)water.advance(1/60f,.75f);
        require(Math.abs(water.height(0,1.85f))>.00001f,"impact propagates beyond the source through existing water");
        require(Math.abs(water.mean())<.000001f,"ripples do not manufacture flood volume");
        float frozen=water.energy();water.advance(0,1);water.advance(Float.NaN,1);
        require(water.energy()==frozen,"paused or invalid frames cannot advance ripples");
        for(int i=0;i<600;i++)water.advance(1/60f,.75f);
        require(water.energy()<frozen*.001f,"closed hull waves dissipate");
        water.advance(1/60f,0);
        require(water.energy()==0&&water.height(3,1)==0,"drained and exterior cells remain dry");
        for(float flood:new float[]{.001f,.01f,.2f,1}) {
            water.advance(.1f,flood);water.disturb(.5f,3,.1f,-.2f);
            for(int i=0;i<60;i++)water.advance(.1f,flood);
            require(Float.isFinite(water.energy()),"shallow and full hull boundaries remain stable");
        }
    }
    private static void bucketChecks() {
        var frame=new com.badlogic.gdx.math.Matrix4().translate(0,1,0);
        float volume=BucketWater.CAPACITY*.6f,h=BucketWater.surfaceHeight(frame,volume);
        require(Math.abs(BucketWater.volumeBelow(frame,h)-volume)<.0001f,"upright bucket surface encloses its volume");
        frame.rotate(Vector3.X,-65);
        h=BucketWater.surfaceHeight(frame,volume);
        require(Math.abs(BucketWater.volumeBelow(frame,h)-volume)<.00002f,"tilted bucket retains a horizontal volume-correct surface");
        var mouth=BucketWater.mouth(new Vector3(),frame);
        require(mouth.y<1,"discharge originates at the lowest physical rim");
        BucketWater water=new BucketWater();frame.idt().translate(0,1,0);
        water.advance(1/60f,.30f,true,frame);float full=water.volume;
        require(full>BucketWater.CAPACITY*.8f&&water.discharge==0,"upright scoop holds water without spontaneous jets");
        frame.rotate(Vector3.X,-105);
        float drained=0;
        for(int i=0;i<30;i++){water.advance(1/60f,.6f,true,frame);drained+=water.discharge/60;}
        require(water.volume<full*.2f&&Math.abs(full-water.volume-drained)<.000001f,"tipped outflow conserves bucket volume");
        require(water.volume>=0,"bucket cannot drain below zero");
        float before=water.volume;water.advance(0,.6f,true,frame);
        require(water.volume==before&&water.discharge==0,"paused bucket cannot create flow");
        water.advance(1/60f,0,false,frame);require(water.volume==0,"finished action clears held liquid");
    }
    private static void require(boolean test,String message) {if(!test)throw new AssertionError(message);}
}
