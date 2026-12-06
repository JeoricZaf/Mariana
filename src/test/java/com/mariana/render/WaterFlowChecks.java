package com.mariana.render;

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
        rippleChecks();bucketChecks();scoopPathChecks();
    }
    /** Reference motion: bowl through water, rising arc, outward-leaning crest and momentum release. */
    private static void scoopPathChecks() {
        com.badlogic.gdx.utils.GdxNativesLoader.load();
        float scoop=BucketCycle.scoopY(FloodSurface.height(.75f,0,0,0,0)),in=.42f;
        var camera=new com.badlogic.gdx.graphics.PerspectiveCamera(75,1280,720);
        camera.near=.08f;camera.far=700;
        for(float side:new float[]{-1,1}) {
            camera.position.set(side*.4f,com.mariana.model.BoatDeck.EYE_Y,.4f);
            camera.direction.set(0,-.1391731f,-.9902681f);camera.update();
            for(int i=0;i<100;i++) {
                float p=i/100f;
                require(camera.frustum.sphereInFrustum(new Vector3(BucketCycle.gripX(p,side*in,side),
                    BucketCycle.gripY(p,scoop),BucketCycle.gripZ(p,.4f)),.15f),
                    "working bucket grip remains visible from the starting first-person view on either rail");
            }
        }
        float scoopReach=.4f-BucketCycle.gripZ(.16f,.4f);
        require(scoopReach>.7f&&scoopReach<.9f,"low scoop stays close and forward of the player");
        require(Math.abs(BucketCycle.gripX(1,in,1)-BucketCycle.gripX(0,in,1))<.0001f
            &&Math.abs(BucketCycle.gripY(1,scoop)-BucketCycle.gripY(0,scoop))<.0001f
            &&Math.abs(BucketCycle.tilt(1)-BucketCycle.tilt(0))<.01f,"bucket loop closes without a pop at the wrap");
        float low=0,lowY=Float.MAX_VALUE,crest=0,crestY=0;
        for(int i=0;i<=1000;i++) {
            float p=i/1000f,y=BucketCycle.gripY(p,scoop);
            if(y<lowY){lowY=y;low=p;}
            if(p<.7f&&y>crestY){crestY=y;crest=p;}
            float q=Math.min(1,p+1/75f);
            // Per 60 Hz frame.
            require(Math.abs(BucketCycle.gripX(q,in,1)-BucketCycle.gripX(p,in,1))<.20f
                &&Math.abs(BucketCycle.gripY(q,scoop)-y)<.10f
                &&Math.abs(BucketCycle.tilt(q)-BucketCycle.tilt(p))<30,"bucket pose stays frame-to-frame continuous");
        }
        require(low>.12f&&low<.24f&&BucketCycle.gripY(0,scoop)>lowY+.15f
            &&BucketCycle.gripX(0,in,1)<BucketCycle.gripX(low,in,1)-.05f,"scoop enters high and inboard and bottoms out in the bowl");
        require(BucketCycle.gripX(low+.03f,in,1)>BucketCycle.gripX(low-.03f,in,1)+.03f,"bowl sweeps outboard instead of plunging vertically");
        require(BucketCycle.tilt(low)>=70&&BucketCycle.tilt(low)<=95,"mouth leads the sweep near horizontal at the bottom");
        require(BucketCycle.reach(crest)>1&&BucketCycle.reach(crest)<1.04f,"crest has bounded outboard follow-through");
        require(BucketCycle.gripY(.54f,scoop)>BucketCycle.gripY(.52f,scoop)
            &&BucketCycle.gripX(.54f,in,1)>BucketCycle.gripX(.52f,in,1),
            "both axes continue moving through the rising release instead of stopping separately");
        for(float p=.46f;p<.60f;p+=.01f) {
            float dx=BucketCycle.gripX(p+.01f,in,1)-BucketCycle.gripX(p,in,1);
            float dy=BucketCycle.gripY(p+.01f,scoop)-BucketCycle.gripY(p,scoop);
            require(dy>dx*.30f&&BucketCycle.tilt(p+.01f)<BucketCycle.tilt(p),
                "throw keeps rising diagonally and rotating together instead of flattening into a push");
        }
        float step=1/75f;
        for(float p=.64f;p<.79f;p+=step) {
            float vx=(BucketCycle.gripX(p+step,in,1)-BucketCycle.gripX(p,in,1))*60;
            float vy=(BucketCycle.gripY(p+step,scoop)-BucketCycle.gripY(p,scoop))*60;
            float nextVx=(BucketCycle.gripX(p+2*step,in,1)-BucketCycle.gripX(p+step,in,1))*60;
            float nextVy=(BucketCycle.gripY(p+2*step,scoop)-BucketCycle.gripY(p+step,scoop))*60;
            require(Math.hypot(vx,vy)<.8&&Math.hypot(nextVx-vx,nextVy-vy)<.24,
                "crest settling bounds speed and frame-to-frame velocity changes");
        }
        float last=lowY,lastX=BucketCycle.gripX(low,in,1);
        for(float p=low+.01f;p<crest;p+=.01f) {
            float y=BucketCycle.gripY(p,scoop),x=BucketCycle.gripX(p,in,1);
            require(y>=last-.0001f&&x>=lastX-.0001f,"rise is one continuous upward and outward arc");
            last=y;lastX=x;
        }
        float rise=BucketCycle.tilt(.40f);
        require(rise>35&&rise<55&&BucketCycle.tilt(.48f)<35,"rotation follows the rising arc without turning upright early");
        for(float p=BucketCycle.POUR_START;p<=.89f;p+=.01f)
            require(BucketCycle.tilt(p)>=17&&BucketCycle.tilt(p)<=32,"release finishes with a modest outward lean");
        for(float p=0;p<BucketCycle.POUR_START;p+=.01f)if(BucketCycle.reach(p)>.85f)
            require(BucketCycle.tilt(p)<35,"no outward tip while still travelling to the endpoint");
        // Held water survives the leaning rise and releases with momentum, without pressure head.
        var frame=new com.badlogic.gdx.math.Matrix4().translate(0,1,0).rotate(Vector3.X,-22);
        BucketWater water=new BucketWater();
        water.advance(1/60f,.28f,true,frame);float held=water.volume;
        for(float p=.32f;p<BucketCycle.POUR_START;p+=1/75f)water.advance(1/60f,p,true,frame);
        require(water.volume==held&&water.discharge==0,"leaning rise does not spill before the pour");
        frame.idt().translate(0,1,0);
        water.advance(1/60f,BucketCycle.POUR_START+.01f,true,frame);
        require(water.head==0&&water.discharge>0&&water.volume<held,"upright momentum release needs no hydrostatic head");
        frame.rotate(Vector3.X,-BucketCycle.tilt(.98f));held=water.volume;
        water.advance(1/60f,.98f,true,frame);
        require(water.discharge==0&&water.volume==held,"return swing cannot dump leftovers on the deck");
        // Follow the real pose sequence on both rails, including inherited mouth motion.
        for(float side:new float[]{-1,1}) {
            BucketWater poured=new BucketWater();float filled=0,drained=0;
            Vector3 previousMouth=new Vector3(),mouth=new Vector3(),launch=new Vector3();
            for(int i=1;i<=64;i++) {
                float p=i/75f;
                frame.idt().translate(BucketCycle.gripX(p,side*in,side),BucketCycle.gripY(p,scoop),0)
                    .rotate(Vector3.Y,-side*90).translate(-.025f,-.281f,0).rotate(Vector3.X,-BucketCycle.tilt(p));
                poured.advance(1/60f,p,true,frame);
                BucketWater.mouth(mouth,frame);
                if(poured.discharge>0) {
                    BucketWater.launchVelocity(launch,frame).add(new Vector3(mouth).sub(previousMouth).scl(60).limit(3));
                    require(launch.y>2&&side*launch.x>1.5f,"leaning throw inherits upward and outward momentum on either rail");
                    Vector3 airborne=WaterFlowMath.position(new Vector3(),mouth,launch,new Vector3(0,-9.81f,0),.15f);
                    require(airborne.y>mouth.y+.18f&&side*(airborne.x-mouth.x)>.24f,"released water visibly rises and travels outboard");
                    drained+=poured.discharge/60;
                }
                previousMouth.set(mouth);
                if(i==24)filled=poured.volume;
                if(p>=.64f&&p<=.76f)require(BucketWater.mouth(new Vector3(),frame).y>1.41f,
                    "pouring rim stays above the gunwale instead of sinking into the rigging");
            }
            require(poured.volume<filled*.1f&&Math.abs(filled-poured.volume-drained)<.000001f,
                "leaning throw conserves and releases most of the scoop before return");
        }
        // Sampled like WorldRenderer: every bucket surface stays above the floor and measured hull section.
        float[][] hull={{0,.70f},{.6f,.70f},{.7f,.97f},{.8f,1.064f},{.9f,1.402f},{1.05f,1.41f},{1.1f,1.21f},{2.4f,1.21f}};
        var m=new com.badlogic.gdx.math.Matrix4();var v=new Vector3();
        for(float flood:new float[]{.01f,.3f,.75f,1})for(float px:new float[]{0,.28f,.40f,-.40f}) {
            float side=px<0?-1:1,start=Math.max(-.42f,Math.min(.42f,px+side*.12f));
            float floodY=FloodSurface.height(flood,0,0,px,0),y=BucketCycle.scoopY(floodY);
            for(int i=0;i<=500;i++) {
                float p=i/500f;
                m.idt().translate(BucketCycle.gripX(p,start,side),BucketCycle.gripY(p,y),0).rotate(Vector3.Y,-side*90)
                    .translate(-.025f,-.281f,0).rotate(Vector3.X,-BucketCycle.tilt(p));
                for(int k=0;k<24;k++)for(int ring=0;ring<2;ring++) {
                    float angle=k*com.badlogic.gdx.math.MathUtils.PI2/24,r=ring==0?BucketWater.BASE_RADIUS:BucketWater.RIM_RADIUS;
                    v.set(r*com.badlogic.gdx.math.MathUtils.cos(angle),ring==0?BucketWater.BOTTOM:BucketWater.RIM,r*com.badlogic.gdx.math.MathUtils.sin(angle)).mul(m);
                    require(v.y>=hullTop(hull,Math.abs(v.x)),"bucket clears floor and gunwale at flood "+flood+" x "+px+" phase "+p);
                }
            }
            if(flood>=.75f) {
                m.idt().translate(0,BucketCycle.gripY(low,y)-.281f,0).rotate(Vector3.Y,-side*90).rotate(Vector3.X,-BucketCycle.tilt(low));
                require(BucketWater.mouth(v,m).y<floodY-.08f,"scoop sinks the mouth below the flood surface");
            }
        }
    }
    private static float hullTop(float[][] table,float x) {
        for(int i=1;i<table.length;i++)if(x<=table[i][0]) {
            float t=(x-table[i-1][0])/(table[i][0]-table[i-1][0]);
            return table[i-1][1]+t*(table[i][1]-table[i-1][1]);
        }
        return 0;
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
        for(float side:new float[]{-1,1}) {
            frame.idt().rotate(Vector3.Y,-side*90).rotate(Vector3.X,-.1f);
            BucketWater.mouth(mouth,frame);
            frame.idt().rotate(Vector3.Y,-side*90).rotate(Vector3.X,.1f);
            require(mouth.dst(BucketWater.mouth(new Vector3(),frame))<.001f,
                "upright rocking cannot flip the throwing edge and reverse inherited momentum");
        }
        BucketWater water=new BucketWater();frame.idt().translate(0,1,0);
        water.advance(1/60f,.30f,true,frame);float full=water.volume;
        require(full>BucketWater.CAPACITY*.8f&&water.discharge==0,"upright scoop holds water without spontaneous jets");
        float drained=0;
        for(int i=0;i<30;i++){water.advance(1/60f,.6f,true,frame);drained+=water.discharge/60;}
        require(water.volume<full*.2f&&Math.abs(full-water.volume-drained)<.000001f,"upright outflow conserves bucket volume");
        require(water.volume>=0,"bucket cannot drain below zero");
        float before=water.volume;water.advance(0,.6f,true,frame);
        require(water.volume==before&&water.discharge==0,"paused bucket cannot create flow");
        water.advance(1/60f,0,false,frame);require(water.volume==0,"finished action clears held liquid");
    }
    private static void require(boolean test,String message) {if(!test)throw new AssertionError(message);}
}
